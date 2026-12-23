package com.mehtank.androminion.netplay;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

/**
 * The relay on the internet (see the folder relay): a room with a 6-letter code passes frames between the host and the
 * phones that join it. The engine stays on the host's phone, the relay only passes the bytes on.
 */
public final class Relay {
    private Relay() {
    }

    private static final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS) // a WebSocket waits as long as the game lasts
            .build();

    /** A room of the relay: the code for the guests and the token for the host */
    public static class Room {
        public final String code, token;

        Room(String code, String token) {
            this.code = code;
            this.token = token;
        }
    }

    /** @return the room's code as typed, in capitals and without spaces, if it can be one: a word of 3 letters */
    public static String cleanCode(String typed) {
        String code = typed.trim().toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z]", "");
        return code.matches("[A-Z]{3}") ? code : null;
    }

    /** Makes a room; blocks, so not on the main thread */
    public static Room createRoom(String baseUrl) throws IOException {
        Request request = new Request.Builder().url(baseUrl + "/rooms")
                .post(RequestBody.create(new byte[0], MediaType.get("text/plain"))).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null)
                throw new IOException("The relay answered " + response.code());
            String json = response.body().string();
            String code = field(json, "code"), token = field(json, "token");
            if (code == null || token == null)
                throw new IOException("Not a room: " + json);
            return new Room(code, token);
        }
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String webSocketUrl(String baseUrl) {
        return baseUrl.replaceFirst("^http", "ws"); // https -> wss, http -> ws
    }

    /** A guest's connection to the host through the relay; blocks until it is open */
    public static Link join(String baseUrl, String code) throws IOException {
        GuestLink link = new GuestLink();
        Request request = new Request.Builder().url(webSocketUrl(baseUrl) + "/rooms/" + code + "/join").build();
        client.newWebSocket(request, link.listener);
        link.awaitOpen();
        return link;
    }

    /** On the guest's phone: the frames come and go as binary messages */
    static class GuestLink extends Link {
        private final CountDownLatch opened = new CountDownLatch(1);
        private volatile WebSocket socket;
        private volatile IOException failure;

        final WebSocketListener listener = new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                socket = webSocket;
                opened.countDown();
            }

            @Override
            public void onMessage(WebSocket webSocket, ByteString bytes) {
                try {
                    byte[] data = bytes.toByteArray();
                    received(Frame.decode(data, 0, data.length));
                } catch (IOException e) {
                    lost();
                }
            }

            @Override
            public void onClosing(WebSocket webSocket, int code, String reason) {
                webSocket.close(1000, null);
                lost();
            }

            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                lost();
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                failure = new IOException(response != null && response.code() == 404 ? "No such room" : String.valueOf(t), t);
                opened.countDown();
                lost();
            }
        };

        void awaitOpen() throws IOException {
            try {
                if (!opened.await(15, TimeUnit.SECONDS))
                    throw new IOException("The relay doesn't answer");
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            if (socket == null)
                throw failure != null ? failure : new IOException("No connection to the relay");
        }

        @Override
        protected void open() {
            // the WebSocket is open already
        }

        @Override
        protected void transmit(Frame frame) {
            WebSocket s = socket;
            if (s != null)
                s.send(ByteString.of(frame.encode()));
        }

        @Override
        protected void shutDown() {
            WebSocket s = socket;
            if (s != null)
                s.close(1000, null);
        }

        @Override
        public String describe() {
            return "relay";
        }
    }

    /**
     * The host's connection to its room: every guest who connects becomes a link of the host's session. If the
     * connection is lost, it is made again; the guests then join again with their tokens.
     */
    public static class Host {
        private final String baseUrl;
        private final Room room;
        private final HostSession session;
        private final Map<Integer, HostGuestLink> guests = new HashMap<Integer, HostGuestLink>();
        private volatile WebSocket socket;
        private volatile boolean closed;

        public Host(String baseUrl, Room room, HostSession session) {
            this.baseUrl = baseUrl;
            this.room = room;
            this.session = session;
            connect();
        }

        public String getCode() {
            return room.code;
        }

        private void connect() {
            if (closed)
                return;
            Request request = new Request.Builder()
                    .url(webSocketUrl(baseUrl) + "/rooms/" + room.code + "/host?token=" + room.token).build();
            client.newWebSocket(request, new WebSocketListener() {
                @Override
                public void onOpen(WebSocket webSocket, Response response) {
                    socket = webSocket;
                }

                @Override
                public void onMessage(WebSocket webSocket, String text) {
                    Matcher m = Pattern.compile("\"t\"\\s*:\\s*\"(\\w+)\".*\"id\"\\s*:\\s*(\\d+)").matcher(text);
                    if (!m.find())
                        return;
                    int id = Integer.parseInt(m.group(2));
                    if (m.group(1).equals("join")) {
                        HostGuestLink link = new HostGuestLink(id);
                        synchronized (guests) {
                            guests.put(id, link);
                        }
                        session.accept(link);
                    } else {
                        HostGuestLink link;
                        synchronized (guests) {
                            link = guests.remove(id);
                        }
                        if (link != null)
                            link.lost();
                    }
                }

                @Override
                public void onMessage(WebSocket webSocket, ByteString bytes) {
                    byte[] data = bytes.toByteArray();
                    if (data.length < 4)
                        return;
                    int id = ByteBuffer.wrap(data, 0, 4).getInt();
                    HostGuestLink link;
                    synchronized (guests) {
                        link = guests.get(id);
                    }
                    if (link == null)
                        return;
                    try {
                        link.arrived(Frame.decode(data, 4, data.length - 4));
                    } catch (IOException e) {
                        link.lost();
                    }
                }

                @Override
                public void onClosing(WebSocket webSocket, int code, String reason) {
                    webSocket.close(1000, null);
                    connectionLost(webSocket);
                }

                @Override
                public void onClosed(WebSocket webSocket, int code, String reason) {
                    connectionLost(webSocket);
                }

                @Override
                public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                    connectionLost(webSocket);
                }
            });
        }

        /** The guests are gone with the connection; they join again when the host is back */
        private void connectionLost(WebSocket webSocket) {
            if (socket != null && socket != webSocket)
                return; // an old connection
            socket = null;
            HostGuestLink[] links;
            synchronized (guests) {
                links = guests.values().toArray(new HostGuestLink[0]);
                guests.clear();
            }
            for (HostGuestLink link : links)
                link.lost();
            if (!closed && !session.isEnded()) {
                Thread again = new Thread(() -> {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException e) {
                        // now
                    }
                    connect();
                }, "Relay host reconnect");
                again.setDaemon(true);
                again.start();
            }
        }

        public void close() {
            closed = true;
            WebSocket s = socket;
            if (s != null)
                s.close(1000, null);
        }

        /** For tests: the connection breaks as on a phone that loses the network */
        void breakConnection() {
            WebSocket s = socket;
            if (s != null)
                s.cancel();
        }

        /** A guest of the room, on the host's phone */
        class HostGuestLink extends Link {
            private final int id;

            HostGuestLink(int id) {
                this.id = id;
            }

            void arrived(Frame frame) {
                received(frame);
            }

            @Override
            protected void open() {
                // frames come through the host's connection
            }

            @Override
            protected void transmit(Frame frame) {
                WebSocket s = socket;
                if (s == null)
                    return;
                byte[] encoded = frame.encode();
                ByteBuffer message = ByteBuffer.allocate(4 + encoded.length);
                message.putInt(id).put(encoded);
                s.send(ByteString.of(message.array()));
            }

            @Override
            protected void shutDown() {
                synchronized (guests) {
                    guests.remove(id);
                }
            }

            @Override
            public String describe() {
                return "relay guest " + id;
            }
        }
    }
}

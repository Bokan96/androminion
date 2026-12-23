package com.mehtank.androminion.netplay;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * A guest of a network game: joins the host and, when the game starts, lets the game screen on this phone connect to
 * a port on this phone as if the engine were here. Its bytes go to the host, which passes them to the guest's seat
 * in its engine (see HostSession), and back.
 *
 * If the connection to the host is lost, it connects again with the token of its WELCOME, and the game screen
 * connects again as well, which gets it the whole table again.
 */
public class GuestSession implements Link.Listener {
    public interface Listener {
        void onLobby(String hostName, String[] seats);

        /** The host doesn't let this phone join, see the REFUSED_ reasons of Frame */
        void onRefused(String reason);

        /** The game starts: open the table and connect it to getLocalPort(). Not onStart(): activities have that. */
        void onGameStart();

        /** The connection to the host is lost; it is being made again */
        void onLinkLost();

        void onLinkBack();

        /** The game is over for this phone: the host has ended it, or the connection couldn't be made again */
        void onEnded(String reason);
    }

    /** Makes a new connection to the host, the same way as the first */
    public interface Connector {
        Link connect() throws IOException;
    }

    public static final String ENDED_LOST = "lost";
    private static final long RECONNECT_MS = 5 * 60 * 1000, RETRY_MS = 2000;

    private final String name, version;
    private final Connector connector;
    private volatile Listener listener;
    private String token = "";
    private String hostName = "";
    private Link link;
    private boolean started, ended, reconnecting;
    private ServerSocket local;
    private Socket screen;
    private OutputStream screenOut;
    private int generation;

    public GuestSession(String name, String version, Connector connector) {
        this.name = name;
        this.version = version;
        this.connector = connector;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public String getName() {
        return name;
    }

    public synchronized String getHostName() {
        return hostName;
    }

    /** Connects and asks to join; blocks, so not on the main thread */
    public void connect() throws IOException {
        Link l = connector.connect();
        synchronized (this) {
            if (ended) {
                l.close();
                return;
            }
            link = l;
        }
        l.start(this);
        l.send(Frame.strings(Frame.Type.JOIN, name, version, token));
    }

    /** @return the port on this phone that the game screen connects to, once the game has started */
    public synchronized int getLocalPort() {
        return local == null ? 0 : local.getLocalPort();
    }

    public synchronized boolean isEnded() {
        return ended;
    }

    /** Leaves the game for good */
    public void leave() {
        Link l;
        synchronized (this) {
            if (ended)
                return;
            ended = true;
            l = link;
            link = null;
            closeScreen();
            closeLocal();
        }
        if (l != null) {
            l.send(Frame.strings(Frame.Type.BYE, Frame.BYE_LEFT));
            l.close();
        }
    }

    @Override
    public void onFrame(Link from, Frame frame) {
        Listener l = listener;
        try {
            switch (frame.type) {
            case WELCOME: {
                String[] fields = frame.strings();
                boolean back;
                synchronized (this) {
                    token = fields.length > 0 ? fields[0] : "";
                    hostName = fields.length > 1 ? fields[1] : "";
                    back = reconnecting;
                    reconnecting = false;
                    // After a lost connection the host has closed the seat's: the game screen connects again
                    if (started)
                        closeScreen();
                }
                if (back && l != null)
                    l.onLinkBack();
                break;
            }
            case LOBBY: {
                String[] fields = frame.strings();
                if (l != null && fields.length > 0) {
                    String[] seats = new String[fields.length - 1];
                    System.arraycopy(fields, 1, seats, 0, seats.length);
                    l.onLobby(fields[0], seats);
                }
                break;
            }
            case REFUSE: {
                String[] fields = frame.strings();
                synchronized (this) {
                    ended = true;
                }
                if (l != null)
                    l.onRefused(fields.length > 0 ? fields[0] : "");
                from.close();
                break;
            }
            case START: {
                boolean first;
                synchronized (this) {
                    first = !started;
                    if (first) {
                        started = true;
                        openLocal();
                    }
                }
                if (first && l != null)
                    l.onGameStart();
                break;
            }
            case DATA:
                write(frame.generation(), frame.content);
                break;
            case CLOSE:
                synchronized (this) {
                    if (frame.generation() == generation)
                        closeScreen();
                }
                break;
            case BYE: {
                String[] fields = frame.strings();
                end(fields.length > 0 ? fields[0] : Frame.BYE_ENDED);
                from.close();
                break;
            }
            default:
                break;
            }
        } catch (IOException e) {
            from.close();
        }
    }

    private void write(int gen, byte[] content) {
        OutputStream out;
        synchronized (this) {
            if (gen != generation || screenOut == null)
                return;
            out = screenOut;
        }
        try {
            out.write(content, 4, content.length - 4);
            out.flush();
        } catch (IOException e) {
            synchronized (this) {
                closeScreen();
            }
        }
    }

    @Override
    public void onClosed(Link closed) {
        synchronized (this) {
            if (closed != link || ended)
                return;
            link = null;
            closeScreen();
            reconnecting = true;
        }
        Listener l = listener;
        if (l != null)
            l.onLinkLost();
        Thread retry = new Thread(this::reconnect, "GuestSession reconnect");
        retry.setDaemon(true);
        retry.start();
    }

    private void reconnect() {
        long until = System.currentTimeMillis() + RECONNECT_MS;
        while (System.currentTimeMillis() < until) {
            synchronized (this) {
                if (ended || link != null)
                    return;
            }
            try {
                connect();
                return; // WELCOME follows, or REFUSE
            } catch (IOException e) {
                try {
                    Thread.sleep(RETRY_MS);
                } catch (InterruptedException e1) {
                    // try now
                }
            }
        }
        end(ENDED_LOST);
    }

    private void end(String reason) {
        synchronized (this) {
            if (ended)
                return;
            ended = true;
            closeScreen();
            closeLocal();
        }
        Listener l = listener;
        if (l != null)
            l.onEnded(reason);
    }

    /** The port that the game screen connects to; every connection gets a new generation */
    private void openLocal() {
        try {
            local = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            end(ENDED_LOST);
            return;
        }
        final ServerSocket server = local;
        Thread accept = new Thread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    s.setTcpNoDelay(true);
                    screenConnected(s);
                } catch (IOException e) {
                    return;
                }
            }
        }, "GuestSession accept");
        accept.setDaemon(true);
        accept.start();
    }

    private void screenConnected(Socket s) throws IOException {
        int gen;
        Link l;
        synchronized (this) {
            closeScreen();
            screen = s;
            screenOut = s.getOutputStream();
            gen = ++generation;
            l = link;
        }
        if (l != null)
            l.send(Frame.generation(Frame.Type.OPEN, gen, null, 0));
        final InputStream in = s.getInputStream();
        Thread reader = new Thread(() -> {
            byte[] buffer = new byte[16 * 1024];
            try {
                int read;
                while ((read = in.read(buffer)) > 0) {
                    Link current;
                    synchronized (this) {
                        if (gen != generation)
                            break;
                        current = link;
                    }
                    if (current != null)
                        current.send(Frame.generation(Frame.Type.DATA, gen, buffer, read));
                }
            } catch (IOException e) {
                // the game screen has closed its connection
            }
            Link current;
            synchronized (this) {
                current = gen == generation ? link : null;
                if (gen == generation)
                    closeScreen();
            }
            if (current != null)
                current.send(Frame.generation(Frame.Type.CLOSE, gen, null, 0));
        }, "GuestSession screen " + gen);
        reader.setDaemon(true);
        reader.start();
    }

    /** Ends the game screen's connection; it connects again if the game goes on. Holds the lock. */
    private void closeScreen() {
        if (screen != null) {
            try {
                screen.close();
            } catch (IOException e) {
                // closed anyway
            }
        }
        screen = null;
        screenOut = null;
    }

    private void closeLocal() {
        if (local != null) {
            try {
                local.close();
            } catch (IOException e) {
                // closed anyway
            }
        }
    }
}

package com.mehtank.androminion.netplay;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The host of a network game: the people on other phones join it, and in the game it connects each of them with
 * their seat in the engine on this phone. The engine's seats only listen on this phone; HostSession opens a connection
 * to a seat and passes its bytes on, unchanged, to the guest's phone and back.
 *
 * A guest's game screen can connect again (OPEN with a new generation), e.g. after the guest's phone lost the
 * connection. Then the old connection to the seat closes, the seat opens again on a new port (see RemotePlayer), and
 * the new connection goes there.
 */
public class HostSession implements Link.Listener {
    public interface Listener {
        /** Someone has joined or left the lobby */
        void onLobbyChanged();

        /** In the game: a guest's phone has lost the connection, or is back */
        void onGuestLost(String name);

        void onGuestBack(String name);
    }

    /** Finds a seat of the engine that waits for its person */
    public interface SeatFinder {
        /** @return the port of the seat of this person, or 0 if it isn't waiting (yet) */
        int openPort(String name);
    }

    /** A person on another phone */
    public static class Guest {
        public final String name;
        final String token;
        volatile Link link;
        /** The port of the seat, given when the engine made it; used once */
        int offeredPort;
        SeatPipe pipe;

        Guest(String name, String token) {
            this.name = name;
            this.token = token;
        }

        public boolean isConnected() {
            return link != null;
        }
    }

    private static final long FIND_SEAT_MS = 6 * 60 * 1000;
    private static final SecureRandom random = new SecureRandom();

    private final String hostName, version;
    private final int seats;
    private final Set<String> reservedNames = new HashSet<String>();
    private final List<Guest> guests = new ArrayList<Guest>();
    private final List<Link> joining = new ArrayList<Link>();
    private volatile Listener listener;
    private volatile SeatFinder finder;
    private boolean started, ended;
    /** When a saved game goes on: only its people can join, see setExpectedNames() */
    private List<String> expectedNames;

    /**
     * @param seats how many people can join
     * @param version the app's version: only the same version can join
     * @param reservedNames names nobody can take, such as those of the computer players
     */
    public HostSession(String hostName, int seats, String version, Collection<String> reservedNames) {
        this.hostName = hostName;
        this.seats = seats;
        this.version = version;
        for (String name : reservedNames)
            this.reservedNames.add(name.toLowerCase(Locale.ROOT));
        this.reservedNames.add(hostName.toLowerCase(Locale.ROOT));
    }

    /** Only if it is still this one: the game screen sets its own before the lobby is gone */
    public synchronized void removeListener(Listener listener) {
        if (this.listener == listener)
            this.listener = null;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setSeatFinder(SeatFinder finder) {
        this.finder = finder;
    }

    /** For a saved game that goes on: only the people of that game can join, with their names */
    public synchronized void setExpectedNames(List<String> names) {
        expectedNames = new ArrayList<String>(names);
    }

    public String getHostName() {
        return hostName;
    }

    public int getSeats() {
        return seats;
    }

    /** A new connection from a phone that wants to join */
    public void accept(Link link) {
        synchronized (this) {
            if (ended) {
                link.close();
                return;
            }
            joining.add(link);
        }
        link.start(this);
    }

    /** @return the names of the guests, in the order they joined */
    public synchronized List<String> getGuestNames() {
        List<String> names = new ArrayList<String>();
        for (Guest guest : guests)
            names.add(guest.name);
        return names;
    }

    public synchronized boolean isFull() {
        return guests.size() == seats;
    }

    public synchronized boolean isConnected(String name) {
        Guest guest = byName(name);
        return guest != null && guest.isConnected();
    }

    /** The game starts: the guests open their tables */
    public synchronized void start() {
        started = true;
        for (Guest guest : guests) {
            if (guest.link != null)
                guest.link.send(new Frame(Frame.Type.START, new byte[0]));
        }
    }

    public synchronized boolean isStarted() {
        return started;
    }

    /** The engine has made the seat of this guest; their game screen will connect to it */
    public synchronized void offerSeat(String name, int port) {
        Guest guest = byName(name);
        if (guest == null)
            return;
        guest.offeredPort = port;
        if (guest.pipe != null)
            guest.pipe.portFound(port);
    }

    /** Ends the game for everyone: the guests get BYE with this reason */
    public void end(String reason) {
        List<Link> links = new ArrayList<Link>();
        synchronized (this) {
            if (ended)
                return;
            ended = true;
            for (Guest guest : guests) {
                closePipe(guest);
                if (guest.link != null)
                    links.add(guest.link);
            }
            links.addAll(joining);
        }
        for (Link link : links) {
            link.send(Frame.strings(Frame.Type.BYE, reason));
            link.close();
        }
    }

    public synchronized boolean isEnded() {
        return ended;
    }

    @Override
    public void onFrame(Link link, Frame frame) {
        try {
            switch (frame.type) {
            case JOIN:
                join(link, frame.strings());
                break;
            case OPEN:
                open(link, frame.generation());
                break;
            case DATA:
                data(link, frame);
                break;
            case CLOSE:
                closed(link, frame.generation());
                break;
            case BYE:
                link.close();
                break;
            default:
                break; // the host doesn't get the others
            }
        } catch (IOException e) {
            link.close(); // a frame that makes no sense
        }
    }

    private void join(Link link, String[] fields) {
        String name = fields.length > 0 ? fields[0].trim() : "";
        String theirVersion = fields.length > 1 ? fields[1] : "";
        String token = fields.length > 2 ? fields[2] : "";
        boolean lobbyChanged = false;
        Guest back = null;
        synchronized (this) {
            joining.remove(link);
            if (!version.equals(theirVersion)) {
                refuse(link, Frame.REFUSED_VERSION);
                return;
            }
            Guest guest = token.isEmpty() ? null : byToken(token);
            if (guest == null && started)
                guest = byLostName(name); // their app was closed, and with it the token
            if (guest != null) {
                // The same person again, after they lost the connection. The connection to their seat ends, so that
                // the seat opens again for their game screen's new one.
                Link old = guest.link;
                guest.link = link;
                closePipe(guest);
                if (old != null && old != link)
                    old.close();
                link.send(Frame.strings(Frame.Type.WELCOME, guest.token, hostName));
                if (started) {
                    link.send(new Frame(Frame.Type.START, new byte[0]));
                    back = guest;
                } else {
                    lobbyChanged = true;
                }
            } else if (started) {
                refuse(link, Frame.REFUSED_STARTED);
                return;
            } else if (guests.size() >= seats) {
                refuse(link, Frame.REFUSED_FULL);
                return;
            } else if (expectedNames != null && !expectedNames.contains(name)) {
                // exactly as in the saved game: the engine knows its people by these names
                refuse(link, Frame.REFUSED_NOT_IN_GAME);
                return;
            } else if (name.isEmpty() || java.util.regex.Pattern.compile("[\\t\\n\\r|]").matcher(name).find() || isTaken(name)) {
                // also what can't be in a saved game, as on the start screen
                refuse(link, Frame.REFUSED_NAME);
                return;
            } else {
                guest = new Guest(name, newToken());
                guest.link = link;
                guests.add(guest);
                link.send(Frame.strings(Frame.Type.WELCOME, guest.token, hostName));
                lobbyChanged = true;
            }
            if (lobbyChanged)
                sendLobby();
        }
        Listener l = listener;
        if (l != null && lobbyChanged)
            l.onLobbyChanged();
        if (l != null && back != null)
            l.onGuestBack(back.name);
    }

    private void refuse(Link link, String reason) {
        link.send(Frame.strings(Frame.Type.REFUSE, reason));
        link.close();
    }

    private boolean isTaken(String name) {
        if (reservedNames.contains(name.toLowerCase(Locale.ROOT)))
            return true;
        for (Guest guest : guests) {
            if (guest.name.equalsIgnoreCase(name))
                return true;
        }
        return false;
    }

    /** Tells every guest who is in the game: the host's name, then a name or "" for each seat */
    private void sendLobby() {
        String[] lobby = new String[seats + 1];
        lobby[0] = hostName;
        for (int i = 0; i < seats; i++)
            lobby[i + 1] = i < guests.size() ? guests.get(i).name : "";
        Frame frame = Frame.strings(Frame.Type.LOBBY, lobby);
        for (Guest guest : guests) {
            if (guest.link != null)
                guest.link.send(frame);
        }
    }

    private synchronized void open(Link link, int generation) {
        Guest guest = byLink(link);
        if (guest == null || !started || ended)
            return;
        closePipe(guest);
        guest.pipe = new SeatPipe(guest, link, generation);
        int port = guest.offeredPort;
        guest.offeredPort = 0;
        guest.pipe.begin(port);
    }

    private void data(Link link, Frame frame) throws IOException {
        SeatPipe pipe;
        synchronized (this) {
            Guest guest = byLink(link);
            pipe = guest == null ? null : guest.pipe;
        }
        if (pipe != null && pipe.generation == frame.generation())
            pipe.write(frame.content, 4, frame.content.length - 4);
    }

    private synchronized void closed(Link link, int generation) {
        Guest guest = byLink(link);
        if (guest != null && guest.pipe != null && guest.pipe.generation == generation)
            closePipe(guest);
    }

    @Override
    public void onClosed(Link link) {
        boolean lobbyChanged = false;
        String lost = null;
        synchronized (this) {
            joining.remove(link);
            Guest guest = byLink(link);
            if (guest == null)
                return;
            guest.link = null;
            closePipe(guest);
            if (ended)
                return;
            if (started) {
                lost = guest.name;
            } else {
                guests.remove(guest);
                sendLobby();
                lobbyChanged = true;
            }
        }
        Listener l = listener;
        if (l != null && lobbyChanged)
            l.onLobbyChanged();
        if (l != null && lost != null)
            l.onGuestLost(lost);
    }

    private void closePipe(Guest guest) {
        if (guest.pipe != null) {
            guest.pipe.close();
            guest.pipe = null;
        }
    }

    private Guest byLink(Link link) {
        for (Guest guest : guests) {
            if (guest.link == link)
                return guest;
        }
        return null;
    }

    private Guest byName(String name) {
        for (Guest guest : guests) {
            if (guest.name.equals(name))
                return guest;
        }
        return null;
    }

    /** @return the guest of the game with this name whose connection has been lost, or null */
    private Guest byLostName(String name) {
        for (Guest guest : guests) {
            if (guest.link == null && guest.name.equals(name))
                return guest;
        }
        return null;
    }

    private Guest byToken(String token) {
        for (Guest guest : guests) {
            if (guest.token.equals(token))
                return guest;
        }
        return null;
    }

    private static String newToken() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        StringBuilder token = new StringBuilder();
        for (byte b : bytes)
            token.append(String.format("%02x", b & 0xFF));
        return token.toString();
    }

    /**
     * One connection of a guest's game screen to their seat: the bytes from the guest wait until the seat is found,
     * then both directions are passed on.
     */
    class SeatPipe {
        final Guest guest;
        final Link link;
        final int generation;
        private final ByteArrayOutputStream waiting = new ByteArrayOutputStream();
        private Socket socket;
        private OutputStream out;
        private volatile boolean closed;

        SeatPipe(Guest guest, Link link, int generation) {
            this.guest = guest;
            this.link = link;
            this.generation = generation;
        }

        /** @param port the seat's port if it is known, otherwise 0: then the seat finder looks for it */
        void begin(int port) {
            Thread thread = new Thread(() -> run(port), "SeatPipe " + guest.name + " " + generation);
            thread.setDaemon(true);
            thread.start();
        }

        private volatile int foundPort;

        void portFound(int port) {
            foundPort = port;
        }

        private void run(int port) {
            long until = System.currentTimeMillis() + FIND_SEAT_MS;
            while (port <= 0 && !closed && System.currentTimeMillis() < until) {
                port = foundPort;
                SeatFinder f = finder;
                if (port <= 0 && f != null)
                    port = f.openPort(guest.name);
                if (port <= 0)
                    sleep(400);
            }
            if (closed || port <= 0) {
                finish();
                return;
            }
            try {
                Socket s = new Socket(InetAddress.getLoopbackAddress(), port);
                s.setTcpNoDelay(true);
                synchronized (this) {
                    if (closed) {
                        s.close();
                        return;
                    }
                    socket = s;
                    out = s.getOutputStream();
                    out.write(waiting.toByteArray());
                    out.flush();
                    waiting.reset();
                }
                InputStream in = s.getInputStream();
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = in.read(buffer)) > 0)
                    link.send(Frame.generation(Frame.Type.DATA, generation, buffer, read));
            } catch (IOException e) {
                // the seat has closed the connection, or the guest's has ended
            }
            finish();
        }

        /** The connection has ended: the guest's game screen hears of it and connects again */
        private void finish() {
            boolean wasOpen = !closed;
            close();
            if (wasOpen)
                link.send(Frame.generation(Frame.Type.CLOSE, generation, null, 0));
        }

        synchronized void write(byte[] bytes, int offset, int length) {
            if (closed)
                return;
            try {
                if (out == null) {
                    waiting.write(bytes, offset, length);
                } else {
                    out.write(bytes, offset, length);
                    out.flush();
                }
            } catch (IOException e) {
                close();
            }
        }

        synchronized void close() {
            closed = true;
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException e) {
                    // closed anyway
                }
            }
        }

        private void sleep(long ms) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                // look again
            }
        }
    }
}

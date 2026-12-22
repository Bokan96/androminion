package com.mehtank.androminion.netplay;

import java.util.Timer;
import java.util.TimerTask;

/**
 * A connection between the host and one guest that carries frames: directly on the same network (TcpLink) or
 * through the relay on the internet (see RelayHost and RelayGuest). It sends PING when it has been quiet for a while,
 * and counts as lost when nothing has come for longer.
 */
public abstract class Link {
    public interface Listener {
        /** On the link's own thread, in the order the frames came */
        void onFrame(Link link, Frame frame);

        /** Once, when the link has ended, also when close() ended it */
        void onClosed(Link link);
    }

    static final long PING_MS = 10000, LOST_MS = 35000;
    private static final Timer timer = new Timer("Link pings", true);

    private Listener listener;
    private volatile long lastReceived = System.currentTimeMillis(), lastSent = 0;
    private volatile boolean closed;
    private TimerTask ping;

    /** Starts the link: from now on the listener gets its frames */
    public void start(Listener listener) {
        this.listener = listener;
        ping = new TimerTask() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                if (now - lastReceived > LOST_MS)
                    close();
                else if (now - lastSent > PING_MS)
                    send(new Frame(Frame.Type.PING, new byte[0]));
            }
        };
        timer.schedule(ping, PING_MS / 2, PING_MS / 2);
        open();
    }

    /** Starts receiving; frames go to received() */
    protected abstract void open();

    /** Sends the frame, or drops it if the link has ended */
    public final void send(Frame frame) {
        if (closed)
            return;
        lastSent = System.currentTimeMillis();
        transmit(frame);
    }

    protected abstract void transmit(Frame frame);

    /** For the subclasses: a frame has come */
    protected final void received(Frame frame) {
        lastReceived = System.currentTimeMillis();
        if (frame.type != Frame.Type.PING && !closed && listener != null)
            listener.onFrame(this, frame);
    }

    /** Ends the link. The listener hears of it once. */
    public final void close() {
        synchronized (this) {
            if (closed)
                return;
            closed = true;
        }
        if (ping != null)
            ping.cancel();
        shutDown();
        if (listener != null)
            listener.onClosed(this);
    }

    /** For the subclasses: the connection has ended from the other side or broken */
    protected final void lost() {
        close();
    }

    protected abstract void shutDown();

    public boolean isClosed() {
        return closed;
    }

    /** Where the link goes, for messages */
    public abstract String describe();
}

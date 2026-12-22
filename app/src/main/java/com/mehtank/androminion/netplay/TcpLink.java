package com.mehtank.androminion.netplay;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.LinkedBlockingQueue;

/** A link over a socket, for a game on the same network: the guest connects to the host's port. */
public class TcpLink extends Link {
    private static final int CONNECT_MS = 8000;
    private static final Frame STOP = new Frame(Frame.Type.BYE, new byte[0]);

    private final Socket socket;
    private final LinkedBlockingQueue<Frame> outgoing = new LinkedBlockingQueue<Frame>();

    public TcpLink(Socket socket) throws IOException {
        this.socket = socket;
        socket.setTcpNoDelay(true);
        socket.setKeepAlive(true);
    }

    /** Connects to a host; blocks, so not on the main thread */
    public static TcpLink connect(String host, int port) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), CONNECT_MS);
            return new TcpLink(socket);
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    @Override
    protected void open() {
        Thread reader = new Thread(() -> {
            try {
                DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                while (!isClosed())
                    received(Frame.read(in));
            } catch (IOException e) {
                // the other side has gone
            }
            lost();
        }, "TcpLink read " + describe());
        reader.setDaemon(true);
        reader.start();

        Thread writer = new Thread(() -> {
            try {
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
                while (true) {
                    Frame frame = outgoing.take();
                    if (frame == STOP)
                        break;
                    frame.write(out);
                    if (outgoing.isEmpty())
                        out.flush();
                }
                out.flush();
            } catch (IOException | InterruptedException e) {
                lost();
            }
        }, "TcpLink write " + describe());
        writer.setDaemon(true);
        writer.start();
    }

    @Override
    protected void transmit(Frame frame) {
        outgoing.offer(frame);
    }

    @Override
    protected void shutDown() {
        outgoing.offer(STOP);
        // A BYE that is still waiting goes out before the socket closes
        new Thread(() -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                // close now
            }
            try {
                socket.close();
            } catch (IOException e) {
                // closed anyway
            }
        }, "TcpLink close").start();
    }

    @Override
    public String describe() {
        return socket.getInetAddress() == null ? "?" : socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }
}

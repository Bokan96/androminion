package com.mehtank.androminion.netplay;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * The host's port for phones on the same network (Wi-Fi or the host's hotspot). Every connection becomes a TcpLink
 * of the host's session. It tries the same port every time, so that it can be typed, and else any free one.
 */
public class LanServer {
    public static final int PREFERRED_PORT = 47610;

    private final ServerSocket server;

    public LanServer(final HostSession session) throws IOException {
        ServerSocket s;
        try {
            s = new ServerSocket(PREFERRED_PORT);
        } catch (IOException e) {
            s = new ServerSocket(0);
        }
        server = s;
        Thread accept = new Thread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket socket = server.accept();
                    session.accept(new TcpLink(socket));
                } catch (IOException e) {
                    if (server.isClosed())
                        return;
                }
            }
        }, "LanServer");
        accept.setDaemon(true);
        accept.start();
    }

    public int getPort() {
        return server.getLocalPort();
    }

    public void close() {
        try {
            server.close();
        } catch (IOException e) {
            // closed anyway
        }
    }
}

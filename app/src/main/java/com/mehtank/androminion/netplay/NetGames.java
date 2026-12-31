package com.mehtank.androminion.netplay;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Map;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

/**
 * Games on the same network: the host announces its game, and the Join screen finds it, with Android's network
 * service discovery (mDNS). Some networks, such as guest Wi-Fi, don't pass it on; then "Join by address" helps.
 */
public final class NetGames {
    private NetGames() {
    }

    static final String SERVICE_TYPE = "_androminion._tcp";

    /** A game found on the network */
    public static class Game {
        public final String key, hostName, address;
        public final int port;

        Game(String key, String hostName, String address, int port) {
            this.key = key;
            this.hostName = hostName;
            this.address = address;
            this.port = port;
        }
    }

    public interface Listener {
        /** On the main thread */
        void onFound(Game game);

        /** On the main thread: the game with this key is gone */
        void onLost(String key);
    }

    /** The announcement of the hosted game, until stop() */
    public static class Announcement {
        private final NsdManager manager;
        private final NsdManager.RegistrationListener listener;

        Announcement(NsdManager manager, NsdManager.RegistrationListener listener) {
            this.manager = manager;
            this.listener = listener;
        }

        public void stop() {
            try {
                manager.unregisterService(listener);
            } catch (RuntimeException e) {
                // not registered (any more)
            }
        }
    }

    /** Announces the game; failing quietly, since "Join by address" works without it */
    static Announcement announce(Context context, String hostName, int port, int seats) {
        NsdManager manager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
        if (manager == null)
            return null;
        NsdServiceInfo info = new NsdServiceInfo();
        info.setServiceName("Cherry Realms " + hostName);
        info.setServiceType(SERVICE_TYPE);
        info.setPort(port);
        info.setAttribute("host", hostName);
        info.setAttribute("v", NetPlay.version(context));
        NsdManager.RegistrationListener listener = new NsdManager.RegistrationListener() {
            @Override
            public void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
            }

            @Override
            public void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
            }

            @Override
            public void onServiceRegistered(NsdServiceInfo serviceInfo) {
            }

            @Override
            public void onServiceUnregistered(NsdServiceInfo serviceInfo) {
            }
        };
        try {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener);
        } catch (RuntimeException e) {
            return null;
        }
        return new Announcement(manager, listener);
    }

    /** Looks for games until stop() */
    public static class Discovery {
        private final NsdManager manager;
        private final Listener listener;
        private final Handler main = new Handler(Looper.getMainLooper());
        private final ArrayDeque<NsdServiceInfo> toResolve = new ArrayDeque<NsdServiceInfo>();
        private final WifiManager.MulticastLock lock;
        private boolean resolving, stopped;

        private final NsdManager.DiscoveryListener discovery = new NsdManager.DiscoveryListener() {
            @Override
            public void onStartDiscoveryFailed(String serviceType, int errorCode) {
            }

            @Override
            public void onStopDiscoveryFailed(String serviceType, int errorCode) {
            }

            @Override
            public void onDiscoveryStarted(String serviceType) {
            }

            @Override
            public void onDiscoveryStopped(String serviceType) {
            }

            @Override
            public void onServiceFound(NsdServiceInfo serviceInfo) {
                synchronized (Discovery.this) {
                    toResolve.add(serviceInfo);
                }
                resolveNext();
            }

            @Override
            public void onServiceLost(NsdServiceInfo serviceInfo) {
                final String key = serviceInfo.getServiceName();
                main.post(() -> {
                    if (!stopped)
                        listener.onLost(key);
                });
            }
        };

        Discovery(Context context, Listener listener) {
            this.manager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
            this.listener = listener;
            WifiManager wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            lock = wifi == null ? null : wifi.createMulticastLock("androminion-join");
            if (lock != null) {
                lock.setReferenceCounted(false);
                lock.acquire();
            }
            if (manager != null) {
                try {
                    manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discovery);
                } catch (RuntimeException e) {
                    // no discovery on this phone; "Join by address" still works
                }
            }
        }

        /** Resolves one service at a time: older versions of Android fail with more */
        private void resolveNext() {
            NsdServiceInfo next;
            synchronized (this) {
                if (resolving || stopped || toResolve.isEmpty())
                    return;
                resolving = true;
                next = toResolve.poll();
            }
            try {
                manager.resolveService(next, new NsdManager.ResolveListener() {
                    @Override
                    public void onResolveFailed(NsdServiceInfo serviceInfo, int errorCode) {
                        done();
                    }

                    @Override
                    public void onServiceResolved(NsdServiceInfo info) {
                        if (info.getHost() != null) {
                            Map<String, byte[]> attributes = info.getAttributes();
                            byte[] host = attributes == null ? null : attributes.get("host");
                            String hostName = host == null ? info.getServiceName() : new String(host, StandardCharsets.UTF_8);
                            final Game game = new Game(info.getServiceName(), hostName, info.getHost().getHostAddress(), info.getPort());
                            main.post(() -> {
                                if (!stopped)
                                    listener.onFound(game);
                            });
                        }
                        done();
                    }
                });
            } catch (RuntimeException e) {
                done();
            }
        }

        private void done() {
            synchronized (this) {
                resolving = false;
            }
            resolveNext();
        }

        public void stop() {
            synchronized (this) {
                stopped = true;
                toResolve.clear();
            }
            if (manager != null) {
                try {
                    manager.stopServiceDiscovery(discovery);
                } catch (RuntimeException e) {
                    // not discovering (any more)
                }
            }
            if (lock != null && lock.isHeld())
                lock.release();
        }
    }

    public static Discovery discover(Context context, Listener listener) {
        return new Discovery(context, listener);
    }
}

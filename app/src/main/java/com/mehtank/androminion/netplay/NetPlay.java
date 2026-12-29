package com.mehtank.androminion.netplay;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import com.mehtank.androminion.BuildConfig;
import com.mehtank.androminion.server.DominionServer;
import com.mehtank.androminion.server.GuestService;

/**
 * The network game of this phone, if there is one: as the host or as a guest. It lives as long as the app, so that the
 * lobby, the game screen and the menu share it.
 */
public final class NetPlay {
    private NetPlay() {
    }

    /** In the start command: a seat for a person on another phone, see the lobby */
    public static final String NETWORK_PLAYER = "Network Player";
    /** GameActivity: the names of the people on other phones (on the host) */
    public static final String EXTRA_GUESTS = "networkGuests";
    /** GameActivity: this phone is a guest of a network game */
    public static final String EXTRA_GUEST = "networkGuest";

    private static HostSession host;
    private static LanServer lan;
    private static NetGames.Announcement announcement;
    private static Relay.Host relay;
    private static GuestSession guest;
    private static Context app;

    /** @return the relay's address, or "" if this version of the app has none */
    public static String relayUrl() {
        return BuildConfig.RELAY_URL;
    }

    /** @return what has to be the same on every phone of a game: the app's version and build */
    public static String version(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName + "/" + info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    /** @return how many seats of the start command are for people on other phones */
    /**
     * @return what starts a game with this command: the lobby if people on other phones play, which then opens the
     *         game screen, or else the game screen
     */
    public static android.content.Intent startIntent(Context context, java.util.ArrayList<String> command) {
        Class<?> screen = countNetworkSeats(command) > 0 ? com.mehtank.androminion.activities.HostLobbyActivity.class
                : com.mehtank.androminion.activities.GameActivity.class;
        return new android.content.Intent(context, screen).putStringArrayListExtra("command", command);
    }

    public static int countNetworkSeats(Collection<String> command) {
        int count = 0;
        for (String arg : command) {
            if (NETWORK_PLAYER.equals(arg))
                count++;
        }
        return count;
    }

    /**
     * Opens the game on this phone for the others: on the network, where the Join screen finds it, and in a room of
     * the relay if there is one (see startRelay()). The engine keeps running when the app is in the background.
     */
    public static synchronized HostSession startHosting(Context context, String hostName, int seats,
            Collection<String> reservedNames) throws IOException {
        stopHosting(Frame.BYE_ENDED);
        Context app = context.getApplicationContext();
        host = new HostSession(hostName, seats, version(app), reservedNames);
        lan = new LanServer(host);
        announcement = NetGames.announce(app, hostName, lan.getPort(), seats);
        app.startService(new Intent(app, DominionServer.class).setAction(DominionServer.ACTION_HOST));
        return host;
    }

    /** Makes a room of the relay for the host; blocks, so not on the main thread. @return its code */
    public static String startRelay() throws IOException {
        HostSession session;
        synchronized (NetPlay.class) {
            session = host;
        }
        if (session == null || relayUrl().isEmpty())
            throw new IOException("No relay");
        Relay.Room room = Relay.createRoom(relayUrl());
        synchronized (NetPlay.class) {
            if (host != session)
                throw new IOException("The game has ended");
            relay = new Relay.Host(relayUrl(), room, session);
        }
        return room.code;
    }

    public static synchronized HostSession host() {
        return host;
    }

    /** @return the invitation to the game with this code, see InviteActivity */
    public static String inviteLink(String code) {
        return relayUrl() + "/join/" + code;
    }

    /** @return the relay's code of the hosted game, or null */
    public static synchronized String relayCode() {
        return relay == null ? null : relay.getCode();
    }

    /** Ends the hosted game for everyone */
    public static void stopHosting(String reason) {
        HostSession session;
        LanServer server;
        NetGames.Announcement shown;
        Relay.Host room;
        synchronized (NetPlay.class) {
            session = host;
            server = lan;
            shown = announcement;
            room = relay;
            host = null;
            lan = null;
            announcement = null;
            relay = null;
        }
        if (shown != null)
            shown.stop();
        if (server != null)
            server.close();
        if (session != null)
            session.end(reason);
        if (room != null)
            room.close();
    }

    /** Stops keeping the engine in the foreground, once the hosted game is over */
    public static void hostingDone(Context context) {
        Context app = context.getApplicationContext();
        app.startService(new Intent(app, DominionServer.class).setAction(DominionServer.ACTION_HOSTING_DONE));
    }

    public static synchronized GuestSession guest() {
        return guest;
    }

    /** This phone joins a game. The app keeps running in the background until it leaves, see GuestService. */
    public static synchronized void setGuest(Context context, GuestSession session) {
        if (guest != null && guest != session)
            guest.leave();
        guest = session;
        app = context.getApplicationContext();
        showGuestNotification();
    }

    /** Also again when the person has allowed notifications in the meantime */
    public static synchronized void showGuestNotification() {
        if (guest == null || app == null)
            return;
        try {
            app.startService(new Intent(app, GuestService.class));
        } catch (IllegalStateException e) {
            // Android doesn't allow it from the background: the game works without
        }
    }

    /** The network game is over for this guest, even if the scores are still on the screen */
    public static synchronized void guestDone() {
        if (app != null)
            app.stopService(new Intent(app, GuestService.class));
    }

    /** @return whether this phone is in a network game, as the host or as a guest */
    public static synchronized boolean isPlaying() {
        return host != null || guest != null && !guest.isEnded();
    }

    /** Leaves the game this phone has joined */
    public static void leaveGuest() {
        GuestSession session;
        synchronized (NetPlay.class) {
            session = guest;
            guest = null;
            guestDone();
        }
        if (session != null)
            session.leave();
    }

    /** @return this phone's address on the Wi-Fi or its hotspot, for "Join by address", or null */
    public static String localAddress() {
        try {
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            String fallback = null;
            for (NetworkInterface ni : interfaces) {
                if (!ni.isUp() || ni.isLoopback())
                    continue;
                for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (!(address instanceof Inet4Address) || !address.isSiteLocalAddress())
                        continue;
                    String name = ni.getName();
                    // Wi-Fi and the hotspot first, mobile data last
                    if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan"))
                        return address.getHostAddress();
                    if (fallback == null)
                        fallback = address.getHostAddress();
                }
            }
            return fallback;
        } catch (Exception e) {
            return null;
        }
    }

    public static synchronized int lanPort() {
        return lan == null ? 0 : lan.getPort();
    }
}

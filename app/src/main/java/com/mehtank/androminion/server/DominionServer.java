package com.mehtank.androminion.server;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;

import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.core.VDomServer;
import com.vdom.players.VDomPlayerBill;
import com.vdom.players.VDomPlayerChuck;
import com.vdom.players.VDomPlayerDrew;
import com.vdom.players.VDomPlayerEarl;
import com.vdom.players.VDomPlayerGus;
import com.vdom.players.VDomPlayerMary;
import com.vdom.players.VDomPlayerOtto;
import com.vdom.players.VDomPlayerPatrick;
import com.vdom.players.VDomPlayerSarah;
import com.vdom.players.VDomPlayerVera;

import android.app.Service;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Binder;
import android.os.IBinder;
import android.util.Log;

import com.mehtank.androminion.R;

public class DominionServer extends Service {
    private static final String TAG = "DominionServer";

    VDomServer vds;
    private final static String stopped = "Server stopped";

    /** While this phone hosts a network game, the engine runs in the foreground, with a notification */
    public static final String ACTION_HOST = "com.mehtank.androminion.HOST";
    public static final String ACTION_HOSTING_DONE = "com.mehtank.androminion.HOSTING_DONE";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_HOST.equals(action)) {
            GameNotifications.keepRunning(this, R.string.network_hosting_text);
        } else if (ACTION_HOSTING_DONE.equals(action)) {
            stopForeground(true);
            stopSelf(); // when no screen is bound to it any more
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        // The activity talks to the server over a socket. It only binds to keep the server running.
        return new Binder();
    }

    /** Dark mode or another text size, for example: Android then goes back to the phone's language */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ThemeSetter.setLanguage(this);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!test().equals(stopped))
            return;
        
        ThemeSetter.setLanguage(this);

        Strings.initContext(this);
        VDomServer.main(new String[]{
                "Drew (AI)", VDomPlayerDrew.class.getName(),
                "Earl (AI)", VDomPlayerEarl.class.getName(),
                "Mary (AI)", VDomPlayerMary.class.getName(),
                "Bakula (AI)", VDomPlayerChuck.class.getName(),
                "Sarah (AI)", VDomPlayerSarah.class.getName(),
                "Patrick (AI)", VDomPlayerPatrick.class.getName(),
                "Bill (AI)", VDomPlayerBill.class.getName(),
                "Vera (AI)", VDomPlayerVera.class.getName(),
                "Otto (AI)", VDomPlayerOtto.class.getName(),
                "Gus (AI)", VDomPlayerGus.class.getName(),
                // "-debug"
        });
        vds = VDomServer.me;
    }

    @Override
    public void onDestroy() {
        if (vds != null)
            try {
                vds.quit();
            } catch (NullPointerException e) {
                // whatever.
            }
        vds = null;
        super.onDestroy();
    }

    String test() {
        if (vds == null)
            return stopped;

        int port = vds.getPort();
        if (port == 0)
            return stopped;

        String host = getLocalIpAddress();
        return "Server started on " + (host == null ? "localhost" : host) + ":" + port;
    }

    public String getLocalIpAddress() {
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
                 en.hasMoreElements();) {
                NetworkInterface intf = en.nextElement();
                for (Enumeration<InetAddress> enumIpAddr = intf.getInetAddresses();
                     enumIpAddr.hasMoreElements();) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!inetAddress.isLoopbackAddress()) {
                        return inetAddress.getHostAddress().toString();
                    }
                }
            }
        } catch (SocketException ex) {
            Log.e("DroidServer", ex.toString());
        }
        return null;
    }

}

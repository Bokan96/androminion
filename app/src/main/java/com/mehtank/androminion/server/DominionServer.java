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

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Build;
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
    private static final String CHANNEL = "hosting";
    private static final int NOTIFICATION = 1;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_HOST.equals(action)) {
            startHosting();
        } else if (ACTION_HOSTING_DONE.equals(action)) {
            stopForeground(true);
            stopSelf(); // when no screen is bound to it any more
        }
        return START_NOT_STICKY;
    }

    /** Android doesn't stop the engine while the host looks at another app. Fails quietly: the game works without. */
    private void startHosting() {
        try {
            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= 26) {
                if (manager.getNotificationChannel(CHANNEL) == null)
                    manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                            getString(R.string.network_hosting_channel), NotificationManager.IMPORTANCE_LOW));
                builder = new Notification.Builder(this, CHANNEL);
            } else {
                builder = new Notification.Builder(this);
            }
            Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (open != null) {
                open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                builder.setContentIntent(PendingIntent.getActivity(this, 0, open,
                        Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
            }
            Notification notification = builder.setSmallIcon(R.drawable.ic_stat_cards)
                    .setContentTitle(getString(R.string.network_hosting_title))
                    .setContentText(getString(R.string.network_hosting_text))
                    .setOngoing(true).build();
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(NOTIFICATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else
                startForeground(NOTIFICATION, notification);
        } catch (RuntimeException e) {
            Log.w(TAG, "Can't keep the engine in the foreground", e);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        // The activity talks to the server over a socket. It only binds to keep the server running.
        return new Binder();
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
                "Chuck (AI)", VDomPlayerChuck.class.getName(),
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

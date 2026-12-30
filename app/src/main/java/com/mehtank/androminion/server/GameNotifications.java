package com.mehtank.androminion.server;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.util.Log;

import com.mehtank.androminion.R;

/**
 * The notifications of a network game: a quiet one that stays while the game runs, so that Android doesn't stop the app
 * in the background, and one with a sound when the game waits for this person and the table isn't on the screen. Also one
 * after an update.
 * Everything fails quietly: the game works without them.
 */
public final class GameNotifications {
    private static final String TAG = "GameNotifications";
    private static final String CHANNEL_RUNNING = "hosting";
    private static final String CHANNEL_WAITING = "waiting";
    private static final int RUNNING = 1;
    private static final int WAITING = 2;
    private static final String CHANNEL_UPDATED = "updated";
    private static final int UPDATED = 3;

    private GameNotifications() {
    }

    /** Keeps a service, and with it the app, running in the foreground with the quiet notification */
    static void keepRunning(Service service, int text) {
        try {
            Notification notification = builder(service, CHANNEL_RUNNING, R.string.network_hosting_channel, NotificationManager.IMPORTANCE_LOW)
                    .setContentTitle(service.getString(R.string.network_hosting_title))
                    .setContentText(service.getString(text))
                    .setOngoing(true).build();
            if (Build.VERSION.SDK_INT >= 29)
                service.startForeground(RUNNING, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else
                service.startForeground(RUNNING, notification);
        } catch (RuntimeException e) {
            Log.w(TAG, "Can't keep the game in the foreground", e);
        }
    }

    /** With a sound: the game waits for this person, e.g. because it is their turn */
    public static void showWaiting(Context context, int title) {
        try {
            Notification.Builder builder = builder(context, CHANNEL_WAITING, R.string.waiting_channel, NotificationManager.IMPORTANCE_HIGH)
                    .setContentTitle(context.getString(title))
                    .setContentText(context.getString(R.string.waiting_text))
                    .setAutoCancel(true);
            if (Build.VERSION.SDK_INT < 26)
                builder.setDefaults(Notification.DEFAULT_ALL).setPriority(Notification.PRIORITY_HIGH);
            manager(context).notify(WAITING, builder.build());
        } catch (RuntimeException e) {
            Log.w(TAG, "Can't show that the game waits", e);
        }
    }

    public static void hideWaiting(Context context) {
        manager(context).cancel(WAITING);
    }

    /** Without a sound: the app has updated itself, which has closed it */
    public static void showUpdated(Context context, String version) {
        try {
            manager(context).notify(UPDATED, builder(context, CHANNEL_UPDATED, R.string.update_channel, NotificationManager.IMPORTANCE_LOW)
                    .setContentTitle(context.getString(R.string.update_done, version))
                    .setContentText(context.getString(R.string.update_done_text))
                    .setAutoCancel(true).build());
        } catch (RuntimeException e) {
            Log.w(TAG, "Can't show that the app is updated", e);
        }
    }

    public static void hideUpdated(Context context) {
        manager(context).cancel(UPDATED);
    }

    private static NotificationManager manager(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    /** A tap opens the app as it is, like its icon does: with the table, or the lobby, on top */
    private static Notification.Builder builder(Context context, String channel, int channelName, int importance) {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            // Again each time: the channel's name follows the language of the app
            manager(context).createNotificationChannel(new NotificationChannel(channel, context.getString(channelName), importance));
            builder = new Notification.Builder(context, channel);
        } else {
            builder = new Notification.Builder(context);
        }
        Intent open = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (open != null) {
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            builder.setContentIntent(PendingIntent.getActivity(context, 0, open,
                    Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        }
        return builder.setSmallIcon(R.drawable.ic_stat_cards);
    }
}

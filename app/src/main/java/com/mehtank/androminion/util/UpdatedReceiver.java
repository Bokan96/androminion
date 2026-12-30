package com.mehtank.androminion.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.mehtank.androminion.BuildConfig;
import com.mehtank.androminion.server.GameNotifications;

/** Android starts the new version for this after an update: installing it has closed the app, a notification opens it again */
public class UpdatedReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))
            return;
        Updates.removeDownloads(context);
        GameNotifications.showUpdated(context, BuildConfig.VERSION_NAME);
    }
}

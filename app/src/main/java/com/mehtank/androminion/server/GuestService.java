package com.mehtank.androminion.server;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * While this phone is a guest of a network game, this keeps the app running in the background: otherwise Android soon
 * freezes it, the connection is lost, and nothing can say that it's this person's turn. See NetPlay.setGuest().
 */
public class GuestService extends Service {
    @Override
    public void onCreate() {
        super.onCreate();
        ThemeSetter.setLanguage(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        GameNotifications.keepRunning(this, R.string.network_guest_text);
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

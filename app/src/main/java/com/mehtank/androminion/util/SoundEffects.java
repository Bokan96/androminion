package com.mehtank.androminion.util;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;

/**
 * The sounds of the game and of the buttons on all other screens. They are loaded while a screen of the app is open, see
 * Screens. The game keeps them from its beginning to its end, also behind other apps.
 */
public class SoundEffects {
    private static final String TAG = "SoundEffects";

    public enum Sound {
        /** The player selects a card, or presses a button outside of the game */
        SELECT(R.raw.sfx_select, 30),
        PLAY(R.raw.sfx_play, 90),
        /** The player plays Treasures, usually many at once */
        COINS(R.raw.sfx_coins, 400),
        GAIN(R.raw.sfx_gain, 150),
        BUY(R.raw.sfx_buy, 300),
        TRASH(R.raw.sfx_trash, 300),
        SHUFFLE(R.raw.sfx_shuffle, 1000),
        /** Somebody attacks the player */
        ATTACK(R.raw.sfx_attack, 500),
        TURN(R.raw.sfx_turn, 500),
        WIN(R.raw.sfx_win, 0),
        LOSE(R.raw.sfx_lose, 0),
        /** An achievement is unlocked: its seal is pressed on, then small bells */
        ACHIEVEMENT(R.raw.sfx_achievement, 0);

        private final int file;
        /** When the same thing happens several times within this time, it's only heard once */
        private final int pause;
        private int id;
        private long lastPlayed;

        Sound(int file, int pause) {
            this.file = file;
            this.pause = pause;
        }
    }

    private static SoundPool pool;
    private static int users;

    public static synchronized void open(Context context) {
        users++;
        if (pool != null)
            return;
        pool = new SoundPool.Builder().setMaxStreams(5)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        for (Sound sound : Sound.values())
            sound.id = pool.load(context.getApplicationContext(), sound.file, 1); // in the background
    }

    public static synchronized void close() {
        users--;
        if (users > 0 || pool == null)
            return;
        pool.release();
        pool = null;
    }

    /** Keeps the sounds loaded for every screen, and lets the volume keys change their volume */
    static class Screens implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityCreated(@NonNull Activity activity, Bundle savedInstanceState) {
            activity.setVolumeControlStream(AudioManager.STREAM_MUSIC);
        }

        @Override
        public void onActivityStarted(@NonNull Activity activity) {
            open(activity);
        }

        @Override
        public void onActivityStopped(@NonNull Activity activity) {
            close();
        }

        @Override public void onActivityResumed(@NonNull Activity activity) {}
        @Override public void onActivityPaused(@NonNull Activity activity) {}
        @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
        @Override public void onActivityDestroyed(@NonNull Activity activity) {}
    }

    public static boolean isOn(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean("sound_effects", true);
    }

    /**
     * Plays the sound of a button, except in the game, where cards and buttons have sounds of their own.
     *
     * @return false if there was none, so that the phone can play its sound for buttons
     */
    public static boolean click(Context context) {
        for (Context c = context; c instanceof ContextWrapper; c = ((ContextWrapper) c).getBaseContext()) {
            if (c instanceof GameActivity)
                return false;
        }
        if (!isOn(context))
            return false;
        play(context, Sound.SELECT);
        return true;
    }

    /**
     * Sets what happens after a tap on a view that isn't a button but works like one, with the same sound.
     *
     * @param listener null for a view that does something on its own
     */
    public static void setOnClickListener(View view, View.OnClickListener listener) {
        view.setSoundEffectsEnabled(!isOn(view.getContext())); // not the phone's sound as well
        view.setOnClickListener(v -> {
            click(v.getContext());
            if (listener != null)
                listener.onClick(v);
        });
    }

    /** Plays the sound, unless the player has turned sounds off. */
    public static synchronized void play(Context context, Sound sound) {
        if (pool == null || !isOn(context))
            return;
        long now = System.currentTimeMillis();
        if (now - sound.lastPlayed < sound.pause)
            return;
        sound.lastPlayed = now;

        float volume = PreferenceManager.getDefaultSharedPreferences(context).getInt("sound_volume", 70) / 100f;
        volume *= volume; // half way on the slider should sound half as loud
        // Two cards never sound exactly the same
        float speed = sound == Sound.PLAY || sound == Sound.GAIN ? 0.94f + (float) Math.random() * 0.12f : 1;
        Log.v(TAG, sound + " " + volume);
        pool.play(sound.id, volume, volume, sound.ordinal(), 0, speed);
    }
}

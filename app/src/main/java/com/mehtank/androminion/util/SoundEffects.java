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
 * They are heard at once: the files begin without a silence and have 48 kHz, the rate of nearly all phones. Android
 * plays other rates, and so other speeds, with a delay.
 */
public class SoundEffects {
    private static final String TAG = "SoundEffects";

    public enum Sound {
        /** The player selects a card, or presses a button outside of the game */
        SELECT(30, R.raw.sfx_select),
        /** Two cards never sound exactly the same: three pitches */
        PLAY(90, R.raw.sfx_play, R.raw.sfx_play_2, R.raw.sfx_play_3),
        /** The player plays Treasures, usually many at once */
        COINS(400, R.raw.sfx_coins),
        GAIN(150, R.raw.sfx_gain, R.raw.sfx_gain_2, R.raw.sfx_gain_3),
        BUY(300, R.raw.sfx_buy),
        TRASH(300, R.raw.sfx_trash),
        SHUFFLE(1000, R.raw.sfx_shuffle),
        /** Somebody attacks the player */
        ATTACK(500, R.raw.sfx_attack),
        TURN(500, R.raw.sfx_turn),
        WIN(0, R.raw.sfx_win),
        LOSE(0, R.raw.sfx_lose),
        /** An achievement is unlocked: its seal is pressed on after 100 ms, as on the screen, then small bells */
        ACHIEVEMENT(0, R.raw.sfx_achievement);

        /** One of them is played */
        private final int[] files, ids;
        /** When the same thing happens several times within this time, it's only heard once */
        private final int pause;
        private long lastPlayed;

        Sound(int pause, int... files) {
            this.pause = pause;
            this.files = files;
            ids = new int[files.length];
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
        for (Sound sound : Sound.values()) {
            for (int i = 0; i < sound.files.length; i++)
                sound.ids[i] = pool.load(context.getApplicationContext(), sound.files[i], 1); // in the background
        }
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
        Log.v(TAG, sound + " " + volume);
        pool.play(sound.ids[(int) (Math.random() * sound.ids.length)], volume, volume, sound.ordinal(), 0, 1);
    }
}

package com.mehtank.androminion.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.Log;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * The sounds of the game. Screens that play sounds call open() when they start and close() when they end.
 */
public class SoundEffects {
    private static final String TAG = "SoundEffects";

    public enum Sound {
        /** The player selects a card */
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
        LOSE(R.raw.sfx_lose, 0);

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

    /** Plays the sound, unless the player has turned sounds off. */
    public static synchronized void play(Context context, Sound sound) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (pool == null || !prefs.getBoolean("sound_effects", true))
            return;
        long now = System.currentTimeMillis();
        if (now - sound.lastPlayed < sound.pause)
            return;
        sound.lastPlayed = now;

        float volume = prefs.getInt("sound_volume", 70) / 100f;
        volume *= volume; // half way on the slider should sound half as loud
        // Two cards never sound exactly the same
        float speed = sound == Sound.PLAY || sound == Sound.GAIN ? 0.94f + (float) Math.random() * 0.12f : 1;
        Log.v(TAG, sound + " " + volume);
        pool.play(sound.id, volume, volume, sound.ordinal(), 0, speed);
    }
}

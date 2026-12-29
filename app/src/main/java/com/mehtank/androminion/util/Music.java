package com.mehtank.androminion.util;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * The quiet music in the background. It plays while a screen of the app is open, also from one screen to the next, and
 * stops behind other apps. The pieces take turns, with a pause between them; which one comes first is random. It never
 * interrupts what another app plays, such as the player's own music.
 */
public class Music implements Application.ActivityLifecycleCallbacks, SharedPreferences.OnSharedPreferenceChangeListener,
        AudioManager.OnAudioFocusChangeListener {
    private static final String TAG = "Music";
    public static final String ON_PREF = "music", VOLUME_PREF = "music_volume";
    public static final int DEFAULT_VOLUME = 50;
    /** Both by RandomMind, CC0: The Old Tower Inn, The Bard's Tale */
    private static final int[] PIECES = { R.raw.music_inn, R.raw.music_bard };
    private static final int FADE_IN_MS = 2500, FADE_OUT_MS = 350, STEP_MS = 40;
    /** Between two pieces */
    private static final int PAUSE_MS = 12000;
    /** While another app says something, such as a navigation app */
    private static final float DUCKED = 0.3f;

    private final Context context;
    private final SharedPreferences prefs;
    private final AudioManager audio;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final AudioAttributes ATTRIBUTES = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build();

    private int piece = (int) (Math.random() * PIECES.length);
    /** Has the piece that plays or was stopped, or null between two pieces */
    private MediaPlayer player;
    private boolean prepared;
    /** The screens of the app that can be seen */
    private int screens;
    /** From 0 to 1: how far the music has been faded in, and where that goes */
    private float fade, fadeTo;
    private boolean hasFocus, ducked;

    public Music(Context context) {
        this.context = context.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(this.context);
        audio = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    private boolean isWanted() {
        return screens > 0 && prefs.getBoolean(ON_PREF, true);
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        screens++; // the next screen starts before the last one stops
        if (screens == 1)
            start();
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        screens--;
        if (screens == 0)
            stop();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (ON_PREF.equals(key)) {
            if (isWanted())
                start();
            else
                stop();
        } else if (VOLUME_PREF.equals(key)) {
            setVolume();
        }
    }

    /** Goes on where it stopped, or begins */
    private void start() {
        if (!isWanted() || !takeFocus())
            return;
        fadeTo = 1;
        if (player == null)
            open();
        else if (prepared)
            play();
    }

    private void open() {
        MediaPlayer next = new MediaPlayer();
        try (AssetFileDescriptor file = context.getResources().openRawResourceFd(PIECES[piece])) {
            next.setAudioAttributes(ATTRIBUTES);
            next.setDataSource(file.getFileDescriptor(), file.getStartOffset(), file.getLength());
        } catch (Exception e) {
            Log.w(TAG, "can't open the music", e);
            next.release();
            return;
        }
        next.setOnPreparedListener(p -> {
            prepared = true;
            if (isWanted() && hasFocus)
                play();
        });
        next.setOnCompletionListener(p -> {
            close();
            piece = (piece + 1) % PIECES.length;
            handler.postDelayed(again, PAUSE_MS);
        });
        next.setOnErrorListener((p, what, extra) -> {
            Log.w(TAG, "error " + what + " " + extra);
            close();
            return true;
        });
        player = next;
        next.prepareAsync();
    }

    private final Runnable again = this::start;

    private void play() {
        handler.removeCallbacks(again);
        setVolume();
        player.start();
        Log.v(TAG, "plays piece " + piece + " from " + player.getCurrentPosition());
        handler.removeCallbacks(step);
        handler.post(step);
    }

    /** Fades out, and lets other apps have the sound again */
    private void stop() {
        handler.removeCallbacks(again);
        fadeTo = 0;
        handler.removeCallbacks(step);
        handler.post(step);
        audio.abandonAudioFocus(this);
        hasFocus = false;
        ducked = false;
    }

    private void close() {
        handler.removeCallbacks(again);
        handler.removeCallbacks(step);
        if (player != null)
            player.release();
        player = null;
        prepared = false;
        fade = 0;
    }

    /** Brings the volume a little nearer to where it goes */
    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (player == null || !prepared)
                return;
            fade = fadeTo > fade ? Math.min(fadeTo, fade + (float) STEP_MS / FADE_IN_MS) : Math.max(fadeTo, fade - (float) STEP_MS / FADE_OUT_MS);
            setVolume();
            if (fade != fadeTo) {
                handler.postDelayed(this, STEP_MS);
            } else if (fade == 0 && player.isPlaying()) {
                player.pause();
                Log.v(TAG, "stops at " + player.getCurrentPosition());
            }
        }
    };

    private void setVolume() {
        if (player == null)
            return;
        float volume = prefs.getInt(VOLUME_PREF, DEFAULT_VOLUME) / 100f * fade * (ducked ? DUCKED : 1);
        volume *= volume; // half way on the slider should sound half as loud
        player.setVolume(volume, volume);
    }

    /** @return false if another app is playing something */
    private boolean takeFocus() {
        if (hasFocus)
            return true;
        if (isOtherMusicPlaying())
            return false;
        hasFocus = audio.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return hasFocus;
    }

    private boolean isOtherMusicPlaying() {
        if (Build.VERSION.SDK_INT < 26)
            return audio.isMusicActive();
        for (AudioPlaybackConfiguration playing : audio.getActivePlaybackConfigurations()) {
            // The sounds of this app are USAGE_GAME
            if (playing.getAudioAttributes().getUsage() == AudioAttributes.USAGE_MEDIA)
                return true;
        }
        return false;
    }

    @Override
    public void onAudioFocusChange(int change) {
        switch (change) {
        case AudioManager.AUDIOFOCUS_GAIN: // back after a call, or after another app has spoken
            ducked = false;
            hasFocus = true;
            if (isWanted())
                start();
            break;
        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
            ducked = true;
            setVolume();
            break;
        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
            fadeTo = 0;
            handler.removeCallbacks(again);
            handler.post(step);
            break;
        case AudioManager.AUDIOFOCUS_LOSS: // the player has started other music: it starts again with the next visit
            stop();
            break;
        }
    }

    @Override public void onActivityCreated(@NonNull Activity activity, Bundle savedInstanceState) {}
    @Override public void onActivityResumed(@NonNull Activity activity) {}
    @Override public void onActivityPaused(@NonNull Activity activity) {}
    @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
    @Override public void onActivityDestroyed(@NonNull Activity activity) {}
}

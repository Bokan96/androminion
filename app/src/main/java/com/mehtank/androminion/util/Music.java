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
 * stops behind other apps. The pieces take turns, with a pause between them; which one comes first is random. A game
 * starts with the next piece, the music is quieter while the scores are shown, and the menu after a game has the next one.
 * It never interrupts what another app plays, such as the player's own music.
 */
public class Music implements Application.ActivityLifecycleCallbacks, SharedPreferences.OnSharedPreferenceChangeListener,
        AudioManager.OnAudioFocusChangeListener {
    private static final String TAG = "Music";
    public static final String ON_PREF = "music", VOLUME_PREF = "music_volume";
    public static final int DEFAULT_VOLUME = 50;
    /** Both by RandomMind, CC0: The Old Tower Inn, The Bard's Tale */
    private static final int[] PIECES = { R.raw.music_inn, R.raw.music_bard };
    /** Both pieces, compared to the sounds: with the whole slider they are about as loud as with half of it before 12.8b */
    private static final float LOUDNESS = 0.3f;
    private static final int FADE_IN_MS = 2500, FADE_OUT_MS = 350, FADE_TO_NEXT_MS = 1000, STEP_MS = 40;
    /** After the end of a game, and how long it takes to get there */
    private static final float QUIET = 0.55f;
    private static final int QUIET_MS = 1200;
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
    /** From QUIET to 1, on top of that */
    private float level = 1, levelTo = 1;
    private boolean hasFocus, ducked;
    /** During a call, for example: the system says when it is over */
    private boolean interrupted;
    /** Whether the piece has begun: if it hasn't, it is the next one already */
    private boolean heard;
    /** While the piece fades out because the next one takes its place */
    private boolean changing;
    private boolean inGame;
    private static Music instance;

    public Music(Context context) {
        instance = this;
        this.context = context.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(this.context);
        audio = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    /**
     * A game starts with the next piece.
     * @param isNew false for a game that goes on. If it was on the screen already, e.g. after Undo, so does its music.
     */
    public static void gameStarts(boolean isNew) {
        if (instance == null)
            return;
        if (isNew || !instance.inGame)
            instance.change();
        instance.inGame = true;
        instance.setLevel(1);
    }

    /** The scores are shown with quieter music */
    public static void gameEnds() {
        if (instance != null)
            instance.setLevel(QUIET);
    }

    /** The menu has the next piece, whether the game is over or can go on */
    public static void gameLeft() {
        if (instance == null)
            return;
        instance.change();
        instance.inGame = false;
        instance.setLevel(1);
    }

    private void setLevel(float level) {
        levelTo = level;
        if (player == null || !player.isPlaying())
            this.level = level;
        else if (!changing || level < 1) // the last piece doesn't get louder before it goes
            postStep();
    }

    /** Fades to the next piece */
    private void change() {
        if (player != null && prepared && player.isPlaying()) {
            changing = true;
            fadeTo = 0;
            postStep();
        } else if (heard) {
            next(0);
        } else if (player == null) { // the pause between two pieces
            handler.removeCallbacks(again);
            handler.post(again);
        }
    }

    /** The next piece begins after this time, or as soon as there can be music again */
    private void next(int pause) {
        close();
        changing = false;
        heard = false;
        level = levelTo;
        piece = (piece + 1) % PIECES.length;
        handler.postDelayed(again, pause);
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
        if (changing || interrupted || !isWanted() || !takeFocus())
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
            if (isWanted() && hasFocus && !interrupted)
                play();
        });
        next.setOnCompletionListener(p -> next(changing ? 0 : PAUSE_MS));
        next.setOnErrorListener((p, what, extra) -> {
            Log.w(TAG, "error " + what + " " + extra);
            changing = false;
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
        heard = true;
        Log.v(TAG, "plays piece " + piece + " from " + player.getCurrentPosition());
        postStep();
    }

    private void postStep() {
        handler.removeCallbacks(step);
        handler.post(step);
    }

    /** Fades out, and lets other apps have the sound again */
    private void stop() {
        handler.removeCallbacks(again);
        fadeTo = 0;
        postStep();
        audio.abandonAudioFocus(this);
        hasFocus = false;
        ducked = false;
        interrupted = false;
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
            fade = near(fade, fadeTo, fadeTo > fade ? FADE_IN_MS : changing && isWanted() ? FADE_TO_NEXT_MS : FADE_OUT_MS);
            if (!changing || levelTo < level)
                level = near(level, levelTo, Math.round(QUIET_MS / (1 - QUIET)));
            setVolume();
            if (fade == 0 && fadeTo == 0) {
                if (changing) {
                    next(0);
                } else if (player.isPlaying()) {
                    player.pause();
                    Log.v(TAG, "stops at " + player.getCurrentPosition());
                }
            } else if (fade != fadeTo || !changing && level != levelTo) {
                handler.postDelayed(this, STEP_MS);
            }
        }
    };

    /** @return the value after one step to its goal; from 0 to 1 it takes this time */
    private static float near(float value, float goal, int time) {
        float change = (float) STEP_MS / time;
        return goal > value ? Math.min(goal, value + change) : Math.max(goal, value - change);
    }

    private void setVolume() {
        if (player == null)
            return;
        float volume = prefs.getInt(VOLUME_PREF, DEFAULT_VOLUME) / 100f * fade * level * (ducked ? DUCKED : 1);
        volume *= volume * LOUDNESS; // half way on the slider should sound half as loud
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
            interrupted = false;
            hasFocus = true;
            if (isWanted())
                start();
            break;
        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
            ducked = true;
            setVolume();
            break;
        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
            interrupted = true;
            fadeTo = 0;
            handler.removeCallbacks(again);
            postStep();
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

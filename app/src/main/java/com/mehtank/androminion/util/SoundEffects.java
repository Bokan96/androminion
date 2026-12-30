package com.mehtank.androminion.util;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.SoundEffectConstants;
import android.view.View;
import android.widget.Checkable;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import com.google.android.material.chip.Chip;
import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.AboutActivity;
import com.mehtank.androminion.activities.GlossaryActivity;
import com.mehtank.androminion.activities.RulesActivity;
import com.mehtank.androminion.activities.SettingsActivity;
import com.mehtank.androminion.activities.StartGameActivity;
import com.mehtank.androminion.activities.StatisticsActivity;

/**
 * The sounds of the game and of the buttons on all other screens. They are loaded while a screen of the app is open, see
 * Screens. The game keeps them from its beginning to its end, also behind other apps.
 * They are heard at once: the files begin without a silence and have 48 kHz, the rate of nearly all phones. Android
 * plays other rates, and so other speeds, with a delay.
 * After a few seconds without a sound, the phone switches its audio output off, and then loses the beginning of the next
 * sound. So a loop that nobody hears keeps it on while a screen of the app is open, see stayAwake().
 */
public class SoundEffects {
    private static final String TAG = "SoundEffects";

    /** The later ones are more important, if too many are played at once */
    public enum Sound {
        /** A Treasure of the player or any card of an opponent lands on the table. Very quiet, and the first to make way. */
        PLACE(40, R.raw.sfx_play, R.raw.sfx_play_2, R.raw.sfx_play_3),
        /** Cards come into the player's hand from the deck */
        DRAW(300, R.raw.sfx_draw),
        /** The player discards cards, but not at the end of the turn */
        DISCARD(300, R.raw.sfx_discard),
        /** The player selects a card, or presses a button that has no sound of its own */
        SELECT(30, R.raw.sfx_select),
        /** The opposite, a little lower: the player takes back a selection, switches something off, or goes back */
        DESELECT(30, R.raw.sfx_select_low),
        /** The details of a card or a list of cards open */
        OPEN(150, R.raw.sfx_open),
        /** They close */
        CLOSE(150, R.raw.sfx_close),
        /** Two cards never sound exactly the same: three pitches */
        PLAY(90, R.raw.sfx_play, R.raw.sfx_play_2, R.raw.sfx_play_3),
        GAIN(150, R.raw.sfx_gain, R.raw.sfx_gain_2, R.raw.sfx_gain_3),
        /** A card of the player is set aside or exiled, or put on a mat */
        ASIDE(300, R.raw.sfx_aside),
        /** The player gets Coffers or Villagers */
        TOKEN(300, R.raw.sfx_token),
        /** The player gets Victory point tokens */
        POINTS(300, R.raw.sfx_points),
        BUY(300, R.raw.sfx_coins),
        TRASH(300, R.raw.sfx_trash),
        SHUFFLE(1000, R.raw.sfx_shuffle),
        /** The last card of a supply pile is gone */
        EMPTY(300, R.raw.sfx_empty),
        BOON(300, R.raw.sfx_boon),
        HEX(300, R.raw.sfx_hex),
        /** The player gains a Curse */
        CURSE(300, R.raw.sfx_curse),
        /** Somebody attacks the player */
        ATTACK(500, R.raw.sfx_attack),
        /** Somebody's attack doesn't affect the player, e.g. because of Moat */
        BLOCK(500, R.raw.sfx_block),
        /** Somebody has joined the player's online game */
        JOIN(500, R.raw.sfx_join),
        UNDO(150, R.raw.sfx_undo),
        TURN(500, R.raw.sfx_turn),
        /** The game is over, and the scores follow in a moment */
        OVER(500, R.raw.sfx_over),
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
    /** Screens of the app that are open. Behind other apps, the audio output may be switched off. */
    private static int screens;
    /** The loop that nobody hears, and its stream while it is played, or 0 */
    private static int silence, awake;
    private static final int FIRST_PRIORITY = 100, FOREVER = -1;
    /** PLACE, compared to PLAY */
    private static final float QUIET = 0.15f;
    /** A screen that closes sooner than this after a button does so because of the button */
    private static final long SAME_TAP_MS = 500;
    /** The last sound of a button */
    private static long clickedAt;

    public static synchronized void open(Context context) {
        users++;
        if (pool != null)
            return;
        pool = new SoundPool.Builder().setMaxStreams(6) // with the silence
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        Context app = context.getApplicationContext();
        pool.setOnLoadCompleteListener((loaded, id, status) -> stayAwake(app));
        silence = pool.load(app, R.raw.sfx_silence, 1);
        for (Sound sound : Sound.values()) {
            for (int i = 0; i < sound.files.length; i++)
                sound.ids[i] = pool.load(app, sound.files[i], 1); // in the background
        }
    }

    public static synchronized void close() {
        users--;
        if (users > 0 || pool == null)
            return;
        pool.release();
        pool = null;
        awake = 0;
    }

    /** Keeps the audio output on while a screen of the app is open and sounds are on, or lets it go */
    private static synchronized void stayAwake(Context context) {
        if (pool == null)
            return;
        boolean wanted = screens > 0 && isOn(context);
        if (wanted && awake == 0) {
            awake = pool.play(silence, 1, 1, FIRST_PRIORITY, FOREVER, 1); // 0 until it is loaded
        } else if (!wanted && awake != 0) {
            pool.stop(awake);
            awake = 0;
        }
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
            screens++;
            stayAwake(activity);
        }

        @Override
        public void onActivityStopped(@NonNull Activity activity) {
            screens--;
            stayAwake(activity);
            close();
        }

        /** Android's own way back, which no button tells about. These pages only close when the player goes back. */
        @Override
        public void onActivityPaused(@NonNull Activity activity) {
            if (activity.isFinishing() && (activity instanceof StartGameActivity || activity instanceof SettingsActivity
                    || activity instanceof GlossaryActivity || activity instanceof StatisticsActivity
                    || activity instanceof AboutActivity || activity instanceof RulesActivity))
                backUnlessHeard(activity);
        }

        @Override public void onActivityResumed(@NonNull Activity activity) {}
        @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
        @Override public void onActivityDestroyed(@NonNull Activity activity) {}
    }

    public static boolean isOn(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean("sound_effects", true);
    }

    /** Plays the sound of a button on a screen of the menus. Nothing is heard in the game, see click(View) for its buttons. */
    public static void click(Context context) {
        if (FullScreen.getGame(context) == null)
            press(context, Sound.SELECT);
    }

    /** The same for a button that goes back or cancels, and for Android's way back */
    public static void back(Context context) {
        if (FullScreen.getGame(context) == null)
            press(context, Sound.DESELECT);
    }

    /** For a page or a window that closes, unless a button has just made its sound */
    public static void backUnlessHeard(Context context) {
        if (SystemClock.uptimeMillis() - clickedAt > SAME_TAP_MS)
            back(context);
    }

    /**
     * The sound of a button, in the menus and in the game. It's lower for one that goes back or declines, see
     * setGoesBack(), for the "no" of a window, and for one that has just been switched off.
     *
     * @return false if there was none, so that the phone can play its sound for buttons
     */
    public static boolean click(View button) {
        if (!button.isSoundEffectsEnabled())
            return true; // what it does has a sound of its own, see noPhoneSound()
        boolean goesBack = button.getId() == android.R.id.button2 || goesBack(button);
        boolean isOff = button instanceof Checkable && !((Checkable) button).isChecked()
                && !(button instanceof Chip && !((Chip) button).isCheckable());
        return press(button.getContext(), goesBack || isOff ? Sound.DESELECT : Sound.SELECT);
    }

    /** In a layout, a button that goes back has the tag "back" */
    public static void setGoesBack(View button, boolean goesBack) {
        button.setTag(goesBack ? "back" : null);
    }

    private static boolean goesBack(View button) {
        return "back".equals(button.getTag());
    }

    /** An entry of the game's ⋮ menu was chosen, which sounds like a button or has a sound of its own */
    public static void menuChosen(Context context, Sound sound) {
        press(context, sound);
    }

    /** The details of a card or a list of cards close, in the menus and in the game */
    public static void cardsClosed(Context context) {
        press(context, Sound.CLOSE);
    }

    /** The ⋮ menu. Its button makes no sound, see styles.xml. */
    public static void menuOpened(Activity activity) {
        if (!press(activity, Sound.SELECT))
            activity.getWindow().getDecorView().playSoundEffect(SoundEffectConstants.CLICK);
    }

    /** For a view that opens cards or closes them, which has a sound of its own: the phone's sound isn't heard as well */
    public static void noPhoneSound(View view) {
        view.setSoundEffectsEnabled(!isOn(view.getContext()));
    }

    private static boolean press(Context context, Sound sound) {
        if (!isOn(context))
            return false;
        clickedAt = SystemClock.uptimeMillis();
        play(context, sound);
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
            press(v.getContext(), goesBack(v) ? Sound.DESELECT : Sound.SELECT);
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
        stayAwake(context); // sounds can have been switched on since the screen has opened

        float volume = PreferenceManager.getDefaultSharedPreferences(context).getInt("sound_volume", 70) / 100f;
        volume *= volume; // half way on the slider should sound half as loud
        if (sound == Sound.PLACE)
            volume *= QUIET;
        Log.v(TAG, sound + " " + volume);
        pool.play(sound.ids[(int) (Math.random() * sound.ids.length)], volume, volume, sound.ordinal(), 0, 1);
    }
}

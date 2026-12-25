package com.mehtank.androminion.util;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.preference.PreferenceManager;

/** Short, soft ticks: Android's own since Android 10, which the phone's maker has tuned for its motor. */
public class HapticFeedback {
	public static enum AlertType {
		/** The player's turn begins */
		TURNBEGIN(VibrationEffect.EFFECT_HEAVY_CLICK, 0, 15, 90, 15),
		/** A card asks for something */
		SELECT(VibrationEffect.EFFECT_CLICK, 0, 15),
		/** A card is picked, or no longer */
		CLICK(VibrationEffect.EFFECT_TICK, 0, 10),
		/** The game is over */
		FINAL(VibrationEffect.EFFECT_DOUBLE_CLICK, 0, 20, 90, 20);

		/** One of VibrationEffect.EFFECT_..., which older versions of Android don't have */
		private final int effect;
		/** For them: pause, vibration, pause, vibration ... in milliseconds */
		private final long[] pattern;

		AlertType(int effect, long... pattern) {
			this.effect = effect;
			this.pattern = pattern;
		}
	}

	public static boolean isOn(Context context) {
		return PreferenceManager.getDefaultSharedPreferences(context).getBoolean("allvibeson", true);
	}

	public static void vibrate(Context context, AlertType type) {
		if (!isOn(context))
			return;
		Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
			vibrator.vibrate(VibrationEffect.createPredefined(type.effect));
		else
			vibrator.vibrate(type.pattern, -1);
	}
}

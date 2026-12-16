package com.mehtank.androminion.util;

import android.content.Context;
import android.os.Vibrator;

import androidx.preference.PreferenceManager;

public class HapticFeedback {
	public static enum AlertType {
		TURNBEGIN(0, 50, 20, 40, 20, 30),
		SELECT(1, 75),
		CLICK(1, 20),
		LONGCLICK(1, 40),
		FINAL(1, 250);

		/** Pause, vibration, pause, vibration ... in milliseconds */
		private final long[] pattern;

		AlertType(long... pattern) {
			this.pattern = pattern;
		}
	}

	public static void vibrate(Context context, AlertType type) {
		if (PreferenceManager.getDefaultSharedPreferences(context).getBoolean("allvibeson", false))
			((Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(type.pattern, -1);
	}
}

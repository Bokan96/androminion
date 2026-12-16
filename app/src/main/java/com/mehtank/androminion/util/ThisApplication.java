package com.mehtank.androminion.util;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;

public class ThisApplication extends Application
{
	/** The player may have chosen a card style that doesn't exist any more. */
	private void replaceOldCardStyle() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		String style = prefs.getString("viewstyle", null);
		if ("viewstyle-classic".equals(style) || "viewstyle-simple".equals(style))
			prefs.edit().putString("viewstyle", CardImages.isAvailable(this) ? "viewstyle-images" : "viewstyle-condensed").apply();
	}

	private final Thread.UncaughtExceptionHandler defaultUncaughtHandler = Thread.getDefaultUncaughtExceptionHandler();
	public void onCreate() {
		super.onCreate();
		replaceOldCardStyle();
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
		registerActivityLifecycleCallbacks(new SystemBarPadding());
		Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
			try {
				DateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");
				Date date = new Date();
				StringBuilder content = new StringBuilder("==========================================\r\n" +
                        dateFormat.format(date) + "\r\n" +
                        "Version: " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName + "\r\n" +
                        e.getMessage() + "\r\n");
				for (StackTraceElement stack : e.getStackTrace()) {
                    content.append(stack.toString()).append("\r\n");
				}
				content.append("\r\n\r\n");

				FileManager.appendRootFile(getApplicationContext(), "crashes.txt", content.toString().getBytes(StandardCharsets.UTF_8));
			} catch (Exception ignored) {
			}

			if (defaultUncaughtHandler != null)
				defaultUncaughtHandler.uncaughtException(thread, e);
		});
	}
}

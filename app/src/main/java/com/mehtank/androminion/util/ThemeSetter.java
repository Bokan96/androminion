package com.mehtank.androminion.util;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.util.TypedValue;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * Helper class for maintaining the same theme throughout the application.
 */
public class ThemeSetter {
	private static final String TAG = "ThemeSetter";
	
	private static final Locale DefaultLocale = java.util.Locale.getDefault();

	private static final HashMap<String, Integer> THEMES = new HashMap<String, Integer>() {
		private static final long serialVersionUID = 1L;
		{
			put("androminion-dark", R.style.Theme_Androminion);
			put("androminion-light", R.style.Theme_Androminion_Light);
			put("androminion-midnight", R.style.Theme_Androminion_Midnight);
			// sync with R.array.theme_keys and themes
		}
	};

	/**
	 * Sets the theme of the passed Context to the theme chosen in the settings, with the look of buttons and boxes.
	 *
	 * @param context
	 *            The theme of this Context will be changed.
	 */
	public static void setTheme(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		String name = prefs.getString("theme", "androminion-dark");
		Integer theme = THEMES.get(THEMES.containsKey(name) ? name : "androminion-dark");
		Context application = context.getApplicationContext();
		application.setTheme(theme);
		application.getTheme().applyStyle(R.style.Look_Flat, true);
		if (context != application) {
			context.setTheme(theme);
			context.getTheme().applyStyle(getLook(context), true);
		}
	}

	/** @return the style of buttons and boxes that goes over the theme: with frames, which need Android 7.0, see FrameDrawable */
	private static int getLook(Context context) {
		TypedValue look = new TypedValue();
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && context.getTheme().resolveAttribute(R.attr.frameLook, look, true))
			return look.resourceId;
		return R.style.Look_Flat;
	}

	/** @return changes when a screen has to be built again, because the theme or the language is another one */
	public static String getAppearance(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		return prefs.getString("theme", "") + prefs.getString("userlang", "");
	}

	/** @return whether the texts are in English, also because the app doesn't have the language of the phone */
	public static boolean isEnglish(Context context) {
		String language = context.getResources().getConfiguration().locale.getLanguage();
		return "en".equals(language) || !Arrays.asList(context.getResources().getStringArray(R.array.userlang_keys)).contains(language);
	}

	public static void setLanguage(Context context) {
		SharedPreferences settings = PreferenceManager.getDefaultSharedPreferences(context);
		Configuration config = context.getResources().getConfiguration();

		String lang = settings.getString("userlang", "default");
		if("default".equals(lang)){
			lang = DefaultLocale.getLanguage();
		}
		// The Serbian texts are in Latin script. Android would look for Cyrillic ones on its own.
		boolean isSerbian = "sr".equals(lang);
		if (!config.locale.getLanguage().equals(lang) || isSerbian && !"Latn".equals(config.locale.getScript())) {
			Locale locale = isSerbian ? Locale.forLanguageTag("sr-Latn") : new Locale(lang);
			Locale.setDefault(locale);
			config.locale = locale;
			context.getResources().updateConfiguration(config, context.getResources().getDisplayMetrics());
		}
	}
}

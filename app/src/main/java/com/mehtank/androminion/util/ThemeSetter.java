package com.mehtank.androminion.util;

import java.util.HashMap;
import java.util.Locale;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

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

	/** The value of the setting "font" for the fonts that look like the ones on the cards */
	private static final String DOMINION_FONT = "dominion";

	/**
	 * Sets the theme of the passed Context to the theme and the font chosen in the settings.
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
		// Always the standard font: the application lives on when the player goes back to it, and the other one would stay
		application.getTheme().applyStyle(R.style.Font_Standard, true);
		if (context != application) {
			context.setTheme(theme);
			context.getTheme().applyStyle(DOMINION_FONT.equals(prefs.getString("font", "")) ? R.style.Font_Dominion : R.style.Font_Standard, true);
		}
	}

	/** @return changes when a screen has to be built again, because the theme, the font or the language is another one */
	public static String getAppearance(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		return prefs.getString("theme", "") + prefs.getString("font", "") + prefs.getString("userlang", "");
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

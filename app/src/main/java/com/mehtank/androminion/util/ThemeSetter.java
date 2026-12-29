package com.mehtank.androminion.util;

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

	/** The value of the setting "font" for the fonts that look like the ones on the cards */
	private static final String DOMINION_FONT = "dominion";

	/** The setting for the look of buttons and boxes, and its value for the one from before version 11.7b */
	public static final String LOOK_PREF = "button_style";
	private static final String CLASSIC_LOOK = "classic";

	/**
	 * Sets the theme of the passed Context to the theme, the font and the look of the buttons chosen in the settings.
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
		application.getTheme().applyStyle(R.style.Look_Classic, true);
		if (context != application) {
			context.setTheme(theme);
			context.getTheme().applyStyle(getLook(context, prefs), true);
			context.getTheme().applyStyle(DOMINION_FONT.equals(prefs.getString("font", "")) ? R.style.Font_Dominion : R.style.Font_Standard, true);
		}
	}

	/** @return the style of buttons and boxes that goes over the theme */
	private static int getLook(Context context, SharedPreferences prefs) {
		TypedValue look = new TypedValue();
		if (hasLooks() && !CLASSIC_LOOK.equals(prefs.getString(LOOK_PREF, "")) && context.getTheme().resolveAttribute(R.attr.frameLook, look, true))
			return look.resourceId;
		return R.style.Look_Classic;
	}

	/** @return whether there is a choice: the new look needs Android 7.0, see FrameDrawable */
	public static boolean hasLooks() {
		return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N;
	}

	/** @return changes when a screen has to be built again, because the theme, the font, the buttons or the language are others */
	public static String getAppearance(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		return prefs.getString("theme", "") + prefs.getString("font", "") + prefs.getString(LOOK_PREF, "") + prefs.getString("userlang", "");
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

package com.mehtank.androminion.util;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;

public class ThisApplication extends Application
{
	/** Settings that don't exist any more */
	private static final String[] OLD_SETTINGS = { "quick_play", "action_chains", "suppress_redundant_reactions", "mask_names", "clickvibeon",
			"actionvibeon", "turnvibeon", "gamevibeon", "one_turn_logs", "game_over_castle_details", "game_over_vp_token_details", "enable_logging",
			"bm_split_piles", "bmOnlyCardsFromUsedExpansions", "errata_masquerade", "errata_mine", "errata_moneylender", "errata_throneroom",
			"errata_shuffling", "errata_possessor_tokens", "chatvibeon", "show_action_bar", "show_game_log", "exitonback", "autodownload",
			"show_statusbar", "wiggle_actions", "randomDefaultNonKingdomCards", "randomCombineSidewaysCards", "randomNumberEvents",
			"randomNumberProjects", "randomNumberLandmarks", "randomNumberWays", "randomSidewaysCardsWithExpansion", "randomLimitExpansions",
			"randomExpansionAllocation" };

	/** The player may have chosen something in an older version that doesn't exist any more. */
	private void replaceOldSettings() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		SharedPreferences.Editor edit = prefs.edit();
		String style = prefs.getString("viewstyle", null);
		if ("viewstyle-classic".equals(style) || "viewstyle-simple".equals(style))
			style = CardImages.isAvailable(this) ? "viewstyle-images" : "viewstyle-condensed";
		if ("viewstyle-condensed".equals(style)) { // now Minimal with the card icons, see CardView.getStyle()
			style = "viewstyle-minimal";
			edit.putBoolean("minimal_icons", true);
		}
		if (style != null)
			edit.putString("viewstyle", style);
		if ("androminion-light-darkbar".equals(prefs.getString("theme", null)))
			edit.putString("theme", "androminion-light");
		if (prefs.getBoolean("quick_play", false))
			edit.putBoolean("auto_treasures", true);
		if (prefs.contains("black_market_count") && !Arrays.asList(getResources().getStringArray(R.array.black_market_counts))
				.contains(prefs.getString("black_market_count", null)))
			edit.putString("black_market_count", "25");
		if (prefs.contains("randomDefaultNonKingdomCards"))
			replaceOldExtras(prefs, edit);
		for (String key : OLD_SETTINGS)
			edit.remove(key);
		edit.apply();
	}

	/**
	 * What a random game had besides the Kingdom cards: now up to two Events and the like, and Platinum and Shelters
	 * always, never or as it comes, see StartGameFragment. There were more choices before, also a chance in percent.
	 */
	private static void replaceOldExtras(SharedPreferences prefs, SharedPreferences.Editor edit) {
		boolean isDefault = prefs.getBoolean("randomDefaultNonKingdomCards", true);
		int number = 2;
		if (!isDefault && prefs.getBoolean("randomCombineSidewaysCards", true)) {
			number = Math.abs(prefs.getInt("randomNumSidewaysCards", number)); // negative for up to that many
		} else if (!isDefault) {
			number = 0;
			for (String key : new String[] { "randomNumberEvents", "randomNumberProjects", "randomNumberLandmarks", "randomNumberWays" })
				number += Math.abs(prefs.getInt(key, 1));
		}
		edit.putInt("randomNumSidewaysCards", Math.min(2, number));
		for (String key : new String[] { "platinumColonyChance", "sheltersChance" }) {
			int chance = prefs.getInt(key, -1);
			edit.putInt(key, !isDefault && (chance == 0 || chance == 100) ? chance : -1);
		}
	}

	private final Thread.UncaughtExceptionHandler defaultUncaughtHandler = Thread.getDefaultUncaughtExceptionHandler();
	public void onCreate() {
		super.onCreate();
		replaceOldSettings();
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

package com.mehtank.androminion.util;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/**
 * The settings that the engine needs to know, as arguments for Game.processUserPrefArgs().
 */
public class GameOptions {
    /** Settings for trying things out, and the argument of each */
    private static final String[][] TEST_OPTIONS = {
            { "god_mode", "-godmode" },
            { "less_provinces", "-lessprovinces" },
            { "no_cards", "-nocards" },
            { "control_ai", "-controlai" },
            { "disable_ai", "-disableai" },
            { "start_guilds_coin_tokens", "-startguildscointokens" },
    };

    private static final String[] OLD_RULES = {
            "-erratamasqueradealwaysaffects", "-erratamineforced", "-erratamoneylenderforced", "-erratathroneroomforced",
            "-erratashuffledeckemptyonly", "-erratapossessortakestokens-None",
    };

    public static List<String> get(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        List<String> options = new ArrayList<String>();
        options.add("-suppressredundantreactions");
        options.add("-blackmarketcount" + prefs.getString("black_market_count", "25"));
        String speed = prefs.getString("ai_speed", "normal");
        options.add("-pace" + getPace(speed));
        if (speed.equals("normal"))
            options.add("-turnpause500"); // the cards of a computer player stay a little before the turn ends
        if (prefs.getBoolean("auto_treasures", false))
            options.add("-autotreasures");
        if (prefs.getBoolean("sort_cards", true))
            options.add("-sortcards");
        if (prefs.getBoolean("vp_counter", true))
            options.add("-vpcounter");
        if (prefs.getBoolean("equal_start_hands", false))
            options.add("-equalstarthands");
        if (prefs.getBoolean("old_rules", false)) {
            for (String rule : OLD_RULES)
                options.add(rule);
        }
        for (String[] option : TEST_OPTIONS) {
            if (prefs.getBoolean(option[0], false))
                options.add(option[1]);
        }
        return options;
    }

    /** @return how long every step of a computer player is shown, in milliseconds */
    private static int getPace(String speed) {
        return speed.equals("slow") ? 400 : speed.equals("fast") ? 10 : 250;
    }

    /** @return whether an option is on that makes games very different from normal ones */
    public static boolean isTesting(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        for (String[] option : TEST_OPTIONS) {
            if (prefs.getBoolean(option[0], false))
                return true;
        }
        return false;
    }
}

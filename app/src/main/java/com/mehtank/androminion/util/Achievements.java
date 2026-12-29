package com.mehtank.androminion.util;

import java.util.ArrayList;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.vdom.core.Expansion;

public class Achievements {
    /** Something to achieve, with a simple symbol for what it is about. The key is what the engine calls it, too. */
    public static class Achievement {
        /** Null if it doesn't belong to an expansion */
        public final Expansion expansion;
        public final String key;
        public final int text, icon;

        private Achievement(Expansion expansion, String key, int text, int icon) {
            this.expansion = expansion;
            this.key = key;
            this.text = text;
            this.icon = icon;
        }
    }

    /** Those of each expansion are together. The engine checks most of them, see its class AchievementChecks. */
    public static final Achievement[] ALL = {
        new Achievement(null, "2players8provinces", R.string.achievements_2players8provinces, R.drawable.ic_ach_castle),
        new Achievement(null, "3or4players10provinces", R.string.achievements_3or4players10provinces, R.drawable.ic_ach_castle),
        new Achievement(null, "score100", R.string.achievements_score100, R.drawable.ic_ach_shield),
        new Achievement(null, "score100withoutProsperity", R.string.achievements_score100withoutProsperity, R.drawable.ic_ach_shield),
        new Achievement(null, "score500", R.string.achievements_score500, R.drawable.ic_ach_shield),
        new Achievement(null, "score1more", R.string.achievements_score1more, R.drawable.ic_ach_crown),
        new Achievement(null, "score50more", R.string.achievements_score50more, R.drawable.ic_ach_crown),
        new Achievement(null, "win10inarow", R.string.achievements_win10inarow, R.drawable.ic_ach_crown),
        new Achievement(null, "singlecard", R.string.achievements_singlecard, R.drawable.ic_ach_cards),
        new Achievement(null, "allEmpty", R.string.achievements_allEmpty, R.drawable.ic_ach_cards),
        new Achievement(null, "skunk", R.string.achievements_skunk, R.drawable.ic_ach_skull),
        new Achievement(null, "13curses", R.string.achievements_13curses, R.drawable.ic_ach_skull),
        new Achievement(null, "trash5inaturn", R.string.achievements_trash5inaturn, R.drawable.ic_ach_trash),
        new Achievement(null, "gainmorethan30inaturn", R.string.achievements_gainmorethan30inaturn, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Base, "base_gardens", R.string.achievements_base_gardens, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Base, "base_thronerooms", R.string.achievements_base_thronerooms, R.drawable.ic_ach_cards),
        new Achievement(Expansion.Base, "base_moat", R.string.achievements_base_moat, R.drawable.ic_ach_castle),
        new Achievement(Expansion.Intrigue, "intrigue_duke", R.string.achievements_intrigue_duke, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Intrigue, "intrigue_conspirators", R.string.achievements_intrigue_conspirators, R.drawable.ic_ach_cards),
        new Achievement(Expansion.Intrigue, "intrigue_twotypes", R.string.achievements_intrigue_twotypes, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Seaside, "2tacticians", R.string.achievements_2tacticians, R.drawable.ic_ach_hourglass),
        new Achievement(Expansion.Seaside, "seaside_treasuremap", R.string.achievements_seaside_treasuremap, R.drawable.ic_ach_map),
        new Achievement(Expansion.Seaside, "seaside_durations", R.string.achievements_seaside_durations, R.drawable.ic_ach_hourglass),
        new Achievement(Expansion.Seaside, "seaside_island", R.string.achievements_seaside_island, R.drawable.ic_ach_map),
        new Achievement(Expansion.Alchemy, "alchemy_stone", R.string.achievements_alchemy_stone, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Alchemy, "alchemy_alchemists", R.string.achievements_alchemy_alchemists, R.drawable.ic_ach_potion),
        new Achievement(Expansion.Alchemy, "alchemy_vineyard", R.string.achievements_alchemy_vineyard, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Prosperity, "prosperity_colonies", R.string.achievements_prosperity_colonies, R.drawable.ic_ach_castle),
        new Achievement(Expansion.Prosperity, "prosperity_vptokens", R.string.achievements_prosperity_vptokens, R.drawable.ic_ach_tokens),
        new Achievement(Expansion.Prosperity, "prosperity_bank", R.string.achievements_prosperity_bank, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Cornucopia, "cornucopia_fairgrounds", R.string.achievements_cornucopia_fairgrounds, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Cornucopia, "cornucopia_prizes", R.string.achievements_cornucopia_prizes, R.drawable.ic_ach_crown),
        new Achievement(Expansion.Cornucopia, "cornucopia_hornofplenty", R.string.achievements_cornucopia_hornofplenty, R.drawable.ic_ach_castle),
        new Achievement(Expansion.Hinterlands, "hinterlands_foolsgold", R.string.achievements_hinterlands_foolsgold, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Hinterlands, "hinterlands_silkroad", R.string.achievements_hinterlands_silkroad, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Hinterlands, "hinterlands_highways", R.string.achievements_hinterlands_highways, R.drawable.ic_ach_map),
        new Achievement(Expansion.DarkAges, "darkages_ruins", R.string.achievements_darkages_ruins, R.drawable.ic_ach_skull),
        new Achievement(Expansion.DarkAges, "darkages_rats", R.string.achievements_darkages_rats, R.drawable.ic_ach_skull),
        new Achievement(Expansion.DarkAges, "darkages_feodum", R.string.achievements_darkages_feodum, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Guilds, "overpayby10ormore", R.string.achievements_overpayby10ormore, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Guilds, "stockpile50tokens", R.string.achievements_stockpile50tokens, R.drawable.ic_ach_tokens),
        new Achievement(Expansion.Guilds, "guilds_merchantguilds", R.string.achievements_guilds_merchantguilds, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Guilds, "guilds_butcher", R.string.achievements_guilds_butcher, R.drawable.ic_ach_castle),
        new Achievement(Expansion.Guilds, "guilds_coffers", R.string.achievements_guilds_coffers, R.drawable.ic_ach_tokens),
        new Achievement(Expansion.Adventures, "adventures_champion", R.string.achievements_adventures_champion, R.drawable.ic_ach_crown),
        new Achievement(Expansion.Adventures, "adventures_teacher", R.string.achievements_adventures_teacher, R.drawable.ic_ach_cards),
        new Achievement(Expansion.Adventures, "adventures_tavern", R.string.achievements_adventures_tavern, R.drawable.ic_ach_cards),
        new Achievement(Expansion.Empires, "empires_castles", R.string.achievements_empires_castles, R.drawable.ic_ach_castle),
        new Achievement(Expansion.Empires, "empires_debt", R.string.achievements_empires_debt, R.drawable.ic_ach_coins),
        new Achievement(Expansion.Empires, "empires_landmarks", R.string.achievements_empires_landmarks, R.drawable.ic_ach_shield),
        new Achievement(Expansion.Nocturne, "nocturne_boons", R.string.achievements_nocturne_boons, R.drawable.ic_ach_hourglass),
        new Achievement(Expansion.Nocturne, "nocturne_spirits", R.string.achievements_nocturne_spirits, R.drawable.ic_ach_skull),
        new Achievement(Expansion.Nocturne, "nocturne_miserable", R.string.achievements_nocturne_miserable, R.drawable.ic_ach_skull),
        new Achievement(Expansion.Renaissance, "renaissance_villagers", R.string.achievements_renaissance_villagers, R.drawable.ic_ach_tokens),
        new Achievement(Expansion.Renaissance, "renaissance_artifacts", R.string.achievements_renaissance_artifacts, R.drawable.ic_ach_crown),
        new Achievement(Expansion.Renaissance, "renaissance_projects", R.string.achievements_renaissance_projects, R.drawable.ic_ach_map),
        new Achievement(Expansion.Menagerie, "menagerie_exile", R.string.achievements_menagerie_exile, R.drawable.ic_ach_cards),
        new Achievement(Expansion.Menagerie, "menagerie_horses", R.string.achievements_menagerie_horses, R.drawable.ic_ach_horse),
        new Achievement(Expansion.Menagerie, "menagerie_ways", R.string.achievements_menagerie_ways, R.drawable.ic_ach_horse),
    };

    /** Chuck was the name of Bakula before version 11.7b */
    private static final String[] AI_PLAYERS = { "Bakula", "Chuck", "Drew", "Earl", "Mary", "Patrick", "Sarah", "Bill", "Vera", "Otto", "Gus" };

    private static final String SHOW_ALL_KEY = "show_all_achievements";
    public static final String WIN_STREAK_PLAYER_KEY = "win_streak_player";
    public static final String WIN_STREAK_COUNT_KEY = "win_streak_count";

    /** Hears about an achievement that was just unlocked */
    public interface Listener {
        void onUnlocked(Achievement achievement);
    }

    private final SharedPreferences prefs;
    private final Listener listener;

    public Achievements(Context context) {
        this(context, achievement -> {});
    }

    public Achievements(Context context, Listener listener) {
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context);
        this.listener = listener;
    }

    public void resetAchievements() {
    	Editor editor = prefs.edit();
        for (Achievement achievement : ALL) {
        	editor.remove(achievement.key);
        }
        // The one for ten wins in a row starts from zero, too
        editor.remove(WIN_STREAK_PLAYER_KEY);
        editor.remove(WIN_STREAK_COUNT_KEY);
        editor.commit();
    }

    public boolean hasAchieved(Achievement achievement) {
        return prefs.getBoolean(achievement.key, false);
    }

    /** @param key see Achievement. Someone else's game online can have one that this version doesn't know. */
    public void achieved(String key) {
        for (Achievement achievement : ALL) {
            if (!achievement.key.equals(key) || hasAchieved(achievement))
                continue;
            Editor editor = prefs.edit();
            editor.putBoolean(key, true);
            editor.commit();
            listener.onUnlocked(achievement);
        }
    }

    /** @return whether the list shows what hasn't been achieved yet, too; not at first */
    public boolean isShowingAll() {
        return prefs.getBoolean(SHOW_ALL_KEY, false);
    }

    public void setShowingAll(boolean showingAll) {
        prefs.edit().putBoolean(SHOW_ALL_KEY, showingAll).apply();
    }

    public void gameOver(ArrayList<String> allPlayers, ArrayList<Integer> winners) {
        String winStreakPlayer = prefs.getString(WIN_STREAK_PLAYER_KEY, "");
        int winStreakCount = prefs.getInt(WIN_STREAK_COUNT_KEY, 0);

        int streakSeat = allPlayers.indexOf(winStreakPlayer);
        if (streakSeat >= 0 && !winners.contains(streakSeat)) {
            winStreakPlayer = "";
            winStreakCount = 0;
            prefs.edit().putString(WIN_STREAK_PLAYER_KEY, winStreakPlayer).putInt(WIN_STREAK_COUNT_KEY, winStreakCount).commit();
        }

        for(int j=0; j < winners.size(); j++) {
            String player = allPlayers.get(winners.get(j).intValue());
            if(isHumanPlayer(player)) {
                if(!player.equals(winStreakPlayer)) {
                    winStreakPlayer = player;
                    winStreakCount = 0;
                }
                winStreakCount++;

                Editor editor = prefs.edit();
                editor.putString(WIN_STREAK_PLAYER_KEY, winStreakPlayer);
                editor.putInt(WIN_STREAK_COUNT_KEY, winStreakCount);
                editor.commit();
                break;
            }
        }

        if(winStreakCount >= 10) {
            achieved("win10inarow");
        }
    }

    public static boolean isHumanPlayer(String s) {
        for (String name : AI_PLAYERS) {
            if (name.equalsIgnoreCase(s))
                return false;
        }
        return true;
    }
}

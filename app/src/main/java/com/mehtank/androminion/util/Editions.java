package com.mehtank.androminion.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import android.content.Context;

import androidx.preference.PreferenceManager;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.CardSet;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;

/** The expansions with a second edition here: the settings choose which of their cards new games are played with. */
public class Editions {
    /** Each has its first edition, its second one and the cards of both */
    private static final Expansion[][] EDITIONS = {
        { Expansion.Base, Expansion.Base2E, Expansion.BaseAll },
        { Expansion.Intrigue, Expansion.Intrigue2E, Expansion.IntrigueAll },
        { Expansion.Seaside, Expansion.Seaside2E, Expansion.SeasideAll },
        { Expansion.Prosperity, Expansion.Prosperity2E, Expansion.ProsperityAll },
        { Expansion.Hinterlands, Expansion.Hinterlands2E, Expansion.HinterlandsAll } };
    private static final String[] PREFS = { "base_set_edition", "intrigue_edition", "seaside_edition", "prosperity_edition",
            "hinterlands_edition" };
    /** The same as in pref_defaults.xml */
    private static final int[] DEFAULTS = { 1, 1, 2, 2, 2 };
    /** Whether new games are played with the changes that the game's designer suggested for a few cards */
    static final String DESIGNER_CHANGES_PREF = "designer_changes";

    /** @return which version of a card new games are played with, see Cards.getChangedCard() */
    public static Card getPlayed(Context context, Card card) {
        Card original = Cards.getOriginalCard(card);
        Card changed = Cards.getChangedCard(original);
        return changed != null && PreferenceManager.getDefaultSharedPreferences(context).getBoolean(DESIGNER_CHANGES_PREF, false) ? changed : original;
    }

    /** @return something that changes when new games can have other cards */
    public static String getChoices(Context context) {
        StringBuilder choices = new StringBuilder();
        for (Expansion[] editions : EDITIONS)
            choices.append(get(context, editions[0]));
        return choices.append(PreferenceManager.getDefaultSharedPreferences(context).getBoolean(DESIGNER_CHANGES_PREF, false)).toString();
    }

    /** @return the edition that the settings have for an expansion, or the expansion itself if it has only one */
    public static Expansion get(Context context, Expansion expansion) {
        for (int i = 0; i < EDITIONS.length; i++) {
            if (EDITIONS[i][0] != expansion)
                continue;
            String chosen = PreferenceManager.getDefaultSharedPreferences(context).getString(PREFS[i], "");
            for (Expansion edition : EDITIONS[i]) {
                if (edition.name().equals(chosen))
                    return edition;
            }
            return EDITIONS[i][DEFAULTS[i]];
        }
        return expansion;
    }

    /** @return the first edition of an expansion, whose name stands for all of them */
    public static Expansion getFirst(Expansion edition) {
        for (Expansion[] editions : EDITIONS) {
            if (Arrays.asList(editions).contains(edition))
                return editions[0];
        }
        return edition;
    }

    /** @return whether new games leave out this card, because the second edition of its expansion doesn't have it */
    public static boolean isLeftOut(Context context, Card card) {
        for (Expansion[] editions : EDITIONS) {
            if (editions[0] == card.getExpansion())
                return CardStatus.isRemoved(card) && get(context, editions[0]) == editions[1];
        }
        return false;
    }

    /** @return the editions that aren't chosen, whose presets are left out: none if the cards of both are used */
    public static List<Expansion> getOthers(Context context, Expansion expansion) {
        for (Expansion[] editions : EDITIONS) {
            if (editions[0] != expansion)
                continue;
            Expansion chosen = get(context, expansion);
            return chosen == editions[2] ? Collections.<Expansion>emptyList() : Collections.singletonList(chosen == editions[0] ? editions[1] : editions[0]);
        }
        return Collections.emptyList();
    }

    /**
     * @return the expansions that a preset is listed under with the editions chosen in the settings, or null if it is
     *         left out. Presets are made for the first or the second edition, but some work with both.
     */
    public static List<Expansion> getPresetExpansions(Context context, GameType type) {
        List<Expansion> listed = new ArrayList<Expansion>();
        for (Expansion edition : type.getExpansions()) {
            Expansion first = getFirst(edition);
            if (getOthers(context, first).contains(edition)) {
                if (edition != first || !isForBothEditions(type, first))
                    return null;
                edition = get(context, first);
            }
            listed.add(edition);
        }
        return listed;
    }

    /** @return whether a preset of the first edition needs none of its removed cards and has no version of its own for the second one */
    private static boolean isForBothEditions(GameType type, Expansion first) {
        for (Card card : CardSet.getCardSet(type, -1).getCards()) {
            if (card.getExpansion() == first && CardStatus.isRemoved(card))
                return false;
        }
        for (GameType other : GameType.values()) {
            if (!other.getNameOfAllVersions().equals(type.getNameOfAllVersions()))
                continue;
            for (Expansion edition : other.getExpansions()) {
                if (edition != first && getFirst(edition) == first)
                    return false;
            }
        }
        return true;
    }
}

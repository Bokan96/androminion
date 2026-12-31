package com.mehtank.androminion.util;

import java.util.EnumSet;
import java.util.Set;

import android.content.Context;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.Strings;
import com.vdom.api.Card;
import com.vdom.core.Cards;
import com.vdom.core.Cards.Kind;
import com.vdom.core.Expansion;

/** What is special about a card in the glossary: most cards have no status, as they are sold and can be played. */
public enum CardStatus {
    /** Left out of the second edition of its expansion. The rules are implemented, so it can still be played here. */
    REMOVED,
    /** Its rules aren't implemented, so it is only in the glossary */
    NOT_PLAYABLE;

    /** All second editions until 2024. Harem isn't one of them: it only got a new name, Farm. */
    private static final Set<Kind> REMOVED_CARDS = EnumSet.of(
            // Base and Intrigue, 2016
            Kind.Adventurer, Kind.Chancellor, Kind.Feast, Kind.Spy, Kind.Thief, Kind.Woodcutter,
            Kind.Coppersmith, Kind.GreatHall, Kind.Saboteur, Kind.Scout, Kind.SecretChamber, Kind.Tribute,
            // Seaside, Prosperity and Hinterlands, 2022
            Kind.Ambassador, Kind.Embargo, Kind.Explorer, Kind.GhostShip, Kind.Navigator, Kind.PearlDiver, Kind.PirateShip, Kind.SeaHag,
            Kind.Contraband, Kind.CountingHouse, Kind.Goons, Kind.Loan, Kind.Mountebank, Kind.RoyalSeal, Kind.Talisman, Kind.TradeRoute,
            Kind.Venture,
            Kind.Cache, Kind.Duchess, Kind.Embassy, Kind.IllGottenGains, Kind.Mandarin, Kind.NobleBrigand, Kind.NomadCamp, Kind.Oracle,
            Kind.SilkRoad,
            // Cornucopia, with the Prizes, and Guilds, 2024
            Kind.FarmingVillage, Kind.FortuneTeller, Kind.Harvest, Kind.HorseTraders, Kind.Tournament,
            Kind.BagofGold, Kind.Diadem, Kind.Followers, Kind.Princess, Kind.TrustySteed,
            Kind.Doctor, Kind.Masterpiece, Kind.Taxman);

    static boolean isRemoved(Card card) {
        return REMOVED_CARDS.contains(card.getKind());
    }

    /** @return null for a card without a status */
    public static CardStatus of(Card card) {
        Expansion expansion = card.getExpansion();
        if (expansion != null && !expansion.isPlayable())
            return NOT_PLAYABLE;
        return isRemoved(card) ? REMOVED : null;
    }

    /** @return a line of text about the card's status, or null if it has none */
    public static String describe(Context context, Card card) {
        Card original = Cards.getOriginalCard(card);
        if (original != card)
            return context.getString(R.string.card_changed, Strings.getCardName(original), context.getString(R.string.designer_changes_pref_title));
        CardStatus status = of(card);
        if (status == null)
            return null;
        if (status == NOT_PLAYABLE)
            return context.getString(R.string.card_not_playable);
        // Of these, the settings have an edition, see Editions
        return Editions.isLeftOut(context, card) ? context.getString(R.string.card_removed_edition, context.getString(R.string.settings_editions))
                : context.getString(R.string.card_removed);
    }
}

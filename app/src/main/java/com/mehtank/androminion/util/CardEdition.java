package com.mehtank.androminion.util;

import java.util.List;

import com.vdom.api.Card;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;

/** In which editions of its expansion a card is. Expansions with a single edition only have cards that are in BOTH. */
public enum CardEdition {
    BOTH,
    /** Left out of the second edition, see CardStatus */
    FIRST,
    /** New in the second edition */
    SECOND;

    public static CardEdition of(Card version) {
        Card card = Cards.getOriginalCard(version); // a changed card is listed next to it
        if (CardStatus.isRemoved(card))
            return FIRST;
        if (Cards.secondEditionCards.contains(card) || isNew(card, Expansion.Base, Expansion.Base2E)
                || isNew(card, Expansion.Intrigue, Expansion.Intrigue2E))
            return SECOND;
        return BOTH;
    }

    /** The cards of both editions belong to the expansion of the first one, but each edition has a list of its cards */
    private static boolean isNew(Card card, Expansion first, Expansion second) {
        List<Card> before = first.getKingdomCards();
        return card.getExpansion() == first && second.getKingdomCards().contains(card) && !before.contains(card);
    }
}

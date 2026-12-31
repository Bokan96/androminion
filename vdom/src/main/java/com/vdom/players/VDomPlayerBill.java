package com.vdom.players;

import java.util.ArrayList;
import java.util.Collections;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.CardPile;
import com.vdom.core.Cards;
import com.vdom.core.MoveContext;
import com.vdom.core.Type;
import com.vdom.core.Util;

/**
 * Bill plays Big Money: Treasures and Victory cards, and one kind of Action that draws cards, such as Smithy, more of
 * them as his deck grows. He plays Actions as Sarah does.
 *
 * Vera, Otto and Gus build on him: they buy other cards first (see specialBuy()) and fall back on his money.
 */
public class VDomPlayerBill extends VDomPlayerSarah {
    /** Cards that draw well in a deck of Treasures, best first. The first one in the game becomes Bill's. */
    private static final Card[] DRAWERS = { Cards.wharf, Cards.masquerade, Cards.courtyard, Cards.smithy, Cards.jackOfAllTrades,
            Cards.envoy, Cards.library, Cards.witchsHut, Cards.councilRoom, Cards.scholar, Cards.embassy, Cards.margraveChanged,
            Cards.guardDog, Cards.oracle, Cards.moat };

    /** Bill's card that draws, null if there is none in the game */
    protected Card drawer;

    @Override
    public void setupGameVariables(GameType gameType, Card[] cardsInPlay) {
        super.setupGameVariables(gameType, cardsInPlay);
        drawer = null;
        for (Card card : DRAWERS) {
            if (isInGame(card, cardsInPlay)) {
                drawer = card;
                break;
            }
        }
    }

    @Override
    public Card doBuy(MoveContext context) {
        return checkBuy(context, chooseBuy(context));
    }

    /** @return what to buy, before checkBuy() looks at the end of the game */
    protected Card chooseBuy(MoveContext context) {
        Card card = victoryBuy(context);
        if (card == null)
            card = specialBuy(context);
        if (card == null)
            card = moneyBuy(context);
        return card;
    }

    /** Colony and Province when they are worth it, Duchy and Estate near the end */
    protected Card victoryBuy(MoveContext context) {
        int coins = context.getCoinAvailableForBuy();
        if (buyable(context, Cards.colony))
            return Cards.colony;
        boolean colonies = game.isColonyInGame();
        if (colonies && coins >= 9 && buyable(context, Cards.platinum) && game.pileSize(Cards.colony) > 4)
            return Cards.platinum; // Platinum makes the Colonies
        if (buyable(context, Cards.province)) {
            // The first $8 makes a Gold, unless the game is already on its way
            boolean early = getMyCardCount(Cards.gold) == 0 && turnCount < 7 && provincesLeft() > 6;
            boolean colonyGame = colonies && game.pileSize(Cards.colony) > 5 && turnCount < 14;
            if (!early && !colonyGame)
                return Cards.province;
        }
        int left = provincesLeft();
        if (coins >= 5 && left <= 5 && buyable(context, Cards.duchy))
            return Cards.duchy;
        if (coins >= 2 && coins <= 4 && left <= 2 && buyable(context, Cards.estate))
            return Cards.estate;
        return null;
    }

    /** Bill: his card that draws, more of them as the deck grows */
    protected Card specialBuy(MoveContext context) {
        int coins = context.getCoinAvailableForBuy();
        if (drawer != null && coins < 6 && buyable(context, drawer) && getMyCardCount(drawer) < drawersWanted())
            return drawer;
        return null;
    }

    /** One card that draws at first, another for about every 11 cards more */
    private int drawersWanted() {
        return Math.min(3, 1 + Math.max(0, getAllCards().size() - 5) / 11);
    }

    /** Platinum, Gold or Silver, whatever the coins buy */
    protected Card moneyBuy(MoveContext context) {
        int coins = context.getCoinAvailableForBuy();
        if (coins >= 9 && buyable(context, Cards.platinum))
            return Cards.platinum;
        if (coins >= 6 && buyable(context, Cards.gold))
            return Cards.gold;
        if (coins >= 3 && buyable(context, Cards.silver))
            return Cards.silver;
        return null;
    }

    /** @return whether the card can be bought now, without an Embargo or a Curse with it */
    protected boolean buyable(MoveContext context, Card card) {
        return card != null && context.canBuy(card) && context.getEmbargosIfCursesLeft(card) == 0;
    }

    /** The Provinces left, or the Colonies if there are fewer */
    protected int provincesLeft() {
        int left = game.pileSize(Cards.province);
        if (game.isColonyInGame())
            left = Math.min(left, game.pileSize(Cards.colony));
        return left;
    }

    /** @return how many of this player's cards pass the test */
    protected int countMine(CardTest test) {
        int count = 0;
        for (Card card : getAllCards()) {
            if (test.passes(card))
                count++;
        }
        return count;
    }

    protected interface CardTest {
        boolean passes(Card card);
    }

    /** @return whether a card is one of the cards in the game */
    protected static boolean isInGame(Card card, Card[] cardsInPlay) {
        for (Card c : cardsInPlay) {
            if (c.equals(card))
                return true;
        }
        return false;
    }

    /** @return the Action cards of the Kingdom that pass the test, most expensive first */
    protected static ArrayList<Card> kingdomActions(Card[] cardsInPlay, CardTest test) {
        ArrayList<Card> cards = new ArrayList<Card>();
        for (Card card : cardsInPlay) {
            if (card.is(Type.Action) && Cards.isKingdomCard(card) && test.passes(card) && !cards.contains(card))
                cards.add(card);
        }
        Collections.sort(cards, new Util.CardCostComparatorDesc()); // List.sort needs Android 7
        return cards;
    }

    /** @return the card a buy from this pile gets: for a split pile such as Catapult/Rocks the card on top */
    protected Card topOf(Card card) {
        CardPile pile = game.getPile(card);
        return pile != null && !pile.isEmpty() && pile.topCard() != null ? pile.topCard() : card;
    }

    /** @return the card that stands for the pile of this card in the Kingdom, e.g. Catapult/Rocks for Catapult */
    protected Card pileOf(Card card) {
        CardPile pile = game.getPile(card);
        return pile != null && pile.placeholderCard() != null ? pile.placeholderCard() : card;
    }

    /** @return the first card in the list that can be bought now, or null */
    protected Card firstBuyable(MoveContext context, ArrayList<Card> cards) {
        for (Card card : cards) {
            if (buyable(context, card))
                return card;
        }
        return null;
    }

    @Override
    public String getPlayerName(boolean maskName) {
        return maskName ? "Player " + (playerNumber + 1) : "Bill";
    }
}

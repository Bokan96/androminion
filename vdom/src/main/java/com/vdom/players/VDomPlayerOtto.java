package com.vdom.players;

import java.util.ArrayList;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.Cards;
import com.vdom.core.MoveContext;
import com.vdom.core.Type;

/**
 * Otto builds an engine: villages, Actions that draw and +Buy instead of Silver, Gold with $6 or more, and Provinces from
 * turn 7, or earlier once his deck draws much of itself; then often more than one in a turn. He plays villages first,
 * then the cards that draw, then the rest. In a game without such cards he plays money, as Bill does.
 */
public class VDomPlayerOtto extends VDomPlayerBill {
    /** Up to this turn he builds, unless the deck is ready earlier */
    private static final int LAST_BUILDING_TURN = 7;
    private static final int MAX_ACTIONS = 14;

    /** Cards of this game, the expensive ones first */
    private ArrayList<Card> villages, labs, draws, plusBuys;

    @Override
    public void setupGameVariables(GameType gameType, Card[] cardsInPlay) {
        super.setupGameVariables(gameType, cardsInPlay);
        villages = kingdomActions(cardsInPlay, c -> c.getAddActions() >= 2);
        labs = kingdomActions(cardsInPlay, c -> c.getAddActions() == 1 && c.getAddCards() >= 2);
        draws = kingdomActions(cardsInPlay, c -> c.getAddActions() == 0 && c.getAddCards() >= 2);
        plusBuys = kingdomActions(cardsInPlay, c -> c.getAddBuys() >= 1);
    }

    /** @return whether the game has the parts of an engine: something that draws and enough actions for it */
    private boolean hasEngine() {
        return !labs.isEmpty() || !draws.isEmpty() && !villages.isEmpty();
    }

    /** @return whether the deck draws enough of itself to start buying Provinces */
    private boolean isReady() {
        if (!hasEngine() || turnCount >= LAST_BUILDING_TURN || provincesLeft() <= 6)
            return true;
        int drawn = 0;
        ArrayList<Card> cards = getAllCards();
        for (Card card : cards) {
            if (card.is(Type.Action))
                drawn += card.getAddCards();
        }
        return drawn * 2 >= cards.size();
    }

    @Override
    protected Card victoryBuy(MoveContext context) {
        if (!isReady() && !buyable(context, Cards.colony))
            return null; // still building
        return super.victoryBuy(context);
    }

    @Override
    protected Card specialBuy(MoveContext context) {
        if (!hasEngine() || turnCount >= LAST_BUILDING_TURN + 6 || actionCardCount >= MAX_ACTIONS)
            return super.specialBuy(context);
        int coins = context.getCoinAvailableForBuy();
        Card lab = firstBuyable(context, labs);
        // Money for the engine to draw: Gold, unless a good card that draws can be had
        if (coins >= 6 && buyable(context, Cards.gold) && (lab == null || lab.getCost(context) < 5))
            return null;
        int villagesOwned = countMine(c -> c.is(Type.Action) && c.getAddActions() >= 2);
        int terminalsOwned = countMine(c -> c.is(Type.Action) && c.getAddActions() == 0);
        int drawsOwned = countMine(c -> c.is(Type.Action) && c.getAddActions() == 0 && c.getAddCards() >= 2);
        // Enough actions for the terminal cards first
        if (terminalsOwned > villagesOwned) {
            Card village = firstBuyable(context, villages);
            if (village != null)
                return village;
        }
        if (lab != null)
            return lab;
        // Not more cards that draw than the deck can use
        if (terminalsOwned <= villagesOwned && drawsOwned < 1 + getAllCards().size() / 7) {
            Card draw = firstBuyable(context, draws);
            if (draw != null)
                return draw;
        }
        if (turnCount >= 4 && countMine(c -> c.is(Type.Action) && c.getAddBuys() >= 1) == 0) {
            Card plusBuy = firstBuyable(context, plusBuys);
            if (plusBuy != null)
                return plusBuy;
        }
        return null;
    }

    @Override
    public Card doAction(MoveContext context) {
        // Villages and other cards that give actions first, as Sarah plays them; then the card that draws most
        ArrayList<Card> hand = context.getPlayer().getActionsInHand(context.player);
        Card draw = null;
        for (Card card : hand) {
            if (!context.canPlay(card) || card.equals(Cards.rats))
                continue;
            if (card.getAddActions() > 0)
                return super.doAction(context);
            if (card.getAddCards() >= 2 && (draw == null || card.getAddCards() > draw.getAddCards()))
                draw = card;
        }
        if (draw != null)
            return context.player.fromHand(draw);
        return super.doAction(context);
    }

    @Override
    public String getPlayerName(boolean maskName) {
        return maskName ? "Player " + (playerNumber + 1) : "Otto";
    }
}

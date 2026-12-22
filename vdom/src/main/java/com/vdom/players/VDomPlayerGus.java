package com.vdom.players;

import java.util.ArrayList;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.Cards;
import com.vdom.core.GetCardsInGameOptions;
import com.vdom.core.MoveContext;
import com.vdom.core.Type;

/**
 * Gus goes for points early. With Gardens he gets many cheap cards with Workshop-like cards and +Buy, then the
 * Gardens; with Duke the Duchies and Dukes; with Silk Road the Victory cards. In other games he buys Duchies and
 * Estates earlier than the others. When he is ahead, he tries to end the game by emptying piles.
 */
public class VDomPlayerGus extends VDomPlayerBill {
    private enum Plan { GARDENS, DUKE, SILK_ROAD, RUSH }

    /** Cards that gain a card costing up to 4, or give +Buy, cheap first in their list */
    private static final Card[] GAINERS = { Cards.workshop, Cards.ironworks, Cards.armory, Cards.woodcutter, Cards.groom, Cards.hamlet };
    private static final int MAX_GAINERS = 7;
    /** The turn from which he buys Duchies and Estates when there is no Victory card of his own */
    private static final int RUSH_TURN = 9;

    private Plan plan;
    private final ArrayList<Card> gainers = new ArrayList<Card>();

    @Override
    public void setupGameVariables(GameType gameType, Card[] cardsInPlay) {
        super.setupGameVariables(gameType, cardsInPlay);
        plan = isInGame(Cards.gardens, cardsInPlay) ? Plan.GARDENS : isInGame(Cards.duke, cardsInPlay) ? Plan.DUKE
                : isInGame(Cards.silkRoad, cardsInPlay) ? Plan.SILK_ROAD : Plan.RUSH;
        gainers.clear();
        for (Card card : GAINERS) {
            if (isInGame(card, cardsInPlay))
                gainers.add(card);
        }
        // Cheap +Buy cards help as well
        for (Card card : kingdomActions(cardsInPlay, c -> c.getAddBuys() >= 1 && c.getCost(null) <= 4))
            if (!gainers.contains(card))
                gainers.add(card);
    }

    @Override
    public Card doBuy(MoveContext context) {
        Card card = chooseBuy(context);
        if (Cards.copper.equals(card)) {
            // checkBuy() never takes Copper; ask it only about the end of the game
            Card end = checkBuy(context, null);
            return end != null ? end : card;
        }
        return checkBuy(context, card);
    }

    @Override
    protected Card chooseBuy(MoveContext context) {
        Card pileOut = pileOut(context);
        if (pileOut != null)
            return pileOut;
        return super.chooseBuy(context);
    }

    @Override
    protected Card victoryBuy(MoveContext context) {
        int coins = context.getCoinAvailableForBuy();
        if (coins >= 8 || plan == Plan.RUSH && turnCount < RUSH_TURN)
            return super.victoryBuy(context);
        switch (plan) {
        case GARDENS:
            if (buyable(context, Cards.gardens) && (turnCount >= 5 || countMine(c -> gainers.contains(c)) >= 3))
                return Cards.gardens;
            if (game.pileSize(Cards.gardens) == 0 || provincesLeft() <= 3) {
                if (coins >= 5 && buyable(context, Cards.duchy))
                    return Cards.duchy;
                if (coins >= 2 && buyable(context, Cards.estate))
                    return Cards.estate;
            }
            break;
        case DUKE:
            if (coins >= 5 && turnCount >= 6) {
                int duchies = getMyCardCount(Cards.duchy), dukes = getMyCardCount(Cards.duke);
                if (dukes < duchies && buyable(context, Cards.duke))
                    return Cards.duke;
                if (buyable(context, Cards.duchy))
                    return Cards.duchy;
            }
            break;
        case SILK_ROAD:
            if (coins >= 4 && coins <= 5 && turnCount >= 4 && buyable(context, Cards.silkRoad))
                return Cards.silkRoad;
            if (turnCount >= RUSH_TURN) {
                if (coins >= 5 && buyable(context, Cards.duchy))
                    return Cards.duchy;
                if (coins >= 2 && buyable(context, Cards.estate))
                    return Cards.estate;
            }
            break;
        case RUSH:
            if (coins >= 5 && buyable(context, Cards.duchy))
                return Cards.duchy;
            if (coins >= 2 && turnCount >= RUSH_TURN + 2 && buyable(context, Cards.estate))
                return Cards.estate;
            break;
        }
        return super.victoryBuy(context);
    }

    @Override
    protected Card specialBuy(MoveContext context) {
        if (plan == Plan.GARDENS || plan == Plan.SILK_ROAD) {
            if (countMine(c -> gainers.contains(c)) < MAX_GAINERS) {
                Card gainer = firstBuyable(context, gainers);
                if (gainer != null)
                    return gainer;
            }
        }
        return super.specialBuy(context);
    }

    @Override
    protected Card moneyBuy(MoveContext context) {
        Card card = super.moneyBuy(context);
        // For Gardens every card counts, even a Copper
        if (card == null && plan == Plan.GARDENS && buyable(context, Cards.copper))
            return Cards.copper;
        return card;
    }

    /**
     * When he is ahead and two piles are empty: a card from the smallest other pile, to end the game soon.
     * The buy that ends it is checkBuy()'s.
     */
    private Card pileOut(MoveContext context) {
        if (game.emptyPiles() < 2 || calculateLead(null) <= 0)
            return null;
        Card best = null;
        for (Card card : context.getCardsInGame(GetCardsInGameOptions.Buyables)) {
            if (!Cards.isSupplyCard(card) || card.is(Type.Event) || card.is(Type.Project) || !buyable(context, card)
                    || card.equals(Cards.curse) || game.pileSize(card) > 3)
                continue;
            if (best == null || game.pileSize(card) < game.pileSize(best))
                best = card;
        }
        return best;
    }

    // Workshop and the like gain Gardens, Silk Road or more of themselves
    @Override
    public Card workshop_cardToObtain(MoveContext context) {
        Card card = cardToGain(context);
        return card != null ? card : super.workshop_cardToObtain(context);
    }

    @Override
    public Card ironworks_cardToObtain(MoveContext context) {
        Card card = cardToGain(context);
        return card != null ? card : super.ironworks_cardToObtain(context);
    }

    @Override
    public Card armory_cardToObtain(MoveContext context) {
        Card card = cardToGain(context);
        return card != null ? card : super.armory_cardToObtain(context);
    }

    /** @return the card to gain with a card that gains one costing up to 4, or null for the usual choice */
    private Card cardToGain(MoveContext context) {
        Card points = plan == Plan.GARDENS ? Cards.gardens : plan == Plan.SILK_ROAD ? Cards.silkRoad : null;
        if (points != null && turnCount >= 4 && game.pileSize(points) > 0 && context.getEmbargosIfCursesLeft(points) == 0)
            return points;
        if (points != null) {
            for (Card gainer : gainers) {
                if (gainer.getCost(context) <= 4 && Cards.isSupplyCard(gainer) && game.pileSize(gainer) > 0)
                    return gainer;
            }
            if (game.pileSize(Cards.silver) > 0)
                return Cards.silver;
        }
        return null;
    }

    @Override
    public String getPlayerName(boolean maskName) {
        return maskName ? "Player " + (playerNumber + 1) : "Gus";
    }
}

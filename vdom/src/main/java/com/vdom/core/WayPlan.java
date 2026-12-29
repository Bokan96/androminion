package com.vdom.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.vdom.api.Card;

/**
 * How a computer player uses a Way (Menagerie): it compares its Action phase as usual with one in which a card is played
 * as a Way first. What a card brings is estimated in coins.
 */
class WayPlan {
    /** An estimate has to be better by this much before a card isn't played for what is written on it */
    private static final double MARGIN = 0.35;

    final Card card, way;

    private WayPlan(Card card, Card way) {
        this.card = card;
        this.way = way;
    }

    /**
     * @param usual the card that the player would play next, or null for none
     * @return null if no Way is better than that
     */
    static WayPlan find(BasePlayer ai, MoveContext context, Card usual) {
        // Cards that give Actions go first, and leave the others to be compared
        if (usual != null && usual.getAddActions() > 0 || context.getActions() < 1)
            return null;
        List<Card> ways = Arrays.asList(context.game.getCardsInGame(GetCardsInGameOptions.Templates, false, Type.Way));
        if (ways.isEmpty())
            return null;
        ArrayList<Card> actions = new ArrayList<Card>();
        for (Card card : context.player.getActionsInHand(context.player)) {
            if (context.canPlay(card) && !card.equals(context.game.wayOfTheMouseCard))
                actions.add(card);
        }
        if (actions.isEmpty())
            return null;

        WayPlan plan = new WayPlan(null, null);
        Estimate estimate = new Estimate(ai, context, usual != null);
        double best = estimate.best(actions, null, context.getActions()) + MARGIN;
        ArrayList<Card> tried = new ArrayList<Card>();
        for (Card card : actions) {
            if (tried.contains(card))
                continue;
            tried.add(card);
            for (Card way : ways) {
                double value = estimate.asWay(card, way);
                if (value <= 0)
                    continue;
                value += estimate.best(actions, card, context.getActions() - 1 + estimate.actionsOf(card, way));
                if (value > best) {
                    best = value;
                    plan = new WayPlan(card, way);
                }
            }
        }
        return plan.card == null ? null : plan;
    }

    private static class Estimate {
        private final BasePlayer ai;
        private final MoveContext context;
        private final Player player;
        private final boolean playsCards, hasJunk;
        /** What a card from the deck brings on average */
        private final double cardValue;
        private final boolean isLate;

        Estimate(BasePlayer ai, MoveContext context, boolean playsCards) {
            this.ai = ai;
            this.context = context;
            this.player = context.player;
            this.playsCards = playsCards;
            hasJunk = ai.hasJunkToTrash(context);
            cardValue = 0.2 + (double) player.getCurrencyTotal(context) / Math.max(1, player.getAllCards().size());
            isLate = context.game.getPile(Cards.province).getCount() <= 4;
        }

        /** @return what the best of the cards bring together, with as many Actions; one copy of a card can be left out */
        double best(List<Card> cards, Card without, int actions) {
            ArrayList<Double> values = new ArrayList<Double>();
            boolean left = false;
            for (Card card : cards) {
                if (!left && card.equals(without))
                    left = true;
                else
                    values.add(played(card));
            }
            Collections.sort(values, Collections.reverseOrder());
            double sum = 0;
            for (int i = 0; i < Math.min(actions, values.size()); i++)
                sum += Math.max(0, values.get(i));
            return sum;
        }

        private double plain(Card card, double cards, double coins) {
            return card.getAddCards() * cards + card.getAddGold() * coins + 0.3 * card.getAddBuys() + card.getAddVictoryTokens()
                    + 0.8 * card.getAddCoffers() + 0.4 * card.getAddVillagers();
        }

        /** What a card brings when it is played for its text */
        double played(Card card) {
            if (!playsCards || card.equals(Cards.rats) || card.trashForced() && !hasJunk)
                return 0;
            if (card.equals(Cards.treasureMap)) {
                int maps = 0;
                for (Card c : player.getHand())
                    maps += c.equals(Cards.treasureMap) ? 1 : 0;
                return maps > 1 ? 8 : 0;
            }
            double value = plain(card, cardValue, 1);
            // The cost says how good the rest of the text is
            if (card.getDescription().length() > 0)
                value = Math.max(value, 0.5 * ai.getCardCoinCostEquivalent(context, card)) + (card.is(Type.Attack, player) ? 0.8 : 0);
            return value;
        }

        int actionsOf(Card card, Card way) {
            if (way.equals(Cards.wayOfTheChameleon))
                return card.getAddActions();
            if (way.equals(Cards.wayOfTheMouse))
                return context.game.wayOfTheMouseCard == null ? 0 : context.game.wayOfTheMouseCard.getAddActions();
            return way.getAddActions();
        }

        /** What a card brings when it is played as a Way, without the Actions */
        double asWay(Card card, Card way) {
            int hand = player.getHand().size() - 1; // without the card itself
            switch (way.getKind()) {
                case WayOfTheButterfly: {
                    Card target = context.game.getGamePile(card).isRealPile() ? ai.wayOfTheButterfly_cardToGain(context, card.getCost(context) + 1, card.getDebtCost(context), card.costPotion()) : null;
                    if (target == null || target.getCost(context) != card.getCost(context) + 1 || target.costPotion() != card.costPotion())
                        return 0;
                    return target.equals(Cards.province) ? 5 : played(card) > 0 ? 0 : 1;
                }
                case WayOfTheCamel: // these two only for a card that does nothing now: more often, they lost games
                    return context.game.isPileEmpty(Cards.gold) || isLate ? 0 : 1;
                case WayOfTheRat:
                    return ai.wayOfTheRat_treasureToDiscard(context, way) == null || context.game.isPileEmpty(card) || isLate ? 0 : 1;
                case WayOfTheChameleon:
                    return played(card) <= 0 ? 0 : played(card) - plain(card, cardValue, 1) + plain(card, 1, cardValue);
                case WayOfTheHorse:
                    return 2 * cardValue - 0.3 * card.getCost(context);
                case WayOfTheMouse:
                    return context.game.wayOfTheMouseCard == null ? 0 : played(context.game.wayOfTheMouseCard);
                case WayOfTheOwl:
                    return Math.max(0, 6 - hand) * cardValue;
                case WayOfTheSeal:
                    return 1.4;
                case WayOfTheSquirrel:
                    return 1.7 * cardValue;
                case WayOfTheFrog: // these four don't bring anything that can be estimated
                case WayOfTheGoat:
                case WayOfTheMole:
                case WayOfTheTurtle:
                    return 0;
                case WayOfTheWorm:
                    return context.game.isPileEmpty(Cards.estate) ? 0 : isLate ? 1.6 : 0.6;
                default: // Monkey, Mule, Otter, Ox, Pig and Sheep have no text
                    return plain(way, cardValue, 1);
            }
        }
    }
}

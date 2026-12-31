package com.vdom.players;

import java.util.ArrayList;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.Cards;
import com.vdom.core.MoveContext;
import com.vdom.core.Type;

/**
 * Vera attacks: she buys the strongest Attacks of the game first, two or three of them (more with villages), and plays
 * them before anything else. Otherwise she buys money as Bill does.
 */
public class VDomPlayerVera extends VDomPlayerBill {
    /** Attacks, those that hurt most first: Curses, then smaller hands, then the rest */
    private static final Card[] ATTACKS = { Cards.witch, Cards.mountebank, Cards.seaHag, Cards.youngWitch, Cards.familiar, Cards.swampHag,
            Cards.soothsayer, Cards.witchsHut, Cards.torturer, Cards.jester, Cards.cultist, Cards.goons, Cards.margrave, Cards.margraveChanged, Cards.berserker, Cards.ghostShip, Cards.militia,
            Cards.rabble, Cards.minion, Cards.legionary, Cards.villain, Cards.urchin, Cards.cutpurse, Cards.bandit, Cards.pirateShip,
            Cards.swindler, Cards.saboteur, Cards.fortuneTeller, Cards.bureaucrat, Cards.oracle, Cards.spy, Cards.thief };
    private static final int MAX_ATTACKS = 2;

    /** The Attacks of this game, best first */
    private final ArrayList<Card> attacks = new ArrayList<Card>();
    /** The villages of this game, best first */
    private ArrayList<Card> villages = new ArrayList<Card>();

    @Override
    public void setupGameVariables(GameType gameType, Card[] cardsInPlay) {
        super.setupGameVariables(gameType, cardsInPlay);
        attacks.clear();
        for (Card card : ATTACKS) {
            if (isInGame(card, cardsInPlay))
                attacks.add(card);
        }
        // Other Attacks of the game come after them, the expensive ones first, those that trash her own cards last
        for (Card card : kingdomActions(cardsInPlay, c -> c.is(Type.Attack) && !c.trashForced()))
            if (!attacks.contains(card))
                attacks.add(card);
        for (Card card : kingdomActions(cardsInPlay, c -> c.is(Type.Attack) && c.trashForced()))
            if (!attacks.contains(card))
                attacks.add(card);
        villages = kingdomActions(cardsInPlay, c -> c.getAddActions() >= 2);
    }

    @Override
    protected Card specialBuy(MoveContext context) {
        int coins = context.getCoinAvailableForBuy();
        int owned = countMine(c -> c.is(Type.Attack));
        int villagesOwned = countMine(c -> c.is(Type.Action) && c.getAddActions() >= 2);
        if (owned < MAX_ATTACKS + Math.min(villagesOwned, 2)) {
            // Only one Attack that trashes her own cards (Catapult, Ambassador): more of them trash her money as well
            boolean trashing = countMine(c -> c.is(Type.Attack) && c.trashForced()) > 0;
            for (Card attack : attacks) {
                if (!buyable(context, attack) || trashing && topOf(attack).trashForced())
                    continue;
                // Not a cheap Attack for the coins of a Gold
                if (coins >= 6 && attack.getCost(context) < 5 && buyable(context, Cards.gold))
                    continue;
                return attack;
            }
        }
        // A village, so that she can play two Attacks in one turn
        if (owned >= 2 && villagesOwned < owned - 1 && coins <= 5) {
            Card village = firstBuyable(context, villages);
            if (village != null)
                return village;
        }
        return super.specialBuy(context);
    }

    @Override
    public Card doAction(MoveContext context) {
        // Villages first, as Sarah plays them; then the best Attack
        ArrayList<Card> hand = context.getPlayer().getActionsInHand(context.player);
        for (Card card : hand) {
            if (context.canPlay(card) && card.getAddActions() > 0 && !card.equals(Cards.rats))
                return super.doAction(context);
        }
        // Her best Attack; not one that trashes one of her cards (Catapult) when none is worth trashing, Sarah leaves
        // those out as well
        boolean junk = hasJunkToTrash(context);
        Card best = null;
        int bestRank = Integer.MAX_VALUE;
        for (Card card : hand) {
            if (!context.canPlay(card) || !card.is(Type.Attack, context.player) || card.trashForced() && !junk)
                continue;
            int rank = attacks.indexOf(card);
            if (rank < 0)
                rank = attacks.indexOf(pileOf(card)); // e.g. Catapult, in the list as Catapult/Rocks
            if (rank < 0)
                rank = attacks.size();
            if (rank < bestRank) {
                best = card;
                bestRank = rank;
            }
        }
        if (best != null)
            return context.player.fromHand(best);
        return super.doAction(context);
    }

    @Override
    public String getPlayerName(boolean maskName) {
        return maskName ? "Player " + (playerNumber + 1) : "Vera";
    }
}

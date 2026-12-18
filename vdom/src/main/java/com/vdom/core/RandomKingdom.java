package com.vdom.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.core.CardSet.ExpansionAllocation;

/**
 * The cards of a random game, drawn before the game starts, so that the app can show them and the player can swap
 * single cards. They are drawn from the same arguments as the engine's own random game, see
 * Game.processNewGameArgs() and Game.initCards(), and then given to the game as its cards with "-cards=".
 */
public class RandomKingdom {
    private List<Expansion> expansions;
    private List<Expansion> excluded;
    private int expansionLimit = 0;
    private ExpansionAllocation allocation = ExpansionAllocation.Random;
    private int events = 0, projects = 0, landmarks = 0, ways = 0;
    private boolean splitSideways = false, keepSidewaysWithExpansion = false;
    /** In percent, or -1 for the share of Prosperity or Dark Ages cards, see Game.initCards() */
    private int platColonyChance = -1, sheltersChance = -1;
    private final Random rand = new Random();

    private final List<Card> cards = new ArrayList<Card>();
    private Card bane;
    private Card wayOfTheMouseCard;
    private boolean platColony, shelters;

    /** @param args the start command of a random game, as the app makes it */
    public RandomKingdom(List<String> args) {
        for (String arg : args) {
            String lower = arg.toLowerCase();
            if (arg.startsWith(GameType.Random.name()) || lower.startsWith("-type")) {
                String[] parts = arg.substring(lower.startsWith("-type") ? 5 : 0).split("-");
                expansions = new ArrayList<Expansion>();
                for (int i = 1; i < parts.length; i++)
                    expansions.add(Expansion.valueOf(parts[i]));
            } else if (lower.startsWith("-randomexcludes")) {
                String[] parts = arg.substring("-randomexcludes".length()).split("-");
                excluded = new ArrayList<Expansion>();
                for (int i = 1; i < parts.length; i++)
                    excluded.add(Expansion.valueOf(parts[i]));
            } else if (lower.startsWith("-eventcards")) {
                events = Integer.parseInt(arg.substring("-eventcards".length()));
            } else if (lower.startsWith("-projectcards")) {
                projects = Integer.parseInt(arg.substring("-projectcards".length()));
            } else if (lower.startsWith("-landmarkcards")) {
                landmarks = Integer.parseInt(arg.substring("-landmarkcards".length()));
            } else if (lower.startsWith("-waycards")) {
                ways = Integer.parseInt(arg.substring("-waycards".length()));
            } else if (lower.equals("-splitmaxsidewayscards")) {
                splitSideways = true;
            } else if (lower.equals("-sidewayscardswithexpansion")) {
                keepSidewaysWithExpansion = true;
            } else if (lower.startsWith("-limitrandom")) {
                expansionLimit = Integer.parseInt(arg.substring("-limitrandom".length()));
            } else if (lower.startsWith("-randomallocation")) {
                allocation = ExpansionAllocation.valueOf(arg.substring("-randomallocation".length()));
            } else if (lower.startsWith("-platcolony")) {
                platColonyChance = Integer.parseInt(arg.substring("-platcolony".length()));
            } else if (lower.startsWith("-useshelters")) {
                sheltersChance = Integer.parseInt(arg.substring("-useshelters".length()));
            }
        }
        draw();
    }

    /** Draws all cards again. Only call this when no game is running: the engine's random numbers are used. */
    public void draw() {
        CardSet.rand = rand; // a game sets its own, see Game.setSeed()
        CardSet set = CardSet.getCardSet(GameType.Random, -1, expansions, excluded, expansionLimit, allocation, events, projects,
                landmarks, ways, !splitSideways, keepSidewaysWithExpansion, false);
        cards.clear();
        cards.addAll(set.getCards());
        bane = set.getBaneCard();
        wayOfTheMouseCard = set.getWayOfTheMouseCard();
        int kingdom = 0, prosperity = 0, darkAges = 0;
        List<Card> piles = new ArrayList<Card>(cards);
        if (bane != null)
            piles.add(bane);
        for (Card card : piles) {
            if (!Cards.isKingdomCard(card))
                continue;
            kingdom++;
            if (card.getExpansion() == Expansion.Prosperity)
                prosperity++;
            if (card.getExpansion() == Expansion.DarkAges)
                darkAges++;
        }
        platColony = rand.nextDouble() < chance(platColonyChance, prosperity, kingdom);
        shelters = rand.nextDouble() < chance(sheltersChance, darkAges, kingdom);
    }

    private static double chance(int percent, int cards, int kingdom) {
        if (percent >= 0)
            return percent / 100.0;
        return kingdom == 0 ? 0 : cards / (double) kingdom;
    }

    /** Replaces one card by another of the same kind. The cards that depend on it change with it. */
    public void swap(Card card) {
        if (card.equals(bane)) {
            bane = pick(getKingdomPool(), true);
            return;
        }
        if (card.equals(wayOfTheMouseCard)) {
            wayOfTheMouseCard = pick(getKingdomPool(), false);
            return;
        }
        int index = cards.indexOf(card);
        if (index < 0)
            return;
        List<Card> pool = isSideways(card) ? getSidewaysPool(card) : getKingdomPool();
        pool.removeAll(cards);
        pool.remove(bane);
        pool.remove(wayOfTheMouseCard);
        if (pool.isEmpty())
            return;
        cards.set(index, pool.get(rand.nextInt(pool.size())));
        if (!cards.contains(Cards.youngWitch))
            bane = null;
        else if (bane == null)
            bane = pick(getKingdomPool(), true);
        if (!cards.contains(Cards.wayOfTheMouse))
            wayOfTheMouseCard = null;
        else if (wayOfTheMouseCard == null)
            wayOfTheMouseCard = pick(getKingdomPool(), false);
    }

    /** @return a bane for Young Witch, or a card for Way of the Mouse, that isn't on the table yet */
    private Card pick(List<Card> pool, boolean forBane) {
        pool.removeAll(cards);
        pool.remove(bane);
        pool.remove(wayOfTheMouseCard);
        Collections.shuffle(pool, rand);
        for (Card card : pool) {
            if (forBane ? CardSet.isValidBane(card) : CardSet.isValidWayOfTheMouseCard(card))
                return card;
        }
        return null;
    }

    private static boolean isSideways(Card card) {
        return card.is(Type.Event) || card.is(Type.Project) || card.is(Type.Landmark) || card.is(Type.Way);
    }

    /** @return the expansions the cards come from, as CardSet.getCardSet() takes them */
    private List<Expansion> getExpansions() {
        List<Expansion> result = new ArrayList<Expansion>();
        boolean all = expansions == null || expansions.isEmpty();
        for (Expansion expansion : all ? Arrays.asList(Expansion.values()) : expansions) {
            if ((all && expansion.isAggregate()) || !expansion.isPlayable() || (excluded != null && excluded.contains(expansion)))
                continue;
            result.add(expansion);
        }
        return result;
    }

    private List<Card> getKingdomPool() {
        List<Card> pool = new ArrayList<Card>();
        for (Expansion expansion : getExpansions()) {
            for (Card card : expansion.getKingdomCards()) {
                if (!pool.contains(card))
                    pool.add(card);
            }
        }
        return pool;
    }

    /** @return the events, projects, landmarks or ways that could replace this one */
    private List<Card> getSidewaysPool(Card card) {
        List<Card> pool = new ArrayList<Card>();
        List<Expansion> from = keepSidewaysWithExpansion ? getExpansions() : Arrays.asList(Expansion.values());
        for (Expansion expansion : from) {
            List<Card> sideways = card.is(Type.Event) ? expansion.getEventCards() : card.is(Type.Project) ? expansion.getProjectCards()
                    : card.is(Type.Landmark) ? expansion.getLandmarkCards() : expansion.getWayCards();
            for (Card other : sideways) {
                if (!pool.contains(other))
                    pool.add(other);
            }
        }
        return pool;
    }

    /** @return the cards, as the app shows them before a game, see CardSet */
    public CardSet getCardSet() {
        return new CardSet(cards.toArray(new Card[0]), bane, platColony ? CardSet.UseOptionalCards.Use : CardSet.UseOptionalCards.DontUse,
                shelters ? CardSet.UseOptionalCards.Use : CardSet.UseOptionalCards.DontUse, null, wayOfTheMouseCard);
    }

    /** @return the cards for the argument "-cards=" of the game, see Game.initCards() */
    public String[] getCardNames() {
        List<String> names = new ArrayList<String>();
        for (Card card : cards)
            names.add(card.getSafeName());
        if (bane != null)
            names.add(Game.BANE + bane.getSafeName());
        if (wayOfTheMouseCard != null)
            names.add(Game.WAY_OF_THE_MOUSE + wayOfTheMouseCard.getSafeName());
        if (platColony) {
            names.add(Cards.platinum.getSafeName());
            names.add(Cards.colony.getSafeName());
        }
        if (shelters)
            names.add("Shelters");
        return names.toArray(new String[0]);
    }
}

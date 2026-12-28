package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.List;

import com.mehtank.androminion.util.CardGroup;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;


/**
 * Keeps track of all the cards in play
 */
public class GameTableViews {
	private static final String TAG = "GameTableViews";
	
    static double textScale = 0.8;
    static ArrayList<MyCard> cardsInPlay = new ArrayList<MyCard>();
    static List<Card> druidBoons = new ArrayList<Card>();
    static Card wayOfTheMouseCard;

    static void clearCards() {
    	cardsInPlay.clear();
    }
    static void addCard(int id, MyCard c) {
    	cardsInPlay.add(id, c);
    }
    static void setDruidBoons(List<Card> val) {
    	druidBoons = val;
    }
    static List<Card> getDruidBoons() {
    	return druidBoons;
    }
    static void setWayOfTheMouseCard(Card val) {
    	wayOfTheMouseCard = val;
    }
    static Card getWayOfTheMouseCard() {
    	return wayOfTheMouseCard;
    }
	/**
	 * Fill the CardGroup object
	 * @param cg CardGroup to fill
	 * @param cards Array of Card-IDs
	 */
	public static void newCardGroup(CardGroup cg, int[] cards) {
		newCardGroup(cg, cards, null, null);
	}

	/**
	 * @param coins see GameStatus.handCoins; may be null
	 * @param points see GameStatus.handPoints; may be null
	 */
	public static void newCardGroup(CardGroup cg, int[] cards, int[] coins, int[] points) {
		cg.clear();
		for (int i = 0; i < cards.length; i++) {
			int c = cards[i];
			cg.addCard(cardsInPlay.get(Math.abs(c)), Math.signum(c) >= 0, coins != null && i < coins.length ? coins[i] : -1,
					points != null && i < points.length ? points[i] : -1);
		}
	}
	
	public static void newSingleCardGroup(CardGroup cg, int card) {
		cg.clear();
		if (card >= 0)
			cg.addCard(cardsInPlay.get(card));
	}
	
	public static MyCard intToMyCard(int card) {
		return cardsInPlay.get(card);
	}

	/** @return the card on the table with this name, or a new one if it isn't on the table */
	static MyCard getCard(Card card) {
		MyCard found = findCard(card);
		if (found != null)
			return found;
		MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
		Strings.localizeMyCard(c);
		return c;
	}

	/** @return the card on the table with this name, or null if there is none */
	static MyCard findCard(Card card) {
		for (MyCard c : cardsInPlay) {
			if (c.originalSafeName.equals(card.getSafeName()))
				return c;
		}
		return null;
	}
}

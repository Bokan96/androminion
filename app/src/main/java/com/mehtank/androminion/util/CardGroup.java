package com.mehtank.androminion.util;

import java.util.ArrayList;
import java.util.Comparator;

import android.content.Context;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.CardView;
import com.mehtank.androminion.ui.CardView.CardState;
import com.mehtank.androminion.ui.Strings;
import com.vdom.api.Card;
import com.vdom.comms.GameStatus;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.Type;

/**
 * Collection of cards (e.g. hand, row of piles) that is displayed in a row / table
 *
 */
public class CardGroup extends BaseAdapter {
    private static final String TAG = "CardGroup";

    public enum Layout {
        /** Cost, name and pile count next to each other */
        WIDE(R.layout.view_card, 4.8f, false),
        /** The same, with the rules below, for the style Tiles with rules text */
        RULES(R.layout.view_card, 11, false, 7),
        /** Cost and pile count below the name, for the basic cards */
        COMPACT(R.layout.view_card_compact, 4.8f, false),
        /** Small squares for the piles in the Condensed style */
        SQUARE(R.layout.view_card_square, 8.6f, true, 7.2f),
        /** The same for events and other cards that aren't piles */
        SQUARE_LOW(R.layout.view_card_square, 6, false),
        /** Short tiles in the Minimal style: name, cost, tokens and pile count, without symbols */
        MINI(R.layout.view_card_mini, 5.4f, false),
        /** Small squares with the picture of the card in the Images style, or with symbols if there is no picture */
        PICTURE(R.layout.view_card_picture, 8.6f, true, 6.2f),
        /** Wide tiles with a strip of the picture, for the basic cards in the Images style */
        PICTURE_WIDE(R.layout.view_card_picture_wide, 6.4f, false, 5.1f),
        /** Squares that show what the card gives, not what it costs */
        HAND(R.layout.view_card_hand, 7.6f, true),
        /** The same in the Images style, with the picture of the card behind what it gives */
        HAND_PICTURE(R.layout.view_card_hand_picture, 7.6f, true),
        /** Set-aside cards and the trash, where the cost matters more */
        MAT(R.layout.view_card_hand, 5.8f, false);

        public final int id;
        /** See CardView.getTileHeight() */
        public final float height;
        /** The height with which the most important parts still fit, see CardGroup.setSqueeze() */
        public final float lowest;
        public final boolean showsSymbols;

        /** @return whether this is a card that a player holds or has played, not a pile */
        public boolean isHand() {
            return this == HAND || this == HAND_PICTURE;
        }

        Layout(int id, float height, boolean showsSymbols) {
            this(id, height, showsSymbols, height);
        }

        Layout(int id, float height, boolean showsSymbols, float lowest) {
            this.id = id;
            this.height = height;
            this.lowest = lowest;
            this.showsSymbols = showsSymbols;
        }
    }

    private Context top;
    private boolean onTable = false;
    private Layout layout = Layout.WIDE;
    private ArrayList<CardState> cards = new ArrayList<CardState>();
    private Comparator<MyCard> cmp = new MyCard.CardCostNameComparator();
    private boolean sorted = false;
    private PlayerAdapter players;

    // fix bug that lets item countLeft jump around
    int[] supplySizes = null;
    /** The piles' numbers of the last update, and the cards whose number went down since the one before */
    private int[] lastSizes;
    private final java.util.Set<Integer> fewer = new java.util.HashSet<Integer>();
    int[] embargos = null;
    int[] pileVpTokens = null;
    int[] pileDebtTokens = null;
    int[] pileTradeRouteTokens = null;
    int[][][] tokens = null;
    int[][] perPlayerTokens = null;
    /** Whether a pile without cards gets the red cross; not where a 0 means that a player has none of the card */
    private boolean markEmpty = true;

    private int tokensOnWay;

    /**
     * The tiles show it when they are laid out again
     * @param number how many tokens are still rolling to Trade Route, see CardView.setPileTradeRouteTokens()
     */
    public void setTokensOnWay(int number) {
        tokensOnWay = number;
    }

    /** See setGains() */
    private int[] gains;

    /** The cards whose piles are banned */
    private final java.util.Set<Integer> banned = new java.util.HashSet<Integer>();

    /**
     * The tiles show it with the next updateCounts()
     * @param cards the cards that the player can't buy this turn because of Contraband: greyed out, with a cross
     */
    public void setBanned(int[] cards) {
        banned.clear();
        for (int i = 0; cards != null && i < cards.length; i++)
            banned.add(cards[i]);
    }

    /**
     * The tiles show it with the next updateCounts()
     * @param gains how many of each card a player has gained in the turn that is shown after a game, or null
     */
    public void setGains(int[] gains) {
        this.gains = gains;
    }

    /** Whether a tile has the symbol of the card's expansion where a pile has its number of cards */
    private boolean showsExpansions;

    public void setShowsExpansions(boolean shows) {
        showsExpansions = shows;
    }

    /** @return the card's expansion, in the edition that the settings have for new games, or null */
    private Expansion getExpansion(MyCard card) {
        Card known = showsExpansions ? Cards.cardNameToCard.get(card.originalSafeName) : null;
        return known == null || known.getExpansion() == null ? null
                : Editions.get(top, Editions.getFirst(known.getExpansion()));
    }

    /** See setShowsValues() */
    private boolean showsValues;

    /** @param shows whether the piles have what their cards are worth in the middle, as long as none of them has a token */
    public void setShowsValues(boolean shows) {
        if (showsValues == shows)
            return;
        showsValues = shows;
        notifyDataSetChanged();
    }

    /** @return whether there is a token on one of the piles */
    private boolean hasTokens() {
        for (CardState cs : cards) {
            for (int[] numbers : new int[][] { embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens }) {
                if (numbers != null && cs.c.id < numbers.length && numbers[cs.c.id] != 0)
                    return true;
            }
            if (tokens == null || cs.c.id >= tokens.length)
                continue;
            for (int[] ofPlayer : tokens[cs.c.id]) {
                if (ofPlayer.length > 0)
                    return true;
            }
        }
        return false;
    }

    private float squeeze;

    /**
     * Makes the tiles lower, where the board is short of space.
     * @param squeeze from 0, the usual height, to 1, the lowest of the layout
     */
    public void setSqueeze(float squeeze) {
        if (this.squeeze == squeeze)
            return;
        this.squeeze = squeeze;
        notifyDataSetChanged();
    }

    /** See markEmpty; the tiles show it again */
    public void setMarkEmpty(boolean mark) {
        if (markEmpty == mark)
            return;
        markEmpty = mark;
        notifyDataSetChanged();
    }

    public void updateCounts(int[] supplySizes, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens) {
        updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, false);
    }

    /** @param animate whether the cards whose number went down are noted for takeFewer() */
    public void updateCounts(int[] supplySizes, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, boolean animate) {
        fewer.clear();
        if (animate && lastSizes != null && supplySizes != null) {
            for (int i = 0; i < Math.min(lastSizes.length, supplySizes.length); i++) {
                if (supplySizes[i] < lastSizes[i])
                    fewer.add(i);
            }
        }
        lastSizes = supplySizes == null ? null : supplySizes.clone();
        this.supplySizes = supplySizes;
        this.embargos = embargos;
        this.pileVpTokens = pileVpTokens;
        this.pileDebtTokens = pileDebtTokens;
        this.pileTradeRouteTokens = pileTradeRouteTokens;
        this.tokens = tokens;
        this.perPlayerTokens = perPlayerTokens;
        notifyDataSetChanged();
    }

    /**
     * @return the cards whose pile has fewer cards since the update before the last, e.g. after a buy, once: the
     *         grid shows their tiles' dip after it has laid them out, because it may rebind a tile to another pile
     */
    public java.util.Set<Integer> takeFewer() {
        java.util.Set<Integer> cards = new java.util.HashSet<Integer>(fewer);
        fewer.clear();
        return cards;
    }

    public CardGroup(Context top, boolean onTable) {
    	this(top, onTable, new MyCard.CardCostNameComparator());
    }

    public CardGroup(Context top, boolean onTable, Comparator<MyCard> comparator) {
        this.top = top;
        this.onTable = onTable;
        this.cmp = comparator;
    }

    /** How the cards look. WIDE is the default. */
    public CardGroup setLayout(Layout layout) {
        this.layout = layout;
        return this;
    }

    public Layout getLayout() {
        return layout;
    }

    public void addCard(MyCard c) {
        addCard(c, true);
    }

    public void addCard(MyCard c, boolean state) {
        addCard(c, state, -1, -1);
    }

    /**
     * @param coins what the card gives now, see CardState.coins
     * @param points what the card is worth now, see CardState.points
     */
    public void addCard(MyCard c, boolean state, int coins, int points) {
        CardState ci = new CardState(c, false, "", -1, !state);
        ci.coins = coins;
        ci.points = points;
        ci.onTable = onTable;
        if (onTable || sorted) { // sort cards that are on the table
            int i = 0;
            for (i=0; i < cards.size(); i++) {
                if(cmp.compare(c, cards.get(i).c) < 0)
                    break;
            }
            cards.add(i, ci);
        } else
            cards.add(ci);
        notifyDataSetChanged();
    }
    
    public void setPlayers(PlayerAdapter players) {
    	this.players = players;
    }

    public void updateState(int pos, CardState cs){
        cards.set(pos, cs);
        notifyDataSetChanged();
    }

    public void clear() {
        cards.clear();
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return cards.size();
    }

    @Override
    public Object getItem(int pos) {
        return cards.get(pos);
    }

    @Override
    public long getItemId(int pos) {
        return 0;
    }

    @Override
    public View getView(int pos, View origView, ViewGroup parent) {
        CardView cv;
        CardState cs = cards.get(pos);
        if(origView == null) {
            cv = new CardView(top, this, null);
        } else {
            cv = (CardView) origView;
        }
        cv.setState(cs);
        cv.setExpansion(getExpansion(cs.c));
        cv.setSqueeze(squeeze);
        cv.setShowsValue(showsValues && !hasTokens());
        cv.setGained(gains != null && cs.c.id < gains.length && gains[cs.c.id] > 0);
        try {
            if (supplySizes != null) {
                boolean isBanned = banned.contains(cs.c.id);
                cv.setCountLeft(supplySizes[cs.c.id]);
                if (isBanned)
                    cv.shade(true);
                cv.setCross(markEmpty && supplySizes[cs.c.id] == 0 || isBanned, isBanned);
            }
            if (embargos != null)
                cv.setEmbargos(embargos[cs.c.id]);
            if (pileVpTokens != null)
                cv.setPileVpTokens(pileVpTokens[cs.c.id]);
            if (pileDebtTokens != null)
                cv.setPileDebtTokens(pileDebtTokens[cs.c.id]);
            if (tokens != null)
            	cv.setTokens(tokens[cs.c.id], players, perPlayerTokens[cs.c.id]);
            if (pileTradeRouteTokens != null)
                cv.setPileTradeRouteTokens(pileTradeRouteTokens[cs.c.id], tokensOnWay);
        } catch (ArrayIndexOutOfBoundsException e) {
            // TODO See why this is happening?
            Log.w(TAG, "exception", e);
        }

        return cv;
    }

    /**
     * TODO SPLITPILES change description
     * This is to update the card information that's displayed when a pile is non-uniform, as with
     * Ruins and Knights cards.
     *
     * @param index Tells us the index of the card pile that we're supposed to update
     * @param card The card that is now on top, whose information we should display
     * @param cost The cost of the card as we should display it (as this depends on context, we
     *             can't just grab it from the card itself).
     */
    public void updateCardInfo(GameStatus.UpdateCardInfo uci) {
        for (CardState cs : cards) {
            if (cs.c.id == uci.cardId) {
                cs.c.name = Strings.getCardName(uci.card);
				cs.c.originalSafeName = uci.card.getSafeName();
                cs.c.desc = Strings.getFullCardDescription(uci.card);
                if (uci.cost >= 0) cs.c.cost = uci.cost;
                if (uci.debtCost >= 0) cs.c.debtCost = uci.debtCost;
                if (uci.count >= 0) supplySizes[cs.c.id] = uci.count;
                cs.c.gold = uci.card.getAddGold();
                cs.c.vp = uci.card.getAddVictoryTokens();
                cs.c.isVictory = uci.card.is(Type.Victory);
                cs.c.isTreasure = uci.card.is(Type.Treasure);
                cs.c.isAction = uci.card.is(Type.Action);
                cs.c.isAttack = uci.card.is(Type.Attack);
                cs.c.isCastle = uci.card.is(Type.Castle);
                cs.c.isKnight = uci.card.is(Type.Knight);
                if (uci.card.getExpansion() != null) {
                    cs.c.expansion = uci.card.getExpansion().name();
                }

            }
        }
    }

    public int getPos(int index) {
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i).c.id == index)
                return i;
        }
        return -1;
    }
}

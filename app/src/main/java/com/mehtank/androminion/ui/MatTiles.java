package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.api.Card;
import com.vdom.core.Cards;

/**
 * Your mats that can collect many cards, Native Village and Island. Each of them is a single tile, as large as a card
 * in the hand, with the number of cards on it, so that they don't take the board's space. A tap shows the cards, and
 * holding the tile shows what the card does. A mat without cards has no tile.
 */
public class MatTiles extends LinearLayout {
    private static final Card[] MATS = { Cards.nativeVillage, Cards.island };

    /** The cards on each mat, in the order of MATS */
    private int[][] cards = new int[MATS.length][0];
    private final CardView[] tiles = new CardView[MATS.length];

    public MatTiles(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void clear() {
        show(new int[0], new int[0]);
    }

    void show(int[] nativeVillage, int[] island) {
        int[][] now = { nativeVillage, island };
        for (int i = 0; i < MATS.length; i++) {
            boolean changed = now[i].length != cards[i].length;
            cards[i] = now[i];
            if (!changed)
                continue;
            if (cards[i].length == 0 || tiles[i] == null) {
                recreateTiles();
            } else {
                tiles[i].setCountLeft(cards[i].length);
                tiles[i].dipAndPop();
            }
        }
    }

    /** Makes new tiles, e.g. for another card style */
    void recreateTiles() {
        removeAllViews();
        for (int i = 0; i < MATS.length; i++) {
            tiles[i] = cards[i].length == 0 ? null : makeTile(i);
            if (tiles[i] == null)
                continue;
            LayoutParams lp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT); // for the width see onMeasure()
            lp.leftMargin = getChildCount() == 0 ? 0 : getResources().getDimensionPixelSize(R.dimen.margin_cards);
            addView(tiles[i], lp);
        }
        setVisibility(getChildCount() > 0 ? VISIBLE : GONE);
    }

    private CardView makeTile(final int mat) {
        final Context context = getContext();
        CardGroup group = new CardGroup(context, true).setLayout(CardView.getSmallPileLayout(context, false));
        CardView tile = new CardView(context, group, GameTableViews.getCard(MATS[mat]));
        tile.getState().onTable = true; // shows the number like on a pile
        tile.setCountLeft(cards[mat].length);
        tile.hideCost();
        tile.setOnClickListener(v -> new PileDialog(context,
                Strings.getCardName(MATS[mat]) + " (" + cards[mat].length + ")", cards[mat]).show());
        tile.setOnLongClickListener(tile);
        return tile;
    }

    /** The tiles are as wide as the cards in the hand */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = CardRowView.getFullTileWidth(getResources(), MeasureSpec.getSize(widthMeasureSpec));
        for (int i = 0; i < getChildCount(); i++)
            getChildAt(i).getLayoutParams().width = width;
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}

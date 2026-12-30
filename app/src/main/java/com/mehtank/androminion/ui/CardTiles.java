package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.MyCard;

/**
 * Rows of small tiles, each card once with its number, as the pile list and the game-over screen show a player's
 * cards. A tap on a tile shows the card's details.
 */
final class CardTiles {
    private CardTiles() {
    }

    /** @return each card once with how often it is among these cards, in their order */
    static Map<Integer, Integer> count(int[] cards) {
        Map<Integer, Integer> counts = new LinkedHashMap<Integer, Integer>();
        for (int card : cards) {
            Integer count = counts.get(card);
            counts.put(card, count == null ? 1 : count + 1);
        }
        return counts;
    }

    /**
     * @param width the width of the rows
     * @param topMargin the space above the first row
     * @return the tiles, in the order of the counts
     */
    static List<CardView> addRows(Context context, LinearLayout parent, Map<Integer, Integer> counts, int width, int topMargin) {
        int columns = context.getResources().getInteger(R.integer.columns_squares);
        int gap = context.getResources().getDimensionPixelSize(R.dimen.margin_cards);
        int tileWidth = (width - (columns - 1) * gap) / columns;

        List<CardView> tiles = new ArrayList<CardView>();
        CardGroup group = new CardGroup(context, true).setLayout(CardView.getSmallPileLayout(context, false));
        LinearLayout row = null;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (row == null || row.getChildCount() == columns) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                row.setClipChildren(false); // a card can move in from outside the row, see PileDialog.moveFrom()
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = tiles.isEmpty() ? topMargin : gap;
                parent.addView(row, lp);
            }
            MyCard card = GameTableViews.intToMyCard(entry.getKey());
            final CardView view = new CardView(context, group, card);
            view.getState().onTable = true; // shows the number like on a pile
            view.setCountLeft(entry.getValue());
            view.hideCost();
            view.setOnClickListener(v -> view.onLongClick(view)); // the details
            SoundEffects.noPhoneSound(view);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = row.getChildCount() == 0 ? 0 : gap;
            row.addView(view, lp);
            tiles.add(view);
        }
        return tiles;
    }
}

package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;

/**
 * Your mats that can collect many cards: Native Village, Island, Tavern and Exile. Each of them is a single tile, as
 * large as a card in the hand, with the number of cards on it, so that they don't take the board's space. A tap shows
 * the cards. A mat without cards has no tile.
 */
public class MatTiles extends LinearLayout {
    private enum Mat {
        /** These two belong to a card, which holding the tile shows */
        NATIVE_VILLAGE(Cards.nativeVillage, 0),
        ISLAND(Cards.island, 0),
        /** Many cards use these two. Their tiles have the picture of the first card on the mat. */
        TAVERN(null, R.string.mat_tavern),
        EXILE(null, R.string.mat_exile);

        final Card card;
        final int name;

        Mat(Card card, int name) {
            this.card = card;
            this.name = name;
        }
    }

    private static final int COUNT = Mat.values().length;

    /** The cards on each mat, in the order of Mat */
    private int[][] cards = new int[COUNT][0];
    private final CardView[] tiles = new CardView[COUNT];

    public MatTiles(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void clear() {
        cards = new int[COUNT][0];
        recreateTiles();
    }

    void show(int[] nativeVillage, int[] island, int[] tavern, int[] exile) {
        int[][] before = cards;
        cards = new int[][] { nativeVillage, island, tavern, exile };
        boolean recreate = false;
        for (Mat mat : Mat.values())
            recreate |= !hasSameTile(mat, before[mat.ordinal()], cards[mat.ordinal()]);
        if (recreate)
            recreateTiles();
        for (int i = 0; i < COUNT; i++) {
            if (tiles[i] != null && before[i].length > 0 && before[i].length != cards[i].length) {
                tiles[i].setCountLeft(cards[i].length);
                tiles[i].dipAndPop();
            }
        }
    }

    /** @return whether the mat has a tile before and after, or none, and with the same picture */
    private static boolean hasSameTile(Mat mat, int[] before, int[] now) {
        if (before.length == 0 || now.length == 0)
            return before.length == now.length;
        return mat.card != null || before[0] == now[0];
    }

    /** Makes new tiles, e.g. for another card style */
    void recreateTiles() {
        removeAllViews();
        for (Mat mat : Mat.values()) {
            CardView tile = cards[mat.ordinal()].length == 0 ? null : makeTile(mat);
            tiles[mat.ordinal()] = tile;
            if (tile == null)
                continue;
            LayoutParams lp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT); // for the width see onMeasure()
            lp.leftMargin = getChildCount() == 0 ? 0 : getResources().getDimensionPixelSize(R.dimen.margin_cards);
            addView(tile, lp);
        }
        setVisibility(getChildCount() > 0 ? VISIBLE : GONE);
    }

    private CardView makeTile(final Mat mat) {
        final Context context = getContext();
        CardGroup group = new CardGroup(context, true).setLayout(CardView.getSmallPileLayout(context, false));
        CardView tile = new CardView(context, group, mat.card != null ? GameTableViews.getCard(mat.card) : makeCard(mat));
        tile.getState().onTable = true; // shows the number like on a pile
        tile.setCountLeft(cards[mat.ordinal()].length);
        tile.hideCost();
        SoundEffects.noPhoneSound(tile);
        tile.setOnClickListener(v -> showCards(mat));
        if (mat.card != null) {
            tile.setOnLongClickListener(tile);
        } else {
            tile.setOnLongClickListener(v -> {
                showCards(mat);
                return true;
            });
        }
        return tile;
    }

    /** @return a card that isn't one, only for the tile of the mat */
    private MyCard makeCard(Mat mat) {
        MyCard first = GameTableViews.intToMyCard(cards[mat.ordinal()][0]);
        // Without a picture, the tile would show what the first card gives
        boolean picture = CardView.hasPictures(getContext()) && CardImages.getArt(getContext(), first) != null;
        String name = getContext().getString(mat.name);
        MyCard card = new MyCard(Integer.MAX_VALUE, name, picture ? first.originalSafeName : "", name);
        card.desc = "";
        card.isReserve = mat == Mat.TAVERN;
        return card;
    }

    private void showCards(Mat mat) {
        int[] shown = cards[mat.ordinal()];
        String name = mat.card != null ? Strings.getCardName(mat.card) : getContext().getString(mat.name);
        new PileDialog(getContext(), name + " (" + shown.length + ")", shown).show();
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

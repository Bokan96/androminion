package com.mehtank.androminion.ui;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.DataSetObserver;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.HorizontalScrollView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;

/**
 * Shows cards side by side in a single row, like a hand of cards. When there are too many cards for the width,
 * identical cards overlap first. If that isn't enough the tiles get narrower, and in the end the row scrolls.
 */
public class CardRowView extends HorizontalScrollView {

    public interface OnCardClickListener {
        void onCardClick(CardView card, CardGroup group, int position);
    }

    /** With this number of cards or fewer, the cards don't get wider any more */
    private static final int FULL_WIDTH_CARDS = 5;
    private static final int MAX_TILE_DP = 84;
    private static final int MIN_TILE_DP = 54;
    /** How much of an overlapped card has to stay visible, so that it can be tapped */
    private static final int MIN_EDGE_DP = 18;
    private static final int GAP_DP = 4;

    private final Row row;
    private CardGroup cards;
    private OnCardClickListener listener;
    private boolean changed;
    private final CardHold hold;
    /** See setFollowNewest() and setWiggleNew() */
    private boolean followNewest, wiggleNew;
    /** The cards from this position on are new since the row was last shown, see markNew() */
    private int newFrom = Integer.MAX_VALUE;
    /** The places of cards that are still on their way here, see CardFlights, and of those that will wiggle */
    private final Set<Integer> hidden = new HashSet<Integer>(), wiggling = new HashSet<Integer>();
    /** A slow, small wiggle in degrees, see wiggle() */
    private static final float[] WIGGLE = { 0, -3, 3, -2, 1, 0 };
    private static final long WIGGLE_MS = 1000;

    public CardRowView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setHorizontalScrollBarEnabled(false);
        setHorizontalFadingEdgeEnabled(true); // shows that there are more cards
        // A selected card sticks out at the top
        setClipToPadding(false);
        setClipChildren(false);
        row = new Row(context);
        addView(row);
        hold = new CardHold(this, (x, y) -> row.getCardAt(x + getScrollX() - row.getLeft(), y + getScrollY() - row.getTop()));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return hold.handle(event) || super.dispatchTouchEvent(event);
    }

    /** @param listener may be null if the cards can't be selected */
    public void setCards(CardGroup cards, OnCardClickListener listener) {
        this.cards = cards;
        this.listener = listener;
        cards.registerDataSetObserver(new DataSetObserver() {
            @Override
            public void onChanged() {
                changed = true; // wait for the next layout, because the cards usually change one by one
                requestLayout();
            }
        });
    }

    /** When a card is added and the row is too long for the screen, it scrolls until the newest card is in sight */
    public void setFollowNewest(boolean follow) {
        followNewest = follow;
    }

    /** Whether the new Action cards wiggle once, see markNew() and wiggle() */
    public void setWiggleNew(boolean wiggle) {
        wiggleNew = wiggle;
    }

    /**
     * The cards from this position on have just been added, e.g. played: the next time the row is shown, they wiggle
     * if they are Actions, and the row scrolls to the newest one. The row can't tell this from its tiles, which it
     * uses again for other cards, also after being hidden.
     */
    public void markNew(int from) {
        newFrom = Math.min(newFrom, from);
    }

    /** The cards that were marked as new are no longer there, e.g. at the start of a turn */
    public void clearNew() {
        newFrom = Integer.MAX_VALUE;
    }

    /** @return the tiles now on the screen, one for each card in the order of the group, not as they lie in the row */
    List<CardView> getTiles() {
        List<CardView> tiles = new ArrayList<CardView>();
        for (int i = 0; i < row.getChildCount(); i++)
            tiles.add((CardView) row.getChildAt(i));
        return tiles;
    }

    /** @return the tile of the card at this position, or null */
    CardView getTile(int position) {
        return (CardView) row.getChildAt(position);
    }

    int getTileWidth() {
        return row.tile;
    }

    /** @return the width of a card in a row that isn't full, e.g. in a hand of five cards */
    static int getFullTileWidth(Resources resources, int available) {
        float density = resources.getDisplayMetrics().density;
        int gap = Math.round(GAP_DP * density);
        return Math.min(Math.round(MAX_TILE_DP * density), (available - (FULL_WIDTH_CARDS - 1) * gap) / FULL_WIDTH_CARDS);
    }

    /** The card at this position is still on its way: its place stays empty until reveal() */
    void hide(int position) {
        hidden.add(position);
        if (getTile(position) != null)
            getTile(position).setAlpha(0);
    }

    boolean isHidden(int position) {
        return hidden.contains(position);
    }

    /** The row will get other cards, and those that are still on their way are at these positions then */
    void hideOnly(Set<Integer> positions) {
        hidden.clear();
        hidden.addAll(positions);
    }

    /** The card has arrived. If it is to wiggle, it does so now. */
    void reveal(int position) {
        if (!hidden.remove(position) || getTile(position) == null)
            return;
        getTile(position).setAlpha(1);
        if (wiggling.remove(position))
            wiggle(getTile(position));
    }

    /**
     * The cards stay where they are although others have left the row, instead of closing up, until release().
     * @param places the left edge of each card in the row
     */
    void holdPlaces(int[] places) {
        row.held = places;
        row.requestLayout();
    }

    boolean isHeld() {
        return row.held != null;
    }

    void release() {
        if (row.held == null)
            return;
        row.held = null;
        row.requestLayout();
    }

    /** Keeps the height of a card even if there are none, so that nothing jumps. */
    public void keepHeight() {
        row.setMinimumHeight(CardView.getTileHeight(getResources(), cards.getLayout().height));
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        recreateTiles(); // the size of text and dp may have changed
    }

    /** Makes new tiles, e.g. after the layout of the cards has changed. Tiles can't change their layout. */
    public void recreateTiles() {
        row.removeAllViews();
        changed = true;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (changed) {
            changed = false;
            showCards();
        }
        row.available = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void showCards() {
        while (row.getChildCount() > cards.getCount())
            row.removeViewAt(row.getChildCount() - 1);
        for (int i = 0; i < cards.getCount(); i++) {
            View old = row.getChildAt(i);
            final CardView card = (CardView) cards.getView(i, old, row);
            card.setAlpha(hidden.contains(i) ? 0 : 1);
            if (i >= newFrom && wiggleNew && card.getCard() != null && card.getCard().isAction && CardView.animationsOn(getContext()))
                wiggling.add(i);
            if (old == null) {
                row.addView(card);
                card.setOnLongClickListener(card); // for screen readers, see CardHold
                if (listener != null) {
                    SoundEffects.noPhoneSound(card);
                    card.setOnClickListener(new OnClickListener() {
                        @Override public void onClick(View v) { listener.onCardClick(card, cards, row.indexOfChild(card)); }
                    });
                }
            }
        }
        if (newFrom < cards.getCount() && followNewest)
            post(this::showNewest); // after the layout, when the new card has its place
        newFrom = Integer.MAX_VALUE;
        if (!wiggling.isEmpty())
            post(this::wiggleArrived); // after the layout, when the cards have their size
        row.requestLayout();
    }

    /** The new Actions wiggle, but those that are still on their way only when they arrive, see reveal() */
    private void wiggleArrived() {
        for (int position : new ArrayList<Integer>(wiggling)) {
            if (hidden.contains(position))
                continue;
            wiggling.remove(position);
            if (getTile(position) != null)
                wiggle(getTile(position));
        }
    }

    /** Scrolls until the newest card, the last one, is in sight; with identical cards together it can be in the middle */
    private void showNewest() {
        if (row.getChildCount() > 0)
            show(row.getChildAt(row.getChildCount() - 1));
    }

    /** Scrolls until this card is in sight */
    void show(View card) {
        int left = row.getLeft() + Math.round(card.getX()), right = left + card.getWidth();
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        if (right > getScrollX() + width)
            smoothScrollTo(right - width, 0);
        else if (left < getScrollX())
            smoothScrollTo(left, 0);
    }

    /** A card that was just played rocks a little from side to side, once, around the middle of its bottom edge */
    private static void wiggle(View card) {
        card.setPivotX(card.getWidth() / 2f);
        card.setPivotY(card.getHeight());
        ObjectAnimator rock = ObjectAnimator.ofFloat(card, View.ROTATION, WIGGLE);
        rock.setDuration(WIGGLE_MS);
        rock.setInterpolator(new AccelerateDecelerateInterpolator());
        rock.start();
    }

    private static class Row extends ViewGroup {
        private final int gap, minEdge, minTile;
        private int available;

        /** The cards from left to right, with identical cards next to each other */
        private int[] order = {};
        /** Whether the next card lies on top of this one */
        private boolean[] covered = {};
        private int tile, edge;
        /** See holdPlaces() */
        private int[] held;

        Row(Context context) {
            super(context);
            float density = getResources().getDisplayMetrics().density;
            gap = Math.round(GAP_DP * density);
            minEdge = Math.round(MIN_EDGE_DP * density);
            minTile = Math.round(MIN_TILE_DP * density);
            setClipChildren(false);
            setChildrenDrawingOrderEnabled(true); // also decides which card gets a tap where cards overlap
        }

        /** @return the uppermost card at this position, or null */
        CardView getCardAt(float x, float y) {
            for (int i = order.length - 1; i >= 0; i--) {
                View card = getChildAt(order[i]);
                if (card != null && x >= card.getX() && x < card.getX() + card.getWidth() && y >= card.getY() && y < card.getY() + card.getHeight())
                    return (CardView) card;
            }
            return null;
        }

        @Override
        protected int getChildDrawingOrder(int childCount, int drawingPosition) {
            return drawingPosition < order.length ? order[drawingPosition] : drawingPosition;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int count = getChildCount();
            int stacks = sortIntoStacks();
            int duplicates = count - stacks;
            boolean stay = isHolding();

            if (!stay) {
                tile = getFullTileWidth(getResources(), available);
                edge = tile + gap;
            }
            if (!stay && count * (tile + gap) - gap > available) {
                int room = available - (stacks - 1) * gap;
                if (duplicates > 0)
                    edge = Math.min(edge, (room - stacks * tile) / duplicates);
                if (duplicates == 0 || edge < minEdge) {
                    edge = minEdge;
                    tile = Math.max(Math.min(minTile, tile), Math.min(tile, (room - duplicates * edge) / stacks));
                }
            }

            int height = getSuggestedMinimumHeight();
            for (int i = 0; i < count; i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(tile, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                height = Math.max(height, getChildAt(i).getMeasuredHeight());
            }
            setMeasuredDimension(stay ? getMeasuredWidth() : stacks * (tile + gap) - gap + duplicates * edge, height);
        }

        private boolean isHolding() {
            return held != null && held.length == getChildCount();
        }

        /** @return the number of different cards */
        private int sortIntoStacks() {
            int count = getChildCount();
            order = new int[count];
            covered = new boolean[count];
            boolean[] done = new boolean[count];
            int stacks = 0;
            int next = 0;
            for (int i = 0; i < count; i++) {
                if (done[i])
                    continue;
                stacks++;
                int previous = -1;
                for (int j = i; j < count; j++) {
                    if (!done[j] && ((CardView) getChildAt(i)).looksLike((CardView) getChildAt(j))) {
                        done[j] = true;
                        order[next++] = j;
                        if (previous >= 0)
                            covered[previous] = true;
                        previous = j;
                    }
                }
            }
            return stacks;
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int x = 0;
            for (int i : order) {
                View card = getChildAt(i);
                if (isHolding())
                    x = held[i];
                card.layout(x, 0, x + card.getMeasuredWidth(), card.getMeasuredHeight());
                x += covered[i] ? edge : tile + gap;
            }
        }
    }
}

package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.MyCard;
import com.vdom.core.IndirectPlayer;

/**
 * Three places for cards next to each other: to discard, to put back on the deck, and to trash, or only the first two.
 * All cards start on the deck, and the player drags them around. Holding a card without moving it shows its details.
 * For Golem, there are two places with one card each, to play first and then: see setPlayOrder().
 */
public class ArrangeCardsArea extends ViewGroup {
    /** The places from left to right */
    private static final int DISCARD = 0, DECK = 1, TRASH = 2;
    /** The number of places: 3, or 2 without the trash */
    private int placeCount = 3;
    /** Whether the places are the order of two cards, see setPlayOrder() */
    private boolean playOrder;
    /** How many cards have to be trashed and discarded, or -1 for any number */
    private int toTrash = -1, toDiscard = -1;
    private Runnable onChange;

    private static final int MAX_WIDTH_DP = 480;
    private static final int MAX_CARD_DP = 96;
    private static final int GAP_DP = 8;
    private static final int MOVE_MILLIS = 150;

    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private final int gap, touchSlop;
    private final int outlineColor, activeColor;
    private final CardGroup group;

    private final TextView[] titles = new TextView[3];
    private final List<CardView> cards = new ArrayList<CardView>();
    /** The cards in every place, from top to bottom */
    private final List<List<CardView>> places = new ArrayList<List<CardView>>();

    private int left, placeWidth, cardWidth, cardHeight, titleHeight;

    private CardView touched; // null if there is no finger on a card
    private boolean dragging;
    private float downX, downY, startX, startY;
    private final Runnable showDetails = () -> {
        CardHold.showDetails(touched);
        touched = null;
    };

    public ArrangeCardsArea(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        setClipChildren(false);
        density = getResources().getDisplayMetrics().density;
        gap = Math.round(GAP_DP * density);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        outlineColor = getThemeColor(R.attr.tableMutedTextColor);
        activeColor = getThemeColor(R.attr.accentColor);
        outline.setStyle(Paint.Style.STROKE);
        group = new CardGroup(context, false)
                .setLayout(CardView.hasPictures(context) ? CardGroup.Layout.HAND_PICTURE : CardGroup.Layout.HAND);

        int[] texts = { R.string.discard, R.string.top_of_deck, R.string.trash };
        for (int place = 0; place < titles.length; place++) {
            places.add(new ArrayList<CardView>());
            TextView title = new TextView(context);
            title.setTextAppearance(context, R.style.TextAppearance_Tabletop_Header);
            title.setGravity(Gravity.CENTER);
            title.setText(texts[place]);
            titles[place] = title;
            addView(title);
        }
    }

    private int getThemeColor(int attribute) {
        TypedValue value = new TypedValue();
        getContext().getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }

    /** For cards that can't trash, e.g. Cartographer. Call this before adding the cards. */
    public void setWithoutTrash() {
        placeCount = 2;
        removeView(titles[TRASH]);
    }

    /**
     * For Golem: two places with one card each, the one to play first on the left. A card that is dragged to the other
     * place changes places with the card there. Call this before adding the two cards.
     */
    public void setPlayOrder() {
        setWithoutTrash();
        playOrder = true;
        titles[0].setText(R.string.play_first);
        titles[1].setText(R.string.play_then);
    }

    /** For cards that trash and discard a certain number of cards, e.g. Lookout */
    public void setLimits(int toTrash, int toDiscard) {
        this.toTrash = toTrash;
        this.toDiscard = toDiscard;
    }

    /** @param onChange is told when a card has been moved */
    public void setOnChangeListener(Runnable onChange) {
        this.onChange = onChange;
    }

    /** @return whether the cards are where the card that looks at them allows */
    public boolean isComplete() {
        return (toTrash < 0 || places.get(TRASH).size() == toTrash) && (toDiscard < 0 || places.get(DISCARD).size() == toDiscard);
    }

    /** The first card is the top card of the deck, or the one to play first. */
    public void addCard(MyCard card) {
        CardView view = new CardView(getContext(), group, card);
        places.get(playOrder ? cards.size() : DECK).add(view);
        cards.add(view);
        addView(view);
    }

    /** @return see IndirectPlayer.arrangeCards() */
    public int[] getArrangement() {
        if (playOrder)
            return new int[] { IndirectPlayer.NEXT_PLACE, IndirectPlayer.NEXT_PLACE,
                    cards.indexOf(places.get(0).get(0)), cards.indexOf(places.get(1).get(0)) };
        int[] result = new int[cards.size() + 2];
        int i = 0;
        for (int place : new int[] { TRASH, DISCARD, DECK }) {
            if (place != TRASH)
                result[i++] = IndirectPlayer.NEXT_PLACE;
            for (CardView card : places.get(place))
                result[i++] = cards.indexOf(card);
        }
        return result;
    }

    // ------------------------------------------------------------------ size and position

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int available = MeasureSpec.getSize(widthMeasureSpec);
        int width = Math.min(available, Math.round(MAX_WIDTH_DP * density));
        left = (available - width) / 2;
        placeWidth = (width - (placeCount - 1) * gap) / placeCount;
        cardWidth = Math.min(placeWidth - 2 * gap, Math.round(MAX_CARD_DP * density));

        int unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        titleHeight = 0;
        for (int place = 0; place < placeCount; place++) {
            titles[place].measure(MeasureSpec.makeMeasureSpec(placeWidth - gap, MeasureSpec.EXACTLY), unlimited);
            titleHeight = Math.max(titleHeight, titles[place].getMeasuredHeight());
        }
        cardHeight = 0;
        for (CardView card : cards) {
            card.measure(MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY), unlimited);
            cardHeight = Math.max(cardHeight, card.getMeasuredHeight());
        }
        setMeasuredDimension(available, getTop(playOrder ? 1 : cards.size()) + gap / 2);
    }

    private int getLeft(int place) {
        return left + place * (placeWidth + gap);
    }

    /** @return the upper edge of a card in its place */
    private int getTop(int position) {
        return gap + titleHeight + gap / 2 + position * (cardHeight + gap / 2);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int place = 0; place < placeCount; place++)
            titles[place].layout(getLeft(place) + gap / 2, gap, getLeft(place) + placeWidth - gap / 2, gap + titles[place].getMeasuredHeight());
        for (CardView card : cards)
            card.layout(0, 0, card.getMeasuredWidth(), card.getMeasuredHeight()); // the rest is done with the translation
        moveCards(false);
    }

    /** Moves all cards to their place, except for the one under the finger. */
    private void moveCards(boolean animated) {
        for (int place = 0; place < placeCount; place++) {
            for (CardView card : places.get(place)) {
                if (dragging && card == touched)
                    continue;
                int x = getLeft(place) + (placeWidth - cardWidth) / 2;
                int y = getTop(places.get(place).indexOf(card));
                card.animate().cancel();
                if (animated) {
                    card.animate().translationX(x).translationY(y).setDuration(MOVE_MILLIS);
                } else {
                    card.setTranslationX(x);
                    card.setTranslationY(y);
                }
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int place = 0; place < placeCount; place++) {
            boolean active = dragging && places.get(place).contains(touched);
            outline.setColor(active ? activeColor : outlineColor);
            outline.setAlpha(active ? 255 : 110);
            outline.setStrokeWidth((active ? 2 : 1) * density);
            outline.setPathEffect(active ? null : new DashPathEffect(new float[] { 5 * density, 4 * density }, 0));
            rect.set(getLeft(place), 0, getLeft(place) + placeWidth, getHeight());
            rect.inset(density, density);
            canvas.drawRoundRect(rect, 12 * density, 12 * density, outline);
        }
    }

    // ------------------------------------------------------------------ dragging

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                touched = findCard(downX, downY);
                if (touched != null) {
                    startX = touched.getTranslationX();
                    startY = touched.getTranslationY();
                    postDelayed(showDetails, CardHold.MILLIS);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (touched != null)
                    drag(event.getX() - downX, event.getY() - downY);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(showDetails);
                if (dragging)
                    drop();
                touched = null;
                break;
            default:
                break;
        }
        return true;
    }

    private CardView findCard(float x, float y) {
        for (CardView card : cards) {
            float cardX = x - card.getTranslationX(), cardY = y - card.getTranslationY();
            if (cardX >= 0 && cardX < card.getWidth() && cardY >= 0 && cardY < card.getHeight())
                return card;
        }
        return null;
    }

    private void drag(float x, float y) {
        if (!dragging) {
            if (Math.hypot(x, y) < touchSlop)
                return;
            dragging = true;
            removeCallbacks(showDetails);
            getParent().requestDisallowInterceptTouchEvent(true);
            touched.animate().cancel();
            touched.setTranslationZ(8 * density); // above the others, and above the button
            setTranslationZ(density);
        }
        touched.setTranslationX(startX + x);
        touched.setTranslationY(startY + y);

        float middleX = touched.getTranslationX() + cardWidth / 2f, middleY = touched.getTranslationY() + cardHeight / 2f;
        int place = Math.max(0, Math.min(placeCount - 1, (int) Math.floor((middleX - left + gap / 2f) / (placeWidth + gap))));
        if (playOrder) {
            if (!places.get(place).contains(touched)) {
                Collections.swap(places, 0, 1);
                moveCards(true);
            }
            return;
        }
        for (List<CardView> list : places)
            list.remove(touched);
        List<CardView> target = places.get(place);
        int position = Math.round((middleY - cardHeight / 2f - getTop(0)) / (cardHeight + gap / 2f));
        target.add(Math.max(0, Math.min(target.size(), position)), touched);
        moveCards(true);
    }

    private void drop() {
        dragging = false;
        touched.setTranslationZ(0);
        setTranslationZ(0);
        SoundEffects.play(getContext(), SoundEffects.Sound.SELECT);
        moveCards(true);
        if (onChange != null)
            onChange.run();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(showDetails);
    }
}

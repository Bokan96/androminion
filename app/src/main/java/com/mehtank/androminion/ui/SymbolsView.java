package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.ArrayList;

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.vdom.api.Card;
import com.vdom.core.Type;

/**
 * Shows what a card gives when it is played: cards, actions, buys and coins. A symbol without a number means 1.
 * The last symbol is what the card is worth at the end of the game, always with its number.
 * The symbols get smaller when there isn't enough room for all of them.
 */
public class SymbolsView extends View {
    private static final int[] SYMBOLS = { R.drawable.symbol_card, R.drawable.symbol_action, R.drawable.symbol_buy,
            R.drawable.coin, R.drawable.coinpotion, R.drawable.symbol_vp, R.drawable.victorytokens };
    /** The tokens for points are only in texts, see AmountSpan */
    static final int CARDS = 0, ACTIONS = 1, BUYS = 2, COINS = 3, TOKENS = 6;
    private static final int POINTS = 5;
    /** The symbol for the points is larger than the others: its width and height in relation to them */
    private static final float POINTS_WIDTH = 1.08f, POINTS_HEIGHT = 1.3f;
    /** Where the number is on it from top to bottom, see symbol_vp */
    private static final float POINTS_TEXT_Y = 16.6f / 36;
    private static final float TOKENS_WIDTH = 0.9f;
    private static final int[] DESCRIPTIONS = { R.string.card_cards_multiple, R.string.card_actions_multiple,
            R.string.card_buys_multiple, R.string.card_coin_multiple };
    private static final int[] DESCRIPTIONS_MANY = { R.string.card_cards_many, R.string.card_actions_many,
            R.string.card_buys_many, R.string.card_coin_multiple };
    /** Where the number is from left to right, and its size. All numbers are in one line, in the middle of the symbols. */
    private static final float[] TEXT_X = { 0.5f, 0.47f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f };
    private static final float[] TEXT_SIZE = { 0.62f, 0.5f, 0.62f, 0.62f, 0.62f, 0.56f, 0.62f };
    /** How much of the width is empty next to the drawing */
    private static final float[] MARGIN = { 0.13f, 0.1f, 0.07f, 0, 0, 0, 0 };

    private final Paint paint = makePaint();
    private final int gap;
    private final int fullSize;
    private final int maxRows;

    private final int[] amounts = new int[SYMBOLS.length];
    /** Whether the card doesn't always give the same coins: the coin always has its number then, also 0 and 1 */
    private boolean coinsChange;
    private boolean showsPoints;
    private int count;
    private int columns;
    private int size;

    public SymbolsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        gap = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2, getResources().getDisplayMetrics()));
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.SymbolsView);
        fullSize = a.getDimensionPixelSize(R.styleable.SymbolsView_symbolSize, 0);
        maxRows = a.getInt(R.styleable.SymbolsView_maxSymbolRows, 1);
        a.recycle();
    }

    /** @return what draw() needs for the numbers */
    static Paint makePaint() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        return paint;
    }

    static int getWidth(int symbol, int size) {
        return symbol == POINTS ? Math.round(size * POINTS_WIDTH) : symbol == TOKENS ? Math.round(size * TOKENS_WIDTH) : size;
    }

    static float getMargin(int symbol, int size) {
        return MARGIN[symbol] * size;
    }

    static int getHeight(int symbol, int size) {
        return symbol == POINTS ? Math.round(size * POINTS_HEIGHT) : size;
    }

    /** Draws a symbol with a number on it, which can be empty */
    static void draw(Context context, Canvas canvas, int symbol, String number, int x, int y, int size, Paint paint) {
        int width = getWidth(symbol, size), height = getHeight(symbol, size);
        Drawable drawable = ContextCompat.getDrawable(context, SYMBOLS[symbol]);
        drawable.setBounds(x, y, x + width, y + height);
        drawable.draw(canvas);
        if (number.isEmpty())
            return;
        paint.setTextSize(size * TEXT_SIZE[symbol]);
        paint.setColor(ContextCompat.getColor(context, symbol == POINTS ? R.color.symbolVpText : R.color.coinText));
        float textX = x + width * TEXT_X[symbol];
        float baseline = y + height * (symbol == POINTS ? POINTS_TEXT_Y : 0.5f) + NumberView.getBaselineBelowMiddle(paint);
        if (symbol == POINTS)
            NumberView.drawOutline(canvas, number, textX, baseline, paint, ContextCompat.getColor(context, R.color.symbolVpOutline));
        canvas.drawText(number, textX, baseline, paint);
    }

    /**
     * @param card may be null, e.g. for a placeholder that isn't a real card
     * @param coins what the card gives now if that isn't always the same, also 0, or -1 for what is printed on it
     * @param points what a Victory card is worth now, or -1 for what is printed on it, if that is always the same
     */
    public void setCard(Card card, int coins, int points) {
        amounts[0] = card == null ? 0 : card.getAddCards();
        amounts[1] = card == null ? 0 : card.getAddActions();
        amounts[2] = card == null ? 0 : card.getAddBuys();
        amounts[COINS] = card == null ? 0 : card.getAddGold();
        amounts[4] = card != null && card.providePotion() ? 1 : 0;
        coinsChange = card != null && coins >= 0;
        if (coinsChange)
            amounts[COINS] = coins;
        int printed = card != null && (card.is(Type.Victory) || card.is(Type.Curse)) ? card.getVictoryPoints() : 0;
        showsPoints = card != null && points >= 0 || printed != 0;
        amounts[POINTS] = points >= 0 ? points : printed;

        count = 0;
        ArrayList<String> description = new ArrayList<String>();
        for (int i = 0; i < amounts.length; i++) {
            if (isShown(i)) {
                count++;
                if (i < DESCRIPTIONS.length)
                    description.add(getContext().getString(Strings.forNumber(amounts[i], DESCRIPTIONS[i], DESCRIPTIONS_MANY[i]), "" + amounts[i]));
                else if (i == POINTS)
                    description.add(getContext().getString(R.string.status_vp, "" + amounts[i]));
            }
        }
        setContentDescription(TextUtils.join(", ", description));
        requestLayout();
        invalidate();
    }

    private boolean isShown(int symbol) {
        return symbol == POINTS ? showsPoints : amounts[symbol] > 0 || symbol == COINS && coinsChange;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? Integer.MAX_VALUE / 2 : MeasureSpec.getSize(widthMeasureSpec);
        columns = Math.max(1, count);
        size = getSizeFor(columns, width);
        // Two rows of big symbols are easier to read than one row of tiny ones
        if (maxRows > 1 && count > 3 && size < fullSize * 0.8f) {
            columns = (count + 1) / 2;
            size = getSizeFor(columns, width);
        }
        int rows = (count + columns - 1) / columns;
        setMeasuredDimension(resolveSize(columns * (size + gap) - gap + Math.round(size * getExtraWidth()), widthMeasureSpec),
                count == 0 ? 0 : rows * (getRowHeight() + gap) - gap);
    }

    private int getSizeFor(int columns, int width) {
        return Math.max(0, Math.min(fullSize, (int) ((width - (columns - 1) * gap) / (columns + getExtraWidth()))));
    }

    private float getExtraWidth() {
        return showsPoints ? POINTS_WIDTH - 1 : 0;
    }

    private int getRowHeight() {
        return getHeight(showsPoints ? POINTS : COINS, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int position = 0;
        for (int i = 0; i < amounts.length; i++) {
            if (!isShown(i))
                continue;
            int x = position % columns * (size + gap);
            int row = position / columns * (getRowHeight() + gap);
            int y = row + (getRowHeight() - getHeight(i, size)) / 2;
            boolean hasNumber = amounts[i] != 1 || i == COINS && coinsChange || i == POINTS;
            draw(getContext(), canvas, i, hasNumber ? String.valueOf(amounts[i]).replace('-', '\u2212') : "", x, y, size, paint);
            position++;
        }
    }
}

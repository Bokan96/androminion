package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.ArrayList;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Fonts;
import com.vdom.api.Card;

/**
 * Shows what a card gives when it is played: cards, actions, buys and coins. A symbol without a number means 1.
 * The symbols get smaller when there isn't enough room for all of them.
 */
public class SymbolsView extends View {
    private static final int[] SYMBOLS = { R.drawable.symbol_card, R.drawable.symbol_action, R.drawable.symbol_buy,
            R.drawable.coin, R.drawable.coinpotion };
    private static final int COINS = 3;
    private static final int[] DESCRIPTIONS = { R.string.card_cards_multiple, R.string.card_actions_multiple,
            R.string.card_buys_multiple, R.string.card_coin_multiple };
    private static final int[] DESCRIPTIONS_MANY = { R.string.card_cards_many, R.string.card_actions_many,
            R.string.card_buys_many, R.string.card_coin_multiple };
    /** Where the number is from left to right, and its size. All numbers are in one line, in the middle of the symbols. */
    private static final float[] TEXT_X = { 0.5f, 0.47f, 0.5f, 0.5f, 0.5f };
    private static final float[] TEXT_SIZE = { 0.62f, 0.5f, 0.62f, 0.62f, 0.62f };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float numberScale;
    private final int gap;
    private final int fullSize;
    private final int maxRows;

    private final int[] amounts = new int[SYMBOLS.length];
    /** Whether the card doesn't always give the same coins: the coin always has its number then, also 0 and 1 */
    private boolean coinsChange;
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
        paint.setTypeface(Fonts.getNumber(context));
        numberScale = Fonts.getNumberScale(context);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(getResources().getColor(R.color.coinText));
    }

    /**
     * @param card may be null, e.g. for a placeholder that isn't a real card
     * @param coins what the card gives now if that isn't always the same, also 0, or -1 for what is printed on it
     */
    public void setCard(Card card, int coins) {
        amounts[0] = card == null ? 0 : card.getAddCards();
        amounts[1] = card == null ? 0 : card.getAddActions();
        amounts[2] = card == null ? 0 : card.getAddBuys();
        amounts[COINS] = card == null ? 0 : card.getAddGold();
        amounts[4] = card != null && card.providePotion() ? 1 : 0;
        coinsChange = card != null && coins >= 0;
        if (coinsChange)
            amounts[COINS] = coins;

        count = 0;
        ArrayList<String> description = new ArrayList<String>();
        for (int i = 0; i < amounts.length; i++) {
            if (isShown(i)) {
                count++;
                if (i < DESCRIPTIONS.length)
                    description.add(getContext().getString(Strings.forNumber(amounts[i], DESCRIPTIONS[i], DESCRIPTIONS_MANY[i]), "" + amounts[i]));
            }
        }
        setContentDescription(TextUtils.join(", ", description));
        requestLayout();
        invalidate();
    }

    private boolean isShown(int symbol) {
        return amounts[symbol] > 0 || symbol == COINS && coinsChange;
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
        setMeasuredDimension(resolveSize(columns * (size + gap) - gap, widthMeasureSpec),
                count == 0 ? 0 : rows * (size + gap) - gap);
    }

    private int getSizeFor(int columns, int width) {
        return Math.max(0, Math.min(fullSize, (width + gap) / columns - gap));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int position = 0;
        for (int i = 0; i < amounts.length; i++) {
            if (!isShown(i))
                continue;
            int x = position % columns * (size + gap);
            int y = position / columns * (size + gap);
            Drawable symbol = getResources().getDrawable(SYMBOLS[i]);
            symbol.setBounds(x, y, x + size, y + size);
            symbol.draw(canvas);
            if (amounts[i] != 1 || i == COINS && coinsChange) {
                paint.setTextSize(size * TEXT_SIZE[i] * numberScale);
                canvas.drawText(String.valueOf(amounts[i]), x + size * TEXT_X[i],
                        y + size / 2f + NumberView.getBaselineBelowMiddle(paint), paint);
            }
            position++;
        }
    }
}

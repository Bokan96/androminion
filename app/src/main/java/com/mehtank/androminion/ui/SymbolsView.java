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

import com.mehtank.androminion.R;
import com.vdom.api.Card;

/**
 * Shows what a card gives when it is played: cards, actions, buys, coins and potions, and the victory points it is
 * worth. A symbol without a number means 1. The symbols get smaller when there isn't enough room for all of them.
 */
public class SymbolsView extends View {
    private static final int[] SYMBOLS = { R.drawable.symbol_card, R.drawable.symbol_action, R.drawable.symbol_buy,
            R.drawable.coin, R.drawable.coinpotion, R.drawable.symbol_vp };
    /** The victory points, the only amount that can be negative (Curse) */
    private static final int VP = 5;
    private static final int[] DESCRIPTIONS = { R.string.card_cards_multiple, R.string.card_actions_multiple,
            R.string.card_buys_multiple, R.string.card_coin_multiple };
    private static final int[] DESCRIPTIONS_MANY = { R.string.card_cards_many, R.string.card_actions_many,
            R.string.card_buys_many, R.string.card_coin_multiple };
    /** Where the middle of the number is, because it looks off-centre in an arrow or a bag otherwise */
    private static final float[] TEXT_X = { 0.5f, 0.42f, 0.5f, 0.5f, 0.5f, 0.5f };
    private static final float[] TEXT_Y = { 0.5f, 0.5f, 0.63f, 0.5f, 0.5f, 0.47f };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** A light edge around the number on the shield, which has dark and light parts */
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int gap;
    private final int fullSize;
    private final int maxRows;

    private final int[] amounts = new int[SYMBOLS.length];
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
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(getResources().getColor(R.color.coinText));
        halo.setTypeface(Typeface.DEFAULT_BOLD);
        halo.setTextAlign(Paint.Align.CENTER);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeJoin(Paint.Join.ROUND);
        halo.setColor(getResources().getColor(R.color.symbolVpLight));
    }

    /** @param card may be null, e.g. for a placeholder that isn't a real card */
    public void setCard(Card card) {
        amounts[0] = card == null ? 0 : card.getAddCards();
        amounts[1] = card == null ? 0 : card.getAddActions();
        amounts[2] = card == null ? 0 : card.getAddBuys();
        amounts[3] = card == null ? 0 : card.getAddGold();
        amounts[4] = card != null && card.providePotion() ? 1 : 0;
        amounts[VP] = card == null ? 0 : card.getVictoryPoints();

        count = 0;
        ArrayList<String> description = new ArrayList<String>();
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] != 0) {
                count++;
                if (i < DESCRIPTIONS.length)
                    description.add(getContext().getString(Strings.forNumber(amounts[i], DESCRIPTIONS[i], DESCRIPTIONS_MANY[i]), "" + amounts[i]));
                else if (i == VP)
                    description.add(getContext().getString(Math.abs(amounts[i]) == 1 ? R.string.vp_single
                            : Strings.forNumber(amounts[i], R.string.vp_multiple, R.string.vp_many), "" + amounts[i]));
            }
        }
        setContentDescription(TextUtils.join(", ", description));
        requestLayout();
        invalidate();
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
            if (amounts[i] == 0)
                continue;
            int x = position % columns * (size + gap);
            int y = position / columns * (size + gap);
            Drawable symbol = getResources().getDrawable(SYMBOLS[i]);
            symbol.setBounds(x, y, x + size, y + size);
            symbol.draw(canvas);
            if (amounts[i] != 1)
                drawNumber(canvas, i, amounts[i] < 0 ? "\u2212" + -amounts[i] : String.valueOf(amounts[i]), // a real minus, wider than "-"
                        x + size * TEXT_X[i], y + size * TEXT_Y[i]);
            position++;
        }
    }

    /** Two characters, such as "10" or "-1", are a bit smaller, so that they fit on the symbol */
    private void drawNumber(Canvas canvas, int symbol, String text, float x, float middle) {
        float textSize = size * (text.length() > 1 ? 0.5f : 0.62f);
        paint.setTextSize(textSize);
        float baseline = middle - (paint.ascent() + paint.descent()) / 2;
        if (symbol == VP) {
            halo.setTextSize(textSize);
            halo.setStrokeWidth(textSize * 0.22f);
            canvas.drawText(text, x, baseline, halo);
        }
        canvas.drawText(text, x, baseline, paint);
    }
}

package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.vdom.api.Card;
import com.vdom.core.Type;

/**
 * What a basic card is worth, as one symbol in the middle of its picture: the coins that it gives, its Potion, or its
 * points. The cards have it there as well, but the piles show a part of the picture without it, see CardImages.
 * The coin and the Potion have a rim of beads, so that they aren't mixed up with the plain ones of the cost.
 * PictureTokenLayout finds the place for it and its size.
 */
public class CardValueView extends View {
    /** The coin is larger than the other symbols would be; all its other sizes are in relation to its radius */
    private static final float COIN_SIZE = 1.15f;
    private static final float EDGE = 0.075f, BEADS_AT = 0.835f, BEAD_RADIUS = 0.06f, INNER_RADIUS = 0.69f, INNER_EDGE = 0.045f, NUMBER_SIZE = 1.02f;
    private static final int BEADS = 20;

    private final Paint paint = SymbolsView.makePaint();
    private final Paint coinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fullSize;
    private int symbol = SymbolsView.COINS;
    private String number = "";

    public CardValueView(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.SymbolsView);
        fullSize = a.getDimensionPixelSize(R.styleable.SymbolsView_symbolSize, 0);
        a.recycle();
    }

    /** @return whether the card has a value to show */
    boolean setCard(Card card) {
        if (card == null)
            return false;
        int value = 0;
        if (card.is(Type.Victory) || card.is(Type.Curse)) {
            symbol = SymbolsView.POINTS;
            value = card.getVictoryPoints();
        } else if (card.providePotion()) {
            symbol = SymbolsView.POTION;
        } else {
            symbol = SymbolsView.COINS;
            value = card.getAddGold();
        }
        number = value == 0 ? "" : String.valueOf(value).replace('-', '\u2212');
        requestLayout();
        invalidate();
        return value != 0 || symbol == SymbolsView.POTION;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int coin = Math.round(fullSize * COIN_SIZE);
        setMeasuredDimension(resolveSize(isCoin() ? coin : SymbolsView.getWidth(symbol, fullSize), widthMeasureSpec),
                resolveSize(isCoin() ? coin : SymbolsView.getHeight(symbol, fullSize), heightMeasureSpec));
    }

    private boolean isCoin() {
        return symbol != SymbolsView.POINTS;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isCoin()) {
            drawCoin(canvas);
            return;
        }
        int size = Math.round((float) getWidth() * fullSize / SymbolsView.getWidth(symbol, fullSize));
        SymbolsView.draw(getContext(), canvas, symbol, number, 0, 0, size, paint);
    }

    private void drawCoin(Canvas canvas) {
        boolean isPotion = symbol == SymbolsView.POTION;
        int light = getColor(isPotion ? R.color.potionCoinLight : R.color.coinLight), dark = getColor(isPotion ? R.color.potionCoinDark : R.color.coinDark);
        int inner = getColor(isPotion ? R.color.potionCoin : R.color.coin), edge = getColor(isPotion ? R.color.potionCoinEdge : R.color.coinEdge);
        float middle = getWidth() / 2f, radius = middle * (1 - EDGE / 2);

        coinPaint.setStyle(Paint.Style.FILL);
        coinPaint.setShader(new RadialGradient(middle * 0.72f, middle * 0.6f, middle * 1.7f, light, dark, Shader.TileMode.CLAMP));
        canvas.drawCircle(middle, middle, radius, coinPaint);
        coinPaint.setShader(null);
        coinPaint.setColor(edge);
        for (int i = 0; i < BEADS; i++) {
            double angle = 2 * Math.PI * i / BEADS;
            canvas.drawCircle(middle + (float) Math.cos(angle) * middle * BEADS_AT, middle + (float) Math.sin(angle) * middle * BEADS_AT, middle * BEAD_RADIUS, coinPaint);
        }
        coinPaint.setColor(inner);
        canvas.drawCircle(middle, middle, middle * INNER_RADIUS, coinPaint);
        coinPaint.setStyle(Paint.Style.STROKE);
        coinPaint.setColor(edge);
        coinPaint.setStrokeWidth(middle * INNER_EDGE);
        canvas.drawCircle(middle, middle, middle * INNER_RADIUS, coinPaint);
        coinPaint.setStrokeWidth(middle * EDGE);
        canvas.drawCircle(middle, middle, radius, coinPaint);

        paint.setTextSize(middle * NUMBER_SIZE);
        paint.setColor(getColor(R.color.coinText));
        canvas.drawText(number, middle, middle + NumberView.getBaselineBelowMiddle(paint), paint);
    }

    private int getColor(int id) {
        return ContextCompat.getColor(getContext(), id);
    }
}

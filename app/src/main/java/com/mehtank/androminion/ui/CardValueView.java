package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.mehtank.androminion.R;
import com.vdom.api.Card;
import com.vdom.core.Type;

/**
 * What a basic card is worth, as one symbol in the middle of its picture: the coins that it gives, its Potion, or its
 * points. The cards have it there as well, but the piles show a part of the picture without it, see CardImages.
 * PictureTokenLayout finds the place for it and its size.
 */
public class CardValueView extends View {
    private final Paint paint = SymbolsView.makePaint();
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
        setMeasuredDimension(resolveSize(SymbolsView.getWidth(symbol, fullSize), widthMeasureSpec),
                resolveSize(SymbolsView.getHeight(symbol, fullSize), heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int size = Math.round((float) getWidth() * fullSize / SymbolsView.getWidth(symbol, fullSize));
        SymbolsView.draw(getContext(), canvas, symbol, number, 0, 0, size, paint);
    }
}

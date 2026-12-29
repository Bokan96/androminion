package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/**
 * The tokens on a low, narrow tile, side by side. Where they don't fit, they first move closer together, then each one
 * covers a part of the one before it. A single one that is still too wide gets smaller, and in the end it covers the edges
 * of what is beside the row, which needs clipChildren="false" for that, as does the row's parent.
 */
public class TokensRow extends LinearLayout {
    private static final float GAP_DP = 3;
    /** A token does not get smaller than this part of its size, so that a number still fits on it */
    private static final float SMALLEST = 0.85f;

    public TokensRow(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int shown = 0, width = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (measure(i) > 0) {
                shown++;
                width += getChildAt(i).getMeasuredWidth();
            }
        }
        int tooWide = width - MeasureSpec.getSize(widthMeasureSpec);
        int gap = Math.round(GAP_DP * getResources().getDisplayMetrics().density);
        if (shown > 0)
            gap = Math.max(0, Math.min(gap, -tooWide / shown));
        int overlap = shown > 1 && tooWide > 0 ? (tooWide + shown - 2) / (shown - 1) : 0; // rounded up
        boolean first = true;
        for (int i = 0; i < getChildCount(); i++) {
            boolean empty = getChildAt(i).getVisibility() == GONE || getChildAt(i).getMeasuredWidth() == 0;
            ((LayoutParams) getChildAt(i).getLayoutParams()).leftMargin = empty ? 0 : first ? gap : gap - overlap;
            first &= empty;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        for (int i = 0; i < getChildCount(); i++) {
            View token = getChildAt(i);
            if (token instanceof NumberView && token.getVisibility() != GONE && token.getMeasuredWidth() < token.getMeasuredHeight()) {
                int size = MeasureSpec.makeMeasureSpec(Math.max(token.getMeasuredWidth(), Math.round(token.getMeasuredHeight() * SMALLEST)), MeasureSpec.EXACTLY);
                token.measure(size, size);
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        for (int i = 0; i < getChildCount(); i++) {
            View token = getChildAt(i);
            if (token.getVisibility() != GONE && token.getWidth() > getWidth())
                token.offsetLeftAndRight((getWidth() - token.getWidth()) / 2 - token.getLeft());
        }
    }

    /** @return how wide the token wants to be, 0 for one that isn't there */
    private int measure(int index) {
        View token = getChildAt(index);
        if (token.getVisibility() == GONE)
            return 0;
        int any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        token.measure(getChildMeasureSpec(any, 0, token.getLayoutParams().width), getChildMeasureSpec(any, 0, token.getLayoutParams().height));
        return token.getMeasuredWidth();
    }
}

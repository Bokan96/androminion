package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/** The tokens on a low, narrow tile, side by side. Where they don't fit, each one covers a part of the one before it. */
public class TokensRow extends LinearLayout {
    private static final float GAP_DP = 3;

    public TokensRow(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int gap = Math.round(GAP_DP * getResources().getDisplayMetrics().density);
        int shown = 0, width = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (measure(i) > 0) {
                shown++;
                width += gap + getChildAt(i).getMeasuredWidth();
            }
        }
        int tooWide = width - MeasureSpec.getSize(widthMeasureSpec);
        int overlap = shown > 1 && tooWide > 0 ? (tooWide + shown - 2) / (shown - 1) : 0; // rounded up
        boolean first = true;
        for (int i = 0; i < getChildCount(); i++) {
            boolean empty = getChildAt(i).getVisibility() == GONE || getChildAt(i).getMeasuredWidth() == 0;
            ((LayoutParams) getChildAt(i).getLayoutParams()).leftMargin = empty ? 0 : first ? gap : gap - overlap;
            first &= empty;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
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

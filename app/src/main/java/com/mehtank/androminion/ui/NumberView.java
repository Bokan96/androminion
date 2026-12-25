package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.Layout;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatTextView;

/**
 * A number on a coin or another symbol, in the middle of it. Android centres a line of text by the height of the font,
 * with room above and below the digits that is different in every font, so that on some phones the numbers are too low.
 * Here the digits themselves are in the middle, between the paddings.
 */
public class NumberView extends AppCompatTextView {

    public NumberView(Context context) {
        super(context);
    }

    public NumberView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Layout layout = getLayout();
        if (layout == null || layout.getLineCount() != 1) {
            super.onDraw(canvas);
            return;
        }
        float middle = (getPaddingTop() + getHeight() - getPaddingBottom()) / 2f;
        // On whole pixels, so that the digits stay sharp. Half a pixel goes up.
        int shift = (int) Math.ceil(middle + getBaselineBelowMiddle(getPaint()) - getBaseline() - 0.5f);
        canvas.save();
        canvas.translate(0, shift);
        super.onDraw(canvas);
        canvas.restore();
    }

    /** How far below the middle of the digits their baseline is. The same for all numbers, so that they are in line. */
    static float getBaselineBelowMiddle(Paint paint) {
        Rect digit = new Rect();
        paint.getTextBounds("0", 0, 1, digit);
        return -(digit.top + digit.bottom) / 2f;
    }
}

package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ReplacementSpan;

import androidx.core.content.ContextCompat;

/** An icon in a text, a little larger than the letters and in the middle of the line, which doesn't get higher by it. */
class IconSpan extends ReplacementSpan {
    /** What a screen reader and a line break find in place of the icon */
    static final String PLACE = "\uFFFC";
    /** The height as a part of the size of the text */
    private static final float SIZE = 1.2f;

    private final Drawable icon;

    private IconSpan(Drawable icon) {
        this.icon = icon;
    }

    /** Puts an icon in place of a marker such as "{buy}", if the text has it */
    static void replace(Context context, SpannableStringBuilder text, String marker, int icon) {
        int at = text.toString().indexOf(marker);
        if (at < 0)
            return;
        text.replace(at, at + marker.length(), PLACE);
        text.setSpan(new IconSpan(ContextCompat.getDrawable(context, icon)), at, at + PLACE.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    @Override
    public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        if (fm != null)
            paint.getFontMetricsInt(fm);
        return Math.round(paint.getTextSize() * SIZE);
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
        int size = Math.round(paint.getTextSize() * SIZE);
        float middle = y - NumberView.getBaselineBelowMiddle(paint); // of the digits, which are as high as capital letters
        icon.setBounds(0, 0, size, size);
        canvas.save();
        canvas.translate(x, middle - size / 2f);
        icon.draw(canvas);
        canvas.restore();
    }
}

package com.mehtank.androminion.ui;

import android.content.Context;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.appcompat.widget.AppCompatTextView;

/**
 * Makes its text smaller until it fits into its space and the maximum number of lines, without breaking a word in two.
 * The automatic text size of Android doesn't care about broken words. If a word is too long even for small text,
 * the end of it is left out.
 */
public class FittingTextView extends AppCompatTextView {
    private static final float MIN_SCALE = 0.55f;
    private static final float STEP = 0.05f;

    private final float fullSize;
    private final int fullLines;

    public FittingTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        fullSize = getTextSize();
        fullLines = getMaxLines();
    }

    @Override
    protected void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter);
        requestLayout(); // the new text may need another size
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
        int height = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightMeasureSpec) - getPaddingTop() - getPaddingBottom() : Integer.MAX_VALUE;
        if (width > 0) {
            float scale = 1;
            while (scale > MIN_SCALE && !fits(fullSize * scale, width, height)) {
                scale -= STEP;
            }
            if (getTextSize() != fullSize * scale) {
                setTextSize(TypedValue.COMPLEX_UNIT_PX, fullSize * scale);
            }
            // With a single line, Android shortens a word instead of breaking it
            int lines = hasLongWord(fullSize * scale, width) ? 1 : fullLines;
            if (getMaxLines() != lines) {
                setMaxLines(lines);
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private boolean hasLongWord(float textSize, int width) {
        TextPaint paint = new TextPaint(getPaint());
        paint.setTextSize(textSize);
        for (String word : getText().toString().split(" |(?<=/)")) {
            // Languages without spaces between words can be broken anywhere
            if (!word.isEmpty() && paint.measureText(word) > width && !Character.isIdeographic(word.codePointAt(0)) && word.charAt(0) < '\u3040') {
                return true;
            }
        }
        return false;
    }

    private boolean fits(float textSize, int width, int height) {
        if (hasLongWord(textSize, width)) {
            return false;
        }
        TextPaint paint = new TextPaint(getPaint());
        paint.setTextSize(textSize);
        StaticLayout layout = new StaticLayout(getText(), paint, width, Layout.Alignment.ALIGN_NORMAL, 1, 0, false);
        return layout.getLineCount() <= fullLines && layout.getHeight() <= height;
    }
}

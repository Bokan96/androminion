package com.mehtank.androminion.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.appcompat.widget.AppCompatTextView;

/**
 * Makes its text smaller until it fits into its space and the maximum number of lines, without breaking a word in two.
 * The automatic text size of Android doesn't care about broken words. If a word is too long even for small text,
 * the end of it is left out.
 *
 * Card names can also stay on one line in their full size, see setOneLine().
 */
public class FittingTextView extends AppCompatTextView {
    private static final float MIN_SCALE = 0.55f;
    private static final float STEP = 0.05f;

    private final float fullSize;
    private final int fullLines;
    private final int fullGravity;

    /** See setOneLine() */
    private boolean oneLine, scroll, scrollsSideways;
    private AnimatorSet scroller;
    private final Runnable scrollAgain = this::scrollOnce;
    /** A long name waits this long at its start, then moves to its end at this speed, waits there and goes back */
    private static final long WAIT_MS = 7000, HOLD_MS = 1200, BACK_MS = 600;
    private static final float SPEED_DP = 30;

    public FittingTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        fullSize = getTextSize();
        fullLines = getMaxLines();
        fullGravity = getGravity();
    }

    /**
     * The text stays on one line in its full size. If it is too long, it ends with "…", or with scroll it moves to its
     * end now and then and back, see scrollOnce(), mostly showing its start. Then it isn't centred either.
     */
    public void setOneLine(boolean scroll) {
        oneLine = true;
        this.scroll = scroll;
        setSingleLine(true);
        scrollsSideways = true;
        setEllipsize(scroll ? null : TextUtils.TruncateAt.END);
        // A soft edge where the rest of a long name is hidden
        setHorizontalFadingEdgeEnabled(scroll);
        setFadingEdgeLength(Math.round(10 * getResources().getDisplayMetrics().density));
        if (scroll && isAttachedToWindow())
            waitToScroll();
        requestLayout();
    }

    @Override
    protected void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter);
        if (scroller != null) { // another card in the same tile
            scroller.cancel();
            scroller = null;
            scrollTo(0, 0);
        }
        requestLayout(); // the new text may need another size
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (scroll)
            waitToScroll();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(scrollAgain);
        if (scroller != null)
            scroller.cancel();
        scroller = null;
        scrollTo(0, 0);
        super.onDetachedFromWindow();
    }

    /** The first time, the names wait different times, so that they don't all move together */
    private void waitToScroll() {
        removeCallbacks(scrollAgain);
        postDelayed(scrollAgain, 1500 + Math.abs(getText().toString().hashCode() % 4000));
    }

    /** A name that is too long moves to its end and back, then it waits for the next time */
    private void scrollOnce() {
        Layout layout = getLayout();
        int room = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        int overflow = layout == null || room <= 0 ? 0 : (int) Math.ceil(layout.getLineWidth(0) - room);
        long time = 0;
        if (overflow > 0 && (scroller == null || !scroller.isRunning()) && isShown() && CardView.animationsOn(getContext())) {
            float density = getResources().getDisplayMetrics().density;
            long there = Math.max(700, Math.round(overflow / density / SPEED_DP * 1000));
            ObjectAnimator forth = ObjectAnimator.ofInt(this, "scrollX", 0, overflow).setDuration(there);
            ObjectAnimator back = ObjectAnimator.ofInt(this, "scrollX", overflow, 0).setDuration(BACK_MS);
            back.setStartDelay(HOLD_MS);
            scroller = new AnimatorSet();
            scroller.playSequentially(forth, back);
            scroller.setInterpolator(new AccelerateDecelerateInterpolator());
            scroller.start();
            time = there + HOLD_MS + BACK_MS;
        }
        postDelayed(scrollAgain, time + WAIT_MS);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
        if (oneLine) {
            if (getTextSize() != fullSize)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, fullSize);
            boolean tooLong = width > 0 && getPaint().measureText(getText().toString()) > width;
            int gravity = tooLong ? fullGravity & Gravity.VERTICAL_GRAVITY_MASK | Gravity.START : fullGravity;
            if (getGravity() != gravity)
                setGravity(gravity);
            if (tooLong != scrollsSideways) {
                scrollsSideways = tooLong;
                setHorizontallyScrolling(tooLong); // otherwise the line is much wider than the view, which can't be centred
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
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

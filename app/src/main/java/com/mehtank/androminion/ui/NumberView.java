package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;

import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Fonts;

/**
 * A number on a coin or another symbol, in the middle of it. Android centres a line of text by the height of the font,
 * with room above and below the digits that is different in every font, so that on some phones the numbers are too low.
 * Here the digits themselves are in the middle, between the paddings.
 */
public class NumberView extends AppCompatTextView {
    /** The width of the outline as a part of the size of the text, on both sides of the edge */
    private static final float OUTLINE = 0.18f;

    /** Around the digits, for a number on a symbol with several colours */
    private int outline = Color.TRANSPARENT;

    public NumberView(Context context) {
        super(context);
    }

    public NumberView(Context context, AttributeSet attrs) {
        super(context, attrs);
        super.setTextSize(TypedValue.COMPLEX_UNIT_PX, getTextSize() * Fonts.getNumberScale(context));
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.NumberView);
        outline = a.getColor(R.styleable.NumberView_outlineColor, Color.TRANSPARENT);
        a.recycle();
    }

    /** All sizes are for the standard font. In a font with low digits, they are larger, so that they look the same. */
    @Override
    public void setTextSize(int unit, float size) {
        super.setTextSize(unit, size * Fonts.getNumberScale(getContext()));
    }

    @Override
    public void setTextAppearance(Context context, int style) {
        super.setTextAppearance(context, style);
        super.setTextSize(TypedValue.COMPLEX_UNIT_PX, getTextSize() * Fonts.getNumberScale(context));
    }

    /** @return a picture of a coin with this number, as large as the cost on a card is in relation to its coin */
    public static Drawable makeCoin(Context context, String number, int sizeDp) {
        int size = Math.round(sizeDp * context.getResources().getDisplayMetrics().density);
        NumberView view = new NumberView(context);
        TextViewCompat.setTextAppearance(view, R.style.style_cardview_cost);
        view.setSingleLine(false); // a single line would be moved to its place only on the screen
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(ContextCompat.getColor(context, R.color.coinText));
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * (number.length() > 1 ? 0.47f : 0.55f));
        view.setBackgroundResource(R.drawable.coin);
        view.setText(number);
        int exactly = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        view.measure(exactly, exactly);
        view.layout(0, 0, size, size);
        Bitmap picture = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(picture));
        return new BitmapDrawable(context.getResources(), picture);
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
        if (outline != Color.TRANSPARENT) {
            Paint paint = getPaint();
            paint.setTextAlign(Paint.Align.LEFT);
            drawOutline(canvas, getText().toString(), getCompoundPaddingLeft() + layout.getLineLeft(0), getBaseline(), paint, outline);
        }
        super.onDraw(canvas);
        canvas.restore();
    }

    /** Draws the edge of a text that is then drawn on top of it with the same paint */
    static void drawOutline(Canvas canvas, String text, float x, float baseline, Paint paint, int color) {
        int textColor = paint.getColor();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(paint.getTextSize() * OUTLINE);
        paint.setColor(color);
        canvas.drawText(text, x, baseline, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(textColor);
    }

    /** How far below the middle of the digits their baseline is. The same for all numbers, so that they are in line. */
    static float getBaselineBelowMiddle(Paint paint) {
        Rect digit = new Rect();
        paint.getTextBounds("0", 0, 1, digit);
        return -(digit.top + digit.bottom) / 2f;
    }
}

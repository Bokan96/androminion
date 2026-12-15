package com.mehtank.androminion.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Background of a card: a rounded tile, slightly tinted in the colour of the card type, with a stripe in that
 * colour on the left. Cards with two types get a stripe in two colours.
 */
class TileDrawable extends Drawable {
    private static final float TINT = 0.14f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final float density;

    private int fillColor, borderColor, typeColor, secondTypeColor;
    private float borderWidth;

    TileDrawable(float density) {
        this.density = density;
    }

    /** @param secondTypeColor same as typeColor for cards with a single type */
    void setCard(int tileColor, int typeColor, int secondTypeColor) {
        this.fillColor = mix(tileColor, typeColor, TINT);
        this.typeColor = typeColor;
        this.secondTypeColor = secondTypeColor;
        invalidateSelf();
    }

    void setBorder(int color, float widthDp) {
        this.borderColor = color;
        this.borderWidth = widthDp * density;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        float radius = 8 * density;
        float stripe = 5 * density;
        rect.set(getBounds());

        canvas.save();
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fillColor);
        canvas.drawRect(rect, paint);
        paint.setColor(typeColor);
        canvas.drawRect(rect.left, rect.top, rect.left + stripe, rect.bottom, paint);
        if (secondTypeColor != typeColor) {
            paint.setColor(secondTypeColor);
            canvas.drawRect(rect.left, rect.centerY(), rect.left + stripe, rect.bottom, paint);
        }
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(borderWidth);
        paint.setColor(borderColor);
        rect.inset(borderWidth / 2, borderWidth / 2);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    private static int mix(int a, int b, float amount) {
        int result = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = (a >> shift) & 0xFF;
            int to = (b >> shift) & 0xFF;
            result = (result << 8) | Math.round(from + (to - from) * amount);
        }
        return result;
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

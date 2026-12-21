package com.mehtank.androminion.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import com.mehtank.androminion.util.CardImages;

/**
 * Background of a card: a rounded tile, slightly tinted in the colour of the card type, with a stripe in that
 * colour on the left. Cards with two types get a stripe in two colours. The tile can also show the picture of the card.
 */
class TileDrawable extends Drawable {
    private static final float TINT = 0.14f;
    /** How much of the picture gets darker towards the bottom, and how dark it gets there */
    private static final float SHADE_PART = 0.55f;
    private static final int SHADE_COLOR = 0xB0000000;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shadePaint = new Paint();
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final RectF artRect = new RectF();
    private final Rect artPart = new Rect();
    private final float density;

    private int fillColor, borderColor, typeColor, secondTypeColor;
    private float borderWidth;
    private CardImages.Art art;
    private int artTop;
    private boolean shadeArt;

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

    /**
     * @param art null for a tile without a picture
     * @param top where the picture starts, so that there is space for the name
     * @param shade whether the bottom of the picture gets darker, so that symbols on it are easy to see
     */
    void setArt(CardImages.Art art, int top, boolean shade) {
        this.art = art;
        this.artTop = top;
        this.shadeArt = shade;
        invalidateSelf();
    }

    void setBorder(int color, float widthDp) {
        this.borderColor = color;
        this.borderWidth = widthDp * density;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        float radius = 4 * density;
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
        if (art != null) {
            artRect.set(rect.left + stripe, rect.top + artTop, rect.right, rect.bottom);
            drawArt(canvas);
        }
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(borderWidth);
        paint.setColor(borderColor);
        rect.inset(borderWidth / 2, borderWidth / 2);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    /** Fills the whole space with the middle of the picture, without stretching it. */
    private void drawArt(Canvas canvas) {
        if (artRect.isEmpty())
            return;
        float scale = Math.max(artRect.width() / art.part.width(), artRect.height() / art.part.height());
        artPart.set(art.part);
        artPart.inset(Math.round((art.part.width() - artRect.width() / scale) / 2),
                Math.round((art.part.height() - artRect.height() / scale) / 2));
        canvas.drawBitmap(art.image, artPart, artRect, artPaint);
        if (shadeArt) {
            float top = artRect.bottom - artRect.height() * SHADE_PART;
            shadePaint.setShader(new LinearGradient(0, top, 0, artRect.bottom, 0, SHADE_COLOR, Shader.TileMode.CLAMP));
            canvas.drawRect(artRect.left, top, artRect.right, artRect.bottom, shadePaint);
        }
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

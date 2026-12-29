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
 * The stripe can be turned off in the settings; the tile is then tinted a little more, see setStripe(). An empty
 * pile gets a red cross, see setCrossed().
 */
class TileDrawable extends Drawable {
    static final int STRIPE_DP = 5;
    private static final float TINT = 0.14f, TINT_WITHOUT_STRIPE = 0.22f;
    /** How much of the picture gets darker towards the bottom, and how dark it gets there */
    private static final float SHADE_PART = 0.55f;
    private static final int SHADE_COLOR = 0xB0000000;
    /** How much of the picture's width a panning picture shows when it is fully closer, see setPan() */
    private static final float PAN_ZOOM = 0.88f; // 1.14 times as close: more is restless

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shadePaint = new Paint();
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final RectF artRect = new RectF();
    private final Rect artPart = new Rect();
    private final float density;

    private int tileColor, fillColor, borderColor, typeColor, secondTypeColor;
    private boolean stripe = true;
    /** See setCrossed() */
    private boolean crossed, banned;
    private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** A muted red, as the tile of an empty pile is dim; the view makes it dimmer still */
    private static final int CROSS_COLOR = 0xBFB5524B;
    /** Of a banned pile: it has cards left, so it has to stand out, also on a red or golden picture */
    private static final int BANNED_COLOR = 0xFFFF5A48, BANNED_EDGE_COLOR = 0xFF000000;
    private static final float CROSS_INSET = 0.18f, CROSS_WIDTH_DP = 3;
    private float borderWidth;
    private CardImages.Art art;
    private int artTop;
    private boolean shadeArt;
    /** Where a panning picture is, 0 (left) to 1 (right), and how much closer it is, 0 to 1; see setPan() */
    private float pan = 0.5f, zoom = 0;

    TileDrawable(float density) {
        this.density = density;
    }

    /** @return the colour of the tile with its tint */
    int getFillColor() {
        return fillColor;
    }

    /** @param secondTypeColor same as typeColor for cards with a single type */
    void setCard(int tileColor, int typeColor, int secondTypeColor) {
        this.tileColor = tileColor;
        this.typeColor = typeColor;
        this.secondTypeColor = secondTypeColor;
        this.fillColor = mix(tileColor, typeColor, stripe ? TINT : TINT_WITHOUT_STRIPE);
        invalidateSelf();
    }

    /** Whether the tile has a red cross from corner to corner: the pile is empty, or banned, which gives it a brighter one */
    void setCrossed(boolean crossed, boolean banned) {
        if (this.crossed == crossed && this.banned == banned)
            return;
        this.crossed = crossed;
        this.banned = banned;
        invalidateSelf();
    }

    /** Whether the tile has the stripe in the colour of the card type on its left */
    void setStripe(boolean stripe) {
        this.stripe = stripe;
        setCard(tileColor, typeColor, secondTypeColor);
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

    /**
     * A selected card's picture slowly pans across: a part of it, closer by up to PAN_ZOOM, moves from the left of the
     * picture (0) to its right (1) and a little from top to bottom. With zoom 0 the picture is as usual.
     */
    void setPan(float pan, float zoom) {
        this.pan = pan;
        this.zoom = zoom;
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
        float stripe = this.stripe ? STRIPE_DP * density : 0;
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
        if (secondTypeColor != typeColor && stripe > 0) {
            paint.setColor(secondTypeColor);
            canvas.drawRect(rect.left, rect.centerY(), rect.left + stripe, rect.bottom, paint);
        }
        if (art != null) {
            artRect.set(rect.left + stripe, rect.top + artTop, rect.right, rect.bottom);
            drawArt(canvas);
        }
        if (crossed) {
            float inset = Math.min(rect.width(), rect.height()) * CROSS_INSET;
            crossPaint.setStyle(Paint.Style.STROKE);
            crossPaint.setStrokeCap(Paint.Cap.ROUND);
            if (banned)
                drawCross(canvas, inset, CROSS_WIDTH_DP + 2.5f, BANNED_EDGE_COLOR);
            drawCross(canvas, inset, CROSS_WIDTH_DP, banned ? BANNED_COLOR : CROSS_COLOR);
        }
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(borderWidth);
        paint.setColor(borderColor);
        rect.inset(borderWidth / 2, borderWidth / 2);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    private void drawCross(Canvas canvas, float inset, float widthDp, int color) {
        crossPaint.setStrokeWidth(widthDp * density);
        crossPaint.setColor(color);
        canvas.drawLine(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset, crossPaint);
        canvas.drawLine(rect.right - inset, rect.top + inset, rect.left + inset, rect.bottom - inset, crossPaint);
    }

    /** Fills the whole space with the middle of the picture, without stretching it. */
    private void drawArt(Canvas canvas) {
        if (artRect.isEmpty())
            return;
        float scale = Math.max(artRect.width() / art.part.width(), artRect.height() / art.part.height());
        artPart.set(art.part);
        artPart.inset(Math.round((art.part.width() - artRect.width() / scale) / 2),
                Math.round((art.part.height() - artRect.height() / scale) / 2));
        if (zoom > 0) {
            // Closer, and moving across the part of the picture that the tiles show
            float closer = 1 - (1 - PAN_ZOOM) * zoom;
            int width = Math.round(artPart.width() * closer), height = Math.round(artPart.height() * closer);
            int left = art.part.left + Math.round((art.part.width() - width) * pan);
            int top = artPart.top + Math.round((artPart.height() - height) * (0.25f + 0.5f * pan));
            artPart.set(left, top, left + width, top + height);
        }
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

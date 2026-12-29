package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * A golden seal with a wavy edge and the symbol of an achievement, on a ribbon with two ends that hang down. It has the
 * same colours on every table. As wide as its bounds; the ribbon takes what is left below.
 */
class SealDrawable extends Drawable {
    private static final int GOLD_LIGHT = 0xFFF9E3A0, GOLD = 0xFFDCA840, GOLD_DARK = 0xFFAD7420, EDGE = 0xFF6E4711, SYMBOL = 0xFF4E300B;
    private static final int RIBBON = 0xFFB3263F, RIBBON_DARK = 0xFF841A2D;
    private static final int WAVES = 18;
    private static final float WAVE = 0.05f, RING = 0.74f, SYMBOL_SIZE = 0.98f;

    private final Context context;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path edge = new Path(), leftEnd = new Path(), rightEnd = new Path();
    private Shader face, ring;
    private Drawable symbol;
    private float x, y, radius;
    private float shine;

    SealDrawable(Context context) {
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
    }

    void setIcon(int icon) {
        symbol = ContextCompat.getDrawable(context, icon).mutate();
        symbol.setTint(SYMBOL);
        placeSymbol();
        invalidateSelf();
    }

    /** @param shine where the gleam is on its way over the seal, from 0 to 1; at both ends it can't be seen */
    void setShine(float shine) {
        this.shine = shine;
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        radius = bounds.width() / 2f - density;
        x = bounds.exactCenterX();
        y = bounds.top + bounds.width() / 2f;
        edge.reset();
        int steps = WAVES * 12;
        for (int i = 0; i < steps; i++) {
            double angle = 2 * Math.PI * i / steps;
            float r = radius * (1 - WAVE + WAVE * (float) Math.cos(WAVES * angle));
            float px = x + r * (float) Math.sin(angle), py = y - r * (float) Math.cos(angle);
            if (i == 0)
                edge.moveTo(px, py);
            else
                edge.lineTo(px, py);
        }
        edge.close();
        setRibbonEnd(leftEnd, -1, bounds.bottom);
        setRibbonEnd(rightEnd, 1, bounds.bottom);
        face = new LinearGradient(x - 0.7f * radius, y - 0.7f * radius, x + 0.7f * radius, y + 0.7f * radius,
                new int[] { GOLD_LIGHT, GOLD, GOLD_DARK }, null, Shader.TileMode.CLAMP);
        // The other way round, so that the middle looks pressed in
        ring = new LinearGradient(x - 0.6f * radius, y - 0.6f * radius, x + 0.6f * radius, y + 0.6f * radius,
                new int[] { GOLD_DARK, GOLD, GOLD_LIGHT }, null, Shader.TileMode.CLAMP);
        placeSymbol();
    }

    /** One end of the ribbon, from behind the seal down to its edge, with a notch like in a swallow's tail */
    private void setRibbonEnd(Path end, int side, float bottom) {
        float top = y + 0.4f * radius, width = 0.52f * radius, lean = 0.3f * radius;
        float inner = x + side * 0.06f * radius, outer = inner + side * width;
        end.reset();
        end.moveTo(inner, top);
        end.lineTo(outer, top);
        end.lineTo(outer + side * lean, bottom - 0.08f * radius);
        end.lineTo((inner + outer) / 2 + side * 0.8f * lean, bottom - 0.24f * radius);
        end.lineTo(inner + side * 0.7f * lean, bottom);
        end.close();
    }

    private void placeSymbol() {
        if (symbol == null)
            return;
        float half = SYMBOL_SIZE * radius / 2;
        symbol.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(RIBBON_DARK);
        canvas.drawPath(leftEnd, paint);
        paint.setColor(RIBBON);
        canvas.drawPath(rightEnd, paint);

        paint.setShader(face);
        canvas.drawPath(edge, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * density);
        paint.setShader(ring);
        canvas.drawCircle(x, y, RING * radius, paint);
        paint.setShader(null);
        paint.setStrokeWidth(density);
        paint.setColor(EDGE);
        canvas.drawPath(edge, paint);
        if (symbol != null)
            symbol.draw(canvas);
        if (shine > 0 && shine < 1)
            drawShine(canvas);
    }

    private void drawShine(Canvas canvas) {
        float width = 0.5f * radius, middle = x + (shine * 2 - 1) * (radius + width);
        canvas.save();
        canvas.clipPath(edge);
        canvas.rotate(20, x, y);
        int white = Color.argb(150, 255, 255, 255), none = Color.argb(0, 255, 255, 255);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(new LinearGradient(middle - width, 0, middle + width, 0, new int[] { none, white, none }, null, Shader.TileMode.CLAMP));
        canvas.drawRect(middle - width, y - 2 * radius, middle + width, y + 2 * radius, paint);
        paint.setShader(null);
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

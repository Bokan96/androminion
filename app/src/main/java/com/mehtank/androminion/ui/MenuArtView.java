package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import com.mehtank.androminion.util.CardImages;
import com.vdom.api.Card;
import com.vdom.core.Cards;

import java.util.Random;

/**
 * The picture of a card behind the top of the main menu. It is half transparent and fades out at the top and the bottom, so
 * it takes the colours of every theme. It moves very slowly to one side, and from time to time it fades into another
 * one. Without bundled pictures, as in a version built from the public code, it takes up no space and the menu looks as
 * it does without it.
 */
public class MenuArtView extends View {
    /** Landscapes and towns, without big faces behind the logo */
    private static final Card[] CARDS = { Cards.village, Cards.lighthouse, Cards.island, Cards.wharf, Cards.caravan,
            Cards.borderVillage, Cards.inn, Cards.moat, Cards.palace, Cards.distantLands, Cards.port, Cards.fortress,
            Cards.walledVillage, Cards.oasis, Cards.hamlet, Cards.merchantShip, Cards.pirateShip, Cards.temple,
            Cards.watchTower, Cards.farmland };
    private static final long SHOWN_MS = 12000, FADE_MS = 2500;
    /** A picture moves from the moment it starts to fade in until it has faded out again, and a bit longer if the next one is late */
    private static final long PAN_MS = SHOWN_MS + 2 * FADE_MS + 1000;
    /** The pictures are this much larger than the view, so that they have room to move */
    private static final float ZOOM = 1.18f;
    /** Slow movements don't need more frames than this */
    private static final long FRAME_MS = 33;
    /** How much of the picture shows through at the top, of 255 */
    private static final int STRENGTH = 140;

    private static final Random random = new Random();
    /** The picture shown last, so that the menu doesn't open with the same one again */
    private static int last = -1;

    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint mask = new Paint();
    private final RectF place = new RectF();
    private Shown current, previous;
    private boolean visible, loading;
    /** When the menu was last hidden, during which the picture stays where it is */
    private long hiddenSince;
    private final Runnable next = this::loadNext;

    /** A picture, and how it moves */
    private static class Shown {
        final CardImages.Art art;
        long start = SystemClock.uptimeMillis();
        /** To the left or right, and up or down: from -1 to 1 or the other way round */
        final int x = random.nextBoolean() ? 1 : -1, y = random.nextBoolean() ? 1 : -1;

        Shown(CardImages.Art art) {
            this.art = art;
        }

        /** @return from 0, just coming, to 1, there */
        float getFade() {
            float t = Math.min(1, (SystemClock.uptimeMillis() - start) / (float) FADE_MS);
            return t * t * (3 - 2 * t);
        }

        /** @return from -1 to 1 */
        float getPan() {
            return Math.min(1, (SystemClock.uptimeMillis() - start) / (float) PAN_MS) * 2 - 1;
        }
    }

    public MenuArtView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        if (isInEditMode() || !CardImages.isAvailable(context))
            setVisibility(GONE);
    }

    /** As wide as the menu, and as high as the pictures are for this width, but not higher than the layout allows */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.min(width * 3 / 4, getResources().getDisplayMetrics().heightPixels * 2 / 5));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        mask.setShader(new LinearGradient(0, 0, 0, h, new int[] { 0, 0xff000000, 0xd0000000, 0 }, new float[] { 0, 0.08f, 0.45f, 1 }, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        boolean before = visible;
        visible = visibility == VISIBLE && getVisibility() == VISIBLE;
        removeCallbacks(next);
        if (!visible) {
            if (before)
                hiddenSince = SystemClock.uptimeMillis();
            return;
        }
        if (current == null) {
            loadNext();
            return;
        }
        if (!before)
            current.start += SystemClock.uptimeMillis() - hiddenSince;
        previous = null;
        invalidate();
        scheduleNext();
    }

    private void scheduleNext() {
        removeCallbacks(next);
        if (visible && CardView.animationsOn(getContext()))
            postDelayed(next, SHOWN_MS);
    }

    private void loadNext() {
        if (loading)
            return;
        loading = true;
        int index = random.nextInt(CARDS.length);
        if (index == last)
            index = (index + 1) % CARDS.length;
        last = index;
        final Card card = CARDS[index];
        final Context context = getContext().getApplicationContext();
        new Thread(() -> {
            final CardImages.Art loaded = CardImages.getArt(context, card);
            post(() -> show(loaded));
        }, "menu picture").start();
    }

    private void show(CardImages.Art loaded) {
        loading = false;
        if (loaded != null) {
            previous = current;
            current = new Shown(loaded);
            invalidate();
        }
        scheduleNext();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (current == null)
            return;
        boolean moves = CardView.animationsOn(getContext());
        float fade = moves ? current.getFade() : 1;
        canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        // The new picture comes over the old one, which stays as it is below it. Only then is everything made transparent.
        if (previous != null && fade < 1)
            draw(canvas, previous, 1, moves);
        draw(canvas, current, fade, moves);
        mask.setAlpha(STRENGTH);
        canvas.drawRect(0, 0, getWidth(), getHeight(), mask);
        canvas.restore();
        if (fade == 1)
            previous = null;
        if (moves && visible)
            postInvalidateDelayed(FRAME_MS);
    }

    /** Fills the view with the picture, and cuts off what is too much at the top and the bottom or at the sides. */
    private void draw(Canvas canvas, Shown shown, float alpha, boolean moves) {
        Bitmap image = shown.art.image;
        Rect part = shown.art.part;
        float scale = ZOOM * Math.max(getWidth() / (float) part.width(), getHeight() / (float) part.height());
        float w = part.width() * scale, h = part.height() * scale;
        // The same way for all pictures, also for one with more to spare on one side
        float room = (ZOOM - 1) / 2, pan = moves ? shown.getPan() : 0;
        float x = getWidth() / 2f + shown.x * pan * room * getWidth(), y = getHeight() / 2f + shown.y * pan * room * getHeight();
        place.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
        picture.setAlpha(Math.round(255 * alpha));
        canvas.drawBitmap(image, part, place, picture);
    }
}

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
import android.util.AttributeSet;
import android.view.View;

import com.mehtank.androminion.util.CardImages;
import com.vdom.api.Card;
import com.vdom.core.Cards;

import java.util.Random;

/**
 * The picture of a card behind the top of the main menu. It is half transparent and fades out at the top and the bottom, so
 * it takes the colours of every theme, and from time to time it changes to another one. Without bundled pictures, as
 * in a version built from the public code, it takes up no space and the menu looks as it does without it.
 */
public class MenuArtView extends View {
    /** Landscapes and towns, without big faces behind the logo */
    private static final Card[] CARDS = { Cards.village, Cards.lighthouse, Cards.island, Cards.wharf, Cards.caravan,
            Cards.borderVillage, Cards.inn, Cards.moat, Cards.palace, Cards.distantLands, Cards.port, Cards.fortress,
            Cards.walledVillage, Cards.oasis, Cards.hamlet, Cards.merchantShip, Cards.pirateShip, Cards.temple,
            Cards.watchTower, Cards.farmland };
    private static final long SHOWN_MS = 12000, FADE_MS = 1800;
    /** How much of the picture shows through at the top, of 255 */
    private static final int STRENGTH = 140;

    private static final Random random = new Random();
    /** The picture shown last, so that the menu doesn't open with the same one again */
    private static int last = -1;

    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint mask = new Paint();
    private final RectF place = new RectF();
    private CardImages.Art art, previous;
    private long fadeStart;
    private boolean visible, loading;
    private final Runnable next = this::loadNext;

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
        visible = visibility == VISIBLE && getVisibility() == VISIBLE;
        removeCallbacks(next);
        if (!visible)
            return;
        if (art == null)
            loadNext();
        else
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
            previous = art;
            art = loaded;
            fadeStart = getDrawingTime();
            invalidate();
        }
        scheduleNext();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (art == null)
            return;
        float shown = CardView.animationsOn(getContext()) ? Math.min(1, Math.max(0, getDrawingTime() - fadeStart) / (float) FADE_MS) : 1;
        canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        // The new picture comes over the old one, which stays as it is below it. Only then is everything made transparent.
        if (previous != null && shown < 1)
            draw(canvas, previous, 1);
        draw(canvas, art, shown);
        mask.setAlpha(STRENGTH);
        canvas.drawRect(0, 0, getWidth(), getHeight(), mask);
        canvas.restore();
        if (shown < 1)
            postInvalidateOnAnimation();
        else
            previous = null;
    }

    /** Fills the view with the picture, and cuts off what is too much at the top and the bottom or at the sides. */
    private void draw(Canvas canvas, CardImages.Art art, float alpha) {
        Bitmap image = art.image;
        Rect part = art.part;
        float scale = Math.max(getWidth() / (float) part.width(), getHeight() / (float) part.height());
        float w = part.width() * scale, h = part.height() * scale;
        place.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
        picture.setAlpha(Math.round(255 * alpha));
        canvas.drawBitmap(image, part, place, picture);
    }
}

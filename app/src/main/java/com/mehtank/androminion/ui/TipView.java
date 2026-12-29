package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;

/**
 * One tip in front of the table: a frame around the place that it is about, and next to it a box with the text and two
 * buttons. Taps beside the box go through to the table, so that the player can do right away what the tip says.
 */
class TipView extends FrameLayout implements ViewTreeObserver.OnPreDrawListener {
    private static final float MARGIN_DP = 12, FRAME_DP = 2.5f, FRAME_SPACE_DP = 3, CORNER_DP = 8, ARROW_DP = 9, GAP_DP = 4;
    /** From this distance on, an arrow would point at something else in between */
    private static final float FAR_DP = 40;
    private static final long FADE_MS = 180;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final View box, place, bottomPanel;
    private final float dp = getResources().getDisplayMetrics().density;
    /** Where the place is now, in this view, or empty if it can't be seen */
    private final Rect placeAt = new Rect();
    private final RectF frame = new RectF();
    private final Path arrow = new Path();

    TipView(Context context, String text, View place, View bottomPanel, Runnable next, Runnable stop) {
        super(context);
        this.place = place;
        this.bottomPanel = bottomPanel;
        paint.setColor(CardView.getThemeColor(context, R.attr.accentColor));
        setWillNotDraw(false);
        LayoutInflater.from(context).inflate(R.layout.view_guide_tip, this, true);
        box = findViewById(R.id.guideBox);
        ((TextView) findViewById(R.id.guideText)).setText(text);
        findViewById(R.id.guideNext).setOnClickListener(v -> next.run());
        findViewById(R.id.guideStop).setOnClickListener(v -> stop.run());
        if (CardView.animationsOn(context)) {
            setAlpha(0);
            animate().alpha(1).setDuration(FADE_MS).start();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(this);
        super.onDetachedFromWindow();
    }

    /** The place can move, e.g. when the board scrolls or the device is turned. The tip goes with it. */
    @Override
    public boolean onPreDraw() {
        Rect now = getPlace(place);
        if (place instanceof CardRowView && !((CardRowView) place).getTiles().isEmpty())
            now.top = Math.max(now.top, getPlace(((CardRowView) place).getTile(0)).top); // without the space for a card that is picked
        int limit = getPlace(bottomPanel).top;
        if (limit <= 0)
            limit = getHeight();
        float y = getBoxTop(now, limit);
        if (now.equals(placeAt) && y == box.getTranslationY())
            return true;
        placeAt.set(now);
        box.setTranslationY(y);
        // The box begins where the place does, as far as it fits on the screen
        float margin = MARGIN_DP * dp;
        box.setTranslationX(Math.max(margin, Math.min(now.centerX() - box.getWidth() / 2f, getWidth() - margin - box.getWidth())));
        arrow.rewind();
        if (!now.isEmpty()) {
            float half = ARROW_DP * dp, x = Math.max(box.getTranslationX() + 2 * half, Math.min(now.centerX(), box.getTranslationX() + box.getWidth() - 2 * half));
            boolean below = y >= now.bottom, above = y + box.getHeight() <= now.top && now.top - y - box.getHeight() < FAR_DP * dp;
            if (below || above) {
                float base = below ? y + dp : y + box.getHeight() - dp;
                arrow.moveTo(x - half, base);
                arrow.lineTo(x + half, base);
                arrow.lineTo(x, below ? base - half : base + half);
                arrow.close();
            }
        }
        invalidate();
        return true;
    }

    private Rect getPlace(View view) {
        Rect at = new Rect();
        if (view == null || !view.isShown() || !view.getGlobalVisibleRect(at))
            return new Rect();
        int[] here = new int[2], root = new int[2];
        getLocationInWindow(here);
        view.getRootView().getLocationInWindow(root);
        at.offset(root[0] - here[0], root[1] - here[1]);
        return at;
    }

    /** @param limit where the panel with the buttons begins, which the box doesn't cover */
    private float getBoxTop(Rect at, int limit) {
        float space = (ARROW_DP + GAP_DP + FRAME_SPACE_DP) * dp, height = box.getHeight(), margin = MARGIN_DP * dp;
        if (at.isEmpty())
            return Math.max(margin, (limit - height) / 2);
        if (at.top >= limit) // on the panel, e.g. the hand: above the buttons
            return Math.max(margin, limit - space - height);
        if (at.bottom + space + height + margin <= limit)
            return at.bottom + space;
        if (at.top - space - height >= margin)
            return at.top - space - height;
        return Math.max(margin, limit - margin - height); // in front of a part of the place
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (placeAt.isEmpty())
            return;
        float space = FRAME_SPACE_DP * dp, inside = FRAME_DP * dp / 2;
        frame.set(Math.max(inside, placeAt.left - space), placeAt.top - space, Math.min(getWidth() - inside, placeAt.right + space), placeAt.bottom + space);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(FRAME_DP * dp);
        canvas.drawRoundRect(frame, CORNER_DP * dp, CORNER_DP * dp, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(arrow, paint);
    }
}

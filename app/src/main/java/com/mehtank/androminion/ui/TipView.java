package com.mehtank.androminion.ui;

import java.util.List;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;

/**
 * One tip in front of the table: a box with the text and two buttons, a frame around the place that it is about, and an
 * arrow from the box to what the text mentions, e.g. the icon for the Actions. That is drawn larger, in a slow pulse, over
 * the real one. Taps beside the box go through to the table, so that the player can do right away what the tip says.
 */
class TipView extends FrameLayout implements ViewTreeObserver.OnPreDrawListener {
    /** What a tip mentions. Asked again before each pulse, as the table can make its tiles anew. */
    interface Targets {
        /** @return those of one list pulse together, and one list after the other; the arrow points at the first of each */
        List<List<View>> get();
    }

    private static final float MARGIN_DP = 12, FRAME_DP = 2.5f, FRAME_SPACE_DP = 3, CORNER_DP = 8, ARROW_DP = 9, GAP_DP = 4;
    /** From this distance on, the arrow is a line with a head, and not only a corner of the box */
    private static final float FAR_DP = 40, LONG_ARROW_DP = 76;
    private static final float LINE_DP = 3.5f, HEAD_DP = 11, HEAD_GAP_DP = 6;
    private static final long FADE_MS = 180, PULSE_MS = 1500;
    /** How much larger a target gets: both sides together, but not more than this part of its size */
    private static final float GROW_DP = 22, MAX_GROWTH = 0.8f;
    /** The size without animations, as a part of the full growth */
    private static final float STILL = 0.6f;
    private static final float FINGER_DP = 17;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final View box, place, bottomPanel;
    private final float dp = getResources().getDisplayMetrics().density;
    /** Where the place is now, in this view, or empty if it can't be seen */
    private final Rect placeAt = new Rect();
    private final RectF frame = new RectF();
    private final Path arrow = new Path(), line = new Path();
    private final Targets targets;
    /** Whether the targets are pressed to be seen: then a finger is drawn on them */
    private final boolean isPressed;
    private final boolean isAnimated;
    private List<List<View>> groups;
    private long pulse = -1, start;
    private final int color;

    TipView(Context context, String text, View place, Targets targets, boolean isPressed, View bottomPanel, Runnable next, Runnable stop) {
        super(context);
        this.place = place;
        this.targets = targets;
        this.isPressed = isPressed;
        this.bottomPanel = bottomPanel;
        groups = targets.get();
        isAnimated = CardView.animationsOn(context);
        start = SystemClock.uptimeMillis() + FADE_MS;
        color = CardView.getThemeColor(context, R.attr.accentColor);
        paint.setColor(color);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setWillNotDraw(false);
        LayoutInflater.from(context).inflate(R.layout.view_guide_tip, this, true);
        box = findViewById(R.id.guideBox);
        ((TextView) findViewById(R.id.guideText)).setText(text);
        findViewById(R.id.guideNext).setOnClickListener(v -> next.run());
        findViewById(R.id.guideStop).setOnClickListener(v -> stop.run());
        if (isAnimated) {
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
        invalidate();
        return true;
    }

    /** @return the visible part of a view, in this one */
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
        // A small icon of the top bar gets a real arrow, which needs some room
        float space = (isTarget(place) && at.bottom < getHeight() / 4 ? LONG_ARROW_DP : ARROW_DP + GAP_DP + FRAME_SPACE_DP) * dp, height = box.getHeight(), margin = MARGIN_DP * dp;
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
        long time = Math.max(0, SystemClock.uptimeMillis() - start);
        if (time / PULSE_MS != pulse) {
            pulse = time / PULSE_MS;
            groups = targets.get();
        }
        if (!placeAt.isEmpty() && !isTarget(place)) {
            float space = FRAME_SPACE_DP * dp, inside = FRAME_DP * dp / 2;
            frame.set(Math.max(inside, placeAt.left - space), placeAt.top - space, Math.min(getWidth() - inside, placeAt.right + space), placeAt.bottom + space);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(FRAME_DP * dp);
            canvas.drawRoundRect(frame, CORNER_DP * dp, CORNER_DP * dp, paint);
        }
        if (groups.isEmpty()) {
            if (!placeAt.isEmpty())
                drawArrow(canvas, new RectF(placeAt), 1);
        } else if (isAnimated) {
            float part = (time % PULSE_MS) / (float) PULSE_MS, growth = (float) Math.pow(Math.sin(Math.PI * part), 2);
            drawTargets(canvas, groups.get((int) (pulse % groups.size())), growth, groups.size() > 1 ? Math.min(1, 4 * growth) : 1);
            postInvalidateOnAnimation();
        } else {
            for (List<View> group : groups)
                drawTargets(canvas, group, STILL, 1);
        }
    }

    private boolean isTarget(View view) {
        for (List<View> group : groups) {
            if (group.contains(view))
                return true;
        }
        return false;
    }

    /** @param growth from 0 for their own size to 1 for the largest */
    private void drawTargets(Canvas canvas, List<View> views, float growth, float arrowAlpha) {
        RectF first = null;
        for (View view : views) {
            Rect at = getPlace(view);
            if (at.isEmpty() || at.width() < view.getWidth() || at.height() < view.getHeight())
                continue; // a part of it can't be seen, e.g. because the board is scrolled
            float scale = 1 + growth * Math.min(MAX_GROWTH, GROW_DP * dp / Math.max(at.width(), at.height()));
            float width = at.width() * scale, height = at.height() * scale;
            float left = Math.max(0, Math.min(at.exactCenterX() - width / 2, getWidth() - width)), top = Math.max(0, at.exactCenterY() - height / 2);
            canvas.save();
            canvas.translate(left, top);
            canvas.scale(scale, scale);
            canvas.translate(-view.getScrollX(), -view.getScrollY());
            if (view instanceof CardView)
                drawBacking(canvas, (CardView) view, growth);
            view.draw(canvas);
            canvas.restore();
            RectF now = new RectF(left, top, left + width, top + height);
            if (isPressed)
                drawFinger(canvas, now, growth);
            if (first == null)
                first = now;
        }
        if (first != null)
            drawArrow(canvas, first, arrowAlpha);
    }

    /** A card that can't be bought is drawn paler, and the real one would shine through the larger one */
    private void drawBacking(Canvas canvas, CardView card, float growth) {
        RectF tile = new RectF(card.getTileBounds());
        tile.inset(dp / 2, dp / 2);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(CardView.getThemeColor(getContext(), R.attr.tileColor));
        paint.setAlpha(Math.round(255 * Math.min(1, growth * 6)));
        canvas.drawRoundRect(tile, 4 * dp, 4 * dp, paint);
        paint.setColor(color);
    }

    /** The place of a finger that holds the card */
    private void drawFinger(Canvas canvas, RectF at, float growth) {
        float radius = FINGER_DP * dp * (1.5f - 0.5f * growth);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(110 * growth));
        canvas.drawCircle(at.centerX(), at.centerY(), radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * dp);
        paint.setAlpha(Math.round(230 * growth));
        canvas.drawCircle(at.centerX(), at.centerY(), radius, paint);
        paint.setColor(color);
    }

    /** From the box to something above or below it */
    private void drawArrow(Canvas canvas, RectF at, float alpha) {
        float boxTop = box.getTranslationY(), boxBottom = boxTop + box.getHeight(), boxLeft = box.getTranslationX();
        boolean isAbove = at.centerY() < boxTop;
        if (!isAbove && at.centerY() < boxBottom)
            return; // behind the box
        float distance = isAbove ? boxTop - at.bottom : at.top - boxBottom, half = ARROW_DP * dp;
        float from = Math.max(boxLeft + 2 * half, Math.min(at.centerX(), boxLeft + box.getWidth() - 2 * half));
        float base = isAbove ? boxTop : boxBottom, up = isAbove ? -1 : 1;
        paint.setAlpha(Math.round(255 * alpha));
        if (distance < FAR_DP * dp) {
            arrow.rewind();
            arrow.moveTo(from - half, base - up * dp);
            arrow.lineTo(from + half, base - up * dp);
            arrow.lineTo(from, base + up * (half - dp));
            arrow.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(arrow, paint);
        } else {
            float head = HEAD_DP * dp, tip = (isAbove ? at.bottom : at.top) - up * HEAD_GAP_DP * dp, end = tip - up * head, middle = (base + end) / 2;
            line.rewind();
            line.moveTo(from, base);
            line.cubicTo(from, middle, at.centerX(), middle, at.centerX(), end);
            arrow.rewind();
            arrow.moveTo(at.centerX() - head * 0.8f, end);
            arrow.lineTo(at.centerX() + head * 0.8f, end);
            arrow.lineTo(at.centerX(), tip);
            arrow.close();
            // A dark edge, so that it can be seen on every card
            for (boolean edge : new boolean[] { true, false }) {
                paint.setColor(edge ? 0xB0000000 : color);
                paint.setAlpha(Math.round(Color.alpha(paint.getColor()) * alpha));
                paint.setStrokeWidth(LINE_DP * dp + (edge ? 2.5f * dp : 0));
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawPath(line, paint);
                paint.setStrokeWidth(2.5f * dp);
                paint.setStyle(edge ? Paint.Style.FILL_AND_STROKE : Paint.Style.FILL);
                canvas.drawPath(arrow, paint);
            }
        }
        paint.setColor(color);
    }
}

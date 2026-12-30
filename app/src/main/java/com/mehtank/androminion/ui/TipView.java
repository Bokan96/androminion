package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.SoundEffects;

/**
 * One tip in front of the table: a box with the text and two buttons, a frame around the place that it is about, and an
 * arrow from the box to what the text mentions, e.g. the icon for the Actions. That is drawn larger, in a slow pulse, in
 * place of the real one. Taps beside the box go through to the table, so that the player can do right away what the tip says.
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
    /** How close to the round corners of the box a corner and a line can begin, and the space beside the box if that takes it */
    private static final float CORNER_FROM_DP = 18, LINE_FROM_DP = 14, LEAST_MARGIN_DP = 8;
    private static final long FADE_MS = 180, PULSE_MS = 1500;
    /** How much larger a target gets: both sides together, but not more than this part of its size */
    private static final float GROW_DP = 22, MAX_GROWTH = 0.8f;
    /** The size without animations, as a part of the full growth */
    private static final float STILL = 0.6f;
    private static final float FINGER_DP = 17;
    /** A finger comes down on the card fast, the card grows while it is held, and both go back when the finger is lifted */
    private static final long HOLD_MS = 2800, PRESS_AT_MS = 600, GROW_AT_MS = 900, LIFT_AT_MS = 2100;
    private static final long PRESS_MS = 90, GROW_MS = 260, SHRINK_MS = 140;
    /** Not to be seen, but still there for a screen reader */
    private static final float HIDDEN = 0.001f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final View box, place, bottomPanel;
    private final float dp = getResources().getDisplayMetrics().density;
    /** Where the place is now, in this view, or empty if it can't be seen */
    private final Rect placeAt = new Rect();
    private final RectF frame = new RectF();
    private final Path arrow = new Path(), line = new Path(), backing = new Path();
    private final Targets targets;
    /** Whether the targets are pressed to be seen: then a finger is drawn on them */
    private final boolean isPressed;
    private final boolean isAnimated;
    private List<List<View>> groups;
    /** The groups that are drawn larger now */
    private List<List<View>> larger = new ArrayList<List<View>>();
    /** The real ones of these are hidden, as they would show through and beside the larger ones; with how opaque they were */
    private final Map<View, Float> hidden = new HashMap<View, Float>();
    private final long start;
    private long time, pulse = -1;
    private final int color;

    TipView(Context context, CharSequence text, View place, Targets targets, boolean isPressed, View bottomPanel, Runnable next, Runnable stop) {
        super(context);
        this.place = place;
        this.targets = targets;
        this.isPressed = isPressed;
        this.bottomPanel = bottomPanel;
        groups = targets.get();
        isAnimated = CardView.animationsOn(context);
        start = SystemClock.uptimeMillis() + (isAnimated ? FADE_MS : 0);
        color = CardView.getThemeColor(context, R.attr.accentColor);
        paint.setColor(color);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setWillNotDraw(false);
        LayoutInflater.from(context).inflate(R.layout.view_guide_tip, this, true);
        box = findViewById(R.id.guideBox);
        TextView textView = (TextView) findViewById(R.id.guideText);
        textView.setText(text);
        textView.setContentDescription(text.toString().replace("\u00A0" + IconSpan.PLACE, "")); // the words say it without the icons
        findViewById(R.id.guideNext).setOnClickListener(v -> next.run());
        findViewById(R.id.guideStop).setOnClickListener(v -> stop.run());
        SoundEffects.setGoesBack(findViewById(R.id.guideStop), true);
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
        larger.clear();
        showAllOthers();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onPreDraw() {
        long now = SystemClock.uptimeMillis(), length = isPressed ? HOLD_MS : PULSE_MS;
        time = Math.max(0, now - start);
        if (time / length != pulse) {
            pulse = time / length;
            groups = targets.get();
        }
        larger.clear();
        if (!isAnimated)
            larger.addAll(groups);
        else if (!groups.isEmpty())
            larger.add(groups.get((int) (pulse % groups.size())));
        showAllOthers();
        for (List<View> group : larger) {
            for (View view : group) {
                // A card has a backing instead, see drawBacking()
                if (now >= start && !(view instanceof CardView) && canBeSeen(view, getPlace(view)) && view.getAlpha() != HIDDEN) {
                    hidden.put(view, view.getAlpha());
                    view.setAlpha(HIDDEN);
                }
            }
        }
        follow();
        return true;
    }

    /** Shows the real ones again that aren't drawn larger now */
    private void showAllOthers() {
        for (Iterator<Map.Entry<View, Float>> it = hidden.entrySet().iterator(); it.hasNext();) {
            Map.Entry<View, Float> entry = it.next();
            View view = entry.getKey();
            boolean isLarger = false;
            for (List<View> group : larger)
                isLarger |= group.contains(view);
            if (isLarger && canBeSeen(view, getPlace(view)))
                continue;
            if (view.getAlpha() == HIDDEN)
                view.setAlpha(entry.getValue());
            it.remove();
        }
    }

    /** @return whether all of it is on the screen, and not only a part, e.g. because the board is scrolled */
    private static boolean canBeSeen(View view, Rect at) {
        return !at.isEmpty() && at.width() >= view.getWidth() && at.height() >= view.getHeight();
    }

    /** The place can move, e.g. when the board scrolls or the device is turned. The tip goes with it. */
    private void follow() {
        Rect now = getPlace(place);
        if (place instanceof CardRowView && !((CardRowView) place).getTiles().isEmpty())
            now.top = Math.max(now.top, getPlace(((CardRowView) place).getTile(0)).top); // without the space for a card that is picked
        int limit = getPlace(bottomPanel).top;
        if (limit <= 0)
            limit = getHeight();
        float x = getBoxLeft(now), y = getBoxTop(now, limit);
        if (now.equals(placeAt) && x == box.getTranslationX() && y == box.getTranslationY())
            return;
        placeAt.set(now);
        box.setTranslationX(x);
        box.setTranslationY(y);
        invalidate();
    }

    /** The box is centred on the place, as far as it fits on the screen and all arrows can go straight up or down from it. */
    private float getBoxLeft(Rect at) {
        float width = box.getWidth(), least = LEAST_MARGIN_DP * dp, most = getWidth() - least - width, corner = LINE_FROM_DP * dp;
        for (List<View> group : groups) {
            View target = getFirst(group);
            if (target == null && at.equals(placeAt))
                return box.getTranslationX(); // the table makes its tiles anew, so there are other targets soon
            if (target == null)
                continue;
            float arrowAt = getPlace(target).exactCenterX(), from = Math.max(least, arrowAt + corner - width), to = Math.min(most, arrowAt - corner);
            if (from <= to) {
                least = from;
                most = to;
            }
        }
        float margin = MARGIN_DP * dp, usual = Math.max(margin, Math.min(at.centerX() - width / 2, getWidth() - margin - width));
        return Math.max(least, Math.min(usual, most));
    }

    /** @return the target that the arrow points at, or null if none can be seen */
    private View getFirst(List<View> group) {
        for (View view : group) {
            if (canBeSeen(view, getPlace(view)))
                return view;
        }
        return null;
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
        if (!placeAt.isEmpty() && !isTarget(place)) {
            float space = FRAME_SPACE_DP * dp, inside = FRAME_DP * dp / 2;
            frame.set(Math.max(inside, placeAt.left - space), placeAt.top - space, Math.min(getWidth() - inside, placeAt.right + space), placeAt.bottom + space);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(FRAME_DP * dp);
            canvas.drawRoundRect(frame, CORNER_DP * dp, CORNER_DP * dp, paint);
        }
        if (groups.isEmpty()) {
            if (!placeAt.isEmpty())
                drawArrow(canvas, new RectF(placeAt), placeAt.exactCenterX(), 1);
        } else if (!isAnimated) {
            for (List<View> group : larger)
                drawTargets(canvas, group, STILL, 1, 1);
        } else {
            float growth = (float) Math.pow(Math.sin(Math.PI * (time % PULSE_MS) / PULSE_MS), 2), press = 0;
            if (isPressed) {
                long part = time % HOLD_MS;
                press = getStep(part, PRESS_AT_MS, PRESS_MS) - getStep(part, LIFT_AT_MS, PRESS_MS);
                growth = getStep(part, GROW_AT_MS, GROW_MS) - getStep(part, LIFT_AT_MS, SHRINK_MS);
            }
            for (List<View> group : larger)
                drawTargets(canvas, group, growth, groups.size() > 1 ? Math.min(1, 4 * growth) : 1, press);
            postInvalidateOnAnimation();
        }
    }

    /** @return 0 before a movement, 1 after it, and in between how far it is: fast at first */
    private static float getStep(long time, long from, long duration) {
        float left = 1 - Math.max(0, Math.min(1, (time - from) / (float) duration));
        return 1 - left * left;
    }

    private boolean isTarget(View view) {
        for (List<View> group : groups) {
            if (group.contains(view))
                return true;
        }
        return false;
    }

    /**
     * @param growth from 0 for their own size to 1 for the largest
     * @param press from 0 for a finger above the card to 1 for one that holds it, see isPressed
     */
    private void drawTargets(Canvas canvas, List<View> views, float growth, float arrowAlpha, float press) {
        View first = getFirst(views);
        RectF firstAt = null;
        for (View view : views) {
            Rect at = getPlace(view);
            if (!canBeSeen(view, at))
                continue;
            float most = Math.min(MAX_GROWTH, GROW_DP * dp / Math.max(at.width(), at.height())), scale = 1 + growth * most;
            float width = at.width() * scale, height = at.height() * scale;
            // It grows to all sides, and at the edge of the screen less to that side, but always evenly around one point
            float moreLeft = Math.min(at.left, Math.max(at.width() * most / 2, at.right + at.width() * most - getWidth())), moreTop = Math.min(at.top, at.height() * most / 2);
            float left = at.left - growth * moreLeft, top = at.top - growth * moreTop;
            if (view instanceof CardView && growth > 0)
                drawBacking(canvas, (CardView) view, left, top, scale);
            float alpha = getAlphaOnScreen(view);
            alpha += (1 - alpha) * growth;
            if (alpha < 1)
                canvas.saveLayerAlpha(left, top, left + width, top + height, Math.round(255 * alpha), Canvas.ALL_SAVE_FLAG);
            else
                canvas.save();
            canvas.translate(left, top);
            canvas.scale(scale, scale);
            canvas.translate(-view.getScrollX(), -view.getScrollY());
            if (growth > 0 || !(view instanceof CardView)) // the real card isn't hidden
                view.draw(canvas);
            canvas.restore();
            if (isPressed)
                drawFinger(canvas, at, press);
            if (view == first)
                firstAt = new RectF(left, top, left + width, top + height);
        }
        if (firstAt != null)
            drawArrow(canvas, firstAt, getPlace(first).exactCenterX(), arrowAlpha);
    }

    /** @return how opaque the real one is, with all that it is in */
    private float getAlphaOnScreen(View view) {
        Float own = hidden.get(view);
        float alpha = own != null ? own : view.getAlpha();
        for (ViewParent parent = view.getParent(); parent instanceof View; parent = parent.getParent())
            alpha *= ((View) parent).getAlpha();
        return alpha;
    }

    /**
     * A card that can't be bought is drawn paler, and the real one and its neighbours would shine through the larger one.
     * So the table is drawn below it.
     */
    private void drawBacking(Canvas canvas, CardView card, float left, float top, float scale) {
        Drawable table = getRootView().getBackground();
        if (table == null)
            return;
        RectF tile = new RectF(card.getTileBounds());
        tile.inset(dp / 2, dp / 2);
        tile.set(left + tile.left * scale, top + tile.top * scale, left + tile.right * scale, top + tile.bottom * scale);
        backing.rewind();
        backing.addRoundRect(tile, 4 * dp * scale, 4 * dp * scale, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(backing);
        table.draw(canvas);
        canvas.restore();
    }

    /** The place of a finger: a wide ring above the card, and a small one that holds it */
    private void drawFinger(Canvas canvas, Rect at, float press) {
        float radius = FINGER_DP * dp * (1.6f - 0.6f * press);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(40 + 100 * press));
        canvas.drawCircle(at.exactCenterX(), at.exactCenterY(), radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * dp); // a dark edge, for light cards
        paint.setColor(Color.BLACK);
        paint.setAlpha(Math.round(60 + 40 * press));
        canvas.drawCircle(at.exactCenterX(), at.exactCenterY(), radius, paint);
        paint.setStrokeWidth(2 * dp);
        paint.setColor(Color.WHITE);
        paint.setAlpha(Math.round(180 + 70 * press));
        canvas.drawCircle(at.exactCenterX(), at.exactCenterY(), radius, paint);
        paint.setColor(color);
    }

    /**
     * From the box to something above or below it
     * @param x where it points: a target at the edge of the screen grows more to one side, and the arrow stays where it is
     */
    private void drawArrow(Canvas canvas, RectF at, float x, float alpha) {
        float boxTop = box.getTranslationY(), boxBottom = boxTop + box.getHeight(), boxLeft = box.getTranslationX();
        boolean isAbove = at.centerY() < boxTop;
        if (!isAbove && at.centerY() < boxBottom)
            return; // behind the box
        float distance = isAbove ? boxTop - at.bottom : at.top - boxBottom, half = ARROW_DP * dp;
        float corner = (distance < FAR_DP * dp ? CORNER_FROM_DP : LINE_FROM_DP) * dp, from = Math.max(boxLeft + corner, Math.min(x, boxLeft + box.getWidth() - corner));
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
            line.cubicTo(from, middle, x, middle, x, end);
            arrow.rewind();
            arrow.moveTo(x - head * 0.8f, end);
            arrow.lineTo(x + head * 0.8f, end);
            arrow.lineTo(x, tip);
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

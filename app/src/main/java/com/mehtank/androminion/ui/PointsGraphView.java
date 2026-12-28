package com.mehtank.androminion.ui;

import java.util.Arrays;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.core.graphics.ColorUtils;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Fonts;
import com.mehtank.androminion.util.HapticFeedback;
import com.mehtank.androminion.util.HapticFeedback.AlertType;

/**
 * Every player's victory points after each of their turns, as a line in the player's colour, which their box above the
 * graph has, too. Shows when the game turned. The lines grow from the first turn to the last one, once the graph is in
 * sight, and the number of the turn moves along below them. While a finger holds a turn, the lines go back to it and
 * show the points that everyone had then. That turn is a bit to the left of the finger, which would cover it.
 */
public class PointsGraphView extends View implements ViewTreeObserver.OnPreDrawListener {
    /** The graph takes the space that is left, but not less than this, see GameTable.fitScores() */
    static final int LOWEST_DP = 112;
    /** A longer game takes longer to draw, up to a limit */
    private static final long GROW_MS = 1000, GROW_MS_PER_TURN = 90, MAX_GROW_MS = 3500, WAIT_MS = 350;
    /** How long a finger has to rest before it holds a turn: a swipe scrolls the list; and how long the lines take */
    private static final long HOLD_MS = 120, TO_TURN_MS = 180, BACK_MS = 400;
    /** How far the held turn is to the left of the finger, and how much a finger covers on each side */
    private static final int SHIFT_DP = 40, FINGER_DP = 32;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface normalFont, boldFont;
    private final Path path = new Path();
    private final float density;
    private final int mutedColor, accentColor, panelColor;
    private int[][] points = new int[0][];
    /** The most and the fewest points of all players, and the space for them on the left */
    private int max = 1, min = 0;
    private float left;
    /** The number of turns of the longest line, and how far the lines are drawn: 0 is the first turn */
    private int turns = 1;
    private float progress;
    /** Draws the lines, null before it starts and when nothing has to grow */
    private ValueAnimator grow;
    private boolean waiting;
    /** Counts the points in the players' boxes, see setCounter() */
    private ValueAnimator count;
    private Counter counter;
    /** The turn that a finger holds, or -1; and the lines on their way there or back */
    private int held = -1;
    private ValueAnimator toTurn;
    private float downX, downY, lastX;
    private final Runnable startHolding = () -> hold(lastX);

    /** Is told how far the game has gone while the points are counted: 0 is the first turn */
    interface Counter {
        void show(float turn);
    }

    /** Is told which turn a finger holds: 0 is the first turn, -1 none */
    interface Holder {
        void hold(int turn);
    }

    private Holder holder;

    void setHolder(Holder holder) {
        this.holder = holder;
    }

    private void setHeld(int turn) {
        if (held == turn)
            return;
        held = turn;
        if (holder != null)
            holder.hold(turn);
    }

    /** @return whether the lines grow; not after a single turn, nor when the system turns animations off */
    static boolean grows(Context context, int[][] points) {
        return countTurns(points) > 1 && CardView.animationsOn(context);
    }

    private static int countTurns(int[][] points) {
        int turns = 1;
        for (int[] player : points)
            turns = Math.max(turns, player.length);
        return turns;
    }

    /**
     * Counts together with the lines, and goes back to a held turn with them. If the graph isn't in sight at first, the
     * counter doesn't wait for it, so that the players' boxes above it soon have the final points.
     */
    void setCounter(Counter counter) {
        this.counter = counter;
    }

    public PointsGraphView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        mutedColor = CardView.getThemeColor(context, R.attr.tableMutedTextColor);
        accentColor = CardView.getThemeColor(context, R.attr.accentColor);
        panelColor = CardView.getThemeColor(context, R.attr.panelColor);
        normalFont = Fonts.getText(context, false);
        boldFont = Fonts.getText(context, true);
        text.setTypeface(normalFont);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        text.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
    }

    /** @param points the points of each player after each of their turns, in the order of the players' colours */
    public void setPoints(int[][] points) {
        this.points = points;
        turns = countTurns(points);
        for (int[] player : points) {
            for (int p : player) {
                max = Math.max(max, p);
                min = Math.min(min, p);
            }
        }
        left = Math.max(text.measureText(String.valueOf(max)), text.measureText(String.valueOf(min))) + dp(6);
        waiting = grows(getContext(), points);
        progress = waiting ? 0 : turns - 1;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (waiting)
            getViewTreeObserver().addOnPreDrawListener(this);
    }

    /** With many players, the graph is further down in the list: the lines wait until at least half of it is in sight */
    @Override
    public boolean onPreDraw() {
        if (!waiting || !isShown())
            return true;
        if (counter != null && count == null)
            count = play(turn -> counter.show(turn));
        Rect visible = new Rect();
        if (getGlobalVisibleRect(visible) && visible.height() >= getHeight() / 2) {
            stopWaiting();
            grow = play(turn -> {
                progress = turn;
                invalidate();
            });
        }
        return true;
    }

    private void stopWaiting() {
        waiting = false;
        getViewTreeObserver().removeOnPreDrawListener(this);
    }

    /** Goes through the turns, from the first to the last. Two of them that start together stay together. */
    private ValueAnimator play(Counter show) {
        ValueAnimator animator = animate(0, turns - 1, Math.min(MAX_GROW_MS, GROW_MS + turns * GROW_MS_PER_TURN),
                new AccelerateDecelerateInterpolator(), show);
        animator.setStartDelay(WAIT_MS);
        animator.start();
        return animator;
    }

    private static ValueAnimator animate(float from, float to, long duration, TimeInterpolator interpolator, Counter show) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(duration);
        animator.setInterpolator(interpolator);
        animator.addUpdateListener(a -> show.show((float) a.getAnimatedValue()));
        return animator;
    }

    private void stopAnimators() {
        for (ValueAnimator animator : new ValueAnimator[] { grow, count, toTurn }) {
            if (animator != null)
                animator.cancel();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopWaiting();
        removeCallbacks(startHolding);
        stopAnimators();
        setHeld(-1);
        show(turns - 1); // if it is ever shown again, it is complete
        super.onDetachedFromWindow();
    }

    /** The lines and the players' boxes show the points at this turn, or on the way from one turn to the next */
    private void show(float turn) {
        progress = turn;
        if (counter != null)
            counter.show(turn);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (turns <= 1)
            return false;
        lastX = event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX;
                downY = event.getY();
                postDelayed(startHolding, HOLD_MS);
                break;
            case MotionEvent.ACTION_MOVE:
                // Sideways it can't be a scroll, so there is no need to wait
                float across = Math.abs(lastX - downX);
                boolean sideways = across > ViewConfiguration.get(getContext()).getScaledTouchSlop() && across > Math.abs(event.getY() - downY);
                if (held >= 0 || sideways)
                    hold(lastX);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(startHolding);
                if (held >= 0) {
                    setHeld(-1);
                    go(turns - 1, BACK_MS);
                }
                break;
            default:
                break;
        }
        return true;
    }

    /** The lines go back, or on, to the turn to the left of a finger at this place */
    private void hold(float x) {
        int turn = Math.round((getHeldPlace(x) - left) / (getRightEdge() - left) * (turns - 1));
        turn = Math.max(0, Math.min(turns - 1, turn));
        if (turn == held) {
            invalidate(); // the numbers make way for the finger, see drawPoints()
            return;
        }
        if (held < 0) {
            removeCallbacks(startHolding);
            getParent().requestDisallowInterceptTouchEvent(true); // from now on nothing scrolls
            stopWaiting();
        }
        setHeld(turn);
        HapticFeedback.vibrate(getContext(), AlertType.CLICK);
        go(turn, TO_TURN_MS);
    }

    /**
     * @return the place that a finger points at: SHIFT_DP to the left of it. In the last part of the graph it catches up
     *         with the finger, so that the last turns can be reached, too.
     */
    private float getHeldPlace(float x) {
        float shift = dp(SHIFT_DP), last = Math.min(3 * shift, getRightEdge() - left), fromRight = Math.max(0, getRightEdge() - x);
        return x - shift * Math.min(1, fromRight / last);
    }

    private void go(int turn, long duration) {
        stopAnimators();
        if (!CardView.animationsOn(getContext())) {
            show(turn);
            return;
        }
        toTurn = animate(progress, turn, duration, new DecelerateInterpolator(), this::show);
        toTurn.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(dp(LOWEST_DP), heightMeasureSpec));
    }

    private int lineHeight() {
        return Math.round(text.getTextSize() * 1.6f);
    }

    private float getRightEdge() {
        return getWidth() - dp(6);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float right = getRightEdge();
        float top = dp(8);
        float bottom = getHeight() - lineHeight() - dp(2);

        // The lines for the highest points and for 0
        grid.setStrokeWidth(density);
        grid.setColor(CardView.getThemeColor(getContext(), R.attr.tileBorderColor));
        text.setColor(mutedColor);
        canvas.drawLine(left, top, right, top, grid);
        float zero = y(0, top, bottom);
        canvas.drawLine(left, zero, right, zero, grid);
        if (min < 0)
            canvas.drawLine(left, bottom, right, bottom, grid);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.valueOf(max), left - dp(4), top + text.getTextSize() / 3, text);
        canvas.drawText("0", left - dp(4), zero + text.getTextSize() / 3, text);
        if (min < 0)
            canvas.drawText(String.valueOf(min), left - dp(4), bottom + text.getTextSize() / 3, text);
        if (held >= 0) {
            grid.setColor(accentColor);
            canvas.drawLine(x(held, right), top, x(held, right), bottom, grid);
        }
        drawTurn(canvas, right, bottom + lineHeight());

        float[] ends = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            if (points[i].length == 0)
                continue;
            line.setColor(GameTable.getPlayerColor(getResources(), i));
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(2.5f * density);
            path.reset();
            // Up to the last whole turn, then a part of the way to the next one; a player with fewer turns stops there
            float end = Math.min(progress, points[i].length - 1);
            int whole = (int) end;
            for (int turn = 0; turn <= whole; turn++) {
                float x = x(turn, right), y = y(points[i][turn], top, bottom);
                if (turn == 0)
                    path.moveTo(x, y);
                else
                    path.lineTo(x, y);
            }
            float endPoints = points[i][whole];
            if (end > whole)
                endPoints += (points[i][whole + 1] - points[i][whole]) * (end - whole);
            float endX = x(end, right);
            ends[i] = y(endPoints, top, bottom);
            if (end > whole)
                path.lineTo(endX, ends[i]);
            canvas.drawPath(path, line);
            line.setStyle(Paint.Style.FILL);
            canvas.drawCircle(endX, ends[i], 3.5f * density, line);
        }
        if (held >= 0)
            drawPoints(canvas, right, top, bottom, ends);
    }

    /** The turn that the lines have reached, below their ends; the 1 at the start shows when there is space for it */
    private void drawTurn(Canvas canvas, float right, float baseline) {
        int reached = (held >= 0 ? held : (int) progress) + 1;
        String label = held >= 0 ? getContext().getString(R.string.continue_turn, String.valueOf(reached))
                : getResources().getQuantityString(R.plurals.final_turns, reached, reached);
        if (held >= 0) {
            text.setColor(accentColor);
            text.setTypeface(boldFont);
        }
        float width = text.measureText(label);
        float labelLeft = Math.max(left, Math.min(right - width, x(held >= 0 ? held : progress, right) - width / 2));
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(label, labelLeft, baseline, text);
        text.setColor(mutedColor);
        text.setTypeface(normalFont);
        if (labelLeft > left + text.measureText("1") + dp(8))
            canvas.drawText("1", left, baseline, text);
    }

    /**
     * Everyone's points at the held turn, to the left of the ends of the lines, where the finger doesn't cover them. At
     * the first turns, there is only space to the right of it. They move apart where they would lie on each other.
     */
    private void drawPoints(Canvas canvas, float right, float top, float bottom, float[] ends) {
        Integer[] order = new Integer[points.length];
        for (int i = 0; i < order.length; i++)
            order[i] = i;
        Arrays.sort(order, (a, b) -> Float.compare(ends[a], ends[b]));
        float size = text.getTextSize();
        text.setTextSize(size * 1.15f);
        text.setTypeface(boldFont);
        float widest = Math.max(text.measureText(String.valueOf(max)), text.measureText(String.valueOf(min)));
        float step = Math.min(text.getTextSize() * 1.3f, (bottom - top) / Math.max(1, order.length - 1));
        float[] places = new float[order.length];
        for (int i = 0; i < order.length; i++)
            places[i] = i == 0 ? Math.max(top, ends[order[0]]) : Math.max(ends[order[i]], places[i - 1] + step);
        for (int i = order.length - 1; i >= 0; i--)
            places[i] = Math.min(places[i], i == order.length - 1 ? bottom : places[i + 1] - step);

        float before = Math.min(x(held, right) - dp(10), lastX - dp(FINGER_DP));
        boolean after = before - widest < left;
        float edge = after ? Math.max(x(held, right) + dp(10), lastX + dp(FINGER_DP)) : before;
        text.setTextAlign(after ? Paint.Align.LEFT : Paint.Align.RIGHT);
        line.setStyle(Paint.Style.FILL);
        line.setColor(ColorUtils.setAlphaComponent(panelColor, 0xD0));
        for (int i = 0; i < order.length; i++) {
            int[] player = points[order[i]];
            if (player.length == 0)
                continue;
            String number = String.valueOf(player[Math.min(held, player.length - 1)]);
            float width = text.measureText(number), from = after ? edge : edge - width, half = text.getTextSize() * 0.62f;
            canvas.drawRoundRect(from - dp(4), places[i] - half, from + width + dp(4), places[i] + half, dp(4), dp(4), line);
            text.setColor(PlayerNames.getReadable(GameTable.getPlayerColor(getResources(), order[i]), panelColor));
            canvas.drawText(number, edge, places[i] + text.getTextSize() / 3, text);
        }
        text.setTextSize(size);
        text.setTypeface(normalFont);
    }

    private float x(float turn, float right) {
        return turns <= 1 ? left : left + (right - left) * turn / (turns - 1);
    }

    private float y(float points, float top, float bottom) {
        return bottom - (bottom - top) * (points - min) / (max - min);
    }

    private int dp(int dp) {
        return Math.round(dp * density);
    }
}

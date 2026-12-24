package com.mehtank.androminion.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;

import com.mehtank.androminion.R;

/**
 * Every player's victory points after each of their turns, as a line in the player's colour, with the names below.
 * Shows when the game turned. The lines grow from the first turn to the last one, once the graph is in sight, and the
 * number of the turn moves along below them.
 */
public class PointsGraphView extends View implements ViewTreeObserver.OnPreDrawListener {
    private static final int GRAPH_DP = 140;
    /** A longer game takes longer to draw, up to a limit */
    private static final long GROW_MS = 1000, GROW_MS_PER_TURN = 90, MAX_GROW_MS = 3500, WAIT_MS = 350;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;
    private int[][] points = new int[0][];
    private String[] names = new String[0];
    private int legendLines = 1;
    /** The number of turns of the longest line, and how far the lines are drawn: 0 is the first turn */
    private int turns = 1;
    private float progress;
    /** Draws the lines, null before it starts and when nothing has to grow */
    private ValueAnimator grow;
    private boolean waiting;
    /** Counts the points in the players' boxes, see setCounter() */
    private ValueAnimator count;
    private Counter counter;

    /** Is told how far the game has gone while the points are counted: 0 is the first turn */
    interface Counter {
        void show(float turn);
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
     * Counts together with the lines. If the graph isn't in sight at first, the counter doesn't wait for it, so that
     * the players' boxes above it soon have the final points.
     */
    void setCounter(Counter counter) {
        this.counter = counter;
    }

    public PointsGraphView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * density);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        grid.setStrokeWidth(density);
        grid.setColor(CardView.getThemeColor(context, R.attr.tileBorderColor));
        text.setColor(CardView.getThemeColor(context, R.attr.tableMutedTextColor));
        text.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
    }

    /**
     * @param points the points of each player after each of their turns
     * @param names the players in the same order, which is also the order of their colours
     */
    public void setPoints(int[][] points, String[] names) {
        this.points = points;
        this.names = names;
        turns = countTurns(points);
        waiting = grows(getContext(), points);
        progress = waiting ? 0 : turns - 1;
        requestLayout();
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
        if (getGlobalVisibleRect(visible) && visible.height() >= dp(GRAPH_DP) / 2) {
            waiting = false;
            getViewTreeObserver().removeOnPreDrawListener(this);
            grow = play(turn -> {
                progress = turn;
                invalidate();
            });
        }
        return true;
    }

    /** Goes through the turns, from the first to the last. Two of them that start together stay together. */
    private ValueAnimator play(Counter show) {
        ValueAnimator animator = ValueAnimator.ofFloat(0, turns - 1);
        animator.setStartDelay(WAIT_MS);
        animator.setDuration(Math.min(MAX_GROW_MS, GROW_MS + turns * GROW_MS_PER_TURN));
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addUpdateListener(a -> show.show((float) a.getAnimatedValue()));
        animator.start();
        return animator;
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(this);
        if (grow != null)
            grow.cancel();
        if (count != null)
            count.cancel();
        if (counter != null)
            counter.show(turns - 1);
        waiting = false;
        progress = turns - 1; // if it is ever shown again, it is complete
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        legendLines = layoutLegend(width, null);
        int height = dp(GRAPH_DP) + legendLines * lineHeight() + dp(6);
        setMeasuredDimension(width, height);
    }

    private int lineHeight() {
        return Math.round(text.getTextSize() * 1.6f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int max = 1, min = 0;
        for (int[] player : points) {
            for (int p : player) {
                max = Math.max(max, p);
                min = Math.min(min, p);
            }
        }
        String maxLabel = String.valueOf(max);
        float left = text.measureText(maxLabel.length() > String.valueOf(min).length() ? maxLabel : String.valueOf(min)) + dp(6);
        float right = getWidth() - dp(6);
        float top = dp(8);
        float bottom = dp(GRAPH_DP) - lineHeight();

        // The lines for the highest points and for 0
        canvas.drawLine(left, top, right, top, grid);
        float zero = y(0, min, max, top, bottom);
        canvas.drawLine(left, zero, right, zero, grid);
        if (min < 0)
            canvas.drawLine(left, bottom, right, bottom, grid);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(maxLabel, left - dp(4), top + text.getTextSize() / 3, text);
        canvas.drawText("0", left - dp(4), zero + text.getTextSize() / 3, text);
        if (min < 0)
            canvas.drawText(String.valueOf(min), left - dp(4), bottom + text.getTextSize() / 3, text);
        float labels = bottom + lineHeight();
        // The turn that the lines have reached, below their ends; the 1 at the start shows when there is space for it
        int reached = (int) progress + 1;
        String label = getResources().getQuantityString(R.plurals.final_turns, reached, reached);
        float width = text.measureText(label);
        float labelLeft = Math.max(left, Math.min(right - width, x(progress, turns, left, right) - width / 2));
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(label, labelLeft, labels, text);
        if (labelLeft > left + text.measureText("1") + dp(8))
            canvas.drawText("1", left, labels, text);

        for (int i = 0; i < points.length; i++) {
            if (points[i].length == 0)
                continue;
            line.setColor(GameTable.getPlayerColor(getResources(), i));
            path.reset();
            // Up to the last whole turn, then a part of the way to the next one; a player with fewer turns stops there
            float end = Math.min(progress, points[i].length - 1);
            int whole = (int) end;
            for (int turn = 0; turn <= whole; turn++) {
                float x = x(turn, turns, left, right), y = y(points[i][turn], min, max, top, bottom);
                if (turn == 0)
                    path.moveTo(x, y);
                else
                    path.lineTo(x, y);
            }
            float endPoints = points[i][whole];
            if (end > whole)
                endPoints += (points[i][whole + 1] - points[i][whole]) * (end - whole);
            float endX = x(end, turns, left, right), endY = y(endPoints, min, max, top, bottom);
            if (end > whole)
                path.lineTo(endX, endY);
            canvas.drawPath(path, line);
            line.setStyle(Paint.Style.FILL);
            canvas.drawCircle(endX, endY, 3.5f * density, line);
            line.setStyle(Paint.Style.STROKE);
        }

        canvas.save();
        canvas.translate(0, dp(GRAPH_DP));
        layoutLegend(getWidth(), canvas);
        canvas.restore();
    }

    private static float x(float turn, int turns, float left, float right) {
        return turns <= 1 ? left : left + (right - left) * turn / (turns - 1);
    }

    private static float y(float points, int min, int max, float top, float bottom) {
        return bottom - (bottom - top) * (points - min) / (max - min);
    }

    /**
     * A dot in each player's colour and the name, as many in a line as fit.
     * @param canvas null to only count the lines
     * @return the number of lines
     */
    private int layoutLegend(int width, Canvas canvas) {
        float x = dp(6), y = text.getTextSize();
        int lines = 1;
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < names.length; i++) {
            float item = dp(14) + text.measureText(names[i]) + dp(16);
            if (x > dp(6) && x + item > width) {
                x = dp(6);
                y += lineHeight();
                lines++;
            }
            if (canvas != null) {
                line.setColor(GameTable.getPlayerColor(getResources(), i));
                line.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x + dp(4), y - text.getTextSize() / 3, 4.5f * density, line);
                line.setStyle(Paint.Style.STROKE);
                canvas.drawText(names[i], x + dp(14), y, text);
            }
            x += item;
        }
        return lines;
    }

    private int dp(int dp) {
        return Math.round(dp * density);
    }
}

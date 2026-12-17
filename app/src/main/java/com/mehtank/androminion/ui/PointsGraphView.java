package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.mehtank.androminion.R;

/**
 * Every player's victory points after each of their turns, as a line in the player's colour, with the names below.
 * Shows when the game turned.
 */
public class PointsGraphView extends View {
    private static final int GRAPH_DP = 140;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;
    private int[][] points = new int[0][];
    private String[] names = new String[0];
    private int legendLines = 1;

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
        requestLayout();
        invalidate();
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
        int turns = 1, max = 1, min = 0;
        for (int[] player : points) {
            turns = Math.max(turns, player.length);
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

        // The lines for the highest points and for 0, and the numbers of the first and the last turn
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
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("1", left, labels, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(getResources().getQuantityString(R.plurals.final_turns, turns, turns), right, labels, text);

        for (int i = 0; i < points.length; i++) {
            if (points[i].length == 0)
                continue;
            line.setColor(GameTable.getPlayerColor(getResources(), i));
            path.reset();
            for (int turn = 0; turn < points[i].length; turn++) {
                float x = x(turn, turns, left, right), y = y(points[i][turn], min, max, top, bottom);
                if (turn == 0)
                    path.moveTo(x, y);
                else
                    path.lineTo(x, y);
            }
            canvas.drawPath(path, line);
            line.setStyle(Paint.Style.FILL);
            int last = points[i].length - 1;
            canvas.drawCircle(x(last, turns, left, right), y(points[i][last], min, max, top, bottom), 3.5f * density, line);
            line.setStyle(Paint.Style.STROKE);
        }

        canvas.save();
        canvas.translate(0, dp(GRAPH_DP));
        layoutLegend(getWidth(), canvas);
        canvas.restore();
    }

    private static float x(int turn, int turns, float left, float right) {
        return turns <= 1 ? left : left + (right - left) * turn / (turns - 1);
    }

    private static float y(int points, int min, int max, float top, float bottom) {
        return bottom - (bottom - top) * (points - min) / (float) (max - min);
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

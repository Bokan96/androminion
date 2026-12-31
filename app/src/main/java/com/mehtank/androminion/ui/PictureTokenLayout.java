package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;

/**
 * What lies on the picture of a pile: the cost, the number of cards and so on, and in front of them the token of Trade
 * Route or what a basic card is worth. That is in the middle, as large as it can be there without covering the cost or
 * the number.
 */
public class PictureTokenLayout extends FrameLayout {
    /** On a low or a narrow tile they aren't smaller than this, even if they then cover a part of the others */
    private static final float SMALLEST_TOKEN = 0.83f, SMALLEST_VALUE = 0.6f;
    private static final float GAP_DP = 1.5f;

    public PictureTokenLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        View token = findViewById(R.id.tradeRouteInMiddle), value = findViewById(R.id.valueInMiddle);
        if (token.getVisibility() != GONE)
            findPlace(token, SMALLEST_TOKEN, false);
        if (value != null && value.getVisibility() != GONE)
            findPlace(value, SMALLEST_VALUE, true);
    }

    /** @param asInRow whether it is at the same place with a number of one or two digits, so that a row looks even */
    private void findPlace(View view, float smallestPart, boolean asInRow) {
        Rect cost = getPlace(R.id.cost), debt = getPlace(R.id.debtCost), count = getPlace(R.id.countLeft), order = getPlace(R.id.checked);
        if (asInRow && !count.isEmpty()) {
            TextView number = findViewById(R.id.countLeft);
            count.left = Math.min(count.left, count.right - number.getPaddingLeft() - number.getPaddingRight() - Math.round(number.getPaint().measureText("00")));
        }
        Rect[] round = { cost, debt, order }, boxes = { count, getPlace(R.id.tokens), getPlace(R.id.embargos), getPlace(R.id.pileDebtTokens), getPlace(R.id.pileVpTokens) };
        int coinsEnd = Math.max(cost.right, debt.right), countStart = Math.min(count.isEmpty() ? getWidth() : count.left, order.isEmpty() ? getWidth() : order.left);
        // Its height decides: the shield for the points is higher than wide
        float ratio = (float) view.getMeasuredWidth() / view.getMeasuredHeight();
        int largest = Math.min(view.getMeasuredHeight(), getHeight()), smallest = Math.min(largest, Math.round(view.getMeasuredHeight() * smallestPart));
        for (int height = largest; height >= smallest; height--) {
            int width = Math.round(height * ratio);
            // In the middle of the tile, or else between the cost and the number, which can be longer than the cost
            for (int x : new int[] { getWidth() / 2, (coinsEnd + countStart) / 2 }) {
                for (int y = getHeight() / 2; y >= height / 2; y--) {
                    if (isFree(x, y, width, height, round, true) && isFree(x, y, width, height, boxes, false)) {
                        place(view, x, y, width, height);
                        return;
                    }
                }
            }
        }
        place(view, (coinsEnd + countStart) / 2, smallest / 2, Math.round(smallest * ratio), smallest);
    }

    private static void place(View view, int x, int y, int width, int height) {
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        view.layout(x - width / 2, y - height / 2, x - width / 2 + width, y - height / 2 + height);
    }

    /** @return whether something round, or longer with round ends, doesn't touch the others, which are the same or boxes */
    private boolean isFree(int x, int y, int width, int height, Rect[] others, boolean areRound) {
        int half = Math.max(0, (height - width) / 2);
        for (Rect other : others) {
            if (other.isEmpty())
                continue;
            int radius = areRound ? Math.min(other.width(), other.height()) / 2 : 0;
            // The distance to the nearest point of a box, or of the line between the ends of a longer coin
            double dx = x - Math.max(other.left + radius, Math.min(x, other.right - radius));
            double dy = Math.max(0, Math.max(other.top + radius - (y + half), y - half - (other.bottom - radius)));
            if (Math.hypot(dx, dy) < width / 2f + radius + GAP_DP * getResources().getDisplayMetrics().density)
                return false;
        }
        return true;
    }

    /** @return where a part of the tile is, or empty if it isn't shown */
    private Rect getPlace(int id) {
        View view = findViewById(id);
        Rect at = new Rect();
        if (view.getVisibility() != VISIBLE)
            return at;
        view.getDrawingRect(at);
        offsetDescendantRectToMyCoords(view, at);
        return at;
    }
}

package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import com.mehtank.androminion.R;

/**
 * What lies on the picture of a pile: the cost, the number of cards and so on, and in front of them the token of Trade
 * Route. That is in the middle, as large as it can be there without covering the cost or the number.
 */
public class PictureTokenLayout extends FrameLayout {
    /** On a low tile it isn't smaller than this, even if it then covers a part of the others */
    private static final float SMALLEST = 0.83f;
    private static final float GAP_DP = 1.5f;

    public PictureTokenLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        View token = findViewById(R.id.tradeRouteInMiddle);
        if (token.getVisibility() == GONE)
            return;
        Rect cost = getPlace(R.id.cost), debt = getPlace(R.id.debtCost), count = getPlace(R.id.countLeft), order = getPlace(R.id.checked);
        Rect[] round = { cost, debt, order }, boxes = { count, getPlace(R.id.tokens), getPlace(R.id.embargos), getPlace(R.id.pileDebtTokens), getPlace(R.id.pileVpTokens) };
        int coinsEnd = Math.max(cost.right, debt.right), countStart = Math.min(count.isEmpty() ? getWidth() : count.left, order.isEmpty() ? getWidth() : order.left);
        int largest = Math.min(token.getMeasuredWidth(), getHeight()), smallest = Math.min(largest, Math.round(token.getMeasuredWidth() * SMALLEST));
        for (int size = largest; size >= smallest; size--) {
            // In the middle of the tile, or else between the cost and the number, which can be longer than the cost
            for (int x : new int[] { getWidth() / 2, (coinsEnd + countStart) / 2 }) {
                for (int y = getHeight() / 2; y >= size / 2; y--) {
                    if (isFree(x, y, size, round, true) && isFree(x, y, size, boxes, false)) {
                        place(token, x, y, size);
                        return;
                    }
                }
            }
        }
        place(token, (coinsEnd + countStart) / 2, smallest / 2, smallest);
    }

    private static void place(View token, int x, int y, int size) {
        int exactly = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        token.measure(exactly, exactly);
        token.layout(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size);
    }

    /** @return whether the round token doesn't touch the others, which are round as well or boxes */
    private boolean isFree(int x, int y, int size, Rect[] others, boolean areRound) {
        for (Rect other : others) {
            if (other.isEmpty())
                continue;
            int radius = areRound ? Math.min(other.width(), other.height()) / 2 : 0;
            // The distance to the nearest point of a box, or of the line between the ends of a longer coin
            double dx = x - Math.max(other.left + radius, Math.min(x, other.right - radius)), dy = y - Math.max(other.top + radius, Math.min(y, other.bottom - radius));
            if (Math.hypot(dx, dy) < size / 2f + radius + GAP_DP * getResources().getDisplayMetrics().density)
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

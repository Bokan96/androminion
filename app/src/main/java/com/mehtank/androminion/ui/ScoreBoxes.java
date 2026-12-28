package com.mehtank.androminion.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * The players' boxes on the game-over screen, the best player first: below each other, or in two columns when there
 * isn't enough space, see GameTable.fitCards(). An open box always has a row of its own.
 */
class ScoreBoxes extends ViewGroup {
    private static final int GAP_DP = 5;

    private final int gap;
    private boolean twoColumns;

    ScoreBoxes(Context context) {
        super(context);
        gap = Math.round(GAP_DP * getResources().getDisplayMetrics().density);
    }

    void setTwoColumns(boolean twoColumns) {
        if (this.twoColumns == twoColumns)
            return;
        this.twoColumns = twoColumns;
        requestLayout();
    }

    FinalView getBox(int position) {
        return (FinalView) getChildAt(position);
    }

    /** @return the height if all boxes were closed, after they have been measured */
    int getClosedHeight() {
        if (getChildCount() == 0)
            return 0;
        int rows = twoColumns ? (getChildCount() + 1) / 2 : getChildCount();
        return rows * (getBox(0).getClosedHeight() + gap) - gap;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, arrange(width, false));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        arrange(r - l, true);
    }

    /** @return the height of all rows, whose boxes are measured, or put into their places */
    private int arrange(int width, boolean layout) {
        int y = 0;
        for (int i = 0; i < getChildCount(); i++) {
            FinalView box = getBox(i), second = i + 1 < getChildCount() ? getBox(i + 1) : null;
            boolean pair = twoColumns && second != null && !box.isOpen() && !second.isOpen();
            int boxWidth = pair ? (width - gap) / 2 : width;
            int height = place(box, 0, y, boxWidth, layout);
            if (pair) {
                height = Math.max(height, place(second, width - boxWidth, y, boxWidth, layout));
                i++;
            }
            y += height + gap;
        }
        return Math.max(0, y - gap);
    }

    private static int place(View box, int x, int y, int width, boolean layout) {
        if (layout)
            box.layout(x, y, x + width, y + box.getMeasuredHeight());
        else
            box.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return box.getMeasuredHeight();
    }
}

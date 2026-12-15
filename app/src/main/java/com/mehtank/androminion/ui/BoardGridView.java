package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.GridView;

import com.mehtank.androminion.R;

/**
 * A grid of cards that is as high as its cards need. A plain GridView can't do that inside a ScrollView.
 * With maxRows set, it stops growing at that number of rows and scrolls instead.
 */
public class BoardGridView extends GridView {
    private final int minRows;
    private final int maxRows;
    /** The integer resource with the number of columns for this screen width, or 0 if the number is fixed. */
    private int columnsId;

    public BoardGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.BoardGridView);
        minRows = a.getInt(R.styleable.BoardGridView_minRows, 0);
        maxRows = a.getInt(R.styleable.BoardGridView_maxRows, 0);
        a.recycle();
        setVerticalScrollBarEnabled(maxRows > 0);

        a = context.obtainStyledAttributes(attrs, new int[] { android.R.attr.numColumns });
        columnsId = a.getResourceId(0, 0);
        a.recycle();
    }

    /** @param columnsId the integer resource with the number of columns */
    public void setColumns(int columnsId) {
        this.columnsId = columnsId;
        setNumColumns(getResources().getInteger(columnsId));
    }

    /** The game isn't restarted when a tablet is rotated or a foldable is opened, so update the tiles here. */
    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (columnsId != 0) {
            setNumColumns(getResources().getInteger(columnsId));
        }
        setAdapter(getAdapter()); // creates the tiles again, in case the size of text and dp has changed
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = maxRows > 0 ? getHeightOfRows(maxRows) : Integer.MAX_VALUE >> 2;
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
        if (getMeasuredHeight() < getHeightOfRows(minRows)) {
            setMeasuredDimension(getMeasuredWidth(), getHeightOfRows(minRows));
        }
    }

    private int getHeightOfRows(int rows) {
        return rows == 0 ? 0 : rows * CardView.getTileHeight(getResources(), CardView.HEIGHT_NORMAL) + (rows - 1) * getVerticalSpacing();
    }
}

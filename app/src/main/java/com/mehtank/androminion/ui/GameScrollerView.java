package com.mehtank.androminion.ui;

import java.util.ArrayList;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;

/**
 * Display of game log
 *
 */
public class GameScrollerView extends HorizontalScrollView {
    private static final String TAG = "GameScrollerView";

    private Context top;
    private LinearLayout gameEventsRow;
    private ScrollView latestTurnSV;
    private TextView latestTurn;
    /** The turns of a game that is being restored, see addOldEvent() */
    private final ArrayList<StringBuilder> oldTurns = new ArrayList<StringBuilder>();


    public GameScrollerView(Context context) {
        this(context, null);
    }

    public GameScrollerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.top = context;

        gameEventsRow = new LinearLayout(top);
        gameEventsRow.setOrientation(LinearLayout.HORIZONTAL);

        addView(gameEventsRow);
    }

    public void clear() {
        gameEventsRow.removeAllViews();
    }

    /**
     * Adds an entry from before the game was interrupted. It isn't shown until showOldEvents() is called. Thousands of
     * them can arrive at once, and Android waits for the next frame whenever a view changes.
     */
    public void addOldEvent(String s, boolean newTurn, int turnCount, boolean isFleetRound) {
        if (newTurn || oldTurns.isEmpty())
            oldTurns.add(new StringBuilder(newTurn ? getTurnText(s, turnCount, isFleetRound) : s));
        else
            oldTurns.get(oldTurns.size() - 1).append('\n').append(s);
    }

    public void showOldEvents() {
        for (StringBuilder turn : oldTurns)
            addTurn(turn.toString());
        oldTurns.clear();
    }

    /** Scrolls to the newest entry. Only works while the log is visible. */
    public void showLatest() {
        post(new Runnable() {
            @Override public void run() {
                fullScroll(FOCUS_RIGHT);
                if (latestTurnSV != null)
                    latestTurnSV.fullScroll(FOCUS_DOWN);
            }
        });
    }

    private String getTurnText(String s, int turnCount, boolean isFleetRound) {
        return s + (turnCount > 0 ? (top.getString(R.string.turn_header) + turnCount) : "")
                + (isFleetRound ? top.getString(R.string.turn_header_fleet) : "");
    }

    private void addTurn(String text) {
        latestTurnSV = (ScrollView) LayoutInflater.from(top).inflate(R.layout.view_gamescrollercolumn, gameEventsRow, false);

        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.FILL_PARENT);
        layoutParams.setMargins((int) getResources().getDimension(R.dimen.margin_gamelog),
                                (int) getResources().getDimension(R.dimen.margin_gamelog),
                                (int) getResources().getDimension(R.dimen.margin_gamelog),
                                (int) getResources().getDimension(R.dimen.margin_gamelog));
        gameEventsRow.addView(latestTurnSV, layoutParams);

        latestTurn = (TextView) latestTurnSV.findViewById(R.id.latestTurn);
        latestTurn.setText(text);

        latestTurn.setPadding(0, 0, (int) getResources().getDimension(R.dimen.margin_gamelog), 0);

    }

    public void setGameEvent(String s, boolean b, int turnCount, boolean isFleetRound) {
        if (b)
            addTurn(getTurnText(s, turnCount, isFleetRound));
        else
            latestTurn.setText(latestTurn.getText() + "\n" + s);

        latestTurnSV.fullScroll(FOCUS_DOWN);
        fullScroll(FOCUS_RIGHT);

    }
}

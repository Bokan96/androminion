package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Achievements;

/**
 * Shows how many games each player has won, with one panel per player: first the people, then the computer players.
 */
public class WinLossView extends LinearLayout {
    private static final int MAX_PLAYERS = 6;

    private final Achievements achievements;

    public WinLossView(Context context) {
        this(context, null);
    }

    public WinLossView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        achievements = new Achievements(context);

        List<String> people = new ArrayList<String>(), computers = new ArrayList<String>();
        for (String player : achievements.getAllPlayers())
            (Achievements.isHumanPlayer(player) ? people : computers).add(player);

        for (String player : people)
            addPlayer(player);
        if (!computers.isEmpty())
            addText(R.string.win_loss_ai);
        for (String player : computers)
            addPlayer(player);
        if (people.isEmpty() && computers.isEmpty())
            addText(R.string.win_loss_empty);
    }

    private void addText(int text) {
        TextView view = (TextView) LayoutInflater.from(getContext()).inflate(R.layout.view_statistics_heading, this, false);
        view.setText(text);
        addView(view);
    }

    private void addPlayer(String player) {
        View panel = LayoutInflater.from(getContext()).inflate(R.layout.view_winloss, this, false);
        int wins = achievements.getTotalWins(player), games = wins + achievements.getTotalLosses(player);
        int streak = achievements.getWinStreak(player);
        setText(panel, R.id.name, player);
        setText(panel, R.id.percent, getPercent(wins, games) + " %");
        setText(panel, R.id.games, getContext().getString(R.string.win_loss_games, wins, games)
                + (streak > 1 ? " \u00b7 " + getContext().getString(R.string.win_loss_streak, streak) : ""));
        ((ProgressBar) panel.findViewById(R.id.bar)).setProgress(getPercent(wins, games));

        ViewGroup details = (ViewGroup) panel.findViewById(R.id.details);
        for (int players = 2; players <= MAX_PLAYERS; players++) {
            wins = achievements.getPlayerWins(player, players);
            games = wins + achievements.getPlayerLosses(player, players);
            if (games == 0)
                continue;
            View row = LayoutInflater.from(getContext()).inflate(R.layout.view_final_points, details, false);
            setText(row, R.id.source, getContext().getString(R.string.win_loss_players, players));
            setText(row, R.id.count, getContext().getString(R.string.win_loss_games, wins, games));
            details.addView(row);
        }
        addView(panel);
    }

    private static int getPercent(int wins, int games) {
        return games == 0 ? 0 : Math.round(100f * wins / games);
    }

    private static void setText(View parent, int id, String text) {
        ((TextView) parent.findViewById(id)).setText(text);
    }
}

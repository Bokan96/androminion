package com.mehtank.androminion.fragments;

import java.util.List;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.StatisticsActivity;
import com.mehtank.androminion.ui.HistoryList;
import com.mehtank.androminion.util.Fonts;
import com.mehtank.androminion.util.GameHistory;

/**
 * The games that were finished on this device, the newest first, see HistoryList.
 */
public class HistoryFragment extends Fragment {
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View page = inflater.inflate(R.layout.fragment_history, container, false);
        List<GameHistory.Game> games = GameHistory.load(requireContext());
        TextView empty = page.findViewById(R.id.empty);
        empty.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setTypeface(Fonts.getText(requireContext(), true)); // a sentence, not a heading
        RecyclerView list = page.findViewById(R.id.games);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new HistoryList(games, game -> ((StatisticsActivity) requireActivity()).playAgain(game)));
        return page;
    }
}

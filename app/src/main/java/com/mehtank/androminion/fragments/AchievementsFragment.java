package com.mehtank.androminion.fragments;

import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Achievements;

public class AchievementsFragment extends Fragment {
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		View page = inflater.inflate(R.layout.fragment_achievements, container, false);
		ViewGroup list = (ViewGroup) page.findViewById(R.id.achievements);
		Achievements achievements = new Achievements(requireContext());
		int count = 0;
		for (int i = 0; i < Achievements.KEYS.length; i++) {
			boolean done = achievements.hasAchieved(i);
			count += done ? 1 : 0;
			View row = inflater.inflate(R.layout.view_achievement, list, false);
			TextView tick = (TextView) row.findViewById(R.id.done);
			tick.setText(done ? "\u2713" : "");
			tick.setBackgroundResource(done ? R.drawable.tick : R.drawable.tick_empty);
			TextView text = (TextView) row.findViewById(R.id.text);
			text.setText(achievements.text[i]);
			TypedValue color = new TypedValue();
			requireContext().getTheme().resolveAttribute(done ? R.attr.tableTextColor : R.attr.tableMutedTextColor, color, true);
			text.setTextColor(color.data);
			list.addView(row);
		}
		((TextView) page.findViewById(R.id.achievementsCount)).setText(getString(R.string.achievements_count, count, Achievements.KEYS.length));
		return page;
	}
}

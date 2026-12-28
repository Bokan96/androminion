package com.mehtank.androminion.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.Achievements;
import com.mehtank.androminion.util.Achievements.Achievement;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.Fonts;
import com.vdom.core.Expansion;

/**
 * What the player has achieved, with a heading for each expansion. The button above the list adds what is still to be
 * achieved, in grey, and takes it away again.
 */
public class AchievementsFragment extends Fragment {
	private static final int ICON_DP = 18;

	private Achievements achievements;
	private ViewGroup list;
	private TextView toggle;

	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		View page = inflater.inflate(R.layout.fragment_achievements, container, false);
		achievements = new Achievements(requireContext());
		int count = 0;
		for (Achievement achievement : Achievements.ALL)
			count += achievements.hasAchieved(achievement) ? 1 : 0;
		((TextView) page.findViewById(R.id.achievementsCount)).setText(getString(R.string.achievements_count, count, Achievements.ALL.length));
		list = page.findViewById(R.id.achievements);
		toggle = page.findViewById(R.id.showAll);
		toggle.setOnClickListener(v -> {
			achievements.setShowingAll(!achievements.isShowingAll());
			fillList();
		});
		fillList();
		return page;
	}

	private void fillList() {
		boolean all = achievements.isShowingAll();
		toggle.setText(all ? R.string.achievements_show_unlocked : R.string.achievements_show_all);
		list.removeAllViews();
		LayoutInflater inflater = getLayoutInflater();
		ViewGroup section = null;
		Expansion last = null;
		for (Achievement achievement : Achievements.ALL) {
			boolean done = achievements.hasAchieved(achievement);
			if (!done && !all)
				continue;
			if (section == null || achievement.expansion != last)
				section = addSection(inflater, achievement.expansion);
			last = achievement.expansion;
			View row = inflater.inflate(R.layout.view_achievement, section, false);
			ImageView icon = row.findViewById(R.id.icon);
			icon.setImageResource(achievement.icon);
			icon.setBackgroundResource(done ? R.drawable.tick : R.drawable.tick_empty);
			ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(getColor(done ? R.attr.panelColor : R.attr.tableMutedTextColor)));
			icon.setContentDescription(done ? getString(R.string.achievements_done) : null);
			TextView text = row.findViewById(R.id.text);
			text.setText(achievement.text);
			text.setTextColor(getColor(done ? R.attr.tableTextColor : R.attr.tableMutedTextColor));
			section.addView(row);
		}
		if (section == null) {
			TextView empty = (TextView) inflater.inflate(R.layout.view_statistics_heading, list, false);
			empty.setText(R.string.achievements_empty);
			empty.setTypeface(Fonts.getText(getContext(), true)); // a sentence, not a heading
			list.addView(empty);
		}
	}

	/** @return where the achievements of this expansion belong, below its name and its symbol */
	private ViewGroup addSection(LayoutInflater inflater, Expansion expansion) {
		TextView heading = (TextView) inflater.inflate(R.layout.view_statistics_heading, list, false);
		heading.setText(expansion == null ? getString(R.string.achievements_general) : Strings.getExpansionName(expansion));
		// Base and Intrigue have the symbols of their second editions, as in the glossary
		Drawable symbol = ExpansionIcons.get(requireContext(), expansion == Expansion.Base ? Expansion.Base2E
				: expansion == Expansion.Intrigue ? Expansion.Intrigue2E : expansion, ICON_DP);
		if (symbol != null) {
			symbol.setTint(heading.getCurrentTextColor());
			heading.setCompoundDrawables(symbol, null, null, null);
			heading.setCompoundDrawablePadding(Math.round(8 * getResources().getDisplayMetrics().density));
		}
		list.addView(heading);
		ViewGroup section = (ViewGroup) inflater.inflate(R.layout.view_achievements_section, list, false);
		list.addView(section);
		return section;
	}

	private int getColor(int attribute) {
		Context context = requireContext();
		TypedValue color = new TypedValue();
		context.getTheme().resolveAttribute(attribute, color, true);
		return color.data;
	}
}

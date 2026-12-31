package com.mehtank.androminion.activities;

import android.os.Bundle;
import android.view.MenuItem;

import androidx.appcompat.app.ActionBar;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.AboutFragment;
import com.mehtank.androminion.fragments.AiFragment;
import com.mehtank.androminion.fragments.CreditsFragment;
import com.mehtank.androminion.fragments.WhatsnewFragment;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;
import com.mehtank.androminion.util.compat.TabInfo;
import com.mehtank.androminion.util.compat.ViewPagerAdapter;

import java.util.ArrayList;

/**
 * This activity just shows four tabs: about, what's new, how AI was used, and credits.
 * 
 * Rewrite to support actionbar, tabs and swipe gestures (backwards compatible
 * to API7).
 */
public class AboutActivity extends AppActivity {
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_tabs);

		ArrayList<TabInfo> list = new ArrayList<>();
		list.add(new TabInfo(AboutFragment.class, R.string.about_menu));
		list.add(new TabInfo(WhatsnewFragment.class, R.string.whatsnew_menu));
		list.add(new TabInfo(AiFragment.class, R.string.ai_menu));
		list.add(new TabInfo(CreditsFragment.class, R.string.contrib_menu));

		ViewPager2 mViewPager = findViewById(R.id.viewpager);
		mViewPager.setAdapter(new ViewPagerAdapter(this, list));

		TabLayout mTabLayout = findViewById(R.id.tablayout);
		new TabLayoutMediator(mTabLayout, mViewPager, (tab, position) -> {
			tab.setText(list.get(position).getTextId());
			SoundEffects.setOnClickListener(tab.view, null);
		}).attach();

		ActionBar bar = getSupportActionBar();
		if (bar != null) {
			bar.setDisplayOptions(0, ActionBar.DISPLAY_SHOW_TITLE);
			bar.setDisplayHomeAsUpEnabled(true);
			bar.setDisplayShowTitleEnabled(true);
			bar.setTitle(R.string.aboutactivity_title);
		}
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		if (item.getItemId() == android.R.id.home) {
			SoundEffects.back(this);
			finish(); // back to the menu or to the game
			return true;
		}
		return super.onOptionsItemSelected(item);
	}

	@Override
	public void onResume() {
		super.onResume();
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
	}
}

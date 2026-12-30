package com.mehtank.androminion.activities;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.LinearLayout;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.FoldingList;
import com.mehtank.androminion.ui.GuideTips;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;

/** How to Play: the rules in sections, and the switch for the tips during the game */
public class RulesActivity extends AppCompatActivity {
	private static final String WIKI = "http://wiki.dominionstrategy.com/index.php/Dominion";
	private static final int OPEN_SECTIONS = 2;
	private static final float LINE_SPACE_DP = 8;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_rules);

		SwitchCompat tips = findViewById(R.id.tipsSwitch);
		tips.setChecked(GuideTips.areOn(this));
		tips.setOnCheckedChangeListener((view, on) -> GuideTips.setOn(this, on));

		// The last section is for the links
		String rules = Strings.replaceCoinsString(getString(R.string.rules)).replaceAll("</?p>", "<br>")
				+ getLink(getString(R.string.rules_official_url), getString(R.string.rules_official)) + "<br>"
				+ getLink(WIKI, getString(R.string.rules_wiki));
		FoldingList.add(this, (LinearLayout) findViewById(R.id.rules), rules, OPEN_SECTIONS, LINE_SPACE_DP);

		ActionBar bar = getSupportActionBar();
		if (bar != null) {
			bar.setDisplayHomeAsUpEnabled(true);
			bar.setTitle(R.string.rules_title);
		}
	}

	private static String getLink(String address, String text) {
		return "<a href=\"" + address + "\">" + text + "</a>";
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
}

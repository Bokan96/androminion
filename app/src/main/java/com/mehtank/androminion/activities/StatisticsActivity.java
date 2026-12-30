package com.mehtank.androminion.activities;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.AchievementsFragment;
import com.mehtank.androminion.fragments.HistoryFragment;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.Achievements;
import com.mehtank.androminion.fragments.StartGameFragment;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.util.GameHistory;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;
import com.mehtank.androminion.util.compat.TabInfo;
import com.mehtank.androminion.util.compat.ViewPagerAdapter;

import java.util.ArrayList;

/**
 * This activity just shows two tabs: the games that were played, and achievements.
 * 
 * Rewrite to support actionbar, tabs and swipe gestures (backwards compatible
 * to API8).
 */
public class StatisticsActivity extends AppCompatActivity {
    /** The start page for a new game with the cards of a past one. The game then opens above the main menu. */
    private final ActivityResultLauncher<Intent> startPage = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                ArrayList<String> command = result.getResultCode() != RESULT_OK || result.getData() == null ? null
                        : result.getData().getStringArrayListExtra("command");
                if (command == null)
                    return;
                Intent menu = new Intent(this, MenuActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivities(new Intent[] { menu, NetPlay.startIntent(this, command) });
            });

    /** Opens the start page with the cards of a past game; the players are chosen there. */
    public void rematch(GameHistory.Game game) {
        startPage.launch(new Intent(this, StartGameActivity.class)
                .putExtra(StartGameFragment.EXTRA_CARDS, (game.setup.isEmpty() ? game.cards : game.setup).toArray(new String[0]))
                .putExtra(StartGameFragment.EXTRA_SHOWN, game.cards.toArray(new String[0])));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        Strings.initContext(this); // for the names of cards and expansions
        setContentView(R.layout.activity_tabs);

        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setDisplayOptions(0, ActionBar.DISPLAY_SHOW_TITLE);
            bar.setDisplayHomeAsUpEnabled(true);
            bar.setDisplayShowTitleEnabled(true);
            bar.setTitle(R.string.statisticsactivity_title);
        }

        ArrayList<TabInfo> list = new ArrayList<>();
        list.add(new TabInfo(HistoryFragment.class, R.string.history_menu));
        list.add(new TabInfo(AchievementsFragment.class, R.string.achievements_menu));

        ViewPager2 mViewPager = findViewById(R.id.viewpager);
        mViewPager.setAdapter(new ViewPagerAdapter(this, list));

        TabLayout mTabLayout = findViewById(R.id.tablayout);
        new TabLayoutMediator(mTabLayout, mViewPager, (tab, position) -> {
            tab.setText(list.get(position).getTextId());
            SoundEffects.setOnClickListener(tab.view, null);
        }).attach();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.activity_statistics, menu);
        return true;
    }

    @Override
    public boolean onMenuOpened(int featureId, @NonNull Menu menu) {
        SoundEffects.menuOpened(this);
        return super.onMenuOpened(featureId, menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home)
            SoundEffects.back(this);
        else
            SoundEffects.click(this);
        if (id == android.R.id.home) {
            finish(); // back to the menu or to the game
        } else if (id == R.id.resetstatistics_menu) {
            buildResetDialog(this).show();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }

    private AlertDialog buildResetDialog(final Context context) {
        final boolean[] choices = {true, true};
        class choiceListenerClass implements DialogInterface.OnMultiChoiceClickListener, DialogInterface.OnClickListener {
            private boolean resetHistory = choices[0];
            private boolean resetAchievements = choices[1];
            private AlertDialog mDialog;

            @Override
            public void onClick(DialogInterface dialog, int which, boolean isChecked) {
                if (which == 0) {
                    resetHistory = isChecked;
                } else if (which == 1) {
                    resetAchievements = isChecked;
                }
                Button ResetButton = mDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                ResetButton.setEnabled(resetHistory || resetAchievements);
            }

            @Override
            public void onClick(DialogInterface dialog, int i) {
                if (resetAchievements) {
                    new Achievements(context).resetAchievements();
                }
                if (resetHistory) {
                    GameHistory.clear(context);
                }
                recreate(); // with the new numbers
            }

            public void setDialog(AlertDialog dialog) {
                mDialog = dialog;
            }
        }

        final choiceListenerClass choiceListener = new choiceListenerClass();
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(R.string.reset)
                .setNegativeButton(android.R.string.cancel, null)
                .setOnCancelListener(dialog -> SoundEffects.back(context))
                .setMultiChoiceItems(R.array.reset_choices, choices, choiceListener)
                .setPositiveButton(R.string.reset, choiceListener);
        AlertDialog dialog = builder.create();
        choiceListener.setDialog(dialog);
        return dialog;
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
    }
}

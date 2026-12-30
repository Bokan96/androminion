package com.mehtank.androminion.activities;

import java.util.ArrayList;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.StartGameFragment;
import com.mehtank.androminion.fragments.StartGameFragment.OnStartGameListener;
import com.mehtank.androminion.server.GameNotifications;
import com.mehtank.androminion.ui.GuideTips;
import com.mehtank.androminion.util.ErrorReport;
import com.mehtank.androminion.util.ThemeSetter;
import com.mehtank.androminion.util.Updates;

import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.core.GameRecord;

/**
 * Start screen of the application, showing a menu.
 *
 */
public class MenuActivity extends AppCompatActivity implements
OnStartGameListener {
    private static final String TAG = "MenuActivity";

    private boolean mTwoColums = false; // Two-Column-Layout, possibly tablet
    private String appearance;

    ActivityResultLauncher<Intent> activityResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    Intent data = result.getData();
                    ArrayList<String> command = data == null ? null : data.getStringArrayListExtra("command");
                    if (command != null) {
                        startActivity(NetPlay.startIntent(MenuActivity.this, command));
                        return;
                    }
                    Intent i = new Intent(MenuActivity.this, GameActivity.class);
                    i.putExtras(data);
                    startActivity(i);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        PreferenceManager.setDefaultValues(this, R.xml.settings, false);
        appearance = ThemeSetter.getAppearance(this);

        // Fix so Androminion doesn't crash when updating
        SharedPreferences pref = PreferenceManager
                .getDefaultSharedPreferences(this);
        Log.d(TAG,
              "Theme is set to "
              + pref.getString("theme", "androminion-dark"));
        if (pref.getString("theme", getString(R.string.pref_theme_default)).equals("androminion")) {
            // Settings from previous Androminion version exist
            Log.d(TAG, "Resetting theme setting to default value");
            Editor editor = pref.edit();
            editor.remove("theme");
            editor.commit();
        }

        super.onCreate(savedInstanceState);

        // Depending on how the app was first opened, Android may put a second menu on top of a running game
        // when the player taps the app's icon. Close that menu, so that the player returns to the game.
        if (!isTaskRoot() && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)
                && Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            finish();
            return;
        }

        setContentView(R.layout.activity_menu);

        if (findViewById(R.id.fragment_content) != null) {
            mTwoColums = true;
            if (savedInstanceState == null
                || getSupportFragmentManager().findFragmentById(
                        R.id.fragment_content) == null) {
                getSupportFragmentManager().beginTransaction()
                        .add(R.id.fragment_content, createStartGameFragment())
                        .commit();
            }
            findViewById(R.id.but_start).setVisibility(View.GONE); // its page is always open
        } else if (getSupportActionBar() != null) {
            getSupportActionBar().hide(); // the menu already shows the name of the app
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (!prefs.contains("LastVersion")) { // the app is started for the first time
            SharedPreferences.Editor edit = prefs.edit();
            edit.putString("LastVersion", getString(R.string.version));
            edit.commit();

            new AlertDialog.Builder(this)
                    .setTitle(R.string.guide_question)
                    .setMessage(R.string.guide_question_text)
                    .setPositiveButton(R.string.guide_yes, (dialog, which) -> GuideTips.setOn(this, true))
                    .setNegativeButton(R.string.guide_no, null)
                    .setOnCancelListener(dialog -> SoundEffects.back(this))
                    .show();
        }
        ErrorReport.offer(this); // also when Android opens the menu again because an error has closed the game
    }

    private Fragment createStartGameFragment() {
        Fragment f = new StartGameFragment();
        if (getIntent().hasExtra("cards")) {
            f.setArguments(getIntent().getExtras());
        }
        return f;
    }

    public void onClickStartGame(View view) {
        Intent i = new Intent(this, StartGameActivity.class);
        if (getIntent().hasExtra("cards")) {
            i.putExtras(getIntent());
        }
        activityResultLauncher.launch(i);
    }

    /** Shows the button for the unfinished game, if there is one. */
    private void updateContinueButton() {
        Button continueButton = (Button) findViewById(R.id.but_continue);
        Button startButton = (Button) findViewById(R.id.but_start);
        if (continueButton == null)
            return; // this menu closes right away, see onCreate()
        GameRecord game = GameRecord.load(GameActivity.getSavedGame(this));
        continueButton.setVisibility(game != null ? View.VISIBLE : View.GONE);
        if (game != null) {
            SpannableStringBuilder text = new SpannableStringBuilder(getString(R.string.continue_menu)).append("\n");
            int start = text.length();
            text.append(getString(R.string.continue_turn, "" + game.getTurn()));
            text.setSpan(new RelativeSizeSpan(0.75f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            continueButton.setText(text);
        }
        startButton.setBackgroundResource(getThemeResource(game != null ? R.attr.buttonBackground : R.attr.buttonPrimaryBackground));
        startButton.setTextColor(ContextCompat.getColorStateList(this, getThemeResource(game != null ? R.attr.buttonTextColors : R.attr.buttonPrimaryTextColors)));
    }

    private int getThemeResource(int attribute) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attribute, value, true);
        return value.resourceId;
    }

    /** The relay's newer release, while the bar for it is shown */
    private Updates.Release update;

    /** Shows the bar for a newer version, if the relay has one; it looks once a day, see Updates */
    private void checkForUpdate() {
        Updates.checkDaily(this, (newer, error) -> {
            Button bar = (Button) findViewById(R.id.but_update);
            if (bar == null)
                return;
            update = newer;
            bar.setVisibility(newer != null ? View.VISIBLE : View.GONE);
            if (newer != null)
                bar.setText(getString(R.string.update_banner, newer.name));
        });
    }

    public void onClickUpdate(View view) {
        if (update != null)
            Updates.offer(this, update);
    }

    public void onClickContinue(View view) {
        // A network game goes on once its people on other phones have joined again
        ArrayList<String> guests = GameActivity.getSavedNetworkGuests(this);
        if (guests != null)
            startActivity(new Intent(this, HostLobbyActivity.class).putStringArrayListExtra(HostLobbyActivity.EXTRA_RESUME, guests));
        else
            startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_CONTINUE, true));
    }

    public void onClickRules(View view) {
        startActivity(new Intent(this, RulesActivity.class));
    }

    public void onClickJoin(View view) {
        startActivity(new Intent(this, JoinActivity.class));
    }

    public void onClickGlossary(View view) {
        startActivity(new Intent(this, GlossaryActivity.class));
    }

    public void onClickStats(View view) {
        startActivity(new Intent(this, StatisticsActivity.class));
    }

    public void onClickSettings(View view) {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    public void onClickAbout(View view) {
        startActivity(new Intent(this, AboutActivity.class));
    }

    /** Closes the app. An unfinished game stays saved. */
    public void onClickExit(View view) {
        finishAffinity();
    }

    @Override
    public void onStartGameClick(ArrayList<String> values) {
        startActivity(NetPlay.startIntent(this, values));
    }

    @Override
    public boolean showPageTitle(int titleId) {
        return false; // the app bar is above the menu, too
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        if (!ThemeSetter.getAppearance(this).equals(appearance)) {
            recreate(); // the theme or the language has been changed in the settings
            return;
        }
        updateContinueButton();
        checkForUpdate();
        Updates.resume(this); // back from allowing the app to install the update
        GameNotifications.hideUpdated(this); // it's open again
        Fragment page = getSupportFragmentManager().findFragmentById(R.id.fragment_content);
        if (mTwoColums && page instanceof StartGameFragment && ((StartGameFragment) page).isOutdated())
            getSupportFragmentManager().beginTransaction().replace(R.id.fragment_content, createStartGameFragment()).commit();
    }
}

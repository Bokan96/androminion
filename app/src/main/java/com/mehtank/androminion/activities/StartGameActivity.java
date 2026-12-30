package com.mehtank.androminion.activities;

import java.util.ArrayList;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.StartGameFragment;
import com.mehtank.androminion.fragments.StartGameFragment.OnStartGameListener;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * This activity shows the start game screen where players can be selected. The
 * actual content is in StartGameFragment.
 *
 * Rewrite to support actionbar (backwards compatible to API7).
 */
public class StartGameActivity extends AppCompatActivity implements
OnStartGameListener {
    private static final String TAG = "StartGameActivity";

    private StartGameFragment mStartGameFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);

        ActionBar bar = getSupportActionBar();
        bar.setDisplayOptions(0, ActionBar.DISPLAY_SHOW_TITLE);
        bar.setDisplayHomeAsUpEnabled(true);
        bar.setDisplayShowTitleEnabled(true);
        bar.setTitle(R.string.startgameactivity_title);

        if (savedInstanceState == null) {
            mStartGameFragment = new StartGameFragment();

            if (getIntent().hasExtra("cards")) {
                mStartGameFragment.setArguments(getIntent().getExtras());
            }

            getSupportFragmentManager().beginTransaction()
                    .add(android.R.id.content, mStartGameFragment).commit();
        } else {
            mStartGameFragment = (StartGameFragment) getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
        }
    }

    @Override
    public void onStartGameClick(ArrayList<String> values) {
        Intent data = new Intent();
        data.putStringArrayListExtra("command", values);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public boolean showPageTitle(int titleId) {
        getSupportActionBar().setTitle(titleId);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case android.R.id.home:
                SoundEffects.back(this);
                if (!mStartGameFragment.goBack())
                    finish();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
    }
}

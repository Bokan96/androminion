package com.mehtank.androminion.activities;

import android.media.AudioManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.FragmentTransaction;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.SettingsFragment;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * Shows the list of sections, and the settings of a section after a click on it.
 */
public class SettingsActivity extends AppCompatActivity implements PreferenceFragmentCompat.OnPreferenceStartScreenCallback {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        // For the cards that show how the card styles look. A running game keeps using it, so it must not be this activity.
        Strings.initContext(getApplicationContext().createConfigurationContext(getResources().getConfiguration()));
        setContentView(R.layout.activity_settings);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        ActionBar bar = getSupportActionBar();
        if (bar != null)
            bar.setDisplayHomeAsUpEnabled(true);

        if (savedInstanceState == null)
            getSupportFragmentManager().beginTransaction().add(R.id.settings, SettingsFragment.create(null)).commit();
    }

    @Override
    public boolean onPreferenceStartScreen(@NonNull PreferenceFragmentCompat caller, @NonNull PreferenceScreen section) {
        getSupportFragmentManager().beginTransaction()
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.settings, SettingsFragment.create(section.getKey()))
                .addToBackStack(null)
                .commit();
        return true;
    }

    /** Goes back to the sections, to the menu or to the game. Without this, Android always goes to the menu and closes the game. */
    @Override
    public boolean onSupportNavigateUp() {
        if (!getSupportFragmentManager().popBackStackImmediate())
            finish();
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
    }
}

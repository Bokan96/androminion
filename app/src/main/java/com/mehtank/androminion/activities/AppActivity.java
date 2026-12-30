package com.mehtank.androminion.activities;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;

import com.mehtank.androminion.util.ThemeSetter;

/** A screen in the language from the settings, also when it isn't the phone's language */
public abstract class AppActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context phone) {
        super.attachBaseContext(ThemeSetter.withLanguage(phone));
    }
}

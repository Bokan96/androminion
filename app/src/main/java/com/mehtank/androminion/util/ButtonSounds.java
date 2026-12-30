package com.mehtank.androminion.util;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatViewInflater;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatRadioButton;
import androidx.appcompat.widget.AppCompatSpinner;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.AppCompatToggleButton;
import androidx.appcompat.widget.SwitchCompat;

/**
 * Makes the buttons of all layouts and windows, so that they have the sound of the app instead of the phone's, see
 * SoundEffects.click(View). The themes in styles.xml name this class as their viewInflaterClass. Buttons that are made in
 * code come from newButton(), or have to do the same on their own.
 */
public class ButtonSounds extends AppCompatViewInflater {

    public static Button newButton(Context context) {
        return new Button(context) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    @NonNull
    @Override
    protected AppCompatButton createButton(Context context, AttributeSet attrs) {
        return new AppCompatButton(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    @NonNull
    @Override
    protected AppCompatImageButton createImageButton(Context context, AttributeSet attrs) {
        return new AppCompatImageButton(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    @NonNull
    @Override
    protected AppCompatToggleButton createToggleButton(Context context, AttributeSet attrs) {
        return new AppCompatToggleButton(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    @NonNull
    @Override
    protected AppCompatRadioButton createRadioButton(Context context, AttributeSet attrs) {
        return new AppCompatRadioButton(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    @NonNull
    @Override
    protected AppCompatCheckBox createCheckBox(Context context, AttributeSet attrs) {
        return new AppCompatCheckBox(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    /** Some buttons are texts */
    @NonNull
    @Override
    protected AppCompatTextView createTextView(Context context, AttributeSet attrs) {
        return new AppCompatTextView(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }

    /** Android has no sound for opening a list */
    @NonNull
    @Override
    protected AppCompatSpinner createSpinner(Context context, AttributeSet attrs) {
        return new AppCompatSpinner(context, attrs) {
            @Override
            public boolean performClick() {
                SoundEffects.click(getContext());
                return super.performClick();
            }
        };
    }

    /** For the views that AppCompat leaves to Android */
    @Nullable
    @Override
    protected View createView(Context context, String name, AttributeSet attrs) {
        if (!SwitchCompat.class.getName().equals(name))
            return super.createView(context, name, attrs);
        return new SwitchCompat(context, attrs) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
    }
}

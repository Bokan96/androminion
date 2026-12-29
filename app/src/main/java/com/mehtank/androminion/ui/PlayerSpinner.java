package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.SoundEffectConstants;
import android.view.accessibility.AccessibilityEvent;

import androidx.appcompat.widget.AppCompatSpinner;

import com.mehtank.androminion.util.SoundEffects;

/**
 * A player's field on the start screen: a spinner whose choices open in a picker of the start screen's own, see
 * PlayerPickerDialog, instead of the spinner's long list. Everything else stays a spinner's: the chosen item, its
 * listener, the adapter.
 */
public class PlayerSpinner extends AppCompatSpinner {
    public interface Picker {
        void pick(PlayerSpinner spinner);
    }

    private Picker picker;

    public PlayerSpinner(Context context) {
        super(context);
    }

    public PlayerSpinner(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public PlayerSpinner(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setPicker(Picker picker) {
        this.picker = picker;
    }

    @Override
    public boolean performClick() {
        boolean clicked = SoundEffects.click(getContext());
        if (picker == null)
            return super.performClick();
        if (!clicked)
            playSoundEffect(SoundEffectConstants.CLICK);
        sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED);
        picker.pick(this);
        return true;
    }
}

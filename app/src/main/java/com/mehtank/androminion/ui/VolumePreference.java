package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SeekBarPreference;

/**
 * A slider in the settings that moves in steps, as large as its seekBarIncrement. The one of androidx uses that number
 * only for the arrow keys, and a finger can stop at any value.
 */
public class VolumePreference extends SeekBarPreference {

    public VolumePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    private int toStep(int value) {
        return Math.round((value - getMin()) / (float) getSeekBarIncrement());
    }

    private int toValue(int step) {
        return getMin() + step * getSeekBarIncrement();
    }

    /** Also moves values between two steps, saved by an older version, to the nearer one */
    @Override
    public void setValue(int value) {
        super.setValue(toValue(toStep(value)));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        SeekBar bar = (SeekBar) holder.findViewById(androidx.preference.R.id.seekbar);
        TextView number = (TextView) holder.findViewById(androidx.preference.R.id.seekbar_value);
        if (bar == null)
            return;

        // The slider counts steps instead of values, so that its thumb has no other places to stop at
        bar.setOnSeekBarChangeListener(null);
        bar.setMax(toStep(getMax()));
        bar.setKeyProgressIncrement(1);
        bar.setProgress(toStep(getValue()));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean touched;

            @Override
            public void onProgressChanged(SeekBar bar, int step, boolean fromUser) {
                if (number != null)
                    number.setText(String.valueOf(toValue(step)));
                if (fromUser && (getUpdatesContinuously() || !touched))
                    save(bar);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                touched = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                touched = false;
                save(bar);
            }
        });
    }

    private void save(SeekBar bar) {
        int value = toValue(bar.getProgress());
        if (value == getValue())
            return;
        if (callChangeListener(value))
            setValue(value);
        else
            bar.setProgress(toStep(getValue()));
    }
}

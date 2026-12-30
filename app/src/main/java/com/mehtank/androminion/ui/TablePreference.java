package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Outline;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ArrayAdapter;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceViewHolder;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.TableBackground;

/**
 * The setting for the background of the table: a small preview of it at the right, and in the list one for each choice,
 * see TableBackground. SettingsFragment opens the list with showChoice().
 */
public class TablePreference extends ListPreference {
    /** The previews show the pattern smaller than the table does, so that there is enough of it */
    private static final float SCALE = 0.5f;
    private static final int CORNER_DP = 6;

    public TablePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View preview = holder.findViewById(R.id.tablePreview);
        if (preview != null)
            showTable(preview, getValue());
    }

    private void showTable(View preview, String style) {
        preview.setBackground(TableBackground.get(getContext(), style, SCALE));
        preview.setClipToOutline(true);
        preview.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), CORNER_DP * view.getResources().getDisplayMetrics().density);
            }
        });
    }

    /** The list of the tables, each with its preview. A tap chooses one and closes the list. */
    public void showChoice() {
        final CharSequence[] names = getEntries(), keys = getEntryValues();
        ArrayAdapter<CharSequence> tables = new ArrayAdapter<CharSequence>(getContext(), R.layout.view_table_choice, R.id.tableName, names) {
            @NonNull
            @Override
            public View getView(int position, View old, @NonNull ViewGroup parent) {
                View row = old != null ? old : LayoutInflater.from(parent.getContext()).inflate(R.layout.view_table_choice, parent, false);
                ((TextView) row.findViewById(R.id.tableName)).setText(names[position]);
                ((RadioButton) row.findViewById(R.id.tableChosen)).setChecked(keys[position].equals(TablePreference.this.getValue()));
                showTable(row.findViewById(R.id.tablePreview), keys[position].toString());
                return row;
            }
        };
        new AlertDialog.Builder(getContext())
                .setTitle(getTitle())
                .setAdapter(tables, (dialog, position) -> {
                    String value = keys[position].toString();
                    if (value.equals(TableBackground.RANDOM))
                        TableBackground.drawAnother(getContext()); // the game that is open gets another table at once
                    if (callChangeListener(value))
                        setValue(value);
                    notifyChanged();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .setOnCancelListener(dialog -> SoundEffects.back(getContext()))
                .show();
    }
}

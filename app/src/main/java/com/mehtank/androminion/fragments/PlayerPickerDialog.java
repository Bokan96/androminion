package com.mehtank.androminion.fragments;

import java.util.List;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ToggleButton;

import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.TextViewCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.SoundEffects;

/**
 * The choices for a player on the start screen: the computer players in two columns, the hardest first, then the
 * people. The current choice has a gold frame. A long press on a computer player shows how it plays.
 */
class PlayerPickerDialog {
    /** What the start screen knows about the choices */
    interface Choices {
        /** @return how a choice is shown, e.g. "Earl ★★★☆☆" */
        String label(String item);

        /** @return how a computer player plays, or null */
        String description(String item);
    }

    interface Listener {
        void onChosen(String player);
    }

    private final Context context;
    private final Listener listener;
    private final Choices choices;
    private final String current;
    private AlertDialog dialog;

    /**
     * @param current the player that is changed, or null for a new one
     * @param computers the computer players in their order, Random last
     * @param people the people's choices
     */
    static void show(Context context, int title, String current, Choices choices, List<String> computers, List<String> people,
            Listener listener) {
        new PlayerPickerDialog(context, current, choices, listener).build(title, computers, people);
    }

    private PlayerPickerDialog(Context context, String current, Choices choices, Listener listener) {
        this.context = context;
        this.current = current;
        this.choices = choices;
        this.listener = listener;
    }

    private void build(int title, List<String> computers, List<String> people) {
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(4), dp(12), dp(12));

        heading(page, R.string.computer_players);
        LinearLayout row = null;
        for (String item : computers) { // two in a row; an odd last one, Random, fills its row
            if (row == null || row.getChildCount() == 2)
                row = row(page);
            choice(row, item);
        }
        heading(page, R.string.player_group_people);
        row = row(page);
        for (String item : people)
            choice(row, item);

        ScrollView scroll = new ScrollView(context);
        scroll.addView(page);
        dialog = new AlertDialog.Builder(context).setTitle(title).setView(scroll).setOnCancelListener(d -> SoundEffects.back(context)).create();
        dialog.show();
    }

    private void heading(LinearLayout page, int text) {
        TextView heading = (TextView) LayoutInflater.from(context).inflate(R.layout.view_player_group, page, false);
        heading.setText(text);
        heading.setPadding(dp(4), heading.getPaddingTop(), dp(4), heading.getPaddingBottom());
        page.addView(heading);
    }

    private LinearLayout row(LinearLayout page) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void choice(LinearLayout row, final String item) {
        String label = choices.label(item);
        ToggleButton button = new ToggleButton(context, null, 0, R.style.Widget_Tabletop_Toggle) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
        button.setTextOn(label);
        button.setTextOff(label);
        button.setChecked(item.equals(current));
        button.setMaxLines(1);
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(button, 9, 14, 1, TypedValue.COMPLEX_UNIT_SP);
        button.setOnClickListener(v -> {
            dialog.dismiss();
            listener.onChosen(item);
        });
        final String description = choices.description(item);
        if (description != null) {
            button.setOnLongClickListener(v -> {
                showDescription(label, description);
                return true;
            });
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(button, lp);
    }

    /** How a computer player plays, before choosing it; a tap anywhere closes it */
    private void showDescription(String label, String description) {
        View panelView = LayoutInflater.from(context).inflate(R.layout.view_player_choice, null);
        panelView.setPadding(dp(24), dp(20), dp(24), dp(20));
        TextView name = (TextView) panelView.findViewById(R.id.playerName);
        name.setText(label);
        name.setTextSize(18);
        TextView style = (TextView) panelView.findViewById(R.id.playerStyle);
        style.setText(description);
        style.setTextSize(15);
        style.setVisibility(View.VISIBLE);
        final AlertDialog panel = new AlertDialog.Builder(context).setView(panelView).setOnCancelListener(d -> SoundEffects.back(context)).create();
        panel.setCanceledOnTouchOutside(true);
        SoundEffects.noPhoneSound(panelView);
        panelView.setOnClickListener(v -> panel.cancel());
        panel.show();
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}

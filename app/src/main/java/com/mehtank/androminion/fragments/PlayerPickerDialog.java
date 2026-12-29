package com.mehtank.androminion.fragments;

import java.util.List;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ToggleButton;

import androidx.appcompat.app.AlertDialog;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.PlayerSpinner;
import com.mehtank.androminion.util.SoundEffects;

/**
 * The choices for a player on the start screen: the computer players in two columns, the hardest first, then the
 * people, then nobody. The current choice has a gold frame. A long press on a computer player shows how it plays.
 */
class PlayerPickerDialog {
    /** What the start screen knows about the choices */
    interface Choices {
        /** @return how a choice is shown, e.g. "Earl ★★★☆☆" */
        String label(String item);

        /** @return how a computer player plays, or null */
        String description(String item);
    }

    private final Context context;
    private final PlayerSpinner spinner;
    private final Choices choices;
    private final String current;
    private AlertDialog dialog;

    /**
     * @param computers the computer players in their order, Random last
     * @param people the people's choices
     * @param none the choice for no player
     */
    static void show(Context context, PlayerSpinner spinner, Choices choices, List<String> computers, List<String> people,
            String none) {
        new PlayerPickerDialog(context, spinner, choices).build(computers, people, none);
    }

    private PlayerPickerDialog(Context context, PlayerSpinner spinner, Choices choices) {
        this.context = context;
        this.spinner = spinner;
        this.choices = choices;
        this.current = (String) spinner.getSelectedItem();
    }

    private void build(List<String> computers, List<String> people, String none) {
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
        row = row(page);
        ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(12);
        choice(row, none);

        ScrollView scroll = new ScrollView(context);
        scroll.addView(page);
        dialog = new AlertDialog.Builder(context).setTitle(spinner.getPrompt()).setView(scroll).create();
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
                if (!SoundEffects.click(getContext()))
                    super.playSoundEffect(effect);
            }
        };
        button.setTextOn(label);
        button.setTextOff(label);
        button.setChecked(item.equals(current));
        button.setMaxLines(1);
        button.setOnClickListener(v -> {
            select(item);
            dialog.dismiss();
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
        final AlertDialog panel = new AlertDialog.Builder(context).setView(panelView).create();
        panel.setCanceledOnTouchOutside(true);
        panelView.setOnClickListener(v -> panel.dismiss());
        panel.show();
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /** Chooses an item of the spinner's adapter, as the spinner's own list would: its listener hears of it */
    private void select(String item) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (item.equals(spinner.getItemAtPosition(i))) {
                spinner.setSelection(i);
                return;
            }
        }
    }
}

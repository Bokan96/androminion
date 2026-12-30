package com.mehtank.androminion.fragments;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import android.animation.LayoutTransition;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.ui.CardView;
import com.mehtank.androminion.ui.DragList;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.core.Player;

/**
 * The list of players on the start screen: the owner of this phone, then a row for each player that was added with the
 * "+" below them. A tap on a row changes that player, its cross takes them out of the list, and a row that is held can be
 * dragged to another place. The players sit in this order; who begins is drawn at random, so the owner always is the
 * first in the list. It is kept for the next game.
 */
class PlayerSeats {
    /** A game has up to six players: these and the owner of this phone */
    private static final int MAX_OTHERS = 5;
    private static final int MAX_NAME_LENGTH = 16;
    private static final int MOVE_MS = 160;
    private static final String PLAYER_PREF = "gamePref", NAME_PREF = "gameName";

    private final Context context;
    private final SharedPreferences prefs;
    private final PlayerPickerDialog.Choices choices;
    private final List<String> computers, people;
    private final DragList list;
    private final View add, hint;
    private final ArrayList<Row> rows = new ArrayList<Row>();
    /** What people were called on each of the MAX_OTHERS places; also when somebody else has that place now */
    private final ArrayList<String> names = new ArrayList<String>();

    /** A player and what shows them */
    private class Row {
        String player;
        final View view;
        final EditText name;

        Row(String player) {
            view = LayoutInflater.from(context).inflate(R.layout.view_player_seat, list, false);
            name = view.findViewById(R.id.seatPersonName);
            name.setFilters(new InputFilter[] { new InputFilter.LengthFilter(MAX_NAME_LENGTH) });
            TypedArray look = context.obtainStyledAttributes(new int[] { R.attr.buttonBackground });
            view.setBackground(look.getDrawable(0));
            look.recycle();
            view.setPadding(0, dp(6), dp(4), dp(6)); // the background has set its own
            SoundEffects.setOnClickListener(view, v -> pick(this));
            view.setOnLongClickListener(v -> drag(this));
            name.setOnLongClickListener(v -> !name.hasFocus() && drag(this)); // while typing, it selects a word
            view.findViewById(R.id.seatGrip).setOnTouchListener((v, event) ->
                    event.getActionMasked() == MotionEvent.ACTION_DOWN && drag(this));
            view.findViewById(R.id.seatRemove).setOnClickListener(v -> remove(this));
            setPlayer(player);
        }

        void setPlayer(String player) {
            this.player = player;
            boolean person = isPerson();
            String label = choices.label(player), text = person ? null : choices.description(player);
            showIcon(view, person ? R.drawable.ic_player_person
                    : NetPlay.NETWORK_PLAYER.equals(player) ? R.drawable.ic_player_online
                    : Player.RANDOM_AI.equals(player) ? R.drawable.ic_player_random : R.drawable.ic_player_computer);
            TextView title = view.findViewById(R.id.seatName);
            title.setText(label);
            title.setVisibility(person ? View.GONE : View.VISIBLE);
            name.setVisibility(person ? View.VISIBLE : View.GONE);
            TextView line = view.findViewById(R.id.seatText);
            line.setText(text);
            line.setVisibility(text != null ? View.VISIBLE : View.GONE);
            view.findViewById(R.id.seatRemove).setContentDescription(context.getString(R.string.player_remove, label));
            if (person && name.length() == 0)
                name.setText(getFreeName(this));
        }

        boolean isPerson() {
            return StartGameFragment.HUMANPLAYER.equals(player);
        }
    }

    /**
     * @param list has the "+" as its only view
     * @param hint says how to change the order, once there are players who can change places
     * @param choices what the players are called
     * @param computers the computer players to choose from
     * @param people the same for people
     */
    PlayerSeats(DragList list, View hint, PlayerPickerDialog.Choices choices, List<String> computers, List<String> people) {
        this.context = list.getContext();
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context);
        this.list = list;
        this.hint = hint;
        this.choices = choices;
        this.computers = computers;
        this.people = people;
        add = list.findViewById(R.id.butAddPlayer);
        add.setOnClickListener(v -> pick(null));

        View owner = LayoutInflater.from(context).inflate(R.layout.view_player_seat, list, false);
        owner.setPadding(0, dp(6), dp(4), dp(6));
        showIcon(owner, R.drawable.ic_player_person);
        ((TextView) owner.findViewById(R.id.seatName)).setText(GameActivity.getOwnerName(context, false));
        owner.findViewById(R.id.seatText).setVisibility(View.GONE);
        owner.findViewById(R.id.seatRemove).setVisibility(View.GONE);
        list.addView(owner, 0);

        // Older versions always had five players here, and the empty places said "None" in the language of that time
        for (int i = 0; i < MAX_OTHERS; i++) {
            String player = prefs.getString(PLAYER_PREF + (i + 2), "");
            if (player.equals("Chuck (AI)"))
                player = "Bakula (AI)"; // his name before version 11.7b
            String name = prefs.getString(NAME_PREF + (i + 2), "");
            if (computers.contains(player) || people.contains(player)) {
                names.add(rows.size(), name);
                addRow(player);
            } else {
                names.add(name);
            }
        }

        if (CardView.animationsOn(context)) {
            LayoutTransition moves = new LayoutTransition();
            moves.setDuration(MOVE_MS);
            moves.setStartDelay(LayoutTransition.APPEARING, 0);
            moves.setStartDelay(LayoutTransition.CHANGE_DISAPPEARING, 0);
            list.setLayoutTransition(moves);
        }
        showOrder();
    }

    private void addRow(String player) {
        final Row row = new Row(player);
        String name = names.get(rows.size());
        if (!name.isEmpty() && !isFreeName(name))
            row.name.setText(name);
        names.set(rows.size(), row.name.getText().toString());
        row.name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int place = rows.indexOf(row);
                if (place < 0)
                    return;
                names.set(place, s.toString());
                row.name.setError(null);
                save();
            }
        });
        rows.add(row);
        list.addView(row.view, rows.size()); // after the owner's row and those before it
        add.setVisibility(rows.size() < MAX_OTHERS ? View.VISIBLE : View.GONE);
        showOrder();
    }

    private void remove(Row row) {
        int place = rows.indexOf(row);
        if (place < 0)
            return; // a second tap while it goes away
        rows.remove(place);
        names.add(rows.size(), names.remove(place)); // the next person that is added gets it back
        row.name.clearFocus();
        list.removeView(row.view);
        add.setVisibility(View.VISIBLE);
        showOrder();
        save();
    }

    /** With only one other player, there is no order to change */
    private void showOrder() {
        boolean ordered = rows.size() > 1;
        hint.setVisibility(ordered ? View.VISIBLE : View.GONE);
        for (Row row : rows)
            row.view.findViewById(R.id.seatGrip).setVisibility(ordered ? View.VISIBLE : View.INVISIBLE);
    }

    /** The row follows the finger to another place in the list, see DragList */
    private boolean drag(Row row) {
        if (rows.size() < 2 || !rows.contains(row))
            return false;
        list.drag(row.view, 1, rows.size(), (from, to) -> { // the owner is above them
            rows.add(to - 1, rows.remove(from - 1));
            names.add(to - 1, names.remove(from - 1));
            SoundEffects.click(context);
            save();
        });
        return true;
    }

    /** @param row null to add a player */
    private void pick(Row row) {
        PlayerPickerDialog.show(context, row == null ? R.string.player_add : R.string.player_change, row == null ? null : row.player,
                choices, computers, people, player -> {
                    if (row != null)
                        row.setPlayer(player);
                    else if (rows.size() < MAX_OTHERS)
                        addRow(player);
                    save();
                });
    }

    private void save() {
        SharedPreferences.Editor edit = prefs.edit();
        for (int i = 0; i < MAX_OTHERS; i++) {
            edit.putString(PLAYER_PREF + (i + 2), i < rows.size() ? rows.get(i).player : "");
            edit.putString(NAME_PREF + (i + 2), isFreeName(names.get(i)) ? "" : names.get(i));
        }
        edit.apply();
    }

    /** @return the players for the start command, without the owner of this phone */
    List<String> getPlayers() {
        ArrayList<String> players = new ArrayList<String>();
        for (Row row : rows)
            players.add(row.isPerson() ? StartGameFragment.PERSON_PREFIX + getName(row) : row.player);
        return players;
    }

    /** @return the name of a person: what was typed, without what can't be in a saved game */
    private String getName(Row row) {
        String name = row.name.getText().toString().replaceAll("[\\t\\n\\r|]", " ").trim();
        return name.isEmpty() ? getFreeName(row) : name;
    }

    /** @return a name for a person who hasn't typed one, which nobody else has: "Player 2", "Player 3" and so on */
    private String getFreeName(Row row) {
        for (int i = 2; ; i++) {
            String name = context.getString(R.string.player) + " " + i;
            boolean free = true;
            for (Row other : rows)
                free &= other == row || !other.isPerson() || !name.equalsIgnoreCase(other.name.getText().toString().trim());
            if (free)
                return name;
        }
    }

    /** @return whether a name is one of getFreeName(): it isn't kept, because it depends on the language and the others */
    private boolean isFreeName(String name) {
        for (int i = 2; i <= MAX_OTHERS + 1; i++) {
            if (name.equals(context.getString(R.string.player) + " " + i))
                return true;
        }
        return false;
    }

    /**
     * Every player needs a name of their own, so that the table and the statistics can tell them apart.
     * @return false if a name is taken, then its field shows that
     */
    boolean checkNames() {
        boolean others = false, network = false;
        for (Row row : rows) {
            others |= row.isPerson();
            network |= NetPlay.NETWORK_PLAYER.equals(row.player);
        }
        if (others && network) {
            // One person per phone in a network game: the others would see each other's cards here
            Toast.makeText(context, R.string.network_one_per_phone, Toast.LENGTH_LONG).show();
            return false;
        }
        ArrayList<String> taken = new ArrayList<String>();
        for (String player : StartGameFragment.PLAYERTYPES)
            taken.add(player.replace(" (AI)", "").toLowerCase(Locale.ROOT));
        taken.add(GameActivity.getOwnerName(context, others || network).toLowerCase(Locale.ROOT));
        for (Row row : rows) {
            if (!row.isPerson())
                continue;
            String name = getName(row).toLowerCase(Locale.ROOT);
            if (taken.contains(name)) {
                row.name.setError(context.getString(R.string.name_taken));
                row.name.requestFocus();
                return false;
            }
            taken.add(name);
        }
        return true;
    }

    private void showIcon(View row, int icon) {
        Drawable drawable = context.getResources().getDrawable(icon, context.getTheme()).mutate();
        drawable.setTint(CardView.getThemeColor(context, R.attr.accentColor));
        ((ImageView) row.findViewById(R.id.seatIcon)).setImageDrawable(drawable);
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}

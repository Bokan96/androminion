package com.mehtank.androminion.activities;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.TypedArray;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;

import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.StartGameFragment;
import com.mehtank.androminion.netplay.Frame;
import com.mehtank.androminion.netplay.HostSession;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * The host's lobby of a network game: shows how the others join (on this Wi-Fi, by address, or with the relay's code)
 * and who has joined. Start opens the game, with the names of the guests in the seats for people on other phones.
 *
 * To continue a saved network game, the lobby only lets in the people of that game (EXTRA_RESUME).
 */
public class HostLobbyActivity extends AppActivity implements HostSession.Listener {
    /** The names of the people on other phones of a saved game, which goes on once they have joined */
    public static final String EXTRA_RESUME = "resume";

    private ArrayList<String> command;
    private ArrayList<String> resume;
    private HostSession session;
    private TextView code;
    private Button share, start;
    private LinearLayout seatsView;
    /** Player 2 to 6 in order: the number of a seat for someone on another phone, or a computer player's label */
    private List<Object> others = new ArrayList<Object>();
    private boolean started;
    /** How many have joined, as the page shows it */
    private int joined;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lobby);
        setTitle(R.string.lobby_title);

        command = getIntent().getStringArrayListExtra("command");
        resume = getIntent().getStringArrayListExtra(EXTRA_RESUME);
        int seats = resume != null ? resume.size() : command == null ? 0 : NetPlay.countNetworkSeats(command);
        if (seats == 0) {
            finish();
            return;
        }
        numberSeats(seats);

        String hostName = GameActivity.getOwnerName(this, true);
        List<String> reserved = new ArrayList<String>();
        for (String player : StartGameFragment.PLAYERTYPES)
            reserved.add(player.replace(" (AI)", ""));
        try {
            session = NetPlay.startHosting(this, hostName, seats, reserved);
        } catch (IOException e) {
            Toast.makeText(this, getString(R.string.lobby_failed, e.getMessage()), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if (resume != null)
            session.setExpectedNames(resume);
        session.setListener(this);

        // On the same Wi-Fi the others' Join screen finds the game by itself; elsewhere they use the code
        ((TextView) findViewById(R.id.lobbyWifi)).setText(NetPlay.localAddress() == null ? getString(R.string.lobby_no_wifi)
                : getString(R.string.lobby_wifi, hostName));
        code = findViewById(R.id.lobbyCode);
        share = findViewById(R.id.lobbyShare);
        start = findViewById(R.id.lobbyStart);
        seatsView = findViewById(R.id.lobbySeats);
        findViewById(R.id.lobbyCancel).setOnClickListener(v -> cancel());
        start.setOnClickListener(v -> startGame());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                SoundEffects.back(HostLobbyActivity.this);
                cancel();
            }
        });

        if (NetPlay.relayUrl().isEmpty()) {
            code.setVisibility(View.GONE);
        } else {
            code.setText(R.string.lobby_code_making);
            new Thread(() -> {
                try {
                    String room = NetPlay.startRelay();
                    runOnUiThread(() -> showCode(room));
                } catch (IOException e) {
                    runOnUiThread(() -> code.setText(R.string.lobby_code_failed));
                }
            }, "Relay room").start();
        }

        // The notification that keeps the engine running needs this permission from Android 13 on
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 1);
        showSeats();
    }

    /**
     * Players 2 to 6 as on the start screen, player 1 being the host: the people on other phones, and the computer
     * players between them. A continued game knows only its people.
     */
    private void numberSeats(int seats) {
        others.clear();
        int seat = 0;
        if (command != null) {
            for (int i = 1; i < command.size(); i++) {
                String arg = command.get(i);
                if (arg.startsWith("-"))
                    continue;
                if (NetPlay.NETWORK_PLAYER.equals(arg))
                    others.add(seat++);
                else if (StartGameFragment.hasStrength(arg))
                    others.add(StartGameFragment.getStrengthLabel(arg));
                else if (com.vdom.core.Player.RANDOM_AI.equals(arg))
                    others.add(getString(R.string.random_players));
            }
        }
        while (seat < seats)
            others.add(seat++);
    }

    private void showCode(String room) {
        code.setText(getString(R.string.lobby_code, room));
        share.setVisibility(View.VISIBLE);
        share.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, getString(R.string.lobby_share_text, room, NetPlay.inviteLink(room)));
            startActivity(Intent.createChooser(send, getString(R.string.lobby_share)));
        });
    }

    /** A row per seat: who has joined, or that it waits */
    private void showSeats() {
        if (session == null)
            return;
        seatsView.removeAllViews();
        List<String> names = session.getGuestNames();
        int there = 0;
        for (String name : names)
            there += name != null ? 1 : 0;
        if (there > joined)
            SoundEffects.play(this, SoundEffects.Sound.JOIN);
        joined = there;
        addRow(getString(R.string.lobby_seat, 1, session.getHostName()), false);
        for (int player = 0; player < others.size(); player++) {
            Object other = others.get(player);
            if (other instanceof String) { // a computer player
                addRow(getString(R.string.lobby_seat, player + 2, other), false);
                continue;
            }
            int i = (Integer) other;
            String name = i < names.size() ? names.get(i) : null;
            String shown = name != null ? name : resume != null ? getString(R.string.lobby_waiting_for, resume.get(i))
                    : getString(R.string.lobby_waiting);
            addRow(getString(R.string.lobby_seat, player + 2, shown), name == null);
        }
        start.setEnabled(session.isFull());
    }

    private void addRow(String text, boolean muted) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(16);
        row.setPadding(0, dp(6), 0, dp(6));
        TypedArray colors = obtainStyledAttributes(new int[] { muted ? R.attr.tableMutedTextColor : R.attr.tableTextColor });
        row.setTextColor(colors.getColor(0, 0xFF888888));
        colors.recycle();
        seatsView.addView(row);
    }

    private int dp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void startGame() {
        if (session == null || !session.isFull())
            return;
        started = true;
        ArrayList<String> guests = new ArrayList<String>(session.getGuestNames());
        session.start();
        Intent game = new Intent(this, GameActivity.class).putStringArrayListExtra(NetPlay.EXTRA_GUESTS, guests);
        if (resume != null) {
            game.putExtra(GameActivity.EXTRA_CONTINUE, true);
        } else {
            ArrayList<String> finalCommand = new ArrayList<String>();
            Iterator<String> names = guests.iterator();
            for (String arg : command)
                finalCommand.add(NetPlay.NETWORK_PLAYER.equals(arg) ? StartGameFragment.PERSON_PREFIX + names.next() : arg);
            game.putStringArrayListExtra("command", finalCommand);
        }
        startActivity(game);
        finish();
    }

    private void cancel() {
        NetPlay.stopHosting(Frame.BYE_ENDED);
        NetPlay.hostingDone(this);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (session != null)
            session.removeListener(this);
        if (isFinishing() && !started && session != null && !session.isEnded()) {
            NetPlay.stopHosting(Frame.BYE_ENDED);
            NetPlay.hostingDone(this);
        }
        super.onDestroy();
    }

    @Override
    public void onLobbyChanged() {
        runOnUiThread(this::showSeats);
    }

    @Override
    public void onGuestLost(String name) {
    }

    @Override
    public void onGuestBack(String name) {
    }
}

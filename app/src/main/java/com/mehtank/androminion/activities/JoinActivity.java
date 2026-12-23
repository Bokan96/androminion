package com.mehtank.androminion.activities;

import java.io.IOException;
import java.util.LinkedHashMap;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.netplay.Frame;
import com.mehtank.androminion.netplay.GuestSession;
import com.mehtank.androminion.netplay.LanServer;
import com.mehtank.androminion.netplay.NetGames;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.netplay.Relay;
import com.mehtank.androminion.netplay.TcpLink;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * Joins a network game: one found on this Wi-Fi, one with the relay's code, or one at an address. Then it waits for
 * the host to start and opens the table as a guest.
 */
public class JoinActivity extends AppCompatActivity implements GuestSession.Listener, NetGames.Listener {
    private static final String PREF_NAME = "network_name";

    private NetGames.Discovery discovery;
    private final LinkedHashMap<String, NetGames.Game> games = new LinkedHashMap<String, NetGames.Game>();
    private EditText name, code, address;
    private TextView searching, statusText;
    private LinearLayout found, lobby;
    private View choices, status;
    private GuestSession session;
    private boolean openedGame;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join);
        setTitle(R.string.join_title);

        name = findViewById(R.id.joinName);
        code = findViewById(R.id.joinCode);
        address = findViewById(R.id.joinAddress);
        searching = findViewById(R.id.joinSearching);
        statusText = findViewById(R.id.joinStatusText);
        found = findViewById(R.id.joinFound);
        lobby = findViewById(R.id.joinLobby);
        choices = findViewById(R.id.joinChoices);
        status = findViewById(R.id.joinStatus);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        String last = prefs.getString(PREF_NAME, "");
        if (last.isEmpty()) {
            String profile = GameActivity.getOwnerName(this, true);
            if (!profile.equals(getString(R.string.player) + " 1"))
                last = profile;
        }
        name.setText(last);

        if (NetPlay.relayUrl().isEmpty())
            findViewById(R.id.joinCodeSection).setVisibility(View.GONE);
        findViewById(R.id.joinCodeButton).setOnClickListener(v -> joinWithCode());
        findViewById(R.id.joinAddressButton).setOnClickListener(v -> joinAtAddress());
        findViewById(R.id.joinBack).setOnClickListener(v -> leave());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                leave();
            }
        });

        discovery = NetGames.discover(this, this);
        showGames();
    }

    private void leave() {
        NetPlay.leaveGuest();
        session = null;
        finish();
    }

    @Override
    protected void onDestroy() {
        if (discovery != null)
            discovery.stop();
        if (isFinishing() && !openedGame && session != null)
            NetPlay.leaveGuest();
        super.onDestroy();
    }

    @Override
    public void onFound(NetGames.Game game) {
        games.put(game.key, game);
        showGames();
    }

    @Override
    public void onLost(String key) {
        games.remove(key);
        showGames();
    }

    /** A row per game found, with its Join button */
    private void showGames() {
        found.removeAllViews();
        searching.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
        for (final NetGames.Game game : games.values()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView label = new TextView(this);
            label.setText(getString(R.string.join_game_of, game.hostName));
            label.setTextSize(16);
            label.setTextColor(name.getCurrentTextColor());
            row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button join = new Button(this);
            join.setText(R.string.join_button);
            join.setOnClickListener(v -> join(() -> TcpLink.connect(game.address, game.port)));
            row.addView(join);
            found.addView(row);
        }
    }

    private void joinWithCode() {
        final String room = Relay.cleanCode(code.getText().toString());
        if (room == null) {
            code.setError(getString(R.string.join_bad_code));
            return;
        }
        join(() -> Relay.join(NetPlay.relayUrl(), room));
    }

    /** An address with or without its port, e.g. 192.168.1.20 or 192.168.1.20:47610 */
    private void joinAtAddress() {
        String typed = address.getText().toString().trim();
        if (typed.isEmpty()) {
            address.setError(getString(R.string.join_bad_address));
            return;
        }
        String host = typed;
        int port = LanServer.PREFERRED_PORT;
        int colon = typed.lastIndexOf(':');
        if (colon > 0) {
            try {
                port = Integer.parseInt(typed.substring(colon + 1));
                host = typed.substring(0, colon);
            } catch (NumberFormatException e) {
                address.setError(getString(R.string.join_bad_address));
                return;
            }
        }
        final String h = host;
        final int p = port;
        join(() -> TcpLink.connect(h, p));
    }

    private void join(GuestSession.Connector connector) {
        String player = name.getText().toString().replaceAll("[\\t\\n\\r|]", " ").trim();
        if (player.isEmpty()) {
            name.setError(getString(R.string.join_name_needed));
            name.requestFocus();
            return;
        }
        PreferenceManager.getDefaultSharedPreferences(this).edit().putString(PREF_NAME, player).apply();
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null)
            keyboard.hideSoftInputFromWindow(name.getWindowToken(), 0);

        choices.setVisibility(View.GONE);
        status.setVisibility(View.VISIBLE);
        statusText.setText(R.string.join_connecting);
        lobby.removeAllViews();
        final GuestSession joining = new GuestSession(player, NetPlay.version(this), connector);
        session = joining;
        joining.setListener(this);
        NetPlay.setGuest(joining);
        new Thread(() -> {
            try {
                joining.connect();
            } catch (IOException e) {
                runOnUiThread(() -> failed(getString(R.string.join_failed, e.getMessage())));
            }
        }, "Join").start();
    }

    private void failed(String message) {
        NetPlay.leaveGuest();
        session = null;
        statusText.setText(message);
        lobby.removeAllViews();
        choices.setVisibility(View.VISIBLE);
    }

    @Override
    public void onLobby(String hostName, String[] seats) {
        runOnUiThread(() -> {
            statusText.setText(getString(R.string.join_waiting, hostName));
            lobby.removeAllViews();
            addName(hostName);
            for (String seat : seats)
                addName(seat.isEmpty() ? getString(R.string.lobby_waiting) : seat);
        });
    }

    private void addName(String text) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(15);
        row.setTextColor(statusText.getCurrentTextColor());
        row.setPadding(0, 4, 0, 4);
        lobby.addView(row);
    }

    @Override
    public void onRefused(String reason) {
        int text = Frame.REFUSED_VERSION.equals(reason) ? R.string.join_refused_version
                : Frame.REFUSED_FULL.equals(reason) ? R.string.join_refused_full
                : Frame.REFUSED_STARTED.equals(reason) ? R.string.join_refused_started
                : Frame.REFUSED_NOT_IN_GAME.equals(reason) ? R.string.join_refused_not_in_game
                : R.string.join_refused_name;
        runOnUiThread(() -> failed(getString(text)));
    }

    @Override
    public void onGameStart() {
        runOnUiThread(() -> {
            if (isFinishing() || session == null)
                return;
            openedGame = true;
            startActivity(new Intent(this, GameActivity.class).putExtra(NetPlay.EXTRA_GUEST, true));
            finish();
        });
    }

    @Override
    public void onLinkLost() {
        runOnUiThread(() -> statusText.setText(R.string.network_lost));
    }

    @Override
    public void onLinkBack() {
        runOnUiThread(() -> {
            GuestSession g = session;
            if (g != null)
                statusText.setText(getString(R.string.join_waiting, g.getHostName()));
        });
    }

    @Override
    public void onEnded(String reason) {
        runOnUiThread(() -> failed(getString(GuestSession.ENDED_LOST.equals(reason) ? R.string.network_ended_lost
                : R.string.network_ended)));
    }
}

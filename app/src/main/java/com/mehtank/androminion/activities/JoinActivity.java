package com.mehtank.androminion.activities;

import java.io.IOException;
import java.util.LinkedHashMap;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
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
import com.mehtank.androminion.netplay.NetGames;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.netplay.Relay;
import com.mehtank.androminion.netplay.TcpLink;
import com.mehtank.androminion.server.GameNotifications;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * Joins a network game: one found on this Wi-Fi, or one with the relay's code, a word of 3 letters. Then it waits for
 * the host to start and opens the table as a guest.
 */
public class JoinActivity extends AppCompatActivity implements GuestSession.Listener, NetGames.Listener {
    private static final String PREF_NAME = "network_name";
    /** From an invitation, see InviteActivity: the code of the game to join */
    static final String EXTRA_CODE = "code";

    private NetGames.Discovery discovery;
    private final LinkedHashMap<String, NetGames.Game> games = new LinkedHashMap<String, NetGames.Game>();
    private EditText name, code;
    private TextView searching, statusText;
    private LinearLayout found, lobby;
    private View choices, status;
    private GuestSession session;
    private boolean openedGame;
    /** The host has started the game while this screen was in the background: the table opens when it is back */
    private boolean gameWaits;
    private boolean inFront;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join);
        setTitle(R.string.join_title);

        name = findViewById(R.id.joinName);
        code = findViewById(R.id.joinCode);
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
        findViewById(R.id.joinBack).setOnClickListener(v -> leave());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                SoundEffects.back(JoinActivity.this);
                leave();
            }
        });

        discovery = NetGames.discover(this, this);
        showGames();

        String invited = getIntent().getStringExtra(EXTRA_CODE);
        if (invited != null && !NetPlay.relayUrl().isEmpty()) {
            code.setText(invited);
            if (savedInstanceState == null && !last.isEmpty())
                joinWithCode();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        inFront = true;
        GameNotifications.hideWaiting(this);
        if (gameWaits)
            openGame();
    }

    @Override
    protected void onStop() {
        inFront = false;
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        NetPlay.showGuestNotification();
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
            Button join = new Button(this) {
                @Override
                public void playSoundEffect(int effect) {
                    if (!SoundEffects.click(getContext()))
                        super.playSoundEffect(effect);
                }
            };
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
        NetPlay.setGuest(this, joining);
        // For the notification that it's this person's turn; needed from Android 13 on
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 1);
        new Thread(() -> {
            try {
                joining.connect();
            } catch (IOException e) {
                runOnUiThread(() -> failed(getString(R.string.join_failed, e.getMessage())));
            }
        }, "Join").start();
    }

    private void failed(String message) {
        gameWaits = false;
        GameNotifications.hideWaiting(this);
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
            if (inFront) {
                openGame();
            } else { // Android doesn't let an app open a screen from the background
                gameWaits = true;
                GameNotifications.showWaiting(this, R.string.waiting_start);
            }
        });
    }

    private void openGame() {
        gameWaits = false;
        if (session == null)
            return;
        openedGame = true;
        startActivity(new Intent(this, GameActivity.class).putExtra(NetPlay.EXTRA_GUEST, true));
        finish();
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

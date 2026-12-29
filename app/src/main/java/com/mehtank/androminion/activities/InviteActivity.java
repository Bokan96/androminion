package com.mehtank.androminion.activities;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import com.mehtank.androminion.R;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.netplay.Relay;
import com.mehtank.androminion.util.ThemeSetter;

/**
 * Opens an invitation to a network game: the link that the lobby shares, https://(relay)/join/SUN, or androminion://join/SUN
 * from the relay's page. It has no screen of its own, but opens the Join page with the code, above the main menu. A game
 * on this phone is saved as always and can be continued later; a network game isn't left for an invitation.
 */
public class InviteActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeSetter.setLanguage(this);
        if (NetPlay.isPlaying()) {
            Toast.makeText(this, R.string.invite_in_game, Toast.LENGTH_LONG).show();
            Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (open != null)
                startActivity(open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } else {
            Uri link = getIntent().getData();
            String code = link == null || link.getLastPathSegment() == null ? null : Relay.cleanCode(link.getLastPathSegment());
            startActivities(new Intent[] {
                    new Intent(this, MenuActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK),
                    new Intent(this, JoinActivity.class).putExtra(JoinActivity.EXTRA_CODE, code) });
        }
        finish();
    }
}

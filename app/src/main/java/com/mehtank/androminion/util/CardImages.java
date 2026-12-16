package com.mehtank.androminion.util;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import android.content.Context;
import android.content.res.Configuration;

import com.vdom.comms.MyCard;

/**
 * Finds the images that were bundled with the app, see cardImages.dir in app/build.gradle.
 */
public class CardImages {
    private static Set<String> names;

    /** @return the name of the bundled image, or null if there is none */
    public static synchronized String find(Context context, MyCard card) {
        if (names == null) {
            try {
                names = new HashSet<String>(Arrays.asList(context.getAssets().list("cards")));
            } catch (IOException e) {
                names = new HashSet<String>();
            }
        }
        String name = card.originalSafeName.toLowerCase(Locale.US).replace(" ", "") + ".jpg";
        if (names.contains(name))
            return name;

        // Some piles are named differently inside the game, e.g. "VirtualKnight" for Knights
        int id = context.getResources().getIdentifier(card.originalSafeName + "_name", "string", context.getPackageName());
        if (names.isEmpty() || id == 0)
            return null;
        Configuration english = new Configuration(context.getResources().getConfiguration());
        english.setLocale(Locale.ENGLISH);
        name = context.createConfigurationContext(english).getString(id).toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "") + ".jpg";
        return names.contains(name) ? name : null;
    }
}

package com.mehtank.androminion.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import android.content.Context;

import com.vdom.core.Expansion;

/**
 * A few sentences about each expansion, for the presets. The texts are copyrighted like the card pictures, so they are
 * bundled in the same way, see cardImages.dir in app/build.gradle: expansion-texts.txt, and for other languages
 * for example expansion-texts-sr.txt. Each line has the name of an expansion, a tab and the text.
 */
public class ExpansionTexts {
    /** By language: the texts of its file, none if there is no such file */
    private static final Map<String, Map<String, String>> loaded = new HashMap<String, Map<String, String>>();

    /** @return the text in the language of the app, or else in English, or null if the app was built without it */
    public static String get(Context context, Expansion expansion) {
        String name = getName(expansion);
        String text = load(context, "-" + context.getResources().getConfiguration().locale.getLanguage()).get(name);
        return text != null ? text : load(context, "").get(name);
    }

    /** All editions of an expansion have the same text */
    private static String getName(Expansion expansion) {
        switch (expansion) {
            case Base2E:
            case BaseAll:
                return Expansion.Base.name();
            case Intrigue2E:
            case IntrigueAll:
                return Expansion.Intrigue.name();
            case Seaside2E:
            case SeasideAll:
                return Expansion.Seaside.name();
            case Prosperity2E:
            case ProsperityAll:
                return Expansion.Prosperity.name();
            case Hinterlands2E:
            case HinterlandsAll:
                return Expansion.Hinterlands.name();
            default:
                return expansion.name();
        }
    }

    private static synchronized Map<String, String> load(Context context, String language) {
        Map<String, String> texts = loaded.get(language);
        if (texts != null)
            return texts;
        texts = new HashMap<String, String>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                context.getAssets().open("cardinfo/expansion-texts" + language + ".txt"), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                int tab = line.indexOf('\t');
                if (tab > 0)
                    texts.put(line.substring(0, tab), line.substring(tab + 1));
            }
        } catch (IOException e) {
            // there is none for this language, or the app was built without them
        }
        loaded.put(language, texts);
        return texts;
    }
}

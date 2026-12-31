package com.mehtank.androminion.fragments;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.TwoStatePreference;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.CardDetailsPreference;
import com.mehtank.androminion.ui.CardStylePreference;
import com.mehtank.androminion.ui.FrameDrawable;
import com.mehtank.androminion.ui.TablePreference;
import com.mehtank.androminion.util.Achievements;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.GameOptions;
import com.mehtank.androminion.util.HapticFeedback;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.core.Expansion;

/**
 * One page of the settings: the list of all sections, or the settings of one section. All of them are in
 * res/xml/settings.xml.
 */
public class SettingsFragment extends PreferenceFragmentCompat {
    private static final String FOLDER = "pref_game_directory";
    private static final int MAX_WIDTH_DP = 640;
    private static final int EXPANSION_ICON_DP = 22;

    private final ActivityResultLauncher<Intent> folderChooser = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                Intent data = result.getData();
                setFolder(result.getResultCode() == Activity.RESULT_OK && data != null ? data.getData() : null);
            });

    /** @param section key of the section, or null for the list of all sections */
    public static SettingsFragment create(String section) {
        SettingsFragment fragment = new SettingsFragment();
        Bundle arguments = new Bundle();
        arguments.putString(ARG_PREFERENCE_ROOT, section);
        fragment.setArguments(arguments);
        return fragment;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.settings, rootKey);
        removeIconSpace(getPreferenceScreen());
        adjustStyles();
        addFlags();
        addExpansionIcons();

        // The screen that is open has to change, too
        for (String key : new String[] { "theme", "userlang" }) {
            Preference preference = findPreference(key);
            if (preference != null) {
                preference.setOnPreferenceChangeListener((p, value) -> {
                    getListView().post(() -> requireActivity().recreate());
                    return true;
                });
            }
        }

        EditTextPreference name = findPreference("name");
        if (name != null) {
            name.setOnPreferenceChangeListener((p, value) -> {
                String newName = value.toString().trim();
                if (!Achievements.isHumanPlayer(newName)) {
                    Toast.makeText(getContext(), R.string.name_pref_taken, Toast.LENGTH_LONG).show();
                    return false;
                }
                name.setText(newName.isEmpty() ? getString(R.string.you) : newName);
                return false; // it has been saved without the spaces
            });
        }

        Preference englishNames = findPreference("showenglishnames");
        if (englishNames != null)
            englishNames.setVisible(!ThemeSetter.isEnglish(requireContext()));

        // So that the player hears how loud it is
        for (String key : new String[] { "sound_effects", "sound_volume" }) {
            Preference preference = findPreference(key);
            if (preference != null && rootKey != null) {
                preference.setOnPreferenceChangeListener((p, value) -> {
                    getListView().post(() -> SoundEffects.play(requireContext(), SoundEffects.Sound.BUY));
                    return true;
                });
            }
        }

        Preference folder = findPreference(FOLDER);
        if (folder != null) {
            showFolder();
            folder.setOnPreferenceClickListener(p -> {
                chooseFolder();
                return true;
            });
        }
    }

    /** A small flag in front of each language */
    private void addFlags() {
        ListPreference languages = findPreference("userlang");
        if (languages == null)
            return;
        CharSequence[] names = languages.getEntries().clone();
        String[] flags = getResources().getStringArray(R.array.userlang_flags);
        for (int i = 0; i < names.length; i++)
            names[i] = flags[i] + "\u2002" + names[i];
        languages.setEntries(names);
    }

    /** The symbol of the expansion in front of its editions, of the edition that is chosen, and of the one with the Black Market */
    private void addExpansionIcons() {
        for (String key : new String[] { "base_set_edition", "intrigue_edition", "seaside_edition", "prosperity_edition", "hinterlands_edition" }) {
            ListPreference editions = findPreference(key);
            if (editions == null)
                return; // another page
            showExpansionIcon(editions, Expansion.valueOf(editions.getValue()));
            editions.setOnPreferenceChangeListener((p, value) -> {
                showExpansionIcon(p, Expansion.valueOf(value.toString()));
                return true;
            });
        }
        showExpansionIcon(findPreference("black_market_count"), Expansion.Promo);
        // These are on the same panel, so their texts are in line with the others
        for (String key : new String[] { "designer_changes", "old_rules" })
            findPreference(key).setIconSpaceReserved(findPreference("base_set_edition").getIcon() != null);
    }

    private void showExpansionIcon(Preference preference, Expansion expansion) {
        Drawable icon = ExpansionIcons.get(requireContext(), expansion, EXPANSION_ICON_DP);
        if (icon == null) // the app can be built without them
            return;
        icon.setTint(Panels.getColor(requireContext(), R.attr.accentColor));
        preference.setIcon(icon);
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference preference) {
        if (preference instanceof TablePreference)
            ((TablePreference) preference).showChoice();
        else
            super.onDisplayPreferenceDialog(preference);
    }

    private SharedPreferences getPreferences() {
        return getPreferenceManager().getSharedPreferences();
    }

    /** Only the sections have icons. The settings inside don't need the space for one. */
    private static void removeIconSpace(PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference preference = group.getPreference(i);
            if (preference.getIcon() == null)
                preference.setIconSpaceReserved(false);
            if (preference instanceof PreferenceGroup)
                removeIconSpace((PreferenceGroup) preference);
        }
    }

    /**
     * Condensed is no style of its own any more, but Minimal with the card icons, see CardView.getStyle(). The card
     * images aren't part of the source code, so the app can be built without them, and then there is no Images style.
     */
    private void adjustStyles() {
        ListPreference styles = findPreference("viewstyle");
        if (styles == null)
            return;
        boolean images = CardImages.isAvailable(requireContext());
        List<CharSequence> names = new ArrayList<>(Arrays.asList(styles.getEntries()));
        List<CharSequence> keys = new ArrayList<>(Arrays.asList(styles.getEntryValues()));
        for (String hidden : images ? new String[] { "viewstyle-condensed" } : new String[] { "viewstyle-condensed", "viewstyle-images" }) {
            int index = keys.indexOf(hidden);
            names.remove(index);
            keys.remove(index);
        }
        styles.setEntries(names.toArray(new CharSequence[0]));
        styles.setEntryValues(keys.toArray(new CharSequence[0]));
        if (!keys.contains(styles.getValue())) { // that's how the cards look without images
            getPreferences().edit().putBoolean("minimal_icons", true).apply();
            styles.setValue("viewstyle-minimal");
        }

        adjustDetails();
        showStyleOptions(styles, styles.getValue(), getPreferences().getBoolean("one_line_names", false));
        styles.setOnPreferenceChangeListener((p, value) -> {
            showStyleOptions(styles, value.toString(), getPreferences().getBoolean("one_line_names", false));
            showStyleExamples(styles);
            return true;
        });
        Preference oneLine = findPreference("one_line_names");
        oneLine.setOnPreferenceChangeListener((p, value) -> {
            showStyleOptions(styles, styles.getValue(), (Boolean) value);
            showStyleExamples(styles);
            return true;
        });
        for (String key : new String[] { "minimal_icons", "scroll_names", "type_strip" }) {
            findPreference(key).setOnPreferenceChangeListener((p, value) -> {
                showStyleExamples(styles);
                return true;
            });
        }
    }

    /**
     * Only the options of the chosen card style are shown, under its name, and Scrolling names only with names on one
     * line. The style with the rules has none.
     */
    private void showStyleOptions(ListPreference styles, String style, boolean oneLine) {
        boolean minimal = "viewstyle-minimal".equals(style);
        boolean images = "viewstyle-images".equals(style);
        Preference options = findPreference("style_options");
        int index = styles.findIndexOfValue(style);
        options.setVisible(minimal || images);
        if (index >= 0)
            options.setTitle(getString(R.string.style_options_title, styles.getEntries()[index]));
        findPreference("minimal_icons").setVisible(minimal);
        findPreference("one_line_names").setVisible(minimal || images);
        findPreference("scroll_names").setVisible((minimal || images) && oneLine);
        findPreference("pan_pictures").setVisible(images);
        findPreference("hand_icons").setVisible(images);
        findPreference("basic_icons").setVisible(images);
    }

    /** The examples of the styles show an option once it is saved, after its change listener */
    private void showStyleExamples(ListPreference styles) {
        getListView().post(() -> {
            ((CardStylePreference) styles).refresh();
            this.<CardDetailsPreference>findPreference("showimages").refresh();
        });
    }

    /** The images are in English. Only in other languages they can have their texts translated, see TranslatedCard. */
    private void adjustDetails() {
        ListPreference details = findPreference("showimages");
        if (!ThemeSetter.isEnglish(requireContext()) && CardImages.isAvailable(requireContext()))
            return;
        details.setEntries(Arrays.copyOf(details.getEntries(), 2));
        details.setEntryValues(Arrays.copyOf(details.getEntryValues(), 2));
        if (CardDetailsPreference.TRANSLATED.equals(details.getValue()))
            details.setValue(CardDetailsPreference.IMAGE);
    }

    @Override
    public void onStart() {
        super.onStart();
        requireActivity().setTitle(getPreferenceScreen().getTitle());
        if (getPreferenceScreen().getKey() == null) // only the sections have one
            showSummaries();
    }

    @Override
    public boolean onPreferenceTreeClick(@NonNull Preference preference) {
        boolean isOff = preference instanceof TwoStatePreference && !((TwoStatePreference) preference).isChecked();
        if ("sound_effects".equals(preference.getKey())) {
            // this one has the sound for the volume
        } else if (isOff) {
            SoundEffects.back(requireContext());
        } else {
            SoundEffects.click(requireContext());
        }
        return super.onPreferenceTreeClick(preference);
    }

    // ------------------------------------------------------------------ the list of sections

    private void showSummaries() {
        SharedPreferences prefs = getPreferences();
        EditTextPreference name = findPreference("name");
        setSummary("section_profile", join(name.getText(), getEntry("userlang")));
        setSummary("section_appearance", join(getEntry("theme"), getEntry("viewstyle")));
        setSummary("section_sound", join(
                prefs.getBoolean("sound_effects", true) ? getString(R.string.settings_sound_on, prefs.getInt("sound_volume", 70)) : getString(R.string.settings_sound_off),
                getString(HapticFeedback.isOn(requireContext()) ? R.string.settings_vibration_is_on : R.string.settings_vibration_is_off)));

        setSummary("section_advanced", getString(GameOptions.isTesting(requireContext()) ? R.string.settings_test_on : R.string.settings_advanced_summary));
    }

    private void setSummary(String section, String text) {
        findPreference(section).setSummary(text);
    }

    private CharSequence getEntry(String key) {
        return ((ListPreference) findPreference(key)).getEntry();
    }

    private static String join(CharSequence a, CharSequence b) {
        return a + " \u00b7 " + b;
    }

    // ------------------------------------------------------------------ the folder for images

    private void chooseFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        folderChooser.launch(intent);
    }

    /** @param folder null if the player didn't choose one */
    private void setFolder(Uri folder) {
        if (folder != null) {
            requireContext().getContentResolver().takePersistableUriPermission(folder,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getPreferences().edit().putString(FOLDER, folder.toString()).apply();

            // Keeps the card images in the folder out of the gallery
            DocumentFile directory = DocumentFile.fromTreeUri(requireContext(), folder);
            if (directory != null && directory.canWrite() && directory.findFile(".nomedia") == null)
                directory.createFile("application/octet-stream", ".nomedia");
        }
        showFolder();
    }

    private void showFolder() {
        Preference preference = findPreference(FOLDER);
        String folder = getPreferences().getString(FOLDER, null);
        if (preference == null || folder == null)
            return; // then it says what the folder is for
        String path = Uri.parse(folder).getLastPathSegment(); // for example "primary:Documents/Dominion"
        preference.setSummary(path == null ? folder : path.substring(path.indexOf(':') + 1));
    }

    // ------------------------------------------------------------------ how it looks

    @NonNull
    @Override
    public RecyclerView onCreateRecyclerView(@NonNull LayoutInflater inflater, @NonNull ViewGroup parent, Bundle savedInstanceState) {
        RecyclerView list = super.onCreateRecyclerView(inflater, parent, savedInstanceState);
        float density = getResources().getDisplayMetrics().density;
        int side = Math.max(getResources().getDimensionPixelSize(R.dimen.page_side_padding),
                Math.round((getResources().getConfiguration().screenWidthDp - MAX_WIDTH_DP) / 2f * density));
        list.setPadding(side, 0, side, Math.round(16 * density));
        list.setClipToPadding(false);
        list.addItemDecoration(new Panels(list));
        list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View row) { // not the sound of the phone as well, see onPreferenceTreeClick()
                row.setSoundEffectsEnabled(!SoundEffects.isOn(row.getContext()));
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View row) {
            }
        });
        return list;
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setDivider(null);
    }

    /** Puts the settings that belong together on a panel, like the sections of the new game screen: with round corners or with a frame. */
    private static class Panels extends RecyclerView.ItemDecoration {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private final Path path = new Path();
        private final RectF rect = new RectF();
        /** Or null before Android 7.0, see ThemeSetter */
        private final Drawable frame;

        Panels(View view) {
            density = view.getResources().getDisplayMetrics().density;
            fill.setColor(getColor(view.getContext(), R.attr.panelColor));
            line.setColor(getColor(view.getContext(), R.attr.tileBorderColor));
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(density);
            TypedValue box = new TypedValue();
            view.getContext().getTheme().resolveAttribute(R.attr.boxBackground, box, true);
            Drawable background = ContextCompat.getDrawable(view.getContext(), box.resourceId);
            frame = background instanceof FrameDrawable ? background : null;
        }

        private static int getColor(Context context, int attribute) {
            TypedValue value = new TypedValue();
            context.getTheme().resolveAttribute(attribute, value, true);
            return value.data;
        }

        /** @return whether there is a setting at this position, and not a heading or the end of the list */
        private static boolean isSetting(RecyclerView list, int position) {
            RecyclerView.Adapter<?> adapter = list.getAdapter();
            return adapter instanceof PreferenceGroupAdapter && position >= 0 && position < adapter.getItemCount()
                    && !(((PreferenceGroupAdapter) adapter).getItem(position) instanceof PreferenceCategory);
        }

        @Override
        public void getItemOffsets(@NonNull Rect out, @NonNull View view, @NonNull RecyclerView list, @NonNull RecyclerView.State state) {
            if (list.getChildAdapterPosition(view) == 0 && isSetting(list, 0))
                out.top = Math.round(12 * density);
        }

        @Override
        public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView list, @NonNull RecyclerView.State state) {
            float radius = 12 * density;
            float panelTop = 0;
            boolean hasTop = true;
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                int position = list.getChildAdapterPosition(row);
                if (!isSetting(list, position))
                    continue;
                // Settings that depend on another one which is off
                row.setAlpha(((PreferenceGroupAdapter) list.getAdapter()).getItem(position).isEnabled() ? 1 : 0.5f);
                boolean first = !isSetting(list, position - 1);
                boolean last = !isSetting(list, position + 1);

                rect.set(row.getLeft(), row.getTop() + row.getTranslationY(), row.getRight(), row.getBottom() + row.getTranslationY());
                if (frame != null) {
                    if (first || i == 0) {
                        panelTop = rect.top;
                        hasTop = first;
                    }
                    if (last || i == list.getChildCount() - 1)
                        drawFrame(canvas, panelTop, hasTop, last);
                    continue;
                }
                float top = first ? radius : 0;
                float bottom = last ? radius : 0;
                path.reset();
                path.addRoundRect(rect, new float[] { top, top, top, top, bottom, bottom, bottom, bottom }, Path.Direction.CW);
                canvas.drawPath(path, fill);
                canvas.drawPath(path, line);
            }
            if (frame != null)
                drawLines(canvas, list);
        }

        /** Between the settings of a panel */
        private void drawLines(Canvas canvas, RecyclerView list) {
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                int position = list.getChildAdapterPosition(row);
                float y = row.getTop() + row.getTranslationY();
                if (isSetting(list, position) && isSetting(list, position - 1))
                    canvas.drawLine(row.getLeft() + 3 * density, y, row.getRight() - 3 * density, y, line);
            }
        }

        /** Around the rows down to the one in "rect". The panel goes on outside of the screen if it begins or ends there. */
        private void drawFrame(Canvas canvas, float top, boolean hasTop, boolean hasBottom) {
            int more = Math.round(50 * density);
            frame.setBounds(Math.round(rect.left), Math.round(top) - (hasTop ? 0 : more), Math.round(rect.right), Math.round(rect.bottom) + (hasBottom ? 0 : more));
            frame.draw(canvas);
        }
    }
}

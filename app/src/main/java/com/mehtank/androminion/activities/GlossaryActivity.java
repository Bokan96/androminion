package com.mehtank.androminion.activities;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.LabelFormatter;
import com.google.android.material.slider.RangeSlider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.GlossaryFragment;
import com.mehtank.androminion.ui.GlossaryList;
import com.mehtank.androminion.ui.NumberView;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.CardStatus;
import com.mehtank.androminion.util.Editions;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.api.Card;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.Type;

/**
 * Shows all cards of the game, with a tab for each expansion. A search, or the filters for cost, type, status, pictures
 * and expansion, show the matching cards of all expansions instead.
 */
public class GlossaryActivity extends AppActivity {
    /** The types that the filters always show. The others come after a tap, if they have at least MIN_CARDS cards. */
    private static final List<Type> COMMON_TYPES = Arrays.asList(Type.Action, Type.Attack, Type.Treasure, Type.Event, Type.Duration,
            Type.Victory, Type.Reaction);
    private static final int MIN_CARDS = 3;
    private static final int MAX_COST = GlossaryList.Filter.MAX_COST;

    private final List<Expansion> expansions = new ArrayList<Expansion>();
    /** The types in the filters: the common ones, then the others, those that most cards have first */
    private final List<Type> types = new ArrayList<Type>();
    /** The expansions of the cards of each type; null is a basic card */
    private final Map<Type, Set<Expansion>> typeExpansions = new EnumMap<Type, Set<Expansion>>(Type.class);
    private final GlossaryList.Filter filter = new GlossaryList.Filter();
    /** The cards of all expansions, made when they are first searched */
    private List<List<GlossaryList.Item>> allItems;
    private List<String> titles;

    private EditText search;
    private TextView filterButton, sortButton, resultCount;
    private SwitchCompat groupResults;
    /** How the cards are sorted, see setUpSort() */
    private GlossaryList.Sort sort;
    private View clear, tabs, pager, results, resultBar, noResults;
    private RecyclerView resultList;

    private final OnBackPressedCallback clearOnBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            SoundEffects.back(GlossaryActivity.this);
            clearSearch();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        Strings.initContext(this);
        setContentView(R.layout.activity_glossary);

        // null stands for the basic cards, which don't belong to an expansion
        expansions.add(null);
        for (Expansion expansion : Expansion.values()) {
            // The cards of all editions belong to the first one
            if (!expansion.isAggregate() && Editions.getFirst(expansion) == expansion)
                expansions.add(expansion);
        }

        ViewPager2 viewPager = findViewById(R.id.viewpager);
        viewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                return GlossaryFragment.create(expansions.get(position));
            }

            @Override
            public int getItemCount() {
                return expansions.size();
            }
        });
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                GlossaryList.loadFirst(expansions.get(position));
            }
        });
        TabLayout tabLayout = findViewById(R.id.tablayout);
        tabLayout.setTabIconTint(tabLayout.getTabTextColors()); // the symbols in the colours of the names
        // A tapped tab shows its page at once: scrolling to one far away could end on the first page while cards were loading
        new TabLayoutMediator(tabLayout, viewPager, true, false, (tab, position) -> {
            tab.setText(getTitle(expansions.get(position)));
            SoundEffects.setOnClickListener(tab.view, null);
            Drawable icon = getIcon(expansions.get(position), 18);
            if (icon != null)
                tab.setIcon(icon);
        }).attach();
        tabs = tabLayout;
        pager = viewPager;

        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setDisplayHomeAsUpEnabled(true);
            bar.setTitle(R.string.glossary_menu);
        }

        results = findViewById(R.id.results);
        resultList = findViewById(R.id.resultList);
        noResults = findViewById(R.id.noResults);
        resultBar = findViewById(R.id.resultBar);
        resultCount = findViewById(R.id.resultCount);
        groupResults = findViewById(R.id.groupResults);
        groupResults.setChecked(GlossaryList.isGrouped(this));
        groupResults.setOnCheckedChangeListener((b, checked) -> {
            GlossaryList.setGrouped(this, checked);
            update();
        });
        setUpSearch();
        setUpFilters();
        setUpSort();
        getOnBackPressedDispatcher().addCallback(this, clearOnBack);
    }

    private String getTitle(Expansion expansion) {
        return expansion == null ? getString(R.string.glossary_basic) : Strings.getExpansionName(expansion);
    }

    private void setUpSearch() {
        search = findViewById(R.id.search);
        clear = findViewById(R.id.clearSearch);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter.query = s.toString();
                update();
            }
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEARCH)
                return false;
            hideKeyboard();
            return true;
        });
        clear.setOnClickListener(v -> search.setText(""));
    }

    private void setUpFilters() {
        final Map<Type, Integer> numbers = new EnumMap<Type, Integer>(Type.class);
        Set<String> names = new HashSet<String>();
        for (Card card : Cards.cardNameToCard.values()) {
            if (!GlossaryList.isReal(card) || !names.add(card.getName()))
                continue;
            for (Type type : Type.values()) {
                if (!card.is(type))
                    continue;
                Integer number = numbers.get(type);
                numbers.put(type, number == null ? 1 : number + 1);
                if (number == null)
                    typeExpansions.put(type, new HashSet<Expansion>());
                typeExpansions.get(type).add(card.getExpansion());
            }
        }
        for (Type type : numbers.keySet()) {
            if (numbers.get(type) >= MIN_CARDS && !COMMON_TYPES.contains(type))
                types.add(type);
        }
        final Collator collator = Collator.getInstance();
        Collections.sort(types, (a, b) -> {
            int result = numbers.get(b).compareTo(numbers.get(a));
            return result != 0 ? result : collator.compare(Strings.getTypeName(a), Strings.getTypeName(b));
        });
        types.addAll(0, COMMON_TYPES);

        filterButton = findViewById(R.id.filterButton);
        filterButton.setOnClickListener(v -> showFilters());
        showFilterButton();
    }

    /**
     * The cards are sorted by name, by type or by cost; a tap on the button goes on to the next, in the tabs and in
     * the results of a search. The glossary remembers it.
     */
    private void setUpSort() {
        sort = GlossaryList.getSort(this);
        sortButton = findViewById(R.id.sortButton);
        TextViewCompat.setCompoundDrawableTintList(sortButton, ColorStateList.valueOf(getThemeColor(R.attr.tableTextColor)));
        // As wide as the longest name, so that the search field doesn't change its width
        float widest = 0;
        for (int name : SORT_NAMES)
            widest = Math.max(widest, sortButton.getPaint().measureText(getString(name)));
        Drawable icon = sortButton.getCompoundDrawables()[0];
        sortButton.setMinWidth((int) Math.ceil(widest) + sortButton.getPaddingLeft() + sortButton.getPaddingRight()
                + sortButton.getCompoundDrawablePadding() + (icon != null ? icon.getIntrinsicWidth() : 0));
        showSortButton();
        sortButton.setOnClickListener(v -> {
            sort = sort.next();
            GlossaryList.setSort(this, sort);
            showSortButton();
            if (allItems != null) {
                for (List<GlossaryList.Item> items : allItems)
                    GlossaryList.sort(items, sort);
            }
            for (Fragment fragment : getSupportFragmentManager().getFragments()) {
                if (fragment instanceof GlossaryFragment)
                    ((GlossaryFragment) fragment).sort(sort);
            }
            update();
        });
    }

    private static final int[] SORT_NAMES = { R.string.glossary_sort_name, R.string.glossary_sort_type, R.string.glossary_sort_cost };

    private void showSortButton() {
        String name = getString(SORT_NAMES[sort.ordinal()]);
        sortButton.setText(name);
        sortButton.setContentDescription(getString(R.string.glossary_sort, name));
    }

    /** The button says how many filters are set, in the accent colour */
    private void showFilterButton() {
        int count = filter.countFilters();
        String name = getString(R.string.glossary_filters);
        filterButton.setText(count == 0 ? name : name + " · " + count);
        int color = getThemeColor(count == 0 ? R.attr.tableTextColor : R.attr.accentColor);
        filterButton.setTextColor(color);
        TextViewCompat.setCompoundDrawableTintList(filterButton, ColorStateList.valueOf(color));
    }

    /** The filters for cost, type, status, pictures and expansion. They only change the glossary when they are confirmed. */
    private void showFilters() {
        hideKeyboard();
        final GlossaryList.Filter edit = filter.copy();
        View view = getLayoutInflater().inflate(R.layout.dialog_glossary_filters, null);
        final RangeSlider slider = view.findViewById(R.id.costSlider);
        final ChipGroup typeChips = view.findViewById(R.id.typeChips);
        ChipGroup statusChips = view.findViewById(R.id.statusChips);
        ChipGroup artChips = view.findViewById(R.id.artChips);
        ChipGroup expansionChips = view.findViewById(R.id.expansionChips);
        final SwitchCompat group = view.findViewById(R.id.groupSwitch);
        group.setChecked(groupResults.isChecked());
        final SwitchCompat editions = view.findViewById(R.id.editionSwitch);
        editions.setChecked(GlossaryList.isGroupedByEdition(this));
        final Button show = view.findViewById(R.id.show);
        final List<Chip> chips = new ArrayList<Chip>();

        // Back, or a tap next to it, closes it without a change
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(view).setOnCancelListener(d -> SoundEffects.back(this)).create();
        show.setOnClickListener(v -> {
            filter.setFilters(edit);
            showFilterButton();
            groupByEdition(editions.isChecked());
            groupResults.setChecked(group.isChecked());
            update();
            dialog.dismiss();
        });
        final Runnable refresh = () -> {
            group.setEnabled(!edit.isEmpty());
            int count = countMatches(edit);
            show.setText(getResources().getQuantityString(R.plurals.glossary_show_cards, count, count));
            show.setEnabled(count > 0);
        };

        styleSlider(slider);
        showCosts(slider, edit);
        slider.setValues((float) edit.minCost, (float) edit.maxCost);
        slider.addOnChangeListener((s, value, fromUser) -> {
            List<Float> values = s.getValues();
            edit.minCost = Math.round(values.get(0));
            edit.maxCost = Math.round(values.get(1));
            showCosts(s, edit);
            refresh.run();
        });
        final List<Chip> rareTypes = new ArrayList<Chip>();
        boolean showRare = false;
        for (final Type type : types) {
            Chip chip = addChip(typeChips, Strings.getTypeName(type), edit.types.contains(type), (b, checked) -> {
                if (checked)
                    edit.types.add(type);
                else
                    edit.types.remove(type);
                refresh.run();
            });
            showOnlyExpansion(chip, typeExpansions.get(type));
            chips.add(chip);
            if (!COMMON_TYPES.contains(type)) {
                rareTypes.add(chip);
                showRare |= chip.isChecked();
            }
        }
        if (!showRare && !rareTypes.isEmpty()) {
            for (Chip chip : rareTypes)
                chip.setVisibility(View.GONE);
            final Chip more = addChip(typeChips, getString(R.string.glossary_more_types, rareTypes.size()), false, null);
            more.setCheckable(false);
            more.setChipStrokeWidth(0);
            more.setTextColor(getThemeColor(R.attr.accentColor));
            more.setOnClickListener(v -> {
                typeChips.removeView(more);
                for (Chip chip : rareTypes)
                    chip.setVisibility(View.VISIBLE);
            });
        }
        for (final CardStatus status : CardStatus.values()) {
            chips.add(addChip(statusChips, getString(STATUS_NAMES[status.ordinal()]), edit.status.contains(status), (b, checked) -> {
                if (checked)
                    edit.status.add(status);
                else
                    edit.status.remove(status);
                refresh.run();
            }));
        }
        makeAllItems();
        Set<CardImages.Kind> kinds = GlossaryList.getArtKinds(allItems);
        for (final CardImages.Kind art : kinds) {
            chips.add(addChip(artChips, getString(ART_NAMES[art.ordinal()]), edit.art.contains(art), (b, checked) -> {
                if (checked)
                    edit.art.add(art);
                else
                    edit.art.remove(art);
                refresh.run();
            }));
        }
        if (kinds.isEmpty())
            view.findViewById(R.id.artHeading).setVisibility(View.GONE);
        for (final Expansion expansion : expansions) {
            Chip chip = addChip(expansionChips, getTitle(expansion), edit.expansions.contains(expansion), (b, checked) -> {
                if (checked)
                    edit.expansions.add(expansion);
                else
                    edit.expansions.remove(expansion);
                refresh.run();
            });
            showIcon(chip, expansion);
            chips.add(chip);
        }

        view.findViewById(R.id.reset).setOnClickListener(v -> { // keeps the dialog open
            for (Chip chip : chips)
                chip.setChecked(false);
            edit.clearFilters();
            slider.setValues(0f, (float) MAX_COST);
            refresh.run();
        });
        refresh.run();
        dialog.show();
    }

    /** The cards in the tabs and in the results get a heading for each edition, or lose them again. */
    private void groupByEdition(boolean grouped) {
        if (grouped == GlossaryList.isGroupedByEdition(this))
            return;
        GlossaryList.setGroupedByEdition(this, grouped);
        allItems = null;
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment instanceof GlossaryFragment)
                ((GlossaryFragment) fragment).showCards();
        }
    }

    /** The ends of the scale are coins with the costs on them, as on the cards. */
    private void showCosts(RangeSlider slider, GlossaryList.Filter edit) {
        slider.setCustomThumbDrawablesForValues(NumberView.makeCoin(this, costLabel(edit.minCost), COIN_DP),
                NumberView.makeCoin(this, costLabel(edit.maxCost), COIN_DP));
    }

    private static final int COIN_DP = 34;

    private static final int[] STATUS_NAMES = { R.string.glossary_removed, R.string.glossary_not_playable };
    private static final int[] ART_NAMES = { R.string.glossary_art_new, R.string.glossary_art_old, R.string.glossary_art_upscaled };

    /** The symbol of an expansion in front of the name of a filter */
    private void showIcon(Chip chip, Expansion expansion) {
        Drawable icon = getIcon(expansion, 16);
        if (icon == null)
            return;
        int[][] states = { { android.R.attr.state_checked }, {} };
        chip.setChipIcon(icon);
        chip.setChipIconTint(new ColorStateList(states, new int[] { onColor(getThemeColor(R.attr.accentColor)), getThemeColor(R.attr.tableTextColor) }));
        chip.setChipIconSize(icon.getIntrinsicHeight());
        chip.setChipIconVisible(true);
    }

    /** A filter for cards that only one expansion has gets its symbol */
    private void showOnlyExpansion(Chip chip, Set<Expansion> expansions) {
        if (expansions.size() == 1)
            showIcon(chip, expansions.iterator().next());
    }

    /** @return the symbol of an expansion: the second edition for Base and Intrigue, whose tabs hold both editions */
    private Drawable getIcon(Expansion expansion, float heightDp) {
        Expansion shown = expansion == Expansion.Base ? Expansion.Base2E : expansion == Expansion.Intrigue ? Expansion.Intrigue2E : expansion;
        return ExpansionIcons.get(this, shown, heightDp);
    }

    private String costLabel(int cost) {
        return cost == MAX_COST ? cost + "+" : String.valueOf(cost);
    }

    /** @return how many cards a filter finds, together with the text of the search */
    private int countMatches(GlossaryList.Filter f) {
        makeAllItems();
        return GlossaryList.countCards(GlossaryList.search(this, allItems, titles, expansions, f, null));
    }

    private Chip addChip(ChipGroup group, String text, boolean checked, CompoundButton.OnCheckedChangeListener listener) {
        int accent = getThemeColor(R.attr.accentColor);
        int[][] states = { { android.R.attr.state_checked }, {} };
        Chip chip = new Chip(this) {
            @Override
            public void playSoundEffect(int effect) {
                if (!SoundEffects.click(this))
                    super.playSoundEffect(effect);
            }
        };
        chip.setText(text);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChecked(checked);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipBackgroundColor(new ColorStateList(states, new int[] { accent, Color.TRANSPARENT }));
        chip.setChipStrokeColor(new ColorStateList(states, new int[] { accent, getThemeColor(R.attr.tableMutedTextColor) }));
        chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
        chip.setTextColor(new ColorStateList(states, new int[] { onColor(accent), getThemeColor(R.attr.tableTextColor) }));
        chip.setOnCheckedChangeListener(listener);
        group.addView(chip);
        return chip;
    }

    private void styleSlider(RangeSlider slider) {
        int accent = getThemeColor(R.attr.accentColor), muted = getThemeColor(R.attr.tableMutedTextColor);
        slider.setLabelBehavior(LabelFormatter.LABEL_GONE);
        slider.setThumbRadius(Math.round(COIN_DP * getResources().getDisplayMetrics().density / 2));
        slider.setTrackActiveTintList(ColorStateList.valueOf(accent));
        slider.setTrackInactiveTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(muted, 0x66)));
        slider.setTickActiveTintList(ColorStateList.valueOf(onColor(accent)));
        slider.setTickInactiveTintList(ColorStateList.valueOf(muted));
        slider.setHaloTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 0x40)));
    }

    /** @return text colour that can be read on this colour */
    private static int onColor(int color) {
        return ColorUtils.calculateLuminance(color) > 0.45 ? 0xFF1E1A16 : Color.WHITE;
    }

    private int getThemeColor(int attr) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private void makeAllItems() {
        if (allItems != null)
            return;
        allItems = new ArrayList<List<GlossaryList.Item>>();
        titles = new ArrayList<String>();
        for (Expansion expansion : expansions) {
            allItems.add(GlossaryList.getItems(this, expansion));
            titles.add(getTitle(expansion));
        }
    }

    /** Shows the tabs, or the cards that match the search and the filters. */
    private void update() {
        boolean searching = !filter.isEmpty();
        clear.setVisibility(search.getText().length() > 0 ? View.VISIBLE : View.GONE);
        tabs.setVisibility(searching ? View.GONE : View.VISIBLE);
        pager.setVisibility(searching ? View.GONE : View.VISIBLE);
        results.setVisibility(searching ? View.VISIBLE : View.GONE);
        clearOnBack.setEnabled(searching);
        if (!searching)
            return;

        makeAllItems();
        List<GlossaryList.Item> found = GlossaryList.search(this, allItems, titles, expansions, filter,
                groupResults.isChecked() ? null : sort);
        GlossaryList.show(resultList, found);
        int count = GlossaryList.countCards(found);
        resultCount.setText(getResources().getQuantityString(R.plurals.glossary_cards, count, count));
        resultBar.setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
        resultList.setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
        noResults.setVisibility(found.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Back clears the search and the filters. */
    private void clearSearch() {
        filter.clearFilters();
        showFilterButton();
        search.setText(""); // updates the list
        update();
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    @Override
    public boolean onSupportNavigateUp() {
        SoundEffects.back(this);
        finish();
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
    }
}

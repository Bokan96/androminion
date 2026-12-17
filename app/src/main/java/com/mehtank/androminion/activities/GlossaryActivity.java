package com.mehtank.androminion.activities;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.GlossaryFragment;
import com.mehtank.androminion.ui.GlossaryList;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.core.Expansion;
import com.vdom.core.Type;

/**
 * Shows all cards of the game, with a tab for each expansion. A search and two filters show the matching cards
 * of all expansions instead.
 */
public class GlossaryActivity extends AppCompatActivity {
    /** The types in the filter: the usual ones first, the others follow in alphabetical order */
    private static final List<Type> COMMON_TYPES = Arrays.asList(Type.Action, Type.Attack, Type.Reaction, Type.Treasure,
            Type.Victory, Type.Curse, Type.Duration, Type.Night, Type.Reserve, Type.Command);

    private final List<Expansion> expansions = new ArrayList<Expansion>();
    private final List<Type> types = new ArrayList<Type>();
    private final GlossaryList.Filter filter = new GlossaryList.Filter();
    /** The cards of all expansions, made when they are first searched */
    private List<List<GlossaryList.Item>> allItems;
    private List<String> titles;

    private EditText search;
    private View clear, tabs, pager, results, noResults;
    private Spinner costFilter, typeFilter;
    private RecyclerView resultList;

    private final OnBackPressedCallback clearOnBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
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
            boolean isEdition = expansion == Expansion.Base2E || expansion == Expansion.Intrigue2E;
            if (!expansion.isAggregate() && !isEdition)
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
        TabLayout tabLayout = findViewById(R.id.tablayout);
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> tab.setText(getTitle(expansions.get(position)))).attach();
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
        setUpSearch();
        setUpFilters();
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
        List<String> costs = new ArrayList<String>();
        costs.add(getString(R.string.glossary_any_cost));
        costs.add(getString(R.string.glossary_cost_at_most, 2));
        for (int cost = 3; cost <= 6; cost++)
            costs.add(String.valueOf(cost));
        costs.add(getString(R.string.glossary_cost_at_least, 7));
        costs.add(getString(R.string.glossary_cost_potion));
        costs.add(getString(R.string.glossary_cost_debt));
        costFilter = findViewById(R.id.costFilter);
        costFilter.setAdapter(new FilterAdapter(this, costs, getString(R.string.glossary_cost), true));
        costFilter.setOnItemSelectedListener(new Selected() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                filter.cost = GlossaryList.CostFilter.values()[position];
                update();
            }
        });

        types.addAll(COMMON_TYPES);
        List<Type> others = new ArrayList<Type>();
        for (Type type : Type.values()) {
            if (!COMMON_TYPES.contains(type))
                others.add(type);
        }
        final Collator collator = Collator.getInstance();
        Collections.sort(others, (a, b) -> collator.compare(Strings.getTypeName(a), Strings.getTypeName(b)));
        types.addAll(others);
        List<String> names = new ArrayList<String>();
        names.add(getString(R.string.glossary_any_type));
        for (Type type : types)
            names.add(Strings.getTypeName(type));
        typeFilter = findViewById(R.id.typeFilter);
        typeFilter.setAdapter(new FilterAdapter(this, names, getString(R.string.glossary_type), false));
        typeFilter.setOnItemSelectedListener(new Selected() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                filter.type = position == 0 ? null : types.get(position - 1);
                update();
            }
        });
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

        if (allItems == null) {
            allItems = new ArrayList<List<GlossaryList.Item>>();
            titles = new ArrayList<String>();
            for (Expansion expansion : expansions) {
                allItems.add(GlossaryList.getItems(this, expansion));
                titles.add(getTitle(expansion));
            }
        }
        List<GlossaryList.Item> found = GlossaryList.search(allItems, titles, filter);
        GlossaryList.show(resultList, found);
        noResults.setVisibility(found.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void clearSearch() {
        search.setText("");
        costFilter.setSelection(0);
        typeFilter.setSelection(0);
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this);
        ThemeSetter.setLanguage(this);
    }

    /** A filter: the first choice means "all", and the filter then only shows its name. A chosen value stands out. */
    private static class FilterAdapter extends ArrayAdapter<String> {
        private final String name;
        /** Whether a chosen value needs the name of the filter in front of it, e.g. a cost of "5" */
        private final boolean withName;

        FilterAdapter(Context context, List<String> choices, String name, boolean withName) {
            super(context, R.layout.view_filter_item, choices);
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            this.name = name;
            this.withName = withName;
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            TextView view = (TextView) super.getView(position, convertView, parent);
            if (position == 0)
                view.setText(name);
            else if (withName)
                view.setText(getContext().getString(R.string.glossary_filter_value, name, getItem(position)));
            TypedValue color = new TypedValue();
            getContext().getTheme().resolveAttribute(position == 0 ? R.attr.tableTextColor : R.attr.accentColor, color, true);
            view.setTextColor(color.data);
            return view;
        }
    }

    private abstract static class Selected implements AdapterView.OnItemSelectedListener {
        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }
}

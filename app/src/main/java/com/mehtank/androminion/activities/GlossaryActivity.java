package com.mehtank.androminion.activities;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.mehtank.androminion.R;
import com.mehtank.androminion.fragments.GlossaryFragment;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.core.Expansion;

/**
 * Shows all cards of the game, with a tab for each expansion.
 */
public class GlossaryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSetter.setTheme(this, true);
        ThemeSetter.setLanguage(this);
        super.onCreate(savedInstanceState);
        Strings.initContext(this);
        setContentView(R.layout.activity_tabs);

        // null stands for the basic cards, which don't belong to an expansion
        final List<Expansion> expansions = new ArrayList<Expansion>();
        expansions.add(null);
        for (Expansion expansion : Expansion.values()) {
            // The cards of all editions belong to the first one
            boolean isEdition = expansion == Expansion.Base2E || expansion == Expansion.Intrigue2E;
            if (!expansion.isAggregate() && !isEdition)
                expansions.add(expansion);
        }

        ViewPager2 pager = findViewById(R.id.viewpager);
        pager.setAdapter(new FragmentStateAdapter(this) {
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
        TabLayout tabs = findViewById(R.id.tablayout);
        new TabLayoutMediator(tabs, pager, (tab, position) -> {
            Expansion expansion = expansions.get(position);
            tab.setText(expansion == null ? getString(R.string.glossary_basic) : Strings.getExpansionName(expansion));
        }).attach();

        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setDisplayHomeAsUpEnabled(true);
            bar.setTitle(R.string.glossary_menu);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        ThemeSetter.setTheme(this, true);
        ThemeSetter.setLanguage(this);
    }
}

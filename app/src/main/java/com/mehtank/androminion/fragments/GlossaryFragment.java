package com.mehtank.androminion.fragments;

import java.util.List;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.GlossaryList;
import com.vdom.core.Expansion;

/**
 * All cards of an expansion, see GlossaryList.
 */
public class GlossaryFragment extends Fragment {
    private static final String EXPANSION = "expansion";

    private List<GlossaryList.Item> items;
    private RecyclerView list;

    /** @param expansion null for the basic cards */
    public static GlossaryFragment create(Expansion expansion) {
        GlossaryFragment fragment = new GlossaryFragment();
        Bundle arguments = new Bundle();
        arguments.putString(EXPANSION, expansion == null ? null : expansion.name());
        fragment.setArguments(arguments);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        list = (RecyclerView) inflater.inflate(R.layout.fragment_glossary, container, false);
        showCards();
        return list;
    }

    /** Shows the cards, again if they get other headings */
    public void showCards() {
        if (list == null)
            return;
        String name = requireArguments().getString(EXPANSION);
        items = GlossaryList.getItems(requireContext(), name == null ? null : Expansion.valueOf(name));
        GlossaryList.show(list, items);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        list = null;
    }

    /** Shows the cards in another order, see GlossaryActivity.setUpSort() */
    public void sort(GlossaryList.Sort sort) {
        if (items == null || list == null || list.getAdapter() == null)
            return;
        GlossaryList.sort(items, sort);
        list.getAdapter().notifyDataSetChanged();
        list.scrollToPosition(0);
    }
}

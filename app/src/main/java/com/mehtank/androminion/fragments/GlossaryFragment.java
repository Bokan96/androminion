package com.mehtank.androminion.fragments;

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
        String name = requireArguments().getString(EXPANSION);
        RecyclerView list = (RecyclerView) inflater.inflate(R.layout.fragment_glossary, container, false);
        GlossaryList.show(list, GlossaryList.getItems(requireContext(), name == null ? null : Expansion.valueOf(name)));
        return list;
    }
}

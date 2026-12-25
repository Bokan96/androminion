package com.mehtank.androminion.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;

public class MenuFragment extends Fragment {
    private static final String TAG = "MenuFragment";

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        ScrollView scrollView = (ScrollView) inflater.inflate(
                R.layout.fragment_menu, container);

        // The picture is behind the logo, also on large screens where the menu begins further down
        final View art = scrollView.findViewById(R.id.menuArt), content = scrollView.findViewById(R.id.menuContent), logo = scrollView.findViewById(R.id.icon);
        content.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                art.setTranslationY(Math.max(0, top + (logo.getTop() + logo.getBottom()) / 2f - art.getHeight() * 0.6f)));

        return scrollView;
    }
}

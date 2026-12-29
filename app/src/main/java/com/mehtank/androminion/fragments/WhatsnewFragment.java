package com.mehtank.androminion.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.FoldingList;

/** What's new, one version below the other: those of this fork and then the older ones. The newest is open. */
public class WhatsnewFragment extends Fragment {
	private static final float LINE_SPACE_DP = 4;

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		ScrollView scrollView = (ScrollView) inflater.inflate(R.layout.fragment_whatsnew, container, false);
		Context context = requireContext();
		FoldingList.add(context, (LinearLayout) scrollView.findViewById(R.id.whatsnew),
				context.getString(R.string.whatsnew_fork) + context.getString(R.string.whatsnew), 1, LINE_SPACE_DP);
		return scrollView;
	}
}

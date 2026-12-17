package com.mehtank.androminion.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;

public class WhatsnewFragment extends Fragment {
	/** @return the news of this version, then those of the older ones */
	public static CharSequence getText(Context context) {
		return Html.fromHtml(context.getString(R.string.whatsnew_fork) + context.getString(R.string.whatsnew));
	}

	private static final String TAG = "WhatsnewFragment";

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		ScrollView scrollView = (ScrollView) inflater.inflate(R.layout.fragment_whatsnew, container, false);

		// inflate doesn't renter HTML, so do this now:
		TextView tv = (TextView) scrollView.findViewById(R.id.whatsnew);
		tv.setText(getText(requireContext()));
		tv.setMovementMethod(LinkMovementMethod.getInstance());

		return scrollView;
	}
}
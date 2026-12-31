package com.mehtank.androminion.fragments;

import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;

public class CreditsFragment extends Fragment {
	private static final String TAG = "CreditsFragment";

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		ScrollView scrollView = (ScrollView) inflater.inflate(R.layout.fragment_credits, container, false);
		((TextView) scrollView.findViewById(R.id.copyright)).setMovementMethod(LinkMovementMethod.getInstance());

		return scrollView;
	}
}
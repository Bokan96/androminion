package com.mehtank.androminion.fragments;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;

/** What's new, one version below the other. A tap on a version opens or closes its list; the newest is open. */
public class WhatsnewFragment extends Fragment {
	private static final String TAG = "WhatsnewFragment";
	private static final Pattern HEADING = Pattern.compile("<h3>(.*?)</h3>", Pattern.DOTALL);
	private static final String CLOSED = "\u25be", OPEN = "\u25b4";

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		ScrollView scrollView = (ScrollView) inflater.inflate(R.layout.fragment_whatsnew, container, false);
		addVersions(requireContext(), (LinearLayout) scrollView.findViewById(R.id.whatsnew));
		return scrollView;
	}

	/** Adds the versions of this fork and then the older ones to the list, each under its heading */
	public static void addVersions(Context context, LinearLayout list) {
		String html = context.getString(R.string.whatsnew_fork) + context.getString(R.string.whatsnew);
		Matcher heading = HEADING.matcher(html);
		String title = null;
		int from = 0;
		while (heading.find()) {
			if (title != null)
				addVersion(context, list, title, html.substring(from, heading.start()));
			title = heading.group(1);
			from = heading.end();
		}
		if (title != null)
			addVersion(context, list, title, html.substring(from));
	}

	private static void addVersion(Context context, LinearLayout list, String title, String news) {
		boolean first = list.getChildCount() == 0;
		float dp = context.getResources().getDisplayMetrics().density;
		if (!first) {
			View line = new View(context);
			line.setBackgroundColor(color(context, R.attr.tileBorderColor));
			list.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(dp))));
		}

		LinearLayout header = new LinearLayout(context);
		header.setOrientation(LinearLayout.HORIZONTAL);
		header.setGravity(Gravity.CENTER_VERTICAL);
		header.setMinimumHeight(Math.round(48 * dp));
		TypedValue ripple = new TypedValue();
		context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
		header.setBackgroundResource(ripple.resourceId);
		TextView name = new TextView(context);
		name.setText(trim(Html.fromHtml(title)));
		name.setTextColor(color(context, R.attr.accentColor));
		name.setTextSize(17);
		name.setTypeface(Typeface.DEFAULT_BOLD);
		header.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		final TextView arrow = new TextView(context);
		arrow.setTextColor(color(context, R.attr.tableMutedTextColor));
		arrow.setTextSize(20);
		arrow.setPadding(Math.round(8 * dp), 0, Math.round(4 * dp), 0);
		header.addView(arrow);
		list.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		final TextView text = new TextView(context);
		text.setText(trim(Html.fromHtml(news)));
		text.setTextColor(color(context, R.attr.tableTextColor));
		text.setTextSize(15);
		text.setMovementMethod(LinkMovementMethod.getInstance());
		text.setPadding(0, 0, 0, Math.round(12 * dp));
		list.addView(text, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		setOpen(text, arrow, first);
		header.setOnClickListener(v -> setOpen(text, arrow, text.getVisibility() != View.VISIBLE));
	}

	private static void setOpen(TextView text, TextView arrow, boolean open) {
		text.setVisibility(open ? View.VISIBLE : View.GONE);
		arrow.setText(open ? OPEN : CLOSED);
	}

	private static int color(Context context, int attr) {
		TypedValue value = new TypedValue();
		context.getTheme().resolveAttribute(attr, value, true);
		return value.data;
	}

	/** @return the text without the spaces and line breaks around it, which Html.fromHtml() leaves */
	private static CharSequence trim(CharSequence s) {
		int start = 0, end = s.length();
		while (start < end && Character.isWhitespace(s.charAt(start)))
			start++;
		while (end > start && Character.isWhitespace(s.charAt(end - 1)))
			end--;
		return s.subSequence(start, end);
	}
}

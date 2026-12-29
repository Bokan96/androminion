package com.mehtank.androminion.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.TabStopSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.SoundEffects;

/** A long text as a list of its sections. A tap on a heading opens or closes the text below it. */
public final class FoldingList {
	private static final Pattern HEADING = Pattern.compile("<h3>(.*?)</h3>", Pattern.DOTALL);
	private static final String CLOSED = "\u25be", OPEN = "\u25b4";
	private static final float HEADING_SPACE_DP = 10;

	private FoldingList() {
	}

	/**
	 * @param html sections that begin with an h3 tag, with a br tag after every line, see format()
	 * @param open how many sections are open from the start
	 * @param lineSpaceDp the space between two lines
	 */
	public static void add(Context context, LinearLayout list, String html, int open, float lineSpaceDp) {
		Matcher heading = HEADING.matcher(html);
		String title = null;
		int from = 0, count = 0;
		while (heading.find()) {
			if (title != null)
				addSection(context, list, title, html.substring(from, heading.start()), count++ < open, lineSpaceDp);
			title = heading.group(1);
			from = heading.end();
		}
		if (title != null)
			addSection(context, list, title, html.substring(from), count < open, lineSpaceDp);
	}

	private static void addSection(Context context, LinearLayout list, String title, String content, boolean open, float lineSpaceDp) {
		float dp = context.getResources().getDisplayMetrics().density;
		if (list.getChildCount() > 0) {
			View line = new View(context);
			line.setBackgroundColor(CardView.getThemeColor(context, R.attr.tileBorderColor));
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
		name.setTextColor(CardView.getThemeColor(context, R.attr.accentColor));
		name.setTextSize(17);
		name.setTypeface(Typeface.DEFAULT_BOLD);
		header.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		final TextView arrow = new TextView(context);
		arrow.setTextColor(CardView.getThemeColor(context, R.attr.tableMutedTextColor));
		arrow.setTextSize(20);
		arrow.setPadding(Math.round(8 * dp), 0, Math.round(4 * dp), 0);
		header.addView(arrow);
		list.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		final TextView text = new TextView(context);
		text.setText(format(content, dp, lineSpaceDp));
		text.setTextColor(CardView.getThemeColor(context, R.attr.tableTextColor));
		text.setTextSize(15);
		text.setMovementMethod(LinkMovementMethod.getInstance());
		text.setPadding(0, 0, 0, Math.round(12 * dp));
		list.addView(text, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		setOpen(text, arrow, open);
		SoundEffects.setOnClickListener(header, v -> setOpen(text, arrow, text.getVisibility() != View.VISIBLE));
	}

	private static void setOpen(TextView text, TextView arrow, boolean open) {
		text.setVisibility(open ? View.VISIBLE : View.GONE);
		arrow.setText(open ? OPEN : CLOSED);
	}

	/**
	 * @param content lines that end with a br tag: one that starts with * is a point, one in b tags a heading for the
	 * points below it
	 * @return the lines with a little space between them; a point has a bullet, and its text is indented
	 */
	private static CharSequence format(String content, float dp, float lineSpaceDp) {
		SpannableStringBuilder text = new SpannableStringBuilder();
		int indent = Math.round(14 * dp);
		for (String part : content.split("<br\\s*/?>")) {
			CharSequence line = trim(Html.fromHtml(part));
			if (line.length() == 0)
				continue;
			boolean heading = part.trim().startsWith("<b>") && part.trim().endsWith("</b>");
			if (text.length() > 0) {
				// An empty line, as high as the space should be
				text.append("\n\n");
				text.setSpan(new AbsoluteSizeSpan(Math.round((heading ? HEADING_SPACE_DP : lineSpaceDp) * dp)), text.length() - 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			}
			int start = text.length();
			if (line.charAt(0) == '*') {
				text.append("\u2022\t").append(trim(line.subSequence(1, line.length())));
				text.setSpan(new LeadingMarginSpan.Standard(0, indent), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
				text.setSpan(new TabStopSpan.Standard(indent), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			} else {
				text.append(line);
			}
		}
		return text;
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

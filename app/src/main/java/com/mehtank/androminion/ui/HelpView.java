package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.Animation.AnimationListener;
import android.view.animation.AnimationSet;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;

public class HelpView extends FrameLayout {
	private static final String TAG = "HelpView";
	
	private final Context ctx;

	TextView helpText;
	LinearLayout callout;
	Button helpNext;
	View[] showViews;
	View[] parentViews;
	private boolean open = false;

	public HelpView(Context context, View[] showViews, View[] parentViews) {
		super(context);
		ctx = context;
		this.showViews = showViews;
		this.parentViews = parentViews;

		callout = new LinearLayout(this.ctx);
		callout.setOrientation(LinearLayout.VERTICAL);
		callout.setBackgroundResource(R.drawable.help_bubble);
		helpText = new TextView(this.ctx);
		helpText.setTextAppearance(this.ctx, R.style.style_actiontext);
		callout.addView(helpText);

		helpNext = new Button(this.ctx);
		helpNext.setText(R.string.help_next);

		Button helpQuit = new Button(this.ctx);
		helpQuit.setText(R.string.help_quit);
		helpQuit.setOnClickListener(new OnClickListener(){
			@Override public void onClick(View v) { showHelp(0); }
		});

		int gap = (int) (12 * getResources().getDisplayMetrics().density);
		LinearLayout buttons = new LinearLayout(this.ctx);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
		buttons.addView(helpQuit, lp);
		lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
		lp.leftMargin = gap;
		buttons.addView(helpNext, lp);
		lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.topMargin = gap;
		callout.addView(buttons, lp);

		addView(callout);
		setVisibility(INVISIBLE);
	}

	int helpText(int stringID, View parent, final int page, boolean atBottom) {
		helpNext.setOnClickListener(new OnClickListener() {
			@Override public void onClick(View v) { showHelp(page+1); }
		});
		int[] location = new int[2];
		parent.getLocationOnScreen(location);
		
		int left = location[0];
		int top = location[1];
		

		
		/*
		 * This has to be subtracted since getLocationOnScreen gives the 
		 */
		((View)getParent()).getLocationOnScreen(location);
		left -= location[0];
		top -= location[1];
		
		helpText.setText(android.text.Html.fromHtml(Strings.replaceCoinsString(getContext().getString(stringID))));

		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(parent.getWidth() + left, parent.getHeight() + top);
		setLayoutParams(lp);

		setPadding(left, top, 0, 0);
		callout.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
				FrameLayout.LayoutParams.WRAP_CONTENT, atBottom ? Gravity.BOTTOM : Gravity.TOP));
		return 0;
	}

	public int showHelp(int page) {
		int curpage = 1;
		int chapter = -1;
		int stringID = 0;
		boolean fadein = false;
		boolean fadeout = false;

		hide();

		if (page == curpage++) {
			stringID = R.string.help_supply1;
			chapter = 0;
			fadeout = true;
		} else if (page == curpage++) {
			stringID = R.string.help_supply2;
			chapter = 0;
		} else if (page == curpage++) {
			stringID = R.string.help_supply3;
			chapter = 0;
		} else if (page == curpage++) {
			stringID = R.string.help_supply4;
			chapter = 0;

		} else if (page == curpage++) {
			stringID = R.string.help_turn1;
			chapter = 1;
			fadein = true;
			fadeout = true;
		} else if (page == curpage++) {
			stringID = R.string.help_turn2;
			chapter = 1;
		} else if (page == curpage++) {
			stringID = R.string.help_turn3;
			chapter = 1;
		} else if (page == curpage++) {
			stringID = R.string.help_turn4;
			chapter = 1;
		} else if (page == curpage++) {
			stringID = R.string.help_turn5;
			chapter = 1;

		} else if (page == curpage++) {
			stringID = R.string.help_hand1;
			chapter = 2;
			fadein = true;
			fadeout = true;
		} else if (page == curpage++) {
			stringID = R.string.help_hand2;
			chapter = 2;
		} else if (page == curpage++) {
			stringID = R.string.help_hand3;
			chapter = 2;
		} else if (page == curpage++) {
			stringID = R.string.help_hand4;
			chapter = 2;
		} else if (page == curpage++) {
			stringID = R.string.help_hand5;
			chapter = 2;

		} else if (page == curpage++) {
			stringID = R.string.help_log1;
			chapter = 3;
			fadein = true;
			fadeout = true;
		} else if (page == curpage++) {
			stringID = R.string.help_end;
			chapter = 3;

		} else if (page == curpage++) {
			chapter = 4;
			fadein = true;
		}

		for (int i = 0; i < showViews.length; i++) {
			final View v = showViews[i];
			AnimationSet fullfade = new AnimationSet(true);

			Animation fade = AnimationUtils.loadAnimation(ctx, android.R.anim.fade_in);
			if (page == 0) {
				v.setVisibility(VISIBLE);
				fade.setDuration(50L);
				fullfade.addAnimation(fade);
			} else if (fadein && (i != chapter-1)) {
				v.setVisibility(VISIBLE);
				fade.setDuration(700L);
				fullfade.addAnimation(fade);
			}

			fade = AnimationUtils.loadAnimation(ctx, android.R.anim.fade_out);
			if (fadeout && (i != chapter)) {
				fade.setDuration(700L);
				if (fadein) fade.setStartOffset(700L);
				fade.setAnimationListener(new AnimationListener(){
					@Override
					public void onAnimationEnd(Animation anim) {
						v.setVisibility(INVISIBLE);
						setVisibility(VISIBLE);
					}
					@Override public void onAnimationRepeat(Animation animation) {}
					@Override public void onAnimationStart(Animation animation) {}
				} );

				fullfade.addAnimation(fade);
			}
			if (fullfade.getAnimations().size() > 0)
				v.startAnimation(fullfade);
		}


		open = stringID != 0;
		if (open) {
			if (!fadeout)
				setVisibility(VISIBLE);
			// Scroll to the part that is explained, and show the text next to it
			View explained = showViews[chapter];
			explained.requestRectangleOnScreen(new Rect(0, 0, 1, Math.min(explained.getHeight(), parentViews[1].getHeight())));
			helpText(stringID, parentViews[chapter], page, chapter != 1);
		}

		return 0;
	}

	public boolean isOpen() {
		return open;
	}

	public void hide() {
		setVisibility(INVISIBLE);
	}

}

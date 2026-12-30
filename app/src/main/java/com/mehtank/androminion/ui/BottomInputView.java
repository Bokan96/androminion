package com.mehtank.androminion.ui;

import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.util.SoundEffects;

/**
 * This class gives the frame and header for the choosing windows at the bottom. A tap on the header folds the window.
 * The table moves the cards in play up while a window is open, see GameTable.setPanel().
 * 
 * The subclass has to overload makeContentView to generate what is supposed to
 * be shown.
 * 
 */
public abstract class BottomInputView extends RelativeLayout implements OnClickListener {
	private static final long COME_MS = 150, TURN_MS = 150;
	private static final int COME_DP = 24;

	protected GameActivity top;
	private ImageView arrow;
	private View content;
	private boolean hidden = false;

	public BottomInputView(GameActivity top, CharSequence header) {
		super(top);
		this.top = top;

		LayoutInflater.from(top).inflate(R.layout.view_bottominput, this, true); // title
		TypedValue background = new TypedValue();
		top.getTheme().resolveAttribute(R.attr.panelBackground, background, true);
		setBackgroundResource(background.resourceId);
		setClickable(true); // don't let taps through to the cards below
		setLayoutParams(new FrameLayout.LayoutParams(LayoutParams.FILL_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
		keepHandFree();
		TextView title = (TextView) findViewById(R.id.title);
		title.setText(header);
		title.setOnClickListener(this);
		SoundEffects.setGoesBack(title, true); // the first tap folds the panel
		arrow = (ImageView) findViewById(R.id.arrow);
		content = makeContentView(top);
		RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(LayoutParams.FILL_PARENT, LayoutParams.WRAP_CONTENT);
		lp.addRule(BELOW, R.id.title);
		content.setLayoutParams(lp);
		addView(content);
		top.addView(this);
		if (CardView.animationsOn(top)) {
			setAlpha(0);
			setTranslationY(COME_DP * getResources().getDisplayMetrics().density);
			animate().alpha(1).translationY(0).setDuration(COME_MS).setInterpolator(new DecelerateInterpolator()).start();
		}
	}

	/** Keeps the hand visible, it often matters for the choice. An empty one needs no room. */
	private void keepHandFree() {
		View hand = top.findViewById(R.id.myCardView);
		int space = hand != null && hand.getVisibility() == VISIBLE && top.hasCardsInHand() ? ((View) hand.getParent()).getHeight() - hand.getTop() : 0;
		FrameLayout.LayoutParams position = (FrameLayout.LayoutParams) getLayoutParams();
		if (position.bottomMargin == space)
			return;
		position.bottomMargin = space;
		setLayoutParams(position);
	}

	/** @param hidden while the log is open: it is as large as the table, and the panel would be in front of its end */
	public void setHiddenByLog(boolean hidden) {
		setVisibility(hidden ? INVISIBLE : VISIBLE);
		if (!hidden)
			post(this::keepHandFree); // the hand can have changed in the meantime
	}

	/**
	 * Is called by the constructor
	 * 
	 * @param activity
	 *            GameActivity object
	 * @return content view
	 */
	abstract protected View makeContentView(GameActivity activity);

	public void toggle() {
		hidden = !hidden;
		SoundEffects.setGoesBack(findViewById(R.id.title), !hidden);
		content.setVisibility(hidden ? GONE : VISIBLE);
		arrow.animate().rotation(hidden ? 180 : 0).setDuration(TURN_MS).start();
	}

	@Override
	public void onClick(View v) {
		toggle();
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
		if (changed)
			post(this::tellTable);
	}

	private void tellTable() {
		if (getParent() == null)
			return;
		int[] parentAt = new int[2];
		((View) getParent()).getLocationInWindow(parentAt);
		top.showPanel(parentAt[1] + getTop()); // where it will be when it has come up
	}

	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
		top.showPanel(0);
	}
}

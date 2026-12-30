package com.mehtank.androminion.ui;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.FullScreen;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.MyCard;

/**
 * A card in the middle of the darkened screen. A tap anywhere closes it. In the settings, a button goes on to another
 * card, see setNext().
 */
class CardPreview extends Dialog {
    /** What is shown of a card */
    static class Details {
        final MyCard card;
        final Drawable image;
        final String name, type, text, link, notes;

        /**
         * @param image null to show the text in a frame instead
         * @param name null if the image says enough
         * @param type the types and the expansion, or null
         * @param text may be empty
         * @param link address with more information, or null
         * @param notes lines about the card in the glossary: its status and where the picture is from, or null
         */
        Details(MyCard card, Drawable image, String name, String type, String text, String link, String notes) {
            this.card = card;
            this.image = image;
            this.name = name;
            this.type = type;
            this.text = text;
            this.link = link;
            this.notes = notes;
        }

        private boolean hasText() {
            return name != null || type != null || !text.isEmpty() || link != null || notes != null;
        }
    }

    interface Next {
        Details getNext();
    }

    private static final String TAG = "CardPreview";

    /** On the darkened screen, the text is light in every theme */
    private static final int LIGHT_TEXT = 0xFFF3EADB, LIGHT_MUTED_TEXT = 0xFFC9BBA6;
    private static final int MAX_TEXT_DP = 400;
    /** How dark the screen is. Text directly on it needs more. */
    private static final float DIM = 0.75f, DIM_WITH_TEXT = 0.88f;

    /** The button for another card is this far above the bottom of the screen */
    private static final int NEXT_MARGIN_DP = 48;
    private static final int NEXT_MS = 220;
    private static final Interpolator EASE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    private final Context context;
    private Details details;
    private Next next;
    private FrameLayout frame;
    private ScrollView scroll;

    CardPreview(Context context, Details details) {
        super(context, R.style.CardPreview);
        this.context = context; // has the colours of the theme
        this.details = details;
    }

    /** Before the preview is shown: adds a button for another card */
    void setNext(Next next) {
        this.next = next;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SoundEffects.play(context, SoundEffects.Sound.OPEN);
        FullScreen.hideOverTable(this, context);
        setOnCancelListener(dialog -> SoundEffects.back(context)); // silent in the game
        frame = new FrameLayout(context) {
            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                super.onConfigurationChanged(newConfig);
                post(CardPreview.this::build); // the image has to fit on the rotated screen
            }
        };
        setContentView(frame, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addPage();
        if (next != null)
            addNextButton();
    }

    /** The place for a card, below the button if there is one */
    private void addPage() {
        getWindow().setDimAmount(next != null || details.image != null && details.hasText() ? DIM_WITH_TEXT : DIM);
        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        frame.addView(scroll, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        build();
    }

    private void addNextButton() {
        Button button = new Button(context);
        button.setText(R.string.card_preview_next);
        SoundEffects.noPhoneSound(button);
        button.setOnClickListener(v -> showNext());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(NEXT_MARGIN_DP);
        frame.addView(button, lp);
    }

    /** The card leaves to the left while another one comes from the right */
    private void showNext() {
        SoundEffects.play(context, SoundEffects.Sound.OPEN);
        final ScrollView old = scroll;
        details = next.getNext();
        addPage();
        float way = frame.getWidth() * 0.7f;
        old.animate().translationX(-way).alpha(0).setDuration(NEXT_MS).setInterpolator(EASE).withEndAction(() -> frame.removeView(old)).start();
        scroll.setTranslationX(way);
        scroll.setAlpha(0);
        scroll.animate().translationX(0).alpha(1).setDuration(NEXT_MS).setInterpolator(EASE).start();
    }

    private void build() {
        final MyCard card = details.card;
        final Drawable image = details.image;
        final String link = details.link;
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(24), dp(24), dp(24), dp(next != null ? NEXT_MARGIN_DP + 64 : 24));
        page.setOnClickListener(v -> cancel());
        if (FullScreen.getGame(context) == null)
            SoundEffects.noPhoneSound(page);

        LinearLayout texts = page;
        if (image != null) {
            page.addView(makeImage());
        } else {
            texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(24), dp(16), dp(20), dp(20));
            TileDrawable tile = new TileDrawable(context.getResources().getDisplayMetrics().density);
            CardView.setTileColors(context, tile, card);
            texts.setBackground(tile);
            page.addView(texts, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        int textColor = image != null ? LIGHT_TEXT : CardView.getThemeColor(context, R.attr.tableTextColor);
        int mutedColor = image != null ? LIGHT_MUTED_TEXT : CardView.getThemeColor(context, R.attr.tableMutedTextColor);
        addText(texts, details.name, 20, textColor, true);
        addText(texts, details.type, 14, mutedColor, false);
        addText(texts, details.text, 16, textColor, false);
        if (link != null) {
            TextView view = addText(texts, context.getString(R.string.card_more_info), 16,
                    image != null ? LIGHT_TEXT : CardView.getThemeColor(context, R.attr.accentColor), false);
            view.setPaintFlags(view.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            view.setPadding(image != null ? dp(16) : 0, dp(12), dp(16), dp(12)); // easier to hit
            view.setOnClickListener(v -> openLink());
        }
        addText(texts, details.notes, 14, mutedColor, false);

        scroll.removeAllViews();
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView addText(LinearLayout parent, String text, int size, int color, boolean bold) {
        if (text == null || text.isEmpty())
            return null;
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(details.image != null ? Gravity.CENTER : Gravity.START);
        view.setMaxWidth(dp(MAX_TEXT_DP));
        view.setLineSpacing(0, 1.1f);
        if (bold)
            view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (parent.getChildCount() > 0)
            lp.topMargin = dp(parent.getChildAt(0) instanceof ImageView && parent.getChildCount() == 1 ? 16 : 8);
        parent.addView(view, lp);
        return view;
    }

    /** Fills most of the screen, but leaves space for the text. */
    private ImageView makeImage() {
        final Drawable image = details.image;
        ImageView view = new ImageView(context);
        view.setImageDrawable(image);
        view.setContentDescription(details.card.name);
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        float zoom = Math.min(screen.widthPixels * 0.84f / image.getIntrinsicWidth(),
                screen.heightPixels * (details.type != null || !details.text.isEmpty() ? 0.55f : 0.78f) / image.getIntrinsicHeight());
        int width = Math.round(image.getIntrinsicWidth() * zoom), height = Math.round(image.getIntrinsicHeight() * zoom);
        view.setLayoutParams(new LinearLayout.LayoutParams(width, height));
        view.setScaleType(ImageView.ScaleType.FIT_XY);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(6));
            }
        });
        view.setClipToOutline(true);
        return view;
    }

    private void openLink() {
        dismiss();
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(details.link)));
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "no browser", e);
        }
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}

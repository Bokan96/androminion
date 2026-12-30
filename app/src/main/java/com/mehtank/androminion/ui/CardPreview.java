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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.FullScreen;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.MyCard;

/**
 * A card in the middle of the darkened screen. A tap anywhere closes it.
 */
class CardPreview extends Dialog {
    private static final String TAG = "CardPreview";

    /** On the darkened screen, the text is light in every theme */
    private static final int LIGHT_TEXT = 0xFFF3EADB, LIGHT_MUTED_TEXT = 0xFFC9BBA6;
    private static final int MAX_TEXT_DP = 400;
    /** How dark the screen is. Text directly on it needs more. */
    private static final float DIM = 0.75f, DIM_WITH_TEXT = 0.88f;

    private final Context context;
    private final MyCard card;
    private final Drawable image;
    private final String name, type, text, link, notes;
    private ScrollView scroll;

    /**
     * @param image null to show the text in a frame instead
     * @param name null if the image says enough
     * @param type the types and the expansion, or null
     * @param text may be empty
     * @param link address with more information, or null
     * @param notes lines about the card in the glossary: its status and where the picture is from, or null
     */
    CardPreview(Context context, MyCard card, Drawable image, String name, String type, String text, String link,
            String notes) {
        super(context, R.style.CardPreview);
        this.context = context; // has the colours of the theme
        this.card = card;
        this.image = image;
        this.name = name;
        this.type = type;
        this.text = text;
        this.link = link;
        this.notes = notes;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SoundEffects.play(context, SoundEffects.Sound.OPEN);
        FullScreen.hideOverTable(this, context);
        setOnCancelListener(dialog -> SoundEffects.back(context)); // silent in the game
        getWindow().setDimAmount(image != null && hasText() ? DIM_WITH_TEXT : DIM);
        scroll = new ScrollView(context) {
            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                super.onConfigurationChanged(newConfig);
                post(CardPreview.this::build); // the image has to fit on the rotated screen
            }
        };
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        setContentView(scroll, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        build();
    }

    private boolean hasText() {
        return name != null || type != null || !text.isEmpty() || link != null || notes != null;
    }

    private void build() {
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(24), dp(24), dp(24), dp(24));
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
        addText(texts, name, 20, textColor, true);
        addText(texts, type, 14, mutedColor, false);
        addText(texts, text, 16, textColor, false);
        if (link != null) {
            TextView view = addText(texts, context.getString(R.string.card_more_info), 16,
                    image != null ? LIGHT_TEXT : CardView.getThemeColor(context, R.attr.accentColor), false);
            view.setPaintFlags(view.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            view.setPadding(image != null ? dp(16) : 0, dp(12), dp(16), dp(12)); // easier to hit
            view.setOnClickListener(v -> openLink());
        }
        addText(texts, notes, 14, mutedColor, false);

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
        view.setGravity(image != null ? Gravity.CENTER : Gravity.START);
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
        ImageView view = new ImageView(context);
        view.setImageDrawable(image);
        view.setContentDescription(card.name);
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        float zoom = Math.min(screen.widthPixels * 0.84f / image.getIntrinsicWidth(),
                screen.heightPixels * (type != null || !text.isEmpty() ? 0.55f : 0.78f) / image.getIntrinsicHeight());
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
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "no browser", e);
        }
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}

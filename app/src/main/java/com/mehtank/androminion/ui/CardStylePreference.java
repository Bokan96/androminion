package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.Resources;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceViewHolder;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.RemotePlayer;

/**
 * The card styles in the settings. Instead of a list of names, it shows some cards in every style, as they look on the
 * board.
 */
public class CardStylePreference extends ListPreference {
    /** The settings aren't wider than this, see SettingsFragment */
    private static final int MAX_WIDTH_DP = 640;
    private static final int PILE_SIZE = 10;

    public CardStylePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** There is no list to open. */
    @Override
    protected void onClick() {
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.itemView.setBackground(null); // the whole setting isn't a button, only the styles
        // Made again each time, because the options of a style change its examples
        LinearLayout styles = (LinearLayout) holder.findViewById(R.id.styles);
        styles.removeAllViews();
        for (int i = 0; i < getEntries().length; i++)
            styles.addView(makeStyle(i));
        for (int i = 0; i < styles.getChildCount(); i++)
            ((RadioButton) ((ViewGroup) styles.getChildAt(i)).getChildAt(0)).setChecked(getEntryValues()[i].equals(getValue()));
    }

    /** Shows the examples again, after an option of a style was changed */
    public void refresh() {
        notifyChanged();
    }

    private View makeStyle(int index) {
        Context context = getContext();
        LinearLayout style = new LinearLayout(context);
        style.setOrientation(LinearLayout.VERTICAL);
        style.setPadding(0, dp(6), 0, dp(6));

        RadioButton name = new RadioButton(context);
        name.setText(getEntries()[index]);
        name.setTextSize(15);
        name.setTextColor(CardView.getThemeColor(context, R.attr.tableTextColor));
        name.setMinHeight(dp(40));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = -dp(6); // the circle has some space around it
        style.addView(name, lp);
        style.addView(makeCards(getEntryValues()[index].toString()));

        View.OnClickListener choose = v -> {
            String value = getEntryValues()[index].toString();
            if (callChangeListener(value))
                setValue(value);
            notifyChanged(); // a radio button changes on its own, the others don't
        };
        SoundEffects.setOnClickListener(name, choose);
        SoundEffects.setOnClickListener(style, choose);
        return style;
    }

    /** @return some cards in this style, about as wide as on the board */
    private View makeCards(String style) {
        Context context = getContext();
        Resources resources = context.getResources();
        boolean rules = style.equals("viewstyle-descriptive");
        // Throne Room shows how a long name looks with the options of the names
        Card[] samples = rules ? new Card[] { Cards.village, Cards.militia, Cards.market, Cards.moat }
                : new Card[] { Cards.moat, Cards.village, Cards.militia, Cards.smithy, Cards.throneRoom, Cards.witch, Cards.festival, Cards.laboratory };
        int columnsOnBoard = resources.getInteger(rules ? R.integer.columns_kingdom : R.integer.columns_squares);
        int screen = resources.getConfiguration().screenWidthDp;
        int columns = Math.round(Math.min(MAX_WIDTH_DP, screen) * columnsOnBoard / (float) screen);

        if (style.equals(CardView.STYLE_MINIMAL))
            style = CardView.getStyle(context, style); // with or without the card icons
        CardGroup group = new CardGroup(context, true).setLayout(rules ? CardGroup.Layout.RULES
                : CardView.getSmallPileLayout(style, true, false));
        LinearLayout row = new LinearLayout(context);
        for (int i = 0; i < Math.min(columns, samples.length); i++) {
            MyCard card = RemotePlayer.makeMyCard(samples[i], Integer.MAX_VALUE, false, false, false, false, true);
            Strings.localizeMyCard(card);
            CardView view = new CardView(context, group, card);
            view.getState().onTable = true;
            view.setCountLeft(PILE_SIZE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.leftMargin = i > 0 ? resources.getDimensionPixelSize(R.dimen.margin_cards) : 0;
            row.addView(view, lp);
        }
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); // the name says it all
        return row;
    }

    private int dp(int dp) {
        return Math.round(dp * getContext().getResources().getDisplayMetrics().density);
    }
}

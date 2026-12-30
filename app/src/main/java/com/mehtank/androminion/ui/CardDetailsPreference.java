package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceViewHolder;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.RemotePlayer;

/**
 * The setting for the details of a card. At the right it has a random card in the chosen style, and a tap on it shows
 * its details as they are set. From there one gets to the details of other random cards.
 */
public class CardDetailsPreference extends ListPreference {
    /** The card image with the texts in the app's language, see TranslatedCard */
    public static final String TRANSLATED = "Translated", IMAGE = "Image";
    /** About as wide as on the board. The style with the rules needs more space. */
    private static final int WIDTH_DP = 72, RULES_WIDTH_DP = 132;

    private final Random random = new Random();
    private Card sample;

    public CardDetailsPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWidgetLayoutResource(R.layout.preference_card_details);
    }

    /** Shows the card again, after its style was changed */
    public void refresh() {
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        FrameLayout place = (FrameLayout) holder.findViewById(R.id.detailsCard);
        if (place == null)
            return;
        if (sample == null)
            sample = pick(null);
        boolean rules = !CardView.hasSmallTiles(getContext());
        CardView view = makeView(sample);
        place.removeAllViews();
        place.addView(view, new FrameLayout.LayoutParams(dp(rules ? RULES_WIDTH_DP : WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
        view.setClickable(false); // the note below belongs to it
        view.setLongClickable(false);
        View both = holder.findViewById(R.id.detailsSample);
        both.setContentDescription(getContext().getString(R.string.card_tap_to_preview));
        SoundEffects.noPhoneSound(both); // the details have their own
        both.setOnClickListener(v -> showSample());
        // The row is only as high as the texts at its left otherwise
        both.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        holder.itemView.setMinimumHeight(both.getMeasuredHeight() + dp(12));
    }

    private void showSample() {
        SoundEffects.play(getContext(), SoundEffects.Sound.OPEN); // before the image is loaded
        final Card[] shown = { sample };
        CardPreview preview = new CardPreview(getContext(), makeView(sample).getDetails(false));
        preview.setNext(() -> {
            shown[0] = pick(shown[0]);
            return makeView(shown[0]).getDetails(false);
        });
        preview.show();
    }

    private CardView makeView(Card card) {
        Context context = getContext();
        CardGroup group = new CardGroup(context, true).setLayout(CardView.hasSmallTiles(context)
                ? CardView.getSmallPileLayout(context, true) : CardGroup.Layout.RULES);
        MyCard shown = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
        Strings.localizeMyCard(shown);
        CardView view = new CardView(context, group, shown);
        view.getState().onTable = true;
        return view;
    }

    /** @return a random card that games can have, but not this one. If the app has card images, it has one, too. */
    private Card pick(Card not) {
        boolean images = CardImages.isAvailable(getContext());
        List<Card> cards = new ArrayList<Card>();
        for (Card card : Cards.cardNameToCard.values()) {
            if (card != not && card.getExpansion() != null && card.getExpansion().isPlayable()
                    && (!images || CardImages.has(getContext(), card)))
                cards.add(card);
        }
        return cards.get(random.nextInt(cards.size()));
    }

    private int dp(int dp) {
        return Math.round(dp * getContext().getResources().getDisplayMetrics().density);
    }
}

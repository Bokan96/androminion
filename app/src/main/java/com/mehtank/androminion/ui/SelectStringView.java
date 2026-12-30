package com.mehtank.androminion.ui;

import java.util.List;

import android.os.SystemClock;
import android.text.Layout;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.util.ButtonSounds;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.api.Card;
import com.vdom.comms.Event;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;

/**
 * A question with a few answers, one button for each: next to each other if there are two short ones, otherwise below
 * each other, and in two columns if there are more than three cards or short answers. If the question is about a card that
 * was just revealed, that card is there too; holding it shows its details, as everywhere.
 */
public class SelectStringView extends BottomInputView {
    /** The panel can come up under a finger that is tapping something else, e.g. the pile it buys from */
    private static final long IGNORE_MS = 300;
    /** Many answers scroll, so that the panel leaves the upper half of the screen to the table */
    private static final float MAX_HEIGHT = 0.42f;
    /** How small a long text in a column can get */
    private static final float SMALLEST_TEXT = 0.8f;

    private LinearLayout page;
    private boolean answered;
    private int columns;

    /**
     * @param areCards whether the options are cards with their numbers. More than three of them are in two columns.
     * @param cards the cards that the question is about, see Strings.getRevealedCards()
     */
    public SelectStringView(GameActivity top, CharSequence header, CharSequence[] options, boolean areCards, List<Card> cards, Event.EType returnType) {
        super(top, header); // calls makeContentView
        columns = areCards && options.length > 3 ? 2 : 1;
        int width = getResources().getDisplayMetrics().widthPixels - 2 * px(SIDE_DP);
        if (cards.isEmpty()) {
            page.addView(makeAnswers(options, returnType, width));
            return;
        }
        CardRowView row = makeCards(cards);
        // One card is next to the buttons, more of them are above
        boolean one = cards.size() == 1;
        if (one) {
            row.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            width -= row.getMeasuredWidth() + px(12);
        }
        LinearLayout answers = makeAnswers(options, returnType, width);
        LinearLayout both = new LinearLayout(top);
        both.setOrientation(one ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        both.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowSize = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowSize.rightMargin = one ? px(12) : 0;
        rowSize.bottomMargin = one ? 0 : px(8);
        both.addView(row, rowSize);
        both.addView(answers, new LinearLayout.LayoutParams(one ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, one ? 1 : 0));
        page.addView(both);
    }

    private CardRowView makeCards(List<Card> cards) {
        CardGroup group = new CardGroup(top, false).setLayout(CardView.hasPictures(top) ? CardGroup.Layout.HAND_PICTURE : CardGroup.Layout.MAT);
        CardRowView row = new CardRowView(top, null);
        row.setCards(group, null);
        for (Card card : cards) {
            MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
            Strings.localizeMyCard(c);
            group.addCard(c);
        }
        return row;
    }

    /** @param width the space for the buttons: two of them are next to each other when both texts fit on one line */
    private LinearLayout makeAnswers(CharSequence[] options, Event.EType returnType, int width) {
        final long shown = SystemClock.uptimeMillis();
        LinearLayout answers = new LinearLayout(top);
        Button[] buttons = new Button[options.length];
        float half = (width - px(GAP_DP)) / 2f - 2 * px(16); // without the padding of the button
        boolean allShort = true;
        for (int i = 0; i < options.length; i++) {
            final int position = i;
            Button button = buttons[i] = ButtonSounds.newButton(top);
            button.setText(options[i]);
            button.setOnClickListener(v -> {
                if (answered || SystemClock.uptimeMillis() - shown < IGNORE_MS)
                    return;
                answered = true;
                answer(position, returnType);
            });
            allShort = allShort && Layout.getDesiredWidth(options[i], button.getPaint()) <= half;
        }
        boolean across = allShort && options.length == 2;
        if (allShort && options.length > 3)
            columns = 2;
        if (columns > 1) {
            addInColumns(answers, buttons, half);
            return answers;
        }
        answers.setOrientation(across ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(across ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, across ? 1 : 0);
            if (i > 0 && across)
                size.leftMargin = px(GAP_DP);
            else if (i > 0)
                size.topMargin = px(GAP_DP);
            answers.addView(buttons[i], size);
        }
        return answers;
    }

    /** @param space for the text of a button: a longer one gets smaller, and takes two lines if that isn't enough */
    private void addInColumns(LinearLayout answers, Button[] buttons, float space) {
        answers.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < buttons.length; i++) {
            Button button = buttons[i];
            float length = Layout.getDesiredWidth(button.getText(), button.getPaint());
            if (length > space)
                button.setTextSize(TypedValue.COMPLEX_UNIT_PX, button.getTextSize() * Math.max(SMALLEST_TEXT, space / length * 0.99f));
            if (i % columns == 0) {
                row = new LinearLayout(top);
                row.setBaselineAligned(false); // all as high as the highest one
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                size.topMargin = i > 0 ? px(GAP_DP) : 0;
                answers.addView(row, size);
            }
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            size.leftMargin = i % columns > 0 ? px(GAP_DP) : 0;
            row.addView(button, size);
        }
        for (int i = buttons.length; i % columns != 0; i++) { // the last one stays in its column
            // As high as the row, too: otherwise the row would only be as high as this
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            size.leftMargin = px(GAP_DP);
            row.addView(new Space(top), size);
        }
    }

    private void answer(int position, Event.EType returnType) {
        ((ViewGroup) getParent()).removeView(this);
        if (returnType == Event.EType.OPTION)
            top.handle(new Event(Event.EType.OPTION).setInteger(position));
        else if (returnType == Event.EType.BOOLEAN)
            top.handle(new Event(Event.EType.BOOLEAN).setBoolean(position == 0)); // "true" is always the first one
        else
            throw new RuntimeException("Got an event type I don't know how to handle!");
    }

    private static final int SIDE_DP = 16, GAP_DP = 8;

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected View makeContentView(GameActivity activity) {
        page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(px(SIDE_DP), px(2), px(SIDE_DP), px(12));
        final int maxHeight = Math.round(getResources().getDisplayMetrics().heightPixels * MAX_HEIGHT);
        ScrollView scroll = new ScrollView(activity) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                        ? maxHeight : Math.min(maxHeight, MeasureSpec.getSize(heightMeasureSpec)), MeasureSpec.AT_MOST));
            }
        };
        scroll.setScrollbarFadingEnabled(false); // it shows that there is more
        scroll.addView(page);
        return scroll;
    }
}

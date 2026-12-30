package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An amount in an answer, such as "+2 Cards" or "+$3", shown as the symbol that the cards have for it, with the number on
 * it. The words stay in the text under it, so that a screen reader still says them.
 */
class AmountSpan extends ReplacementSpan {
    /** The height of the symbol, and the space between it and the plus, as parts of the size of the text */
    private static final float SIZE = 1.5f, GAP = 0.08f;

    private static final String PLUS = "(\\+ ?)";
    /** The number, or the sign for coins with their number in it. Some translations have brackets instead of the sign. */
    private static final String NUMBER = "(\\d+|" + Strings.COIN_SIGN + "|\\(\\d+\\))";
    private static final String COIN_WORDS = words("coins?|geld|pièces?|монет[аыу]?", "コイン|现金");

    /** What to look for, in all languages, and the symbol for it. The first one that fits counts. */
    private static final Object[][] AMOUNTS = {
        { SymbolsView.TOKENS, PLUS + "?(?:" + NUMBER + "\\s*)?" + words("(?:vp|victory) tokens?|pobedonosn\\p{L}+ žeton\\p{L}*|punktemarker"
                + "|puntos? de victoria|fichas? de (?:victoria|pv)|jetons? (?:victoire|pv)|overwinningsfiches?|жетон\\p{L}* по", "勝利点トークン|分数指示物") },
        { SymbolsView.BUYS, PLUS + "(?:" + NUMBER + "\\s*)?" + words("buys?|kupovin[aeu]|kauf|käufe|compras?|achats?|aanschaf|покупк[аиу]", "カードを購入|購入|购买") },
        { SymbolsView.ACTIONS, PLUS + "(?:" + NUMBER + "\\s*)?" + words("actions?|akcij[aeu]|aktion(?:en)?|acci(?:ón|ones)|acties?|действи[еяй]", "アクション|行动") },
        { SymbolsView.CARDS, PLUS + "(?:" + NUMBER + "\\s*)?" + words("cards?|kart[aeu]|karata|karten?|cartas?|cartes?|kaart(?:en)?|карт[аыу]?", "カードを引く|手牌") },
        // These tokens look like coins, so the word stays next to them
        { SymbolsView.COINS, PLUS + "(\\d+)(?=\\s*(?:coffers|škrinj|cofres|coffre))" },
        { SymbolsView.COINS, PLUS + "(\\d+)\\s*" + COIN_WORDS },
        { SymbolsView.COINS, PLUS + "(\\(\\d+\\))(?:\\s*" + COIN_WORDS + ")?" },
        { SymbolsView.COINS, PLUS + "?(" + Strings.COIN_SIGN + ")" },
    };
    private static final Pattern[] PATTERNS = new Pattern[AMOUNTS.length];
    static {
        for (int i = 0; i < AMOUNTS.length; i++)
            PATTERNS[i] = Pattern.compile((String) AMOUNTS[i][1], Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** @param joined words of languages that have no spaces between them */
    private static String words(String separate, String joined) {
        return "(?:(?:" + separate + ")(?!\\p{L})|" + joined + ")";
    }

    private final Context context;
    private final int symbol;
    private final String plus, number;

    private AmountSpan(Context context, int symbol, boolean plus, String number) {
        this.context = context;
        this.symbol = symbol;
        this.plus = plus ? "+" : "";
        this.number = number;
    }

    /** @return the text with symbols for all amounts in it */
    static CharSequence addTo(Context context, CharSequence text) {
        SpannableString result = new SpannableString(text);
        for (int i = 0; i < PATTERNS.length; i++) {
            Matcher matcher = PATTERNS[i].matcher(text);
            while (matcher.find()) {
                int start = matcher.start(), end = matcher.end();
                if (result.getSpans(start, end, AmountSpan.class).length == 0)
                    result.setSpan(new AmountSpan(context, (Integer) AMOUNTS[i][0], matcher.group(1) != null, getNumber(matcher.group(2))),
                            start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return result;
    }

    private static String getNumber(String amount) {
        if (amount == null)
            return "";
        return amount.matches(Strings.COIN_SIGN) ? Strings.getCoinNumber(amount.charAt(0)) : amount.replaceAll("[()]", "");
    }

    private float getPlusWidth(Paint paint) {
        return plus.isEmpty() ? 0 : paint.measureText(plus) + paint.getTextSize() * GAP - SymbolsView.getMargin(symbol, Math.round(paint.getTextSize() * SIZE));
    }

    @Override
    public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        int size = Math.round(paint.getTextSize() * SIZE);
        if (fm != null) { // the line gets as high as the symbol
            paint.getFontMetricsInt(fm);
            float middle = -NumberView.getBaselineBelowMiddle(paint), half = SymbolsView.getHeight(symbol, size) / 2f;
            fm.ascent = Math.min(fm.ascent, (int) Math.floor(middle - half));
            fm.descent = Math.max(fm.descent, (int) Math.ceil(middle + half));
            fm.top = Math.min(fm.top, fm.ascent);
            fm.bottom = Math.max(fm.bottom, fm.descent);
        }
        return Math.round(getPlusWidth(paint) + SymbolsView.getWidth(symbol, size) - SymbolsView.getMargin(symbol, size) / 2);
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
        canvas.drawText(plus, x, y, paint);
        int size = Math.round(paint.getTextSize() * SIZE);
        float middle = y - NumberView.getBaselineBelowMiddle(paint); // of the digits, which are as high as capital letters
        SymbolsView.draw(context, canvas, symbol, number, Math.round(x + getPlusWidth(paint)),
                Math.round(middle - SymbolsView.getHeight(symbol, size) / 2f), size, SymbolsView.makePaint());
    }
}

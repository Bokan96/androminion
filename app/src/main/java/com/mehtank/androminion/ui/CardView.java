package com.mehtank.androminion.ui;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Locale;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View.OnLongClickListener;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.documentfile.provider.DocumentFile;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.CardStatus;
import com.mehtank.androminion.util.CheckableEx;
import com.mehtank.androminion.util.Editions;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.FileManager;
import com.mehtank.androminion.util.PlayerAdapter;
import com.mehtank.androminion.util.ThemeSetter;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.PlayerSupplyToken;
import com.vdom.core.Type;

/**
 * Corresponds to a single card that is visible on the 'table'
 *
 */
public class CardView extends FrameLayout implements OnLongClickListener, CheckableEx {
    private static final String TAG = "CardView";

    private TextView name;
    private View cardBox;
    private TextView cost, debtCost, countLeft, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
    /** The same token in the middle of the picture, or null on a tile without one, see setPileTradeRouteTokens() */
    private View tradeRouteInMiddle;
    /** What a basic card is worth, at the same place, or null on other tiles, see setShowsValue() */
    private CardValueView valueInMiddle;
    private int numEmbargos;
    private int numPileVpTokens;
    private int numPileDebtTokens;
    private int numPileTradeRouteTokens;
    private LinearLayout tokens;
    private TextView checked;
    private TextView cardDesc;
    private PlayerAdapter players;

    /** Space for the name above a picture */
    private static final float NAME_HEIGHT = 3.2f;
    /** The same for a card in the hand, with a slightly bigger name */
    private static final float HAND_NAME_HEIGHT = 3.3f;
    /** The same for a wide tile, where the name has a single line */
    private static final float WIDE_NAME_HEIGHT = 2.3f;
    /** How far a selected card in a row sticks out */
    private static final int SELECTED_OFFSET_DP = 7;
    /** The same on the table, where the cards are closer together; a selected card also casts a shadow */
    private static final int TABLE_OFFSET_DP = 4, SELECTED_SHADOW_DP = 6;
    private static final float SELECTED_BORDER_DP = 4, GAINED_BORDER_DP = 3;
    /** See setGained() */
    private boolean gained;

    private CardGroup.Layout layout;
    /** The height of the tile, see getTileHeight() */
    private float tileUnits;
    private SymbolsView symbols;
    private boolean shaded;
    private TileDrawable tile;
    /** Whether the tile shows the card's picture, in the Images style */
    private boolean pictureShown;
    /** A selected pile's picture pans slowly back and forth, see updatePan() */
    private ValueAnimator panAnimator, zoomAnimator;
    private static final long PAN_MS = 6000, ZOOM_MS = 700;
    /**
     * Options of the Images style: the selected pile's picture pans, the cards in hand show what they give, and the
     * basic piles what they are worth
     */
    private boolean panPictures = true, handIcons = true, basicIcons = true;
    /** A Minimal tile, or the space above a picture, is lower with the name on one line, by about one line, see setUpName() */
    private static final float ONE_LINE_SAVED = 1.3f;
    /** See makeRoomForStripe() */
    private int stripeShift = 0;

    /** The keys of two card styles in the settings, see getStyle() */
    public static final String STYLE_MINIMAL = "viewstyle-minimal", STYLE_CONDENSED = "viewstyle-condensed";
    private int specialBorderColor;
    private Context top;
    private boolean hideCountLeft;

    private int[][] currentTokens;
    private int[] currentPerPlayerTokens;
    private static final int MAX_TOKENS_ON_CARD = 4;

    CardGroup parent;
    private CardState state;

    /**
     * Whether the player can pick this card right now. NONE means there is nothing to pick, and GAINABLE that the player
     * gets such a card for those that are selected now, see SelectCardOptions.gainCosts.
     */
    public enum Choice { NONE, ALLOWED, NOT_ALLOWED, GAINABLE }

    /**
     * Information about a card type opened, onTable, indicator, order
     */
    static public class CardState {
        public MyCard c; // card type
        public boolean opened; // was selected
        public boolean onTable;
        public String indicator;
        public int order;
        public boolean shade;
        /** The coins that the card gives now if that isn't always the same, or -1, see GameStatus.handCoins */
        public int coins = -1;
        /** What a Victory card is worth now, or -1 for what is printed on it, see GameStatus.handPoints */
        public int points = -1;
        public Choice choice = Choice.NONE;
        /** Whether the card asks the player something now, see GameTable.setAsker() */
        public boolean asks;

        public CardState(MyCard c) {
            this(c, false, "", -1, false);
        }

        public CardState(MyCard c, boolean opened, String indicator, int order) {
            this(c, opened, indicator, order, false);
        }

        public CardState(MyCard c, boolean opened, String indicator, int order, boolean shade) {
            this.c = c;
            this.opened = opened;
            this.indicator = indicator;
            this.order = order;
            this.shade = shade;
        }
    }

    public CardView(Context context) {
        this(context, null);
    }

    public CardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context, null, null);
    }

    public CardView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context, null, null);
    }

    public CardView(Context context, CardGroup parent, MyCard c) {
        super(context);
        init(context, parent, c);
    }

    private void init(Context context, CardGroup parent, MyCard c) {
        this.parent = parent;
        this.top = context;

        layout = parent != null ? parent.getLayout() : CardGroup.Layout.WIDE;

        LayoutInflater.from(context).inflate(layout.id, this, true);

        name = (TextView) findViewById(R.id.name);
        cardBox = findViewById(R.id.cardBox);
        symbols = (SymbolsView) findViewById(R.id.symbols);
        cost = (TextView) findViewById(R.id.cost);
        debtCost = (TextView) findViewById(R.id.debtCost);
        countLeft = (TextView) findViewById(R.id.countLeft);
        embargos = (TextView) findViewById(R.id.embargos);
        pileVpTokens = (TextView) findViewById(R.id.pileVpTokens);
        pileDebtTokens = (TextView) findViewById(R.id.pileDebtTokens);
        pileTradeRouteTokens = (TextView) findViewById(R.id.pileTradeRouteTokens);
        tradeRouteInMiddle = findViewById(R.id.tradeRouteInMiddle);
        valueInMiddle = findViewById(R.id.valueInMiddle);
        tokens = (LinearLayout) findViewById(R.id.tokens);
        checked = (TextView) findViewById(R.id.checked);
        cardDesc = (TextView) findViewById(R.id.cardDesc);

        if (cardDesc != null)
            cardDesc.setVisibility(layout == CardGroup.Layout.RULES ? VISIBLE : GONE);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        panPictures = prefs.getBoolean("pan_pictures", true);
        handIcons = prefs.getBoolean("hand_icons", true);
        basicIcons = prefs.getBoolean("basic_icons", true);
        boolean oneLine = setUpName(context, prefs);
        tileUnits = layout.height - (oneLine && layout == CardGroup.Layout.MINI ? ONE_LINE_SAVED : 0);
        cardBox.getLayoutParams().height = getTileHeight(getResources(), tileUnits);
        tile = new TileDrawable(getResources().getDisplayMetrics().density);
        cardBox.setBackground(tile);
        if (layout == CardGroup.Layout.PICTURE) {
            name.getLayoutParams().height = getTileHeight(getResources(), NAME_HEIGHT - (oneLine ? ONE_LINE_SAVED : 0));
        } else if (layout == CardGroup.Layout.HAND_PICTURE) {
            name.getLayoutParams().height = getTileHeight(getResources(), HAND_NAME_HEIGHT - (oneLine ? ONE_LINE_SAVED : 0));
        } else if (layout == CardGroup.Layout.PICTURE_WIDE) {
            name.getLayoutParams().height = getTileHeight(getResources(), WIDE_NAME_HEIGHT);
        }
        if (layout.id == R.layout.view_card_hand || layout.id == R.layout.view_card_hand_picture) {
            setBackgroundResource(R.drawable.card_back); // a dimmed card must not show the card below it
        }

        state = new CardState(null);

        if (c != null) {
            setCard(c);
        }
    }

    /**
     * In the styles Minimal and Images, names can stay on one line, see FittingTextView.setOneLine(): on the board, in
     * the hand and wherever else the cards are tiles of these styles. That leaves more room for the pictures.
     * @return whether the name is on one line
     */
    private boolean setUpName(Context context, SharedPreferences prefs) {
        boolean tile = layout != CardGroup.Layout.WIDE && layout != CardGroup.Layout.RULES;
        if (!hasSmallTiles(context) || !tile || !prefs.getBoolean("one_line_names", false) || !(name instanceof FittingTextView))
            return false;
        ((FittingTextView) name).setOneLine(prefs.getBoolean("scroll_names", true));
        return true;
    }

    /** The layouts have room for the stripe on the left. Without it, everything moves a little, so that the name is in the middle. */
    private void makeRoomForStripe(boolean stripe) {
        int half = stripe ? 0 : Math.round(TileDrawable.STRIPE_DP / 2f * getResources().getDisplayMetrics().density);
        if (half != stripeShift) {
            int by = half - stripeShift;
            cardBox.setPadding(cardBox.getPaddingLeft() - by, cardBox.getPaddingTop(), cardBox.getPaddingRight() + by, cardBox.getPaddingBottom());
            stripeShift = half;
        }
    }

    public MyCard getCard() {
        return state.c;
    }

    public void setCard(MyCard c) {
        this.state.c = c;

        if (cardDesc != null) {
            cardDesc.setText(c.desc);
        }

        if (c.costPotion) {
            cost.setBackgroundResource(R.drawable.coinpotion);
        } else {
            cost.setBackgroundResource(R.drawable.coin);
        }

        if (c.debtCost > 0) {
            debtCost.setVisibility(VISIBLE);
        } else {
            debtCost.setVisibility(GONE);
        }

        if (c.isPrize || c.isLandmark || c.isWay || c.isAlly || (c.debtCost > 0 && !c.costPotion && c.cost == 0)) {
            cost.setVisibility(GONE);
        } else {
            cost.setVisibility(VISIBLE);
        }

        if (c.isEvent || c.isProject || c.isLandmark || c.isWay || c.isAlly) {
            hideCountLeft = true;
        }

        if (c.isBane) {
            specialBorderColor = getResources().getColor(R.color.baneBorder);
        } else if (c.isObeliskCard) {
            specialBorderColor = getResources().getColor(R.color.cardLandmark);
        } else if (c.isStash) {
            specialBorderColor = getResources().getColor(R.color.stashBorder);
        } else {
            specialBorderColor = 0;
        }

        name.setText(c.name, TextView.BufferType.SPANNABLE);
        if (cost != null) {
            setCost(GameTable.getCardCost(c), c.isOverpay, c.debtCost);
        }
        if (layout.isHand()) {
            cost.setVisibility(GONE);
            debtCost.setVisibility(GONE);
        }
        boolean hasPicture = false;
        pictureShown = false;
        if (layout == CardGroup.Layout.PICTURE || layout == CardGroup.Layout.PICTURE_WIDE) {
            CardImages.Art art = CardImages.getArt(getContext(), c);
            hasPicture = art != null;
            pictureShown = hasPicture;
            tile.setArt(art, name.getLayoutParams().height, false);
            countLeft.setBackgroundResource(hasPicture ? R.drawable.count_badge_picture : R.drawable.count_badge);
            countLeft.setTextColor(hasPicture ? Color.WHITE : getThemeColor(R.attr.tableTextColor));
        } else if (layout == CardGroup.Layout.HAND_PICTURE) {
            // What the card gives stays visible on the picture, because it matters when playing, unless it is turned
            // off in the settings; a card without a picture always shows it
            CardImages.Art art = CardImages.getArt(getContext(), c);
            hasPicture = art != null && !handIcons;
            tile.setArt(art, name.getLayoutParams().height, !hasPicture);
        }
        if (symbols != null) {
            symbols.setCard(layout.showsSymbols && !hasPicture ? Cards.cardNameToCard.get(c.originalSafeName) : null, state.coins, state.points);
        }

        setTileColors(getContext(), tile, c);
        makeRoomForStripe(PreferenceManager.getDefaultSharedPreferences(getContext()).getBoolean("type_strip", true));
        updateTile();
    }

    static void setTileColors(Context context, TileDrawable tile, MyCard c) {
        TypedArray colors = context.obtainStyledAttributes(getStyleForCard(c), R.styleable.CardTile);
        int typeColor = colors.getColor(R.styleable.CardTile_cardColor, 0);
        int secondTypeColor = colors.getColor(R.styleable.CardTile_cardSecondColor, typeColor);
        colors.recycle();
        tile.setStripe(PreferenceManager.getDefaultSharedPreferences(context).getBoolean("type_strip", true));
        tile.setCard(getThemeColor(context, R.attr.tileColor), typeColor, secondTypeColor);
        tile.setBorder(getThemeColor(context, R.attr.tileBorderColor), 1);
    }

    /** @return whether the other card is the same one, in the same state */
    boolean looksLike(CardView other) {
        return state.c.name.equals(other.state.c.name) && state.shade == other.state.shade && state.coins == other.state.coins
                && state.points == other.state.points;
    }

    /** @return the key of the card style in the settings: Minimal with the card icons is Condensed */
    public static String getStyle(Context context) {
        return getStyle(context, PreferenceManager.getDefaultSharedPreferences(context).getString("viewstyle", context.getString(R.string.pref_viewstyle_default)));
    }

    /** @return the style with this key, which is Condensed for Minimal with the card icons */
    public static String getStyle(Context context, String style) {
        if (STYLE_MINIMAL.equals(style) && PreferenceManager.getDefaultSharedPreferences(context).getBoolean("minimal_icons", false))
            return STYLE_CONDENSED;
        return style;
    }

    /** @return the card style with all its options: when this changes, the tiles have to be made again */
    public static String getStyleWithOptions(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return getStyle(context) + prefs.getBoolean("one_line_names", false) + prefs.getBoolean("scroll_names", true)
                + prefs.getBoolean("pan_pictures", true) + prefs.getBoolean("hand_icons", true)
                + prefs.getBoolean("basic_icons", true) + prefs.getBoolean("type_strip", true);
    }

    /** @return whether the piles are small squares, with symbols or with pictures, and not wide tiles with the rules */
    public static boolean hasSmallTiles(Context context) {
        return !"viewstyle-descriptive".equals(getStyle(context));
    }

    public static boolean hasPictures(Context context) {
        return "viewstyle-images".equals(getStyle(context)) && CardImages.isAvailable(context);
    }

    /**
     * @param notAPile an event or another card that isn't a pile, which has no count
     * @return how small tiles look in the card style from the settings: also in the style with the rules, where
     * only the board has wide tiles
     */
    public static CardGroup.Layout getSmallPileLayout(Context context, boolean notAPile) {
        return getSmallPileLayout(getStyle(context), CardImages.isAvailable(context), notAPile);
    }

    /** The same for a card style, see getStyle() */
    public static CardGroup.Layout getSmallPileLayout(String style, boolean picturesAvailable, boolean notAPile) {
        if ("viewstyle-minimal".equals(style))
            return CardGroup.Layout.MINI;
        if ("viewstyle-images".equals(style) && picturesAvailable)
            return CardGroup.Layout.PICTURE;
        return notAPile ? CardGroup.Layout.SQUARE_LOW : CardGroup.Layout.SQUARE;
    }

    /** @return the layout for Events and the like on the start page, where they are wider than high */
    public static CardGroup.Layout getWideLayout(Context context) {
        CardGroup.Layout layout = getSmallPileLayout(context, true);
        return layout == CardGroup.Layout.PICTURE ? CardGroup.Layout.PICTURE_WIDE : layout;
    }

    /** See CardGroup.setSqueeze() */
    public void setSqueeze(float squeeze) {
        int height = getTileHeight(getResources(), tileUnits - squeeze * (layout.height - layout.lowest));
        if (cardBox.getLayoutParams().height == height)
            return;
        cardBox.getLayoutParams().height = height;
        cardBox.requestLayout();
    }

    /** Height of a tile. All tiles in a grid need the same height. */
    static int getTileHeight(Resources resources, float units) {
        return Math.round(resources.getDimension(R.dimen.tile_unit) * units);
    }

    private int getThemeColor(int attribute) {
        return getThemeColor(getContext(), attribute);
    }

    public static int getThemeColor(Context context, int attribute) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }

    /** Shows whether the card is selected, can be selected, or is empty or not in play. */
    private void updateTile() {
        if (state.opened) {
            tile.setBorder(getThemeColor(R.attr.selectedColor), SELECTED_BORDER_DP);
        } else if (gained || state.asks || state.choice == Choice.GAINABLE) {
            tile.setBorder(getThemeColor(R.attr.accentColor), GAINED_BORDER_DP);
        } else if (specialBorderColor != 0) {
            tile.setBorder(specialBorderColor, 2);
        } else if (state.choice == Choice.ALLOWED) {
            tile.setBorder(getThemeColor(R.attr.tableMutedTextColor), 1.5f);
        } else {
            tile.setBorder(getThemeColor(R.attr.tileBorderColor), 1);
        }
        updateLift();
        cardBox.setAlpha(shaded ? 0.4f : state.choice == Choice.NOT_ALLOWED && !state.opened && !state.asks ? 0.65f : 1);
        updatePan();
    }

    /**
     * A selected card rises above the others, in the hand and on the table: smoothly when it is tapped, at once when
     * the tile gets another card. A tile is filled again after every tap, so it only moves if that changes anything.
     */
    private void updateLift() {
        float target = state.opened ? 1 : 0;
        boolean sameCard = liftedCard == state.c;
        liftedCard = state.c;
        if (target == liftTarget && sameCard)
            return;
        liftTarget = target;
        if (liftAnimator != null)
            liftAnimator.cancel();
        if (!sameCard || !isShown() || !animationsOn()) {
            setLift(target);
            return;
        }
        liftAnimator = ValueAnimator.ofFloat(lift, target);
        liftAnimator.setDuration(LIFT_MS);
        liftAnimator.setInterpolator(new DecelerateInterpolator());
        liftAnimator.addUpdateListener(animator -> setLift((float) animator.getAnimatedValue()));
        liftAnimator.start();
    }

    /** @param part 0 in its place, 1 raised */
    private void setLift(float part) {
        lift = part;
        float density = getResources().getDisplayMetrics().density;
        setTranslationY(-(layout.isHand() ? SELECTED_OFFSET_DP : TABLE_OFFSET_DP) * density * part);
        setTranslationZ(SELECTED_SHADOW_DP * density * part);
    }

    /** The tile gives way a little under the finger. Scale is also what dipAndPop() uses; the later one wins. */
    @Override
    public void setPressed(boolean pressed) {
        boolean changes = pressed != isPressed();
        super.setPressed(pressed);
        if (changes && isShown() && animationsOn())
            animate().scaleX(pressed ? PRESSED_SCALE : 1).scaleY(pressed ? PRESSED_SCALE : 1).setDuration(pressed ? PRESS_MS : RELEASE_MS).start();
    }

    /**
     * In the Images style, the picture of a selected pile on the table, e.g. the one to buy, pans slowly back and forth:
     * it comes a little closer and moves across, see TileDrawable.setPan(). Not when the system turns animations off,
     * nor when the player turns it off in the settings.
     */
    private void updatePan() {
        boolean on = panPictures && pictureShown && state.opened && state.onTable && isAttachedToWindow() && animationsOn();
        if (on == (panAnimator != null))
            return;
        if (!on) {
            stopPan();
            return;
        }
        final float[] now = { 0.5f, 0 }; // where the picture is and how close, see TileDrawable.setPan()
        panAnimator = ValueAnimator.ofFloat(0, 1);
        panAnimator.setDuration(PAN_MS);
        panAnimator.setRepeatMode(ValueAnimator.REVERSE);
        panAnimator.setRepeatCount(ValueAnimator.INFINITE);
        panAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        panAnimator.addUpdateListener(animator -> {
            now[0] = (float) animator.getAnimatedValue();
            tile.setPan(now[0], now[1]);
        });
        zoomAnimator = ValueAnimator.ofFloat(0, 1);
        zoomAnimator.setDuration(ZOOM_MS);
        zoomAnimator.setInterpolator(new DecelerateInterpolator());
        zoomAnimator.addUpdateListener(animator -> {
            now[1] = (float) animator.getAnimatedValue();
            tile.setPan(now[0], now[1]);
        });
        panAnimator.start();
        panAnimator.setCurrentPlayTime(PAN_MS / 2); // from the middle, where the picture is now
        zoomAnimator.start();
    }

    private void stopPan() {
        if (panAnimator != null)
            panAnimator.cancel();
        if (zoomAnimator != null)
            zoomAnimator.cancel();
        panAnimator = zoomAnimator = null;
        tile.setPan(0.5f, 0);
    }

    /** @return the place of the tile in this view */
    Rect getTileBounds() {
        Rect bounds = new Rect(0, 0, cardBox.getWidth(), cardBox.getHeight());
        offsetDescendantRectToMyCoords(cardBox, bounds);
        return bounds;
    }

    private boolean animationsOn() {
        return animationsOn(getContext());
    }

    /** @return whether the system plays animations; they can be turned off in the developer options */
    public static boolean animationsOn(Context context) {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) > 0;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updatePan(); // a selected pile that comes back on the screen
    }

    @Override
    protected void onDetachedFromWindow() {
        stopPan();
        super.onDetachedFromWindow();
    }

    private static int getStyleForCard(MyCard c) {
        if (c.isReaction && c.isVictory) {
            return R.style.CardView_Reaction_Victory;
        } else if (c.isReaction && c.isTreasure) {
            return R.style.CardView_Treasure_Reaction;
        } else if (c.isDuration && c.isReaction) {
            return R.style.CardView_Duration_Reaction;
        } else if (c.isShelter && c.isVictory) {
            return R.style.CardView_Shelter_Victory;
        } else if (c.isShelter && c.isReaction) {
            return R.style.CardView_Shelter_Reaction;
        } else if (c.isAttack && c.isReaction) {
            return R.style.CardView_Attack_Reaction;
        } else if (c.isReaction) {
            return R.style.CardView_Reaction;
        } else if (c.isDuration && c.isAttack && c.isNight) {
            return R.style.CardView_Night_Duration_Attack;
        } else if (c.isDuration && c.isNight) {
            return R.style.CardView_Night_Duration;
        } else if (c.isDuration && c.isAttack) {
            return R.style.CardView_Duration_Attack;
        } else if (c.isDuration) {
            return R.style.CardView_Duration;
        } else if (c.isReserve && c.isVictory) {
            return R.style.CardView_Reserve_Victory;
        } else if (c.isReserve && c.isTreasure) {
            return R.style.CardView_Treasure_Reserve;
        } else if (c.isReserve) {
            return R.style.CardView_Reserve;
        } else if (c.isRuins) {
            return R.style.CardView_Ruins;
        } else if (c.isVictory && c.isAttack) {
            return R.style.CardView_Attack_Victory;
        } else if (c.isTreasure && c.isAttack) {
            return R.style.CardView_Treasure_Attack;
        } else if (c.isAttack && c.isNight && c.isAction) {
            return R.style.CardView_Action_Night_Attack;
        } else if (c.isAttack && c.isNight) {
            return R.style.CardView_Night_Attack;
        } else if (c.isAttack) {
            return R.style.CardView_Attack;
        } else if (c.isAction && c.isVictory) {
            return R.style.CardView_Victory_Action;
        } else if (c.isTreasure && c.isPotion) {
            return R.style.CardView_Treasure_Potion;
        } else if (c.isTreasure && c.isAction) {
            return R.style.CardView_Treasure_Action;
        } else if (c.isTreasure) {
            return c.isVictory ? R.style.CardView_Treasure_Victory : R.style.CardView_Treasure;
        } else if (c.isCurse) {
            return R.style.CardView_Curse;
        } else if (c.isVictory) {
            return R.style.CardView_Victory;
        } else if (c.isNight) {
            return R.style.CardView_Night;
        } else if (c.isShelter) {
            return R.style.CardView_Shelter;
        } else if (c.isEvent) {
            return R.style.CardView_Event;
        } else if (c.isProject) {
            return R.style.CardView_Project;
        } else if (c.isLandmark) {
            return R.style.CardView_Landmark;
        } else if (c.isWay) {
            return R.style.CardView_Way;
        } else if (c.isAlly) {
            return R.style.CardView_Event;
        } else {
            return R.style.CardView_Action;
        }
    }

    @Override
    public boolean isChecked() {
        return state.opened;
    }

    @Override
    public void toggle() {
        setChecked(!state.opened);
    }

    @Override
    public void setChecked(boolean arg0) {
        setChecked(arg0, -1, "");
    }

    @Override
    public void setChecked(boolean arg0, String indicator) {
        setChecked(arg0, -1, indicator);
    }

    @Override
    public void setChecked(boolean arg0, int order, String indicator) {
        state.opened = arg0;
        state.indicator = indicator;
        state.order = order;
        // A number if the order matters. Otherwise the gold frame and the raised card show the choice.
        checked.setText(order >= 0 ? String.valueOf(order + 1) : "");
        checked.setVisibility(state.opened && order >= 0 ? VISIBLE : GONE);
        updateCount();
        updateTile();
    }

    /** An empty or banned pile gets a red cross over its tile, see TileDrawable.setCrossed(); not a card that isn't a pile */
    public void setCross(boolean cross, boolean banned) {
        tile.setCrossed(cross && !hideCountLeft, banned);
    }

    /** Whether the card was gained in the turn that the graph shows after a game: its tile gets a gold edge */
    public void setGained(boolean gained) {
        if (this.gained == gained)
            return;
        this.gained = gained;
        updateTile();
    }

    View getCostView() {
        return cost;
    }

    View getCountView() {
        return countLeft;
    }

    /** For a list of cards someone has, where the cost doesn't matter, e.g. the cards in your deck */
    public void hideCost() {
        cost.setVisibility(GONE);
        debtCost.setVisibility(GONE);
    }

    /** @return the number that the tile shows */
    int getCountLeft() {
        CharSequence number = countLeft.getText();
        return number.length() == 0 ? 0 : Integer.parseInt(number.toString());
    }

    public void setCountLeft(int s) {
        countLeft.setText(String.valueOf(s));
        updateCount();

        if (s == 0)
            shade(true);
        else
            shade(false);
    }

    private static final float PRESSED_SCALE = 0.97f;
    private static final long PRESS_MS = 60, RELEASE_MS = 120, LIFT_MS = 120;
    private float lift, liftTarget;
    /** The card that the tile had when it was last raised or lowered */
    private MyCard liftedCard;
    private ValueAnimator liftAnimator;

    private static final float DIP_SCALE = 0.96f, POP_SCALE = 1.3f;
    private static final long DIP_MS = 110, RISE_MS = 150, POP_MS = 250;

    /**
     * A short, gentle dip of the pile, while its number grows a little and shrinks back to its size: someone has
     * bought or gained a card from it, see GameTable.setSupplySizes(). Not when the system turns animations off.
     */
    public void dipAndPop() {
        if (countLeft == null || !isShown() || !animationsOn())
            return;
        animate().cancel();
        setScaleX(1);
        setScaleY(1);
        animate().scaleX(DIP_SCALE).scaleY(DIP_SCALE).setDuration(DIP_MS)
                .withEndAction(() -> animate().scaleX(1).scaleY(1).setDuration(RISE_MS).start()).start();
        countLeft.animate().cancel();
        countLeft.setScaleX(POP_SCALE);
        countLeft.setScaleY(POP_SCALE);
        countLeft.animate().scaleX(1).scaleY(1).setDuration(POP_MS).start();
    }

    private static final int EXPANSION_DP = 15;
    /** The expansion whose symbol the tile has, or null */
    private Expansion expansion;

    /** Shows the symbol of the card's expansion where a pile has its number of cards, or not with null */
    public void setExpansion(Expansion expansion) {
        if (countLeft == null || expansion == null && this.expansion == null)
            return;
        Drawable symbol = expansion == null ? null : ExpansionIcons.getNarrow(getContext(), expansion, EXPANSION_DP);
        this.expansion = symbol == null ? null : expansion;
        if (symbol != null)
            symbol.setTint(countLeft.getCurrentTextColor()); // which depends on the picture behind it
        countLeft.setText("");
        countLeft.setCompoundDrawables(symbol, null, null, null);
        countLeft.setContentDescription(symbol == null ? null : Strings.getExpansionName(Editions.getFirst(expansion)));
        updateCount();
    }

    private void updateCount() {
        if (countLeft == null)
            return; // not a pile
        if (expansion != null) {
            countLeft.setVisibility(VISIBLE);
            return;
        }
        // A small tile has no room for both the pile count and the number of a choice in order, nor has a wide tile
        // in a row of five. A selected tile without a number keeps its count.
        boolean isSmallSquare = layout.id == R.layout.view_card_square || layout == CardGroup.Layout.PICTURE
                || layout == CardGroup.Layout.PICTURE_WIDE || layout == CardGroup.Layout.MINI;
        boolean hidden = hideCountLeft || !state.onTable || isSmallSquare && state.opened && state.order >= 0;
        countLeft.setVisibility(hidden ? GONE : VISIBLE);
    }

    public void shade(boolean on) {
        shaded = on;
        updateTile();
    }

    public void setEmbargos(int s) {
        numEmbargos = s;
        if (s != 0) {
            embargos.setText(String.valueOf(s));
            embargos.setVisibility(VISIBLE);
        } else {
            embargos.setVisibility(GONE);
        }
    }

    public void setPileVpTokens(int val) {
        numPileVpTokens = val;
        if (val != 0) {
            pileVpTokens.setText(String.valueOf(val));
            pileVpTokens.setVisibility(VISIBLE);
        } else {
            pileVpTokens.setVisibility(GONE);
        }
    }

    public void setPileDebtTokens(int val) {
        numPileDebtTokens = val;
        if (val != 0) {
            pileDebtTokens.setText(String.valueOf(val));
            pileDebtTokens.setVisibility(VISIBLE);
        } else {
            pileDebtTokens.setVisibility(GONE);
        }
    }

    /**
     * A Victory pile has one token or none, Trade Route itself all that it has got, with their number. On a Victory pile
     * with a picture, the token is in the middle. If a small square has others, it is next to them. So this comes after them.
     * @param onWay how many of them are still rolling to Trade Route, see CardFlights: they don't count yet
     */
    public void setPileTradeRouteTokens(int val, int onWay) {
        numPileTradeRouteTokens = val;
        boolean collects = isTradeRoute(state.c);
        int shown = collects ? Math.max(0, val - onWay) : val;
        pileTradeRouteTokens.setText(collects ? String.valueOf(shown) : "");
        boolean isAlone = numEmbargos == 0 && numPileVpTokens == 0 && numPileDebtTokens == 0 && tokens.getChildCount() == 0;
        boolean inMiddle = tradeRouteInMiddle != null && pictureShown && !collects && val != 0 && (isAlone || layout == CardGroup.Layout.PICTURE_WIDE);
        if (tradeRouteInMiddle != null)
            tradeRouteInMiddle.setVisibility(inMiddle ? VISIBLE : GONE);
        pileTradeRouteTokens.setVisibility(val == 0 || inMiddle ? GONE : shown == 0 ? INVISIBLE : VISIBLE); // the first one needs its place
    }

    /** @param shows whether a basic pile has the coins or the points of its card in the middle, if it has a picture */
    public void setShowsValue(boolean shows) {
        if (valueInMiddle != null)
            valueInMiddle.setVisibility(shows && basicIcons && pictureShown
                    && valueInMiddle.setCard(Cards.cardNameToCard.get(state.c.originalSafeName)) ? VISIBLE : GONE);
    }

    static boolean isTradeRoute(MyCard card) {
        return card != null && Cards.tradeRoute.getSafeName().equals(card.originalSafeName);
    }

    /** @return the picture of the token, whether it can be seen or not */
    View getTradeRouteToken() {
        return tradeRouteInMiddle != null && tradeRouteInMiddle.getVisibility() == VISIBLE ? tradeRouteInMiddle : pileTradeRouteTokens;
    }

    /** Another token has arrived at Trade Route: the number grows a little and shrinks back to its size */
    void popTradeRouteToken() {
        if (!isShown() || !animationsOn())
            return;
        pileTradeRouteTokens.animate().cancel();
        pileTradeRouteTokens.setScaleX(POP_SCALE);
        pileTradeRouteTokens.setScaleY(POP_SCALE);
        pileTradeRouteTokens.animate().scaleX(1).scaleY(1).setDuration(POP_MS).start();
    }

    public void setTokens(int[][] newTokens, PlayerAdapter players, int[] perPlayerTokens) {
        this.players = players;
        if (Arrays.deepEquals(newTokens, currentTokens) && Arrays.equals(perPlayerTokens, currentPerPlayerTokens)) {
            return;
        }
        currentPerPlayerTokens = perPlayerTokens;
        currentTokens = newTokens;
        tokens.removeAllViews();
        int numTokens = countTokens(newTokens);
        if (numTokens > MAX_TOKENS_ON_CARD) {
            if (countPlayersWithTokens(newTokens) > MAX_TOKENS_ON_CARD) {
                tokens.addView(getViewForToken(-1, -1, numTokens, perPlayerTokens));
                return;
            }
            for (int i = 0; i < newTokens.length; ++i) {
                int numPlayerTokens = newTokens[i].length;
                if (numPlayerTokens == 0)
                    continue;
                tokens.addView(getViewForToken(i, -1, numPlayerTokens, perPlayerTokens));
            }
            return;
        }

        for (int i = 0; i < newTokens.length; ++i) {
            int[] playerTokens = newTokens[i];
            for (int tokenId : playerTokens) {
                View tokenView = getViewForToken(i, tokenId, -1, perPlayerTokens);
                if (tokenView != null)
                    tokens.addView(tokenView);
            }
        }
    }

    private int countPlayersWithTokens(int[][] tokensPerPlayer) {
        int result = 0;
        for (int[] tokens : tokensPerPlayer) {
            if (tokens.length > 0)
                result++;
        }
        return result;
    }

    private int countTokens(int[][] tokensPerPlayer) {
        int result = 0;
        for (int[] tokens : tokensPerPlayer) {
            result += tokens.length;
        }
        return result;
    }

    private View getViewForToken(int player, int tokenId, int multiplier, int[] perPlayerTokens) {
        int backgroundId = R.drawable.circulartoken;
        String text;
        PlayerSupplyToken tokenType = PlayerSupplyToken.getById(tokenId);
        if (tokenType != null) {
            switch (tokenType) {
                case PlusOneCard:
                    backgroundId = R.drawable.rectangulartoken;
                    text = "+1";
                    break;
                case PlusOneAction:
                    text = "+" + getContext().getString(R.string.token_plus_one_action_initial);
                    break;
                case PlusOneBuy:
                    text = "+" + getContext().getString(R.string.token_plus_one_buy_initial);
                    break;
                case PlusOneCoin:
                    text = "+1";
                    break;
                case MinusTwoCost:
                    text = "-2";
                    break;
                case Trashing:
                    text = "X";
                    break;
                case ProjectCube:
                    //Right now, per player tokens are rendered only on project cubes (as they are only used with a Project)
                    int numPlayerTokens = perPlayerTokens != null ? perPlayerTokens[player] : 0;
                    text = numPlayerTokens == 0 ? "   " : " " + numPlayerTokens + " ";
                    backgroundId = R.drawable.rectangulartoken;
                    break;
                default:
                    return null;
            }
        } else {
            text = "x" + multiplier;
        }

        float dp = getResources().getDisplayMetrics().density;
        TextView token = new NumberView(getContext());
        if (player >= 0) {
            GradientDrawable background = (GradientDrawable) getResources().getDrawable(backgroundId).mutate();
            background.setColor(getPlayerColor(player));
            background.setStroke((int) Math.ceil(2 * dp), getPlayerStrokeColor(player));
            token.setBackground(background);
        }
        int pad = (int) Math.ceil(dp);
        int padSides = (int) Math.ceil(dp * 2);
        token.setTextAppearance(getContext(), R.style.style_cardview_count);
        token.setTextColor(Color.BLACK);
        token.setText(text);
        token.setPadding(padSides, pad, padSides, pad);
        return token;
    }

    private int getPlayerColor(int playerIndex) {
        return GameTable.getPlayerColor(getResources(), playerIndex);
    }

    private int getPlayerStrokeColor(int playerIndex) {
        return GameTable.getPlayerStrokeColor(getResources(), playerIndex);
    }

    public void setCost(int newCost, boolean overpay, int newDebtCost) {
        debtCost.setText(String.valueOf(newDebtCost));
        cost.setText(newCost + (overpay ? "+" : ""));
    }

    public void setState(CardState s) {
        state = s;
        setCard(s.c);
        setChecked(s.opened, s.order, s.indicator);
        updateCount();
        if (s.shade)
            shade(true);
        else
            shade(false);
    }

    public CardState getState() {
        return state;
    }

    @Override
    public boolean onLongClick(View view) {
        return ((CardView) view).showDetails(false);
    }

    /**
     * Shows the card in the middle of the screen.
     *
     * @param inGlossary also say where the picture is from and whether the card can be played, see CardImages.getSource()
     * and CardStatus
     * @return false if there is no card
     */
    public boolean showDetails(boolean inGlossary) {
        if (getCard() == null)
            return false;
        SoundEffects.play(getContext(), SoundEffects.Sound.OPEN); // before the image is loaded, which takes a moment
        new CardPreview(getContext(), getDetails(inGlossary)).show();
        return true;
    }

    /**
     * @return what CardPreview shows of this card, as it is set: its text, its image, or its image with the text in the
     * app's language, which the glossary always has instead of the English image
     */
    CardPreview.Details getDetails(boolean inGlossary) {
        MyCard card = getCard();
        boolean isEnglish = ThemeSetter.isEnglish(getContext());
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        String details = prefs.getString("showimages", getContext().getString(R.string.showimages_pref_default)); // see showimages_keys
        boolean wikilink = prefs.getBoolean("wikilink", false);
        boolean showEnglishName = !isEnglish && prefs.getBoolean("showenglishnames", false);
        String englishName = null;
        if (wikilink || showEnglishName) {
            int cardNameStringId = getId(card.originalSafeName + "_name", R.string.class);
            englishName = getLocaleStringResource(new Locale("en"), cardNameStringId, getContext());
        }

        Drawable image = "Desc".equals(details) ? null : loadCardImage(card);
        Card engineCard = Cards.cardNameToCard.get(card.originalSafeName);
        boolean translated = false;
        if ((inGlossary || CardDetailsPreference.TRANSLATED.equals(details)) && !isEnglish && engineCard != null && image instanceof BitmapDrawable
                && CardImages.find(getContext(), card) != null) { // other images can look different
            image = new BitmapDrawable(getResources(), TranslatedCard.get(getContext(),
                    new TranslatedCard.Texts(getContext(), engineCard, getTypes(getContext(), card)), ((BitmapDrawable) image).getBitmap()));
            translated = true;
        }
        // The name and the text are on the image, but mostly in English
        String name = translated ? showEnglishName ? englishName : null
                : image != null && isEnglish ? null : showEnglishName ? card.name + " (" + englishName + ")" : card.name;

        String type = null, text = "";
        if (image == null || !isEnglish && !translated) {
            type = getTypes(getContext(), card);
            if (card.expansion != null && card.expansion.length() != 0)
                type += " (" + Strings.getCardExpansion(Cards.cardNameToCard.get(card.originalSafeName)) + ")";
            text = card.desc == null ? "" : card.desc.trim();
        }
        String extra = getExtraDescription().trim();
        if (!extra.isEmpty())
            text += (text.isEmpty() ? "" : "\n\n") + extra;

        String link = wikilink ? "http://wiki.dominionstrategy.com/index.php/" + englishName.replace(" ", "_") : null;
        String bundled = inGlossary && image != null ? CardImages.find(getContext(), card) : null;
        String source = bundled == null ? null : CardImages.getSource(getContext(), bundled);
        String status = inGlossary && engineCard != null ? CardStatus.describe(getContext(), engineCard) : null;
        String notes = source == null ? status : status == null ? source : status + "\n" + source;
        return new CardPreview.Details(card, image, name, type, text, link, notes);
    }

    /**
     * Finds the image for a card: first the images bundled with the app, then the ones in the game directory.
     * Returns null if there is no image.
     */
    private Drawable loadCardImage(MyCard card) {
        String bundled = CardImages.find(getContext(), card);
        Bitmap bitmap = bundled == null ? null : FileManager.getBundledCardImage(getContext(), bundled);
        if (bitmap != null)
            return new BitmapDrawable(getResources(), bitmap);

        String fileName = card.originalSafeName.toLowerCase(Locale.US).replace(" ", "") + ".jpg";
        DocumentFile file = FileManager.getImageFile(getContext(), fileName);
        if (file == null || !file.exists())
            return null;
        ImageView view = new ImageView(getContext()); // can read a Uri
        view.setImageURI(file.getUri());
        Drawable image = view.getDrawable();
        return image == null || image.getIntrinsicWidth() <= 0 || image.getIntrinsicHeight() <= 0 ? null : image;
    }

    private static String getLocaleStringResource(Locale requestedLocale, int resourceId, Context context) {
        String result;
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(requestedLocale);
        result = context.createConfigurationContext(config).getText(resourceId).toString();
        return result;
    }

    private static int getId(String resourceName, Class<?> c) {
        try {
            Field idField = c.getDeclaredField(resourceName);
            return idField.getInt(idField);
        } catch (Exception e) {
            throw new RuntimeException("No resource ID found for: "
                    + resourceName + " / " + c, e);
        }
    }

    private String getExtraDescription() {
        String text = "";
        if (state.c.isBane) {
            text += getContext().getString(R.string.bane_card);
        }
        if (state.c.isWayOfTheMouseCard) {
            text += getContext().getString(R.string.way_of_the_mouse_card);
        }
        if (state.c.isObeliskCard) {
            if (text.length() > 0)
                text += "\n";
            text += getContext().getString(R.string.obelisk_card);
        }
        if (state.c.originalSafeName.equals("Druid") && GameTableViews.getDruidBoons() != null) {
            if (text.length() > 0)
                text += "\n\n";
            text += getContext().getString(R.string.druid_boons_header);
            for (Card boon : GameTableViews.getDruidBoons()) {
                text += "\n";
                text += Strings.format(R.string.boon_name_and_desc, Strings.getCardName(boon), Strings.getFullCardDescription(boon).replace("\n", ". "));
            }
        }
        if (state.c.originalSafeName.equals("WayOfTheMouse") && GameTableViews.getWayOfTheMouseCard() != null) {
            Card mouseCard = GameTableViews.getWayOfTheMouseCard();
            if (text.length() > 0)
                text += "\n\n";
            text += getContext().getString(R.string.way_of_the_mouse_card_header);
            text += "\n";
            text += Strings.getCardName(mouseCard);
        }
        boolean hasPlayerTokens = players != null && currentTokens != null && countTokens(currentTokens) > 0;
        if (hasPlayerTokens || numEmbargos > 0 || numPileVpTokens > 0 || numPileDebtTokens > 0 || numPileTradeRouteTokens > 0) {
            if (text.length() > 0)
                text += "\n\n";
            text += getContext().getString(R.string.token_header);
            text += "\n";
            if (numEmbargos > 0) {
                text += getContext().getString(R.string.token_embargo) + getContext().getString(R.string.token_colon) + numEmbargos;
                text += "\n";
            }
            if (numPileVpTokens > 0) {
                text += getContext().getString(R.string.token_victory) + getContext().getString(R.string.token_colon) + numPileVpTokens;
                text += "\n";
            }
            if (numPileDebtTokens > 0) {
                text += getContext().getString(R.string.token_debt) + getContext().getString(R.string.token_colon) + numPileDebtTokens;
                text += "\n";
            }
            if (numPileTradeRouteTokens > 0) {
                text += getContext().getString(R.string.token_trade_route) + getContext().getString(R.string.token_colon) + numPileTradeRouteTokens;
                text += "\n";
            }
            if (hasPlayerTokens) {
                for (int i = 0; i < currentTokens.length; ++i) {
                    int[] playerTokens = currentTokens[i];
                    if (playerTokens.length == 0)
                        continue;
                    text += players.getItem(i).name + getContext().getString(R.string.token_colon);
                    String separator = "";
                    boolean first = true;
                    for (int tokenId : playerTokens) {
                        PlayerSupplyToken tokenType = PlayerSupplyToken.getById(tokenId);
                        int tokenNameId;
                        if (tokenType != null) {
                            switch (tokenType) {
                                case PlusOneCard:
                                    tokenNameId = R.string.token_plus_one_card;
                                    break;
                                case PlusOneAction:
                                    tokenNameId = R.string.token_plus_one_action;
                                    break;
                                case PlusOneBuy:
                                    tokenNameId = R.string.token_plus_one_buy;
                                    break;
                                case PlusOneCoin:
                                    tokenNameId = R.string.token_plus_one_coin;
                                    break;
                                case MinusTwoCost:
                                    tokenNameId = R.string.token_minus_2_cost;
                                    break;
                                case Trashing:
                                    tokenNameId = R.string.token_trashing;
                                    break;
                                case ProjectCube:
                                    tokenNameId = R.string.token_projectCube;
                                    break;
                                default:
                                    continue;
                            }
                            text += separator + getContext().getString(tokenNameId);
                            if (first) {
                                first = false;
                                separator = getContext().getString(R.string.token_separator);
                            }
                        }
                    }
                    if (currentPerPlayerTokens != null && currentPerPlayerTokens[i] > 0) {
                        text += separator + currentPerPlayerTokens[i] + "";
                    }
                    text += "\n";
                }
            }
        }

        return text;
    }

    /** @return the card's types as one line */
    static String getTypes(Context context, MyCard c) {
        String cardType = "";

        if (c.isAction) {
            cardType += context.getString(R.string.type_action);

            if (c.isTreasure) {
                cardType += " - " + context.getString(R.string.type_treasure);
            }

            if (c.isNight) {
                cardType += " - " + context.getString(R.string.type_night);
            }

            if (c.isAttack) {
                cardType += " - " + context.getString(R.string.type_attack);
            }

            if (c.isDoom) {
                cardType += " - " + context.getString(R.string.type_doom);
            }

            if (c.isFate) {
                cardType += " - " + context.getString(R.string.type_fate);
            }

            if (c.isLooter) {
                cardType += " - " + context.getString(R.string.type_looter);
            }

            if (c.isRuins) {
                cardType += " - " + context.getString(R.string.type_ruins);
            }

            if (c.isPrize) {
                cardType += " - " + context.getString(R.string.type_prize);
            }

            if (c.isTraveller) {
                cardType += " - " + context.getString(R.string.type_traveller);
            }

            if (c.isReserve) {
                cardType += " - " + context.getString(R.string.type_reserve);
            }

            if (c.isDuration) {
                cardType += " - " + context.getString(R.string.type_duration);
            }

            if (c.isReaction) {
                cardType += " - " + context.getString(R.string.type_reaction);
            }

            if (c.isVictory) {
                cardType += " - " + context.getString(R.string.type_victory);
            }

            if (c.isCommand) {
                cardType += " - " + context.getString(R.string.type_command);
            }

            if (c.isKnight) {
                cardType += " - " + context.getString(R.string.type_knight);
            }

            if (c.isShelter) {
                cardType += " - " + context.getString(R.string.type_shelter);
            }

            if (c.isCastle) {
                cardType += " - " + context.getString(R.string.type_castle);
            }

            if (c.isGathering) {
                cardType += " - " + context.getString(R.string.type_gathering);
            }

            if (c.isSpirit) {
                cardType += " - " + context.getString(R.string.type_spirit);
            }

            if (c.isZombie) {
                cardType += " - " + context.getString(R.string.type_zombie);
            }
        } else if (c.isNight) {
            cardType += context.getString(R.string.type_night);

            if (c.isDuration) {
                cardType += " - " + context.getString(R.string.type_duration);
            }

            if (c.isAttack) {
                cardType += " - " + context.getString(R.string.type_attack);
            }

            if (c.isDoom) {
                cardType += " - " + context.getString(R.string.type_doom);
            }

            if (c.isSpirit) {
                cardType += " - " + context.getString(R.string.type_spirit);
            }

            if (c.isZombie) {
                cardType += " - " + context.getString(R.string.type_zombie);
            }
        } else if (c.isTreasure) {
            cardType += context.getString(R.string.type_treasure);

            if (c.isDuration) {
                cardType += " - " + context.getString(R.string.type_duration);
            }

            if (c.isAttack) {
                cardType += " - " + context.getString(R.string.type_attack);
            }

            if (c.isReserve) {
                cardType += " - " + context.getString(R.string.type_reserve);
            }

            if (c.isVictory) {
                cardType += " - " + context.getString(R.string.type_victory);
            }

            if (c.isReaction) {
                cardType += " - " + context.getString(R.string.type_reaction);
            }

            if (c.isPrize) {
                cardType += " - " + context.getString(R.string.type_prize);
            }

            if (c.isCastle) {
                cardType += " - " + context.getString(R.string.type_castle);
            }

            if (c.isHeirloom) {
                cardType += " - " + context.getString(R.string.type_heirloom);
            }

            if (c.isFate) {
                cardType += " - " + context.getString(R.string.type_fate);
            }
        } else if (c.isVictory) {
            cardType += context.getString(R.string.type_victory);

            if (c.isShelter) {
                cardType += " - " + context.getString(R.string.type_shelter);
            }

            if (c.isReaction) {
                cardType += " - " + context.getString(R.string.type_reaction);
            }

            if (c.isCastle) {
                cardType += " - " + context.getString(R.string.type_castle);
            }
        } else if (c.isEvent) {
            cardType += context.getString(R.string.type_event);
        } else if (c.isProject) {
            cardType += context.getString(R.string.type_project);
        } else if (c.isLandmark) {
            cardType += context.getString(R.string.type_landmark);
        } else if (c.isWay) {
            cardType += context.getString(R.string.type_way);
        } else if (c.isAlly) {
            cardType += context.getString(R.string.type_ally);
        } else if (c.isBoon) {
            cardType += context.getString(R.string.type_boon);
        } else if (c.isHex) {
            cardType += context.getString(R.string.type_hex);
        } else if (c.isState) {
            cardType += context.getString(R.string.type_state);
        } else if (Cards.cardNameToCard.get(c.originalSafeName) != null && Cards.cardNameToCard.get(c.originalSafeName).is(Type.Artifact)) {
            cardType += context.getString(R.string.type_artifact);
        } else if ("Hovel".equals(c.originalSafeName)) {
            cardType += context.getString(R.string.type_reaction) + " - " + context.getString(R.string.type_shelter);
        } else if (c.isCurse) {
            cardType += context.getString(R.string.type_curse);
        }

        // The types of Allies, after the others as on the cards
        Card card = Cards.cardNameToCard.get(c.originalSafeName);
        if (card != null && card.getExpansion() == Expansion.Allies) {
            for (Type type : ALLIES_TYPES) {
                if (card.is(type))
                    cardType += " - " + Strings.getTypeName(type);
            }
        }
        return cardType;
    }

    private static final Type[] ALLIES_TYPES = { Type.Liaison, Type.Augur, Type.Clash, Type.Fort, Type.Odyssey, Type.Townsfolk, Type.Wizard };
}

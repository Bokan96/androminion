package com.mehtank.androminion.ui;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;
import java.util.StringTokenizer;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.View.OnLongClickListener;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.text.method.LinkMovementMethod;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CheckableEx;
import com.mehtank.androminion.util.FileManager;
import com.mehtank.androminion.util.HapticFeedback;
import com.mehtank.androminion.util.HapticFeedback.AlertType;
import com.mehtank.androminion.util.PlayerAdapter;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.PlayerSupplyToken;
import com.vdom.utils.Downloader;
/**
 * Corresponds to a single card that is visible on the 'table'
 *
 */
public class CardView extends FrameLayout implements OnLongClickListener, CheckableEx {
    private static final String TAG = "CardView";

    private TextView name;
    private View cardBox;
    private TextView cost, debtCost, countLeft, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
    private int numEmbargos;
    private int numPileVpTokens;
    private int numPileDebtTokens;
    private int numPileTradeRouteTokens;
    private LinearLayout tokens;
    private TextView checked;
    private TextView cardDesc;
    private PlayerAdapter players;

    /** Heights of tiles, see getTileHeight() */
    static final float HEIGHT_NORMAL = 4.8f;
    private static final float HEIGHT_SQUARE = 7.2f;
    private static final float HEIGHT_WITH_RULES = 11;

    private boolean compact;
    private boolean square;
    private boolean showSymbols;
    private boolean showRules;
    private boolean shaded;
    private TileDrawable tile;
    private int specialBorderColor;
    private boolean autodownload;
    private Context top;
    private boolean hideCountLeft;
    private String showimages;
    private boolean wikilink;

    private int[][] currentTokens;
    private int[] currentPerPlayerTokens;
    private static final int MAX_TOKENS_ON_CARD = 4;

    CardGroup parent;
    private CardState state;

    private BroadcastReceiver receiver;

    /** Whether the player can pick this card right now. NONE means there is nothing to pick. */
    public enum Choice { NONE, ALLOWED, NOT_ALLOWED }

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
        public Choice choice = Choice.NONE;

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

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        compact = parent != null && parent.isCompact();
        square = parent != null && parent.isSquare();
        showSymbols = parent != null && parent.isShowingSymbols();
        showRules = !compact && !square && "viewstyle-descriptive".equals(getStyle(context));
        autodownload = prefs.getBoolean("autodownload", false);
        showimages = prefs.getString("showimages", context.getString(R.string.showimages_pref_default));
        wikilink = prefs.getBoolean("wikilink", false);

        LayoutInflater.from(context).inflate(
                compact ? R.layout.view_card_compact : square ? R.layout.view_card_square : R.layout.view_card, this, true);

        name = (TextView) findViewById(R.id.name);
        cardBox = findViewById(R.id.cardBox);
        cost = (TextView) findViewById(R.id.cost);
        debtCost = (TextView) findViewById(R.id.debtCost);
        countLeft = (TextView) findViewById(R.id.countLeft);
        embargos = (TextView) findViewById(R.id.embargos);
        pileVpTokens = (TextView) findViewById(R.id.pileVpTokens);
        pileDebtTokens = (TextView) findViewById(R.id.pileDebtTokens);
        pileTradeRouteTokens = (TextView) findViewById(R.id.pileTradeRouteTokens);
        tokens = (LinearLayout) findViewById(R.id.tokens);
        checked = (TextView) findViewById(R.id.checked);
        cardDesc = (TextView) findViewById(R.id.cardDesc);

        cardBox.getLayoutParams().height = getTileHeight(getResources(), square ? HEIGHT_SQUARE : HEIGHT_NORMAL);
        tile = new TileDrawable(getResources().getDisplayMetrics().density);
        cardBox.setBackground(tile);

        state = new CardState(null);

        if (c != null) {
            setCard(c);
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

        if (c.isPrize || c.isLandmark || c.isWay || (c.debtCost > 0 && !c.costPotion && c.cost == 0)) {
            cost.setVisibility(GONE);
        } else {
            cost.setVisibility(VISIBLE);
        }

        if (c.isEvent || c.isProject || c.isLandmark || c.isWay) {
            hideCountLeft = true;
            countLeft.setVisibility(GONE);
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
        if (showSymbols) {
            cost.setVisibility(GONE);
            debtCost.setVisibility(GONE);
            showSymbols(Cards.cardNameToCard.get(c.originalSafeName));
        }

        setTileColors(getContext(), tile, c);
        updateTile();
    }

    static void setTileColors(Context context, TileDrawable tile, MyCard c) {
        TypedArray colors = context.obtainStyledAttributes(getStyleForCard(c), R.styleable.CardTile);
        int typeColor = colors.getColor(R.styleable.CardTile_cardColor, 0);
        int secondTypeColor = colors.getColor(R.styleable.CardTile_cardSecondColor, typeColor);
        colors.recycle();
        tile.setCard(getThemeColor(context, R.attr.tileColor), typeColor, secondTypeColor);
        tile.setBorder(getThemeColor(context, R.attr.tileBorderColor), 1);
    }

    /** Shows what the card gives when it is played */
    private void showSymbols(Card card) {
        findViewById(R.id.symbols).setVisibility(VISIBLE);
        int count = 0;
        count += showSymbol(R.id.plusCards, card == null ? 0 : card.getAddCards());
        count += showSymbol(R.id.plusActions, card == null ? 0 : card.getAddActions());
        count += showSymbol(R.id.plusBuys, card == null ? 0 : card.getAddBuys());
        count += showSymbol(R.id.plusCoins, card == null ? 0 : card.getAddGold());
        count += showSymbol(R.id.plusPotion, card != null && card.providePotion() ? 1 : 0);

        // Four symbols fill the row, then the tick has to go next to the name
        ViewGroup row = (ViewGroup) findViewById(count > 3 ? R.id.nameRow : R.id.detailRow);
        if (checked.getParent() != row) {
            ((ViewGroup) checked.getParent()).removeView(checked);
            row.addView(checked);
        }
    }

    private int showSymbol(int id, int amount) {
        TextView symbol = (TextView) findViewById(id);
        symbol.setVisibility(amount > 0 ? VISIBLE : GONE);
        symbol.setText(amount > 1 ? String.valueOf(amount) : "");
        return amount > 0 ? 1 : 0;
    }

    private static String getStyle(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getString("viewstyle", context.getString(R.string.pref_viewstyle_default));
    }

    public static boolean isCondensedStyle(Context context) {
        return "viewstyle-condensed".equals(getStyle(context));
    }

    /** Height of a tile. All tiles in a grid need the same height. */
    static int getTileHeight(Resources resources, float units) {
        return Math.round(resources.getDimension(R.dimen.tile_unit) * units);
    }

    private int getThemeColor(int attribute) {
        return getThemeColor(getContext(), attribute);
    }

    private static int getThemeColor(Context context, int attribute) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }

    /** Shows whether the card is selected, can be selected, or is empty or not in play. */
    private void updateTile() {
        if (state.opened) {
            tile.setBorder(getThemeColor(R.attr.accentColor), 2.5f);
        } else if (specialBorderColor != 0) {
            tile.setBorder(specialBorderColor, 2);
        } else if (state.choice == Choice.ALLOWED) {
            tile.setBorder(getThemeColor(R.attr.tableMutedTextColor), 1.5f);
        } else {
            tile.setBorder(getThemeColor(R.attr.tileBorderColor), 1);
        }
        cardBox.setAlpha(shaded ? 0.4f : state.choice == Choice.NOT_ALLOWED && !state.opened ? 0.65f : 1);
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
            if (c.isVictory) {
                switch (c.gold) {
                    case 1:
                        return R.style.CardView_Treasure_Victory_Copper;
                    case 2:
                        return R.style.CardView_Treasure_Victory_Silver;
                    case 3:
                        return R.style.CardView_Treasure_Victory_Gold;
                    default:
                        return R.style.CardView_Treasure_Victory;
                }
            }
            switch (c.gold) {
                case 1:
                    return R.style.CardView_Treasure_Copper;
                case 2:
                    return R.style.CardView_Treasure_Silver;
                case 3:
                    return R.style.CardView_Treasure_Gold;
                case 5:
                    return R.style.CardView_Treasure_Platinum;
                default:
                    return R.style.CardView_Treasure;
            }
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
        // A number if the order matters, otherwise a tick
        checked.setText(order >= 0 ? String.valueOf(order + 1) : "\u2713");
        checked.setVisibility(state.opened ? VISIBLE : GONE);
        updateCount();
        updateTile();
    }

    public void setCountLeft(int s) {
        countLeft.setText(String.valueOf(s));
        updateCount();

        if (s == 0)
            shade(true);
        else
            shade(false);
    }

    private void updateCount() {
        // A square tile has no room for both the pile count and the tick
        boolean hidden = hideCountLeft || !state.onTable || square && state.opened;
        countLeft.setVisibility(hidden ? GONE : VISIBLE);
    }

    public void shade(boolean on) {
        shaded = on;
        updateTile();
    }

    public void setEmbargos(int s) {
        numEmbargos = s;
        if (s != 0) {
            embargos.setText(" " + s + " ");
            embargos.setVisibility(VISIBLE);
        } else {
            embargos.setVisibility(GONE);
        }
    }

    public void setPileVpTokens(int val) {
        numPileVpTokens = val;
        if (val != 0) {
            pileVpTokens.setText(" " + val + " ");
            pileVpTokens.setVisibility(VISIBLE);
        } else {
            pileVpTokens.setVisibility(GONE);
        }
    }

    public void setPileDebtTokens(int val) {
        numPileDebtTokens = val;
        if (val != 0) {
            pileDebtTokens.setText(" " + val + " ");
            pileDebtTokens.setVisibility(VISIBLE);
        } else {
            pileDebtTokens.setVisibility(GONE);
        }
    }

    public void setPileTradeRouteTokens(int val) {
        numPileTradeRouteTokens = val;
        if (val != 0) {
            pileTradeRouteTokens.setText("     ");
            pileTradeRouteTokens.setVisibility(VISIBLE);
        } else {
            pileTradeRouteTokens.setVisibility(GONE);
        }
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
        TextView token = new TextView(getContext());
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
        setOnTable(s.onTable);
        if (s.shade)
            shade(true);
        else
            shade(false);
    }

    void setOnTable(boolean onTable) {
        updateCount();
        if (cardDesc != null) {
            boolean rules = onTable && showRules;
            cardDesc.setVisibility(rules ? VISIBLE : GONE);
            int height = getTileHeight(getResources(), rules ? HEIGHT_WITH_RULES : HEIGHT_NORMAL);
            if (cardBox.getLayoutParams().height != height) {
                cardBox.getLayoutParams().height = height;
                cardBox.requestLayout();
            }
        }
    }

    public CardState getState() {
        return state;
    }

    @Override
    public boolean onLongClick(View view) {
        CardView cardView = (CardView) view;
        if (cardView.getCard() == null) {
            return false;
        }
        HapticFeedback.vibrate(getContext(), AlertType.LONGCLICK);

        String str = cardView.getCard().originalSafeName;
        str = str.toLowerCase(Locale.US);
        StringTokenizer st = new StringTokenizer(str, " ", false);
        StringBuilder filename = new StringBuilder();
        while (st.hasMoreElements())
            filename.append(st.nextElement());

        View v;

        var imgName = filename + ".jpg";
        final ImageView cardImage = loadCardImage(cardView.getCard(), imgName);

        final String finalImgName = imgName;

        final LinearLayout ll = new LinearLayout(view.getContext());
        if (cardImage == null && autodownload) {
            MyCard c = cardView.getCard();
            int cardNameStringId = getId(c.originalSafeName + "_name", R.string.class);
            String englishCardName = getLocaleStringResource(new Locale("en"), cardNameStringId, this.getContext());
            String urlImageName = englishCardName.replace(" ", "_") + ".jpg";
            String urlImageNameEncoded = urlImageName.replace("'", "%27");
            String urlImageMd5 = md5(urlImageName);
            String urlImageDir = urlImageMd5.charAt(0) + "/" + urlImageMd5.substring(0, 2) + "/";

            int cardImgWidth = (c.isWay || c.isEvent || c.isLandmark || c.isProject) ? 320 : 200;
            String imgurl = "http://wiki.dominionstrategy.com/images/thumb/" + urlImageDir + urlImageNameEncoded + "/" + cardImgWidth + "px-" + urlImageNameEncoded;

            this.receiver = new BroadcastReceiver() {

                @Override
                public void onReceive(Context context, Intent intent) {
                    String file = intent.getStringExtra("file");
                    FileManager.getImageFile(getContext(), finalImgName);
                    if (!finalImgName.equals(file)) {
                        return;
                    }
                    CardView.this.receiver = null;
                    getContext().unregisterReceiver(this);

                    var df = FileManager.getImageFile(getContext(), finalImgName);
                    if (df == null || !df.exists())
                        return;
                    ImageView im = new ImageView(getContext());
                    im.setImageURI(df.getUri());

                    if (im.getDrawable() != null) {
                        if(showimages.equals("Image")) {
                            ll.removeViewAt(0);
                        }
                        fitCardImage(im);
                        ll.addView(im, 0);
                    }
                }
            };
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getContext().registerReceiver(receiver, new IntentFilter("com.mehtank.DOWNLOADER"), Context.RECEIVER_EXPORTED);
            } else {
                getContext().registerReceiver(receiver, new IntentFilter("com.mehtank.DOWNLOADER"));
            }

            new Thread(() -> {
                try {
                    byte[] bytes = Downloader.getBytes(new URL(imgurl));
                    FileManager.writeImageFile(getContext(), finalImgName, bytes);

                    Intent intent = new Intent("com.mehtank.DOWNLOADER");
                    intent.putExtra("file", finalImgName);
                    getContext().sendBroadcast(intent);
                } catch (Exception e) {
                    //TODO Log exception
                    e.printStackTrace();
                }
            }).start();
        }

        //float dp = getResources().getDisplayMetrics().density;

        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setGravity(Gravity.CENTER);

        TextView textView = new TextView(view.getContext());
        //textView.setPadding(15, 0, 15, 5);
        textView.setPadding(30, 10, 30, 5);
        textView.setGravity(Gravity.CENTER);
        String text = GetCardTypeString(cardView.getCard());

        if (cardView.getCard().expansion != null && cardView.getCard().expansion.length() != 0) {
            Card card = Cards.cardNameToCard.get(cardView.getCard().originalSafeName);
            text += " (" + Strings.getCardExpansion(card) + ")";
        }

        text += "\n";
        text += cardView.getCard().desc;
        textView.setText(text);

        boolean showImage = cardImage != null && (showimages.equals("Image") || showimages.equals("Both"));
        if (showImage)
            ll.addView(cardImage);
        boolean addText = !showImage || showimages.equals("Both");
        if (addText)
            ll.addView(textView);

        String extraDescription = getExtraDescription();
        if (!extraDescription.isEmpty()) {
            TextView extraTextView = new TextView(view.getContext());
            extraTextView.setPadding(30, 10, 30, 5);
            extraTextView.setGravity(Gravity.CENTER);
            extraTextView.setText(extraDescription);
            ll.addView(extraTextView);
        }

        String englishName = null;

        boolean isEnglish = "en".equals(getResources().getConfiguration().locale.getLanguage());
        boolean showEnglishNames = PreferenceManager.getDefaultSharedPreferences(view.getContext()).getBoolean("showenglishnames", false);

        if (wikilink || (!isEnglish && showEnglishNames)) {
            int cardNameStringId = getId(cardView.getCard().originalSafeName + "_name", R.string.class);
            englishName = getLocaleStringResource(new Locale("en"), cardNameStringId, this.getContext());
        }

        if (wikilink) {
            TextView linkView = new TextView(view.getContext());
            String str2 = englishName.replace(" ", "_");
            text = "<a href=\"http://wiki.dominionstrategy.com/index.php/" + str2 + "\">" + view.getContext().getString(R.string.card_more_info) + "</a>";
            linkView.setClickable(true);
            linkView.setMovementMethod(LinkMovementMethod.getInstance());
            linkView.setText(android.text.Html.fromHtml(text));
            linkView.setGravity(Gravity.CENTER);
            ll.addView(linkView);
        }
        // An image with a long description can be taller than the screen
        ScrollView scroll = new ScrollView(view.getContext());
        scroll.addView(ll);
        v = scroll;

        String title = cardView.getCard().name;
        Log.d(TAG, "card title = " + title);

        if (!isEnglish && showEnglishNames) {
            title += " (" + englishName + ")";
            Log.d(TAG, "card title now: " + title);
        }

        TextView titlev = new TextView(view.getContext());
        titlev.setText(title);
        titlev.setPadding(10, 10, 10, 10);
        titlev.setTextSize(20);
        titlev.setGravity(Gravity.CENTER);

        AlertDialog ad = new AlertDialog.Builder(view.getContext())
                //.setTitle(title)
                .setCustomTitle(titlev)
                .setView(v)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(dialog -> {
                    if (receiver != null) {
                        getContext().unregisterReceiver(receiver);
                        receiver = null;
                    }
                })
                .show();
        ad.getButton(AlertDialog.BUTTON_POSITIVE).setGravity(Gravity.CENTER);

        return true;
    }

    /**
     * Finds the image for a card: first the images bundled with the app, then the ones in the game directory.
     * Returns null if there is no image.
     */
    private ImageView loadCardImage(MyCard card, String fileName) {
        ImageView im = new ImageView(getContext());
        Bitmap bitmap = FileManager.getBundledCardImage(getContext(), fileName);
        if (bitmap == null) {
            // Some piles are named differently inside the game, e.g. "VirtualKnight" for Knights
            int nameId = getResources().getIdentifier(card.originalSafeName + "_name", "string", getContext().getPackageName());
            if (nameId != 0) {
                String name = getLocaleStringResource(new Locale("en"), nameId, getContext());
                bitmap = FileManager.getBundledCardImage(getContext(), name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "") + ".jpg");
            }
        }
        if (bitmap != null) {
            im.setImageBitmap(bitmap);
        } else {
            var df = FileManager.getImageFile(getContext(), fileName);
            if (df == null || !df.exists())
                return null;
            im.setImageURI(df.getUri());
        }
        if (im.getDrawable() == null)
            return null;
        fitCardImage(im);
        return im;
    }

    /** Scales a card image to fill most of the dialog's width, but at most half of the screen's height. */
    private void fitCardImage(ImageView im) {
        float wp = getResources().getDisplayMetrics().widthPixels;
        float hp = getResources().getDisplayMetrics().heightPixels;
        int width = im.getDrawable().getIntrinsicWidth();
        int height = im.getDrawable().getIntrinsicHeight();
        float zoom = Math.min(wp / width / 1.3f, hp / height / 2);
        im.setLayoutParams(new LinearLayout.LayoutParams((int) (width * zoom), (int) (height * zoom)));
        im.setScaleType(ImageView.ScaleType.FIT_CENTER);
    }

    private static String md5(String s) {
        final String MD5 = "MD5";
        try {
            // Create MD5 Hash
            MessageDigest digest = java.security.MessageDigest
                    .getInstance(MD5);
            digest.update(s.getBytes());
            byte[] messageDigest = digest.digest();

            // Create Hex String
            StringBuilder hexString = new StringBuilder();
            for (byte aMessageDigest : messageDigest) {
                String h = Integer.toHexString(0xFF & aMessageDigest);
                while (h.length() < 2)
                    h = "0" + h;
                hexString.append(h);
            }
            return hexString.toString();

        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
        }
        return "";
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

    public String GetCardTypeString(MyCard c) {
        String cardType = "";
        Context context = getContext();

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

            if (c.isSpirit) {
                cardType += " - " + context.getString(R.string.type_spirit);
            }

            if (c.isZombie) {
                cardType += " - " + context.getString(R.string.type_zombie);
            }
        } else if (c.isTreasure) {
            cardType += context.getString(R.string.type_treasure);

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
        } else if (c.isBoon) {
            cardType += context.getString(R.string.type_boon);
        } else if (c.isHex) {
            cardType += context.getString(R.string.type_hex);
        } else if (c.isState) {
            cardType += context.getString(R.string.type_state);
        } else if (c.name.equalsIgnoreCase("hovel")) {
            cardType += context.getString(R.string.type_reaction) + " - " + context.getString(R.string.type_shelter);
        } else if (c.isCurse) {
            cardType += context.getString(R.string.type_curse);
        }

        return cardType;
    }
}

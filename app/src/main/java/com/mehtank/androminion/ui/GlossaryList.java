package com.mehtank.androminion.ui;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.RemotePlayer;
import com.vdom.core.Type;

/**
 * The cards in the glossary: the images that are bundled with the app, or tiles like in the game if there are none.
 * Used for the tab of each expansion and for the results of a search.
 */
public class GlossaryList {
    /** Kinds of items in the list */
    private static final int HEADING = 0, IMAGE = 1, WIDE_IMAGE = 2, TILE = 3;
    private static final int TILE_COLUMNS = 5;

    private static final ExecutorService loader = Executors.newFixedThreadPool(2);
    private static final Handler mainThread = new Handler(Looper.getMainLooper());

    public static class Item {
        int kind;
        String heading;
        MyCard card;
        String image;
        /** Name, English name and rules text, see simplify() */
        private String text;
    }

    /** Which cards to show. Leave a field at its default to show all cards. */
    public static class Filter {
        /** Text that must appear in the name, the English name or the rules text */
        public String query = "";
        public CostFilter cost = CostFilter.ANY;
        /** null for all types */
        public Type type;

        public boolean isEmpty() {
            return query.trim().isEmpty() && cost == CostFilter.ANY && type == null;
        }
    }

    public enum CostFilter {
        ANY, AT_MOST_2, COST_3, COST_4, COST_5, COST_6, AT_LEAST_7, POTION, DEBT;

        boolean matches(MyCard c, Card card) {
            boolean hasCost = !(c.isPrize || card.is(Type.Landmark) || card.is(Type.Way) || card.is(Type.Boon)
                    || card.is(Type.Hex) || card.is(Type.State) || card.is(Type.Artifact) || card.is(Type.Ally));
            // A card that only costs debt doesn't cost 0 coins in a way that matters here
            boolean coins = hasCost && !(c.debtCost > 0 && c.cost == 0);
            switch (this) {
                case ANY: return true;
                case AT_MOST_2: return coins && c.cost <= 2;
                case COST_3: return coins && c.cost == 3;
                case COST_4: return coins && c.cost == 4;
                case COST_5: return coins && c.cost == 5;
                case COST_6: return coins && c.cost == 6;
                case AT_LEAST_7: return coins && c.cost >= 7;
                case POTION: return hasCost && c.costPotion;
                default: return hasCost && c.debtCost > 0;
            }
        }
    }

    // ------------------------------------------------------------------ which cards

    /** @param expansion null for the basic cards */
    public static List<Item> getItems(Context context, Expansion expansion) {
        int[] headings = { R.string.glossary_kingdom, R.string.glossary_events, R.string.glossary_projects, R.string.glossary_landmarks,
                R.string.glossary_ways, R.string.glossary_boons, R.string.glossary_hexes, R.string.glossary_allies, R.string.glossary_other };
        List<List<MyCard>> groups = new ArrayList<List<MyCard>>();
        for (int i = 0; i < headings.length; i++)
            groups.add(new ArrayList<MyCard>());

        Set<MyCard> wide = new HashSet<MyCard>();
        Set<String> names = new HashSet<String>();
        for (Card card : Cards.cardNameToCard.values()) {
            // The engine has a few more "cards" that nobody can hold, such as the pile of Ruins
            boolean isReal = !card.equals(Cards.virtualRuins) && !card.equals(Cards.victoryTokens);
            if (card.getExpansion() != expansion || !isReal || !names.add(card.getName()))
                continue;
            MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
            Strings.localizeMyCard(c);
            groups.get(getGroup(card, expansion)).add(c);
            if (isWide(card))
                wide.add(c);
        }

        final Collator collator = Collator.getInstance();
        List<Item> items = new ArrayList<Item>();
        int used = 0;
        for (List<MyCard> group : groups)
            used += group.isEmpty() ? 0 : 1;
        for (int i = 0; i < headings.length; i++) {
            List<MyCard> group = groups.get(i);
            if (group.isEmpty())
                continue;
            if (used > 1)
                items.add(newHeading(context.getString(headings[i])));
            if (expansion == null)
                Collections.sort(group, (a, b) -> a.isTreasure != b.isTreasure ? (a.isTreasure ? -1 : 1)
                        : a.isCurse != b.isCurse ? (b.isCurse ? -1 : 1) : a.cost - b.cost);
            else
                Collections.sort(group, (a, b) -> wide.contains(a) != wide.contains(b) ? (wide.contains(a) ? 1 : -1)
                        : collator.compare(a.name, b.name));
            for (MyCard card : group) {
                Item item = new Item();
                item.card = card;
                item.image = CardImages.find(context, card);
                item.kind = item.image == null ? TILE : wide.contains(card) ? WIDE_IMAGE : IMAGE;
                items.add(item);
            }
        }
        return items;
    }

    /**
     * @param lists the items of each expansion, see getItems()
     * @param titles the heading for each of them
     * @return the cards that match, with a heading for each expansion that has some
     */
    public static List<Item> search(List<List<Item>> lists, List<String> titles, Filter filter) {
        // The words in this order, so that "+2 Actions" doesn't find a card with "+2 Cards" and "Action"
        String text = simplify(filter.query).trim();
        List<Item> results = new ArrayList<Item>();
        for (int i = 0; i < lists.size(); i++) {
            boolean first = true;
            for (Item item : lists.get(i)) {
                if (item.kind == HEADING || !matches(item, text, filter))
                    continue;
                if (first)
                    results.add(newHeading(titles.get(i)));
                first = false;
                results.add(item);
            }
        }
        return results;
    }

    private static boolean matches(Item item, String text, Filter filter) {
        Card card = Cards.cardNameToCard.get(item.card.originalSafeName);
        if (card == null || filter.type != null && !card.is(filter.type) || !filter.cost.matches(item.card, card))
            return false;
        if (item.text == null) // the separator keeps a search from running from the name into the rules
            item.text = simplify(item.card.name + " | " + item.card.originalName + " | " + item.card.desc);
        return item.text.contains(text);
    }

    /**
     * @return the text in lower case, without accents on Latin letters and with single spaces between words,
     * so that "cizma" finds "Čizma"
     */
    static String simplify(String text) {
        String decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("(?<=\\p{IsLatin})\\p{M}+", "").replace('đ', 'd') // đ
                .replaceAll("\\s+", " ");
    }

    private static Item newHeading(String text) {
        Item heading = new Item();
        heading.kind = HEADING;
        heading.heading = text;
        return heading;
    }

    private static int getGroup(Card card, Expansion expansion) {
        if (card.is(Type.Event))
            return 1;
        if (card.is(Type.Project))
            return 2;
        if (card.is(Type.Landmark))
            return 3;
        if (card.is(Type.Way))
            return 4;
        if (card.is(Type.Boon))
            return 5;
        if (card.is(Type.Hex))
            return 6;
        if (card.is(Type.Ally))
            return 7;
        boolean isKingdom = Cards.actionCards.contains(card) || Cards.alliesCards.contains(card) && !Cards.alliesPileCards.contains(card);
        return expansion == null || isKingdom ? 0 : 8;
    }

    private static boolean isWide(Card card) {
        for (Type type : new Type[] { Type.Event, Type.Project, Type.Landmark, Type.Way, Type.Boon, Type.Hex, Type.State, Type.Artifact, Type.Ally }) {
            if (card.is(type))
                return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ how they look

    /** Shows these items in the list, with a few images or tiles in each row. */
    public static void show(RecyclerView list, final List<Item> items) {
        int width = list.getResources().getConfiguration().screenWidthDp;
        final int columns = Math.max(3, width / 150);
        final int wideColumns = Math.max(2, width / 230);
        GridLayoutManager layout = new GridLayoutManager(list.getContext(), columns * wideColumns * TILE_COLUMNS);
        layout.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                switch (items.get(position).kind) {
                    case IMAGE:
                        return wideColumns * TILE_COLUMNS;
                    case WIDE_IMAGE:
                        return columns * TILE_COLUMNS;
                    case TILE:
                        return columns * wideColumns;
                    default:
                        return columns * wideColumns * TILE_COLUMNS;
                }
            }
        });
        list.setLayoutManager(layout);
        list.setAdapter(new CardAdapter(items, columns, wideColumns));
    }

    private static class CardAdapter extends RecyclerView.Adapter<CardAdapter.Holder> {
        /** Height of the images in relation to their width */
        private static final float RATIO = 1.6f, WIDE_RATIO = 0.62f;

        private final List<Item> items;
        private final int columns, wideColumns;

        CardAdapter(List<Item> items, int columns, int wideColumns) {
            this.items = items;
            this.columns = columns;
            this.wideColumns = wideColumns;
        }

        static class Holder extends RecyclerView.ViewHolder {
            Item item;

            Holder(View view) {
                super(view);
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public int getItemViewType(int position) {
            return items.get(position).kind;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int kind) {
            Context context = parent.getContext();
            View view;
            if (kind == HEADING) {
                view = LayoutInflater.from(context).inflate(R.layout.view_glossary_heading, parent, false);
            } else if (kind == TILE) {
                // The frame keeps the space between the tiles
                FrameLayout frame = new FrameLayout(context);
                int space = context.getResources().getDimensionPixelSize(R.dimen.margin_cards) / 2;
                frame.setPadding(space, space, space, space);
                frame.addView(new CardView(context, new CardGroup(context, false).setLayout(CardGroup.Layout.SQUARE), null));
                view = frame;
            } else {
                view = LayoutInflater.from(context).inflate(R.layout.view_glossary_image, parent, false);
                // The height is known before the image has been loaded, so that nothing moves later
                int width = (parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight()) / (kind == IMAGE ? columns : wideColumns)
                        - view.getPaddingLeft() - view.getPaddingRight();
                view.findViewById(R.id.cardImage).getLayoutParams().height = Math.round(width * (kind == IMAGE ? RATIO : WIDE_RATIO));
            }
            final Holder holder = new Holder(view);
            if (kind != HEADING) {
                view.setOnClickListener(v -> {
                    CardView card = new CardView(context, null, holder.item.card);
                    card.onLongClick(card); // shows the details
                });
            }
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Item item = items.get(position);
            holder.item = item;
            if (item.kind == HEADING)
                ((TextView) holder.itemView).setText(item.heading);
            else if (item.kind == TILE)
                ((CardView) ((ViewGroup) holder.itemView).getChildAt(0)).setState(new CardView.CardState(item.card));
            else
                showImage(holder);
        }

        private static void showImage(final Holder holder) {
            final ImageView view = holder.itemView.findViewById(R.id.cardImage);
            final Item item = holder.item;
            view.setContentDescription(item.card.name);
            // The images are in English
            boolean isEnglish = "en".equals(view.getResources().getConfiguration().locale.getLanguage());
            TextView name = holder.itemView.findViewById(R.id.cardName);
            name.setVisibility(isEnglish ? View.GONE : View.VISIBLE);
            name.setText(item.card.name);
            Bitmap image = CardImages.getLoaded(item.image);
            view.setImageBitmap(image);
            if (image != null)
                return;
            final Context context = view.getContext().getApplicationContext();
            loader.execute(() -> {
                final Bitmap loaded = CardImages.load(context, item.image);
                if (loaded == null)
                    return;
                mainThread.post(() -> { // not view.post(), that can get lost while the view is added to the screen
                    if (holder.item == item) // it may show another card by now
                        view.setImageBitmap(loaded);
                });
            });
        }
    }
}

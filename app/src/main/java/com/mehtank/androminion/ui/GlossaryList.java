package com.mehtank.androminion.ui;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardEdition;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.CardStatus;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.ThemeSetter;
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

    /** Cards in other languages than English take a moment, see TranslatedCard */
    private static final ExecutorService loader = Executors.newFixedThreadPool(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 1)));
    private static final Handler mainThread = new Handler(Looper.getMainLooper());
    /** The pictures that wait for the loader */
    private static final List<Waiting> waiting = new ArrayList<Waiting>();
    /** The expansion of the tab that the player looks at, null for the basic cards */
    private static volatile Expansion current;

    private static class Waiting {
        final Expansion expansion;
        final Runnable load;

        Waiting(Expansion expansion, Runnable load) {
            this.expansion = expansion;
            this.load = load;
        }
    }

    /** The pictures of this tab are loaded before those of the tabs that are only passed on the way to it. */
    public static void loadFirst(Expansion expansion) {
        current = expansion;
    }

    private static void load(Expansion expansion, Runnable load) {
        synchronized (waiting) {
            waiting.add(new Waiting(expansion, load));
        }
        loader.execute(() -> {
            Waiting next = null;
            synchronized (waiting) {
                for (int i = 0; i < waiting.size() && next == null; i++) {
                    if (waiting.get(i).expansion == current)
                        next = waiting.remove(i);
                }
                if (next == null)
                    next = waiting.remove(0);
            }
            next.load.run();
        });
    }

    public static class Item {
        int kind;
        String heading;
        MyCard card;
        String image;
        /** What kind of picture the image is, or null if that isn't known */
        CardImages.Kind art;
        /** The heading for its edition, or null if it isn't under one, see getItems() */
        private CardEdition edition;
        /** Name, English name and rules text, see simplify() */
        private String text;
        /** See typeKey() */
        private String typeKey;
    }

    /** How the cards under each heading are sorted, see sort(). The button in the glossary goes from one to the next. */
    public enum Sort {
        NAME, TYPE, COST;

        public Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** @return how the player last sorted the glossary */
    public static Sort getSort(Context context) {
        try {
            return Sort.valueOf(PreferenceManager.getDefaultSharedPreferences(context).getString("glossary_sort", Sort.NAME.name()));
        } catch (IllegalArgumentException e) {
            return Sort.NAME;
        }
    }

    public static void setSort(Context context, Sort sort) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString("glossary_sort", sort.name()).apply();
    }

    /** @return whether the cards that were found are under a heading for each expansion, or all together */
    public static boolean isGrouped(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean("glossary_grouped", true);
    }

    public static void setGrouped(Context context, boolean grouped) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean("glossary_grouped", grouped).apply();
    }

    /** @return whether the cards of an expansion with two editions are under a heading for each edition */
    public static boolean isGroupedByEdition(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean("glossary_editions", false);
    }

    public static void setGroupedByEdition(Context context, boolean grouped) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean("glossary_editions", grouped).apply();
    }

    /** Which cards to show. A filter at its defaults shows all cards. */
    public static class Filter {
        /** The highest cost on the scale of the filter: it stands for this cost or more */
        public static final int MAX_COST = 8;

        /** Text that must appear in the name, the English name or the rules text */
        public String query = "";
        /** The cost in coins, both ends included */
        public int minCost = 0, maxCost = MAX_COST;
        /** The cards must have all of these types */
        public final Set<Type> types = new HashSet<Type>();
        /** Only cards with one of these. Empty for all cards, also those without a status. */
        public final Set<CardStatus> status = EnumSet.noneOf(CardStatus.class);
        /** The kinds of pictures to show. Empty for all of them. */
        public final Set<CardImages.Kind> art = EnumSet.noneOf(CardImages.Kind.class);
        /** The expansions to show, null for the basic cards. Empty for all of them. */
        public final Set<Expansion> expansions = new HashSet<Expansion>();

        public boolean isEmpty() {
            return query.trim().isEmpty() && countFilters() == 0;
        }

        /** @return how many filters are set: for the cost, the types, the status, the pictures and the expansions */
        public int countFilters() {
            return (hasCost() ? 1 : 0) + (types.isEmpty() ? 0 : 1) + (status.isEmpty() ? 0 : 1) + (art.isEmpty() ? 0 : 1)
                    + (expansions.isEmpty() ? 0 : 1);
        }

        private boolean hasCost() {
            return minCost > 0 || maxCost < MAX_COST;
        }

        /** Takes everything of another filter but its text. */
        public void setFilters(Filter other) {
            minCost = other.minCost;
            maxCost = other.maxCost;
            types.clear();
            types.addAll(other.types);
            status.clear();
            status.addAll(other.status);
            art.clear();
            art.addAll(other.art);
            expansions.clear();
            expansions.addAll(other.expansions);
        }

        public void clearFilters() {
            setFilters(new Filter());
        }

        public Filter copy() {
            Filter copy = new Filter();
            copy.query = query;
            copy.setFilters(this);
            return copy;
        }

        boolean matchesCost(MyCard c, Card card) {
            if (!hasCost())
                return true;
            boolean hasCost = !(c.isPrize || card.is(Type.Landmark) || card.is(Type.Way) || card.is(Type.Boon)
                    || card.is(Type.Hex) || card.is(Type.State) || card.is(Type.Artifact) || card.is(Type.Ally));
            if (!hasCost)
                return false;
            // A card that only costs debt doesn't cost 0 coins in a way that matters here
            boolean coins = !(c.debtCost > 0 && c.cost == 0);
            int cost = Math.min(c.cost, MAX_COST);
            return coins && cost >= minCost && cost <= maxCost;
        }
    }

    // ------------------------------------------------------------------ which cards

    /** The headings of an expansion. If it has two editions, the Kingdom cards can have one for each, see getItems(). */
    private static final int[] HEADINGS = { R.string.glossary_kingdom, R.string.glossary_edition_first, R.string.glossary_edition_second,
            R.string.glossary_events, R.string.glossary_projects, R.string.glossary_landmarks, R.string.glossary_ways,
            R.string.glossary_boons, R.string.glossary_hexes, R.string.glossary_allies, R.string.glossary_other };
    private static final int KINGDOM = 0, EVENTS = 3, PROJECTS = 4, LANDMARKS = 5, WAYS = 6, BOONS = 7, HEXES = 8, ALLIES = 9,
            OTHER = 10;

    /** @param expansion null for the basic cards */
    public static List<Item> getItems(Context context, Expansion expansion) {
        List<Card> cards = new ArrayList<Card>();
        Set<String> names = new HashSet<String>();
        boolean editions = false;
        for (Card card : Cards.cardNameToCard.values()) {
            if (card.getExpansion() != expansion || !isReal(card) || !names.add(card.getName()))
                continue;
            cards.add(card);
            CardEdition edition = isKingdomCard(card, expansion) ? CardEdition.of(card) : CardEdition.BOTH;
            editions |= edition != CardEdition.BOTH;
        }
        editions &= isGroupedByEdition(context);

        List<List<MyCard>> groups = new ArrayList<List<MyCard>>();
        for (int i = 0; i < HEADINGS.length; i++)
            groups.add(new ArrayList<MyCard>());
        Set<MyCard> wide = new HashSet<MyCard>();
        for (Card card : cards) {
            MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
            Strings.localizeMyCard(c);
            boolean byEdition = editions && isKingdomCard(card, expansion);
            groups.get(byEdition ? CardEdition.of(card).ordinal() : getGroup(card, expansion)).add(c);
            if (isWide(card))
                wide.add(c);
        }

        List<Item> items = new ArrayList<Item>();
        int used = 0;
        for (List<MyCard> group : groups)
            used += group.isEmpty() ? 0 : 1;
        for (int i = 0; i < HEADINGS.length; i++) {
            List<MyCard> group = groups.get(i);
            if (group.isEmpty())
                continue;
            CardEdition edition = editions && i < CardEdition.values().length ? CardEdition.values()[i] : null;
            if (used > 1) {
                items.add(newHeading(edition == null ? context.getString(HEADINGS[i]) : getName(context, edition)));
            }
            for (MyCard card : group) {
                Item item = new Item();
                item.edition = edition;
                item.card = card;
                item.image = CardImages.find(context, card);
                item.art = item.image == null ? null : CardImages.getKind(context, item.image);
                item.kind = item.image == null ? TILE : wide.contains(card) ? WIDE_IMAGE : IMAGE;
                items.add(item);
            }
        }
        sort(items, getSort(context));
        return items;
    }

    private static String getName(Context context, CardEdition edition) {
        return context.getString(edition == CardEdition.FIRST ? R.string.glossary_edition_first
                : edition == CardEdition.SECOND ? R.string.glossary_edition_second : R.string.glossary_edition_both);
    }

    /** The engine has a few more "cards" that nobody can hold, such as the pile of Ruins */
    public static boolean isReal(Card card) {
        return !card.equals(Cards.virtualRuins) && !card.equals(Cards.victoryTokens);
    }

    /** @return the kinds of pictures that these cards have, none if the app was built without a list of that */
    public static Set<CardImages.Kind> getArtKinds(List<List<Item>> lists) {
        Set<CardImages.Kind> kinds = EnumSet.noneOf(CardImages.Kind.class);
        for (List<Item> items : lists) {
            for (Item item : items) {
                if (item.art != null)
                    kinds.add(item.art);
            }
        }
        return kinds;
    }

    /**
     * Sorts the cards under each heading, which stay where they are: by name, by type and then cost, or by cost. Wide
     * cards, such as Events, stay after the others, so that the rows of the list don't get gaps.
     */
    public static void sort(List<Item> items, Sort sort) {
        final Collator collator = Collator.getInstance();
        Comparator<Item> order = (a, b) -> {
            int result = Boolean.compare(isWide(a), isWide(b));
            if (result == 0 && sort == Sort.TYPE)
                result = typeKey(a).compareTo(typeKey(b));
            if (result == 0 && sort != Sort.NAME)
                result = Integer.compare(costKey(a.card), costKey(b.card));
            return result != 0 ? result : collator.compare(a.card.name, b.card.name);
        };
        int start = 0;
        for (int i = 0; i <= items.size(); i++) {
            if (i == items.size() || items.get(i).kind == HEADING) {
                Collections.sort(items.subList(start, i), order);
                start = i + 1;
            }
        }
    }

    private static boolean isWide(Item item) {
        Card card = Cards.cardNameToCard.get(item.card.originalSafeName);
        return card != null && isWide(card);
    }

    /** Coins first, then a potion, then debt: 3 before 3 and a potion, both before 4 */
    private static int costKey(MyCard card) {
        return card.cost * 100 + (card.costPotion ? 50 : 0) + card.debtCost;
    }

    /**
     * @return the card's types in a fixed order, so that cards of the same types are together: Actions first, then
     * Night cards, Treasures, Victory cards, Curses and the rest, each of them with their other types after them
     */
    private static String typeKey(Item item) {
        if (item.typeKey == null) {
            Card card = Cards.cardNameToCard.get(item.card.originalSafeName);
            StringBuilder key = new StringBuilder();
            if (card == null) {
                key.append(9);
            } else {
                key.append(card.is(Type.Action) ? 0 : card.is(Type.Night) ? 1 : card.is(Type.Treasure) ? 2
                        : card.is(Type.Victory) ? 3 : card.is(Type.Curse) ? 4 : 5);
                for (Type type : Type.values()) {
                    if (card.is(type))
                        key.append(',').append(type.name());
                }
            }
            item.typeKey = key.toString();
        }
        return item.typeKey;
    }

    /**
     * @param lists the items of each expansion, see getItems()
     * @param titles the heading for each of them
     * @param expansions the expansion of each of them, null for the basic cards
     * @param together how to sort all the cards together, or null for a heading for each expansion that has some
     * @return the cards that match. If the items are grouped by edition, the results are too.
     */
    public static List<Item> search(Context context, List<List<Item>> lists, List<String> titles, List<Expansion> expansions,
            Filter filter, Sort together) {
        // The words in this order, so that "+2 Actions" doesn't find a card with "+2 Cards" and "Action"
        String text = simplify(filter.query).trim();
        List<Item> results = new ArrayList<Item>();
        for (int i = 0; i < lists.size(); i++) {
            if (!filter.expansions.isEmpty() && !filter.expansions.contains(expansions.get(i)))
                continue;
            boolean first = true, editions = false;
            CardEdition last = null;
            for (Item item : lists.get(i))
                editions |= item.edition != null;
            for (Item item : lists.get(i)) {
                if (item.kind == HEADING || !matches(item, text, filter))
                    continue;
                if (together == null && (first || item.edition != last)) {
                    String edition = item.edition == null ? context.getString(R.string.glossary_other) : getName(context, item.edition);
                    results.add(newHeading(editions ? titles.get(i) + " \u00b7 " + edition : titles.get(i)));
                }
                first = false;
                last = item.edition;
                results.add(item);
            }
        }
        if (together != null) {
            results = groupByEdition(context, results);
            sort(results, together);
        }
        return results;
    }

    /** @return the cards of all expansions, first those that are only in one edition of theirs, if there are some */
    private static List<Item> groupByEdition(Context context, List<Item> cards) {
        List<Item> first = new ArrayList<Item>(), second = new ArrayList<Item>(), others = new ArrayList<Item>();
        for (Item item : cards)
            (item.edition == CardEdition.FIRST ? first : item.edition == CardEdition.SECOND ? second : others).add(item);
        if (first.isEmpty() && second.isEmpty())
            return cards;
        List<Item> results = new ArrayList<Item>();
        if (!first.isEmpty()) {
            results.add(newHeading(getName(context, CardEdition.FIRST)));
            results.addAll(first);
        }
        if (!second.isEmpty()) {
            results.add(newHeading(getName(context, CardEdition.SECOND)));
            results.addAll(second);
        }
        if (!others.isEmpty()) {
            results.add(newHeading(context.getString(R.string.glossary_other)));
            results.addAll(others);
        }
        return results;
    }

    /** @return how many cards there are among the items, without the headings */
    public static int countCards(List<Item> items) {
        int count = 0;
        for (Item item : items)
            count += item.kind == HEADING ? 0 : 1;
        return count;
    }

    private static boolean matches(Item item, String text, Filter filter) {
        Card card = Cards.cardNameToCard.get(item.card.originalSafeName);
        if (card == null || !filter.matchesCost(item.card, card) || !filter.art.isEmpty() && !filter.art.contains(item.art))
            return false;
        if (!filter.status.isEmpty() && !filter.status.contains(CardStatus.of(card)))
            return false;
        for (Type type : filter.types) {
            if (!card.is(type))
                return false;
        }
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
            return EVENTS;
        if (card.is(Type.Project))
            return PROJECTS;
        if (card.is(Type.Landmark))
            return LANDMARKS;
        if (card.is(Type.Way))
            return WAYS;
        if (card.is(Type.Boon))
            return BOONS;
        if (card.is(Type.Hex))
            return HEXES;
        if (card.is(Type.Ally))
            return ALLIES;
        return expansion == null || isKingdomCard(card, expansion) ? KINGDOM : OTHER;
    }

    /** @return whether it is one of the piles that a game is played with, also if it can't be played here yet */
    private static boolean isKingdomCard(Card version, Expansion expansion) {
        Card card = Cards.getOriginalCard(version);
        return expansion != null && !isWide(card) && (Cards.actionCards.contains(card)
                || Cards.alliesCards.contains(card) && !Cards.alliesPileCards.contains(card));
    }

    static boolean isWide(Card card) {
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
        GridLayoutManager layout = new GridLayoutManager(list.getContext(), columns * wideColumns * TILE_COLUMNS) {
            /** The next rows are made before they can be seen, because the texts of a translated card take a moment */
            @Override
            protected void calculateExtraLayoutSpace(@NonNull RecyclerView.State state, @NonNull int[] extraSpace) {
                super.calculateExtraLayoutSpace(state, extraSpace);
                extraSpace[1] = Math.max(extraSpace[1], getHeight() / 2);
            }
        };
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
            /** The loader looks at it from other threads */
            volatile Item item;
            /** The size of the image, which is known before the view has it */
            int width, height;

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
            int width = 0, height = 0;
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
                width = (parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight()) / (kind == IMAGE ? columns : wideColumns)
                        - view.getPaddingLeft() - view.getPaddingRight();
                height = Math.round(width * (kind == IMAGE ? RATIO : WIDE_RATIO));
                view.findViewById(R.id.cardImage).getLayoutParams().height = height;
            }
            final Holder holder = new Holder(view);
            holder.width = width;
            holder.height = height;
            if (kind != HEADING) {
                SoundEffects.noPhoneSound(view);
                view.setOnClickListener(v -> {
                    CardView card = new CardView(context, null, holder.item.card);
                    card.showDetails(true);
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

        /** The background stands in for a picture while it loads. Then it goes: the pictures have transparent edges. */
        private static void showPlaceholder(ImageView view, boolean show) {
            if (view.getTag(R.id.cardImage) == null)
                view.setTag(R.id.cardImage, view.getBackground());
            view.setBackground(show ? (Drawable) view.getTag(R.id.cardImage) : null);
        }

        private static void showImage(final Holder holder) {
            final ImageView view = holder.itemView.findViewById(R.id.cardImage);
            final Item item = holder.item;
            view.setContentDescription(item.card.name);
            // The images are in English, so in other languages the cards get their texts in that language
            final Context context = view.getContext();
            final Card shown = Cards.cardNameToCard.get(item.card.originalSafeName);
            Card card = ThemeSetter.isEnglish(context) ? null : shown;
            Bitmap image = card == null ? CardImages.getLoaded(item.image) : TranslatedCard.getMadeSmall(context, card, holder.width);
            view.setImageBitmap(image);
            showPlaceholder(view, image == null);
            if (image != null)
                return;
            final TranslatedCard.Texts texts = card == null ? null : new TranslatedCard.Texts(context, card, CardView.getTypes(context, item.card));
            load(shown == null ? null : shown.getExpansion(), () -> {
                if (holder.item != item) // scrolled past already
                    return;
                Bitmap original = CardImages.load(context.getApplicationContext(), item.image);
                final Bitmap loaded = texts == null || original == null ? original : TranslatedCard.getSmall(context, texts, original, holder.width, holder.height);
                if (loaded == null)
                    return;
                mainThread.post(() -> { // not view.post(), that can get lost while the view is added to the screen
                    if (holder.item == item) { // it may show another card by now
                        view.setImageBitmap(loaded);
                        showPlaceholder(view, false);
                    }
                });
            });
        }
    }
}

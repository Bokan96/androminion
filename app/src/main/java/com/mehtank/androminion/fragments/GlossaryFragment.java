package com.mehtank.androminion.fragments;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.ui.CardView;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.FileManager;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.RemotePlayer;
import com.vdom.core.Type;

/**
 * All cards of an expansion: the images that are bundled with the app, or tiles like in the game if there are none.
 */
public class GlossaryFragment extends Fragment {
    private static final String EXPANSION = "expansion";

    /** Kinds of items in the list */
    private static final int HEADING = 0, IMAGE = 1, WIDE_IMAGE = 2, TILE = 3;
    private static final int TILE_COLUMNS = 5;

    private static final ExecutorService loader = Executors.newFixedThreadPool(2);
    private static final Handler mainThread = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(
            (int) Math.min(48 << 20, Runtime.getRuntime().maxMemory() / 8)) {
        @Override
        protected int sizeOf(String name, Bitmap image) {
            return image.getByteCount();
        }
    };

    private static class Item {
        int kind;
        String heading;
        MyCard card;
        String image;
    }

    /** @param expansion null for the basic cards */
    public static GlossaryFragment create(Expansion expansion) {
        GlossaryFragment fragment = new GlossaryFragment();
        Bundle arguments = new Bundle();
        arguments.putString(EXPANSION, expansion == null ? null : expansion.name());
        fragment.setArguments(arguments);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        String name = requireArguments().getString(EXPANSION);
        final List<Item> items = getItems(requireContext(), name == null ? null : Expansion.valueOf(name));

        int width = getResources().getConfiguration().screenWidthDp;
        final int columns = Math.max(3, width / 150);
        final int wideColumns = Math.max(2, width / 230);
        GridLayoutManager layout = new GridLayoutManager(getContext(), columns * wideColumns * TILE_COLUMNS);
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

        RecyclerView list = (RecyclerView) inflater.inflate(R.layout.fragment_glossary, container, false);
        list.setLayoutManager(layout);
        list.setAdapter(new CardAdapter(items, columns, wideColumns));
        return list;
    }

    // ------------------------------------------------------------------ which cards

    private static List<Item> getItems(Context context, Expansion expansion) {
        int[] headings = { R.string.glossary_kingdom, R.string.glossary_events, R.string.glossary_projects, R.string.glossary_landmarks,
                R.string.glossary_ways, R.string.glossary_boons, R.string.glossary_hexes, R.string.glossary_other };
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

        List<Item> items = new ArrayList<Item>();
        int used = 0;
        for (List<MyCard> group : groups)
            used += group.isEmpty() ? 0 : 1;
        for (int i = 0; i < headings.length; i++) {
            List<MyCard> group = groups.get(i);
            if (group.isEmpty())
                continue;
            if (used > 1) {
                Item heading = new Item();
                heading.kind = HEADING;
                heading.heading = context.getString(headings[i]);
                items.add(heading);
            }
            if (expansion == null)
                Collections.sort(group, (a, b) -> a.isTreasure != b.isTreasure ? (a.isTreasure ? -1 : 1)
                        : a.isCurse != b.isCurse ? (b.isCurse ? -1 : 1) : a.cost - b.cost);
            else
                Collections.sort(group, (a, b) -> wide.contains(a) != wide.contains(b) ? (wide.contains(a) ? 1 : -1)
                        : a.name.compareToIgnoreCase(b.name));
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
        return expansion == null || Cards.actionCards.contains(card) ? 0 : 7;
    }

    private static boolean isWide(Card card) {
        for (Type type : new Type[] { Type.Event, Type.Project, Type.Landmark, Type.Way, Type.Boon, Type.Hex, Type.State, Type.Artifact }) {
            if (card.is(type))
                return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ how they look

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
            Bitmap image = images.get(item.image);
            view.setImageBitmap(image);
            if (image != null)
                return;
            final Context context = view.getContext().getApplicationContext();
            loader.execute(() -> {
                final Bitmap loaded = FileManager.getBundledCardImage(context, item.image);
                if (loaded == null)
                    return;
                images.put(item.image, loaded);
                mainThread.post(() -> { // not view.post(), that can get lost while the view is added to the screen
                    if (holder.item == item) // it may show another card by now
                        view.setImageBitmap(loaded);
                });
            });
        }
    }
}

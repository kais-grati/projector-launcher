package com.projectorhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SportsCarousel extends LinearLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int ACCENT = Ui.ACCENT;
    private static final int SETS = 3;
    private static final long SELECT_DURATION = 200;
    private static final Interpolator SELECT_INTERPOLATOR = new DecelerateInterpolator(1.5f);

    private static final class Item {
        final String kicker, title, url;
        final int image, glow;
        final boolean tennis;
        Bitmap bitmap;
        Item(String kicker, String title, int image, int glow, String url, boolean tennis) {
            this.kicker = kicker;
            this.title = title;
            this.image = image;
            this.glow = glow;
            this.url = url;
            this.tennis = tennis;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final List<View> cards = new ArrayList<>();
    private final List<ImageView> cardArts = new ArrayList<>();
    private final List<View> dots = new ArrayList<>();
    private final Map<Integer, Bitmap> imageCache = new HashMap<>();
    private final Ui.Glow glow;
    private HorizontalScrollView scroller;
    private LinearLayout track;
    private LinearLayout dotsRow;
    private LinearLayout fixtureTrack;
    private List<UpcomingGames.Game> fixtures = new ArrayList<>();
    private boolean fixturesLoaded;
    private boolean jumping;
    private int selectedIndex = -1;
    private ValueAnimator selectionAnim;

    public SportsCarousel(Context context, Ui.Glow glow) {
        super(context);
        this.glow = glow;
        setOrientation(VERTICAL);
        setPadding(0, dp(20), 0, dp(24));

        fixtures = UpcomingGames.cached(getContext());
        loadInitialItems();
        addView(buildHeader());
        addView(buildScroller());
        addView(buildFixtures());
        addView(buildDots());
        select(items.size());
        SportsFeed.refresh(context, this::applyFeed);
        UpcomingGames.refresh(context, this::applyFixtures);
    }

    private void loadInitialItems() {
        List<SportsFeed.FeedItem> cached = SportsFeed.cached(getContext());
        if (!cached.isEmpty()) {
            itemsFromFeed(cached, null);
        } else {
            bundledItems();
        }
    }

    private void bundledItems() {
        items.add(new Item("Football / Premier League", "Arsenal 2–2 Manchester City",
                R.drawable.sport_football, 0xFFC8102E,
                "https://www.youtube.com/watch?v=XDmHFmGl5zI", false));
        items.add(new Item("Football / Premier League", "Aston Villa 2–1 Everton",
                R.drawable.sport_football2, 0xFF670E36,
                "https://www.youtube.com/watch?v=WPz5uBx1exk", false));
        items.add(new Item("Football / La Liga", "Barcelona 2–1 Atlético Madrid",
                R.drawable.sport_football3, 0xFF004D98,
                "https://www.youtube.com/watch?v=PdN0apYhzys", false));
        items.add(new Item("Football / Bundesliga", "Dortmund 1–2 Leverkusen",
                R.drawable.sport_football4, 0xFFFDE100,
                "https://www.youtube.com/watch?v=H7124DPsEsI", false));
        items.add(new Item("Football / Serie A", "Cagliari 0–1 AC Milan",
                R.drawable.sport_football5, 0xFFFB090B,
                "https://www.youtube.com/watch?v=qu1Am4dtc5k", false));
        items.add(new Item("Basketball / NBA", "Clippers 122–124 Timberwolves",
                R.drawable.sport_nba, 0xFFFDB927,
                "https://www.youtube.com/watch?v=7ew-KX6RmFQ", false));
        items.add(new Item("American Football / NFL", "Buccaneers 20–38 Panthers",
                R.drawable.sport_nfl, 0xFF2C7A5B,
                "https://www.youtube.com/watch?v=xKogXztzgqM", false));
        items.add(new Item("Motorsport / Formula 1", "Qatar Grand Prix",
                R.drawable.sport_f1, 0xFFFF2D3D,
                "https://www.youtube.com/watch?v=G_FfByX4QBI", false));
        items.add(new Item("Tennis / ATP", "Zverev vs Alcaraz", 0, 0xFFD7FF4A,
                "https://www.youtube.com/results?search_query=Zverev+Alcaraz+highlights", true));
        items.add(new Item("Football / Ligue 1", "Lyon 1–3 Monaco",
                R.drawable.sport_football6, 0xFF1B3A8C,
                "https://www.youtube.com/watch?v=ogZ_SXzxfyU", false));
    }

    private void itemsFromFeed(List<SportsFeed.FeedItem> feed, Map<String, Bitmap> images) {
        items.clear();
        for (SportsFeed.FeedItem item : feed) {
            Item entry = new Item(item.kicker, item.title, fallbackFor(item.sport),
                    item.glow, item.url, item.tennis);
            if (images != null && item.imageUrl != null) {
                entry.bitmap = images.get(item.imageUrl);
            }
            items.add(entry);
        }
    }

    private int fallbackFor(String sport) {
        if (sport == null) return R.drawable.sport_football;
        switch (sport) {
            case "nba": return R.drawable.sport_nba;
            case "nfl": return R.drawable.sport_nfl;
            case "f1": return R.drawable.sport_f1;
            case "tennis": return 0;
            default: return R.drawable.sport_football;
        }
    }

    private void applyFeed(List<SportsFeed.FeedItem> feed, Map<String, Bitmap> images) {
        if (feed == null || feed.isEmpty()) return;
        if (findFocus() != null) return;
        itemsFromFeed(feed, images);
        fillTrack();
        fillDots();
        select(items.size());
    }

    private View buildHeader() {
        LinearLayout head = new LinearLayout(getContext());
        head.setGravity(Gravity.BOTTOM);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(dp(40), 0, dp(40), dp(12));
        TextView t = new TextView(getContext());
        t.setText("Sports");
        t.setTextColor(BONE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        t.setTypeface(Ui.font(getContext(), 600));
        t.setLetterSpacing(-.03f);
        TextView s = new TextView(getContext());
        s.setText("Highlights across sports");
        s.setTextColor(MUTED);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        s.setTypeface(Ui.font(getContext(), 400));
        head.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(s);
        return head;
    }

    private View buildScroller() {
        scroller = new CardScroller(getContext());
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);

        track = new LinearLayout(getContext());
        track.setOrientation(HORIZONTAL);
        track.setClipChildren(false);
        track.setClipToPadding(false);
        track.setPadding(dp(0), dp(8), dp(0), dp(8));
        scroller.addView(track);

        fillTrack();

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(230));
        scroller.setLayoutParams(slp);
        return scroller;
    }

    private View buildFixtures() {
        LinearLayout section = new LinearLayout(getContext());
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(40), dp(10), dp(40), 0);

        LinearLayout head = new LinearLayout(getContext());
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.BOTTOM);
        TextView label = new TextView(getContext());
        label.setText("Hot fixtures");
        label.setTextColor(BONE);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        label.setTypeface(Ui.font(getContext(), 600));
        head.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView note = new TextView(getContext());
        note.setText("Upcoming");
        note.setTextColor(MUTED);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        note.setTypeface(Ui.font(getContext(), 500));
        head.addView(note);
        section.addView(head);

        fixtureTrack = new LinearLayout(getContext());
        fixtureTrack.setOrientation(LinearLayout.HORIZONTAL);
        fixtureTrack.setClipChildren(false);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(8);
        section.addView(fixtureTrack, tlp);
        fillFixtures();
        return section;
    }

    private void applyFixtures(List<UpcomingGames.Game> games) {
        fixturesLoaded = true;
        if (games != null && !games.isEmpty()) fixtures = new ArrayList<>(games);
        fillFixtures();
    }

    private void fillFixtures() {
        if (fixtureTrack == null) return;
        fixtureTrack.removeAllViews();
        if (fixtures.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(fixturesLoaded ? "No hot fixtures available"
                    : "Loading hot fixtures…");
            empty.setTextColor(MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            empty.setTypeface(Ui.font(getContext(), 400));
            empty.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x08FFFFFF);
            bg.setCornerRadius(dp(8));
            empty.setBackground(bg);
            fixtureTrack.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
            return;
        }
        int count = Math.min(3, fixtures.size());
        for (int i = 0; i < count; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, dp(72), 1f);
            if (i < count - 1) lp.rightMargin = dp(12);
            fixtureTrack.addView(buildFixtureCard(fixtures.get(i)), lp);
        }
    }

    private View buildFixtureCard(UpcomingGames.Game game) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0E13);
        bg.setCornerRadius(dp(8));
        bg.setStroke(1, 0x14EEF4F8);
        card.setBackground(bg);

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(getContext());
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(game.glow);
        dot.setBackground(dotBg);
        top.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(6)));

        TextView when = new TextView(getContext());
        when.setText(game.when.isEmpty() ? "Date to be confirmed" : game.when);
        when.setTextColor(MUTED);
        when.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        when.setTypeface(Ui.font(getContext(), 500));
        when.setSingleLine(true);
        when.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = dp(7);
        top.addView(when, wlp);
        card.addView(top);

        TextView teams = new TextView(getContext());
        teams.setText(game.home + " – " + game.away);
        teams.setTextColor(BONE);
        teams.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        teams.setTypeface(Ui.font(getContext(), 600));
        teams.setMaxLines(2);
        teams.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(7);
        card.addView(teams, tlp);
        return card;
    }

    private void fillTrack() {
        if (selectionAnim != null) selectionAnim.cancel();
        selectedIndex = -1;
        track.removeAllViews();
        cards.clear();
        cardArts.clear();
        for (int set = 0; set < SETS; set++) {
            for (int i = 0; i < items.size(); i++) {
                View card = buildCard(items.get(i));
                final int index = set * items.size() + i;
                ImageView art = null;
                if (!items.get(i).tennis) {
                    View first = ((ViewGroup) card).getChildAt(0);
                    if (first instanceof ImageView) art = (ImageView) first;
                }
                cardArts.add(art);
                card.setTag(index);
                card.setOnKeyListener((v, keyCode, event) -> {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                    // Held D-pad must never run off the three cloned sets. Rewind instantly
                    // to the identical middle card, then slide one card to the real neighbour.
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && index == 0) {
                        jumping = true;
                        cards.get(items.size()).requestFocus();
                        jumping = false;
                        cards.get(items.size() - 1).requestFocus();
                        return true;
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && index == items.size() * 3 - 1) {
                        jumping = true;
                        cards.get(items.size() * 2 - 1).requestFocus();
                        jumping = false;
                        cards.get(items.size() * 2).requestFocus();
                        return true;
                    }
                    return false;
                });
                card.setOnFocusChangeListener((v, has) -> {
                    if (has) {
                        if (glow != null) glow.set(items.get(index % items.size()).glow);
                        select(index);
                    }
                });
                track.addView(card);
                cards.add(card);
            }
        }
    }

    private View buildCard(Item item) {
        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClipChildren(true);
        FocusBg ring = new FocusBg(ACCENT, getResources().getDisplayMetrics().density,
                11.5f, true, true);
        card.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0E13);
        bg.setCornerRadius(dp(11));
        card.setBackground(bg);

        if (item.tennis) {
            View art = new View(getContext());
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF1E5A36, 0xFF07130D});
            art.setBackground(g);
            card.addView(art, match());
            TennisView ball = new TennisView(getContext());
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(110), dp(110),
                    Gravity.CENTER);
            card.addView(ball, blp);
        } else {
            ImageView art = new ImageView(getContext());
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setImageBitmap(cardBitmap(item));
            card.addView(art, match());
        }

        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xE607090D, 0x3307090D, 0x0007090D}));
        card.addView(shade, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(12), dp(8), dp(12), dp(11));
        copy.setGravity(Gravity.BOTTOM);
        TextView kicker = new TextView(getContext());
        kicker.setText(item.kicker);
        kicker.setTextColor(0xB3EEF4F8);
        kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.5f);
        kicker.setTypeface(Ui.font(getContext(), 600));
        TextView title = new TextView(getContext());
        title.setText(item.title);
        title.setTextColor(BONE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Ui.font(getContext(), 600));
        title.setMaxLines(2);
        TextView play = new TextView(getContext());
        play.setText("Highlights");
        play.setTextColor(ACCENT);
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7f);
        play.setTypeface(Ui.font(getContext(), 700));
        copy.addView(kicker);
        copy.addView(title);
        copy.addView(play);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        card.addView(copy, clp);

        TextView yt = new TextView(getContext());
        yt.setText("YouTube");
        yt.setTextColor(Color.WHITE);
        yt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 5.5f);
        yt.setTypeface(Ui.font(getContext(), 700));
        GradientDrawable ybg = new GradientDrawable();
        ybg.setColor(0xFFFF0033);
        ybg.setCornerRadius(dp(3));
        yt.setBackground(ybg);
        yt.setPadding(dp(5), dp(2), dp(5), dp(2));
        FrameLayout.LayoutParams ylp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.TOP);
        ylp.topMargin = dp(9);
        ylp.rightMargin = dp(9);
        card.addView(yt, ylp);

        card.setOnClickListener(v -> open(item.url));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(320), dp(204));
        lp.rightMargin = dp(17);
        card.setLayoutParams(lp);
        card.setScaleX(0.88f);
        card.setScaleY(0.88f);
        card.setAlpha(0.5f);
        return card;
    }

    private View buildDots() {
        dotsRow = new LinearLayout(getContext());
        dotsRow.setGravity(Gravity.CENTER);
        dotsRow.setOrientation(HORIZONTAL);
        dotsRow.setPadding(0, dp(2), 0, 0);
        fillDots();
        return dotsRow;
    }

    private void fillDots() {
        dotsRow.removeAllViews();
        dots.clear();
        for (int i = 0; i < items.size(); i++) {
            View dot = new View(getContext());
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(0x40EEF4F8);
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(5), dp(5));
            dlp.leftMargin = dp(3);
            dlp.rightMargin = dp(3);
            dotsRow.addView(dot, dlp);
            dots.add(dot);
        }
    }

    private void select(int index) {
        if (index == selectedIndex && !jumping) return;
        final boolean instant = jumping;
        final int previous = selectedIndex;
        selectedIndex = index;
        int real = ((index % items.size()) + items.size()) % items.size();

        for (int i = 0; i < cards.size(); i++) {
            View card = cards.get(i);
            int cardIndex = (int) card.getTag();
            int distance = Math.abs(cardIndex - index);
            boolean on = cardIndex == index;

            if (distance <= 4) {
                ImageView art = cardArts.get(i);
                if (art != null) {
                    art.setImageBitmap(cardBitmap(items.get(cardIndex % items.size())));
                }
            }
            FocusBg ring = (FocusBg) card.getForeground();
            if (ring != null) ring.setFocused(on);

            if (instant || (cardIndex != index && cardIndex != previous)) {
                card.animate().cancel();
                card.setScaleX(scaleFor(cardIndex, index));
                card.setScaleY(scaleFor(cardIndex, index));
                card.setAlpha(alphaFor(cardIndex, index));
            }
        }

        for (int i = 0; i < dots.size(); i++) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(i == real ? ACCENT : 0x40EEF4F8);
            dots.get(i).setBackground(g);
        }

        scroller.post(() -> {
            if (selectedIndex == index) animateSelection(index, previous, instant);
        });
    }

    private float scaleFor(int cardIndex, int selected) {
        int distance = Math.abs(cardIndex - selected);
        return distance == 0 ? 1.04f : distance == 1 ? 0.94f : 0.9f;
    }

    private float alphaFor(int cardIndex, int selected) {
        int distance = Math.abs(cardIndex - selected);
        return distance == 0 ? 1f : distance == 1 ? 0.65f : 0.5f;
    }

    private void animateSelection(int index, int previous, boolean instant) {
        if (selectedIndex != index || cards.isEmpty()) return;
        View card = cards.get(index);
        int target = card.getLeft() - (scroller.getWidth() - card.getWidth()) / 2;
        if (selectionAnim != null) selectionAnim.cancel();
        if (instant) {
            scroller.scrollTo(target, 0);
            return;
        }

        final int startScroll = scroller.getScrollX();
        final View selected = cards.get(index);
        final View old = previous >= 0 && previous < cards.size() && previous != index
                ? cards.get(previous) : null;
        final float selectedScale = selected.getScaleX();
        final float selectedAlpha = selected.getAlpha();
        final float oldScale = old != null ? old.getScaleX() : 1f;
        final float oldAlpha = old != null ? old.getAlpha() : 1f;
        final float selectedTargetScale = scaleFor(index, index);
        final float oldTargetScale = old != null
                ? scaleFor((Integer) old.getTag(), index) : 1f;
        final float oldTargetAlpha = old != null
                ? alphaFor((Integer) old.getTag(), index) : 1f;

        selectionAnim = ValueAnimator.ofFloat(0f, 1f);
        selectionAnim.setDuration(SELECT_DURATION);
        selectionAnim.setInterpolator(SELECT_INTERPOLATOR);
        selectionAnim.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            scroller.scrollTo(startScroll + Math.round((target - startScroll) * t), 0);
            selected.setScaleX(selectedScale + (selectedTargetScale - selectedScale) * t);
            selected.setScaleY(selectedScale + (selectedTargetScale - selectedScale) * t);
            selected.setAlpha(selectedAlpha + (1f - selectedAlpha) * t);
            if (old != null) {
                old.setScaleX(oldScale + (oldTargetScale - oldScale) * t);
                old.setScaleY(oldScale + (oldTargetScale - oldScale) * t);
                old.setAlpha(oldAlpha + (oldTargetAlpha - oldAlpha) * t);
            }
        });
        selectionAnim.start();
    }

    private void open(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception ignored) { }
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private Bitmap cardBitmap(Item item) {
        if (item.bitmap != null) return item.bitmap;
        if (item.image == 0) return null;
        Bitmap bitmap = imageCache.get(item.image);
        if (bitmap == null) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            bitmap = BitmapFactory.decodeResource(getResources(), item.image, options);
            imageCache.put(item.image, bitmap);
        }
        return bitmap;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    private class CardScroller extends HorizontalScrollView {
        CardScroller(Context context) { super(context); }

        @Override
        public boolean requestChildRectangleOnScreen(View child, Rect rectangle, boolean immediate) {
            return true;
        }

        @Override
        protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
            return 0;
        }
    }

    private static class TennisView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        TennisView(Context c) { super(c); }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), m = Math.min(w, h);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(m / 28f);
            paint.setColor(0x88D7FF4A);
            canvas.drawCircle(w / 2f, h / 2f, m * 0.38f, paint);
            canvas.drawArc(w / 2f - m * 0.38f, h / 2f - m * 0.38f,
                    w / 2f + m * 0.38f, h / 2f + m * 0.38f, 200f, 140f, false, paint);
            canvas.drawArc(w / 2f - m * 0.38f, h / 2f - m * 0.38f,
                    w / 2f + m * 0.38f, h / 2f + m * 0.38f, 20f, 140f, false, paint);
        }
    }
}

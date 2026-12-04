package com.projectorhome;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Apple-Sports-inspired scoreboard: a featured result, a latest-results rail,
 * sport filters and the next fixtures. Highlights open the source video.
 */
public class SportsCarousel extends LinearLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int BLUE = 0xFF0A84FF;
    private static final String[] FILTER_LABELS = {
            "All", "Football", "Basketball", "Motorsport"
    };
    private static final String[] FILTER_SPORTS = {null, "football", "nba", "f1"};
    private static final Pattern RESULT = Pattern.compile(
            "^(.+?)\\s+(\\d+)\\s*[\\u2013-]\\s*(\\d+)\\s+(.+)$");

    private static final int[] FALLBACK_CREST = {
            0xFF2E6FA8, 0xFFC8102E, 0xFF1DB954, 0xFF9146FF, 0xFFFDB927,
            0xFF2C7A5B, 0xFF005BAA, 0xFFE63312, 0xFF004D98, 0xFF95BFE5
    };

    private static final class Item {
        final String kicker, title, url, sport;
        final int glow;

        Item(String kicker, String title, String url, String sport, int glow) {
            this.kicker = kicker;
            this.title = title;
            this.url = url;
            this.sport = sport;
            this.glow = glow;
        }
    }

    private static final class Result {
        final String home, away;
        final int homeScore, awayScore;

        Result(String home, String away, int homeScore, int awayScore) {
            this.home = home;
            this.away = away;
            this.homeScore = homeScore;
            this.awayScore = awayScore;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private List<UpcomingGames.Game> fixtures = new ArrayList<>();
    private final List<TextView> tabs = new ArrayList<>();
    private final Ui.Glow glow;
    private FrameLayout featureSlot;
    private LinearLayout resultList;
    private LinearLayout fixturesRow;
    private Item featured;
    private int filter;
    private boolean fixturesLoaded;

    public SportsCarousel(Context context, Ui.Glow glow) {
        super(context);
        this.glow = glow;
        setOrientation(VERTICAL);
        setClipChildren(false);
        setPadding(dp(40), dp(20), dp(40), dp(24));

        fixtures = UpcomingGames.cached(getContext());
        loadInitialItems();
        addView(buildHeader());
        addView(buildBoard());
        addView(buildFixtures());
        renderBoard();

        SportsFeed.refresh(context, this::applyFeed);
        UpcomingGames.refresh(context, this::applyFixtures);
    }

    private void loadInitialItems() {
        List<SportsFeed.FeedItem> cached = SportsFeed.cached(getContext());
        if (!cached.isEmpty()) itemsFromFeed(cached);
        else bundledItems();
    }

    private void bundledItems() {
        items.add(new Item("Football / Premier League", "Arsenal 2–2 Manchester City",
                "https://www.youtube.com/watch?v=XDmHFmGl5zI", "football", 0xFFC8102E));
        items.add(new Item("Football / Premier League", "Aston Villa 2–1 Everton",
                "https://www.youtube.com/watch?v=WPz5uBx1exk", "football", 0xFF670E36));
        items.add(new Item("Football / La Liga", "Barcelona 2–1 Atlético Madrid",
                "https://www.youtube.com/watch?v=PdN0apYhzys", "football", 0xFF004D98));
        items.add(new Item("Football / Bundesliga", "Dortmund 1–2 Leverkusen",
                "https://www.youtube.com/watch?v=H7124DPsEsI", "football", 0xFFFDE100));
        items.add(new Item("Football / Serie A", "Cagliari 0–1 AC Milan",
                "https://www.youtube.com/watch?v=qu1Am4dtc5k", "football", 0xFFFB090B));
        items.add(new Item("Basketball / NBA", "Clippers 122–124 Timberwolves",
                "https://www.youtube.com/watch?v=7ew-KX6RmFQ", "nba", 0xFFFDB927));
        items.add(new Item("American Football / NFL", "Buccaneers 20–38 Panthers",
                "https://www.youtube.com/watch?v=xKogXztzgqM", "nfl", 0xFF2C7A5B));
        items.add(new Item("Motorsport / Formula 1", "Qatar Grand Prix",
                "https://www.youtube.com/watch?v=G_FfByX4QBI", "f1", 0xFFFF2D3D));
        items.add(new Item("Tennis / ATP", "Zverev vs Alcaraz",
                "https://www.youtube.com/results?search_query=Zverev+Alcaraz+highlights",
                "tennis", 0xFFD7FF4A));
        items.add(new Item("Football / Ligue 1", "Lyon 1–3 Monaco",
                "https://www.youtube.com/watch?v=ogZ_SXzxfyU", "football", 0xFF1B3A8C));
    }

    private void itemsFromFeed(List<SportsFeed.FeedItem> feed) {
        items.clear();
        for (SportsFeed.FeedItem item : feed) {
            items.add(new Item(item.kicker, item.title, item.url,
                    item.sport == null ? "" : item.sport, item.glow));
        }
    }

    private void applyFeed(List<SportsFeed.FeedItem> feed) {
        if (feed == null || feed.isEmpty()) return;
        if (findFocus() != null) return;
        itemsFromFeed(feed);
        renderBoard();
    }

    private void applyFixtures(List<UpcomingGames.Game> games) {
        fixturesLoaded = true;
        if (games != null && !games.isEmpty()) fixtures = new ArrayList<>(games);
        fillFixtures();
    }

    private View buildHeader() {
        LinearLayout head = new LinearLayout(getContext());
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.BOTTOM);
        head.setClipChildren(false);

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(VERTICAL);
        TextView title = text("Sports", 24f, BONE, 600);
        title.setLetterSpacing(-.035f);
        title.setIncludeFontPadding(false);
        copy.addView(title);
        TextView meta = text("Latest results, highlights and the next games",
                9f, MUTED, 400);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(7);
        copy.addView(meta, mlp);
        head.addView(copy, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout tabRow = new LinearLayout(getContext());
        tabRow.setOrientation(HORIZONTAL);
        tabRow.setGravity(Gravity.CENTER_VERTICAL);
        tabRow.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabRow.setBackground(rounded(0x0FFFFFFF, 99, 0x1AFFFFFF, 1));
        tabRow.setClipChildren(false);
        for (int i = 0; i < FILTER_LABELS.length; i++) {
            final int index = i;
            TextView tab = text(FILTER_LABELS[i], 7.5f, MUTED, 600);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(10), dp(5), dp(10), dp(5));
            tab.setFocusable(true);
            tab.setClickable(true);
            tab.setId(View.generateViewId());
            tab.setOnClickListener(v -> setFilter(index));
            tab.setOnFocusChangeListener((v, has) -> styleTab((TextView) v, index));
            tabs.add(tab);
            tabRow.addView(tab);
        }
        for (int i = 0; i < tabs.size(); i++) {
            int prev = Math.max(0, i - 1);
            int next = Math.min(tabs.size() - 1, i + 1);
            tabs.get(i).setNextFocusLeftId(tabs.get(prev).getId());
            tabs.get(i).setNextFocusRightId(tabs.get(next).getId());
            tabs.get(i).setNextFocusDownId(View.NO_ID);
        }
        head.addView(tabRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(12);
        head.setLayoutParams(hlp);
        updateTabs();
        return head;
    }

    private View buildBoard() {
        LinearLayout board = new LinearLayout(getContext());
        board.setOrientation(HORIZONTAL);
        board.setClipChildren(false);

        featureSlot = new FrameLayout(getContext());
        featureSlot.setClipChildren(false);
        board.addView(featureSlot, new LinearLayout.LayoutParams(dp(520), dp(212)));

        resultList = new LinearLayout(getContext());
        resultList.setOrientation(VERTICAL);
        resultList.setClipChildren(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(344), dp(212));
        rlp.leftMargin = dp(16);
        board.addView(resultList, rlp);

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(12);
        board.setLayoutParams(blp);
        return board;
    }

    private View buildFixtures() {
        fixturesRow = new LinearLayout(getContext());
        fixturesRow.setOrientation(HORIZONTAL);
        fixturesRow.setGravity(Gravity.CENTER_HORIZONTAL);
        fixturesRow.setClipChildren(false);
        fillFixtures();
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(22);
        fixturesRow.setLayoutParams(flp);
        return fixturesRow;
    }

    private void fillFixtures() {
        if (fixturesRow == null) return;
        fixturesRow.removeAllViews();
        if (fixtures.isEmpty()) {
            TextView empty = text(fixturesLoaded ? "No upcoming fixtures"
                    : "Loading fixtures…", 8f, MUTED, 400);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(rounded(0x08FFFFFF, 14, 0x14FFFFFF, 1));
            fixturesRow.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(84)));
            return;
        }
        int count = Math.min(3, fixtures.size());
        for (int i = 0; i < count; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(285), dp(84));
            if (i < count - 1) lp.rightMargin = dp(12);
            fixturesRow.addView(buildFixtureTile(fixtures.get(i)), lp);
        }
    }

    private View buildFixtureTile(UpcomingGames.Game game) {
        LinearLayout tile = new LinearLayout(getContext());
        tile.setOrientation(VERTICAL);
        tile.setPadding(dp(10), dp(8), dp(10), dp(8));
        tile.setBackground(rounded(0x08FFFFFF, 14, 0x14FFFFFF, 1));
        TextView when = text(game.when.isEmpty() ? "Date to be confirmed" : game.when,
                7f, MUTED, 500);
        when.setSingleLine(true);
        when.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(when);
        TextView league = text(game.league, 6.5f, 0x99EEF4F8, 500);
        league.setSingleLine(true);
        league.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(3);
        tile.addView(league, llp);

        tile.addView(fixtureTeam(game.home, game.glow), teamLineParams());
        tile.addView(fixtureTeam(game.away, game.glow), teamLineParams());
        return tile;
    }

    private LinearLayout fixtureTeam(String team, int glow) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView crest = crest(team, 12);
        row.addView(crest);
        TextView name = text(team, 9.5f, BONE, 500);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(7);
        row.addView(name, nlp);
        return row;
    }

    private LinearLayout.LayoutParams teamLineParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        return lp;
    }

    private void setFilter(int index) {
        if (index == filter) return;
        filter = index;
        updateTabs();
        renderBoard();
    }

    private void updateTabs() {
        for (int i = 0; i < tabs.size(); i++) styleTab(tabs.get(i), i);
    }

    private void styleTab(TextView tab, int index) {
        boolean active = index == filter;
        boolean focused = tab.hasFocus();
        int fill = active ? BONE : focused ? 0x1FFFFFFF : 0x00000000;
        int textColor = active ? 0xFF0A0A0A : focused ? BONE : MUTED;
        int stroke = focused ? (active ? BLUE : 0x66FFFFFF) : 0;
        int strokeWidth = focused ? (active ? 2 : 1) : 0;
        tab.setTextColor(textColor);
        tab.setBackground(rounded(fill, 99, stroke, strokeWidth));
        tab.setElevation(focused ? dp(2) : 0);
        tab.setScaleX(focused ? 1.04f : 1f);
        tab.setScaleY(focused ? 1.04f : 1f);
    }

    private void renderBoard() {
        List<Item> visible = new ArrayList<>();
        String sport = FILTER_SPORTS[filter];
        for (Item item : items) {
            if (sport == null || sport.equals(item.sport)) visible.add(item);
        }

        List<Item> teamResults = new ArrayList<>();
        for (Item item : visible) {
            if (parse(item) != null) teamResults.add(item);
        }

        featured = !teamResults.isEmpty() ? teamResults.get(0)
                : visible.isEmpty() ? null : visible.get(0);
        List<Item> results = new ArrayList<>();
        if (featured != null) {
            if (!teamResults.isEmpty()) {
                if (filter == 0) {
                    List<String> seenSports = new ArrayList<>();
                    seenSports.add(featured.sport);
                    for (Item item : teamResults) {
                        if (item == featured) continue;
                        if (!seenSports.contains(item.sport)) {
                            seenSports.add(item.sport);
                            results.add(item);
                            if (results.size() >= 4) break;
                        }
                    }
                    for (Item item : teamResults) {
                        if (results.size() >= 4) break;
                        if (item == featured || results.contains(item)) continue;
                        results.add(item);
                    }
                } else {
                    for (Item item : teamResults) {
                        if (item == featured) continue;
                        results.add(item);
                        if (results.size() >= 4) break;
                    }
                }
            }
        }

        featureSlot.removeAllViews();
        resultList.removeAllViews();
        if (featured == null) {
            TextView empty = text("No results for this sport", 10f, MUTED, 500);
            empty.setGravity(Gravity.CENTER);
            featureSlot.addView(empty, match());
            return;
        }

        View feature = buildFeature(featured);
        feature.setId(View.generateViewId());
        featureSlot.addView(feature, match());

        TextView listHead = text("Latest results", 8f, MUTED, 600);
        listHead.setLetterSpacing(.01f);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        resultList.addView(listHead, headLp);

        List<View> rows = new ArrayList<>();
        if (results.isEmpty()) {
            TextView empty = text("No other results", 7.5f, MUTED, 400);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = dp(8);
            resultList.addView(empty, elp);
        } else {
            for (int i = 0; i < results.size(); i++) {
                View row = buildResultRow(results.get(i));
                row.setId(View.generateViewId());
                resultList.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
                rows.add(row);
                if (i < results.size() - 1) {
                    View line = new View(getContext());
                    line.setBackgroundColor(0x1AFFFFFF);
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                    resultList.addView(line, llp);
                }
            }
        }

        int activeTab = tabs.get(filter).getId();
        for (TextView tab : tabs) tab.setNextFocusDownId(feature.getId());
        feature.setNextFocusUpId(activeTab);
        feature.setNextFocusLeftId(feature.getId());
        feature.setNextFocusDownId(feature.getId());
        feature.setNextFocusRightId(rows.isEmpty() ? feature.getId() : rows.get(0).getId());
        for (int i = 0; i < rows.size(); i++) {
            View row = rows.get(i);
            row.setNextFocusLeftId(feature.getId());
            row.setNextFocusRightId(row.getId());
            row.setNextFocusUpId(i == 0 ? activeTab : rows.get(i - 1).getId());
            row.setNextFocusDownId(i == rows.size() - 1 ? row.getId() : rows.get(i + 1).getId());
        }
        if (glow != null) glow.set(featured.glow);
    }

    private View buildFeature(Item item) {
        final Result result = parse(item);
        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipChildren(false);
        card.setClipToOutline(true);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x1AFFFFFF);
        if (result != null) {
            int left = withAlpha(teamColor(result.home), 0x33);
            int right = withAlpha(teamColor(result.away), 0x33);
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            bg.setColors(new int[]{left, 0xFF0B0D11, right});
        } else {
            bg.setColor(0xFF0B0D11);
        }
        card.setBackground(bg);

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(VERTICAL);
        card.addView(content, match());

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView league = text(item.kicker, 7.5f, 0xC7EEF4F8, 600);
        league.setSingleLine(true);
        league.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(league, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout status = new LinearLayout(getContext());
        status.setOrientation(HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(getContext());
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF8E8E93);
        dot.setBackground(dotBg);
        status.addView(dot, new LinearLayout.LayoutParams(dp(4), dp(4)));
        TextView statusText = text(result != null ? "Full time" : "Highlights",
                7f, MUTED, 500);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.leftMargin = dp(6);
        status.addView(statusText, stlp);
        top.addView(status);
        content.addView(top);

        if (result != null) {
            LinearLayout center = new LinearLayout(getContext());
            center.setOrientation(HORIZONTAL);
            center.setGravity(Gravity.CENTER_VERTICAL);
            center.addView(teamColumn(result.home), new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView score = text(result.homeScore + " – " + result.awayScore,
                    44f, BONE, 600);
            score.setIncludeFontPadding(false);
            score.setSingleLine(true);
            score.setGravity(Gravity.CENTER);
            score.setLetterSpacing(-.055f);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.leftMargin = dp(8);
            slp.rightMargin = dp(8);
            center.addView(score, slp);
            center.addView(teamColumn(result.away), new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            content.addView(center, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            TextView title = text(eventTitle(item), 28f, BONE, 600);
            title.setGravity(Gravity.CENTER);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            content.addView(title, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        LinearLayout bottom = new LinearLayout(getContext());
        bottom.setOrientation(HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout pill = new LinearLayout(getContext());
        pill.setOrientation(HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(10), dp(5), dp(12), dp(5));
        pill.setBackground(rounded(BLUE, 99, 0, 0));
        PlayTri tri = new PlayTri(getContext(), 0xFFFFFFFF);
        pill.addView(tri, new LinearLayout.LayoutParams(dp(6), dp(6)));
        TextView watch = text("Watch highlights", 8.5f, 0xFFFFFFFF, 600);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = dp(5);
        pill.addView(watch, wlp);
        bottom.addView(pill);
        TextView note = text("YouTube", 6.5f, MUTED, 500);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = dp(10);
        bottom.addView(note, nlp);
        content.addView(bottom);

        View.OnClickListener open = v -> open(item.url);
        card.setOnClickListener(open);
        pill.setOnClickListener(open);
        card.setOnFocusChangeListener((v, has) -> {
            bg.setStroke(has ? dp(2) : dp(1), has ? 0xE6FFFFFF : 0x1AFFFFFF);
            card.setElevation(has ? dp(8) : 0);
            if (has && glow != null) glow.set(item.glow);
        });
        return card;
    }

    private View teamColumn(String team) {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.addView(crest(team, 52));
        TextView name = text(team, 13f, BONE, 600);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setLetterSpacing(-.02f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(8);
        column.addView(name, nlp);
        return column;
    }

    private View buildResultRow(Item item) {
        final Result result = parse(item);
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(dp(8), dp(4), dp(8), dp(4));
        row.setBackground(rounded(0x00000000, 8, 0, 0));
        row.setOnClickListener(v -> open(item.url));
        row.setOnFocusChangeListener((v, has) -> {
            v.setBackground(has ? rounded(0x12FFFFFF, 8, 0x40FFFFFF, 1)
                    : rounded(0x00000000, 8, 0, 0));
            if (has && glow != null) glow.set(item.glow);
        });

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView league = text(item.kicker, 6.5f, MUTED, 500);
        league.setSingleLine(true);
        league.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(league, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(new PlayDot(getContext(), BLUE),
                new LinearLayout.LayoutParams(dp(10), dp(10)));
        row.addView(top);

        if (result != null) {
            row.addView(teamLine(result.home, result.homeScore));
            row.addView(teamLine(result.away, result.awayScore));
        } else {
            TextView title = text(eventTitle(item), 9.5f, BONE, 600);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(4);
            row.addView(title, tlp);
        }
        return row;
    }

    private LinearLayout teamLine(String team, int score) {
        LinearLayout line = new LinearLayout(getContext());
        line.setOrientation(HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(crest(team, 14));
        TextView name = text(team, 9.5f, 0xE6EEF4F8, 500);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(7);
        line.addView(name, nlp);
        TextView scoreView = text(String.valueOf(score), 9.5f, BONE, 600);
        scoreView.setGravity(Gravity.END);
        line.addView(scoreView);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(2);
        line.setLayoutParams(llp);
        return line;
    }

    private TextView crest(String team, int sizeDp) {
        TextView view = new TextView(getContext());
        view.setText(shortName(team));
        int color = teamColor(team);
        view.setTextColor(textColor(color));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(3.2f, sizeDp * .23f));
        view.setTypeface(Ui.font(getContext(), 700));
        view.setLetterSpacing(.03f);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setIncludeFontPadding(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        bg.setStroke(dp(1), 0x33FFFFFF);
        view.setBackground(bg);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return view;
    }

    private Result parse(Item item) {
        if (item.title == null) return null;
        Matcher m = RESULT.matcher(item.title);
        if (!m.matches()) return null;
        try {
            return new Result(m.group(1).trim(), m.group(4).trim(),
                    Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        } catch (Exception ignored) {
            return null;
        }
    }

    private String eventTitle(Item item) {
        String title = item.title == null ? "" : item.title.trim();
        String lower = title.toLowerCase(Locale.US);
        if (!title.isEmpty() && !lower.equals("null") && !lower.startsWith("null vs ")) {
            return title;
        }
        String kicker = item.kicker == null ? "" : item.kicker;
        int slash = kicker.lastIndexOf('/');
        String sport = slash >= 0 ? kicker.substring(slash + 1).trim() : kicker.trim();
        return (sport.isEmpty() ? "Sport" : sport) + " highlights";
    }

    private String shortName(String team) {
        String n = team.toLowerCase(Locale.US);
        if (n.contains("manchester city")) return "MCI";
        if (n.contains("manchester united")) return "MUN";
        if (n.contains("tottenham")) return "TOT";
        if (n.contains("fulham")) return "FUL";
        if (n.contains("liverpool")) return "LIV";
        if (n.contains("club brugge")) return "CLB";
        if (n.contains("barcelona")) return "BAR";
        if (n.contains("atl")) return "ATM";
        if (n.contains("bayern")) return "BAY";
        if (n.contains("paderborn")) return "PAD";
        if (n.contains("lyon")) return "LYO";
        if (n.contains("monaco")) return "MON";
        if (n.contains("aston villa")) return "AVL";
        if (n.contains("everton")) return "EVE";
        if (n.contains("arsenal")) return "ARS";
        if (n.contains("clippers")) return "LAC";
        if (n.contains("timberwolves")) return "MIN";
        if (n.contains("trail blazers")) return "POR";
        if (n.contains("utah jazz")) return "UTA";
        if (n.contains("rams")) return "LAR";
        if (n.contains("chiefs")) return "KC";
        if (n.contains("buccaneers")) return "TB";
        if (n.contains("panthers")) return "CAR";
        if (n.contains("cagliari")) return "CAG";
        if (n.contains("dortmund")) return "DOR";
        if (n.contains("leverkusen")) return "LEV";
        if (n.contains("milan")) return "MIL";
        if (n.contains("real madrid")) return "RMA";
        if (n.contains("villarreal")) return "VIL";
        if (n.contains("chelsea")) return "CHE";
        if (n.contains("sabah")) return "SAB";

        String clean = team.replaceAll("[^A-Za-z ]", " ").trim();
        String[] words = clean.split("\\s+");
        if (words.length >= 2) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(3, words.length); i++) {
                if (!words[i].isEmpty()) sb.append(Character.toUpperCase(words[i].charAt(0)));
            }
            if (sb.length() > 0) return sb.toString();
        }
        if (clean.length() >= 3) return clean.substring(0, 3).toUpperCase(Locale.US);
        return clean.isEmpty() ? "?" : clean.toUpperCase(Locale.US);
    }

    private int teamColor(String team) {
        String n = team.toLowerCase(Locale.US);
        if (n.contains("arsenal")) return 0xFFEF0107;
        if (n.contains("manchester city")) return 0xFF6CABDD;
        if (n.contains("tottenham")) return 0xFF132257;
        if (n.contains("fulham")) return 0xFF151515;
        if (n.contains("liverpool")) return 0xFFC8102E;
        if (n.contains("club brugge")) return 0xFF005BAA;
        if (n.contains("barcelona")) return 0xFF004D98;
        if (n.contains("atl")) return 0xFFCB3524;
        if (n.contains("bayern")) return 0xFFDC052D;
        if (n.contains("paderborn")) return 0xFF005CA9;
        if (n.contains("lyon")) return 0xFF1B3A8C;
        if (n.contains("monaco")) return 0xFFE63312;
        if (n.contains("aston villa")) return 0xFF95BFE5;
        if (n.contains("everton")) return 0xFF003399;
        if (n.contains("clippers")) return 0xFF1D428A;
        if (n.contains("timberwolves")) return 0xFF236192;
        if (n.contains("trail blazers")) return 0xFFE03A3E;
        if (n.contains("utah jazz")) return 0xFF6C29A5;
        if (n.contains("rams")) return 0xFF003594;
        if (n.contains("chiefs")) return 0xFFE31837;
        if (n.contains("buccaneers")) return 0xFFD50A0A;
        if (n.contains("panthers")) return 0xFF0085CA;
        if (n.contains("cagliari")) return 0xFFA6192E;
        if (n.contains("dortmund")) return 0xFFFDE100;
        if (n.contains("leverkusen")) return 0xFFE32221;
        if (n.contains("milan")) return 0xFFFB090B;
        if (n.contains("real madrid")) return 0xFFFEBE10;
        if (n.contains("villarreal")) return 0xFFE8D44D;
        if (n.contains("chelsea")) return 0xFF034694;
        if (n.contains("sabah")) return 0xFF005CAB;
        return FALLBACK_CREST[Math.abs(team.hashCode()) % FALLBACK_CREST.length];
    }

    private int textColor(int color) {
        int r = (color >> 16) & 255;
        int g = (color >> 8) & 255;
        int b = color & 255;
        double lum = (.299 * r + .587 * g + .114 * b) / 255.0;
        return lum > .62 ? 0xFF1C1C1E : 0xFFF5F5F7;
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private void open(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception ignored) { }
    }

    private TextView text(String value, float size, int color, int weight) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTypeface(Ui.font(getContext(), weight));
        view.setIncludeFontPadding(false);
        view.setMaxLines(2);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private GradientDrawable rounded(int color, int radiusDp, int stroke, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private static class PlayTri extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        PlayTri(Context c, int color) {
            super(c);
            paint.setColor(color);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override protected void onDraw(Canvas canvas) {
            path.reset();
            path.moveTo(getWidth() * .15f, getHeight() * .1f);
            path.lineTo(getWidth() * .9f, getHeight() * .5f);
            path.lineTo(getWidth() * .15f, getHeight() * .9f);
            path.close();
            canvas.drawPath(path, paint);
        }
    }

    private static class PlayDot extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        PlayDot(Context c, int color) {
            super(c);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x1A0A84FF);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            canvas.drawCircle(w / 2f, h / 2f, w / 2f, paint);
            path.reset();
            path.moveTo(w * .38f, h * .28f);
            path.lineTo(w * .74f, h * .5f);
            path.lineTo(w * .38f, h * .72f);
            path.close();
            canvas.drawPath(path, fill);
        }
    }
}

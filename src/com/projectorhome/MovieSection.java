package com.projectorhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MovieSection extends FrameLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int ACCENT = Ui.ACCENT;
    private static final int STAGE = 0xFF0A0E13;
    private static final float FOCUS_SCALE = 1.02f;
    private static final int FOCUS_DURATION = 120;
    private static final int TOP_INSET = 96;
    private static final int RECENT_TOP_INSET = 132;
    private static final long HERO_INTERVAL = 8000;

    private final ImageView backdropA, backdropB;
    private boolean topLayer;
    private String currentBackdrop = "";
    private final LinearLayout content;
    private View topRow;
    private LinearLayout recentRow;
    private FrameLayout featureSlot;
    private Jellyfin.Movie heroMovie;
    private int heroIndex;
    private boolean heroPaused;
    private boolean active;
    private FocusRingView focusRing;
    private final List<Jellyfin.Movie> heroMovies = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService blurPool = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> backdropCache = new LruCache<String, Bitmap>(6) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    private final Runnable heroRotator = new Runnable() {
        @Override public void run() { rotateHero(); }
    };

    public MovieSection(Context context) {
        super(context);
        setClipChildren(true);

        backdropA = new ImageView(context);
        backdropA.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdropA.setAlpha(0f);
        backdropA.setPivotX(0f);
        backdropA.setPivotY(0f);
        backdropA.setScaleX(7.5f);
        backdropA.setScaleY(7.5f);
        addView(backdropA, new LayoutParams(320, 180, Gravity.TOP | Gravity.START));

        backdropB = new ImageView(context);
        backdropB.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdropB.setAlpha(0f);
        backdropB.setPivotX(0f);
        backdropB.setPivotY(0f);
        backdropB.setScaleX(7.5f);
        backdropB.setScaleY(7.5f);
        addView(backdropB, new LayoutParams(320, 180, Gravity.TOP | Gravity.START));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(40), dp(22), dp(40), dp(34));
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT, Gravity.TOP));

        focusRing = new FocusRingView(context);
        focusRing.setVisibility(View.GONE);
        focusRing.setFocusable(false);
        focusRing.setClickable(false);
        focusRing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(focusRing, match());

        buildAll(Jellyfin.defaultFeed());
        Jellyfin.fetchFeed(this::applyFeed);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.removeCallbacks(heroRotator);
        handler.postDelayed(heroRotator, HERO_INTERVAL);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(heroRotator);
        super.onDetachedFromWindow();
    }

    void setActive(boolean value) {
        if (active == value) return;
        active = value;
        if (!value) hideRing();
    }

    /** Scroll target used by the home scroller to keep chrome and captions visible. */
    int focusScrollTarget(Rect rect) {
        int sectionTop = getTop() + content.getTop();
        int localTop = rect.top - getTop();
        if (topRow != null && localTop >= topRow.getTop() && localTop < topRow.getBottom()) {
            return Math.max(0, sectionTop - dp(TOP_INSET));
        }
        return Math.max(0, rect.top - dp(RECENT_TOP_INSET));
    }

    private static void setPathClip(View v, boolean on) {
        if (v instanceof RoundClipFrame) ((RoundClipFrame) v).setPathClip(on);
    }

    private void showRing(View card, float radiusDp) {
        if (focusRing != null) focusRing.show(card, radiusDp);
    }

    private void hideRing() {
        if (focusRing != null) focusRing.hide();
    }

    private void buildAll(Jellyfin.Feed feed) {
        heroMovies.clear();
        addHeroMovie(feed.hero);
        for (Jellyfin.Movie movie : feed.recent) addHeroMovie(movie);
        if (heroIndex >= heroMovies.size()) heroIndex = 0;
        heroMovie = heroMovies.isEmpty() ? feed.hero : heroMovies.get(heroIndex);

        addSectionHead("Movies", "Jellyfin / Kais / " + feed.total + " movies");
        int consumed = addTop(feed);
        addRecent(feed.recent, consumed);
        setBackdrop(heroMovie.backdropUrl());
    }

    private void addHeroMovie(Jellyfin.Movie movie) {
        if (movie == null) return;
        for (Jellyfin.Movie existing : heroMovies) {
            if (existing.id.equals(movie.id)) return;
        }
        heroMovies.add(movie);
    }

    private void applyFeed(Jellyfin.Feed feed) {
        if (feed == null || feed.hero == null) return;
        if (findFocus() != null) return;
        content.removeAllViews();
        buildAll(feed);
    }

    private void addSectionHead(String title, String sub) {
        LinearLayout head = new LinearLayout(getContext());
        head.setGravity(Gravity.BOTTOM);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView t = text(title, 22f, BONE, 600);
        t.setLetterSpacing(-.03f);
        TextView s = text(sub, 10.5f, MUTED, 400);
        head.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(s);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(12);
        content.addView(head, hlp);
    }

    private void addRowHead(String label, String note) {
        LinearLayout head = new LinearLayout(getContext());
        head.setGravity(Gravity.BOTTOM);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(text(label, 15f, 0xDBEEF4F8, 600),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text(note, 10f, MUTED, 500));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(11);
        content.addView(head, lp);
    }

    /** Feature on the left, a live "Up next" column on the right: same height, shared baseline. */
    private int addTop(Jellyfin.Feed feed) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        topRow = row;

        featureSlot = new FrameLayout(getContext());
        featureSlot.addView(buildFeature(heroMovie), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(498), dp(367));
        flp.rightMargin = dp(23);
        row.addView(featureSlot, flp);

        LinearLayout side = new LinearLayout(getContext());
        side.setOrientation(LinearLayout.VERTICAL);

        TextView upNext = text("Up next", 14f, 0xDBEEF4F8, 600);
        upNext.setGravity(Gravity.CENTER_VERTICAL);
        side.addView(upNext, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));

        int consumed = 0;
        if (feed.resume != null) {
            side.addView(buildContinue(feed.resume, true), sideCardParams(205));
        } else if (!feed.recent.isEmpty()) {
            side.addView(buildContinue(feed.recent.get(0), false), sideCardParams(205));
            consumed = 1;
        } else {
            side.addView(buildEmptyCard("Nothing queued", "New movies will appear here"),
                    sideCardParams(205));
        }

        if (feed.recent.size() > consumed) {
            side.addView(buildMini(feed.recent.get(consumed)), sideCardParams(98));
            consumed++;
        } else {
            side.addView(buildEmptyMini(), sideCardParams(98));
        }

        row.addView(side, new LinearLayout.LayoutParams(dp(359), dp(347)));
        content.addView(row);
        return consumed;
    }

    private LinearLayout.LayoutParams sideCardParams(int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp));
        lp.topMargin = dp(13);
        return lp;
    }

    private View buildFeature(Jellyfin.Movie movie) {
        FrameLayout hero = new FrameLayout(getContext());
        hero.setClipChildren(true);
        hero.setPadding(dp(2), dp(2), dp(2), dp(2));

        FrameLayout artFrame = new RoundClipFrame(getContext(), 10f);
        artFrame.setClipChildren(true);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setColor(STAGE);
        artBg.setCornerRadius(dp(10));
        artFrame.setBackground(artBg);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artFrame.addView(art, match());
        ImageLoader.get().load(movie.backdropUrl(), art, 1280);

        View leftShade = new View(getContext());
        leftShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xD907090D, 0x8C07090D, 0x2607090D, 0x0007090D}));
        artFrame.addView(leftShade, match());

        View bottomShade = new View(getContext());
        bottomShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD907090D, 0x2607090D, 0x0007090D}));
        artFrame.addView(bottomShade, match());
        hero.addView(artFrame, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(27), 0, dp(27), dp(27));
        TextView kicker = text("Recently added / " + (movie.isEpisode ? "Series" : "Film"),
                10.5f, 0xC7EEF4F8, 600);
        TextView title = text(movie.heading(), 42f, BONE, 600);
        title.setMaxLines(2);
        title.setIncludeFontPadding(false);
        title.setLineSpacing(0f, .95f);
        title.setEllipsize(TextUtils.TruncateAt.END);
        TextView meta = text(movie.meta(), 10.5f, MUTED, 400);
        copy.addView(kicker);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(5);
        copy.addView(title, tlp);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(6);
        copy.addView(meta, mlp);

        LinearLayout pill = new LinearLayout(getContext());
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(ACCENT);
        pillBg.setCornerRadius(dp(99));
        pill.setBackground(pillBg);
        pill.setPadding(dp(13), dp(8), dp(13), dp(8));
        PlayTri tri = new PlayTri(getContext());
        pill.addView(tri, new LinearLayout.LayoutParams(dp(7), dp(7)));
        TextView play = text("Play in Wholphin", 10.5f, 0xFF07130B, 600);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.leftMargin = dp(5);
        pill.addView(play, ptlp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(13);
        copy.addView(pill, plp);

        hero.addView(copy, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        FrameLayout posterFrame = new RoundClipFrame(getContext(), 5f);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(STAGE);
        pbg.setCornerRadius(dp(5));
        posterFrame.setBackground(pbg);
        posterFrame.setPadding(dp(5), dp(5), dp(5), dp(5));
        ImageView poster = new ImageView(getContext());
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        posterFrame.addView(poster, match());
        ImageLoader.get().load(movie.primaryUrl(250), poster, 250);
        FrameLayout.LayoutParams pflp = new FrameLayout.LayoutParams(dp(72), dp(108),
                Gravity.END | Gravity.TOP);
        pflp.topMargin = dp(23);
        pflp.rightMargin = dp(23);
        hero.addView(posterFrame, pflp);

        FrameLayout wrap = new FrameLayout(getContext());
        wrap.setFocusable(true);
        wrap.setClipChildren(false);
        wrap.setPadding(0, 0, 0, dp(20));
        wrap.addView(hero, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(347), Gravity.TOP));

        wrap.setOnClickListener(v -> play(movie));
        wrap.setOnFocusChangeListener((v, has) -> {
            heroPaused = has;
            if (has) {
                showRing(hero, 12f);
                setBackdrop(movie.backdropUrl());
            } else {
                hideRing();
            }
            setPathClip(artFrame, has);
            setPathClip(posterFrame, has);
            hero.animate().scaleX(has ? FOCUS_SCALE : 1f).scaleY(has ? FOCUS_SCALE : 1f)
                    .setDuration(FOCUS_DURATION).start();
        });
        return wrap;
    }

    private void rotateHero() {
        if (active && !heroPaused && featureSlot != null && heroMovies.size() > 1) {
            heroIndex = (heroIndex + 1) % heroMovies.size();
            heroMovie = heroMovies.get(heroIndex);

            View next = buildFeature(heroMovie);
            next.setAlpha(0f);
            featureSlot.addView(next, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            next.animate().alpha(1f).setDuration(350).start();

            if (featureSlot.getChildCount() > 1) {
                View old = featureSlot.getChildAt(0);
                old.setFocusable(false);
                old.animate().alpha(0f).setDuration(350).withEndAction(() -> {
                    if (featureSlot != null) featureSlot.removeView(old);
                }).start();
            }
            setBackdrop(heroMovie.backdropUrl());
        }
        handler.postDelayed(heroRotator, HERO_INTERVAL);
    }

    private View buildContinue(Jellyfin.Movie movie, boolean resume) {
        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClipChildren(true);
        card.setPadding(dp(2), dp(2), dp(2), dp(2));

        FrameLayout artFrame = new RoundClipFrame(getContext(), 8f);
        artFrame.setClipChildren(true);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setColor(STAGE);
        artBg.setCornerRadius(dp(8));
        artFrame.setBackground(artBg);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artFrame.addView(art, match());
        ImageLoader.get().load(movie.isEpisode ? movie.primaryUrl(650) : movie.backdropUrl(),
                art, 650);

        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD907090D, 0x3307090D, 0x0007090D}));
        artFrame.addView(shade, match());
        card.addView(artFrame, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(13), 0, dp(13), dp(14));
        TextView title = text(movie.title, 16f, BONE, 600);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        TextView meta = text(resume ? continueMeta(movie) : movie.meta(),
                10f, 0xB3EEF4F8, 400);
        copy.addView(title);
        copy.addView(meta);
        card.addView(copy, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        if (resume) {
            ProgressLine bar = new ProgressLine(getContext(), movie.progress());
            card.addView(bar, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(3f), Gravity.BOTTOM));
        }

        card.setOnClickListener(v -> play(movie));
        card.setOnFocusChangeListener((v, has) -> {
            if (has) {
                showRing(v, 10f);
                setBackdrop(movie.backdropUrl());
            } else {
                hideRing();
            }
            setPathClip(artFrame, has);
            v.animate().scaleX(has ? FOCUS_SCALE : 1f).scaleY(has ? FOCUS_SCALE : 1f)
                    .setDuration(FOCUS_DURATION).start();
        });
        return card;
    }

    private String continueMeta(Jellyfin.Movie movie) {
        String pct = Math.round(movie.progress() * 100) + "% watched";
        if (movie.isEpisode) {
            StringBuilder sb = new StringBuilder();
            if (!movie.series.isEmpty()) sb.append(movie.series);
            if (movie.season > 0 && movie.episode > 0) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append("S").append(movie.season).append("E").append(movie.episode);
            }
            if (sb.length() > 0) sb.append(" / ");
            return sb.append(pct).toString();
        }
        return (movie.year > 0 ? movie.year + " / " : "") + pct;
    }

    private View buildEmptyCard(String title, String body) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.BOTTOM);
        card.setPadding(dp(13), dp(13), dp(13), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(STAGE);
        bg.setCornerRadius(dp(10));
        card.setBackground(bg);
        card.addView(text(title, 15f, BONE, 600));
        TextView sub = text(body, 10f, MUTED, 400);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        card.addView(sub, slp);
        return card;
    }

    private View buildEmptyMini() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x08FFFFFF);
        bg.setCornerRadius(dp(8));
        bg.setStroke(1, 0x14EEF4F8);
        row.setBackground(bg);
        row.addView(text("No recent additions", 11f, MUTED, 500));
        return row;
    }

    private View buildMini(Jellyfin.Movie movie) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        final GradientDrawable bg = new GradientDrawable();
        bg.setColor(STAGE);
        bg.setCornerRadius(dp(8));
        row.setBackground(bg);
        row.setPadding(dp(2), dp(2), dp(2), dp(2));

        FrameLayout thumb = new RoundClipFrame(getContext(), 4f);
        GradientDrawable tbg = new GradientDrawable();
        tbg.setColor(STAGE);
        tbg.setCornerRadius(dp(4));
        thumb.setBackground(tbg);
        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(art, match());
        ImageLoader.get().load(movie.primaryUrl(250), art, 250);
        row.addView(thumb, new LinearLayout.LayoutParams(dp(65),
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(12), 0, dp(12), 0);
        TextView title = text(movie.title, 13f, BONE, 600);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        TextView year = text(movie.year > 0 ? String.valueOf(movie.year) : "", 10f, MUTED, 500);
        year.setMaxLines(1);
        copy.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ylp.topMargin = dp(3);
        copy.addView(year, ylp);
        row.addView(copy, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(v -> play(movie));
        row.setOnFocusChangeListener((v, has) -> {
            if (has) {
                showRing(v, 8f);
                setBackdrop(movie.backdropUrl());
            } else {
                hideRing();
            }
            setPathClip(thumb, has);
            v.animate().scaleX(has ? FOCUS_SCALE : 1f).scaleY(has ? FOCUS_SCALE : 1f)
                    .setDuration(FOCUS_DURATION).start();
        });
        return row;
    }

    private void addRecent(List<Jellyfin.Movie> movies, int start) {
        int available = Math.max(0, movies.size() - start);
        addRowHead("Recently added", available > 0 ? "New on Jellyfin" : "");
        if (available == 0) {
            TextView empty = text("You're all caught up.", 12f, MUTED, 400);
            empty.setPadding(0, dp(4), 0, dp(24));
            content.addView(empty);
            return;
        }
        int count = Math.min(4, available);

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        recentRow = row;

        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = dp(17);
            if (i < count) {
                row.addView(buildRecentCard(movies.get(start + i)), lp);
            } else {
                row.addView(new View(getContext()), lp);
            }
        }
        content.addView(row);
    }

    /** The caption is part of the focusable card so scrolling reveals it with the poster. */
    private View buildRecentCard(Jellyfin.Movie movie) {
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setFocusable(true);
        col.setClipChildren(false);
        col.setPadding(0, 0, 0, dp(10));

        FrameLayout poster = new FrameLayout(getContext());
        poster.setClipChildren(true);
        poster.setPadding(dp(2), dp(2), dp(2), dp(2));

        FrameLayout artFrame = new RoundClipFrame(getContext(), 7f);
        artFrame.setClipChildren(true);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setColor(STAGE);
        artBg.setCornerRadius(dp(7));
        artFrame.setBackground(artBg);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artFrame.addView(art, match());
        ImageLoader.get().load(movie.primaryUrl(450), art, 450);
        poster.addView(artFrame, match());
        col.addView(poster, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(310)));

        TextView title = text(movie.title, 15f, BONE, 600);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(10);
        col.addView(title, tlp);
        TextView year = text(movie.year > 0 ? String.valueOf(movie.year) : "", 10f, MUTED, 500);
        year.setMaxLines(1);
        LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ylp.topMargin = dp(3);
        col.addView(year, ylp);

        col.setOnClickListener(v -> play(movie));
        col.setOnFocusChangeListener((v, has) -> {
            if (has) {
                showRing(poster, 9f);
                setBackdrop(movie.backdropUrl());
            } else {
                hideRing();
            }
            setPathClip(artFrame, has);
            poster.animate().scaleX(has ? FOCUS_SCALE : 1f).scaleY(has ? FOCUS_SCALE : 1f)
                    .setDuration(FOCUS_DURATION).start();
            if (recentRow != null) {
                for (int i = 0; i < recentRow.getChildCount(); i++) {
                    View sibling = recentRow.getChildAt(i);
                    if (!sibling.isFocusable()) continue;
                    float target = !has || sibling == v ? 1f : .5f;
                    sibling.animate().alpha(target).setDuration(FOCUS_DURATION).start();
                }
            }
        });
        return col;
    }

    public void setBackdrop(String url) {
        if (url == null || url.isEmpty() || url.equals(currentBackdrop)) return;
        currentBackdrop = url;
        ImageLoader.get().loadBitmap(url, 480, bmp -> {
            if (bmp == null || !url.equals(currentBackdrop)) return;
            Bitmap blurred = backdropCache.get(url);
            if (blurred != null) {
                showBackdrop(blurred);
                return;
            }
            blurPool.execute(() -> {
                Bitmap result = blur(bmp);
                handler.post(() -> {
                    if (!url.equals(currentBackdrop)) return;
                    backdropCache.put(url, result);
                    showBackdrop(result);
                });
            });
        });
    }

    private void showBackdrop(Bitmap blurred) {
        ImageView in = topLayer ? backdropB : backdropA;
        ImageView out = topLayer ? backdropA : backdropB;
        in.setImageBitmap(blurred);
        in.setAlpha(1f);
        out.setAlpha(0f);
        topLayer = !topLayer;
    }

    private static Bitmap blur(Bitmap src) {
        int w = 320;
        int h = Math.max(1, Math.round(w * src.getHeight() / (float) src.getWidth()));
        Bitmap scaled = Bitmap.createScaledBitmap(src, w, h, true);
        int[] pixels = new int[w * h];
        scaled.getPixels(pixels, 0, w, 0, 0, w, h);
        if (scaled != src) scaled.recycle();
        int[] tmp = new int[pixels.length];
        for (int pass = 0; pass < 2; pass++) {
            blurH(pixels, tmp, w, h, 4);
            blurV(tmp, pixels, w, h, 4);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pixels, 0, w, 0, 0, w, h);
        Paint scrim = new Paint();
        scrim.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xCC07090D, 0xB307090D, 0xF207090D},
                new float[]{0f, .5f, 1f}, Shader.TileMode.CLAMP));
        new Canvas(out).drawRect(0, 0, w, h, scrim);
        return out;
    }

    private static void blurH(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[row + Math.max(0, Math.min(w - 1, i))];
                a += c >>> 24;
                rr += (c >> 16) & 255;
                gg += (c >> 8) & 255;
                bb += c & 255;
            }
            for (int x = 0; x < w; x++) {
                out[row + x] = ((a / div) << 24) | ((rr / div) << 16)
                        | ((gg / div) << 8) | (bb / div);
                int add = in[row + Math.min(w - 1, x + r + 1)];
                int rem = in[row + Math.max(0, x - r)];
                a += (add >>> 24) - (rem >>> 24);
                rr += ((add >> 16) & 255) - ((rem >> 16) & 255);
                gg += ((add >> 8) & 255) - ((rem >> 8) & 255);
                bb += (add & 255) - (rem & 255);
            }
        }
    }

    private static void blurV(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[Math.max(0, Math.min(h - 1, i)) * w + x];
                a += c >>> 24;
                rr += (c >> 16) & 255;
                gg += (c >> 8) & 255;
                bb += c & 255;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = ((a / div) << 24) | ((rr / div) << 16)
                        | ((gg / div) << 8) | (bb / div);
                int add = in[Math.min(h - 1, y + r + 1) * w + x];
                int rem = in[Math.max(0, y - r) * w + x];
                a += (add >>> 24) - (rem >>> 24);
                rr += ((add >> 16) & 255) - ((rem >> 16) & 255);
                gg += ((add >> 8) & 255) - ((rem >> 8) & 255);
                bb += (add & 255) - (rem & 255);
            }
        }
    }

    private void play(Jellyfin.Movie movie) {
        try {
            getContext().startActivity(movie.playIntent());
        } catch (Exception ignored) { }
    }

    private TextView text(String s, float size, int color, int weight) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        t.setTypeface(Ui.font(getContext(), weight));
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    /** Drawn above the whole section so the focus ring can sit on the scaled card edge
     *  without being clipped by the card's parents. */
    private class FocusRingView extends View {
        private final RectF bounds = new RectF();
        private FocusBg ring;
        private ValueAnimator anim;
        private float centerX, centerY, cardWidth, cardHeight;
        private float scale = 1f;

        FocusRingView(Context c) {
            super(c);
            setWillNotDraw(false);
        }

        void show(View card, float radiusDp) {
            int[] cardLoc = new int[2];
            card.getLocationInWindow(cardLoc);
            int[] selfLoc = new int[2];
            getLocationInWindow(selfLoc);
            centerX = cardLoc[0] - selfLoc[0] + card.getWidth() / 2f;
            centerY = cardLoc[1] - selfLoc[1] + card.getHeight() / 2f;
            cardWidth = card.getWidth();
            cardHeight = card.getHeight();
            ring = new FocusBg(ACCENT, getResources().getDisplayMetrics().density,
                    radiusDp, false, true);
            ring.setFocused(true);
            if (anim != null) anim.cancel();
            scale = 1f;
            anim = ValueAnimator.ofFloat(1f, FOCUS_SCALE);
            anim.setDuration(FOCUS_DURATION);
            anim.addUpdateListener(a -> {
                scale = (Float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
            setVisibility(VISIBLE);
        }

        void hide() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
            setVisibility(GONE);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (ring == null) return;
            float halfW = cardWidth * scale / 2f;
            float halfH = cardHeight * scale / 2f;
            bounds.set(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH);
            ring.setBounds(Math.round(bounds.left), Math.round(bounds.top),
                    Math.round(bounds.right), Math.round(bounds.bottom));
            ring.draw(canvas);
        }
    }

    /** Clips its children to a rounded rect in its own canvas, so the corners stay
     *  rounded while the parent card is scaled for focus. */
    private static class RoundClipFrame extends FrameLayout {
        private final float radius;
        private final Path clip = new Path();
        private boolean pathClip;

        RoundClipFrame(Context c, float radiusDp) {
            super(c);
            radius = radiusDp * c.getResources().getDisplayMetrics().density;
            setClipToOutline(true);
        }

        /** Path clipping is correct under the focus scale but costly per frame; only the
         *  focused card needs it. Unfocused cards use the cheap outline clip. */
        void setPathClip(boolean on) {
            if (pathClip == on) return;
            pathClip = on;
            setClipToOutline(!on);
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (!pathClip) {
                super.dispatchDraw(canvas);
                return;
            }
            if (getWidth() <= 0 || getHeight() <= 0) return;
            clip.reset();
            clip.addRoundRect(0, 0, getWidth(), getHeight(), radius, radius,
                    Path.Direction.CW);
            final int save = canvas.save();
            canvas.clipPath(clip);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }
    }

    private static class PlayTri extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        PlayTri(Context c) {
            super(c);
            paint.setColor(0xFF07130B);
        }
        @Override protected void onDraw(Canvas canvas) {
            Path p = new Path();
            p.moveTo(getWidth() * .15f, getHeight() * .1f);
            p.lineTo(getWidth() * .9f, getHeight() * .5f);
            p.lineTo(getWidth() * .15f, getHeight() * .9f);
            p.close();
            canvas.drawPath(p, paint);
        }
    }

    private static class ProgressLine extends View {
        private final float progress;
        private final Paint track = new Paint();
        private final Paint fill = new Paint();

        ProgressLine(Context c, float progress) {
            super(c);
            this.progress = progress;
            track.setColor(0x33EEF4F8);
            fill.setColor(ACCENT);
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), track);
            canvas.drawRect(0, 0, getWidth() * progress, getHeight(), fill);
        }
    }
}

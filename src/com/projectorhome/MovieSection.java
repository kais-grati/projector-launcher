package com.projectorhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class MovieSection extends FrameLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int ACCENT = Ui.ACCENT;
    private static final int STAGE = 0xFF0A0E13;

    private final ImageView backdropA, backdropB;
    private boolean topLayer;
    private String currentBackdrop = "";
    private final LinearLayout content;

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

        View scrim = new View(context);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC07090D, 0xB307090D, 0xF207090D}));
        addView(scrim, match());

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(40), dp(22), dp(40), dp(34));
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT, Gravity.TOP));

        buildAll(Jellyfin.defaultFeed());
        Jellyfin.fetchFeed(this::applyFeed);
    }

    private void buildAll(Jellyfin.Feed feed) {
        addSectionHead("Movies", "Jellyfin / Kais / " + feed.total + " movies");
        addTop(feed);
        addRecent(feed.recent);
        setBackdrop(feed.hero.backdropUrl());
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
        TextView t = text(title, 20.2f, BONE, 600);
        t.setLetterSpacing(-.03f);
        TextView s = text(sub, 9.5f, MUTED, 400);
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
        head.addView(text(label, 14f, 0xDBEEF4F8, 600),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text(note, 9f, MUTED, 500));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(11);
        content.addView(head, lp);
    }

    /** Feature on the left, a live "Up next" column on the right: same height, shared baseline. */
    private void addTop(Jellyfin.Feed feed) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);

        View feature = buildFeature(feed.hero);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(498), dp(367));
        flp.rightMargin = dp(23);
        row.addView(feature, flp);

        LinearLayout side = new LinearLayout(getContext());
        side.setOrientation(LinearLayout.VERTICAL);

        TextView upNext = text("Up next", 13.5f, 0xDBEEF4F8, 600);
        upNext.setGravity(Gravity.CENTER_VERTICAL);
        side.addView(upNext, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));

        if (feed.resume != null) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(205));
            clp.topMargin = dp(13);
            side.addView(buildContinue(feed.resume), clp);
        }
        if (!feed.recent.isEmpty()) {
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(98));
            mlp.topMargin = dp(13);
            side.addView(buildMini(feed.recent.get(0)), mlp);
        }

        row.addView(side, new LinearLayout.LayoutParams(dp(359), dp(347)));
        content.addView(row);
    }

    private View buildFeature(Jellyfin.Movie movie) {
        FrameLayout hero = new FrameLayout(getContext());
        hero.setClipChildren(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                11.5f, false);
        hero.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(STAGE);
        bg.setCornerRadius(dp(12));
        hero.setBackground(bg);
        hero.setClipToOutline(true);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(art, match());
        ImageLoader.get().load(movie.backdropUrl(), art, 1280);

        View leftShade = new View(getContext());
        leftShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xD907090D, 0x8C07090D, 0x2607090D, 0x0007090D}));
        hero.addView(leftShade, match());

        View bottomShade = new View(getContext());
        bottomShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD907090D, 0x2607090D, 0x0007090D}));
        hero.addView(bottomShade, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(27), 0, dp(27), dp(27));
        TextView kicker = text("Recently added / " + (movie.isEpisode ? "Series" : "Film"),
                9.5f, 0xC7EEF4F8, 600);
        TextView title = serifText(movie.heading(), 44f, BONE);
        title.setMaxLines(2);
        title.setIncludeFontPadding(false);
        title.setLineSpacing(0f, .95f);
        TextView meta = text(movie.meta(), 10f, MUTED, 400);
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
        TextView play = text("Play in Wholphin", 10f, 0xFF07130B, 600);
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

        FrameLayout posterFrame = new FrameLayout(getContext());
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(STAGE);
        pbg.setCornerRadius(dp(5));
        posterFrame.setBackground(pbg);
        posterFrame.setClipToOutline(true);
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
            ring.setFocused(has);
            if (has) setBackdrop(movie.backdropUrl());
            hero.animate().scaleX(has ? 1.005f : 1f).scaleY(has ? 1.005f : 1f)
                    .setDuration(130).start();
        });
        return wrap;
    }

    private View buildContinue(Jellyfin.Movie movie) {
        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClipChildren(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                10f, false);
        card.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(STAGE);
        bg.setCornerRadius(dp(10));
        card.setBackground(bg);
        card.setClipToOutline(true);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(art, match());
        ImageLoader.get().load(movie.isEpisode ? movie.primaryUrl(650) : movie.backdropUrl(),
                art, 650);

        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD907090D, 0x3307090D, 0x0007090D}));
        card.addView(shade, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(13), 0, dp(13), dp(14));
        TextView title = text(movie.title, 15f, BONE, 600);
        title.setMaxLines(2);
        TextView meta = text(continueMeta(movie), 9f, 0xB3EEF4F8, 400);
        copy.addView(title);
        copy.addView(meta);
        card.addView(copy, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        ProgressLine bar = new ProgressLine(getContext(), movie.progress());
        card.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2.5f), Gravity.BOTTOM));

        card.setOnClickListener(v -> play(movie));
        card.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            if (has) setBackdrop(movie.backdropUrl());
            v.animate().scaleX(has ? 1.015f : 1f).scaleY(has ? 1.015f : 1f)
                    .setDuration(120).start();
        });
        return card;
    }

    private String continueMeta(Jellyfin.Movie movie) {
        String pct = Math.round(movie.progress() * 100) + "% watched";
        if (movie.isEpisode) {
            return movie.series + " / S" + movie.season + "E" + movie.episode + " / " + pct;
        }
        return (movie.year > 0 ? movie.year + " / " : "") + pct;
    }

    private View buildMini(Jellyfin.Movie movie) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                8f, false);
        row.setForeground(ring);

        FrameLayout thumb = new FrameLayout(getContext());
        GradientDrawable tbg = new GradientDrawable();
        tbg.setColor(STAGE);
        tbg.setCornerRadius(dp(4));
        thumb.setBackground(tbg);
        thumb.setClipToOutline(true);
        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(art, match());
        ImageLoader.get().load(movie.primaryUrl(250), art, 250);
        row.addView(thumb, new LinearLayout.LayoutParams(dp(65), dp(98)));

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(12), 0, dp(10), 0);
        TextView title = text(movie.title, 12.5f, BONE, 600);
        title.setMaxLines(2);
        TextView year = text(String.valueOf(movie.year), 8.5f, MUTED, 500);
        year.setMaxLines(1);
        copy.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ylp.topMargin = dp(3);
        copy.addView(year, ylp);
        row.addView(copy, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(v -> play(movie));
        row.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            if (has) setBackdrop(movie.backdropUrl());
            v.animate().scaleX(has ? 1.02f : 1f).scaleY(has ? 1.02f : 1f)
                    .setDuration(120).start();
        });
        return row;
    }

    private void addRecent(List<Jellyfin.Movie> movies) {
        addRowHead("Recently added", "Jellyfin / Kais");
        if (movies.isEmpty()) return;
        int count = Math.min(4, movies.size());

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);

        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.rightMargin = dp(17);
            if (i < count) {
                row.addView(buildRecentCard(movies.get(i)), lp);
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
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                7f, false);
        poster.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(STAGE);
        bg.setCornerRadius(dp(7));
        poster.setBackground(bg);
        poster.setClipToOutline(true);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        poster.addView(art, match());
        ImageLoader.get().load(movie.primaryUrl(450), art, 450);
        col.addView(poster, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(310)));

        TextView title = text(movie.title, 14f, BONE, 600);
        title.setMaxLines(2);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(10);
        col.addView(title, tlp);
        TextView year = text(String.valueOf(movie.year), 9f, MUTED, 500);
        year.setMaxLines(1);
        LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ylp.topMargin = dp(3);
        col.addView(year, ylp);

        col.setOnClickListener(v -> play(movie));
        col.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            if (has) setBackdrop(movie.backdropUrl());
            poster.animate().scaleX(has ? 1.03f : 1f).scaleY(has ? 1.03f : 1f)
                    .setDuration(120).start();
        });
        return col;
    }

    public void setBackdrop(String url) {
        if (url == null || url.isEmpty() || url.equals(currentBackdrop)) return;
        currentBackdrop = url;
        final ImageView in = topLayer ? backdropA : backdropB;
        final ImageView out = topLayer ? backdropB : backdropA;
        ImageLoader.get().loadBitmap(url, 480, bmp -> {
            if (bmp == null || !url.equals(currentBackdrop)) return;
            in.setImageBitmap(blur(bmp));
            in.animate().alpha(1f).setDuration(500).start();
            out.animate().alpha(0f).setDuration(500).start();
            topLayer = !topLayer;
        });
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
        return t;
    }

    private TextView serifText(String s, float size, int color) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        t.setTypeface(Ui.serif(getContext()));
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

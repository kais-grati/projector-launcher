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
        addHero(feed.hero);
        if (feed.resume != null) addContinue(feed.resume);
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
        TextView s = text(sub, 7.7f, MUTED, 400);
        head.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(s);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(9);
        content.addView(head, hlp);
    }

    private void addRowHead(String label, String note) {
        LinearLayout head = new LinearLayout(getContext());
        head.setGravity(Gravity.BOTTOM);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(text(label, 8.8f, 0xCCEEF4F8, 600),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text(note, 5.8f, MUTED, 500));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(7);
        content.addView(head, lp);
    }

    private void addHero(Jellyfin.Movie movie) {
        FrameLayout hero = new FrameLayout(getContext());
        hero.setFocusable(true);
        hero.setClipChildren(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                11.5f, false);
        hero.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0E13);
        bg.setCornerRadius(dp(12));
        hero.setBackground(bg);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(art, match());
        ImageLoader.get().load(movie.backdropUrl(), art, 1280);

        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF207090D, 0xCC07090D, 0x5507090D, 0x2207090D}));
        hero.addView(shade, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(22), dp(18), dp(22), dp(18));
        copy.setGravity(Gravity.CENTER_VERTICAL);
        TextView kicker = text("Recently added / " + (movie.isEpisode ? "Series" : "Film"),
                7.2f, 0xB8EEF4F8, 600);
        TextView title = text(movie.heading(), 29.5f, BONE, 600);
        title.setLetterSpacing(-.035f);
        TextView meta = text(movie.meta(), 8.2f, MUTED, 400);
        copy.addView(kicker);
        copy.addView(title);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(3);
        copy.addView(meta, mlp);

        LinearLayout pill = new LinearLayout(getContext());
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(ACCENT);
        pillBg.setCornerRadius(dp(99));
        pill.setBackground(pillBg);
        pill.setPadding(dp(9), dp(5), dp(9), dp(5));
        PlayTri tri = new PlayTri(getContext());
        pill.addView(tri, new LinearLayout.LayoutParams(dp(6.5f), dp(6.5f)));
        TextView play = text("Play in Wholphin", 7.2f, 0xFF07130B, 600);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(4);
        pill.addView(play, tlp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(9);
        copy.addView(pill, plp);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(430),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        hero.addView(copy, clp);

        FrameLayout frame = new FrameLayout(getContext());
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF0A0E13);
        pbg.setCornerRadius(dp(6));
        frame.setBackground(pbg);
        frame.setPadding(dp(9.5f), dp(9.5f), dp(9.5f), dp(9.5f));
        ImageView poster = new ImageView(getContext());
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(poster, match());
        ImageLoader.get().load(movie.primaryUrl(500), poster, 500);
        FrameLayout.LayoutParams plp2 = new FrameLayout.LayoutParams(dp(121), dp(146),
                Gravity.END | Gravity.CENTER_VERTICAL);
        plp2.rightMargin = dp(19);
        hero.addView(frame, plp2);

        hero.setOnClickListener(v -> play(movie));
        hero.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            v.animate().scaleX(has ? 1.005f : 1f).scaleY(has ? 1.005f : 1f)
                    .setDuration(130).start();
        });
        addViewWithMargin(hero, dp(163));
    }

    private void addContinue(Jellyfin.Movie movie) {
        String note = movie.isEpisode
                ? movie.series + " / S" + movie.season + "E" + movie.episode
                : (movie.year > 0 ? String.valueOf(movie.year) : "Film");
        addRowHead("Continue watching", note);

        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClipChildren(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                8f, false);
        card.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0E13);
        bg.setCornerRadius(dp(8));
        card.setBackground(bg);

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
        copy.setPadding(dp(12), dp(10), dp(10), dp(12));
        copy.setGravity(Gravity.BOTTOM);
        TextView title = text(movie.title, 9.6f, BONE, 600);
        TextView meta = text(note + " / " + Math.round(movie.progress() * 100) + "% watched",
                5.8f, 0xA6EEF4F8, 400);
        copy.addView(title);
        copy.addView(meta);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        card.addView(copy, clp);

        View track = new View(getContext());
        track.setBackgroundColor(0x33EEF4F8);
        FrameLayout.LayoutParams trlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1.5f), Gravity.BOTTOM);
        card.addView(track, trlp);
        View fill = new View(getContext());
        fill.setBackgroundColor(ACCENT);
        int pw = (int) (dp(250) * movie.progress());
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(pw, dp(1.5f), Gravity.BOTTOM);
        card.addView(fill, flp);

        card.setOnClickListener(v -> play(movie));
        card.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            setBackdrop(movie.backdropUrl());
            v.animate().scaleX(has ? 1.02f : 1f).scaleY(has ? 1.02f : 1f).setDuration(120).start();
        });
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(dp(250), dp(141));
        content.addView(card, clp2);
    }

    private void addRecent(List<Jellyfin.Movie> movies) {
        addRowHead("Recently added", "Jellyfin / Kais");

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        int count = movies.size();
        for (int i = 0; i < count; i++) {
            View card = buildPoster(movies.get(i));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i < count - 1) lp.rightMargin = dp(10.5f);
            row.addView(card, lp);
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(207));
        content.addView(row, rlp);
    }

    private View buildPoster(Jellyfin.Movie movie) {
        FrameLayout card = new FrameLayout(getContext());
        card.setFocusable(true);
        card.setClipChildren(true);
        FocusBg ring = new FocusBg(0, getResources().getDisplayMetrics().density,
                6f, false);
        card.setForeground(ring);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A0E13);
        bg.setCornerRadius(dp(6));
        card.setBackground(bg);

        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(art, match());
        ImageLoader.get().load(movie.primaryUrl(450), art, 450);

        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xD907090D, 0x2207090D, 0x0007090D}));
        card.addView(shade, match());

        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(8), dp(6), dp(8), dp(8));
        copy.setGravity(Gravity.BOTTOM);
        TextView title = serifText(movie.title, 9.4f, BONE);
        title.setMaxLines(2);
        TextView year = text(String.valueOf(movie.year), 5.4f, 0x8CEEF4F8, 500);
        copy.addView(title);
        copy.addView(year);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        card.addView(copy, clp);

        card.setOnClickListener(v -> play(movie));
        card.setOnFocusChangeListener((v, has) -> {
            ring.setFocused(has);
            setBackdrop(movie.backdropUrl());
            v.animate().scaleX(has ? 1.035f : 1f).scaleY(has ? 1.035f : 1f)
                    .setDuration(120).start();
        });
        return card;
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

    private void addViewWithMargin(View v, int heightPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        content.addView(v, lp);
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
}

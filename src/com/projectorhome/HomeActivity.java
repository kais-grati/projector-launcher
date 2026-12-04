package com.projectorhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HomeActivity extends Activity {
    private static final int BG = Ui.BG;
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int ACCENT = Ui.ACCENT;

    private static final String[][] CURATED = {
            {"com.github.damontecres.wholphin", "Jellyfin player", "#FF2E6FA8", "#FF2E5F8A"},
            {"com.google.android.youtube.tv", "Videos", "#FFFF0033", "#FFFF0033"},
            {"com.spotify.tv.android", "Music", "#FF1DB954", "#FF1DB954"},
            {"tv.twitch.android.app", "Live streams", "#FF9146FF", "#FF9146FF"},
            {"com.amazon.amazonvideo.livingroom", "Films & TV", "#FF00A8E1", "#FF00A8E1"}
    };

    private FrameLayout root;
    private FrameLayout appWallContainer;
    private LinearLayout allAppsPanel;
    private GridLayout allAppsGrid;
    private View allAppsTile;
    private TextView allAppsName, allAppsRole;
    private boolean allAppsOpen;
    private ValueAnimator allAppsAnim;
    private PerfWidget perfWidget;
    private TextView clock, date;
    private HomeScrollView scrollView;
    private LinearLayout scrollContent;
    private MovieSection movieSection;
    private SportsCarousel sportsCarousel;
    private View lastAppFocus;
    private int activeRail = -1;
    private LinearLayout rail;
    private AmbientView ambient;
    private final List<View> railRows = new ArrayList<>();
    private final List<View> railDots = new ArrayList<>();
    private final List<View> sections = new ArrayList<>();
    private final List<AppEntry> apps = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View topBar;
    private float density;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
            date.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now));
            handler.postDelayed(this, 30000);
        }
    };

    private final Runnable perfTick = new Runnable() {
        @Override public void run() {
            if (perfWidget != null) perfWidget.refresh();
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setContentView(buildUi());
        loadApps();
        handler.post(tick);
        startReveal();
    }

    private View buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        ambient = new AmbientView(this);
        root.addView(ambient, match());

        scrollView = new HomeScrollView(this);
        scrollView.setFillViewport(false);
        scrollView.setClipToPadding(false);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(scrollView, match());

        scrollContent = new LinearLayout(this);
        scrollContent.setOrientation(LinearLayout.VERTICAL);
        scrollContent.setPadding(0, dp(80), 0, dp(50));
        scrollView.addView(scrollContent);

        appWallContainer = new FrameLayout(this);
        scrollContent.addView(appWallContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sections.add(appWallContainer);

        movieSection = new MovieSection(this);
        scrollContent.addView(movieSection, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sections.add(movieSection);

        sportsCarousel = new SportsCarousel(this, ambient::glow);
        scrollContent.addView(sportsCarousel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sections.add(sportsCarousel);

        View topFade = new View(this);
        topFade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xEB070A0E, 0x59070A0E, 0x00070A0E}));
        root.addView(topFade, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(106), Gravity.TOP));

        View topScrim = new View(this);
        topScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF070A0E, 0xFF070A0E, 0x00070A0E}));
        root.addView(topScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(90), Gravity.TOP));

        topBar = buildTopBar();
        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110)));

        buildRail();
        setActiveRail(0);

        scrollView.setOnScrollChangeListener((v, sx, sy, osx, osy) -> updateRail());
        scrollView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateRail());
        root.getViewTreeObserver().addOnGlobalFocusChangeListener(
                (oldFocus, newFocus) -> updateRailFor(newFocus));
        return root;
    }

    private View buildTopBar() {
        FrameLayout top = new FrameLayout(this);
        LensView lens = new LensView(this);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(26), dp(26),
                Gravity.START | Gravity.TOP);
        llp.leftMargin = dp(40);
        llp.topMargin = dp(31);
        top.addView(lens, llp);

        LinearLayout timeBlock = new LinearLayout(this);
        timeBlock.setOrientation(LinearLayout.VERTICAL);
        timeBlock.setGravity(Gravity.END);
        clock = new TextView(this);
        clock.setTextColor(BONE);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        clock.setTypeface(Ui.font(this, 500));
        clock.setLetterSpacing(.01f);
        clock.setGravity(Gravity.END);
        clock.setIncludeFontPadding(false);
        date = new TextView(this);
        date.setTextColor(MUTED);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.9f);
        date.setTypeface(Ui.font(this, 500));
        date.setLetterSpacing(.01f);
        date.setGravity(Gravity.END);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(3);
        date.setLayoutParams(dlp);
        timeBlock.addView(clock, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        timeBlock.addView(date);
        FrameLayout.LayoutParams tblp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.TOP);
        tblp.rightMargin = dp(96);
        tblp.topMargin = dp(30);
        top.addView(timeBlock, tblp);

        GlyphView gear = new GlyphView(this);
        gear.setFocusable(true);
        gear.setBackground(rounded(0x14FFFFFF, 9, 0x1AFFFFFF, 1));
        gear.setOnClickListener(v -> openSettings());
        gear.setOnFocusChangeListener((v, has) -> {
            v.setBackground(rounded(0x1FBFD8E6, 9, ACCENT, 1));
            v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f)
                    .setDuration(120).start();
        });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(28), dp(28),
                Gravity.END | Gravity.TOP);
        glp.rightMargin = dp(40);
        glp.topMargin = dp(30);
        top.addView(gear, glp);
        return top;
    }

    private void buildRail() {
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.END);
        String[] labels = {"Apps", "Movies", "Sports"};
        for (int i = 0; i < labels.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(15), dp(6), 0, dp(6));
            TextView label = new TextView(this);
            label.setText(labels[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 6.2f);
            label.setTextColor(MUTED);
            label.setTypeface(Ui.font(this, 500));
            label.setAlpha(0f);
            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(0x66EEF4F8);
            dot.setBackground(dg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(4), dp(4));
            dlp.leftMargin = dp(6);
            row.addView(label);
            row.addView(dot, dlp);
            final int index = i;
            row.setOnClickListener(v -> scrollToSection(index));
            row.setFocusable(true);
            row.setOnFocusChangeListener((v, has) -> v.setAlpha(has ? 1f : 0f));
            rail.addView(row);
            railRows.add(row);
            railDots.add(dot);
        }
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL);
        rlp.rightMargin = dp(4);
        root.addView(rail, rlp);
    }

    private void scrollToSection(int index) {
        if (index < 0 || index >= sections.size()) return;
        View section = sections.get(index);
        scrollView.smoothTo(Math.max(0, section.getTop() - dp(95)));
        setActiveRail(index);
    }

    private void updateRail() {
        updateRailFor(getCurrentFocus());
    }

    private void updateRailFor(View focus) {
        int active = sectionOf(focus);
        if (active < 0) {
            int top = scrollView.getScrollY() + scrollView.getHeight() / 2;
            active = 0;
            for (int i = 0; i < sections.size(); i++) {
                if (sections.get(i).getTop() <= top) active = i;
            }
        }
        setActiveRail(active);
    }

    private int sectionOf(View v) {
        while (v != null) {
            int index = sections.indexOf(v);
            if (index >= 0) return index;
            android.view.ViewParent parent = v.getParent();
            v = parent instanceof View ? (View) parent : null;
        }
        return -1;
    }

    /** LEFT/RIGHT must not leave the current app/movie row; only DOWN/UP or the rail
     *  changes sections. The sports carousel handles its own horizontal navigation. */
    private boolean containHorizontalFocus(int keyCode) {
        View focused = getCurrentFocus();
        if (focused == null) return false;
        if (isInRail(focused)) return true;
        int section = sectionOf(focused);
        if (section < 0 || section >= sections.size() - 1) return false;
        ViewGroup root = focused.getParent() instanceof ViewGroup
                ? (ViewGroup) focused.getParent()
                : (ViewGroup) sections.get(section);
        int direction = keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
        View next = FocusFinder.getInstance().findNextFocus(root, focused, direction);
        if (next == null) {
            ViewGroup sectionRoot = (ViewGroup) sections.get(section);
            if (sectionRoot != root) {
                next = FocusFinder.getInstance().findNextFocus(sectionRoot, focused, direction);
            }
        }
        if (next != null) next.requestFocus();
        return true;
    }

    private boolean isInRail(View v) {
        while (v != null) {
            if (v == rail) return true;
            android.view.ViewParent parent = v.getParent();
            v = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private void setActiveRail(int index) {
        if (index != activeRail) {
            activeRail = index;
            if (appWallContainer != null) {
                appWallContainer.animate().cancel();
                appWallContainer.animate().alpha(index == 0 ? 1f : 0f)
                        .setDuration(140).start();
            }
            if (movieSection != null) movieSection.setActive(index == 1);
        }
        for (int i = 0; i < railRows.size(); i++) {
            View row = railRows.get(i);
            TextView label = (TextView) ((LinearLayout) row).getChildAt(0);
            View dot = railDots.get(i);
            boolean on = i == index;
            label.setAlpha(on || row.hasFocus() ? 1f : 0f);
            label.setTextColor(on ? BONE : MUTED);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(on ? ACCENT : 0x66EEF4F8);
            dot.setBackground(dg);
        }
    }

    private void startReveal() {
        topBar.setAlpha(0f);
        scrollContent.setAlpha(0f);
        ambient.setAlpha(0f);
        rail.setAlpha(0f);
        topBar.setTranslationY(-dp(8));
        scrollContent.setTranslationY(dp(10));
        final long start = SystemClock.uptimeMillis();
        final long duration = 650;
        handler.post(new Runnable() {
            @Override public void run() {
                float t = Math.min(1f, (SystemClock.uptimeMillis() - start) / (float) duration);
                float e = 1f - (1f - t) * (1f - t);
                topBar.setAlpha(e);
                scrollContent.setAlpha(e);
                ambient.setAlpha(e);
                rail.setAlpha(e);
                topBar.setTranslationY(-dp(8) * (1f - e));
                scrollContent.setTranslationY(dp(10) * (1f - e));
                if (t < 1f) {
                    handler.postDelayed(this, 16);
                } else {
                    focusFirstTile();
                }
            }
        });
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Map<String, AppEntry> all = new LinkedHashMap<>();
        collect(pm, all, Intent.CATEGORY_LEANBACK_LAUNCHER);
        collect(pm, all, Intent.CATEGORY_LAUNCHER);
        List<AppEntry> sorted = new ArrayList<>(all.values());
        sorted.sort(Comparator.comparing(a -> a.label.toLowerCase(Locale.getDefault())));
        apps.clear();
        apps.addAll(sorted);
        buildAppWall();
        buildAllAppsGrid();
    }

    private void collect(PackageManager pm, Map<String, AppEntry> map, String category) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category);
        for (ResolveInfo ri : pm.queryIntentActivities(intent, 0)) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || map.containsKey(pkg)) continue;
            Intent launch = new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName(pkg, ri.activityInfo.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            CharSequence label = ri.loadLabel(pm);
            Drawable icon;
            try {
                icon = ri.loadIcon(pm);
            } catch (Exception e) {
                icon = pm.getDefaultActivityIcon();
            }
            map.put(pkg, new AppEntry(pkg, label == null ? pkg : label.toString(), icon, launch));
        }
    }

    private void buildAppWall() {
        appWallContainer.removeAllViews();
        LinearLayout wall = new LinearLayout(this);
        wall.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = dp(40);
        wlp.rightMargin = dp(40);
        wlp.topMargin = dp(10);
        appWallContainer.addView(wall, wlp);

        List<AppEntry> tiles = new ArrayList<>();
        for (String[] row : CURATED) {
            AppEntry app = null;
            for (AppEntry a : apps) {
                if (a.pkg.equals(row[0])) { app = a; break; }
            }
            if (app != null) {
                app.role = row[1];
                app.tint = Color.parseColor(row[2]);
                app.glow = Color.parseColor(row[3]);
                app.glyphKind = glyphFor(app.pkg);
                tiles.add(app);
            }
        }
        AppEntry allApps = new AppEntry("", "All apps", null, null);
        allApps.role = "Everything installed";
        allApps.tint = ACCENT;
        allApps.glow = ACCENT;
        allApps.glyphKind = AppGlyph.APPS;
        allApps.allApps = true;
        tiles.add(allApps);

        appWallContainer.setClipChildren(false);
        wall.setClipChildren(false);

        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(144));
            if (r > 0) rlp.topMargin = dp(19);
            wall.addView(row, rlp);
            for (int c = 0; c < 3; c++) {
                int index = r * 3 + c;
                View tile;
                if (index < tiles.size()) {
                    tile = buildTile(tiles.get(index));
                    tile.setTag(tiles.get(index));
                } else {
                    tile = new View(this);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(144), 1f);
                lp.leftMargin = c == 0 ? 0 : dp(10);
                lp.rightMargin = c == 2 ? 0 : dp(10);
                row.addView(tile, lp);
            }
        }

        allAppsPanel = new LinearLayout(this);
        allAppsPanel.setOrientation(LinearLayout.VERTICAL);
        allAppsPanel.setVisibility(View.GONE);
        allAppsPanel.setBackground(rounded(0x0AFFFFFF, 12, 0x17EEF4F8, 1));
        allAppsPanel.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(16);
        wall.addView(allAppsPanel, plp);

        allAppsGrid = new GridLayout(this);
        allAppsGrid.setColumnCount(6);
        allAppsGrid.setUseDefaultMargins(false);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        allAppsPanel.addView(allAppsGrid, glp);

        perfWidget = new PerfWidget(this);
        LinearLayout.LayoutParams perfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        perfLp.topMargin = dp(16);
        wall.addView(perfWidget, perfLp);
    }

    private View buildTile(AppEntry app) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        FocusBg bg = new FocusBg(app.tint, density, 11.5f, true);
        tile.setBackground(bg);
        tile.setClipToOutline(true);
        tile.setPadding(dp(18), dp(18), dp(18), dp(16));

        View glyph;
        if ("com.amazon.amazonvideo.livingroom".equals(app.pkg) && app.icon != null) {
            ImageView prime = new ImageView(this);
            prime.setScaleType(ImageView.ScaleType.FIT_CENTER);
            prime.setImageDrawable(app.icon);
            glyph = prime;
        } else {
            glyph = new AppGlyph(this, app.glyphKind, false);
        }
        tile.addView(glyph, new FrameLayout.LayoutParams(dp(50), dp(50),
                Gravity.START | Gravity.TOP));

        final View ghost;
        if ("com.amazon.amazonvideo.livingroom".equals(app.pkg) && app.icon != null) {
            ImageView primeGhost = new ImageView(this);
            primeGhost.setScaleType(ImageView.ScaleType.FIT_CENTER);
            primeGhost.setImageDrawable(app.icon);
            primeGhost.setAlpha(.16f);
            ghost = primeGhost;
        } else {
            AppGlyph mark = new AppGlyph(this, app.glyphKind, true);
            mark.setAlpha(.16f);
            ghost = mark;
        }
        FrameLayout.LayoutParams gh = new FrameLayout.LayoutParams(dp(79), dp(79),
                Gravity.END | Gravity.TOP);
        tile.addView(ghost, gh);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.BOTTOM);
        TextView name = new TextView(this);
        name.setText(app.label);
        name.setTextColor(BONE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTypeface(Ui.font(this, 600));
        name.setLetterSpacing(-.02f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        TextView role = new TextView(this);
        role.setText(app.role);
        role.setTextColor(MUTED);
        role.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        role.setTypeface(Ui.font(this, 500));
        text.addView(name);
        text.addView(role);
        tile.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        if (app.allApps) {
            allAppsTile = tile;
            allAppsName = name;
            allAppsRole = role;
        }

        tile.setOnClickListener(v -> {
            if (app.allApps) toggleAllApps();
            else launch(app);
        });
        tile.setOnFocusChangeListener((v, has) -> {
            bg.setFocused(has);
            ghost.animate().alpha(has ? .23f : .16f).setDuration(160).start();
            v.animate().scaleX(has ? 1.025f : 1f).scaleY(has ? 1.025f : 1f)
                    .translationY(has ? -dp(3) : 0).setDuration(160).start();
            if (has) {
                lastAppFocus = v;
                ambient.glow(app.glow);
            }
        });
        return tile;
    }

    private int glyphFor(String pkg) {
        switch (pkg) {
            case "com.github.damontecres.wholphin": return AppGlyph.WHOLPHIN;
            case "com.google.android.youtube.tv": return AppGlyph.YOUTUBE;
            case "com.spotify.tv.android": return AppGlyph.SPOTIFY;
            case "tv.twitch.android.app": return AppGlyph.TWITCH;
            case "com.amazon.amazonvideo.livingroom": return AppGlyph.PRIME;
            default: return AppGlyph.APPS;
        }
    }

    private GradientDrawable rounded(int color, int radiusDp, int stroke, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    private void buildAllAppsGrid() {
        if (allAppsGrid == null) return;
        allAppsGrid.removeAllViews();
        for (AppEntry app : apps) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setFocusable(true);
            cell.setPadding(dp(6), dp(8), dp(6), dp(8));
            cell.setBackground(rounded(0x00000000, 10, 0, 0));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(136);
            lp.height = dp(112);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            cell.setLayoutParams(lp);

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(app.icon);
            cell.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
            TextView label = new TextView(this);
            label.setText(app.label);
            label.setTextColor(MUTED);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            label.setTypeface(Ui.font(this, 500));
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(122),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(6);
            cell.addView(label, llp);

            cell.setOnClickListener(v -> {
                collapseAllApps();
                launch(app);
            });
            cell.setOnFocusChangeListener((v, has) -> {
                v.setBackground(has ? rounded(0x26BFD8E6, 10, ACCENT, 1)
                        : rounded(0x00000000, 10, 0, 0));
                v.animate().scaleX(has ? 1.05f : 1f).scaleY(has ? 1.05f : 1f)
                        .setDuration(100).start();
            });
            allAppsGrid.addView(cell);
        }
    }

    private void toggleAllApps() {
        if (allAppsOpen) collapseAllApps();
        else expandAllApps();
    }

    private void expandAllApps() {
        if (allAppsGrid == null || allAppsGrid.getChildCount() == 0) return;
        if (allAppsAnim != null) return;
        allAppsOpen = true;
        if (allAppsName != null) allAppsName.setText("Show less");
        if (allAppsRole != null) allAppsRole.setText("Back to favorites");

        int width = Math.max(dp(200), scrollContent.getWidth() - dp(80));
        allAppsPanel.getLayoutParams().height = 0;
        allAppsPanel.setVisibility(View.VISIBLE);
        allAppsPanel.requestLayout();
        allAppsPanel.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int target = allAppsPanel.getMeasuredHeight();

        for (int i = 0; i < allAppsGrid.getChildCount(); i++) {
            View cell = allAppsGrid.getChildAt(i);
            cell.setAlpha(0f);
            cell.setTranslationY(dp(22));
            cell.animate().alpha(1f).translationY(0f)
                    .setStartDelay(40 + i * 18).setDuration(240).start();
        }

        ValueAnimator anim = ValueAnimator.ofInt(0, target);
        anim.setDuration(340);
        anim.addUpdateListener(a -> {
            allAppsPanel.getLayoutParams().height = (int) a.getAnimatedValue();
            allAppsPanel.requestLayout();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (!allAppsOpen) return;
                allAppsAnim = null;
                allAppsPanel.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                allAppsPanel.requestLayout();
                allAppsPanel.postDelayed(() -> {
                    View wall = (View) allAppsPanel.getParent();
                    int panelY = appWallContainer.getTop() + wall.getTop() + allAppsPanel.getTop();
                    scrollView.smoothTo(Math.max(0, panelY - dp(120)));
                    allAppsPanel.postDelayed(() -> {
                        if (allAppsOpen && allAppsGrid.getChildCount() > 0) {
                            allAppsGrid.getChildAt(0).requestFocus();
                        }
                    }, 280);
                }, 40);
            }
        });
        allAppsAnim = anim;
        anim.start();
    }

    private void collapseAllApps() {
        if (!allAppsOpen) return;
        allAppsOpen = false;
        if (allAppsName != null) allAppsName.setText("All apps");
        if (allAppsRole != null) allAppsRole.setText("Everything installed");
        if (allAppsTile != null) allAppsTile.requestFocus();
        if (allAppsAnim != null) {
            allAppsAnim.cancel();
            allAppsAnim = null;
        }
        int start = allAppsPanel.getHeight();
        if (start <= 0) {
            allAppsPanel.setVisibility(View.GONE);
            return;
        }
        for (int i = 0; i < allAppsGrid.getChildCount(); i++) {
            allAppsGrid.getChildAt(i).animate().alpha(0f).setDuration(140).start();
        }
        ValueAnimator anim = ValueAnimator.ofInt(start, 0);
        anim.setDuration(260);
        anim.addUpdateListener(a -> {
            allAppsPanel.getLayoutParams().height = (int) a.getAnimatedValue();
            allAppsPanel.requestLayout();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                allAppsAnim = null;
                allAppsPanel.setVisibility(View.GONE);
                allAppsPanel.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                allAppsPanel.requestLayout();
            }
        });
        allAppsAnim = anim;
        anim.start();
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception ignored) { }
    }

    private void focusApps() {
        setActiveRail(0);
        scrollView.smoothTo(0);
        if (lastAppFocus != null && lastAppFocus.isAttachedToWindow()) {
            lastAppFocus.requestFocus();
        } else {
            focusFirstTile();
        }
    }

    private void focusFirstTile() {
        ViewGroup wall = (ViewGroup) appWallContainer.getChildAt(0);
        if (wall == null) return;
        ViewGroup row = (ViewGroup) wall.getChildAt(0);
        if (row == null) return;
        View first = row.getChildAt(0);
        if (first != null) first.requestFocus();
    }

    private void launch(AppEntry app) {
        try {
            startActivity(app.intent);
        } catch (Exception ignored) { }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_UP && sectionOf(getCurrentFocus()) == 1
                    && movieSection != null && movieSection.isInTopRow(getCurrentFocus())) {
                focusApps();
                return true;
            }
            if ((code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)
                    && containHorizontalFocus(code)) {
                return true;
            }
            // RemoteB078 settings button emits Linux KEY_F19; no keylayout maps it,
            // so it arrives as an unmapped key with scan code 189.
            if (code == KeyEvent.KEYCODE_SETTINGS || code == KeyEvent.KEYCODE_MENU
                    || event.getScanCode() == 189) {
                openSettings();
                return true;
            }
            if (code == KeyEvent.KEYCODE_ALL_APPS) {
                toggleAllApps();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (allAppsOpen) {
                collapseAllApps();
                return true;
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (perfWidget != null) {
            perfWidget.refresh();
            handler.removeCallbacks(perfTick);
            handler.postDelayed(perfTick, 2000);
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(perfTick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private class HomeScrollView extends ScrollView {
        private ValueAnimator scrollAnim;

        HomeScrollView(Context context) { super(context); }

        void smoothTo(int y) {
            if (scrollAnim != null) scrollAnim.cancel();
            int start = getScrollY();
            if (start == y) return;
            scrollAnim = ValueAnimator.ofInt(start, y);
            scrollAnim.setDuration(220);
            scrollAnim.setInterpolator(new DecelerateInterpolator(1.5f));
            scrollAnim.addUpdateListener(a -> scrollTo(0, (Integer) a.getAnimatedValue()));
            scrollAnim.start();
        }

        @Override
        protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
            MovieSection movie = movieSection;
            if (movie != null) {
                int localTop = rect.top - movie.getTop();
                if (localTop >= 0 && localTop < movie.getHeight()) {
                    smoothTo(movie.focusScrollTarget(rect));
                    return 0;
                }
            }
            SportsCarousel sports = sportsCarousel;
            if (sports != null) {
                int localTop = rect.top - sports.getTop();
                if (localTop >= 0 && localTop < sports.getHeight()) {
                    smoothTo(Math.max(0, sports.getTop() - dp(96)));
                    return 0;
                }
            }
            return super.computeScrollDeltaToGetChildRectOnScreen(rect);
        }
    }

    private static class AppEntry {
        final String pkg;
        String label;
        final Drawable icon;
        final Intent intent;
        String role = "";
        int tint = 0xFF2A323C;
        int glow = Ui.AMBIENT;
        int glyphKind = AppGlyph.APPS;
        boolean allApps;

        AppEntry(String pkg, String label, Drawable icon, Intent intent) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
            this.intent = intent;
        }
    }

    private static class LensView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        LensView(Activity a) { super(a); }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(w * 0.045f);
            paint.setColor(BONE);
            canvas.drawCircle(w * 0.42f, h * 0.50f, w * 0.26f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.42f, h * 0.50f, w * 0.09f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(w * 0.70f, h * 0.38f, w * 0.94f, h * 0.27f, paint);
            canvas.drawLine(w * 0.70f, h * 0.62f, w * 0.94f, h * 0.73f, paint);
        }
    }

    private static class GlyphView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        GlyphView(Activity a) { super(a); paint.setColor(BONE); }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), m = Math.min(w, h);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, m / 12f));
            float cx = w / 2f, cy = h / 2f, rad = m * 0.27f;
            canvas.drawCircle(cx, cy, rad, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, m * 0.07f, paint);
            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8;
                canvas.drawLine(
                        cx + (float) Math.cos(a) * (rad + m * 0.07f),
                        cy + (float) Math.sin(a) * (rad + m * 0.07f),
                        cx + (float) Math.cos(a) * (rad + m * 0.16f),
                        cy + (float) Math.sin(a) * (rad + m * 0.16f), paint);
            }
        }
    }
}

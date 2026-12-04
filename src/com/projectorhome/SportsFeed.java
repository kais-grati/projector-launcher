package com.projectorhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pulls the latest result per league from TheSportsDB on app startup, caches the parsed
 * feed, and preloads event thumbnails. Never uses the Jellyfin authorization header.
 */
final class SportsFeed {
    static final class FeedItem {
        final String kicker, title, url, imageUrl, sport;
        final int glow;
        final boolean tennis;

        FeedItem(String kicker, String title, String url, String imageUrl,
                 int glow, String sport, boolean tennis) {
            this.kicker = kicker;
            this.title = title;
            this.url = url;
            this.imageUrl = imageUrl;
            this.glow = glow;
            this.sport = sport;
            this.tennis = tennis;
        }
    }

    interface Callback { void onFeed(List<FeedItem> items, Map<String, Bitmap> images); }

    static final Object FETCH_LOCK = new Object();
    private static final String PREFS = "sports_feed";
    private static final String KEY = "items";
    private static final String KEY_TIME = "time";
    private static final long REFRESH_INTERVAL = 6 * 60 * 60 * 1000L;
    private static final String API =
            "https://www.thesportsdb.com/api/v1/json/123/eventspastleague.php?id=";

    private static final class League {
        final int id;
        final String sport, kicker;
        final int glow;

        League(int id, String sport, String kicker, int glow) {
            this.id = id;
            this.sport = sport;
            this.kicker = kicker;
            this.glow = glow;
        }
    }

    private static final League[] LEAGUES = {
            new League(4328, "football", "Football / Premier League", 0xFFC8102E),
            new League(4335, "football", "Football / La Liga", 0xFF004D98),
            new League(4331, "football", "Football / Bundesliga", 0xFFFDE100),
            new League(4332, "football", "Football / Serie A", 0xFFFB090B),
            new League(4334, "football", "Football / Ligue 1", 0xFF1B3A8C),
            new League(4480, "football", "Football / Champions League", 0xFFC8102E),
            new League(4387, "nba", "Basketball / NBA", 0xFFFDB927),
            new League(4391, "nfl", "American Football / NFL", 0xFF2C7A5B),
            new League(4370, "f1", "Motorsport / Formula 1", 0xFFFF2D3D)
    };

    private SportsFeed() { }

    static List<FeedItem> cached(Context context) {
        try {
            String json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, null);
            if (json == null) return new ArrayList<>();
            JSONArray array = new JSONArray(json);
            List<FeedItem> items = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                items.add(new FeedItem(o.optString("kicker"), o.optString("title"),
                        o.optString("url"), o.optString("imageUrl", null),
                        o.optInt("glow"), o.optString("sport"), o.optBoolean("tennis")));
            }
            return items;
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    static void refresh(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        long now = System.currentTimeMillis();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = prefs.getLong(KEY_TIME, 0);
        List<FeedItem> cached = cached(app);
        if (!cached.isEmpty()) {
            if (last == 0) prefs.edit().putLong(KEY_TIME, now).apply();
            if (last == 0 || now - last < REFRESH_INTERVAL) {
                loadImages(cached, callback);
                return;
            }
        }
        new Thread(() -> {
            List<FeedItem> items;
            synchronized (FETCH_LOCK) {
                items = fetch();
            }
            if (!items.isEmpty()) {
                save(app, items);
                prefs.edit().putLong(KEY_TIME, System.currentTimeMillis()).apply();
            }
            Map<String, Bitmap> images = fetchImages(items);
            android.util.Log.d("SportsFeed", "items=" + items.size() + " images=" + images.size());
            new Handler(Looper.getMainLooper()).post(() -> callback.onFeed(items, images));
        }, "sports-feed").start();
    }

    private static void loadImages(List<FeedItem> items, Callback callback) {
        new Thread(() -> {
            Map<String, Bitmap> images = fetchImages(items);
            new Handler(Looper.getMainLooper()).post(() -> callback.onFeed(items, images));
        }, "sports-images").start();
    }

    private static Map<String, Bitmap> fetchImages(List<FeedItem> items) {
        Map<String, Bitmap> images = new LinkedHashMap<>();
        for (FeedItem item : items) {
            if (TextUtils.isEmpty(item.imageUrl) || images.containsKey(item.imageUrl)) continue;
            Bitmap bitmap = fetchBitmap(item.imageUrl, 800);
            if (bitmap != null) images.put(item.imageUrl, bitmap);
        }
        return images;
    }

    private static List<FeedItem> fetch() {
        List<FeedItem> football = new ArrayList<>();
        List<FeedItem> others = new ArrayList<>();
        for (League league : LEAGUES) {
            FeedItem item = fetchLeague(league);
            if (item != null) {
                if ("football".equals(league.sport)) football.add(item);
                else others.add(item);
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) { }
        }
        if (football.isEmpty()) return new ArrayList<>();

        FeedItem tennis = new FeedItem("Tennis / ATP", "Zverev vs Alcaraz",
                "https://www.youtube.com/results?search_query=Zverev+Alcaraz+highlights",
                null, 0xFFD7FF4A, "tennis", true);
        List<FeedItem> ordered = new ArrayList<>();
        if (football.size() > 1) ordered.addAll(football.subList(0, football.size() - 1));
        else ordered.addAll(football);
        ordered.addAll(others);
        ordered.add(tennis);
        if (football.size() > 1) ordered.add(football.get(football.size() - 1));
        return ordered;
    }

    private static FeedItem fetchLeague(League league) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(API + league.id).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent", "ProjectorHome/1.0");
            if (connection.getResponseCode() != 200) return null;
            JSONObject root = new JSONObject(read(connection.getInputStream()));
            JSONArray events = root.optJSONArray("events");
            if (events == null || events.length() == 0) return null;
            JSONObject event = events.getJSONObject(0);

            String sport = event.optString("strSport", "").toLowerCase(Locale.US);
            if ("football".equals(league.sport) && !sport.contains("soccer")) return null;
            if ("nba".equals(league.sport) && !sport.contains("basketball")) return null;
            if ("nfl".equals(league.sport) && !sport.contains("football")) return null;
            if ("f1".equals(league.sport) && !sport.contains("motor")) return null;

            String home = event.optString("strHomeTeam", "");
            String away = event.optString("strAwayTeam", "");
            if (home.isEmpty() || away.isEmpty()) return null;
            int homeScore = event.optInt("intHomeScore", -1);
            int awayScore = event.optInt("intAwayScore", -1);
            String title = homeScore >= 0 && awayScore >= 0
                    ? home + " " + homeScore + "–" + awayScore + " " + away
                    : home + " vs " + away;

            String video = event.optString("strVideo", "");
            String url = video.startsWith("http")
                    ? video
                    : "https://www.youtube.com/results?search_query="
                    + URLEncoder.encode(home + " " + away + " highlights", "UTF-8");

            String imageUrl = event.optString("strThumb", "");
            if (imageUrl.isEmpty() && !video.isEmpty()) {
                String id = youtubeId(video);
                if (id != null) imageUrl = "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
            }
            return new FeedItem(league.kicker, title, url, imageUrl.isEmpty() ? null : imageUrl,
                    league.glow, league.sport, false);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String youtubeId(String url) {
        int index = url.indexOf("v=");
        if (index < 0) return null;
        String id = url.substring(index + 2);
        int amp = id.indexOf('&');
        if (amp >= 0) id = id.substring(0, amp);
        return id.isEmpty() ? null : id;
    }

    private static Bitmap fetchBitmap(String url, int maxWidth) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("User-Agent", "ProjectorHome/1.0");
            if (connection.getResponseCode() != 200) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            }
            byte[] data = out.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > maxWidth) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
            return builder.toString();
        }
    }

    private static void save(Context context, List<FeedItem> items) {
        try {
            JSONArray array = new JSONArray();
            for (FeedItem item : items) {
                JSONObject o = new JSONObject();
                o.put("kicker", item.kicker);
                o.put("title", item.title);
                o.put("url", item.url);
                o.put("imageUrl", item.imageUrl == null ? "" : item.imageUrl);
                o.put("glow", item.glow);
                o.put("sport", item.sport);
                o.put("tennis", item.tennis);
                array.put(o);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY, array.toString()).apply();
        } catch (Exception ignored) { }
    }
}

package com.projectorhome;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public final class Jellyfin {
    static final String BASE = normalize(Secrets.JELLYFIN_URL);
    static final String AUTH = "MediaBrowser Token=\"" + Secrets.JELLYFIN_TOKEN + "\"";
    static final String USER = Secrets.JELLYFIN_USER;
    static final String MOVIE_LIBRARY = Secrets.JELLYFIN_LIBRARY;
    static final int MOVIE_COUNT = 11;

    private Jellyfin() { }

    private static String normalize(String url) {
        String value = url == null ? "" : url.trim();
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        return value;
    }

    public static final class Movie {
        public final String id;
        public final String title;
        public final String series;
        public final int year;
        public final String genres;
        public final long runTicks;
        public final long positionTicks;
        public final int season;
        public final int episode;
        public final boolean isEpisode;

        Movie(String id, String title, String series, int year, String genres,
              long runTicks, long positionTicks, int season, int episode, boolean isEpisode) {
            this.id = id;
            this.title = title;
            this.series = series;
            this.year = year;
            this.genres = genres;
            this.runTicks = runTicks;
            this.positionTicks = positionTicks;
            this.season = season;
            this.episode = episode;
            this.isEpisode = isEpisode;
        }

        public String kicker() {
            return isEpisode ? "Series / S" + season + "E" + episode : "Film";
        }

        public String heading() {
            return isEpisode && !series.isEmpty() ? series : title;
        }

        public String meta() {
            StringBuilder sb = new StringBuilder();
            if (year > 0) sb.append(year);
            if (!genres.isEmpty()) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(genres);
            }
            if (runTicks > 0) {
                if (sb.length() > 0) sb.append(" / ");
                long mins = runTicks / 600000000L;
                sb.append(mins / 60).append(" h ").append(mins % 60).append(" min");
            }
            return sb.toString();
        }

        public float progress() {
            if (runTicks <= 0) return 0f;
            return Math.max(0f, Math.min(1f, positionTicks / (float) runTicks));
        }

        public String left() {
            if (runTicks <= 0) return "";
            long mins = Math.max(0, runTicks - positionTicks) / 600000000L;
            if (mins >= 60) return (mins / 60) + " h " + (mins % 60) + " min left";
            return mins + " min left";
        }

        public String primaryUrl(int max) {
            return BASE + "/Items/" + id + "/Images/Primary?maxHeight=" + max + "&quality=90";
        }

        public String backdropUrl() {
            if (isEpisode) {
                return BASE + "/Items/" + id + "/Images/Primary?maxWidth=1920&quality=85";
            }
            return BASE + "/Items/" + id + "/Images/Backdrop/0?maxWidth=1280&quality=80";
        }

        public Intent playIntent() {
            Intent i = new Intent("com.github.damontecres.wholphin.PLAYBACK");
            i.setComponent(new ComponentName("com.github.damontecres.wholphin",
                    "com.github.damontecres.wholphin.MainActivity"));
            i.putExtra("itemId", id);
            if (positionTicks > 0) i.putExtra("position", positionTicks / 10000L);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return i;
        }
    }

    static final class Feed {
        final Movie hero;
        final Movie resume;
        final List<Movie> recent;
        final int total;

        Feed(Movie hero, Movie resume, List<Movie> recent, int total) {
            this.hero = hero;
            this.resume = resume;
            this.recent = recent;
            this.total = total;
        }
    }

    interface FeedCallback { void onFeed(Feed feed); }

    static Feed defaultFeed() {
        return new Feed(hero(), resume(), recent(), MOVIE_COUNT);
    }

    static void fetchFeed(FeedCallback callback) {
        new Thread(() -> {
            Feed feed = fetch();
            new Handler(Looper.getMainLooper()).post(() -> callback.onFeed(feed));
        }, "jellyfin-feed").start();
    }

    private static Feed fetch() {
        try {
            JSONArray latest = new JSONArray(get("/Users/" + USER + "/Items/Latest?ParentId="
                    + MOVIE_LIBRARY + "&Limit=7&Fields=ProductionYear,Genres,RunTimeTicks"));
            if (latest.length() == 0) return null;
            List<Movie> movies = new ArrayList<>();
            for (int i = 0; i < latest.length(); i++) {
                movies.add(movie(latest.getJSONObject(i)));
            }
            Movie hero = movies.get(0);
            List<Movie> recent = new ArrayList<>();
            for (int i = 1; i < movies.size() && recent.size() < 6; i++) {
                recent.add(movies.get(i));
            }

            Movie resume = null;
            try {
                JSONObject resumeRoot = new JSONObject(get("/Users/" + USER + "/Items/Resume"
                        + "?Limit=1&MediaTypes=Video&Fields=SeriesName,RunTimeTicks,ProductionYear,"
                        + "Genres,IndexNumber,ParentIndexNumber"));
                JSONArray items = resumeRoot.optJSONArray("Items");
                if (items != null && items.length() > 0) resume = movie(items.getJSONObject(0));
            } catch (Exception ignored) { }

            int total = MOVIE_COUNT;
            try {
                JSONObject count = new JSONObject(get("/Users/" + USER + "/Items?ParentId="
                        + MOVIE_LIBRARY + "&Recursive=true&IncludeItemTypes=Movie"
                        + "&EnableImages=false&Limit=1"));
                total = count.optInt("TotalRecordCount", MOVIE_COUNT);
            } catch (Exception ignored) { }

            android.util.Log.d("JellyfinFeed", "total=" + total
                    + " recent=" + recent.size() + " resume=" + (resume != null));
            return new Feed(hero, resume, recent, total);
        } catch (Exception e) {
            android.util.Log.d("JellyfinFeed", "fetch failed: " + e);
            return null;
        }
    }

    private static Movie movie(JSONObject o) {
        JSONArray genresArray = o.optJSONArray("Genres");
        StringBuilder genres = new StringBuilder();
        if (genresArray != null) {
            for (int i = 0; i < genresArray.length(); i++) {
                if (i > 0) genres.append(", ");
                genres.append(genresArray.optString(i));
            }
        }
        JSONObject userData = o.optJSONObject("UserData");
        long position = userData != null
                ? userData.optLong("PlaybackPositionTicks", 0) : 0;
        return new Movie(
                o.optString("Id"),
                o.optString("Name"),
                o.optString("SeriesName", ""),
                o.optInt("ProductionYear", 0),
                genres.toString(),
                o.optLong("RunTimeTicks", 0),
                position,
                o.optInt("ParentIndexNumber", 0),
                o.optInt("IndexNumber", 0),
                "Episode".equalsIgnoreCase(o.optString("Type", "")));
    }

    private static String get(String path) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Authorization", AUTH);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                StringBuilder builder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) builder.append(line);
                return builder.toString();
            }
        } finally {
            connection.disconnect();
        }
    }

    public static Movie hero() {
        return new Movie("07d6bd4207500defb49d2c4ad3089159", "Now You See Me 2",
                "", 2016, "Crime, Thriller", 77514560000L, 0L, 0, 0, false);
    }

    public static Movie resume() {
        return new Movie("8b5d51c259f844d37888de90f0994be2", "The Line Change",
                "Off Campus", 2026, "Drama", 33397500000L, 15894310000L, 1, 8, true);
    }

    public static List<Movie> recent() {
        List<Movie> list = new ArrayList<>();
        list.add(new Movie("4c8ae7648db078e0d17129565ea96888", "The Mosquito Bowl",
                "", 2026, "War, Drama", 77303040000L, 0L, 0, 0, false));
        list.add(new Movie("2a52bda50cb725cc77df678e8639f0bb", "Spider-Man: Brand New Day",
                "", 2026, "Science Fiction, Action", 87012800000L, 0L, 0, 0, false));
        list.add(new Movie("0353a18d57123fd280f228372150ba1a", "The Odyssey",
                "", 2026, "Adventure, Fantasy", 103557440000L, 0L, 0, 0, false));
        list.add(new Movie("9084326f2177b9f91685f1604d8849a0", "You Can See Everything",
                "", 2026, "Documentary", 104625770000L, 0L, 0, 0, false));
        list.add(new Movie("994d959615600284301484b0d2e35054", "Kill Bill: Vol. 2",
                "", 2004, "Action, Crime", 151833760000L, 0L, 0, 0, false));
        list.add(new Movie("39c03bc05b4f9bbd7c5390890daf8f3d", "Spirited Away",
                "", 2001, "Animation, Family", 74847650000L, 0L, 0, 0, false));
        return list;
    }
}

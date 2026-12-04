package com.projectorhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Upcoming high-interest football fixtures, cached separately from the results feed. */
final class UpcomingGames {
    static final class Game {
        final String league, home, away, when, url;
        final int glow;

        Game(String league, String home, String away, String when, String url, int glow) {
            this.league = league;
            this.home = home;
            this.away = away;
            this.when = when;
            this.url = url;
            this.glow = glow;
        }
    }

    interface Callback { void onGames(List<Game> games); }

    private static final class League {
        final int id;
        final String name;
        final int glow;

        League(int id, String name, int glow) {
            this.id = id;
            this.name = name;
            this.glow = glow;
        }
    }

    private static final String PREFS = "sports_fixtures";
    private static final String KEY = "games_v2";
    private static final String KEY_TIME = "time";
    private static final long REFRESH_INTERVAL = 6 * 60 * 60 * 1000L;
    private static final long RETRY_INTERVAL = 30 * 60 * 1000L;
    private static final String API =
            "https://www.thesportsdb.com/api/v1/json/123/eventsnextleague.php?id=";
    private static final League[] LEAGUES = {
            new League(4328, "Premier League", 0xFFC8102E),
            new League(4480, "Champions League", 0xFFC8102E),
            new League(4331, "Bundesliga", 0xFFFDE100)
    };
    private static final String[] HOT = {
            "real madrid", "barcelona", "atletico", "villarreal", "sevilla",
            "real sociedad", "athletic club", "real betis", "valencia",
            "manchester united", "manchester city", "liverpool", "arsenal", "chelsea",
            "tottenham", "newcastle", "aston villa", "west ham", "everton",
            "bayern", "dortmund", "leverkusen", "leipzig", "juventus", "inter",
            "milan", "napoli", "roma", "lazio", "atalanta", "fiorentina", "psg",
            "paris saint", "marseille", "monaco", "lyon", "benfica", "porto",
            "sporting", "ajax", "psv", "feyenoord", "celtic", "rangers"
    };

    private UpcomingGames() { }

    static List<Game> cached(Context context) {
        try {
            String json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, null);
            if (json == null) return new ArrayList<>();
            JSONArray array = new JSONArray(json);
            List<Game> games = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                games.add(new Game(o.optString("league"), o.optString("home"),
                        o.optString("away"), o.optString("when"),
                        o.optString("url"), o.optInt("glow")));
            }
            return games;
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    static void refresh(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        long now = System.currentTimeMillis();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = prefs.getLong(KEY_TIME, 0);
        List<Game> cached = cached(app);
        if (cached.size() >= 3 && (last == 0 || now - last < REFRESH_INTERVAL)) {
            if (last == 0) prefs.edit().putLong(KEY_TIME, now).apply();
            return;
        }
        if (last != 0 && now - last < RETRY_INTERVAL && cached.size() >= 3) return;

        new Thread(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) { }
            List<Game> games;
            synchronized (SportsFeed.FETCH_LOCK) {
                games = fetch();
            }
            if (!games.isEmpty()) {
                // Keep any fixtures from leagues that failed in this fetch.
                List<Game> merged = new ArrayList<>(games);
                for (Game old : cached) {
                    boolean present = false;
                    for (Game game : merged) {
                        if (game.league.equals(old.league)) {
                            present = true;
                            break;
                        }
                    }
                    if (!present) merged.add(old);
                }
                games = merged;
                save(app, games);
                prefs.edit().putLong(KEY_TIME, System.currentTimeMillis()).apply();
            } else {
                games = cached(app);
            }
            List<Game> result = games;
            new Handler(Looper.getMainLooper()).post(() -> callback.onGames(result));
        }, "upcoming-games").start();
    }

    private static List<Game> fetch() {
        List<Game> games = new ArrayList<>();
        for (League league : LEAGUES) {
            Game game = fetchLeague(league);
            if (game != null) games.add(game);
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) { }
        }
        return games;
    }

    private static Game fetchLeague(League league) {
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

            for (int i = 0; i < events.length(); i++) {
                JSONObject event = events.getJSONObject(i);
                String home = event.optString("strHomeTeam", "");
                String away = event.optString("strAwayTeam", "");
                if (home.isEmpty() || away.isEmpty()) continue;
                if (!isHot(home) && !isHot(away)) continue;
                return new Game(league.name, home, away, when(event),
                        searchUrl(home, away), league.glow);
            }
            return null;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static boolean isHot(String team) {
        String value = team.toLowerCase(Locale.US);
        for (String name : HOT) {
            if (value.contains(name)) return true;
        }
        return false;
    }

    private static String when(JSONObject event) {
        String timestamp = event.optString("strTimestamp", "");
        if (!timestamp.isEmpty()) {
            try {
                SimpleDateFormat input = new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                input.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date date = input.parse(timestamp);
                SimpleDateFormat output = new SimpleDateFormat(
                        "EEE d MMM · HH:mm", Locale.getDefault());
                return output.format(date);
            } catch (Exception ignored) { }
        }
        String date = event.optString("dateEvent", "");
        String time = event.optString("strTime", "");
        if (time.length() >= 5) time = time.substring(0, 5);
        return (date + " " + time).trim();
    }

    private static String searchUrl(String home, String away) {
        try {
            return "https://www.youtube.com/results?search_query="
                    + URLEncoder.encode(home + " vs " + away + " preview", "UTF-8");
        } catch (Exception ignored) {
            return "https://www.youtube.com";
        }
    }

    private static void save(Context context, List<Game> games) {
        try {
            JSONArray array = new JSONArray();
            for (Game game : games) {
                JSONObject o = new JSONObject();
                o.put("league", game.league);
                o.put("home", game.home);
                o.put("away", game.away);
                o.put("when", game.when);
                o.put("url", game.url);
                o.put("glow", game.glow);
                array.put(o);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY, array.toString()).apply();
        } catch (Exception ignored) { }
    }

    private static String read(java.io.InputStream in) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
            return builder.toString();
        }
    }
}
package com.projectorhome;

import android.content.ComponentName;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

public final class Jellyfin {
    static final String BASE = "http://127.0.0.1:8096";
    static final String AUTH = "MediaBrowser Token=\"" + Secrets.JELLYFIN_TOKEN + "\"";
    static final String USER = "00000000000000000000000000000000";
    static final String MOVIE_LIBRARY = "00000000000000000000000000000001";
    static final int MOVIE_COUNT = 10;

    private Jellyfin() { }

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

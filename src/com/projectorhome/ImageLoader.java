package com.projectorhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageLoader {
    public interface Callback { void onBitmap(Bitmap bitmap); }

    private static ImageLoader instance;

    public static synchronized ImageLoader get() {
        if (instance == null) instance = new ImageLoader();
        return instance;
    }

    private final LruCache<String, Bitmap> cache;
    private final Set<String> loading = Collections.synchronizedSet(new HashSet<>());
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());

    private ImageLoader() {
        int max = (int) Math.min(8L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 10);
        cache = new LruCache<String, Bitmap>(max) {
            @Override protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public void load(String url, ImageView view, int maxDim) {
        if (url == null || url.isEmpty()) return;
        view.setTag(url);
        String key = url + "@" + maxDim;
        Bitmap cached = cache.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        if (!loading.add(key)) return;
        pool.execute(() -> {
            Bitmap bmp = fetch(url, maxDim);
            loading.remove(key);
            main.post(() -> {
                if (bmp == null) return;
                cache.put(key, bmp);
                if (url.equals(view.getTag())) view.setImageBitmap(bmp);
            });
        });
    }

    public void loadBitmap(String url, int maxDim, Callback callback) {
        if (url == null || url.isEmpty()) {
            callback.onBitmap(null);
            return;
        }
        String key = url + "@" + maxDim;
        Bitmap cached = cache.get(key);
        if (cached != null) {
            callback.onBitmap(cached);
            return;
        }
        pool.execute(() -> {
            Bitmap bmp = fetch(url, maxDim);
            if (bmp != null) cache.put(key, bmp);
            main.post(() -> callback.onBitmap(bmp));
        });
    }

    private Bitmap fetch(String url, int maxDim) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Authorization", Jellyfin.AUTH);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                byte[] data = out.toByteArray();

                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
                int sample = 1;
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}

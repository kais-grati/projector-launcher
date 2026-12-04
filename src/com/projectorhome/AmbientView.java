package com.projectorhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.SparseArray;
import android.view.View;

/**
 * The ambient wash is pre-rendered into a small bitmap and cached per color. Switching
 * colors is an instant swap: a full-screen two-bitmap crossfade was a large GPU cost.
 */
final class AmbientView extends View {
    private static final int W = 320, H = 180;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final SparseArray<Bitmap> cache = new SparseArray<>();
    private Bitmap current, previous;
    private float currentAlpha = 1f, previousAlpha;
    private int color = Ui.AMBIENT;

    AmbientView(Context context) {
        super(context);
        current = render(Ui.AMBIENT);
    }

    void glow(int target) {
        if (target == color) return;
        color = target;
        Bitmap cached = cache.get(target);
        if (cached == null) {
            cached = render(target);
            cache.put(target, cached);
        }
        previous = null;
        previousAlpha = 0f;
        current = cached;
        currentAlpha = 1f;
        invalidate();
    }

    private Bitmap render(int color) {
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setAlpha(0x2E);
        p.setShader(new RadialGradient(W * .62f, H * .20f, H * .60f,
                color, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, W, H, p);
        p.setShader(new RadialGradient(W * .15f, H * .90f, H * .45f,
                color, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, W, H, p);
        p.setAlpha(255);
        p.setShader(new RadialGradient(W * .5f, H * .42f, Math.max(W, H) * .8f,
                new int[]{0x00040608, 0x00040608, 0x94040608},
                new float[]{0f, .42f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, W, H, p);
        return bitmap;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        canvas.save();
        canvas.scale(w / (float) W, h / (float) H);
        if (previous != null && previousAlpha > 0f) {
            paint.setAlpha((int) (previousAlpha * 255));
            canvas.drawBitmap(previous, 0, 0, paint);
        }
        paint.setAlpha((int) (currentAlpha * 255));
        canvas.drawBitmap(current, 0, 0, paint);
        canvas.restore();
    }
}

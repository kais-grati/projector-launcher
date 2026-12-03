package com.projectorhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * The ambient wash is pre-rendered into a small bitmap and cross-faded on color change.
 * Drawing full-screen radial-gradient shaders every frame was a large part of the GPU load.
 */
final class AmbientView extends View {
    private static final int W = 320, H = 180;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap current, previous;
    private float currentAlpha = 1f, previousAlpha;
    private int color = Ui.AMBIENT;
    private ValueAnimator anim;

    AmbientView(Context context) {
        super(context);
        current = render(Ui.AMBIENT);
    }

    void glow(int target) {
        if (target == color) return;
        color = target;
        previous = current;
        current = render(target);
        previousAlpha = 1f;
        currentAlpha = 0f;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(500);
        anim.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            previousAlpha = 1f - t;
            currentAlpha = t;
            invalidate();
        });
        anim.start();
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

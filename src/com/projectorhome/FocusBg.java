package com.projectorhome;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Tile surface + focus ring, matching the mock's inset radial tint and double accent ring. */
final class FocusBg extends Drawable {
    private final int tint;
    private final float density;
    private final float radiusDp;
    private final boolean fill;
    private final boolean soft;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean focused;

    FocusBg(int tint, float density, float radiusDp, boolean fill) {
        this(tint, density, radiusDp, fill, false);
    }

    FocusBg(int tint, float density, float radiusDp, boolean fill, boolean soft) {
        this.tint = tint;
        this.density = density;
        this.radiusDp = radiusDp;
        this.fill = fill;
        this.soft = soft;
    }

    void setFocused(boolean value) {
        if (value == focused) return;
        focused = value;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        RectF rf = new RectF(b);
        float r = radiusDp * density;

        if (fill) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(0x0AFFFFFF);
            canvas.drawRoundRect(rf, r, r, paint);
            radial(canvas, rf, r, b.right, b.top, b.width() * 1.1f, 0x3A);
            radial(canvas, rf, r, b.left, b.top, b.width() * .8f, 0x30);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setShader(null);
        if (focused) {
            if (soft) {
                paint.setStrokeWidth(5f * density);
                paint.setColor(0x40000000);
                inset(canvas, b, 2.5f * density, r);
                paint.setStrokeWidth(4f * density);
                paint.setColor(0x33BFD8E6);
                inset(canvas, b, 2f * density, r);
                paint.setStrokeWidth(2.25f * density);
                paint.setColor(Ui.ACCENT);
                inset(canvas, b, 1.125f * density, r);
            } else {
                paint.setStrokeWidth(5f * density);
                paint.setColor(0x66000000);
                inset(canvas, b, 2.5f * density, r);
                paint.setStrokeWidth(6f * density);
                paint.setColor(0x2EBFD8E6);
                inset(canvas, b, 3f * density, r);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(Ui.ACCENT);
                inset(canvas, b, .75f * density, r);
            }
        } else {
            paint.setStrokeWidth(1f);
            paint.setColor(0x17EEF4F8);
            inset(canvas, b, .5f, r);
        }
    }

    private void inset(Canvas canvas, Rect b, float by, float radius) {
        RectF inner = new RectF(b.left + by, b.top + by, b.right - by, b.bottom - by);
        float rr = Math.max(0, radius - by);
        canvas.drawRoundRect(inner, rr, rr, paint);
    }

    private void radial(Canvas canvas, RectF rf, float r, float cx, float cy,
                        float radius, int alpha) {
        int start = (tint & 0x00FFFFFF) | (alpha << 24);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, radius, start, 0x00000000,
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rf, r, r, paint);
        paint.setShader(null);
    }

    @Override
    public void setAlpha(int alpha) { }

    @Override
    public void setColorFilter(ColorFilter colorFilter) { }

    @Override
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override
    public void getOutline(Outline outline) {
        Rect b = getBounds();
        outline.setRoundRect(b, radiusDp * density);
    }
}

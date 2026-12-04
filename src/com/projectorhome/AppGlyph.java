package com.projectorhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Brand glyphs copied from the mock's 24-unit SVGs, rendered on the mock's rounded container. */
final class AppGlyph extends View {
    static final int WHOLPHIN = 0, YOUTUBE = 1, SPOTIFY = 2, TWITCH = 3, BROWSER = 4, APPS = 5,
            PRIME = 6;

    private final int kind;
    private final boolean ghost;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    AppGlyph(Context context, int kind, boolean ghost) {
        super(context);
        this.kind = kind;
        this.ghost = ghost;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float m = Math.min(getWidth(), getHeight());
        if (!ghost) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(container());
            canvas.drawRoundRect(new RectF(0, 0, m, m), m * .26f, m * .26f, paint);
            paint.setColor(0x2EFFFFFF);
            paint.setStrokeWidth(Math.max(1f, m * .012f));
            canvas.drawLine(m * .24f, m * .025f, m * .76f, m * .025f, paint);
        }

        float g = ghost ? m : m * .54f;
        canvas.save();
        canvas.translate((m - g) / 2f, (m - g) / 2f);
        canvas.scale(g / 24f, g / 24f);
        paint.setColor(ghost ? ghostColor() : glyphColor());
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        drawGlyph(canvas);
        canvas.restore();
    }

    private void drawGlyph(Canvas canvas) {
        switch (kind) {
            case WHOLPHIN: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.6f);
                Path p = new Path();
                p.moveTo(12, 4.5f);
                p.lineTo(20, 19);
                p.lineTo(4, 19);
                p.close();
                canvas.drawPath(p, paint);
                break;
            }
            case YOUTUBE: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                canvas.drawRoundRect(new RectF(3.5f, 5.5f, 20.5f, 18.5f), 3.5f, 3.5f, paint);
                paint.setStyle(Paint.Style.FILL);
                Path p = new Path();
                p.moveTo(10.2f, 9.2f);
                p.lineTo(15.5f, 12);
                p.lineTo(10.2f, 14.8f);
                p.close();
                canvas.drawPath(p, paint);
                break;
            }
            case SPOTIFY: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                canvas.drawCircle(12, 12, 8.4f, paint);
                paint.setStrokeWidth(1.4f);
                Path p = new Path();
                p.moveTo(7.7f, 9.4f);
                p.rCubicTo(3f, -.8f, 6.1f, -.5f, 8.6f, .8f);
                p.moveTo(8.2f, 12.4f);
                p.rCubicTo(2.4f, -.6f, 4.9f, -.3f, 6.9f, .8f);
                p.moveTo(8.7f, 15.2f);
                p.rCubicTo(1.8f, -.4f, 3.6f, -.2f, 5.1f, .6f);
                canvas.drawPath(p, paint);
                break;
            }
            case TWITCH: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                Path p = new Path();
                p.moveTo(5.5f, 4.5f);
                p.lineTo(18.5f, 4.5f);
                p.lineTo(18.5f, 13.9f);
                p.lineTo(14.9f, 17.5f);
                p.lineTo(11.8f, 17.5f);
                p.lineTo(9.1f, 20);
                p.lineTo(9.1f, 17.5f);
                p.lineTo(5.5f, 17.5f);
                p.close();
                canvas.drawPath(p, paint);
                paint.setStrokeWidth(1.4f);
                canvas.drawLine(10.5f, 8.5f, 10.5f, 12.5f, paint);
                canvas.drawLine(15f, 8.5f, 15f, 12.5f, paint);
                break;
            }
            case BROWSER: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                canvas.drawCircle(12, 12, 8.4f, paint);
                paint.setStrokeWidth(1.3f);
                canvas.drawLine(3.8f, 12, 20.2f, 12, paint);
                Path p = new Path();
                p.moveTo(12, 3.6f);
                p.cubicTo(14.2f, 5.9f, 15.3f, 8.8f, 15.3f, 12);
                p.cubicTo(15.3f, 15.2f, 14.2f, 18.1f, 12, 20.4f);
                p.cubicTo(9.8f, 18.1f, 8.7f, 15.2f, 8.7f, 12);
                p.cubicTo(8.7f, 8.8f, 9.8f, 5.9f, 12, 3.6f);
                p.close();
                canvas.drawPath(p, paint);
                break;
            }
            case PRIME: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.6f);
                Path smile = new Path();
                smile.moveTo(4.8f, 11.4f);
                smile.cubicTo(9f, 17.2f, 15.6f, 17.4f, 18.4f, 13f);
                canvas.drawPath(smile, paint);
                paint.setStyle(Paint.Style.FILL);
                Path arrow = new Path();
                arrow.moveTo(18.4f, 13.2f);
                arrow.cubicTo(19.4f, 12.3f, 19.8f, 10.8f, 19.1f, 9.6f);
                arrow.cubicTo(18.7f, 9f, 18f, 8.8f, 17.4f, 9.2f);
                arrow.cubicTo(18.2f, 10.2f, 18.6f, 11.4f, 18.4f, 13.2f);
                arrow.close();
                canvas.drawPath(arrow, paint);
                break;
            }
            default: {
                paint.setStyle(Paint.Style.FILL);
                for (int y = 0; y < 3; y++) {
                    for (int x = 0; x < 3; x++) {
                        canvas.drawCircle(6.5f + x * 5.5f, 6.5f + y * 5.5f, 1.3f, paint);
                    }
                }
                break;
            }
        }
    }

    private int container() {
        switch (kind) {
            case WHOLPHIN: return 0xFF2E6FA8;
            case YOUTUBE: return 0xFFFF0033;
            case SPOTIFY: return 0xFF1DB954;
            case TWITCH: return 0xFF9146FF;
            case BROWSER: return 0xFF2D7FF9;
            case PRIME: return 0xFF00A8E1;
            case APPS: return 0xFFE5E5EA;
            default: return 0xFF2A323C;
        }
    }

    private int glyphColor() {
        switch (kind) {
            case SPOTIFY: return 0xFF07130B;
            case TWITCH: return 0xFFF7F4FF;
            case APPS: return 0xFF1C1C1E;
            default: return 0xFFF4F8FC;
        }
    }

    private int ghostColor() {
        switch (kind) {
            case WHOLPHIN: return 0xFF4D8BC4;
            case YOUTUBE: return 0xFFFF4D6D;
            case SPOTIFY: return 0xFF1DB954;
            case TWITCH: return 0xFF9146FF;
            case BROWSER: return 0xFF2D7FF9;
            case PRIME: return 0xFF4CC3F0;
            default: return 0xFFBFD8E6;
        }
    }
}

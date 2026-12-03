package com.projectorhome;

import android.content.Context;
import android.graphics.Typeface;

final class Ui {
    static final int BG = 0xFF070A0E;
    static final int BONE = 0xFFEEF4F8;
    static final int MUTED = 0xFF93A6B2;
    static final int ACCENT = 0xFFBFD8E6;
    static final int AMBIENT = 0xFF2E5F8A;

    interface Glow { void set(int color); }

    private static final Typeface[] MANROPE = new Typeface[4];
    private static Typeface serif;

    private Ui() { }

    static Typeface font(Context context, int weight) {
        int index = weight <= 400 ? 0 : weight <= 500 ? 1 : weight <= 600 ? 2 : 3;
        if (MANROPE[index] == null) {
            MANROPE[index] = build(context, "fonts/manrope_" + (400 + index * 100) + ".ttf",
                    index >= 2 ? Typeface.BOLD : Typeface.NORMAL);
        }
        return MANROPE[index];
    }

    static Typeface serif(Context context) {
        if (serif == null) serif = build(context, "fonts/instrumentserif.ttf", Typeface.NORMAL);
        return serif;
    }

    private static Typeface build(Context context, String asset, int fallbackStyle) {
        try {
            return new Typeface.Builder(context.getAssets(), asset).build();
        } catch (Throwable ignored) {
            return Typeface.create("sans-serif", fallbackStyle);
        }
    }
}

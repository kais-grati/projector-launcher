package com.projectorhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

public class PerfWidget extends LinearLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;
    private static final int ACCENT = Ui.ACCENT;

    private final Metric cpu, memory, swap;
    private long lastTotal, lastIdle;
    private boolean cpuLogged;

    public PerfWidget(Context context) {
        super(context);
        setOrientation(VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x0AFFFFFF);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x17EEF4F8);
        setBackground(bg);
        setPadding(dp(16), dp(12), dp(16), dp(14));

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.BOTTOM);
        head.addView(text("System", 8.8f, 0xCCEEF4F8, 600),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text("Live", 5.8f, MUTED, 500));
        addView(head);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        addView(row, rlp);

        cpu = new Metric(context, "CPU");
        memory = new Metric(context, "Memory");
        swap = new Metric(context, "Swap");
        add(row, cpu.view, 0);
        add(row, memory.view, dp(16));
        add(row, swap.view, dp(16));
    }

    private void add(LinearLayout row, View view, int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = leftMargin;
        row.addView(view, lp);
    }

    public void refresh() {
        readCpu();
        readMemory();
    }

    private void readCpu() {
        String frequency = "—";
        String maxLabel = "current clock";
        float frequencyPart = 0f;
        try (BufferedReader f = new BufferedReader(new FileReader(
                "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"))) {
            long khz = Long.parseLong(f.readLine().trim());
            long maxKhz = khz;
            try (BufferedReader m = new BufferedReader(new FileReader(
                    "/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq"))) {
                maxKhz = Long.parseLong(m.readLine().trim());
            } catch (Exception ignored) { }
            frequency = String.format(Locale.US, "%.2f GHz", khz / 1_000_000f);
            if (maxKhz > 0) {
                frequencyPart = Math.min(1f, khz / (float) maxKhz);
                maxLabel = String.format(Locale.US, "of %.2f GHz", maxKhz / 1_000_000f);
            }
        } catch (Exception ignored) { }

        float usage = -1f;
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/stat"))) {
            String[] parts = reader.readLine().trim().split("\\s+");
            long total = 0, idle = 0;
            for (int i = 1; i < parts.length; i++) {
                long value = Long.parseLong(parts[i]);
                total += value;
                if (i == 4 || i == 5) idle += value;
            }
            if (lastTotal == 0 || total <= lastTotal) {
                usage = total > 0 ? 1f - (float) idle / total : 0f;
            } else {
                usage = 1f - (float) (idle - lastIdle) / (total - lastTotal);
            }
            lastTotal = total;
            lastIdle = idle;
            usage = Math.max(0f, Math.min(1f, usage));
        } catch (Exception e) {
            if (!cpuLogged) {
                cpuLogged = true;
                android.util.Log.d("PerfWidget", "cpu stat: " + e);
            }
        }

        if (usage < 0f) {
            if (frequencyPart > 0f) cpu.set(frequency, maxLabel, frequencyPart);
            else cpu.set("—", "unavailable", 0f);
            return;
        }
        cpu.set(Math.round(usage * 100) + "%", frequency, usage);
    }

    private void readMemory() {
        long total = 0, available = 0, swapTotal = 0, swapFree = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length < 2) continue;
                long value = Long.parseLong(parts[1]);
                switch (parts[0]) {
                    case "MemTotal:": total = value; break;
                    case "MemAvailable:": available = value; break;
                    case "SwapTotal:": swapTotal = value; break;
                    case "SwapFree:": swapFree = value; break;
                    default: break;
                }
            }
        } catch (Exception ignored) {
            return;
        }
        if (total > 0) {
            long used = Math.max(0, total - available);
            float fraction = Math.min(1f, used / (float) total);
            memory.set(Math.round(fraction * 100) + "%",
                    String.format(Locale.US, "%.2f / %.2f GB",
                            used / 1048576f, total / 1048576f), fraction);
        }
        if (swapTotal > 0) {
            long used = Math.max(0, swapTotal - swapFree);
            float fraction = Math.min(1f, used / (float) swapTotal);
            swap.set(Math.round(fraction * 100) + "%",
                    String.format(Locale.US, "%d / %d MB",
                            used / 1024, swapTotal / 1024), fraction);
        } else {
            swap.set("—", "off", 0f);
        }
    }

    private TextView text(String value, float size, int color, int weight) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTypeface(Ui.font(getContext(), weight));
        return view;
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private final class Metric {
        final LinearLayout view;
        final TextView value, sub;
        final Meter meter;

        Metric(Context context, String label) {
            view = new LinearLayout(context);
            view.setOrientation(VERTICAL);

            view.addView(text(label, 6.5f, MUTED, 600));
            value = text("—", 16f, BONE, 600);
            value.setIncludeFontPadding(false);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.topMargin = dp(3);
            view.addView(value, vlp);
            sub = text("", 5.8f, MUTED, 400);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(2);
            view.addView(sub, slp);
            meter = new Meter(context);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
            mlp.topMargin = dp(6);
            view.addView(meter, mlp);
        }

        void set(String valueText, String subText, float fraction) {
            value.setText(valueText);
            sub.setText(subText);
            meter.setFraction(fraction);
        }
    }

    private final class Meter extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float fraction;

        Meter(Context context) {
            super(context);
            track.setColor(0x1AEEF4F8);
            fill.setColor(ACCENT);
        }

        void setFraction(float value) {
            fraction = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float h = getHeight(), w = getWidth(), r = h / 2f;
            canvas.drawRoundRect(0, 0, w, h, r, r, track);
            if (fraction > 0f) {
                canvas.drawRoundRect(0, 0, Math.max(h, w * fraction), h, r, r, fill);
            }
        }
    }
}

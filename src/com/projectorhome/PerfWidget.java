package com.projectorhome;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

/**
 * Compact glass system pill. The full metric card was too heavy for the app deck.
 */
public class PerfWidget extends LinearLayout {
    private static final int BONE = Ui.BONE;
    private static final int MUTED = Ui.MUTED;

    private final TextView cpuValue, memoryValue, swapValue;

    public PerfWidget(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(14), dp(7), dp(17), dp(7));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x0FFFFFFF);
        bg.setCornerRadius(dp(99));
        bg.setStroke(dp(1), 0x1AFFFFFF);
        setBackground(bg);
        setElevation(dp(2));

        TextView title = text("System", 8.8f, 0xB3EEF4F8, 600);
        addView(title);

        ViewDot dot = new ViewDot(context);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(4), dp(4));
        dlp.leftMargin = dp(7);
        addView(dot, dlp);

        cpuValue = text("\u2014", 8.8f, BONE, 500);
        memoryValue = text("\u2014", 8.8f, BONE, 500);
        swapValue = text("\u2014", 8.8f, BONE, 500);
        addSeparator();
        addMetric("CPU", cpuValue);
        addSeparator();
        addMetric("MEM", memoryValue);
        addSeparator();
        addMetric("SWAP", swapValue);

        refresh();
    }

    private void addMetric(String label, TextView value) {
        LinearLayout group = new LinearLayout(getContext());
        group.setOrientation(HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.addView(text(label, 6.5f, MUTED, 600));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = dp(4);
        group.addView(value, vlp);
        addView(group);
    }

    private void addSeparator() {
        TextView sep = new TextView(getContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(11));
        lp.leftMargin = dp(10);
        lp.rightMargin = dp(10);
        addView(sep, lp);
        sep.setBackgroundColor(0x1AFFFFFF);
    }

    private TextView text(String value, float size, int color, int weight) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTypeface(Ui.font(getContext(), weight));
        view.setSingleLine(true);
        view.setIncludeFontPadding(false);
        return view;
    }

    public void refresh() {
        readCpu();
        readMemory();
    }

    private void readCpu() {
        String frequency = "\u2014";
        try (BufferedReader f = new BufferedReader(new FileReader(
                "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"))) {
            long khz = Long.parseLong(f.readLine().trim());
            frequency = String.format(Locale.US, "%.2f GHz", khz / 1_000_000f);
        } catch (Exception ignored) { }
        cpuValue.setText(frequency);
    }

    private void readMemory() {
        long total = 0;
        long available = 0;
        long swapTotal = 0;
        long swapFree = 0;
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
            memoryValue.setText(Math.round(used * 100f / total) + "%");
        }
        if (swapTotal > 0) {
            long used = Math.max(0, swapTotal - swapFree);
            swapValue.setText(Math.round(used * 100f / swapTotal) + "%");
        } else {
            swapValue.setText("\u2014");
        }
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private static class ViewDot extends android.view.View {
        ViewDot(Context c) {
            super(c);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(0xFF30D158);
            setBackground(d);
        }
    }
}

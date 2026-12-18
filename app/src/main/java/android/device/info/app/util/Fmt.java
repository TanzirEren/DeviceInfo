package android.device.info.app.util;

import android.content.Context;
import android.text.format.Formatter;

import java.util.Locale;

public final class Fmt {
    private Fmt() {}

    public static String size(Context c, long bytes) {
        return Formatter.formatFileSize(c, Math.max(0, bytes));
    }

    public static String pct(float f) {
        return Math.round(f * 100f) + "%";
    }

    public static String duration(long ms) {
        long s = ms / 1000;
        long d = s / 86400;
        long h = (s % 86400) / 3600;
        long m = (s % 3600) / 60;
        if (d > 0) return String.format(Locale.US, "%dd %dh %dm", d, h, m);
        if (h > 0) return String.format(Locale.US, "%dh %dm %ds", h, m, s % 60);
        return String.format(Locale.US, "%dm %ds", m, s % 60);
    }

    public static String mhz(long khz) {
        if (khz <= 0) return "n/a";
        if (khz >= 1000000) return String.format(Locale.US, "%.2f GHz", khz / 1000000f);
        return (khz / 1000) + " MHz";
    }

    public static String f1(float v) {
        return String.format(Locale.US, "%.1f", v);
    }
}

package com.doneysflow.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;

public class ThemeEngine {
    private static final String PREFS = "doneys_flow_prefs";
    private static final String KEY_THEME = "theme_index";

    public static class Palette {
        public final String name;
        public final int bg;
        public final int card;
        public final int border;
        public final int inputBg;
        public final int inputBorder;
        public final int accent;
        public final int accent2;
        public final int text;
        public final int subtext;
        public final int muted;
        public final int err;
        public final int ok;
        public final boolean isLight;

        public Palette(String name, String bg, String card, String border,
                       String inputBg, String inputBorder, String accent, String accent2,
                       String text, String subtext, String muted, boolean isLight) {
            this.name = name;
            this.bg = Color.parseColor(bg);
            this.card = Color.parseColor(card);
            this.border = Color.parseColor(border);
            this.inputBg = Color.parseColor(inputBg);
            this.inputBorder = Color.parseColor(inputBorder);
            this.accent = Color.parseColor(accent);
            this.accent2 = Color.parseColor(accent2);
            this.text = Color.parseColor(text);
            this.subtext = Color.parseColor(subtext);
            this.muted = Color.parseColor(muted);
            this.err = Color.parseColor(isLight ? "#DC2626" : "#F87171");
            this.ok = Color.parseColor(isLight ? "#059669" : "#34D399");
            this.isLight = isLight;
        }
    }

    public static final Palette[] THEMES = new Palette[]{
            new Palette("Midnight Flow", "#090D16", "#111827", "#1F2D45",
                    "#0B1220", "#25334D", "#38BDF8", "#2563EB",
                    "#F8FAFC", "#94A3B8", "#64748B", false),
            new Palette("Clean Light", "#F1F5F9", "#FFFFFF", "#CBD5E1",
                    "#F8FAFC", "#CBD5E1", "#0284C7", "#2563EB",
                    "#0F172A", "#475569", "#64748B", true),
            new Palette("Emerald Luxe", "#061512", "#0D241F", "#1A3D34",
                    "#081B17", "#1F4B40", "#34D399", "#059669",
                    "#ECFDF5", "#94B8AE", "#5F857B", false),
            new Palette("Royal Amethyst", "#0F0A1A", "#1A122B", "#312252",
                    "#130D21", "#3B2863", "#C084FC", "#7C3AED",
                    "#FAF5FF", "#B5A4D4", "#7E6BA3", false),
            new Palette("Sunset Carbon", "#14100E", "#211A16", "#3B2E26",
                    "#191411", "#4A3A30", "#FBBF24", "#EA580C",
                    "#FFFBEB", "#C7B299", "#8F7B66", false)
    };

    public static int getIndex(Context ctx) {
        int idx = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_THEME, 0);
        if (idx < 0 || idx >= THEMES.length) return 0;
        return idx;
    }

    public static void setIndex(Context ctx, int idx) {
        if (idx < 0 || idx >= THEMES.length) idx = 0;
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_THEME, idx).apply();
    }

    public static Palette current(Context ctx) {
        return THEMES[getIndex(ctx)];
    }

    @SuppressWarnings("deprecation")
    public static void applySystemBars(Activity act) {
        Palette p = current(act);
        Window w = act.getWindow();
        if (w == null) return;
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        View decor = w.getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = w.getInsetsController();
            if (ctrl != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(p.isLight ? mask : 0, mask);
            }
        } else if (decor != null) {
            int flags = decor.getSystemUiVisibility();
            if (p.isLight) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }
}

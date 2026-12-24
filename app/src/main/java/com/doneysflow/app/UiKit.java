package com.doneysflow.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class UiKit {
    public static final int COL_BG = Color.parseColor("#090D16");
    public static final int COL_CARD = Color.parseColor("#111827");
    public static final int COL_BORDER = Color.parseColor("#1F2D45");
    public static final int COL_INPUT_BG = Color.parseColor("#0B1220");
    public static final int COL_INPUT_BORDER = Color.parseColor("#25334D");
    public static final int COL_CYAN = Color.parseColor("#38BDF8");
    public static final int COL_BLUE = Color.parseColor("#2563EB");
    public static final int COL_TEXT = Color.parseColor("#F8FAFC");
    public static final int COL_SUBTEXT = Color.parseColor("#94A3B8");
    public static final int COL_MUTED = Color.parseColor("#64748B");
    public static final int COL_ERR = Color.parseColor("#F87171");
    public static final int COL_OK = Color.parseColor("#34D399");

    public static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable roundedRect(int fill, int stroke, int strokePx, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            gd.setStroke(strokePx, stroke);
        }
        return gd;
    }

    public static TextView label(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(COL_SUBTEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static EditText input(Context ctx, String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#475569"));
        et.setTextColor(COL_TEXT);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        et.setInputType(inputType);
        et.setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13));
        et.setBackground(roundedRect(COL_INPUT_BG, COL_INPUT_BORDER, dp(ctx, 1), dp(ctx, 14)));
        return et;
    }

    public static Button primaryButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#0EA5E9"), COL_BLUE});
        bg.setCornerRadius(dp(ctx, 14));
        b.setBackground(bg);
        b.setElevation(dp(ctx, 4));
        return b;
    }

    public static TextView tabItem(Context ctx, String label) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    public static void styleTab(Context ctx, TextView tv, boolean active) {
        if (active) {
            tv.setTextColor(Color.WHITE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{Color.parseColor("#0EA5E9"), COL_BLUE});
            bg.setCornerRadius(dp(ctx, 11));
            tv.setBackground(bg);
        } else {
            tv.setTextColor(COL_SUBTEXT);
            tv.setBackground(null);
        }
    }

    public static LinearLayout.LayoutParams fullWidthLp(Context ctx, int bottomMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, bottomMarginDp);
        return lp;
    }

    public static void applySafeInsets(View target) {
        target.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top;
                int bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sys = insets.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                    top = sys.top;
                    bottom = sys.bottom;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(0, top, 0, bottom);
                return insets;
            }
        });
    }
}

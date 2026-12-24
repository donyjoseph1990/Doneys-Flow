package com.doneysflow.app;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class UiKit {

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
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(p.subtext);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static EditText input(Context ctx, String hint, int inputType) {
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(p.muted);
        et.setTextColor(p.text);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        et.setInputType(inputType);
        et.setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13));
        et.setBackground(roundedRect(p.inputBg, p.inputBorder, dp(ctx, 1), dp(ctx, 14)));
        return et;
    }

    public static Button primaryButton(Context ctx, String text) {
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{p.accent, p.accent2});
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
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        if (active) {
            tv.setTextColor(Color.WHITE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{p.accent, p.accent2});
            bg.setCornerRadius(dp(ctx, 11));
            tv.setBackground(bg);
        } else {
            tv.setTextColor(p.subtext);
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

    @SuppressWarnings("deprecation")
    public static void enableDialogKeyboardScroll(AlertDialog dlg, ScrollView sv) {
        if (sv != null) {
            sv.setSmoothScrollingEnabled(true);
            sv.setNestedScrollingEnabled(true);
            sv.setClipToPadding(false);
        }
        Window w = dlg != null ? dlg.getWindow() : null;
        if (w == null) return;
        w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);

        if (Build.VERSION.SDK_INT >= 30) {
            final View decor = w.getDecorView();
            if (decor != null) {
                final int baseL = decor.getPaddingLeft();
                final int baseT = decor.getPaddingTop();
                final int baseR = decor.getPaddingRight();
                final int baseB = decor.getPaddingBottom();
                decor.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                    @Override
                    public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                        android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                        v.setPadding(baseL, baseT, baseR, baseB + ime.bottom);
                        return insets;
                    }
                });
                decor.requestApplyInsets();
            }
        }
    }

    public static class ProfileIconView extends View {
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bodyRect = new RectF();

        public ProfileIconView(Context ctx) {
            super(ctx);
            ThemeEngine.Palette p = ThemeEngine.current(ctx);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(ctx, 2));
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setColor(p.accent);
            setBackground(roundedRect(p.card, p.border, dp(ctx, 1), dp(ctx, 22)));
            setClickable(true);
            setFocusable(true);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f;
            float headR = w * 0.145f;
            float headY = h * 0.36f;
            c.drawCircle(cx, headY, headR, strokePaint);
            float bw = w * 0.27f;
            bodyRect.set(cx - bw, h * 0.55f, cx + bw, h * 0.92f);
            c.drawArc(bodyRect, 180f, 180f, false, strokePaint);
        }
    }
}

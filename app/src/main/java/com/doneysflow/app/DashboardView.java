package com.doneysflow.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class DashboardView {
    public interface Listener {
        void onOpenProfile();
    }

    public View build(final Context ctx, final UserDb db, boolean showWelcomeAnim, final Listener listener) {
        final ThemeEngine.Palette p = ThemeEngine.current(ctx);
        final String userName = db.getSessionName();
        final String greetText = "Welcome, " + userName;

        final FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(p.bg);
        root.setClipChildren(false);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 16), UiKit.dp(ctx, 20), UiKit.dp(ctx, 28));
        scroll.addView(body);

        LinearLayout topBar = new LinearLayout(ctx);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.TOP);
        body.addView(topBar, UiKit.fullWidthLp(ctx, 20));

        LinearLayout leftCol = new LinearLayout(ctx);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        topBar.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FlowLogoView flowLogo = new FlowLogoView(ctx);
        leftCol.addView(flowLogo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvTagline = new TextView(ctx);
        tvTagline.setText("SALES ASSISTANT");
        tvTagline.setTextColor(p.subtext);
        tvTagline.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTagline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvTagline.setLetterSpacing(0.24f);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = UiKit.dp(ctx, 1);
        leftCol.addView(tvTagline, tagLp);

        final TextView tvGreeting = new TextView(ctx);
        tvGreeting.setText(greetText);
        tvGreeting.setTextColor(p.accent);
        tvGreeting.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvGreeting.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        tvGreeting.setSingleLine(true);
        tvGreeting.setEllipsize(TextUtils.TruncateAt.END);
        if (showWelcomeAnim) {
            tvGreeting.setAlpha(0f);
        }
        LinearLayout.LayoutParams grLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        grLp.topMargin = UiKit.dp(ctx, 8);
        leftCol.addView(tvGreeting, grLp);

        UiKit.ProfileIconView btnProfile = new UiKit.ProfileIconView(ctx);
        int iconSz = UiKit.dp(ctx, 44);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
        iconLp.leftMargin = UiKit.dp(ctx, 12);
        iconLp.topMargin = UiKit.dp(ctx, 2);
        btnProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenProfile();
            }
        });
        topBar.addView(btnProfile, iconLp);

        body.addView(statRow(ctx, "Total Enquiries", "0", "Due Follow-Ups", "0"), UiKit.fullWidthLp(ctx, 12));
        body.addView(statRow(ctx, "Test Drives", "0", "Home / F2F Meets", "0"), UiKit.fullWidthLp(ctx, 12));

        if (showWelcomeAnim) {
            playWelcomeFlyToHeader(ctx, root, tvGreeting, greetText);
        }
        return root;
    }

    private LinearLayout statRow(Context ctx, String t1, String v1, String t2, String v2) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.rightMargin = UiKit.dp(ctx, 6);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightLp.leftMargin = UiKit.dp(ctx, 6);
        row.addView(statCard(ctx, t1, v1), leftLp);
        row.addView(statCard(ctx, t2, v2), rightLp);
        return row;
    }

    private LinearLayout statCard(Context ctx, String label, String value) {
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(ctx, 1), UiKit.dp(ctx, 16)));

        TextView tvVal = new TextView(ctx);
        tvVal.setText(value);
        tvVal.setTextColor(p.text);
        tvVal.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        card.addView(tvVal);

        TextView tvLab = new TextView(ctx);
        tvLab.setText(label);
        tvLab.setTextColor(p.subtext);
        tvLab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 4);
        card.addView(tvLab, lp);
        return card;
    }

    private void playWelcomeFlyToHeader(final Context ctx, final FrameLayout root,
                                        final TextView targetGreeting, String greetText) {
        final ThemeEngine.Palette p = ThemeEngine.current(ctx);

        final FrameLayout overlay = new FrameLayout(ctx);
        overlay.setClickable(true);
        overlay.setClipChildren(false);

        final View scrim = new View(ctx);
        int scrimColor = Color.argb(235, Color.red(p.bg), Color.green(p.bg), Color.blue(p.bg));
        scrim.setBackgroundColor(scrimColor);
        scrim.setAlpha(0f);
        overlay.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout center = new LinearLayout(ctx);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setClipChildren(false);
        center.setClipToPadding(false);
        overlay.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        final TextView tvAnim = new TextView(ctx);
        tvAnim.setText(greetText);
        tvAnim.setTextColor(p.accent);
        tvAnim.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvAnim.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        tvAnim.setSingleLine(true);
        tvAnim.setEllipsize(TextUtils.TruncateAt.END);
        tvAnim.setGravity(Gravity.CENTER);
        tvAnim.setAlpha(0f);
        tvAnim.setScaleX(0.84f);
        tvAnim.setScaleY(0.84f);
        final float startY = (float) UiKit.dp(ctx, 20);
        tvAnim.setTranslationY(startY);
        center.addView(tvAnim, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final View glowLine = new View(ctx);
        GradientDrawable lineBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.TRANSPARENT, p.accent, p.accent2, Color.TRANSPARENT});
        lineBg.setCornerRadius(UiKit.dp(ctx, 2));
        glowLine.setBackground(lineBg);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 150), UiKit.dp(ctx, 3));
        lineLp.topMargin = UiKit.dp(ctx, 12);
        glowLine.setScaleX(0f);
        center.addView(glowLine, lineLp);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AnimatorSet enter = new AnimatorSet();
        enter.playTogether(
                ObjectAnimator.ofFloat(scrim, "alpha", 0f, 1f).setDuration(380L),
                ObjectAnimator.ofFloat(tvAnim, "alpha", 0f, 1f).setDuration(480L),
                ObjectAnimator.ofFloat(tvAnim, "scaleX", 0.84f, 1f).setDuration(520L),
                ObjectAnimator.ofFloat(tvAnim, "scaleY", 0.84f, 1f).setDuration(520L),
                ObjectAnimator.ofFloat(tvAnim, "translationY", startY, 0f).setDuration(520L),
                ObjectAnimator.ofFloat(glowLine, "scaleX", 0f, 1f).setDuration(560L)
        );
        enter.setInterpolator(new DecelerateInterpolator(2f));

        AnimatorSet hold = new AnimatorSet();
        hold.playTogether(ObjectAnimator.ofFloat(tvAnim, "alpha", 1f, 1f).setDuration(850L));

        AnimatorSet introAndHold = new AnimatorSet();
        introAndHold.playSequentially(enter, hold);
        introAndHold.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                int[] fromLoc = new int[2];
                int[] toLoc = new int[2];
                tvAnim.getLocationInWindow(fromLoc);
                targetGreeting.getLocationInWindow(toLoc);

                tvAnim.setPivotX(0f);
                tvAnim.setPivotY(0f);

                float scale = 15.5f / 28f;
                float dx = (float) (toLoc[0] - fromLoc[0]);
                float dy = (float) (toLoc[1] - fromLoc[1]);

                AnimatorSet fly = new AnimatorSet();
                fly.playTogether(
                        ObjectAnimator.ofFloat(tvAnim, "translationX", 0f, dx).setDuration(620L),
                        ObjectAnimator.ofFloat(tvAnim, "translationY", 0f, dy).setDuration(620L),
                        ObjectAnimator.ofFloat(tvAnim, "scaleX", 1f, scale).setDuration(620L),
                        ObjectAnimator.ofFloat(tvAnim, "scaleY", 1f, scale).setDuration(620L),
                        ObjectAnimator.ofFloat(glowLine, "alpha", 1f, 0f).setDuration(260L),
                        ObjectAnimator.ofFloat(scrim, "alpha", 1f, 0f).setDuration(520L)
                );
                fly.setInterpolator(new DecelerateInterpolator(2f));
                fly.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator a) {
                        targetGreeting.setAlpha(1f);
                        overlay.setVisibility(View.GONE);
                        root.removeView(overlay);
                    }
                });
                fly.start();
            }
        });
        introAndHold.start();
    }
}

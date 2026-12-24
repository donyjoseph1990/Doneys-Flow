package com.doneysflow.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
        void onLogout();
    }

    public View build(final Context ctx, final UserDb db, boolean showWelcomeAnim, final Listener listener) {
        final String userName = db.getSessionName();
        final String userPhone = db.getSessionPhone();
        final String userEmail = db.getSessionEmail();

        final FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(UiKit.COL_BG);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 20), UiKit.dp(ctx, 20), UiKit.dp(ctx, 28));
        scroll.addView(body);

        LinearLayout topBar = new LinearLayout(ctx);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(topBar, UiKit.fullWidthLp(ctx, 20));

        LinearLayout titleCol = new LinearLayout(ctx);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvBrand = new TextView(ctx);
        tvBrand.setText("Doney's Flow");
        tvBrand.setTextColor(UiKit.COL_TEXT);
        tvBrand.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvBrand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        titleCol.addView(tvBrand);

        TextView tvUser = new TextView(ctx);
        tvUser.setText(userName + " • Dashboard");
        tvUser.setTextColor(UiKit.COL_CYAN);
        tvUser.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        titleCol.addView(tvUser);

        TextView btnLogout = new TextView(ctx);
        btnLogout.setText("Logout");
        btnLogout.setTextColor(UiKit.COL_SUBTEXT);
        btnLogout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        btnLogout.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnLogout.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 8), UiKit.dp(ctx, 14), UiKit.dp(ctx, 8));
        btnLogout.setBackground(UiKit.roundedRect(UiKit.COL_CARD, UiKit.COL_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 12)));
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onLogout();
            }
        });
        topBar.addView(btnLogout);

        body.addView(statRow(ctx, "Total Enquiries", "0", "Due Follow-Ups", "0"), UiKit.fullWidthLp(ctx, 12));
        body.addView(statRow(ctx, "Test Drives", "0", "Home / F2F Meets", "0"), UiKit.fullWidthLp(ctx, 20));

        LinearLayout profileCard = new LinearLayout(ctx);
        profileCard.setOrientation(LinearLayout.VERTICAL);
        profileCard.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 18), UiKit.dp(ctx, 18), UiKit.dp(ctx, 18));
        profileCard.setBackground(UiKit.roundedRect(UiKit.COL_CARD, UiKit.COL_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 18)));
        body.addView(profileCard, UiKit.fullWidthLp(ctx, 0));

        TextView badge = new TextView(ctx);
        badge.setText("● ACCOUNT ACTIVE");
        badge.setTextColor(UiKit.COL_OK);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setLetterSpacing(0.12f);
        profileCard.addView(badge);

        TextView tvPhone = new TextView(ctx);
        tvPhone.setText("Phone: " + userPhone);
        tvPhone.setTextColor(UiKit.COL_TEXT);
        tvPhone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        LinearLayout.LayoutParams pLp = UiKit.fullWidthLp(ctx, 4);
        pLp.topMargin = UiKit.dp(ctx, 10);
        profileCard.addView(tvPhone, pLp);

        TextView tvEmail = new TextView(ctx);
        tvEmail.setText("Email: " + userEmail);
        tvEmail.setTextColor(UiKit.COL_SUBTEXT);
        tvEmail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        profileCard.addView(tvEmail, UiKit.fullWidthLp(ctx, 0));

        if (showWelcomeAnim) {
            playWelcomeCenterOverlay(ctx, root, userName);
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
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16));
        card.setBackground(UiKit.roundedRect(UiKit.COL_CARD, UiKit.COL_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 16)));

        TextView tvVal = new TextView(ctx);
        tvVal.setText(value);
        tvVal.setTextColor(UiKit.COL_TEXT);
        tvVal.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        card.addView(tvVal);

        TextView tvLab = new TextView(ctx);
        tvLab.setText(label);
        tvLab.setTextColor(UiKit.COL_SUBTEXT);
        tvLab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(ctx, 4);
        card.addView(tvLab, lp);
        return card;
    }

    private void playWelcomeCenterOverlay(Context ctx, final FrameLayout root, String userName) {
        final FrameLayout overlay = new FrameLayout(ctx);
        overlay.setBackgroundColor(Color.parseColor("#E6090D16"));
        overlay.setClickable(true);
        overlay.setAlpha(0f);

        LinearLayout center = new LinearLayout(ctx);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setPadding(UiKit.dp(ctx, 28), UiKit.dp(ctx, 28), UiKit.dp(ctx, 28), UiKit.dp(ctx, 28));
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(center, cLp);

        TextView tvSmall = new TextView(ctx);
        tvSmall.setText("DONEY'S FLOW");
        tvSmall.setTextColor(UiKit.COL_CYAN);
        tvSmall.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvSmall.setLetterSpacing(0.35f);
        tvSmall.setGravity(Gravity.CENTER);
        center.addView(tvSmall);

        TextView tvName = new TextView(ctx);
        tvName.setText("Welcome " + userName);
        tvName.setTextColor(UiKit.COL_TEXT);
        tvName.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f);
        tvName.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nLp.topMargin = UiKit.dp(ctx, 8);
        center.addView(tvName, nLp);

        View glowLine = new View(ctx);
        GradientDrawable lineBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.TRANSPARENT, UiKit.COL_CYAN, UiKit.COL_BLUE, Color.TRANSPARENT});
        lineBg.setCornerRadius(UiKit.dp(ctx, 2));
        glowLine.setBackground(lineBg);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 150), UiKit.dp(ctx, 3));
        lineLp.topMargin = UiKit.dp(ctx, 14);
        glowLine.setScaleX(0f);
        center.addView(glowLine, lineLp);

        float startY = (float) UiKit.dp(ctx, 22);
        float endY = (float) -UiKit.dp(ctx, 16);
        center.setScaleX(0.85f);
        center.setScaleY(0.85f);
        center.setTranslationY(startY);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AnimatorSet enter = new AnimatorSet();
        enter.playTogether(
                ObjectAnimator.ofFloat(overlay, "alpha", 0f, 1f).setDuration(420L),
                ObjectAnimator.ofFloat(center, "scaleX", 0.85f, 1f).setDuration(550L),
                ObjectAnimator.ofFloat(center, "scaleY", 0.85f, 1f).setDuration(550L),
                ObjectAnimator.ofFloat(center, "translationY", startY, 0f).setDuration(550L),
                ObjectAnimator.ofFloat(glowLine, "scaleX", 0f, 1f).setDuration(600L)
        );
        enter.setInterpolator(new DecelerateInterpolator(2f));

        AnimatorSet hold = new AnimatorSet();
        hold.playTogether(ObjectAnimator.ofFloat(center, "alpha", 1f, 1f).setDuration(1100L));

        AnimatorSet exit = new AnimatorSet();
        exit.playTogether(
                ObjectAnimator.ofFloat(center, "scaleX", 1f, 1.07f).setDuration(450L),
                ObjectAnimator.ofFloat(center, "scaleY", 1f, 1.07f).setDuration(450L),
                ObjectAnimator.ofFloat(center, "translationY", 0f, endY).setDuration(450L),
                ObjectAnimator.ofFloat(overlay, "alpha", 1f, 0f).setDuration(450L)
        );

        AnimatorSet seq = new AnimatorSet();
        seq.playSequentially(enter, hold, exit);
        seq.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                overlay.setVisibility(View.GONE);
                root.removeView(overlay);
            }
        });
        seq.start();
    }
}

package com.doneysflow.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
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
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class DashboardView {
    public interface Listener {
        void onOpenProfile();
        void onOpenEnquiries(String filter);
        void onDataChanged();
        void onManualSync();
    }

    public View build(final Activity act, final UserDb db, final EnquiryStore store,
                      final CatalogStore catalog, boolean showWelcomeAnim, final Listener listener) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final String userName = db.getSessionName();
        final String greetText = "Welcome, " + userName;

        List<Enquiry> all = store.getAll();
        int total = all.size();
        int dueOverdue = 0;
        int tdYes = 0;
        int f2fYes = 0;
        List<Enquiry> priority = new ArrayList<>();
        for (Enquiry e : all) {
            String dk = EnquiryStore.dueKind(e);
            if ("overdue".equals(dk) || "today".equals(dk)) {
                dueOverdue++;
                priority.add(e);
            }
            if (e.testDrive) tdYes++;
            if (e.homeMeet) f2fYes++;
        }
        EnquiryViews.sortByNextDate(priority);

        final FrameLayout root = new FrameLayout(act);
        root.setBackgroundColor(p.bg);
        root.setClipChildren(false);

        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 16), UiKit.dp(act, 16), UiKit.dp(act, 24));
        scroll.addView(body);

        LinearLayout topBar = new LinearLayout(act);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.TOP);
        body.addView(topBar, UiKit.fullWidthLp(act, 16));


        LinearLayout adSlot = new LinearLayout(act);
        adSlot.setOrientation(LinearLayout.VERTICAL);
        adSlot.setVisibility(View.GONE);
        body.addView(adSlot, UiKit.fullWidthLp(act, 14));
        TeamAdminDialog.attachDashboardBanner(act, db, adSlot,
                new Runnable() {
            @Override public void run() { listener.onDataChanged(); }
        });
        LinearLayout leftCol = new LinearLayout(act);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        topBar.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FlowLogoView flowLogo = new FlowLogoView(act);
        leftCol.addView(flowLogo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvTagline = new TextView(act);
        tvTagline.setText("SALES ASSISTANT");
        tvTagline.setTextColor(p.subtext);
        tvTagline.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTagline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvTagline.setLetterSpacing(0.24f);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = UiKit.dp(act, 1);
        leftCol.addView(tvTagline, tagLp);

        final TextView tvGreeting = new TextView(act);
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
        grLp.topMargin = UiKit.dp(act, 8);
        leftCol.addView(tvGreeting, grLp);

        // Right column: Profile icon + compact Cloud Sync status pill
        LinearLayout rightCol = new LinearLayout(act);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.END);
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcLp.leftMargin = UiKit.dp(act, 10);
        topBar.addView(rightCol, rcLp);

        View btnProfile = AvatarHelper.buildMyHomeAvatar(act, db, p);
        int iconSz = UiKit.dp(act, 44);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
        iconLp.topMargin = UiKit.dp(act, 2);
        btnProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenProfile();
            }
        });
        rightCol.addView(btnProfile, iconLp);

        String syncTxt = CloudSync.isBusy() ? "Syncing..." : db.getLastSyncText();
        boolean isOk = syncTxt.startsWith("Synced");
        int syncFg = isOk ? p.ok : p.subtext;
        TextView tvSyncPill = new TextView(act);
        tvSyncPill.setText("Profile");
        tvSyncPill.setTextColor(p.accent);
        tvSyncPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { listener.onOpenProfile(); }
        });
        tvSyncPill.setTextColor(p.accent);
        tvSyncPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvSyncPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvSyncPill.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 4), UiKit.dp(act, 9), UiKit.dp(act, 4));
        tvSyncPill.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 999)));
        tvSyncPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onManualSync();
            }
        });
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.topMargin = UiKit.dp(act, 8);
        rightCol.addView(tvSyncPill, spLp);

        body.addView(statRow(act,
                "Total Enquiries", String.valueOf(total), "All",
                "Due / Overdue", String.valueOf(dueOverdue), "Due & Overdue",
                listener), UiKit.fullWidthLp(act, 12));
        body.addView(statRow(act,
                "Test Drive (Yes)", String.valueOf(tdYes), "TD Yes",
                "Home / F2F (Yes)", String.valueOf(f2fYes), "F2F Yes",
                listener), UiKit.fullWidthLp(act, 16));

        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout pills = new LinearLayout(act);
        pills.setOrientation(LinearLayout.HORIZONTAL);

        pills.addView(EnquiryViews.filledChip(act, p, "+ Enquiry", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.showEnquiryDialog(act, store, catalog, null, new Runnable() {
                    @Override
                    public void run() {
                        listener.onDataChanged();
                    }
                });
            }
        }), chipMargin(act));
        pills.addView(EnquiryViews.outlinedChip(act, p, "Due Today", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries("Today");
            }
        }), chipMargin(act));
        pills.addView(EnquiryViews.outlinedChip(act, p, "Overdue", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries("Overdue");
            }
        }), chipMargin(act));
        pills.addView(EnquiryViews.outlinedChip(act, p, "TD Pending", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries("TD Pending");
            }
        }), chipMargin(act));
        pills.addView(EnquiryViews.outlinedChip(act, p, "F2F Pending", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries("F2F Pending");
            }
        }));
        hs.addView(pills);
        body.addView(hs, UiKit.fullWidthLp(act, 18));

        LinearLayout secHead = new LinearLayout(act);
        secHead.setOrientation(LinearLayout.HORIZONTAL);
        secHead.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvSec = new TextView(act);
        tvSec.setText("Priority Follow-Ups (" + priority.size() + ")");
        tvSec.setTextColor(p.text);
        tvSec.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        tvSec.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        secHead.addView(tvSec, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvViewAll = new TextView(act);
        tvViewAll.setText("View all");
        tvViewAll.setTextColor(p.accent);
        tvViewAll.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tvViewAll.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvViewAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries("All");
            }
        });
        secHead.addView(tvViewAll);
        body.addView(secHead, UiKit.fullWidthLp(act, 10));

        if (priority.isEmpty()) {
            LinearLayout empty = new LinearLayout(act);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 16), UiKit.dp(act, 16), UiKit.dp(act, 16));
            empty.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));

            TextView t1 = new TextView(act);
            t1.setText("All caught up for today");
            t1.setTextColor(p.text);
            t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            empty.addView(t1);

            TextView t2 = new TextView(act);
            t2.setText("No overdue or today follow-ups pending. Tap + Enquiry to add a lead.");
            t2.setTextColor(p.subtext);
            t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            LinearLayout.LayoutParams t2Lp = UiKit.fullWidthLp(act, 0);
            t2Lp.topMargin = UiKit.dp(act, 4);
            empty.addView(t2, t2Lp);
            body.addView(empty);
        } else {
            int cap = Math.min(priority.size(), 6);
            Runnable refreshCb = new Runnable() {
                @Override
                public void run() {
                    listener.onDataChanged();
                }
            };
            for (int i = 0; i < cap; i++) {
                body.addView(EnquiryViews.buildEnquiryCard(act, store, catalog, priority.get(i), refreshCb),
                        UiKit.fullWidthLp(act, 12));
            }
        }

        if (showWelcomeAnim) {
            playWelcomeFlyToHeader(act, root, tvGreeting, greetText);
        }
        return root;
    }

    private LinearLayout.LayoutParams chipMargin(Context ctx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiKit.dp(ctx, 8);
        return lp;
    }

    private LinearLayout statRow(Context ctx,
                                 String t1, String v1, final String f1,
                                 String t2, String v2, final String f2,
                                 final Listener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.rightMargin = UiKit.dp(ctx, 6);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightLp.leftMargin = UiKit.dp(ctx, 6);
        row.addView(statCard(ctx, t1, v1, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries(f1);
            }
        }), leftLp);
        row.addView(statCard(ctx, t2, v2, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpenEnquiries(f2);
            }
        }), rightLp);
        return row;
    }

    private LinearLayout statCard(Context ctx, String label, String value, View.OnClickListener click) {
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16), UiKit.dp(ctx, 16));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(ctx, 1), UiKit.dp(ctx, 16)));
        card.setOnClickListener(click);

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

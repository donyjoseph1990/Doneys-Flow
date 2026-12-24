package com.doneysflow.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private UserDb db;
    private FrameLayout rootFrame;
    private FrameLayout contentLayer;
    private FrameLayout splashLayer;
    private FlowWaveView splashWave;
    private boolean onProfileScreen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new UserDb(this);
        ThemeEngine.applySystemBars(this);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);

        contentLayer = new FrameLayout(this);
        UiKit.applySafeInsets(contentLayer);
        rootFrame.addView(contentLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (db.isLoggedIn()) {
            showDashboard(false);
        } else {
            showAuth();
        }

        playFlowSplash();
        setContentView(rootFrame);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && UpdateManager.ACTION_INSTALL_RESULT.equals(intent.getAction())) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                @SuppressWarnings("deprecation")
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    startActivity(confirm);
                }
            } else if (status == PackageInstaller.STATUS_SUCCESS) {
                Toast.makeText(this, "Doney's Flow updated successfully!", Toast.LENGTH_LONG).show();
            } else if (status != -999) {
                String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(this, "Update status: " + (msg == null ? status : msg), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (onProfileScreen) {
            showDashboard(false);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (splashWave != null) {
            splashWave.stopWave();
        }
        super.onDestroy();
    }

    private void showAuth() {
        onProfileScreen = false;
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);
        contentLayer.removeAllViews();
        View v = new AuthView().build(this, db, new AuthView.Listener() {
            @Override
            public void onAuthSuccess(String userName) {
                showDashboard(true);
            }
        });
        contentLayer.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showDashboard(boolean showWelcome) {
        onProfileScreen = false;
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);
        contentLayer.removeAllViews();
        View v = new DashboardView().build(this, db, showWelcome, new DashboardView.Listener() {
            @Override
            public void onOpenProfile() {
                showProfile();
            }
        });
        contentLayer.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showProfile() {
        onProfileScreen = true;
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);
        contentLayer.removeAllViews();
        View v = new ProfileView().build(this, db, new ProfileView.Listener() {
            @Override
            public void onBack() {
                showDashboard(false);
            }

            @Override
            public void onThemeChanged() {
                showProfile();
            }

            @Override
            public void onLogout() {
                db.clearSession();
                showAuth();
                playFlowSplash();
            }
        });
        contentLayer.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void playFlowSplash() {
        ThemeEngine.Palette p = ThemeEngine.current(this);
        if (splashLayer != null) {
            rootFrame.removeView(splashLayer);
        }
        splashLayer = new FrameLayout(this);
        int midBg = p.isLight ? Color.parseColor("#E2E8F0") : p.card;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{p.bg, midBg, p.bg});
        splashLayer.setBackground(bg);
        splashLayer.setClickable(true);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        splashLayer.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        TextView tvBrand = new TextView(this);
        tvBrand.setText("DONEY'S");
        tvBrand.setTextColor(p.subtext);
        tvBrand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvBrand.setLetterSpacing(0.45f);
        tvBrand.setGravity(Gravity.CENTER);
        tvBrand.setAlpha(0f);

        TextView tvFlow = new TextView(this);
        tvFlow.setText("flow");
        tvFlow.setTextColor(p.text);
        tvFlow.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        tvFlow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 62f);
        tvFlow.setLetterSpacing(0.12f);
        tvFlow.setGravity(Gravity.CENTER);
        tvFlow.setAlpha(0f);
        tvFlow.setScaleX(0.8f);
        tvFlow.setScaleY(0.8f);
        float startY = (float) UiKit.dp(this, 26);
        tvFlow.setTranslationY(startY);

        splashWave = new FlowWaveView(this);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(UiKit.dp(this, 220), UiKit.dp(this, 38));
        wLp.topMargin = UiKit.dp(this, 4);
        splashWave.setAlpha(0f);
        splashWave.setScaleX(0.2f);

        center.addView(tvBrand);
        center.addView(tvFlow);
        center.addView(splashWave, wLp);
        rootFrame.addView(splashLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        splashWave.startWave();

        AnimatorSet intro = new AnimatorSet();
        intro.playTogether(
                ObjectAnimator.ofFloat(tvBrand, "alpha", 0f, 0.85f).setDuration(650L),
                ObjectAnimator.ofFloat(tvFlow, "alpha", 0f, 1f).setDuration(750L),
                ObjectAnimator.ofFloat(tvFlow, "scaleX", 0.8f, 1f).setDuration(800L),
                ObjectAnimator.ofFloat(tvFlow, "scaleY", 0.8f, 1f).setDuration(800L),
                ObjectAnimator.ofFloat(tvFlow, "translationY", startY, 0f).setDuration(800L),
                ObjectAnimator.ofFloat(splashWave, "alpha", 0f, 1f).setDuration(850L),
                ObjectAnimator.ofFloat(splashWave, "scaleX", 0.2f, 1f).setDuration(850L)
        );
        intro.setInterpolator(new DecelerateInterpolator(2f));

        AnimatorSet hold = new AnimatorSet();
        hold.playTogether(ObjectAnimator.ofFloat(tvFlow, "alpha", 1f, 0.92f, 1f).setDuration(850L));

        AnimatorSet outro = new AnimatorSet();
        outro.playTogether(
                ObjectAnimator.ofFloat(tvFlow, "scaleX", 1f, 1.08f).setDuration(460L),
                ObjectAnimator.ofFloat(tvFlow, "scaleY", 1f, 1.08f).setDuration(460L),
                ObjectAnimator.ofFloat(splashLayer, "alpha", 1f, 0f).setDuration(460L)
        );

        AnimatorSet full = new AnimatorSet();
        full.playSequentially(intro, hold, outro);
        full.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (splashWave != null) {
                    splashWave.stopWave();
                }
                if (splashLayer != null) {
                    splashLayer.setVisibility(View.GONE);
                    rootFrame.removeView(splashLayer);
                    splashLayer = null;
                }
            }
        });
        full.start();
    }
}

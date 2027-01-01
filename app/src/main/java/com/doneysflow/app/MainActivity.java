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
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int TAB_HOME = 0;
    private static final int TAB_ENQUIRIES = 1;
    private static final int TAB_CUSTOMERS = 2;
    private static final int TAB_VEHICLES = 3;
    private static final int TAB_RECORDS = 4;

    private UserDb db;
    private EnquiryStore store;
    private CatalogStore catalog;

    private FrameLayout rootFrame;
    private FrameLayout contentLayer;
    private LinearLayout shellCol;
    private FrameLayout screenSlot;
    private View navDivider;
    private LinearLayout bottomNav;
    private LinearLayout footerRibbon;
    private FrameLayout splashLayer;
    private FlowWaveView splashWave;

    private int activeTab = TAB_HOME;
    private String enqFilter = "All";
    private String enqSort = "next_asc";
    private String custFilter = "All";
    private String vehFilter = "All";
    private boolean onProfileScreen = false;
    private boolean deactDialogShowing = false;
    private ScrollView activeTabScroll;
    private long lastResumeSyncAt = 0L;

    private final List<NavTabRef> navRefs = new ArrayList<>();

    private static class NavTabRef {
        LinearLayout root;
        FrameLayout pill;
        NavIcons icon;
        TextView label;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            db = new UserDb(this);
        AutoBackupManager.init(this, db);
        AutoBackupManager.restorePendingIfAny(this, db);
        AutoBackupManager.flushPendingAsync(this);
            store = new EnquiryStore(db);
            catalog = new CatalogStore(db);
            ThemeEngine.applySystemBars(this);

            if (savedInstanceState != null) {
                activeTab = savedInstanceState.getInt("activeTab", TAB_HOME);
                enqFilter = savedInstanceState.getString("enqFilter", "All");
                enqSort = savedInstanceState.getString("enqSort", "next_asc");
                custFilter = savedInstanceState.getString("custFilter", "All");
                vehFilter = savedInstanceState.getString("vehFilter", "All");
            }

            rootFrame = new FrameLayout(this);
            rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);

            contentLayer = new FrameLayout(this);
            UiKit.applySafeInsets(contentLayer);
            rootFrame.addView(contentLayer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            buildMainShell();

            if (db.isLoggedIn()) {
                showMainTab(activeTab, false, 0);
                triggerCloudSync(false);
            } else {
                showAuth();
            }

            playFlowSplash();
            setContentView(rootFrame);
        } catch (Throwable ex) {
            showStartupError(ex);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AutoUpdateHelper.onHostResume(this);
        NewYear2027Celebration.onHostResume(this, nyName());
        verifySessionActive();
        AppConfigHelper.refreshAsync(this, db);
        if (db != null && db.isLoggedIn()) {
            long now = System.currentTimeMillis();
            if (now - lastResumeSyncAt > 20000L) {
                lastResumeSyncAt = now;
                triggerCloudSync(false);
            }
        }
    }

    private void triggerCloudSync(final boolean showToast) {
        if (db == null || !db.isLoggedIn()) return;
        CloudSync.syncNow(db, catalog, new CloudSync.SyncCallback() {
            @Override
            public void onComplete(boolean ok, boolean dataChanged, String message) {
                if (isFinishing() || isDestroyed()) return;
                if (showToast) {
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                }
                if (!onProfileScreen && db != null && db.isLoggedIn()
                        && (dataChanged || activeTab == TAB_HOME || showToast)) {
                    int y = activeTabScroll != null ? activeTabScroll.getScrollY() : 0;
                    showMainTab(activeTab, false, y);
                }
            }
        });
    }

    private void showStartupError(Throwable ex) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#090D16"));
        TextView tv = new TextView(this);
        tv.setText("Doney's Flow Startup Error\n\n" + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        tv.setTextColor(Color.parseColor("#F87171"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setPadding(48, 96, 48, 96);
        sv.addView(tv);
        setContentView(sv);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("activeTab", activeTab);
        outState.putString("enqFilter", enqFilter);
        outState.putString("enqSort", enqSort);
        outState.putString("custFilter", custFilter);
        outState.putString("vehFilter", vehFilter);
    }

    private void buildMainShell() {
        contentLayer.removeAllViews();
        shellCol = new LinearLayout(this);
        shellCol.setOrientation(LinearLayout.VERTICAL);

        screenSlot = new FrameLayout(this);
        shellCol.addView(screenSlot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navDivider = new View(this);
        shellCol.addView(navDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(this, 1))));

        bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.setGravity(Gravity.CENTER_VERTICAL);
        bottomNav.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 8), UiKit.dp(this, 4), UiKit.dp(this, 9));
        shellCol.addView(bottomNav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        footerRibbon = AppConfigHelper.buildFooterRibbon(this, db);
        shellCol.addView(footerRibbon, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        rebuildBottomNavItems();

        contentLayer.addView(shellCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void rebuildBottomNavItems() {
        ThemeEngine.Palette p = ThemeEngine.current(this);
        navDivider.setBackgroundColor(p.border);
        bottomNav.setBackgroundColor(p.card);
        bottomNav.removeAllViews();
        navRefs.clear();

        String[] labels = {"Home", "Enquiries", "Customers", "Vehicles", "Records"};
        int[] icons = {
                NavIcons.ICON_HOME,
                NavIcons.ICON_ENQ,
                NavIcons.ICON_CUSTOMERS,
                NavIcons.ICON_VEHICLES,
                NavIcons.ICON_RECORDS
        };

        for (int i = 0; i < 5; i++) {
            final int idx = i;
            NavTabRef ref = new NavTabRef();
            ref.root = new LinearLayout(this);
            ref.root.setOrientation(LinearLayout.VERTICAL);
            ref.root.setGravity(Gravity.CENTER);
            ref.root.setPadding(UiKit.dp(this, 2), UiKit.dp(this, 2), UiKit.dp(this, 2), UiKit.dp(this, 2));
            ref.root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    showMainTab(idx, false, 0);
                }
            });

            ref.pill = new FrameLayout(this);
            ref.icon = new NavIcons(this, icons[i], p.subtext, i == activeTab);
            int isz = UiKit.dp(this, 20);
            ref.pill.addView(ref.icon, new FrameLayout.LayoutParams(isz, isz, Gravity.CENTER));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(UiKit.dp(this, 48), UiKit.dp(this, 28));
            pLp.bottomMargin = UiKit.dp(this, 3);
            ref.root.addView(ref.pill, pLp);

            ref.label = new TextView(this);
            ref.label.setText(labels[i]);
            ref.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
            ref.label.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            ref.label.setSingleLine(true);
            ref.label.setEllipsize(TextUtils.TruncateAt.END);
            ref.label.setGravity(Gravity.CENTER);
            ref.root.addView(ref.label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            navRefs.add(ref);
            bottomNav.addView(ref.root, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        styleNavHighlight();
        if (footerRibbon != null) AppConfigHelper.applyTheme(this, footerRibbon);
    }

    private void styleNavHighlight() {
        ThemeEngine.Palette p = ThemeEngine.current(this);
        int pillFill = Color.argb(p.isLight ? 34 : 52, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        for (int i = 0; i < navRefs.size(); i++) {
            NavTabRef ref = navRefs.get(i);
            boolean sel = (i == activeTab);
            ref.pill.setBackground(sel ? UiKit.roundedRect(pillFill, 0, 0, UiKit.dp(this, 999)) : null);
            ref.icon.setIconColor(sel ? p.accent : p.subtext, sel);
            ref.label.setTextColor(sel ? p.accent : p.subtext);
        }
    }

    private void setChromeVisible(boolean showNav) {
        int vis = showNav ? View.VISIBLE : View.GONE;
        navDivider.setVisibility(vis);
        bottomNav.setVisibility(vis);
        if (footerRibbon != null) footerRibbon.setVisibility(vis);
    }

    private void showAuth() {
        onProfileScreen = false;
        activeTabScroll = null;
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);
        setChromeVisible(false);
        screenSlot.removeAllViews();
        View v = new AuthView().build(this, db, new AuthView.Listener() {
            @Override
            public void onAuthSuccess(String userName) {
                AutoBackupManager.init(MainActivity.this, db);
                AutoBackupManager.restorePendingIfAny(MainActivity.this, db);
                activeTab = TAB_HOME;
                showMainTab(TAB_HOME, true, 0);
                triggerCloudSync(false);
            }
        });
        screenSlot.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showMainTab(int tab, boolean showWelcome, final int scrollY) {
        onProfileScreen = false;
        activeTab = tab;
        activeTabScroll = null;
        ThemeEngine.Palette p = ThemeEngine.current(this);
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(p.bg);
        rebuildBottomNavItems();
        setChromeVisible(true);
        screenSlot.removeAllViews();

        final Runnable refreshAndSync = new Runnable() {
            @Override
            public void run() {
                int y = activeTabScroll != null ? activeTabScroll.getScrollY() : 0;
                showMainTab(activeTab, false, y);
                triggerCloudSync(false);
            }
        };

        if (tab == TAB_HOME) {
            View v = new DashboardView().build(this, db, store, catalog, showWelcome, new DashboardView.Listener() {
                @Override
                public void onOpenProfile() {
                    showProfile();
                }

                @Override
                public void onOpenEnquiries(String filter) {
                    enqFilter = filter;
                    showMainTab(TAB_ENQUIRIES, false, 0);
                }

                @Override
                public void onDataChanged() {
                AutoBackupManager.notifyDataChanged();
                    refreshAndSync.run();
                }

                @Override
                public void onManualSync() {
                    Toast.makeText(MainActivity.this, "Syncing with cloud...", Toast.LENGTH_SHORT).show();
                    triggerCloudSync(true);
                }
            });
            screenSlot.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (v instanceof ViewGroup && ((ViewGroup) v).getChildCount() > 0) {
                View first = ((ViewGroup) v).getChildAt(0);
                if (first instanceof ScrollView) {
                    final ScrollView homeScroll = (ScrollView) first;
                    activeTabScroll = homeScroll;
                    if (scrollY > 0) {
                        homeScroll.post(new Runnable() {
                            @Override
                            public void run() {
                                homeScroll.scrollTo(0, scrollY);
                            }
                        });
                    }
                }
            }
        } else {
            final ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.setBackgroundColor(p.bg);
            activeTabScroll = sv;

            View inner;
            if (tab == TAB_ENQUIRIES) {
                inner = EnquiryViews.buildEnquiriesTab(this, store, catalog, enqFilter, enqSort,
                        new EnquiryViews.FilterListener() {
                            @Override
                            public void onFilterChanged(String newFilter) {
                                enqFilter = newFilter;
                                showMainTab(TAB_ENQUIRIES, false, 0);
                            }

                            @Override
                            public void onSortChanged(String newSort) {
                                enqSort = newSort;
                                showMainTab(TAB_ENQUIRIES, false, 0);
                            }
                        },
                        refreshAndSync);
            } else if (tab == TAB_CUSTOMERS) {
                inner = CatalogViews.buildCustomersTab(this, db, store, catalog, custFilter,
                        new CatalogViews.FilterCb() {
                            @Override
                            public void onFilter(String f) {
                                custFilter = f;
                                showMainTab(TAB_CUSTOMERS, false, 0);
                            }
                        },
                        refreshAndSync);
            } else if (tab == TAB_VEHICLES) {
                inner = CatalogViews.buildVehiclesTab(this, db, store, catalog, vehFilter,
                        new CatalogViews.FilterCb() {
                            @Override
                            public void onFilter(String f) {
                                vehFilter = f;
                                showMainTab(TAB_VEHICLES, false, 0);
                            }
                        },
                        refreshAndSync);
            } else {
                inner = RecordsExcelHelper.buildRecordsTab(this, db, store, refreshAndSync);
            }

            sv.addView(inner);
            screenSlot.addView(sv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (scrollY > 0) {
                sv.post(new Runnable() {
                    @Override
                    public void run() {
                        sv.scrollTo(0, scrollY);
                    }
                });
            }
        }
    }

    private void showProfile() {
        onProfileScreen = true;
        activeTabScroll = null;
        ThemeEngine.applySystemBars(this);
        rootFrame.setBackgroundColor(ThemeEngine.current(this).bg);
        setChromeVisible(false);
        screenSlot.removeAllViews();
        View v = new ProfileView().build(this, db, catalog, new ProfileView.Listener() {
            @Override
            public void onBack() {
                showMainTab(activeTab, false, 0);
            }

            @Override
            public void onThemeChanged() {
                showProfile();
            }

            @Override
            public void onProfileOrOptionsChanged() {
                AutoBackupManager.notifyDataChanged();
                triggerCloudSync(false);
            }

            @Override
            public void onLogout() {
                        AutoBackupManager.captureForLogout(MainActivity.this, db);
                        db.clearWorkspaceData();
                        db.clearSession();
                        showAuth();
                        playFlowSplash();
                    }
        });
        screenSlot.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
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

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (NewYear2027Celebration.dismissIfShowing(this, nyName())) return;
        AutoBackupManager.captureSnapshotAndBackup(this, db, true);
        if (onProfileScreen) {
            showMainTab(activeTab, false, 0);
            return;
        }
        if (db != null && db.isLoggedIn() && activeTab != TAB_HOME) {
            showMainTab(TAB_HOME, false, 0);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (splashWave != null) {
            splashWave.stopWave();
        }
        if (db != null) {
            db.close();
            db = null;
        }
        NewYear2027Celebration.onHostDestroy();
        AutoUpdateHelper.onHostDestroy();
        super.onDestroy();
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (AvatarHelper.handleActivityResult(this, requestCode, resultCode, data)) return;
        if (VehiclePhotoHelper.handleActivityResult(this, requestCode, resultCode, data)) return;
        RecordsExcelHelper.handleActivityResult(this, requestCode, resultCode, data);
    }

    @Override
    protected void onPause() {
        AutoBackupManager.captureSnapshotAndBackup(this, db, false);
        NewYear2027Celebration.onHostPause();
        AutoUpdateHelper.onHostPause(this);
        super.onPause();
    }

    @Override
    protected void onStop() {
        AutoBackupManager.captureSnapshotAndBackup(this, db, false);
        super.onStop();
    }

    private void verifySessionActive() {
        if (db == null || !db.isLoggedIn() || deactDialogShowing) return;
        final String keySnap = db.getOwnerKey();
        TeamAdminSync.checkActiveAsync(this, db, new TeamAdminSync.ActiveCallback() {
            @Override public void onResult(boolean active) {
                if (active || isFinishing() || isDestroyed() || deactDialogShowing)
                    return;
                if (db == null || !db.isLoggedIn()
                        || !keySnap.equals(db.getOwnerKey())) return;
                deactDialogShowing = true;
                new android.app.AlertDialog.Builder(
                        MainActivity.this,
                        EnquiryDialogs.dialogTheme(ThemeEngine.current(MainActivity.this)))
                        .setTitle("Account Deactivated")
                        .setMessage("Your account has been deactivated by Admin. "
                                + "Please contact your Admin.")
                        .setCancelable(false)
                        .setPositiveButton("OK",
                                new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    android.content.DialogInterface d, int w) {
                                deactDialogShowing = false;
                                AutoBackupManager.captureForLogout(
                                        MainActivity.this, db);
                                db.clearWorkspaceData();
                                db.clearSession();
                                showAuth();
                                playFlowSplash();
                            }
                        }).show();
            }
        });
    }

    private String nyName() { return (db != null && db.isLoggedIn()) ? db.getSessionName() : "Team"; }
}

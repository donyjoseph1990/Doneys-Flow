package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class ProfileView {
    public interface Listener {
        void onBack();
        void onThemeChanged();
        void onProfileOrOptionsChanged();
        void onLogout();
    }

    private UpdateManager.UpdateInfo pendingUpdate;

    public View build(final Activity act, final UserDb db, final CatalogStore catalog, final Listener listener) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(p.bg);

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 20), UiKit.dp(act, 16), UiKit.dp(act, 20), UiKit.dp(act, 36));
        scroll.addView(body);

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(top, UiKit.fullWidthLp(act, 18));

        TextView btnBack = new TextView(act);
        btnBack.setText("← Back");
        btnBack.setTextColor(p.accent);
        btnBack.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnBack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        btnBack.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 8), UiKit.dp(act, 12), UiKit.dp(act, 8));
        btnBack.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onBack();
            }
        });
        top.addView(btnBack);

        TextView tvHeader = new TextView(act);
        tvHeader.setText("Profile & Settings");
        tvHeader.setTextColor(p.text);
        tvHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.leftMargin = UiKit.dp(act, 14);
        top.addView(tvHeader, hLp);

        // 1. CLOUD SYNC CARD
        LinearLayout syncCard = sectionCard(act, p, "Cloud Sync (Multi-Device)");
        body.addView(syncCard, UiKit.fullWidthLp(act, 16));

        TextView tvCloudBadge = new TextView(act);
        tvCloudBadge.setText("● Auto Cloud Sync Active");
        tvCloudBadge.setTextColor(p.ok);
        tvCloudBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvCloudBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        syncCard.addView(tvCloudBadge, UiKit.fullWidthLp(act, 6));

        final TextView tvSyncStatus = new TextView(act);
        tvSyncStatus.setText("Status: " + db.getLastSyncText()
                + "\nLogin with the same Phone & Email on any device to access all your data.");
        tvSyncStatus.setTextColor(p.subtext);
        tvSyncStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        syncCard.addView(tvSyncStatus, UiKit.fullWidthLp(act, 12));

        final Button btnSyncNow = UiKit.primaryButton(act, "Sync Now");
        syncCard.addView(btnSyncNow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));
        btnSyncNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                btnSyncNow.setEnabled(false);
                btnSyncNow.setText("Syncing...");
                tvSyncStatus.setTextColor(p.subtext);
                tvSyncStatus.setText("Syncing with cloud...");
                CloudSync.syncNow(db, catalog, new CloudSync.SyncCallback() {
                    @Override
                    public void onComplete(boolean ok, boolean dataChanged, String message) {
                        btnSyncNow.setEnabled(true);
                        btnSyncNow.setText("Sync Now");
                        tvSyncStatus.setTextColor(ok ? p.ok : p.err);
                        tvSyncStatus.setText(message);
                        Toast.makeText(act, message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        // 2. PROFILE DETAILS CARD
        LinearLayout profCard = sectionCard(act, p, "Profile Details");
        body.addView(profCard, UiKit.fullWidthLp(act, 16));

        profCard.addView(UiKit.label(act, "Full Name"));
        final EditText etName = UiKit.input(act, "Your name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        etName.setText(db.getSessionName());
        profCard.addView(etName, UiKit.fullWidthLp(act, 12));

        profCard.addView(UiKit.label(act, "Phone Number"));
        final EditText etPhone = UiKit.input(act, "+91 9876543210", InputType.TYPE_CLASS_PHONE);
        etPhone.setText(db.getSessionPhone());
        profCard.addView(etPhone, UiKit.fullWidthLp(act, 12));

        profCard.addView(UiKit.label(act, "Email ID"));
        final EditText etEmail = UiKit.input(act, "you@example.com",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etEmail.setText(db.getSessionEmail());
        profCard.addView(etEmail, UiKit.fullWidthLp(act, 12));

        final TextView tvProfMsg = new TextView(act);
        tvProfMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvProfMsg.setVisibility(View.GONE);
        profCard.addView(tvProfMsg, UiKit.fullWidthLp(act, 10));

        Button btnSave = UiKit.primaryButton(act, "Save Profile Changes");
        profCard.addView(btnSave, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = etName.getText().toString().trim();
                String ph = etPhone.getText().toString().trim();
                String em = etEmail.getText().toString().trim();
                String digits = ph.replaceAll("[^0-9]", "");
                if (n.length() < 2) {
                    showMsg(tvProfMsg, p.err, "Please enter a valid name.");
                    return;
                }
                if (digits.length() < 8) {
                    showMsg(tvProfMsg, p.err, "Please enter a valid phone number.");
                    return;
                }
                if (TextUtils.isEmpty(em) || !Patterns.EMAIL_ADDRESS.matcher(em).matches()) {
                    showMsg(tvProfMsg, p.err, "Please enter a valid email address.");
                    return;
                }
                try {
                    db.updateUserProfile(db.getSessionPhone(), n, ph, em);
                    showMsg(tvProfMsg, p.ok, "Profile updated & syncing to cloud!");
                    Toast.makeText(act, "Profile saved", Toast.LENGTH_SHORT).show();
                    listener.onProfileOrOptionsChanged();
                } catch (Exception e) {
                    showMsg(tvProfMsg, p.err, "Could not update: phone may already exist.");
                }
            }
        });

        // 3. DROPDOWN LISTS CARD
        LinearLayout optCard = sectionCard(act, p, "Dropdown Lists (Sources & Purchase Types)");
        body.addView(optCard, UiKit.fullWidthLp(act, 16));

        TextView tvOptDesc = new TextView(act);
        tvOptDesc.setText("Add, edit or remove Source and Purchase Type options used in New Enquiry.");
        tvOptDesc.setTextColor(p.subtext);
        tvOptDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        optCard.addView(tvOptDesc, UiKit.fullWidthLp(act, 12));

        LinearLayout optRow = new LinearLayout(act);
        optRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnSrc = EnquiryViews.outlinedChip(act, p, "Manage Sources", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CatalogViews.showManageOptionsDialog(act, catalog, CatalogStore.KIND_SOURCE,
                        "Manage Sources", new Runnable() {
                            @Override
                            public void run() {
                                listener.onProfileOrOptionsChanged();
                            }
                        });
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.rightMargin = UiKit.dp(act, 6);
        btnSrc.setGravity(Gravity.CENTER);
        optRow.addView(btnSrc, sLp);

        TextView btnFin = EnquiryViews.outlinedChip(act, p, "Purchase Types", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CatalogViews.showManageOptionsDialog(act, catalog, CatalogStore.KIND_FINANCE,
                        "Manage Purchase Types", new Runnable() {
                            @Override
                            public void run() {
                                listener.onProfileOrOptionsChanged();
                            }
                        });
            }
        });
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fLp.leftMargin = UiKit.dp(act, 6);
        btnFin.setGravity(Gravity.CENTER);
        optRow.addView(btnFin, fLp);
        optCard.addView(optRow);

        // 4. THEMES CARD
        LinearLayout themeCard = sectionCard(act, p, "Themes (5 Styles)");
        body.addView(themeCard, UiKit.fullWidthLp(act, 16));

        int currentIdx = ThemeEngine.getIndex(act);
        for (int i = 0; i < ThemeEngine.THEMES.length; i++) {
            final int idx = i;
            ThemeEngine.Palette t = ThemeEngine.THEMES[i];
            boolean selected = (i == currentIdx);

            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 12), UiKit.dp(act, 12), UiKit.dp(act, 12));
            row.setBackground(UiKit.roundedRect(
                    p.inputBg,
                    selected ? p.accent : p.inputBorder,
                    UiKit.dp(act, selected ? 2 : 1),
                    UiKit.dp(act, 14)));

            View swatch = new View(act);
            GradientDrawable sw = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{t.bg, t.accent});
            sw.setShape(GradientDrawable.OVAL);
            sw.setStroke(UiKit.dp(act, 1), t.border);
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(UiKit.dp(act, 28), UiKit.dp(act, 28));
            swLp.rightMargin = UiKit.dp(act, 12);
            row.addView(swatch, swLp);
            swatch.setBackground(sw);

            TextView tvT = new TextView(act);
            tvT.setText(t.name);
            tvT.setTextColor(p.text);
            tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            tvT.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
            row.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (selected) {
                TextView tvActive = new TextView(act);
                tvActive.setText("Active");
                tvActive.setTextColor(p.accent);
                tvActive.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                tvActive.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                row.addView(tvActive);
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (ThemeEngine.getIndex(act) != idx) {
                        ThemeEngine.setIndex(act, idx);
                        listener.onThemeChanged();
                    }
                }
            });
            themeCard.addView(row, UiKit.fullWidthLp(act, i == ThemeEngine.THEMES.length - 1 ? 0 : 8));
        }

        // 5. APP UPDATES CARD
        LinearLayout updCard = sectionCard(act, p, "App Updates");
        body.addView(updCard, UiKit.fullWidthLp(act, 16));

        TextView tvVer = new TextView(act);
        tvVer.setText("Installed: v" + UpdateManager.getCurrentVersionName(act)
                + " (Build " + UpdateManager.getCurrentVersionCode(act) + ")");
        tvVer.setTextColor(p.subtext);
        tvVer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        updCard.addView(tvVer, UiKit.fullWidthLp(act, 10));

        final TextView tvUpdStatus = new TextView(act);
        tvUpdStatus.setText("Tap Check Update to look for newer versions.");
        tvUpdStatus.setTextColor(p.muted);
        tvUpdStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        updCard.addView(tvUpdStatus, UiKit.fullWidthLp(act, 12));

        final Button btnCheck = UiKit.primaryButton(act, "Check Update");
        updCard.addView(btnCheck, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));

        final Button btnInstall = UiKit.primaryButton(act, "Download & Install Update");
        btnInstall.setVisibility(View.GONE);
        LinearLayout.LayoutParams instLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48));
        instLp.topMargin = UiKit.dp(act, 10);
        updCard.addView(btnInstall, instLp);

        btnCheck.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                btnCheck.setEnabled(false);
                btnCheck.setText("Checking...");
                btnInstall.setVisibility(View.GONE);
                tvUpdStatus.setTextColor(p.subtext);
                tvUpdStatus.setText("Contacting update server...");
                UpdateManager.checkForUpdate(act, new UpdateManager.CheckCallback() {
                    @Override
                    public void onResult(boolean hasUpdate, UpdateManager.UpdateInfo info, String message) {
                        btnCheck.setEnabled(true);
                        btnCheck.setText("Check Update");
                        tvUpdStatus.setText(message);
                        tvUpdStatus.setTextColor(hasUpdate ? p.ok : p.subtext);
                        if (hasUpdate && info != null) {
                            pendingUpdate = info;
                            btnInstall.setVisibility(View.VISIBLE);
                            btnInstall.setEnabled(true);
                            btnInstall.setText("Download & Install v" + info.versionName);
                        }
                    }
                });
            }
        });

        btnInstall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingUpdate == null) return;
                btnInstall.setEnabled(false);
                btnInstall.setText("Downloading 0%...");
                UpdateManager.downloadAndInstall(act, pendingUpdate.apkUrl, new UpdateManager.DownloadCallback() {
                    @Override
                    public void onProgress(int percent) {
                        btnInstall.setText("Downloading " + percent + "%...");
                    }

                    @Override
                    public void onFinished(boolean ok, String message) {
                        btnInstall.setEnabled(true);
                        btnInstall.setText("Download & Install Update");
                        tvUpdStatus.setText(message);
                        tvUpdStatus.setTextColor(ok ? p.ok : p.err);
                    }
                });
            }
        });

        // 6. LOGOUT BUTTON (Sync-safe)
        TextView btnLogout = new TextView(act);
        btnLogout.setText("Sync & Logout");
        btnLogout.setTextColor(p.err);
        btnLogout.setGravity(Gravity.CENTER);
        btnLogout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        btnLogout.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnLogout.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14), UiKit.dp(act, 16), UiKit.dp(act, 14));
        btnLogout.setBackground(UiKit.roundedRect(p.card, p.err, UiKit.dp(act, 1), UiKit.dp(act, 14)));
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                        .setTitle("Sync & Logout?")
                        .setMessage("Your latest data will sync to the cloud before signing out from this device.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Sync & Logout", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Toast.makeText(act, "Syncing before logout...", Toast.LENGTH_SHORT).show();
                                CloudSync.syncNow(db, catalog, new CloudSync.SyncCallback() {
                                    @Override
                                    public void onComplete(boolean ok, boolean dataChanged, String message) {
                                        listener.onLogout();
                                    }
                                });
                            }
                        })
                        .show();
            }
        });
        body.addView(btnLogout, UiKit.fullWidthLp(act, 0));


        LinearLayout dpCard = new LinearLayout(act);
        dpCard.setOrientation(LinearLayout.HORIZONTAL);
        dpCard.setGravity(Gravity.CENTER_VERTICAL);
        dpCard.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12), UiKit.dp(act, 14), UiKit.dp(act, 12));
        dpCard.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));
        String myKeyDp = db.getOwnerKey();
        View avView = AvatarHelper.buildAvatarView(act, p, myKeyDp, db.getSessionName(), AvatarHelper.getCached(act, myKeyDp), 58);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(UiKit.dp(act, 58), UiKit.dp(act, 58));
        avLp.rightMargin = UiKit.dp(act, 12);
        dpCard.addView(avView, avLp);
        LinearLayout dpCol = new LinearLayout(act); dpCol.setOrientation(LinearLayout.VERTICAL);
        TextView dpTitle = new TextView(act);
        dpTitle.setText(db.getSessionName()); dpTitle.setTextColor(p.text);
        dpTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        dpTitle.setTypeface(Typeface.DEFAULT_BOLD);
        dpCol.addView(dpTitle);
        LinearLayout dpBtns = new LinearLayout(act); dpBtns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dpbLp = UiKit.fullWidthLp(act, 0); dpbLp.topMargin = UiKit.dp(act, 8);
        TextView btnPhoto = EnquiryViews.filledChip(act, p, "Change DP", new View.OnClickListener() {
            @Override public void onClick(View v) {
                AvatarHelper.showOptions(act, db, new Runnable() {
                    @Override public void run() { listener.onThemeChanged(); }
                });
            }
        });
        LinearLayout.LayoutParams bpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bpLp.rightMargin = UiKit.dp(act, 6);
        dpBtns.addView(btnPhoto, bpLp);
        TextView btnTeam = EnquiryViews.outlinedChip(act, p, "Team", new View.OnClickListener() {
            @Override public void onClick(View v) {
                AvatarHelper.showDirectoryDialog(act, db);
            }
        });
        dpBtns.addView(btnTeam);
        dpCol.addView(dpBtns, dpbLp);
        dpCard.addView(dpCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(dpCard, Math.min(1, body.getChildCount()));

        return scroll;
    }

    private LinearLayout sectionCard(Activity act, ThemeEngine.Palette p, String title) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 18), UiKit.dp(act, 18), UiKit.dp(act, 18));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 18)));

        TextView tv = new TextView(act);
        tv.setText(title);
        tv.setTextColor(p.text);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        card.addView(tv, UiKit.fullWidthLp(act, 14));
        
        return card;
    }

    private void showMsg(TextView tv, int color, String msg) {
        tv.setTextColor(color);
        tv.setText(msg);
        tv.setVisibility(View.VISIBLE);
    }
}

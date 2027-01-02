package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class TeamAdminDialog {
    private static final String[] DEF_SOURCES = {
        "Walk-in", "Phone Call", "Referral",
        "Showroom Event", "Website", "Existing Customer"
    };
    private static final String[] DEF_FINANCES = {
        "Finance", "Cash", "Exchange + Finance", "Undecided"
    };
    private static String[] withCur(String[] b, String cur) {
        String c = cur == null ? "" : cur.trim();
        if (c.isEmpty()) return b;
        for (int i = 0; i < b.length; i++)
            if (b[i].equalsIgnoreCase(c)) return b;
        String[] o = new String[b.length + 1];
        o[0] = c;
        System.arraycopy(b, 0, o, 1, b.length);
        return o;
    }
    private static final String[] ENQ_FILTERS = {
            "All", "Due & Overdue", "Overdue", "Today", "\u2764\uFE0F Favorite",
            "Hot", "TD Yes", "TD Pending",
            "Exchange", "Warm", "Cold", "Booked", "Delivered", "Lost"
    };
    private static final String[] CUST_FILTERS = {"All", "\u2764\uFE0F Favorite"};

    private static class State {
        String tab = "members", ownerFilter = "ALL", enqFilter = "All", enqSort = "updated_desc", custFilter = "All", vehLookupLabel = "", error = "";
        TeamAdminSync.TeamSnapshot snap = new TeamAdminSync.TeamSnapshot();
        boolean loading = false;
        boolean enqSearchOpen = false;
        String enqSearchQuery = "";
        boolean custSearchOpen = false;
        String custSearchQuery = "";
        boolean viewerIsSuper = false;
        UserDb dbRef = null;
        int enqChipScrollX = 0;
    }

    public static void attachDashboardBanner(final Activity act, final UserDb db,
                                             final LinearLayout slot, final Runnable onTeamDataChanged) {
        if (act == null || db == null || slot == null) return;
        renderBanner(act, db, slot, TeamAdminSync.isAdmin(act, db), onTeamDataChanged);
        TeamAdminSync.refreshRoleAsync(act, db, new TeamAdminSync.RoleCallback() {
            @Override public void onResult(boolean isAdmin) {
                if (!act.isFinishing() && !act.isDestroyed()) renderBanner(act, db, slot, isAdmin, onTeamDataChanged);
            }
        });
    }

    private static void renderBanner(final Activity act, final UserDb db, final LinearLayout slot,
                                     boolean isAdmin, final Runnable onTeamDataChanged) {
        slot.removeAllViews();
        if (!isAdmin) { slot.setVisibility(View.GONE); return; }
        slot.setVisibility(View.VISIBLE);
        ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12), UiKit.dp(act, 14), UiKit.dp(act, 12));
        int bg = Color.argb(p.isLight ? 24 : 42, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        card.setBackground(UiKit.roundedRect(bg, p.accent, UiKit.dp(act, 1), UiKit.dp(act, 16)));

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(act);
        tvTitle.setText("TEAM ADMIN"); tvTitle.setTextColor(p.accent);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f); tvTitle.setLetterSpacing(0.1f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        info.addView(tvTitle);

        TextView tvSub = new TextView(act);
        tvSub.setText((TeamAdminSync.isSuperAdmin(act, db) ? "View, Edit & Delete" : "View & Edit") + " team leads \u2022 Manage Admins");
        tvSub.setTextColor(p.text); tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        info.addView(tvSub);
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView openBtn = new TextView(act);
        openBtn.setText("Open"); openBtn.setTextColor(EnquiryViews.onAccentColor(p.accent));
        openBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        openBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        openBtn.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 7), UiKit.dp(act, 14), UiKit.dp(act, 7));
        openBtn.setBackground(UiKit.roundedRect(p.accent, 0, 0, UiKit.dp(act, 999)));
        card.addView(openBtn);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show(act, db, onTeamDataChanged); }
        });
        slot.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public static void show(final Activity act, final UserDb db, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final State st = new State();
        final String myKey = UserDb.computeOwnerKey(db.getSessionPhone(), db.getSessionEmail());
        final String myName = db.getSessionName();
        final boolean viewerIsSuper = TeamAdminSync.isSuperAdmin(act, db);
        st.viewerIsSuper = viewerIsSuper;
        st.dbRef = db;
        final Dialog dlg = new Dialog(act, p.isLight
                ? android.R.style.Theme_DeviceDefault_Light_NoActionBar
                : android.R.style.Theme_DeviceDefault_NoActionBar);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(p.bg);

        LinearLayout header = new LinearLayout(act);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14),
                UiKit.dp(act, 16), UiKit.dp(act, 12));
        TextView btnBack = outlinedBtn(act, p, "\u2190");
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setMinWidth(UiKit.dp(act, 40));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        header.addView(btnBack);

        LinearLayout titleCol = new LinearLayout(act);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.leftMargin = UiKit.dp(act, 12);
        tcLp.rightMargin = UiKit.dp(act, 8);
        TextView tvHead = new TextView(act);
        tvHead.setText("Team Admin");
        tvHead.setTextColor(p.text);
        tvHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        tvHead.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleCol.addView(tvHead);

        final TextView tvMeta = new TextView(act);
        tvMeta.setText("Loading team data...");
        tvMeta.setTextColor(p.subtext);
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvMeta.setSingleLine(true);
        tvMeta.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(tvMeta);
        header.addView(titleCol, tcLp);

        final TextView btnRefresh = outlinedBtn(act, p, "Refresh");
        btnRefresh.setGravity(Gravity.CENTER);
        header.addView(btnRefresh);
        root.addView(header);

        View hDiv = new View(act);
        hDiv.setBackgroundColor(p.border);
        root.addView(hDiv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 1)));

        LinearLayout tabWrap = new LinearLayout(act);
        tabWrap.setOrientation(LinearLayout.VERTICAL);
        tabWrap.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12),
                UiKit.dp(act, 16), UiKit.dp(act, 10));
        final LinearLayout tabBar = new LinearLayout(act);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        int p4 = UiKit.dp(act, 4);
        tabBar.setPadding(p4, p4, p4, p4);
        tabBar.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));
        tabWrap.addView(tabBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(tabWrap);

        ScrollView scroll = new ScrollView(act); scroll.setFillViewport(true);
        final LinearLayout content = new LinearLayout(act);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 6), UiKit.dp(act, 16), UiKit.dp(act, 28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dlg.setContentView(root);
        applyDialogSystemBars(dlg, root, p);

        final Runnable[] renderRef = new Runnable[1];
        final Runnable[] reloadRef = new Runnable[1];

        reloadRef[0] = new Runnable() {
            @Override public void run() {
                st.loading = true; st.error = ""; tvMeta.setText("Syncing with cloud..."); renderRef[0].run();
                TeamAdminSync.fetchTeamDataAsync(viewerIsSuper, new TeamAdminSync.DataCallback() {
                    @Override public void onResult(boolean ok, TeamAdminSync.TeamSnapshot snap, String error) {
                        if (!dlg.isShowing() || act.isFinishing() || act.isDestroyed()) return;
                        st.loading = false;
                        if (ok) {
                            st.snap = snap; st.error = "";
                            tvMeta.setText(snap.users.size() + " Members \u2022 " + snap.enquiries.size() + " Enquiries \u2022 " + snap.customers.size() + " Customers");
                        } else { st.error = error; tvMeta.setText("Load failed"); }
                        renderRef[0].run();
                    }
                });
            }
        };

        renderRef[0] = new Runnable() {
            @Override public void run() {
                tabBar.removeAllViews();
                String[] keys = {"members", "enquiries", "customers"}, labels = {"Members", "Enquiries", "Customers"};
                for (int i = 0; i < 3; i++) {
                    final String k = keys[i];
                    final boolean sel = k.equals(st.tab);
                    TextView tv = new TextView(act);
                    tv.setText(labels[i]);
                    tv.setGravity(Gravity.CENTER);
                    tv.setSingleLine(true);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f);
                    tv.setTypeface(Typeface.create(
                            "sans-serif-medium", Typeface.BOLD));
                    tv.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 9),
                            UiKit.dp(act, 6), UiKit.dp(act, 9));
                    if (sel) {
                        tv.setTextColor(EnquiryViews.onAccentColor(p.accent));
                        tv.setBackground(UiKit.roundedRect(p.accent, 0, 0,
                                UiKit.dp(act, 10)));
                    } else {
                        tv.setTextColor(p.subtext);
                    }
                    tv.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            st.tab = k; renderRef[0].run();
                        }
                    });
                    tabBar.addView(tv, new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                }
                content.removeAllViews();
                if (st.loading && st.snap.users.isEmpty()) { content.addView(infoCard(act, p, "Loading...", "Fetching team records.")); return; }
                if (!st.error.isEmpty()) { content.addView(infoCard(act, p, "Could not load team data", st.error)); return; }
                if ("members".equals(st.tab)) renderMembers(act, db, p, st, myKey, myName, content, renderRef[0], reloadRef[0]);
                else if ("enquiries".equals(st.tab)) renderEnquiries(act, p, st, myKey, myName, content, renderRef[0], reloadRef[0], onChanged);
                else renderCustomers(act, p, st, content, renderRef[0], reloadRef[0], onChanged);
            }
        };
        btnRefresh.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { reloadRef[0].run(); } });
        dlg.show();
        root.requestApplyInsets();
        reloadRef[0].run();
    }

    private static void renderMembers(final Activity act, final UserDb db, final ThemeEngine.Palette p,
                                      final State st, final String myKey, final String myName,
                                      LinearLayout content, final Runnable render, final Runnable reload) {
        HorizontalScrollView topHs = new HorizontalScrollView(act); topHs.setHorizontalScrollBarEnabled(false);
        LinearLayout topActs = new LinearLayout(act); topActs.setOrientation(LinearLayout.HORIZONTAL);
        topActs.addView(EnquiryViews.filledChip(act, p, "+ New Enquiry", new View.OnClickListener() {
            @Override public void onClick(View v) { showNewAllotDialog(act, p, st, myKey, myName, reload); }
        }), actMargin(act));
        topActs.addView(EnquiryViews.outlinedChip(act, p, "Export Excel", new View.OnClickListener() {
            @Override public void onClick(View v) { RecordsExcelHelper.exportTeamExcel(act, st.snap); }
        }), actMargin(act));
        topActs.addView(EnquiryViews.outlinedChip(act, p, "+ Add Admin", new View.OnClickListener() {
            @Override public void onClick(View v) { showAddAdminDialog(act, p, myName, reload); }
        }), actMargin(act));
        if (TeamAdminSync.isSuperAdmin(act, db)) {
            topActs.addView(EnquiryViews.outlinedChip(act, p, "Edit Footer", new View.OnClickListener() {
                @Override public void onClick(View v) { AppConfigHelper.showEditDialog(act, db); }
            }));
        }
        topHs.addView(topActs);
        content.addView(topHs, UiKit.fullWidthLp(act, 12));
        content.addView(UiKit.label(act, "TEAM MEMBERS (" + st.snap.users.size() + ")"), UiKit.fullWidthLp(act, 6));

        if (st.snap.users.isEmpty()) {
            content.addView(infoCard(act, p, "No registered members yet", "Teammates appear here after they register and sync."), UiKit.fullWidthLp(act, 12));
        } else {
            for (int i = 0; i < st.snap.users.size(); i++) {
                final TeamAdminSync.TeamUser u = st.snap.users.get(i);
                int total = 0, due = 0, td = 0, booked = 0, fav = 0;
                for (int j = 0; j < st.snap.enquiries.size(); j++) {
                    TeamAdminSync.TeamEnquiry e = st.snap.enquiries.get(j);
                    if (!u.ownerKey.equals(e.ownerKey)) continue;
                    total++;
                    String dk = dueKind(e);
                    if ("overdue".equals(dk) || "today".equals(dk)) due++;
                    if (e.testDrive) td++;
                    if ("Booked".equalsIgnoreCase(e.status) || "Delivered".equalsIgnoreCase(e.status)) booked++;
                    if (e.favorite) fav++;
                }
                final boolean isSelf = myKey != null && myKey.equals(u.ownerKey);
                LinearLayout card = new LinearLayout(act);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12), UiKit.dp(act, 14), UiKit.dp(act, 12));
                card.setBackground(UiKit.roundedRect(p.card, u.isAdmin ? p.accent : p.border, UiKit.dp(act, 1), UiKit.dp(act, 14)));

                LinearLayout top = new LinearLayout(act); top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout info = new LinearLayout(act); info.setOrientation(LinearLayout.VERTICAL);
                TextView tvName = new TextView(act);
                tvName.setText(u.name + (isSelf ? " (You)" : "")); tvName.setTextColor(p.text);
                tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f); tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                info.addView(tvName);

                TextView tvContact = new TextView(act);
                tvContact.setText(u.phone + (u.email.isEmpty() ? "" : " \u2022 " + u.email));
                tvContact.setTextColor(p.subtext); tvContact.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
                info.addView(tvContact);
                View uAv = AvatarHelper.buildAvatarView(act, p, u.ownerKey, u.name, u.avatarB64, 42);
                LinearLayout.LayoutParams uAvLp = new LinearLayout.LayoutParams(UiKit.dp(act, 42), UiKit.dp(act, 42));
                uAvLp.rightMargin = UiKit.dp(act, 10);
                top.addView(uAv, uAvLp);
                top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                int rBg = u.isAdmin ? Color.argb(p.isLight ? 32 : 52, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent)) : p.inputBg;
                top.addView(badge(act, u.isAdmin ? "ADMIN" : "MEMBER", rBg, u.isAdmin ? p.accent : p.subtext));
                if (!u.isActive) {
                    int iBg = Color.argb(44, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
                    LinearLayout.LayoutParams ib = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    ib.leftMargin = UiKit.dp(act, 5);
                    top.addView(badge(act, "INACTIVE", iBg, p.err), ib);
                }
                card.addView(top);

                TextView tvStats = new TextView(act);
                tvStats.setText("Total: " + total + "   Due: " + due + "   TD: " + td + "   Booked: " + booked + "   Fav: " + fav);
                tvStats.setTextColor(p.text); tvStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                LinearLayout.LayoutParams sLp = UiKit.fullWidthLp(act, 10); sLp.topMargin = UiKit.dp(act, 8);
                card.addView(tvStats, sLp);

                HorizontalScrollView mHs = new HorizontalScrollView(act); mHs.setHorizontalScrollBarEnabled(false);
                LinearLayout acts = new LinearLayout(act); acts.setOrientation(LinearLayout.HORIZONTAL);
                acts.addView(actionBtn(act, "View Leads (" + total + ")", p.accent, EnquiryViews.onAccentColor(p.accent), 0,
                        new View.OnClickListener() { @Override public void onClick(View v) { st.ownerFilter = u.ownerKey; st.tab = "enquiries"; render.run(); } }), actMargin(act));

                if (!isSelf) {
                    final boolean targetAdmin = !u.isAdmin;
                    int bg = targetAdmin ? p.inputBg : Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
                    acts.addView(actionBtn(act, targetAdmin ? "Make Admin" : "Remove Admin", bg, targetAdmin ? p.accent : p.err, targetAdmin ? p.accent : 0,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                                            .setTitle(targetAdmin ? "Make Admin?" : "Remove Admin?")
                                            .setMessage((targetAdmin ? "Grant full Admin access to " : "Revoke Admin access from ") + u.name + "?")
                                            .setNegativeButton("Cancel", null)
                                            .setPositiveButton("Confirm", new DialogInterface.OnClickListener() {
                                                @Override public void onClick(DialogInterface d, int w) {
                                                    TeamAdminSync.setUserAdminAsync(u, targetAdmin, myName, new TeamAdminSync.OpCallback() {
                                                        @Override public void onResult(boolean ok, String err) { toast(act, ok ? "Role updated" : "Failed: " + err); if (ok) reload.run(); }
                                                    });
                                                }
                                            }).show();
                                }
                            }));
                }
                acts.addView(actionBtn(act, "Transfer Data", p.inputBg, p.accent, p.accent, new View.OnClickListener() {
                    @Override public void onClick(View v) { showTransferDialog(act, p, st, u, myKey, myName, reload); }
                }), actMargin(act));
                if (!isSelf) {
                    final boolean nextAct = !u.isActive;
                    int acBg = nextAct ? p.inputBg : Color.argb(38, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
                    acts.addView(actionBtn(act, nextAct ? "Reactivate" : "Mark Inactive", acBg, nextAct ? p.ok : p.err, nextAct ? p.ok : 0, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            TeamAdminSync.setUserActiveAsync(u, nextAct, new TeamAdminSync.OpCallback() {
                                @Override public void onResult(boolean ok, String err) { toast(act, ok ? "Status updated" : "Failed: " + err); if (ok) reload.run(); }
                            });
                        }
                    }), actMargin(act));
                }
                mHs.addView(acts);
                card.addView(mHs);
                content.addView(card, UiKit.fullWidthLp(act, 10));
            }
        }

    }

    private static void renderEnquiries(final Activity act, final ThemeEngine.Palette p, final State st,
                                        final String myKey, final String myName,
                                        LinearLayout content, final Runnable render, final Runnable reload, final Runnable onChanged) {
        addOwnerChips(act, p, st, true, content, render);
        HorizontalScrollView eTopHs = new HorizontalScrollView(act);
        eTopHs.setHorizontalScrollBarEnabled(false);
        LinearLayout eTop = new LinearLayout(act); eTop.setOrientation(LinearLayout.HORIZONTAL);
        eTop.addView(EnquiryViews.filledChip(act, p, "+ Allot New", new View.OnClickListener() {
            @Override public void onClick(View v) { showNewAllotDialog(act, p, st, myKey, myName, reload); }
        }), actMargin(act));
        final boolean teamLkActive = !st.vehLookupLabel.isEmpty();
        final CatalogStore localCatTmp = st.dbRef != null ? new CatalogStore(st.dbRef) : null;
        View.OnClickListener teamLkClick = new View.OnClickListener() {
            @Override public void onClick(View v) {
                List<VehicleLookupHelper.LookupVehicle> lvList =
                        VehicleLookupHelper.buildTeamVehicleList(st.snap, localCatTmp);
                VehicleLookupHelper.showPickerDialog(act, p, lvList,
                        new VehicleLookupHelper.PickCb() {
                            @Override public void onPicked(VehicleLookupHelper.LookupVehicle lv) {
                                st.vehLookupLabel = lv.label;
                                render.run();
                            }
                        });
            }
        };
        eTop.addView(teamLkActive
                ? EnquiryViews.filledChip(act, p, "Vehicle Lookup", teamLkClick)
                : EnquiryViews.outlinedChip(act, p, "Vehicle Lookup", teamLkClick), actMargin(act));
        eTop.addView(EnquiryViews.outlinedChip(act, p, "Export Excel", new View.OnClickListener() {
            @Override public void onClick(View v) { RecordsExcelHelper.exportTeamExcel(act, st.snap); }
        }));
        eTopHs.addView(eTop);
        content.addView(eTopHs, UiKit.fullWidthLp(act, 8));
        if (teamLkActive) {
            LinearLayout lkHost = new LinearLayout(act);
            lkHost.setOrientation(LinearLayout.VERTICAL);
            VehicleLookupHelper.renderTeamLookup(
                    act, p, st.snap, localCatTmp, st.vehLookupLabel, lkHost,
                    new VehicleLookupHelper.PickCb() {
                        @Override public void onPicked(VehicleLookupHelper.LookupVehicle lv) {
                            st.vehLookupLabel = lv.label;
                            render.run();
                        }
                    },
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            st.vehLookupLabel = "";
                            render.run();
                        }
                    },
                    new VehicleLookupHelper.TeamCardCb() {
                        @Override public void onLog(TeamAdminSync.TeamEnquiry e) {
                            showLogDialog(act, p, e, reload, onChanged);
                        }
                        @Override public void onAllot(TeamAdminSync.TeamEnquiry e) {
                            showAllotSingleDialog(act, p, st, e, myKey, myName, reload, onChanged);
                        }
                        @Override public void onEdit(TeamAdminSync.TeamEnquiry e) {
                            showEditEnquiryDialog(act, p, e, reload, onChanged);
                        }
                        @Override public void onDelete(TeamAdminSync.TeamEnquiry e) {}
                        @Override public void onToggleFav(TeamAdminSync.TeamEnquiry e) {}
                        @Override public void onPdf(TeamAdminSync.TeamEnquiry e) {
                            PdfShareHelper.showTeamEnquiryPdfOptions(act, e, st.snap.logs);
                        }
                        @Override public void onReload() { reload.run(); }
                    },
                    render);
            content.addView(lkHost, UiKit.fullWidthLp(act, 0));
            return;
        }
        LinearLayout sortRow = new LinearLayout(act); sortRow.setOrientation(LinearLayout.HORIZONTAL);
        String sortLabel = "next_asc".equals(st.enqSort) ? "Soonest" : "name".equals(st.enqSort) ? "A\u2013Z" : "Latest";
        sortRow.addView(EnquiryViews.outlinedChip(act, p, "Sort: " + sortLabel, new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.enqSort = "updated_desc".equals(st.enqSort) ? "next_asc" : "next_asc".equals(st.enqSort) ? "name" : "updated_desc";
                render.run();
            }
        }));
        content.addView(sortRow, UiKit.fullWidthLp(act, 8));

        final HorizontalScrollView fScroll = new HorizontalScrollView(act);
        fScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout fRow = new LinearLayout(act);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        final boolean[] scrollReady = {false};
        TextView selF = null;
        for (int i = 0; i < ENQ_FILTERS.length; i++) {
            final String f = ENQ_FILTERS[i];
            boolean sel = f.equals(st.enqFilter);
            View.OnClickListener click = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (scrollReady[0] || fScroll.getScrollX() > 0) {
                        st.enqChipScrollX = fScroll.getScrollX();
                    }
                    st.enqFilter = f; render.run();
                }
            };
            TextView chip = sel ? EnquiryViews.filledChip(act, p, f, click)
                    : EnquiryViews.outlinedChip(act, p, f, click);
            if (sel) selF = chip;
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = UiKit.dp(act, 6);
            fRow.addView(chip, cLp);
        }
        fScroll.addView(fRow);
        content.addView(fScroll, UiKit.fullWidthLp(act, 10));
        fScroll.getViewTreeObserver().addOnScrollChangedListener(
                new android.view.ViewTreeObserver.OnScrollChangedListener() {
            @Override public void onScrollChanged() {
                if (scrollReady[0]) st.enqChipScrollX = fScroll.getScrollX();
            }
        });
        final TextView targetF = selF;
        fScroll.post(new Runnable() {
            @Override public void run() {
                int x = st.enqChipScrollX;
                if (targetF != null) {
                    int w = fScroll.getWidth();
                    if (w > 0 && (targetF.getLeft() < x || targetF.getRight() > x + w)) {
                        x = targetF.getLeft() - (w - targetF.getWidth()) / 2;
                    }
                }
                fScroll.scrollTo(Math.max(0, x), 0);
                scrollReady[0] = true;
            }
        });

        LinearLayout cntRow = new LinearLayout(act);
        cntRow.setOrientation(LinearLayout.HORIZONTAL);
        cntRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView tvCnt = new TextView(act);
        tvCnt.setTextColor(p.muted);
        tvCnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        cntRow.addView(tvCnt, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView btnSearch = new TextView(act);
        btnSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        btnSearch.setTypeface(Typeface.DEFAULT_BOLD);
        btnSearch.setPadding(UiKit.dp(act, 13), UiKit.dp(act, 6),
                UiKit.dp(act, 13), UiKit.dp(act, 6));
        styleTeamSearchBtn(act, p, btnSearch, st.enqSearchOpen);
        cntRow.addView(btnSearch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(cntRow, UiKit.fullWidthLp(act, 8));

        final LinearLayout searchPanel = new LinearLayout(act);
        searchPanel.setOrientation(LinearLayout.HORIZONTAL);
        searchPanel.setGravity(Gravity.CENTER_VERTICAL);
        searchPanel.setVisibility(st.enqSearchOpen ? View.VISIBLE : View.GONE);
        final EditText etSearch = UiKit.input(
                act, "Enter phone number...", InputType.TYPE_CLASS_PHONE);
        etSearch.setSingleLine(true);
        if (!st.enqSearchQuery.isEmpty()) {
            etSearch.setText(st.enqSearchQuery);
            etSearch.setSelection(st.enqSearchQuery.length());
        }
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = UiKit.dp(act, 6);
        searchPanel.addView(etSearch, etLp);
        TextView btnClear = new TextView(act);
        btnClear.setText("Clear");
        btnClear.setTextColor(p.subtext);
        btnClear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        btnClear.setTypeface(Typeface.DEFAULT_BOLD);
        btnClear.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 11),
                UiKit.dp(act, 12), UiKit.dp(act, 11));
        btnClear.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        searchPanel.addView(btnClear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(searchPanel, UiKit.fullWidthLp(act, 10));

        final LinearLayout cardsBox = new LinearLayout(act);
        cardsBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(cardsBox, UiKit.fullWidthLp(act, 0));

        final Runnable renderCards = new Runnable() {
            @Override public void run() {
                String q = enqSearchSafe(st.enqSearchQuery);
                List<TeamAdminSync.TeamEnquiry> shown =
                        new ArrayList<TeamAdminSync.TeamEnquiry>();
                java.util.List<TeamAdminSync.TeamEnquiry> teDedupSrc = new java.util.ArrayList<TeamAdminSync.TeamEnquiry>(st.snap.enquiries);
        java.util.Collections.sort(teDedupSrc, new java.util.Comparator<TeamAdminSync.TeamEnquiry>() { @Override public int compare(TeamAdminSync.TeamEnquiry a, TeamAdminSync.TeamEnquiry b) { return Long.compare(b.updatedAt, a.updatedAt); } });
        java.util.Set<String> seenTePh = new java.util.HashSet<String>();
        for (int i = 0; i < teDedupSrc.size(); i++) {
                    TeamAdminSync.TeamEnquiry e = teDedupSrc.get(i);
                    if (q.isEmpty()) {
                        if (!"ALL".equals(st.ownerFilter)
                                && !st.ownerFilter.equals(e.ownerKey)) continue;
                        if (matchesEnqFilter(e, st.enqFilter)) { String teNp = CatalogStore.normPhone(e.phone); if (teNp.length() < 9 || seenTePh.add(teNp)) shown.add(e); }
                    } else {
                        if (matchesTeamEnqSearch(e, q)) { String teNp = CatalogStore.normPhone(e.phone); if (teNp.length() < 9 || seenTePh.add(teNp)) shown.add(e); }
                    }
                }
                Collections.sort(shown, new Comparator<TeamAdminSync.TeamEnquiry>() {
            @Override public int compare(TeamAdminSync.TeamEnquiry a, TeamAdminSync.TeamEnquiry b) {
                if ("name".equals(st.enqSort)) return a.name.compareToIgnoreCase(b.name);
                if ("next_asc".equals(st.enqSort)) {
                    String na = a.nextFollowUpDate.isEmpty() ? "9999-99-99" : a.nextFollowUpDate;
                    String nb = b.nextFollowUpDate.isEmpty() ? "9999-99-99" : b.nextFollowUpDate;
                    return na.compareTo(nb);
                }
                return Long.compare(b.updatedAt, a.updatedAt);
            }
        });
                if (!q.isEmpty()) {
                    tvCnt.setText("Found " + shown.size() + " of "
                            + st.snap.enquiries.size() + " enquiries"
                            + ("ALL".equals(st.ownerFilter) ? "" : " (All Team)"));
                } else {
                    tvCnt.setText("Showing " + shown.size() + " enquiries"
                            + ("All".equals(st.enqFilter)
                            ? "" : " \u2022 " + st.enqFilter));
                }
                cardsBox.removeAllViews();
                if (shown.isEmpty()) {
                    if (!q.isEmpty()) {
                        cardsBox.addView(infoCard(act, p, "No matching enquiry",
                                "No enquiry found for \"" + q
                                + "\". Check the phone number or tap Clear."));
                    } else {
                        cardsBox.addView(infoCard(act, p, "No matching enquiries",
                                "Change member or status filter."));
                        if (!"ALL".equals(st.ownerFilter)
                                || !"All".equals(st.enqFilter)) {
                            TextView bAll = EnquiryViews.outlinedChip(act, p,
                                    "Show All", new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    st.ownerFilter = "ALL";
                                    st.enqFilter = "All";
                                    render.run();
                                }
                            });
                            LinearLayout.LayoutParams al =
                                    new LinearLayout.LayoutParams(
                                            ViewGroup.LayoutParams.WRAP_CONTENT,
                                            ViewGroup.LayoutParams.WRAP_CONTENT);
                            al.topMargin = UiKit.dp(act, 10);
                            cardsBox.addView(bAll, al);
                        }
                    }
                    return;
                }
                for (int i = 0; i < shown.size(); i++) {
                    cardsBox.addView(buildEnquiryCard(act, p, st, myKey, myName, shown.get(i), reload, onChanged), UiKit.fullWidthLp(act, 10));
                }
            }
        };
        renderCards.run();

        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int st1, int c, int a) {}
            @Override public void onTextChanged(
                    CharSequence s, int st1, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                st.enqSearchQuery = s == null ? "" : s.toString();
                renderCards.run();
            }
        });
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { etSearch.setText(""); }
        });
        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.enqSearchOpen = !st.enqSearchOpen;
                styleTeamSearchBtn(act, p, btnSearch, st.enqSearchOpen);
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                        act.getSystemService(
                                android.content.Context.INPUT_METHOD_SERVICE);
                if (st.enqSearchOpen) {
                    searchPanel.setVisibility(View.VISIBLE);
                    etSearch.requestFocus();
                    if (imm != null) {
                        imm.showSoftInput(etSearch,
                                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                    }
                } else {
                    if (imm != null && v.getWindowToken() != null) {
                        imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                    }
                    searchPanel.setVisibility(View.GONE);
                    st.enqSearchQuery = "";
                    etSearch.setText("");
                }
            }
        });
    }

    private static void renderCustomers(final Activity act, final ThemeEngine.Palette p, final State st,
                                        LinearLayout content, final Runnable render, final Runnable reload, final Runnable onChanged) {
        addOwnerChips(act, p, st, false, content, render);
        LinearLayout fRow = new LinearLayout(act); fRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CUST_FILTERS.length; i++) {
            final String f = CUST_FILTERS[i];
            View.OnClickListener click = new View.OnClickListener() { @Override public void onClick(View v) { st.custFilter = f; render.run(); } };
            TextView chip = f.equals(st.custFilter) ? EnquiryViews.filledChip(act, p, f, click) : EnquiryViews.outlinedChip(act, p, f, click);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = UiKit.dp(act, 6);
            fRow.addView(chip, cLp);
        }
        fRow.setGravity(Gravity.CENTER_VERTICAL);
        fRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        final TextView btnSearch = new TextView(act);
        btnSearch.setGravity(Gravity.CENTER);
        btnSearch.setSingleLine(true);
        btnSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        btnSearch.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnSearch.setPadding(UiKit.dp(act, 13), UiKit.dp(act, 7),
                UiKit.dp(act, 13), UiKit.dp(act, 7));
        styleTeamSearchBtn(act, p, btnSearch, st.custSearchOpen);
        fRow.addView(btnSearch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(fRow, UiKit.fullWidthLp(act, 10));

        final LinearLayout searchPanel = new LinearLayout(act);
        searchPanel.setOrientation(LinearLayout.HORIZONTAL);
        searchPanel.setGravity(Gravity.CENTER_VERTICAL);
        searchPanel.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 6),
                UiKit.dp(act, 8), UiKit.dp(act, 6));
        searchPanel.setBackground(UiKit.roundedRect(p.card, p.accent,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        searchPanel.setVisibility(st.custSearchOpen ? View.VISIBLE : View.GONE);
        final EditText etSearch = UiKit.input(act,
                "Search name, phone, city, remark...",
                InputType.TYPE_CLASS_TEXT);
        etSearch.setSingleLine(true);
        etSearch.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        etSearch.setText(st.custSearchQuery == null ? "" : st.custSearchQuery);
        etSearch.setSelection(etSearch.getText().length());
        LinearLayout.LayoutParams esLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        esLp.rightMargin = UiKit.dp(act, 6);
        searchPanel.addView(etSearch, esLp);
        searchPanel.addView(EnquiryViews.outlinedChip(act, p, "Clear",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { etSearch.setText(""); }
                }));
        content.addView(searchPanel, UiKit.fullWidthLp(act, 8));
        final TextView tvCount = new TextView(act);
        tvCount.setTextColor(p.muted);
        tvCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        content.addView(tvCount, UiKit.fullWidthLp(act, 8));
        final LinearLayout cardsBox = new LinearLayout(act);
        cardsBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(cardsBox, UiKit.fullWidthLp(act, 0));

        etSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, android.view.KeyEvent ev) {
                if (id == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    hideTeamKb(act, etSearch);
                    return true;
                }
                return false;
            }
        });
        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                st.custSearchQuery = s == null ? "" : s.toString();
                renderCustCardsList(act, p, st, cardsBox, tvCount, render, reload, onChanged);
            }
        });
        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.custSearchOpen = !st.custSearchOpen;
                styleTeamSearchBtn(act, p, btnSearch, st.custSearchOpen);
                searchPanel.setVisibility(st.custSearchOpen ? View.VISIBLE : View.GONE);
                if (st.custSearchOpen) {
                    etSearch.requestFocus();
                    etSearch.post(new Runnable() {
                        @Override public void run() {
                            android.view.inputmethod.InputMethodManager imm =
                                    (android.view.inputmethod.InputMethodManager) act.getSystemService(
                                            android.content.Context.INPUT_METHOD_SERVICE);
                            if (imm != null) imm.showSoftInput(etSearch,
                                    android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                        }
                    });
                } else {
                    st.custSearchQuery = "";
                    etSearch.setText("");
                    hideTeamKb(act, etSearch);
                }
                renderCustCardsList(act, p, st, cardsBox, tvCount, render, reload, onChanged);
            }
        });
        renderCustCardsList(act, p, st, cardsBox, tvCount, render, reload, onChanged);
    }


    private static LinearLayout buildEnquiryCard(
            final Activity act, final ThemeEngine.Palette p,
            final State st, final String myKey, final String myName,
            final TeamAdminSync.TeamEnquiry e,
            final Runnable reload, final Runnable onChanged) {
        String dk = dueKind(e);
        boolean isOv = "overdue".equals(dk);
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12),
                UiKit.dp(act, 14), UiKit.dp(act, 12));
        card.setBackground(UiKit.roundedRect(p.card,
                isOv ? p.err : p.border, UiKit.dp(act, isOv ? 2 : 1),
                UiKit.dp(act, 14)));
        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        TeamAdminSync.TeamUser owUser = VehicleLookupHelper.findUser(st.snap, e.ownerKey);
        String owNm = owUser != null ? owUser.name : ownerName(st.snap, e.ownerKey);
        String owAv = owUser != null ? owUser.avatarB64 : "";
        LinearLayout owRow = new LinearLayout(act);
        owRow.setOrientation(LinearLayout.HORIZONTAL);
        owRow.setGravity(Gravity.CENTER_VERTICAL);
        View owDp = AvatarHelper.buildAvatarView(act, p, e.ownerKey, owNm, owAv, 22);
        LinearLayout.LayoutParams odLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 22), UiKit.dp(act, 22));
        odLp.rightMargin = UiKit.dp(act, 6);
        owRow.addView(owDp, odLp);
        TextView tvOw = new TextView(act);
        tvOw.setText(owNm + " \u2022 " + e.code
                + (e.city.isEmpty() ? "" : " \u2022 " + e.city));
        tvOw.setTextColor(p.accent);
        tvOw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f);
        tvOw.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvOw.setSingleLine(true);
        tvOw.setEllipsize(TextUtils.TruncateAt.END);
        owRow.addView(tvOw, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        info.addView(owRow, UiKit.fullWidthLp(act, 2));
        TextView tvNm = new TextView(act);
        tvNm.setText(e.name); tvNm.setTextColor(p.text);
        tvNm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        tvNm.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvNm.setSingleLine(true);
        tvNm.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tvNm);
        TextView tvMd = new TextView(act);
        tvMd.setText(e.model + (e.phone.isEmpty() ? "" : " \u2022 " + e.phone));
        tvMd.setTextColor(p.subtext);
        tvMd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        info.addView(tvMd);
        top.addView(info, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView fav = new TextView(act);
        fav.setText(e.favorite ? "\u2764\uFE0F" : "\uD83E\uDD0D");
        fav.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        fav.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 2),
                UiKit.dp(act, 4), UiKit.dp(act, 2));
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                e.favorite = !e.favorite;
                TeamAdminSync.updateEnquiryAsync(e, false,
                        new TeamAdminSync.OpCallback() {
                    @Override public void onResult(boolean ok, String err) {
                        toast(act, ok ? "Updated" : "Failed: " + err);
                        if (ok) {
                            reload.run();
                            if (onChanged != null) onChanged.run();
                        }
                    }
                });
            }
        });
        top.addView(fav);
        LinearLayout bd = new LinearLayout(act);
        bd.setOrientation(LinearLayout.VERTICAL);
        bd.setGravity(Gravity.END);
        int[] sc = statusColors(p, e.status);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.leftMargin = 0;
        bLp.bottomMargin = UiKit.dp(act, 4);
        bd.addView(badge(act, e.status, sc[0], sc[1]), bLp);
        String dt = "overdue".equals(dk) ? "Overdue" : "today".equals(dk)
                ? "Today" : "upcoming".equals(dk) ? "Upcoming"
                : "closed".equals(dk) ? "Closed" : "No Date";
        int[] dc = dueColors(p, dk);
        bd.addView(badge(act, dt, dc[0], dc[1]),
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams bdWrap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bdWrap.leftMargin = UiKit.dp(act, 6);
        top.addView(bd, bdWrap);
        card.addView(top);
        addEnqCardBody(act, p, st, myKey, myName, card, e, reload, onChanged);
        return card;
    }

    private static void addEnqCardBody(
            final Activity act, final ThemeEngine.Palette p,
            final State st, final String myKey, final String myName,
            LinearLayout card, final TeamAdminSync.TeamEnquiry e,
            final Runnable reload, final Runnable onChanged) {
        LinearLayout dRow = new LinearLayout(act);
        dRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 8);
        dLp.topMargin = UiKit.dp(act, 8);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lb.rightMargin = UiKit.dp(act, 4);
        LinearLayout.LayoutParams rb = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rb.leftMargin = UiKit.dp(act, 4);
        if (!e.allottedByName.isEmpty() || !e.prevOwnerName.isEmpty()) {
            String at = e.allottedByName.isEmpty() ? "" : "Allotted by " + e.allottedByName;
            if (!e.prevOwnerName.isEmpty()) at += (at.isEmpty() ? "" : " \u2022 ") + "Prev: " + e.prevOwnerName;
            TextView tvA = new TextView(act); tvA.setText(at); tvA.setTextColor(p.accent);
            tvA.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); tvA.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams aLp = UiKit.fullWidthLp(act, 4); aLp.topMargin = UiKit.dp(act, 6);
            card.addView(tvA, aLp);
        }
        dRow.addView(miniBox(act, p, "FOLLOW-UP",
                EnquiryStore.formatDate(e.followUpDate)), lb);
        dRow.addView(miniBox(act, p, "NEXT FOLLOW-UP",
                EnquiryStore.formatDate(e.nextFollowUpDate)), rb);
        card.addView(dRow, dLp);
        if (!e.subStatus.isEmpty() || !e.currentActivity.isEmpty()) {
            LinearLayout saRow = new LinearLayout(act);
            saRow.setOrientation(LinearLayout.HORIZONTAL);
            if (!e.subStatus.isEmpty() && !e.currentActivity.isEmpty()) {
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                slp.rightMargin = UiKit.dp(act, 4);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                alp.leftMargin = UiKit.dp(act, 4);
                saRow.addView(miniBox(act, p, "CURRENT STATUS", e.subStatus), slp);
                saRow.addView(miniBox(act, p, "CURRENT ACTIVITY", e.currentActivity), alp);
            } else if (!e.subStatus.isEmpty()) {
                saRow.addView(miniBox(act, p, "CURRENT STATUS", e.subStatus),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                saRow.addView(miniBox(act, p, "CURRENT ACTIVITY", e.currentActivity),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            card.addView(saRow, UiKit.fullWidthLp(act, 8));
        }
        card.addView(miniBox(act, p, "CUSTOMER REMARKS",
                e.remark.isEmpty() ? "No remark yet." : e.remark),
                UiKit.fullWidthLp(act, 8));
        if (e.hasExchange) {
            String exS = ExchangeHelper.formatSummary(
                    e.exchangeModel, e.exchangeYear, e.exchangeKm, e.exchangeValue,
                    e.exchangeOwnership, e.exchangeRemark);
            card.addView(ExchangeHelper.buildInfoBox(act, p, exS),
                    UiKit.fullWidthLp(act, 8));
        }
        card.addView(EnquiryDialogs.buildYnRow(act, p, "Test Drive", e.testDrive,
                new EnquiryDialogs.BoolCallback() {
            @Override public void onChanged(boolean v) {
                if (e.testDrive == v) return;
                e.testDrive = v;
                TeamAdminSync.updateEnquiryAsync(e, false,
                        new TeamAdminSync.OpCallback() {
                    @Override public void onResult(boolean ok, String err) {
                        toast(act, ok ? "Updated" : "Failed: " + err);
                        if (ok) reload.run();
                    }
                });
            }
        }), UiKit.fullWidthLp(act, 10));
        addEnqCardActions(act, p, st, myKey, myName, card, e, reload, onChanged);
    }

    private static void addEnqCardActions(
            final Activity act, final ThemeEngine.Palette p,
            final State st, final String myKey, final String myName,
            LinearLayout card, final TeamAdminSync.TeamEnquiry e,
            final Runnable reload, final Runnable onChanged) {
        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.addView(actionBtn(act, "Log Update", p.accent,
                EnquiryViews.onAccentColor(p.accent), 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showLogDialog(act, p, e, reload, onChanged);
                    }
                }), actMargin(act));
        acts.addView(actionBtn(act, "Allot", p.inputBg, p.accent, p.accent,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showAllotSingleDialog(act, p, st, e, myKey, myName, reload, onChanged);
                    }
                }), actMargin(act));
                acts.addView(actionBtn(act, "Call", p.inputBg, p.text, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.dialPhone(act, e.phone);
                    }
                }), actMargin(act));
        acts.addView(actionBtn(act, "WhatsApp", EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.openWhatsApp(act, e.phone,
                                "Hello " + e.name + ", re: " + e.model + ".");
                    }
                }), actMargin(act));
        acts.addView(actionBtn(act, "PDF", p.inputBg, p.accent, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        PdfShareHelper.showTeamEnquiryPdfOptions(
                                act, e, st.snap.logs);
                    }
                }), actMargin(act));
        acts.addView(actionBtn(act, "Edit", p.inputBg, p.text, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showEditEnquiryDialog(act, p, e, reload, onChanged);
                    }
                }), actMargin(act));
        final boolean canDel = st.viewerIsSuper
                || (myKey != null && !myKey.isEmpty() && myKey.equals(e.ownerKey));
        if (canDel) {
            int eBg = Color.argb(p.isLight ? 30 : 48,
                    Color.red(p.err), Color.green(p.err), Color.blue(p.err));
            acts.addView(actionBtn(act, "Delete", eBg, p.err, 0,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            new AlertDialog.Builder(act,
                                    EnquiryDialogs.dialogTheme(p))
                                    .setTitle("Delete Enquiry?")
                                    .setMessage("Remove " + e.name + "?")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Delete",
                                            new DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d, int w) {
                                            TeamAdminSync.deleteEnquiryAsync(
                                                    act, st.dbRef, e,
                                                    new TeamAdminSync.OpCallback() {
                                                @Override public void onResult(
                                                        boolean ok, String err) {
                                                    toast(act, ok ? "Deleted"
                                                            : "Failed: " + err);
                                                    if (ok) {
                                                        reload.run();
                                                        if (onChanged != null)
                                                            onChanged.run();
                                                    }
                                                }
                                            });
                                        }
                                    }).show();
                        }
                    }));
        }
        hs.addView(acts);
        card.addView(hs);
    }

    private static void showAddAdminDialog(
            final Activity act, final ThemeEngine.Palette p,
            final String actorName, final Runnable reload) {
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 10));
        final EditText etEm = UiKit.input(act, "Admin Email ID",
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText etPh = UiKit.input(act, "Admin Phone",
                InputType.TYPE_CLASS_PHONE);
        final EditText etNt = UiKit.input(act, "Note (optional)",
                InputType.TYPE_CLASS_TEXT);
        addField(act, form, "Email ID", etEm);
        addField(act, form, "Phone Number", etPh);
        addField(act, form, "Note", etNt);
        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Pre-Approve Admin").setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add Admin", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String em = etEm.getText().toString().trim();
                        String ph = etPh.getText().toString().trim();
                        String nt = etNt.getText().toString().trim();
                        if (em.isEmpty() && ph.isEmpty()) {
                            toast(act, "Enter Email or Phone"); return;
                        }
                        if (nt.isEmpty()) nt = "Added by " + actorName;
                        TeamAdminSync.addAdminEntryAsync(em, ph, nt,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(
                                    boolean ok, String err) {
                                toast(act, ok ? "Admin added"
                                        : "Failed: " + err);
                                if (ok) { dlg.dismiss(); reload.run(); }
                            }
                        });
                    }
                });
            }
        });
        dlg.show();
    }

    private static void showEditEnquiryDialog(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamEnquiry e,
            final Runnable reload, final Runnable onChanged) {
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);
        final EditText etNm = UiKit.input(act, "Customer Name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etPh = UiKit.input(act, "Phone",
                InputType.TYPE_CLASS_PHONE);
        final EditText etMd = UiKit.input(act, "Car Model",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final Spinner spSt = styledSpinner(act, p,
                EnquiryDialogs.STATUS_LIST, e.status);
        final EditText etRm = UiKit.input(act, "Customer remarks (Malayalam supported)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etRm.setSingleLine(false); etRm.setMinLines(2);
        etRm.setGravity(Gravity.TOP | Gravity.START);
        final EditText etCt = UiKit.input(act, "City",
                InputType.TYPE_CLASS_TEXT);
        final String[] srcOpts = withCur(DEF_SOURCES, e.source);
        final Spinner spSrc = styledSpinner(act, p, srcOpts, e.source);
        final String[] finOpts = withCur(DEF_FINANCES, e.finance);
        final Spinner spFin = styledSpinner(act, p, finOpts, e.finance);
        final EditText etBg = UiKit.input(act, "Budget",
                InputType.TYPE_CLASS_TEXT);
        etNm.setText(e.name); etPh.setText(e.phone); etMd.setText(e.model);
        etRm.setText(e.remark); etCt.setText(e.city); etBg.setText(e.budget);
        final String origModel = e.model == null ? "" : e.model.trim();
        final String[] fu = {e.followUpDate.isEmpty()
                ? EnquiryStore.todayIso() : e.followUpDate};
        final String[] nx = {e.nextFollowUpDate};
        final boolean[] td = {e.testDrive};
        final boolean[] fav = {e.favorite};
        final TextView fuB = dateButton(act, p, EnquiryStore.formatDate(fu[0]));
        fuB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, fu[0], fuB, fu);
            }
        });
        final TextView nxB = dateButton(act, p, nx[0].isEmpty()
                ? "Pick date" : EnquiryStore.formatDate(nx[0]));
        nxB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String b = nx[0].isEmpty() ? EnquiryStore.todayIso() : nx[0];
                pickDate(act, p, b, nxB, nx);
            }
        });
        addField(act, form, "Customer Name *", etNm);
        addField(act, form, "Phone *", etPh);
        addField(act, form, "Car Model *", etMd);
        addField(act, form, "Follow-up Date", fuB);
        addField(act, form, "Current Stage", spSt);
        final String initSubEd = (e.subStatus == null || e.subStatus.trim().isEmpty())
                ? "Select Status" : e.subStatus.trim();
        final List<String> subOptsEd = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.SUB_STATUS_LIST, "Select Status", initSubEd);
        final Spinner spSubEd = styledSpinner(act, p,
                subOptsEd.toArray(new String[0]), initSubEd);
        addField(act, form, "Current Status", spSubEd);
        addField(act, form, "Customer Remarks", etRm);
        addField(act, form, "Next Follow-up Date", nxB);
        form.addView(quickDaysRow(act, p, nxB, nx));
        LinearLayout yn = new LinearLayout(act);
        yn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams yLp = UiKit.fullWidthLp(act, 6);
        yLp.topMargin = UiKit.dp(act, 12);
        form.addView(yn, yLp);
        bindYnRows(act, p, yn, td);
        final String initActEd = (e.currentActivity == null || e.currentActivity.trim().isEmpty())
                ? "Select Activity" : e.currentActivity.trim();
        final List<String> actOptsEd = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.ACTIVITY_LIST, "Select Activity", initActEd);
        final Spinner spActEd = styledSpinner(act, p,
                actOptsEd.toArray(new String[0]), initActEd);
        addField(act, form, "Current Activity", spActEd);
        LinearLayout.LayoutParams fLp = UiKit.fullWidthLp(act, 6);
        fLp.topMargin = UiKit.dp(act, 8);
        form.addView(buildFavToggle(act, p, fav, "Favorite (Yes)"), fLp);
        final boolean[] exRef = {e.hasExchange};
        final EditText[] exF = new EditText[5];
        final String[] exOwnRef = {e.exchangeOwnership};
        ExchangeHelper.attachForm(act, p, form, exRef, exF, exOwnRef,
                e.exchangeModel, e.exchangeYear, e.exchangeKm, e.exchangeValue,
                e.exchangeOwnership, e.exchangeRemark);
        addField(act, form, "City", etCt);
        addField(act, form, "Source", spSrc);
        addField(act, form, "Purchase Type", spFin);
        addField(act, form, "Budget", etBg);

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Edit " + e.code).setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String nm = etNm.getText().toString().trim();
                        String ph = etPh.getText().toString().trim();
                        String md = etMd.getText().toString().trim();
                        if (nm.isEmpty() || ph.isEmpty() || md.isEmpty()) {
                            toast(act, "Enter Name, Phone & Model"); return;
                        }
                        if (!origModel.isEmpty() && !origModel.equalsIgnoreCase(md)) {
                            e.prevModels = VehicleLookupHelper.appendPrevModel(
                                    e.prevModels, origModel, EnquiryStore.todayIso());
                        }
                        e.name = nm; e.phone = ph; e.model = md;
                        e.followUpDate = fu[0]; e.nextFollowUpDate = nx[0];
                        e.status = EnquiryDialogs.STATUS_LIST[
                                spSt.getSelectedItemPosition()];
                        e.remark = etRm.getText().toString().trim();
                        e.city = etCt.getText().toString().trim();
                        e.source = srcOpts[
                                spSrc.getSelectedItemPosition()];
                        e.finance = finOpts[
                                spFin.getSelectedItemPosition()];
                        e.budget = etBg.getText().toString().trim();
                        e.subStatus = EnquiryDialogs.selSubStatus(spSubEd, subOptsEd);
                        e.currentActivity = EnquiryDialogs.selActivity(spActEd, actOptsEd);
                        e.testDrive = td[0];
                        e.favorite = fav[0]; e.hasExchange = exRef[0]; e.exchangeModel = exRef[0] ? exF[0].getText().toString().trim() : ""; e.exchangeYear = exRef[0] ? exF[1].getText().toString().trim() : ""; e.exchangeKm = exRef[0] ? exF[2].getText().toString().trim() : ""; e.exchangeValue = exRef[0] ? exF[3].getText().toString().trim() : ""; e.exchangeOwnership = exRef[0] ? exOwnRef[0] : ""; e.exchangeRemark = exRef[0] ? exF[4].getText().toString().trim() : "";
                        TeamAdminSync.updateEnquiryAsync(e, false,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(
                                    boolean ok, String err) {
                                toast(act, ok ? "Updated" : "Failed: " + err);
                                if (ok) {
                                    dlg.dismiss(); reload.run();
                                    if (onChanged != null) onChanged.run();
                                }
                            }
                        });
                    }
                });
            }
        });
        dlg.show();
    }

    private static void showLogDialog(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamEnquiry e,
            final Runnable reload, final Runnable onChanged) {
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);
        TextView hd = new TextView(act);
        hd.setText(e.code + " \u2022 " + e.name + " (" + e.model + ")");
        hd.setTextColor(p.accent);
        hd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hd.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        form.addView(hd, UiKit.fullWidthLp(act, 6));
        final String[] fu = {EnquiryStore.todayIso()};
        final String[] nx = {EnquiryStore.addDaysIso(EnquiryStore.todayIso(), 3)};
        final boolean[] td = {e.testDrive};
        final TextView fuB = dateButton(act, p, EnquiryStore.formatDate(fu[0]));
        fuB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, fu[0], fuB, fu);
            }
        });
        final Spinner spSt = styledSpinner(act, p,
                EnquiryDialogs.STATUS_LIST, e.status);
        final EditText etRm = UiKit.input(act, "Customer remarks *",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etRm.setSingleLine(false); etRm.setMinLines(2);
        etRm.setGravity(Gravity.TOP | Gravity.START);
        final TextView nxB = dateButton(act, p, EnquiryStore.formatDate(nx[0]));
        nxB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, nx[0], nxB, nx);
            }
        });
        addField(act, form, "Follow-up Date", fuB);
        addField(act, form, "Current Stage", spSt);
        final String initSubLog = (e.subStatus == null || e.subStatus.trim().isEmpty())
                ? "Select Status" : e.subStatus.trim();
        final List<String> subOptsLog = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.SUB_STATUS_LIST, "Select Status", initSubLog);
        final Spinner spSubLog = styledSpinner(act, p,
                subOptsLog.toArray(new String[0]), initSubLog);
        addField(act, form, "Current Status", spSubLog);
        LinearLayout yn = new LinearLayout(act);
        yn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams yLp = UiKit.fullWidthLp(act, 6);
        yLp.topMargin = UiKit.dp(act, 10);
        form.addView(yn, yLp);
        bindYnRows(act, p, yn, td);
        final String initActLog = (e.currentActivity == null || e.currentActivity.trim().isEmpty())
                ? "Select Activity" : e.currentActivity.trim();
        final List<String> actOptsLog = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.ACTIVITY_LIST, "Select Activity", initActLog);
        final Spinner spActLog = styledSpinner(act, p,
                actOptsLog.toArray(new String[0]), initActLog);
        addField(act, form, "Current Activity", spActLog);
        addField(act, form, "Customer Remarks *", etRm);
        addField(act, form, "Next Follow-up Date", nxB);
        form.addView(quickDaysRow(act, p, nxB, nx));
        final LinearLayout hBox = new LinearLayout(act);
        hBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hLp = UiKit.fullWidthLp(act, 4);
        hLp.topMargin = UiKit.dp(act, 12);
        form.addView(hBox, hLp);
        loadLogHistory(act, p, e.syncUid, hBox);
        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Log Follow-Up (Admin)").setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Update", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String rm = etRm.getText().toString().trim();
                        if (rm.isEmpty()) {
                            toast(act, "Enter a remark"); return;
                        }
                        String sLbl = EnquiryDialogs.STATUS_LIST[
                                spSt.getSelectedItemPosition()];
                        String subF = EnquiryDialogs.selSubStatus(spSubLog, subOptsLog);
                        String actF = EnquiryDialogs.selActivity(spActLog, actOptsLog);
                        TeamAdminSync.logFollowUpAsync(e, fu[0], sLbl, subF, actF, rm,
                                nx[0], td[0], e.homeMeet,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(
                                    boolean ok, String err) {
                                toast(act, ok ? "Logged" : "Failed: " + err);
                                if (ok) {
                                    dlg.dismiss(); reload.run();
                                    if (onChanged != null) onChanged.run();
                                }
                            }
                        });
                    }
                });
            }
        });
        dlg.show();
    }

    private static void loadLogHistory(
            final Activity act, final ThemeEngine.Palette p,
            String syncUid, final LinearLayout hBox) {
        TeamAdminSync.fetchLogsAsync(syncUid, new TeamAdminSync.LogsCallback() {
            @Override public void onResult(
                    boolean ok, List<TeamAdminSync.TeamLog> logs, String err) {
                hBox.removeAllViews();
                if (!ok || logs.isEmpty()) return;
                hBox.addView(UiKit.label(act,
                        "Recent History (" + logs.size() + ")"),
                        UiKit.fullWidthLp(act, 6));
                int max = Math.min(logs.size(), 4);
                for (int i = 0; i < max; i++) {
                    TeamAdminSync.TeamLog l = logs.get(i);
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 8),
                            UiKit.dp(act, 10), UiKit.dp(act, 8));
                    row.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                            UiKit.dp(act, 1), UiKit.dp(act, 10)));
                    TextView m = new TextView(act);
                    m.setText(EnquiryStore.formatDateTime(l.logDate, l.updatedAt)
                            + " \u2022 " + EnquiryDialogs.fmtStageAct(l.status, l.subStatus, l.currentActivity));
                    m.setTextColor(p.accent);
                    m.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                    m.setTypeface(Typeface.create(
                            "sans-serif-medium", Typeface.BOLD));
                    TextView r = new TextView(act);
                    r.setText(l.remark); r.setTextColor(p.text);
                    r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    row.addView(m); row.addView(r);
                    hBox.addView(row, UiKit.fullWidthLp(act, 6));
                }
            }
        });
    }

    private static void showEditCustomerDialog(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamCustomer cu,
            final Runnable reload, final Runnable onChanged) {
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);
        final EditText etN = UiKit.input(act, "Name *",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etP = UiKit.input(act, "Phone *",
                InputType.TYPE_CLASS_PHONE);
        final EditText etC = UiKit.input(act, "City",
                InputType.TYPE_CLASS_TEXT);
        final EditText etNo = UiKit.input(act, "Notes",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etNo.setSingleLine(false); etNo.setMinLines(2);
        etNo.setGravity(Gravity.TOP | Gravity.START);
        etN.setText(cu.name); etP.setText(cu.phone);
        etC.setText(cu.city); etNo.setText(cu.notes);
        final boolean[] fav = {cu.favorite};
        addField(act, form, "Name *", etN);
        addField(act, form, "Phone *", etP);
        addField(act, form, "City", etC);
        addField(act, form, "Notes", etNo);
        LinearLayout.LayoutParams fLp = UiKit.fullWidthLp(act, 4);
        fLp.topMargin = UiKit.dp(act, 10);
        form.addView(buildFavToggle(act, p, fav, "Favorite Customer (Yes)"),
                fLp);
        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Edit Customer").setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String nm = etN.getText().toString().trim();
                        String ph = etP.getText().toString().trim();
                        if (nm.isEmpty() || ph.isEmpty()) {
                            toast(act, "Enter Name & Phone"); return;
                        }
                        cu.name = nm; cu.phone = ph;
                        cu.city = etC.getText().toString().trim();
                        cu.notes = etNo.getText().toString().trim();
                        cu.favorite = fav[0];
                        TeamAdminSync.updateCustomerAsync(cu, false,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(
                                    boolean ok, String err) {
                                toast(act, ok ? "Saved" : "Failed: " + err);
                                if (ok) {
                                    dlg.dismiss(); reload.run();
                                    if (onChanged != null) onChanged.run();
                                }
                            }
                        });
                    }
                });
            }
        });
        dlg.show();
    }

    private static void addOwnerChips(
            final Activity act, final ThemeEngine.Palette p,
            final State st, boolean forEnq,
            LinearLayout content, final Runnable render) {
        final HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView selO = null;
        int allCnt = forEnq ? st.snap.enquiries.size()
                : st.snap.customers.size();
        View.OnClickListener ac = new View.OnClickListener() {
            @Override public void onClick(View v) {
                st.ownerFilter = "ALL"; render.run();
            }
        };
        boolean allSel = "ALL".equals(st.ownerFilter);
        TextView c0 = allSel
                ? EnquiryViews.filledChip(act, p, "All Team (" + allCnt + ")", ac)
                : EnquiryViews.outlinedChip(act, p, "All Team (" + allCnt + ")", ac);
        if (allSel) selO = c0;
        LinearLayout.LayoutParams lp0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp0.rightMargin = UiKit.dp(act, 6);
        row.addView(c0, lp0);
        for (int i = 0; i < st.snap.users.size(); i++) {
            final TeamAdminSync.TeamUser u = st.snap.users.get(i);
            int cnt = 0;
            if (forEnq) {
                for (int j = 0; j < st.snap.enquiries.size(); j++)
                    if (u.ownerKey.equals(st.snap.enquiries.get(j).ownerKey))
                        cnt++;
            } else {
                for (int j = 0; j < st.snap.customers.size(); j++)
                    if (u.ownerKey.equals(st.snap.customers.get(j).ownerKey))
                        cnt++;
            }
            View.OnClickListener clk = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    st.ownerFilter = u.ownerKey; render.run();
                }
            };
            String sn = u.name.contains(" ")
                    ? u.name.substring(0, u.name.indexOf(' ')) : u.name;
            boolean sel = u.ownerKey.equals(st.ownerFilter);
            TextView ch = sel
                    ? EnquiryViews.filledChip(act, p, sn + " (" + cnt + ")", clk)
                    : EnquiryViews.outlinedChip(act, p, sn + " (" + cnt + ")", clk);
            if (sel) selO = ch;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 6);
            row.addView(ch, lp);
        }
        hsv.addView(row);
        content.addView(hsv, UiKit.fullWidthLp(act, 8));
        if (selO != null) {
            final TextView targetO = selO;
            hsv.post(new Runnable() {
                @Override public void run() {
                    int x = targetO.getLeft()
                            - (hsv.getWidth() - targetO.getWidth()) / 2;
                    hsv.scrollTo(Math.max(0, x), 0);
                }
            });
        }
    }

    private static String ownerName(
            TeamAdminSync.TeamSnapshot snap, String key) {
        if (key == null) return "Member";
        for (int i = 0; i < snap.users.size(); i++)
            if (key.equals(snap.users.get(i).ownerKey))
                return snap.users.get(i).name;
        return "Member";
    }

    private static String dueKind(TeamAdminSync.TeamEnquiry e) {
        if ("Delivered".equalsIgnoreCase(e.status)
                || "Lost".equalsIgnoreCase(e.status)) return "closed";
        if (e.nextFollowUpDate == null || e.nextFollowUpDate.isEmpty())
            return "none";
        int c = e.nextFollowUpDate.compareTo(EnquiryStore.todayIso());
        return c < 0 ? "overdue" : c == 0 ? "today" : "upcoming";
    }

    private static boolean matchesEnqFilter(
            TeamAdminSync.TeamEnquiry e, String f) {
        if (f == null || "All".equals(f)) return true;
        if ("\u2764\uFE0F Favorite".equals(f)) return e.favorite;
        if ("Exchange".equals(f)) return e.hasExchange;
        String dk = dueKind(e);
        if ("Due & Overdue".equals(f))
            return "overdue".equals(dk) || "today".equals(dk);
        if ("Today".equals(f)) return "today".equals(dk);
        if ("Overdue".equals(f)) return "overdue".equals(dk);
        if ("TD Yes".equals(f)) return e.testDrive;
        if ("TD Pending".equals(f)) return !e.testDrive && !"closed".equals(dk);
        return e.status.equalsIgnoreCase(f);
    }

    private static TextView buildFavToggle(
            Activity act, final ThemeEngine.Palette p,
            final boolean[] fav, final String yesText) {
        final TextView tv = new TextView(act);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10),
                UiKit.dp(act, 14), UiKit.dp(act, 10));
        final Runnable style = new Runnable() {
            @Override public void run() {
                tv.setText(fav[0] ? "\u2764\uFE0F " + yesText
                        : "\uD83E\uDD0D Mark as Favorite");
                tv.setTextColor(fav[0]
                        ? Color.parseColor("#FB7185") : p.subtext);
                int bg = fav[0] ? Color.argb(44, 244, 63, 94) : p.inputBg;
                int bd = fav[0] ? Color.parseColor("#F43F5E") : p.border;
                tv.setBackground(UiKit.roundedRect(
                        bg, bd, UiKit.dp(act, 1), UiKit.dp(act, 12)));
            }
        };
        style.run();
        tv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                fav[0] = !fav[0]; style.run();
            }
        });
        return tv;
    }

    private static void bindYnRows(
            final Activity act, final ThemeEngine.Palette p,
            final LinearLayout box, final boolean[] td) {
        box.removeAllViews();
        box.addView(EnquiryDialogs.buildYnRow(act, p, "Test Drive", td[0],
                new EnquiryDialogs.BoolCallback() {
            @Override public void onChanged(boolean v) {
                if (td[0] == v) return; td[0] = v;
                box.post(new Runnable() {
                    @Override public void run() {
                        bindYnRows(act, p, box, td);
                    }
                });
            }
        }), UiKit.fullWidthLp(act, 0));
    }

    private static LinearLayout quickDaysRow(
            final Activity act, ThemeEngine.Palette p,
            final TextView btn, final String[] ref) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = UiKit.dp(act, 7);
        row.setLayoutParams(rLp);
        int[] days = {1, 2, 3, 7};
        for (int i = 0; i < days.length; i++) {
            final int d = days[i];
            TextView ch = new TextView(act);
            ch.setText("+" + d + "d"); ch.setTextColor(p.accent);
            ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            ch.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            ch.setPadding(UiKit.dp(act, 11), UiKit.dp(act, 5),
                    UiKit.dp(act, 11), UiKit.dp(act, 5));
            ch.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                    UiKit.dp(act, 1), UiKit.dp(act, 999)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 7);
            ch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ref[0] = EnquiryStore.addDaysIso(EnquiryStore.todayIso(), d);
                    btn.setText(EnquiryStore.formatDate(ref[0]));
                }
            });
            row.addView(ch, lp);
        }
        return row;
    }

    private static LinearLayout infoCard(
            Activity act, ThemeEngine.Palette p, String title, String desc) {
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 16),
                UiKit.dp(act, 16), UiKit.dp(act, 16));
        c.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));
        TextView t = new TextView(act);
        t.setText(title); t.setTextColor(p.text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        TextView d = new TextView(act);
        d.setText(desc); d.setTextColor(p.subtext);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        c.addView(t); c.addView(d);
        return c;
    }

    private static LinearLayout miniBox(
            Activity act, ThemeEngine.Palette p, String label, String value) {
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7),
                UiKit.dp(act, 10), UiKit.dp(act, 7));
        b.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 10)));
        TextView l = new TextView(act);
        l.setText(label); l.setTextColor(p.muted);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        l.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        TextView v = new TextView(act);
        v.setText(value); v.setTextColor(p.text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        b.addView(l); b.addView(v);
        return b;
    }

    private static TextView badge(Activity act, String label, int bg, int fg) {
        TextView tv = new TextView(act);
        tv.setText(label); tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setSingleLine(true);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 3),
                UiKit.dp(act, 9), UiKit.dp(act, 3));
        tv.setBackground(UiKit.roundedRect(bg, 0, 0, UiKit.dp(act, 999)));
        return tv;
    }

    private static TextView outlinedBtn(
            Activity act, ThemeEngine.Palette p, String label) {
        TextView tv = new TextView(act);
        tv.setText(label); tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 7),
                UiKit.dp(act, 12), UiKit.dp(act, 7));
        tv.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 999)));
        return tv;
    }

    private static TextView actionBtn(
            Activity act, String label, int bg, int fg, int stroke,
            View.OnClickListener click) {
        TextView tv = new TextView(act);
        tv.setText(label); tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 7),
                UiKit.dp(act, 12), UiKit.dp(act, 7));
        tv.setBackground(UiKit.roundedRect(bg, stroke,
                stroke == 0 ? 0 : UiKit.dp(act, 1), UiKit.dp(act, 999)));
        tv.setOnClickListener(click);
        return tv;
    }

    private static LinearLayout.LayoutParams actMargin(Activity act) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiKit.dp(act, 6);
        return lp;
    }

    private static TextView dateButton(
            Activity act, ThemeEngine.Palette p, String text) {
        TextView tv = new TextView(act);
        tv.setText(text); tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12),
                UiKit.dp(act, 14), UiKit.dp(act, 12));
        tv.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        return tv;
    }

    private static void pickDate(
            Activity act, ThemeEngine.Palette p, String iso,
            final TextView btn, final String[] ref) {
        Calendar c = EnquiryStore.parseIso(iso);
        new DatePickerDialog(act, EnquiryDialogs.dialogTheme(p),
                new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(
                    DatePicker v, int y, int m, int d) {
                ref[0] = String.format(Locale.US, "%04d-%02d-%02d",
                        y, m + 1, d);
                btn.setText(EnquiryStore.formatDate(ref[0]));
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static Spinner styledSpinner(
            Activity act, final ThemeEngine.Palette p,
            String[] items, String sel) {
        Spinner sp = new Spinner(act);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(
                act, android.R.layout.simple_spinner_item, items) {
            @Override public View getView(int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getView(pos, cv, par);
                tv.setTextColor(p.text);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11),
                        UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11));
                return tv;
            }
            @Override public View getDropDownView(
                    int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getDropDownView(pos, cv, par);
                tv.setTextColor(p.text); tv.setBackgroundColor(p.card);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 14),
                        UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 14),
                        UiKit.dp(getContext(), 12));
                return tv;
            }
        };
        sp.setAdapter(ad);
        sp.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        for (int i = 0; i < items.length; i++)
            if (items[i].equalsIgnoreCase(sel)) { sp.setSelection(i); break; }
        return sp;
    }

    private static void addField(
            Activity act, LinearLayout parent, String label, View field) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(act, 10);
        lp.bottomMargin = UiKit.dp(act, 4);
        parent.addView(UiKit.label(act, label), lp);
        parent.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static int[] statusColors(ThemeEngine.Palette p, String status) {
        int a = p.isLight ? 32 : 50;
        if ("Hot".equalsIgnoreCase(status)) {
            int c = Color.parseColor(p.isLight ? "#DC2626" : "#FB7185");
            return new int[]{Color.argb(a, Color.red(c),
                    Color.green(c), Color.blue(c)), c};
        }
        if ("Warm".equalsIgnoreCase(status)) {
            int c = Color.parseColor(p.isLight ? "#D97706" : "#FBBF24");
            return new int[]{Color.argb(a, Color.red(c),
                    Color.green(c), Color.blue(c)), c};
        }
        if ("Booked".equalsIgnoreCase(status)
                || "Delivered".equalsIgnoreCase(status))
            return new int[]{Color.argb(a, Color.red(p.ok),
                    Color.green(p.ok), Color.blue(p.ok)), p.ok};
        if ("Cold".equalsIgnoreCase(status))
            return new int[]{Color.argb(a, Color.red(p.accent),
                    Color.green(p.accent), Color.blue(p.accent)), p.accent};
        return new int[]{p.inputBg, p.subtext};
    }

    private static int[] dueColors(ThemeEngine.Palette p, String dk) {
        int a = p.isLight ? 32 : 50;
        if ("overdue".equals(dk))
            return new int[]{Color.argb(a, Color.red(p.err),
                    Color.green(p.err), Color.blue(p.err)), p.err};
        if ("today".equals(dk))
            return new int[]{Color.argb(a, Color.red(p.accent),
                    Color.green(p.accent), Color.blue(p.accent)), p.accent};
        return new int[]{p.inputBg, p.subtext};
    }

    private static void toast(Activity act, String msg) {
        Toast.makeText(act, msg, Toast.LENGTH_SHORT).show();
    }

    private static void applyDialogSystemBars(
            final Dialog dlg, final View root, final ThemeEngine.Palette p) {
        Window w = dlg.getWindow();
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            w.addFlags(WindowManager.LayoutParams
                    .FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            w.clearFlags(WindowManager.LayoutParams
                    .FLAG_TRANSLUCENT_NAVIGATION);
            w.setStatusBarColor(p.bg);
            w.setNavigationBarColor(p.bg);
            View decor = w.getDecorView();
            if (decor != null) {
                decor.setBackgroundColor(p.bg);
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.view.WindowInsetsController wc =
                            decor.getWindowInsetsController();
                    if (wc != null) {
                        int mask = android.view.WindowInsetsController
                                .APPEARANCE_LIGHT_STATUS_BARS
                                | android.view.WindowInsetsController
                                .APPEARANCE_LIGHT_NAVIGATION_BARS;
                        wc.setSystemBarsAppearance(p.isLight ? mask : 0, mask);
                    }
                } else {
                    int flags = decor.getSystemUiVisibility();
                    int lMask = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                            | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    flags = p.isLight ? (flags | lMask) : (flags & ~lMask);
                    decor.setSystemUiVisibility(flags);
                }
            }
        }
        root.setOnApplyWindowInsetsListener(
                new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(
                    View v, android.view.WindowInsets insets) {
                int l = 0, t = 0, r = 0, b = 0;
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sys = insets.getInsets(
                            android.view.WindowInsets.Type.systemBars()
                            | android.view.WindowInsets.Type.displayCutout()
                            | android.view.WindowInsets.Type.ime());
                    l = sys.left; t = sys.top; r = sys.right; b = sys.bottom;
                } else {
                    l = insets.getSystemWindowInsetLeft();
                    t = insets.getSystemWindowInsetTop();
                    r = insets.getSystemWindowInsetRight();
                    b = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(l, t, r, b);
                return insets;
            }
        });
        root.post(new Runnable() {
            @Override public void run() {
                if (root.getPaddingTop() > 0) return;
                int[] loc = new int[2];
                root.getLocationOnScreen(loc);
                if (loc[1] > 0) return;
                int resId = root.getResources().getIdentifier(
                        "status_bar_height", "dimen", "android");
                int stH = resId > 0
                        ? root.getResources().getDimensionPixelSize(resId)
                        : UiKit.dp(root.getContext(), 28);
                if (stH > 0) root.setPadding(0, stH, 0, 0);
            }
        });
    }

    private static List<TeamAdminSync.TeamUser> activeMembers(
            State st, String excludeKey) {
        List<TeamAdminSync.TeamUser> out =
                new ArrayList<TeamAdminSync.TeamUser>();
        for (int i = 0; i < st.snap.users.size(); i++) {
            TeamAdminSync.TeamUser u = st.snap.users.get(i);
            if (!u.isActive) continue;
            if (excludeKey != null && excludeKey.equals(u.ownerKey)) continue;
            out.add(u);
        }
        return out;
    }

    private static String nextAdminCode(State st) {
        int max = 100;
        for (int i = 0; i < st.snap.enquiries.size(); i++) {
            String c = st.snap.enquiries.get(i).code;
            if (c != null && c.startsWith("EA-")) {
                try {
                    int v = Integer.parseInt(c.substring(3));
                    if (v > max) max = v;
                } catch (Exception ignored) {}
            }
        }
        return "EA-" + (max + 1);
    }

    private static void showNewAllotDialog(
            final Activity act, final ThemeEngine.Palette p,
            final State st, final String myKey, final String myName,
            final Runnable reload) {
        final List<TeamAdminSync.TeamUser> targets = activeMembers(st, myKey);
        if (targets.isEmpty()) {
            toast(act, "No other active team member available"); return;
        }
        String[] names = new String[targets.size()];
        for (int i = 0; i < targets.size(); i++)
            names[i] = targets.get(i).name + " (" + targets.get(i).phone + ")";

        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);

        final Spinner spTo = styledSpinner(act, p, names, names[0]);
        final EditText etNm = UiKit.input(act, "Customer Name *",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etPh = UiKit.input(act, "Mobile Number *",
                InputType.TYPE_CLASS_PHONE);
        final EditText etMd = UiKit.input(act, "Car Model / Variant *",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final Spinner spSt = styledSpinner(act, p,
                EnquiryDialogs.STATUS_LIST, "Warm");
        final EditText etRm = UiKit.input(act, "Customer remarks (optional)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etRm.setSingleLine(false); etRm.setMinLines(2);
        etRm.setGravity(Gravity.TOP | Gravity.START);
        final EditText etCt = UiKit.input(act, "City (optional)",
                InputType.TYPE_CLASS_TEXT);
        final String[] nx = {EnquiryStore.addDaysIso(EnquiryStore.todayIso(), 2)};
        final TextView nxB = dateButton(act, p, EnquiryStore.formatDate(nx[0]));
        nxB.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, nx[0], nxB, nx);
            }
        });

        addField(act, form, "Allot To Team Member *", spTo);
        addField(act, form, "Customer Name *", etNm);
        addField(act, form, "Phone *", etPh);
        addField(act, form, "Car Model *", etMd);
        addField(act, form, "Current Stage", spSt);
        final List<String> subOptsAl = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.SUB_STATUS_LIST, "Select Status", "Select Status");
        final Spinner spSubAl = styledSpinner(act, p,
                subOptsAl.toArray(new String[0]), "Select Status");
        addField(act, form, "Current Status", spSubAl);
        final List<String> actOptsAl = EnquiryDialogs.buildOptionList(
                EnquiryDialogs.ACTIVITY_LIST, "Select Activity", "Select Activity");
        final Spinner spActAl = styledSpinner(act, p,
                actOptsAl.toArray(new String[0]), "Select Activity");
        addField(act, form, "Current Activity", spActAl);
        addField(act, form, "Next Follow-up Date", nxB);
        form.addView(quickDaysRow(act, p, nxB, nx));
        addField(act, form, "Customer Remarks", etRm);
        final boolean[] exRef = {false};
        final EditText[] exF = new EditText[5];
        final String[] exOwnRef = {""};
        ExchangeHelper.attachForm(act, p, form, exRef, exF, exOwnRef,
                "", "", "", "", "", "");
        addField(act, form, "City", etCt);

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("New Enquiry & Allot").setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create & Allot", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String nm = etNm.getText().toString().trim();
                        String ph = etPh.getText().toString().trim();
                        String md = etMd.getText().toString().trim();
                        if (nm.isEmpty() || ph.isEmpty() || md.isEmpty()) {
                            toast(act, "Enter Name, Phone & Model"); return;
                        }
                        TeamAdminSync.TeamUser toU = targets.get(
                                spTo.getSelectedItemPosition());
                        TeamAdminSync.TeamEnquiry e = new TeamAdminSync.TeamEnquiry();
                        e.code = nextAdminCode(st);
                        e.name = nm; e.phone = ph; e.model = md;
                        e.city = etCt.getText().toString().trim();
                        e.status = EnquiryDialogs.STATUS_LIST[
                                spSt.getSelectedItemPosition()];
                        e.subStatus = EnquiryDialogs.selSubStatus(spSubAl, subOptsAl);
                        e.currentActivity = EnquiryDialogs.selActivity(spActAl, actOptsAl);
                        e.followUpDate = EnquiryStore.todayIso();
                        e.nextFollowUpDate = nx[0];
                        e.remark = etRm.getText().toString().trim();
                        e.hasExchange = exRef[0];
                        e.exchangeModel = exRef[0] ? exF[0].getText().toString().trim() : "";
                        e.exchangeYear = exRef[0] ? exF[1].getText().toString().trim() : "";
                        e.exchangeKm = exRef[0] ? exF[2].getText().toString().trim() : "";
                        e.exchangeValue = exRef[0] ? exF[3].getText().toString().trim() : "";
                        e.exchangeOwnership = exRef[0] ? exOwnRef[0] : "";
                        e.exchangeRemark = exRef[0] ? exF[4].getText().toString().trim() : "";
                        final View saveBtn = v;
                        saveBtn.setEnabled(false);
                        TeamAdminSync.createEnquiryForMemberAsync(
                                e, toU.ownerKey, myKey, myName, st.viewerIsSuper,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(boolean ok, String err) {
                                saveBtn.setEnabled(true);
                                if (act.isFinishing()) return;
                                if (android.os.Build.VERSION.SDK_INT >= 17
                                        && act.isDestroyed()) return;
                                if (ok) {
                                    toast(act, "Allotted (" + e.code + ")");
                                    dlg.dismiss(); reload.run();
                                } else if (err != null && err.startsWith("DUP|")) {
                                    new AlertDialog.Builder(act,
                                            EnquiryDialogs.dialogTheme(p))
                                            .setTitle("Duplicate Enquiry")
                                            .setMessage(err.substring(4))
                                            .setPositiveButton("OK", null).show();
                                } else {
                                    toast(act, "Failed: " + err);
                                }
                            }
                        });
                    }
                });
            }
        });
        dlg.show();
    }

    private static void showAllotSingleDialog(
            final Activity act, final ThemeEngine.Palette p, final State st,
            final TeamAdminSync.TeamEnquiry e, final String myKey,
            final String myName, final Runnable reload,
            final Runnable onChanged) {
        final List<TeamAdminSync.TeamUser> targets =
                activeMembers(st, e.ownerKey);
        if (targets.isEmpty()) {
            toast(act, "No other active member available"); return;
        }
        String[] labels = new String[targets.size()];
        for (int i = 0; i < targets.size(); i++)
            labels[i] = targets.get(i).name + " (" + targets.get(i).phone + ")";
        final String oldName = ownerName(st.snap, e.ownerKey);
        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Allot " + e.code + " to:")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        final TeamAdminSync.TeamUser toU = targets.get(w);
                        TeamAdminSync.allotEnquiryAsync(e, toU.ownerKey,
                                oldName, myKey, myName,
                                new TeamAdminSync.OpCallback() {
                            @Override public void onResult(boolean ok, String err) {
                                if (ok && myKey != null
                                        && myKey.equals(e.ownerKey)
                                        && st.dbRef != null) {
                                    TeamAdminSync.markLocalEnquiryDeleted(
                                            st.dbRef, e.syncUid);
                                }
                                if (act.isFinishing()) return;
                                if (android.os.Build.VERSION.SDK_INT >= 17
                                        && act.isDestroyed()) return;
                                toast(act, ok ? "Allotted to " + toU.name
                                        : "Failed: " + err);
                                if (ok) {
                                    reload.run();
                                    if (onChanged != null) onChanged.run();
                                }
                            }
                        });
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private static void showTransferDialog(
            final Activity act, final ThemeEngine.Palette p, final State st,
            final TeamAdminSync.TeamUser fromU, final String myKey,
            final String myName, final Runnable reload) {
        final List<TeamAdminSync.TeamUser> targets =
                activeMembers(st, fromU.ownerKey);
        if (targets.isEmpty()) {
            toast(act, "No other active member to transfer to"); return;
        }
        String[] labels = new String[targets.size()];
        for (int i = 0; i < targets.size(); i++)
            labels[i] = targets.get(i).name + " (" + targets.get(i).phone + ")";
        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Transfer all data from " + fromU.name + " to:")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        final TeamAdminSync.TeamUser toU = targets.get(w);
                        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                                .setTitle("Confirm Transfer")
                                .setMessage("Move ALL enquiries, logs & customers from "
                                        + fromU.name + " to " + toU.name + "?")
                                .setNegativeButton("Cancel", null)
                                .setNeutralButton("Transfer Only",
                                        new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d2, int w2) {
                                        runTransfer(act, fromU, toU, myKey, myName, false, reload);
                                    }
                                })
                                .setPositiveButton("Transfer & Deactivate",
                                        new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d2, int w2) {
                                        runTransfer(act, fromU, toU, myKey, myName, true, reload);
                                    }
                                }).show();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private static void runTransfer(
            final Activity act, TeamAdminSync.TeamUser fromU,
            final TeamAdminSync.TeamUser toU, String myKey, String myName,
            boolean markInactive, final Runnable reload) {
        toast(act, "Transferring data...");
        TeamAdminSync.transferAllDataAsync(fromU, toU, myKey, myName,
                markInactive, new TeamAdminSync.OpCallback() {
            @Override public void onResult(boolean ok, String err) {
                toast(act, ok ? "Transferred to " + toU.name : "Failed: " + err);
                if (ok) reload.run();
            }
        });
    }

    private static String enqSearchSafe(String x) {
        return x == null ? "" : x.trim();
    }

    private static void styleTeamSearchBtn(
            Activity act, ThemeEngine.Palette p, TextView btn, boolean open) {
        btn.setText(open ? "\u2715 Search" : "Search");
        btn.setTextColor(open ? EnquiryViews.onAccentColor(p.accent) : p.text);
        btn.setBackground(UiKit.roundedRect(
                open ? p.accent : p.card,
                open ? 0 : p.border,
                open ? 0 : UiKit.dp(act, 1),
                UiKit.dp(act, 999)));
    }

    private static boolean matchesTeamEnqSearch(
            TeamAdminSync.TeamEnquiry e, String rawQ) {
        String q = enqSearchSafe(rawQ);
        if (q.isEmpty()) return true;
        String qD = q.replaceAll("[^0-9]", "");
        String pD = e.phone == null ? "" : e.phone.replaceAll("[^0-9]", "");
        boolean looksPhone = q.matches("[+0-9\\s\\-()]+");
        if (looksPhone && !qD.isEmpty()) {
            if (pD.contains(qD)) return true;
            String core = qD;
            while (core.length() > 10 && core.startsWith("0")) {
                core = core.substring(1);
            }
            if (core.length() == 13 && core.startsWith("910")) {
                core = core.substring(3);
            } else if (core.length() == 12 && core.startsWith("91")) {
                core = core.substring(2);
            }
            return !core.isEmpty() && pD.contains(core);
        }
        String ql = q.toLowerCase(Locale.US);
        return enqSearchSafe(e.name).toLowerCase(Locale.US).contains(ql)
                || enqSearchSafe(e.code).toLowerCase(Locale.US).contains(ql)
                || (!qD.isEmpty() && pD.contains(qD));
    }

    private static String tcSafe(String s) { return s == null ? "" : s.trim(); }
    private static void hideTeamKb(Activity act, View v) {
        if (act == null || v == null) return;
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) act.getSystemService(
                        android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }
    private static boolean matchesTeamCust(
            TeamAdminSync.TeamSnapshot snap, TeamAdminSync.TeamCustomer c, String rawQ) {
        String q = tcSafe(rawQ);
        if (q.isEmpty()) return true;
        String onlyPh = q.replaceAll("[+0-9\\s\\-()]", "");
        String qd = q.replaceAll("[^0-9]", "");
        if (onlyPh.isEmpty() && !qd.isEmpty()) {
            String pd = tcSafe(c.phone).replaceAll("[^0-9]", "");
            if (pd.contains(qd)) return true;
            String qc = qd;
            if (qc.length() == 13 && qc.startsWith("910")) qc = qc.substring(3);
            while (qc.length() > 10 && qc.startsWith("0")) qc = qc.substring(1);
            if (qc.length() == 12 && qc.startsWith("91")) qc = qc.substring(2);
            if (!qc.isEmpty() && pd.contains(qc)) return true;
        }
        String ow = SharedCustomerHelper.SHARED_OWNER.equals(c.ownerKey)
                ? "Team Shared" : ownerName(snap, c.ownerKey);
        String ql = q.toLowerCase(java.util.Locale.US);
        return tcSafe(c.name).toLowerCase(java.util.Locale.US).contains(ql)
                || tcSafe(c.phone).toLowerCase(java.util.Locale.US).contains(ql)
                || tcSafe(c.city).toLowerCase(java.util.Locale.US).contains(ql)
                || tcSafe(c.notes).toLowerCase(java.util.Locale.US).contains(ql)
                || tcSafe(ow).toLowerCase(java.util.Locale.US).contains(ql);
    }
    private static void renderCustCardsList(
            final Activity act, final ThemeEngine.Palette p, final State st,
            final LinearLayout cardsBox, final TextView tvCount,
            final Runnable render, final Runnable reload, final Runnable onChanged) {
        String q = tcSafe(st.custSearchQuery);
        cardsBox.removeAllViews();
        java.util.List<TeamAdminSync.TeamCustomer> src =
                new java.util.ArrayList<TeamAdminSync.TeamCustomer>(st.snap.customers);
        java.util.Collections.sort(src,
                new java.util.Comparator<TeamAdminSync.TeamCustomer>() {
            @Override public int compare(
                    TeamAdminSync.TeamCustomer a, TeamAdminSync.TeamCustomer b) {
                int cmp = Long.compare(b.updatedAt, a.updatedAt);
                if (cmp != 0) return cmp;
                boolean aSh = SharedCustomerHelper.SHARED_OWNER.equals(a.ownerKey);
                boolean bSh = SharedCustomerHelper.SHARED_OWNER.equals(b.ownerKey);
                return (aSh == bSh) ? 0 : (aSh ? -1 : 1);
            }
        });
        java.util.Set<String> seenAll = new java.util.HashSet<String>();
        java.util.List<TeamAdminSync.TeamCustomer> uniqAll =
                new java.util.ArrayList<TeamAdminSync.TeamCustomer>();
        for (int i = 0; i < src.size(); i++) {
            TeamAdminSync.TeamCustomer c = src.get(i);
            String np = CatalogStore.normPhone(c.phone);
            if (np.length() >= 9 && !seenAll.add(np)) continue;
            uniqAll.add(c);
        }
        java.util.List<TeamAdminSync.TeamCustomer> shown =
                new java.util.ArrayList<TeamAdminSync.TeamCustomer>();
        for (int i = 0; i < uniqAll.size(); i++) {
            TeamAdminSync.TeamCustomer c = uniqAll.get(i);
            if (!q.isEmpty()) {
                if (matchesTeamCust(st.snap, c, q)) shown.add(c);
            } else {
                if (!"ALL".equals(st.ownerFilter)
                        && !st.ownerFilter.equals(c.ownerKey)) continue;
                if ("\u2764\uFE0F Favorite".equals(st.custFilter)
                        && !c.favorite) continue;
                shown.add(c);
            }
        }
        tvCount.setText(q.isEmpty()
                ? ("Showing " + shown.size() + " customers")
                : ("Found " + shown.size() + " of " + uniqAll.size() + " customers (all team)"));
        if (shown.isEmpty()) {
            cardsBox.addView(infoCard(act, p, "No matching customers",
                    q.isEmpty() ? "Change member or filter."
                            : "No customer found for \"" + q + "\". Check phone, name, city or remark."));
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            final TeamAdminSync.TeamCustomer cu = shown.get(i);
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12), UiKit.dp(act, 14), UiKit.dp(act, 12));
            card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 14)));

            LinearLayout top = new LinearLayout(act); top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout info = new LinearLayout(act); info.setOrientation(LinearLayout.VERTICAL);
            TextView tvOwner = new TextView(act);
            tvOwner.setText(SharedCustomerHelper.SHARED_OWNER.equals(cu.ownerKey) ? "Team Shared" : "Member: " + ownerName(st.snap, cu.ownerKey)); tvOwner.setTextColor(p.accent);
            tvOwner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f); tvOwner.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            info.addView(tvOwner);
            TextView tvName = new TextView(act);
            tvName.setText(cu.name); tvName.setTextColor(p.text); tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            info.addView(tvName);
            TextView tvSub = new TextView(act);
            tvSub.setText(cu.phone + (cu.city.isEmpty() ? "" : " \u2022 " + cu.city));
            tvSub.setTextColor(p.subtext); tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            info.addView(tvSub);
            top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView favBtn = new TextView(act);
            favBtn.setText(cu.favorite ? "\u2764\uFE0F" : "\uD83E\uDD0D"); favBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
            favBtn.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 2), UiKit.dp(act, 4), UiKit.dp(act, 2));
            favBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cu.favorite = !cu.favorite;
                    TeamAdminSync.updateCustomerAsync(cu, false, new TeamAdminSync.OpCallback() {
                        @Override public void onResult(boolean ok, String err) { toast(act, ok ? "Updated" : "Failed: " + err); if (ok) { reload.run(); if (onChanged != null) onChanged.run(); } }
                    });
                }
            });
            top.addView(favBtn); card.addView(top);

            if (!cu.notes.isEmpty()) {
                TextView tvNotes = new TextView(act);
                tvNotes.setText(cu.notes); tvNotes.setTextColor(p.text); tvNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                LinearLayout.LayoutParams nLp = UiKit.fullWidthLp(act, 8); nLp.topMargin = UiKit.dp(act, 6);
                card.addView(tvNotes, nLp);
            } else { card.addView(new View(act), new LinearLayout.LayoutParams(1, UiKit.dp(act, 8))); }

            LinearLayout acts = new LinearLayout(act); acts.setOrientation(LinearLayout.HORIZONTAL);
            acts.addView(actionBtn(act, "Call", p.inputBg, p.text, p.border, new View.OnClickListener() { @Override public void onClick(View v) { EnquiryDialogs.dialPhone(act, cu.phone); } }), actMargin(act));
            acts.addView(actionBtn(act, "WhatsApp", EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0, new View.OnClickListener() { @Override public void onClick(View v) { EnquiryDialogs.openWhatsApp(act, cu.phone, "Hello " + cu.name + ","); } }), actMargin(act));
            acts.addView(actionBtn(act, "Edit", p.inputBg, p.text, p.border, new View.OnClickListener() { @Override public void onClick(View v) { showEditCustomerDialog(act, p, cu, reload, onChanged); } }), actMargin(act));
            int errBg = Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
            acts.addView(actionBtn(act, "Delete", errBg, p.err, 0, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p)).setTitle("Delete Customer?")
                            .setMessage("Remove " + cu.name + " from team cloud?").setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    TeamAdminSync.updateCustomerAsync(cu, true, new TeamAdminSync.OpCallback() {
                                        @Override public void onResult(boolean ok, String err) { toast(act, ok ? "Deleted" : "Failed: " + err); if (ok) { reload.run(); if (onChanged != null) onChanged.run(); } }
                                    });
                                }
                            }).show();
                }
            }));
            card.addView(acts);
            cardsBox.addView(card, UiKit.fullWidthLp(act, 10));
        }
    }
}

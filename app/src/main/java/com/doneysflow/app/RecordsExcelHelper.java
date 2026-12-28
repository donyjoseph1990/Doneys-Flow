package com.doneysflow.app;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class RecordsExcelHelper {
    public static final int REQ_EXPORT_XLSX = 4401;
    private static byte[] pendingBytes = null;
    private static String pendingName = "doneys-flow.xlsx";

    public static View buildRecordsTab(
            final Activity act, final UserDb db,
            final EnquiryStore store, final Runnable onRefresh) {
        ThemeEngine.Palette p = ThemeEngine.current(act);
        ScrollView sv = new ScrollView(act);
        sv.setFillViewport(true);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14),
                UiKit.dp(act, 16), UiKit.dp(act, 28));
        sv.addView(body);

        TextView title = new TextView(act);
        title.setText("Records & Excel Export");
        title.setTextColor(p.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(title);

        TextView sub = new TextView(act);
        sub.setText("Export your enquiries, logs & customers (.xlsx)");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        body.addView(sub, UiKit.fullWidthLp(act, 16));

        int[] counts = countLocal(db, store);
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(statBox(act, p, String.valueOf(counts[0]), "Enquiries"),
                wLp(act, 0, 5));
        row.addView(statBox(act, p, String.valueOf(counts[1]), "Logs"),
                wLp(act, 3, 3));
        row.addView(statBox(act, p, String.valueOf(counts[2]), "Customers"),
                wLp(act, 5, 0));
        body.addView(row, UiKit.fullWidthLp(act, 16));

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 16),
                UiKit.dp(act, 16), UiKit.dp(act, 16));
        card.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 16)));

        TextView ch = new TextView(act);
        ch.setText("My Excel Report (.xlsx)");
        ch.setTextColor(p.text);
        ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        ch.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(ch);

        TextView cd = new TextView(act);
        cd.setText("Includes 3 sheets: Enquiries (with Exchange & "
                + "Allotted By), Follow-Up Logs & Customers. "
                + "Malayalam text is supported.");
        cd.setTextColor(p.subtext);
        cd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 14);
        dLp.topMargin = UiKit.dp(act, 4);
        card.addView(cd, dLp);

        Button btnExp = UiKit.primaryButton(act,
                "Export My Data to Excel (.xlsx)");
        btnExp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                exportUserExcel(act, db, store);
            }
        });
        card.addView(btnExp, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));
        body.addView(card, UiKit.fullWidthLp(act, 12));

        TextView btnRef = EnquiryViews.outlinedChip(act, p,
                "Sync & Refresh Data", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (onRefresh != null) onRefresh.run();
            }
        });
        btnRef.setGravity(Gravity.CENTER);
        body.addView(btnRef, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    public static void launchSave(Activity act, String fileName, byte[] data) {
        if (act == null || data == null) return;
        pendingBytes = data;
        pendingName = fileName;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(XlsxExporter.MIME);
        i.putExtra(Intent.EXTRA_TITLE, fileName);
        try {
            act.startActivityForResult(i, REQ_EXPORT_XLSX);
        } catch (Exception ex) {
            pendingBytes = null;
            toast(act, "No file picker available");
        }
    }

    public static boolean handleActivityResult(
            Activity act, int req, int res, Intent data) {
        if (req != REQ_EXPORT_XLSX) return false;
        byte[] bytes = pendingBytes;
        String name = pendingName;
        pendingBytes = null;
        if (res != Activity.RESULT_OK || data == null
                || data.getData() == null || bytes == null) {
            return true;
        }
        Uri uri = data.getData();
        boolean ok = XlsxExporter.writeToUri(act, uri, bytes);
        toast(act, ok ? "Saved: " + name : "Excel export failed");
        return true;
    }

    public static void exportUserExcel(
            Activity act, UserDb db, EnquiryStore store) {
        try {
            List<Enquiry> enqs = store.getAll();
            List<String[]> eRows = new ArrayList<String[]>();
            List<String[]> lRows = new ArrayList<String[]>();
            for (int i = 0; i < enqs.size(); i++) {
                Enquiry e = enqs.get(i);
                eRows.add(new String[]{
                        e.code, e.name, e.phone, e.model, e.city,
                        e.source, e.finance, e.budget, e.status,
                        e.followUpDate, e.nextFollowUpDate, e.remark,
                        e.testDrive ? "Yes" : "No",
                        e.homeMeet ? "Yes" : "No",
                        e.favorite ? "Yes" : "No",
                        e.hasExchange ? "Yes" : "No",
                        e.exchangeModel, e.exchangeYear, e.exchangeKm,
                        e.exchangeOwnership, e.exchangeValue,
                        e.exchangeRemark, e.allottedByName,
                        e.allottedAt, e.prevOwnerName, e.createdAt
                });
                List<Enquiry.FollowUpLog> logs = store.getLogs(e.id);
                for (int j = 0; j < logs.size(); j++) {
                    Enquiry.FollowUpLog l = logs.get(j);
                    lRows.add(new String[]{
                            e.code, e.name, e.model,
                            l.logDate, l.status, l.remark
                    });
                }
            }
            List<String[]> cRows = readCustomersLocal(db);
            List<XlsxExporter.SheetData> sheets =
                    new ArrayList<XlsxExporter.SheetData>();
            sheets.add(new XlsxExporter.SheetData("Enquiries",
                    new String[]{
                            "Code", "Customer Name", "Phone", "Model",
                            "City", "Source", "Purchase", "Budget",
                            "Status", "Follow-Up Date", "Next Follow-Up",
                            "Remark", "Test Drive", "F2F Meet", "Favorite",
                            "Exchange", "Old Model", "Old Year", "KM",
                            "Ownership", "Est. Value", "Exchange Remark",
                            "Allotted By", "Allotted Date", "Prev Owner",
                            "Created Date"
                    }, eRows));
            sheets.add(new XlsxExporter.SheetData("Follow-Up Logs",
                    new String[]{
                            "Code", "Customer", "Model",
                            "Log Date", "Status", "Remark"
                    }, lRows));
            sheets.add(new XlsxExporter.SheetData("Customers",
                    new String[]{
                            "Name", "Phone", "City",
                            "Notes", "Favorite", "Created Date"
                    }, cRows));
            String slug = safeSlug(db.getSessionName());
            String fn = "Flow-" + slug + "-" + EnquiryStore.todayIso()
                    + ".xlsx";
            launchSave(act, fn, XlsxExporter.build(sheets));
        } catch (Exception ex) {
            toast(act, "Export error: " + ex.getMessage());
        }
    }

    public static void exportTeamExcel(
            Activity act, TeamAdminSync.TeamSnapshot snap) {
        try {
            List<String[]> uRows = new ArrayList<String[]>();
            for (int i = 0; i < snap.users.size(); i++) {
                TeamAdminSync.TeamUser u = snap.users.get(i);
                int tot = 0, due = 0, td = 0, bk = 0, ex = 0, cuCnt = 0;
                for (int j = 0; j < snap.enquiries.size(); j++) {
                    TeamAdminSync.TeamEnquiry e = snap.enquiries.get(j);
                    if (!u.ownerKey.equals(e.ownerKey)) continue;
                    tot++;
                    if (!"Delivered".equalsIgnoreCase(e.status)
                            && !"Lost".equalsIgnoreCase(e.status)
                            && !e.nextFollowUpDate.isEmpty()
                            && e.nextFollowUpDate.compareTo(
                                    EnquiryStore.todayIso()) <= 0) due++;
                    if (e.testDrive) td++;
                    if ("Booked".equalsIgnoreCase(e.status)
                            || "Delivered".equalsIgnoreCase(e.status)) bk++;
                    if (e.hasExchange) ex++;
                }
                for (int j = 0; j < snap.customers.size(); j++) {
                    if (u.ownerKey.equals(snap.customers.get(j).ownerKey))
                        cuCnt++;
                }
                uRows.add(new String[]{
                        u.name, u.phone, u.email,
                        u.isAdmin ? "ADMIN" : "MEMBER",
                        u.isActive ? "Active" : "Inactive",
                        String.valueOf(tot), String.valueOf(due),
                        String.valueOf(td), String.valueOf(bk),
                        String.valueOf(ex), String.valueOf(cuCnt)
                });
            }
            List<String[]> eRows = new ArrayList<String[]>();
            for (int i = 0; i < snap.enquiries.size(); i++) {
                TeamAdminSync.TeamEnquiry e = snap.enquiries.get(i);
                TeamAdminSync.TeamUser ow = findUser(snap, e.ownerKey);
                eRows.add(new String[]{
                        ow != null ? ow.name : "Member",
                        ow != null ? ow.phone : "",
                        ow != null ? ow.email : "",
                        e.code, e.name, e.phone, e.model, e.city,
                        e.source, e.finance, e.budget, e.status,
                        e.followUpDate, e.nextFollowUpDate, e.remark,
                        e.testDrive ? "Yes" : "No",
                        e.homeMeet ? "Yes" : "No",
                        e.favorite ? "Yes" : "No",
                        e.hasExchange ? "Yes" : "No",
                        e.exchangeModel, e.exchangeYear, e.exchangeKm,
                        e.exchangeOwnership, e.exchangeValue,
                        e.exchangeRemark, e.allottedByName,
                        e.allottedAt, e.prevOwnerName, e.createdAt
                });
            }
            List<String[]> cRows = new ArrayList<String[]>();
            for (int i = 0; i < snap.customers.size(); i++) {
                TeamAdminSync.TeamCustomer c = snap.customers.get(i);
                TeamAdminSync.TeamUser ow = findUser(snap, c.ownerKey);
                cRows.add(new String[]{
                        ow != null ? ow.name : "Member",
                        ow != null ? ow.phone : "",
                        c.name, c.phone, c.city, c.notes,
                        c.favorite ? "Yes" : "No", c.createdAt
                });
            }
            List<XlsxExporter.SheetData> sheets =
                    new ArrayList<XlsxExporter.SheetData>();
            sheets.add(new XlsxExporter.SheetData("Team Summary",
                    new String[]{
                            "Member Name", "Phone", "Email", "Role",
                            "Account Status", "Total Enquiries",
                            "Due / Overdue", "Test Drives",
                            "Booked / Delivered", "Exchange", "Customers"
                    }, uRows));
            sheets.add(new XlsxExporter.SheetData("All Enquiries",
                    new String[]{
                            "Member Name", "Member Phone", "Member Email",
                            "Code", "Customer Name", "Customer Phone",
                            "Model", "City", "Source", "Purchase", "Budget",
                            "Status", "Follow-Up Date", "Next Follow-Up",
                            "Remark", "Test Drive", "F2F Meet", "Favorite",
                            "Exchange", "Old Model", "Old Year", "KM",
                            "Ownership", "Est. Value", "Exchange Remark",
                            "Allotted By", "Allotted Date", "Prev Owner",
                            "Created Date"
                    }, eRows));
            sheets.add(new XlsxExporter.SheetData("All Customers",
                    new String[]{
                            "Member Name", "Member Phone",
                            "Customer Name", "Phone", "City", "Notes",
                            "Favorite", "Created Date"
                    }, cRows));
            String fn = "Flow-Team-" + EnquiryStore.todayIso() + ".xlsx";
            launchSave(act, fn, XlsxExporter.build(sheets));
        } catch (Exception ex) {
            toast(act, "Team export error: " + ex.getMessage());
        }
    }

    private static TeamAdminSync.TeamUser findUser(
            TeamAdminSync.TeamSnapshot snap, String key) {
        if (key == null) return null;
        for (int i = 0; i < snap.users.size(); i++) {
            if (key.equals(snap.users.get(i).ownerKey))
                return snap.users.get(i);
        }
        return null;
    }

    private static int[] countLocal(UserDb db, EnquiryStore store) {
        int enq = 0, logs = 0, cust = 0;
        try {
            List<Enquiry> list = store.getAll();
            enq = list.size();
        } catch (Exception ignored) {}
        try {
            Cursor c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM follow_up_logs", null);
            try { if (c.moveToFirst()) logs = c.getInt(0); }
            finally { c.close(); }
        } catch (Exception ignored) {}
        try {
            Cursor c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM customers", null);
            try { if (c.moveToFirst()) cust = c.getInt(0); }
            finally { c.close(); }
        } catch (Exception ignored) {}
        return new int[]{enq, logs, cust};
    }

    private static List<String[]> readCustomersLocal(UserDb db) {
        List<String[]> out = new ArrayList<String[]>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT * FROM customers ORDER BY name ASC", null);
            int iN = c.getColumnIndex("name");
            int iP = c.getColumnIndex("phone");
            int iC = c.getColumnIndex("city");
            int iNo = c.getColumnIndex("notes");
            int iF = c.getColumnIndex("is_favorite");
            int iCr = c.getColumnIndex("created_at");
            while (c.moveToNext()) {
                out.add(new String[]{
                        iN >= 0 ? safe(c.getString(iN)) : "",
                        iP >= 0 ? safe(c.getString(iP)) : "",
                        iC >= 0 ? safe(c.getString(iC)) : "",
                        iNo >= 0 ? safe(c.getString(iNo)) : "",
                        (iF >= 0 && c.getInt(iF) == 1) ? "Yes" : "No",
                        iCr >= 0 ? safe(c.getString(iCr)) : ""
                });
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private static LinearLayout statBox(
            Activity act, ThemeEngine.Palette p, String val, String lbl) {
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 12),
                UiKit.dp(act, 10), UiKit.dp(act, 12));
        b.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));
        TextView tvV = new TextView(act);
        tvV.setText(val);
        tvV.setTextColor(p.accent);
        tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        tvV.setTypeface(Typeface.DEFAULT_BOLD);
        TextView tvL = new TextView(act);
        tvL.setText(lbl);
        tvL.setTextColor(p.subtext);
        tvL.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.addView(tvV);
        b.addView(tvL);
        return b;
    }

    private static LinearLayout.LayoutParams wLp(
            Activity act, int lDp, int rDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = UiKit.dp(act, lDp);
        lp.rightMargin = UiKit.dp(act, rDp);
        return lp;
    }

    private static String safeSlug(String s) {
        String t = s == null ? "User"
                : s.replaceAll("[^A-Za-z0-9]+", "_").trim();
        return t.isEmpty() ? "User" : t;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static void toast(Activity act, String m) {
        Toast.makeText(act, m, Toast.LENGTH_SHORT).show();
    }
}

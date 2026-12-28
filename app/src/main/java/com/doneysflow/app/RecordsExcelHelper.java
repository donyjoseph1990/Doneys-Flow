package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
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

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RecordsExcelHelper {
    public static final int REQ_EXPORT_XLSX = 4401;
    public static final int REQ_IMPORT_XLSX = 4402;

    public static final String[] ENQ_HEADERS = {
            "Code", "Customer Name", "Phone", "Model", "City", "Source",
            "Purchase", "Budget", "Status", "Follow-Up Date",
            "Next Follow-Up", "Remark", "Test Drive", "F2F Meet",
            "Favorite", "Exchange", "Old Model", "Old Year", "KM",
            "Ownership", "Est. Value", "Exchange Remark", "Allotted By",
            "Allotted Date", "Prev Owner", "Created Date"
    };
    public static final String[] LOG_HEADERS = {
            "Code", "Customer", "Model", "Log Date", "Status", "Remark"
    };
    public static final String[] CUST_HEADERS = {
            "Name", "Phone", "City", "Notes", "Favorite", "Created Date"
    };

    private static byte[] pendingBytes = null;
    private static String pendingName = "doneys-flow.xlsx";
    private static UserDb pendingDb = null;
    private static EnquiryStore pendingStore = null;
    private static Runnable pendingRefresh = null;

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
        title.setText("Records & Excel Backup");
        title.setTextColor(p.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(title);

        TextView sub = new TextView(act);
        sub.setText("Export & Import enquiries, logs & customers (.xlsx)");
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

        LinearLayout exCard = makeCard(act, p);
        exCard.addView(cardTitle(act, p, "My Excel Report (.xlsx)"));
        exCard.addView(cardDesc(act, p,
                "3 sheets: Enquiries, Follow-Up Logs & Customers. "
                + "Same format is used for Import & Malayalam works."),
                topMargin(act, 14, 4));
        Button btnExp = UiKit.primaryButton(act,
                "Export My Data to Excel (.xlsx)");
        btnExp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                exportUserExcel(act, db, store);
            }
        });
        exCard.addView(btnExp, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));
        body.addView(exCard, UiKit.fullWidthLp(act, 12));

        LinearLayout imCard = makeCard(act, p);
        imCard.addView(cardTitle(act, p, "Import Excel (.xlsx)"));
        imCard.addView(cardDesc(act, p,
                "Edit an exported file or fill the blank template and "
                + "import back. Matching Code or Phone+Model updates "
                + "existing records (no duplicates) & syncs to cloud."),
                topMargin(act, 14, 4));
        Button btnImp = UiKit.primaryButton(act,
                "Import Excel File (.xlsx)");
        btnImp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                launchImport(act, db, store, onRefresh);
            }
        });
        imCard.addView(btnImp, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));

        TextView btnTpl = EnquiryViews.outlinedChip(act, p,
                "Download Blank Template (.xlsx)",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                downloadTemplate(act);
            }
        });
        btnTpl.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = UiKit.fullWidthLp(act, 0);
        tLp.topMargin = UiKit.dp(act, 10);
        imCard.addView(btnTpl, tLp);
        body.addView(imCard, UiKit.fullWidthLp(act, 12));

        LinearLayout toolCard = makeCard(act, p);
        toolCard.addView(cardTitle(act, p, "Tools & PDF Reports"));
        toolCard.addView(cardDesc(act, p,
                "Calculate showroom loan EMI or share full enquiries "
                + "report as PDF (Malayalam supported)."),
                topMargin(act, 14, 4));
        Button btnEmi = UiKit.primaryButton(act, "Car Loan EMI Calculator");
        btnEmi.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                EmiCalculatorDialog.show(act);
            }
        });
        toolCard.addView(btnEmi, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));
        TextView btnPdf = EnquiryViews.outlinedChip(act, p,
                "Share / Save Enquiries Report (PDF)",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                PdfShareHelper.showReportPdfOptions(act, db, store);
            }
        });
        btnPdf.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pLp = UiKit.fullWidthLp(act, 0);
        pLp.topMargin = UiKit.dp(act, 10);
        toolCard.addView(btnPdf, pLp);
        body.addView(toolCard, UiKit.fullWidthLp(act, 12));

        LinearLayout dbCard = makeCard(act, p);
        dbCard.addView(cardTitle(act, p, "Database Backup (.db)"));
        dbCard.addView(cardDesc(act, p,
                "Save a complete local SQLite backup or restore "
                + "from a .db file (merges safely into your account)."),
                topMargin(act, 14, 4));
        Button btnDbExp = UiKit.primaryButton(act,
                "Export SQLite Backup (.db)");
        btnDbExp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DbBackupHelper.launchExport(act, db);
            }
        });
        dbCard.addView(btnDbExp, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 48)));
        TextView btnDbImp = EnquiryViews.outlinedChip(act, p,
                "Restore SQLite Backup (.db)",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                DbBackupHelper.launchRestore(act, db, onRefresh);
            }
        });
        btnDbImp.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams diLp = UiKit.fullWidthLp(act, 0);
        diLp.topMargin = UiKit.dp(act, 10);
        dbCard.addView(btnDbImp, diLp);
        body.addView(dbCard, UiKit.fullWidthLp(act, 12));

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

    private static void launchImport(
            Activity act, UserDb db, EnquiryStore store, Runnable onRefresh) {
        pendingDb = db;
        pendingStore = store;
        pendingRefresh = onRefresh;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                XlsxExporter.MIME,
                "application/octet-stream",
                "application/vnd.ms-excel"
        });
        try {
            act.startActivityForResult(i, REQ_IMPORT_XLSX);
        } catch (Exception ex) {
            pendingDb = null; pendingStore = null; pendingRefresh = null;
            toast(act, "No file picker available");
        }
    }

    public static boolean handleActivityResult(
            Activity act, int req, int res, Intent data) {
        if (req == REQ_EXPORT_XLSX) {
            byte[] bytes = pendingBytes;
            String name = pendingName;
            pendingBytes = null;
            if (res != Activity.RESULT_OK || data == null
                    || data.getData() == null || bytes == null) return true;
            boolean ok = XlsxExporter.writeToUri(act, data.getData(), bytes);
            toast(act, ok ? "Saved: " + name : "Excel export failed");
            return true;
        }
        if (req == REQ_IMPORT_XLSX) {
            UserDb db = pendingDb;
            EnquiryStore store = pendingStore;
            Runnable ref = pendingRefresh;
            pendingDb = null; pendingStore = null; pendingRefresh = null;
            if (res != Activity.RESULT_OK || data == null
                    || data.getData() == null || db == null
                    || store == null) return true;
            startImportAsync(act, db, store, data.getData(), ref);
            return true;
        }
        if (PdfShareHelper.handleActivityResult(act, req, res, data))
            return true;
        if (DbBackupHelper.handleActivityResult(act, req, res, data))
            return true;
        return false;
    }

    public static void downloadTemplate(Activity act) {
        try {
            List<String[]> guide = new ArrayList<String[]>();
            guide.add(new String[]{"Enquiries",
                    "Required: Customer Name & Model. Leave Code blank "
                    + "for auto ID (ENQ-xxx)."});
            guide.add(new String[]{"Status",
                    "Hot, Warm, Cold, Booked, Delivered, Lost"});
            guide.add(new String[]{"Dates",
                    "Use YYYY-MM-DD (e.g. 2026-12-28) or Excel date"});
            guide.add(new String[]{"Yes / No Columns",
                    "Test Drive, F2F Meet, Favorite, Exchange"});
            guide.add(new String[]{"Ownership",
                    "1st Owner, 2nd Owner, 3rd Owner, 4th+ Owner, "
                    + "Company / Corporate"});
            guide.add(new String[]{"Follow-Up Logs",
                    "Links to Enquiries by Code (or Customer + Model)"});
            guide.add(new String[]{"Customers",
                    "Required: Name. Matches existing by Phone"});
            guide.add(new String[]{"Updates",
                    "Keep same Code (or Phone + Model) to update; "
                    + "Guide sheet is ignored on import."});

            List<XlsxExporter.SheetData> sheets =
                    new ArrayList<XlsxExporter.SheetData>();
            sheets.add(new XlsxExporter.SheetData(
                    "Enquiries", ENQ_HEADERS, new ArrayList<String[]>()));
            sheets.add(new XlsxExporter.SheetData(
                    "Follow-Up Logs", LOG_HEADERS, new ArrayList<String[]>()));
            sheets.add(new XlsxExporter.SheetData(
                    "Customers", CUST_HEADERS, new ArrayList<String[]>()));
            sheets.add(new XlsxExporter.SheetData(
                    "Guide", new String[]{"Field / Sheet", "Instructions"},
                    guide));
            launchSave(act, "Flow-Template.xlsx", XlsxExporter.build(sheets));
        } catch (Exception ex) {
            toast(act, "Template error: " + ex.getMessage());
        }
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
            sheets.add(new XlsxExporter.SheetData(
                    "Enquiries", ENQ_HEADERS, eRows));
            sheets.add(new XlsxExporter.SheetData(
                    "Follow-Up Logs", LOG_HEADERS, lRows));
            sheets.add(new XlsxExporter.SheetData(
                    "Customers", CUST_HEADERS, cRows));
            String fn = "Flow-" + safeSlug(db.getSessionName()) + "-"
                    + EnquiryStore.todayIso() + ".xlsx";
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
            Map<String, TeamAdminSync.TeamEnquiry> eByUid =
                    new HashMap<String, TeamAdminSync.TeamEnquiry>();
            for (int i = 0; i < snap.enquiries.size(); i++) {
                TeamAdminSync.TeamEnquiry te = snap.enquiries.get(i);
                if (!te.syncUid.isEmpty()) eByUid.put(te.syncUid, te);
            }
            List<String[]> lRows = new ArrayList<String[]>();
            for (int i = 0; i < snap.logs.size(); i++) {
                TeamAdminSync.TeamLog tl = snap.logs.get(i);
                TeamAdminSync.TeamEnquiry te = eByUid.get(tl.enquiryUid);
                String okKey = tl.ownerKey.isEmpty() && te != null
                        ? te.ownerKey : tl.ownerKey;
                TeamAdminSync.TeamUser ow = findUser(snap, okKey);
                lRows.add(new String[]{
                        ow != null ? ow.name : "Member",
                        ow != null ? ow.phone : "",
                        te != null ? te.code : "",
                        te != null ? te.name : "",
                        te != null ? te.model : "",
                        tl.logDate, tl.status, tl.remark
                });
            }
            sheets.add(new XlsxExporter.SheetData("All Follow-Up Logs",
                    new String[]{
                            "Member Name", "Member Phone", "Code",
                            "Customer Name", "Model", "Log Date",
                            "Status", "Remark"
                    }, lRows));
            launchSave(act, "Flow-Team-" + EnquiryStore.todayIso() + ".xlsx",
                    XlsxExporter.build(sheets));
        } catch (Exception ex) {
            toast(act, "Team export error: " + ex.getMessage());
        }
    }

    private static void startImportAsync(
            final Activity act, final UserDb db, final EnquiryStore store,
            final Uri uri, final Runnable onRefresh) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final AlertDialog wait = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Importing Excel...")
                .setMessage("Reading sheets & updating local data.")
                .setCancelable(false).create();
        wait.show();
        new Thread(new Runnable() {
            @Override public void run() {
                String msg = "";
                boolean ok = false;
                try {
                    InputStream is = act.getContentResolver()
                            .openInputStream(uri);
                    if (is == null) throw new Exception("Cannot open file");
                    XlsxImporter.WorkbookData wb;
                    try { wb = XlsxImporter.read(is); }
                    finally { try { is.close(); } catch (Exception ignored) {} }
                    msg = runImportTx(db, store, wb);
                    ok = true;
                } catch (Exception ex) {
                    msg = "Import failed: " + safe(ex.getMessage());
                }
                final String outMsg = msg;
                final boolean outOk = ok;
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing() || act.isDestroyed()) return;
                        if (wait.isShowing()) wait.dismiss();
                        new AlertDialog.Builder(
                                act, EnquiryDialogs.dialogTheme(p))
                                .setTitle(outOk ? "Import Complete"
                                        : "Import Failed")
                                .setMessage(outMsg)
                                .setPositiveButton("OK", null).show();
                        if (outOk && onRefresh != null) onRefresh.run();
                    }
                });
            }
        }).start();
    }

    private static String runImportTx(
            UserDb db, EnquiryStore store, XlsxImporter.WorkbookData wb) {
        SQLiteDatabase sql = db.getWritableDatabase();
        long now = System.currentTimeMillis();
        Map<String, Long> codeToId = new HashMap<String, Long>();
        Map<String, Long> nmMdToId = new HashMap<String, Long>();
        int[] eCnt = {0, 0, 0}, lCnt = {0, 0}, cCnt = {0, 0, 0};

        List<String[]> enqSheet = wb.getSheet("enquiries");
        List<String[]> logSheet = wb.getSheet(
                "follow-up logs", "follow up logs", "logs");
        List<String[]> custSheet = wb.getSheet("customers");
        if (enqSheet == null && logSheet == null && custSheet == null) {
            throw new IllegalArgumentException(
                    "No matching sheets found. Expected: Enquiries, "
                    + "Follow-Up Logs or Customers.");
        }

        sql.beginTransaction();
        try {
            if (enqSheet != null) {
                importEnquiries(sql, db, store, enqSheet, now, eCnt,
                        codeToId, nmMdToId);
            } else {
                loadEnqIndex(store, codeToId, nmMdToId);
            }
            if (logSheet != null) {
                importLogs(sql, db, logSheet, now, lCnt, codeToId, nmMdToId);
            }
            if (custSheet != null) {
                importCustomers(sql, db, custSheet, now, cCnt);
            }
            sql.setTransactionSuccessful();
        } finally {
            sql.endTransaction();
        }
        AutoBackupManager.notifyDataChanged();
        return "Enquiries: " + eCnt[0] + " added, " + eCnt[1]
                + " updated, " + eCnt[2] + " skipped\n"
                + "Follow-Up Logs: " + lCnt[0] + " added, "
                + lCnt[1] + " skipped\n"
                + "Customers: " + cCnt[0] + " added, " + cCnt[1]
                + " updated, " + cCnt[2] + " skipped\n\n"
                + "Cloud sync will start now.";
    }

    private static void importEnquiries(
            SQLiteDatabase sql, UserDb db, EnquiryStore store,
            List<String[]> rows, long now, int[] cnt,
            Map<String, Long> codeToId, Map<String, Long> nmMdToId) {
        if (rows.size() <= 1) return;
        Map<String, Integer> cm = colMap(rows.get(0));
        Set<String> cols = tableCols(sql, "enquiries");
        List<Enquiry> existing = store.getAll();
        Map<String, Enquiry> byCode = new HashMap<String, Enquiry>();
        Map<String, Enquiry> byPm = new HashMap<String, Enquiry>();
        for (int i = 0; i < existing.size(); i++) {
            Enquiry ex = existing.get(i);
            if (!ex.code.isEmpty())
                byCode.put(ex.code.toUpperCase(Locale.US), ex);
            String pm = pmKey(ex.phone, ex.model);
            if (!pm.isEmpty()) byPm.put(pm, ex);
        }
        int maxSeq = readSeq(sql);
        for (int r = 1; r < rows.size(); r++) {
            String[] row = rows.get(r);
            String nm = get(row, cm, "customer name", "name");
            String md = get(row, cm, "model", "car model");
            if (nm.isEmpty() || md.isEmpty()) { cnt[2]++; continue; }
            String code = get(row, cm, "code", "enquiry id");
            String ph = get(row, cm, "phone", "mobile");
            Enquiry hit = null;
            if (!code.isEmpty()) hit = byCode.get(code.toUpperCase(Locale.US));
            if (hit == null) {
                String pm = pmKey(ph, md);
                if (!pm.isEmpty()) hit = byPm.get(pm);
            }
            boolean isNew = (hit == null);
            Enquiry e = isNew ? new Enquiry() : hit;
            if (isNew && !code.isEmpty()) e.code = code;
            e.name = nm; e.model = md;
            if (isNew || !ph.isEmpty()) e.phone = ph;
            setStr(e, row, cm, isNew);
            setBoolAndEx(e, row, cm, isNew);
            if (isNew) {
                if (e.status.isEmpty()) e.status = "Warm";
                if (e.createdAt.isEmpty()) e.createdAt = EnquiryStore.todayIso();
                store.insert(e);
                cnt[0]++;
            } else {
                store.update(e);
                cnt[1]++;
            }
            touchSync(sql, "enquiries", e.id, cols, db.getOwnerKey(), now);
            maxSeq = Math.max(maxSeq, parseEnqSeq(e.code));
            if (!e.code.isEmpty()) {
                byCode.put(e.code.toUpperCase(Locale.US), e);
                codeToId.put(e.code.toUpperCase(Locale.US), e.id);
            }
            String pm2 = pmKey(e.phone, e.model);
            if (!pm2.isEmpty()) byPm.put(pm2, e);
            nmMdToId.put(nmKey(e.name, e.model), e.id);
        }
        saveSeq(sql, maxSeq);
    }

    private static void importLogs(
            SQLiteDatabase sql, UserDb db, List<String[]> rows,
            long now, int[] cnt,
            Map<String, Long> codeToId, Map<String, Long> nmMdToId) {
        if (rows.size() <= 1) return;
        Map<String, Integer> cm = colMap(rows.get(0));
        Set<String> cols = tableCols(sql, "follow_up_logs");
        Set<String> enqCols = tableCols(sql, "enquiries");
        Set<String> seen = new HashSet<String>();
        Cursor c = sql.rawQuery(
                "SELECT enquiry_id, log_date, status, remark "
                + "FROM follow_up_logs", null);
        try {
            while (c.moveToNext()) {
                seen.add(c.getLong(0) + "|" + safe(c.getString(1))
                        + "|" + safe(c.getString(2)).toLowerCase(Locale.US)
                        + "|" + safe(c.getString(3)).toLowerCase(Locale.US));
            }
        } finally { c.close(); }

        for (int r = 1; r < rows.size(); r++) {
            String[] row = rows.get(r);
            String rm = get(row, cm, "remark", "note");
            if (rm.isEmpty()) { cnt[1]++; continue; }
            String code = get(row, cm, "code", "enquiry id");
            String cu = get(row, cm, "customer", "customer name", "name");
            String md = get(row, cm, "model", "car model");
            Long eid = code.isEmpty() ? null
                    : codeToId.get(code.toUpperCase(Locale.US));
            if (eid == null) eid = nmMdToId.get(nmKey(cu, md));
            if (eid == null) { cnt[1]++; continue; }
            String ld = XlsxImporter.normalizeDate(
                    get(row, cm, "log date", "date"));
            if (ld.isEmpty()) ld = EnquiryStore.todayIso();
            String st = get(row, cm, "status");
            String key = eid + "|" + ld + "|"
                    + st.toLowerCase(Locale.US) + "|"
                    + rm.toLowerCase(Locale.US);
            if (seen.contains(key)) { cnt[1]++; continue; }

            ContentValues cv = new ContentValues();
            cv.put("enquiry_id", eid);
            cv.put("log_date", ld);
            cv.put("status", st.isEmpty() ? "Warm" : st);
            cv.put("remark", rm);
            if (cols.contains("sync_uid"))
                cv.put("sync_uid", UUID.randomUUID().toString());
            if (cols.contains("owner_key"))
                cv.put("owner_key", db.getOwnerKey());
            if (cols.contains("enquiry_uid")
                    && enqCols.contains("sync_uid"))
                cv.put("enquiry_uid", readSyncUid(sql, "enquiries", eid));
            if (cols.contains("updated_at")) cv.put("updated_at", now);
            if (cols.contains("deleted")) cv.put("deleted", 0);
            sql.insert("follow_up_logs", null, cv);
            seen.add(key);
            cnt[0]++;
        }
    }

    private static void importCustomers(
            SQLiteDatabase sql, UserDb db, List<String[]> rows,
            long now, int[] cnt) {
        if (rows.size() <= 1) return;
        Map<String, Integer> cm = colMap(rows.get(0));
        Set<String> cols = tableCols(sql, "customers");
        Map<String, Long> byPh = new HashMap<String, Long>();
        Map<String, Long> byNm = new HashMap<String, Long>();
        Cursor c = sql.rawQuery("SELECT * FROM customers", null);
        try {
            int iId = c.getColumnIndex("id");
            int iN = c.getColumnIndex("name");
            int iP = c.getColumnIndex("phone");
            while (c.moveToNext()) {
                long id = iId >= 0 ? c.getLong(iId) : -1L;
                String nm = iN >= 0 ? safe(c.getString(iN)) : "";
                String ph = digits(iP >= 0 ? c.getString(iP) : "");
                if (id <= 0) continue;
                if (ph.length() >= 7) byPh.put(ph, id);
                if (!nm.isEmpty()) byNm.put(nm.toLowerCase(Locale.US), id);
            }
        } finally { c.close(); }

        for (int r = 1; r < rows.size(); r++) {
            String[] row = rows.get(r);
            String nm = get(row, cm, "name", "customer name");
            if (nm.isEmpty()) { cnt[2]++; continue; }
            String ph = get(row, cm, "phone", "mobile");
            String d = digits(ph);
            Long hit = d.length() >= 7 ? byPh.get(d) : null;
            if (hit == null && d.isEmpty())
                hit = byNm.get(nm.toLowerCase(Locale.US));

            ContentValues cv = new ContentValues();
            cv.put("name", nm);
            if (hit == null || !ph.isEmpty()) cv.put("phone", ph);
            String ct = get(row, cm, "city");
            String no = get(row, cm, "notes", "note");
            String cr = XlsxImporter.normalizeDate(
                    get(row, cm, "created date"));
            Boolean fv = parseBool(get(row, cm, "favorite"));
            if (cols.contains("city") && (hit == null || !ct.isEmpty()))
                cv.put("city", ct);
            if (cols.contains("notes") && (hit == null || !no.isEmpty()))
                cv.put("notes", no);
            if (cols.contains("is_favorite") && (hit == null || fv != null))
                cv.put("is_favorite", Boolean.TRUE.equals(fv) ? 1 : 0);
            if (cols.contains("created_at") && (hit == null || !cr.isEmpty()))
                cv.put("created_at",
                        cr.isEmpty() ? EnquiryStore.todayIso() : cr);
            if (cols.contains("owner_key"))
                cv.put("owner_key", db.getOwnerKey());
            if (cols.contains("updated_at")) cv.put("updated_at", now);
            if (cols.contains("deleted")) cv.put("deleted", 0);

            long id;
            if (hit == null) {
                if (cols.contains("sync_uid"))
                    cv.put("sync_uid", UUID.randomUUID().toString());
                id = sql.insert("customers", null, cv);
                cnt[0]++;
            } else {
                id = hit;
                sql.update("customers", cv, "id = ?",
                        new String[]{String.valueOf(id)});
                touchSync(sql, "customers", id, cols, db.getOwnerKey(), now);
                cnt[1]++;
            }
            if (d.length() >= 7) byPh.put(d, id);
            byNm.put(nm.toLowerCase(Locale.US), id);
        }
    }

    private static void setStr(
            Enquiry e, String[] row, Map<String, Integer> cm, boolean n) {
        String ct = get(row, cm, "city");
        String sr = get(row, cm, "source");
        String fi = get(row, cm, "purchase", "finance", "purchase type");
        String bg = get(row, cm, "budget");
        String st = get(row, cm, "status");
        String fu = XlsxImporter.normalizeDate(get(row, cm, "follow-up date"));
        String nx = XlsxImporter.normalizeDate(get(row, cm, "next follow-up"));
        String rm = get(row, cm, "remark");
        String ab = get(row, cm, "allotted by");
        String ad = XlsxImporter.normalizeDate(get(row, cm, "allotted date"));
        String po = get(row, cm, "prev owner");
        String cr = XlsxImporter.normalizeDate(get(row, cm, "created date"));
        if (n || !ct.isEmpty()) e.city = ct;
        if (n || !sr.isEmpty()) e.source = sr.isEmpty() ? "Walk-in" : sr;
        if (n || !fi.isEmpty()) e.finance = fi.isEmpty() ? "Finance" : fi;
        if (n || !bg.isEmpty()) e.budget = bg;
        if (n || !st.isEmpty()) e.status = st.isEmpty() ? "Warm" : st;
        if (n || !fu.isEmpty()) e.followUpDate = fu;
        if (n || !nx.isEmpty()) e.nextFollowUpDate = nx;
        if (n || !rm.isEmpty()) e.remark = rm;
        if (!ab.isEmpty()) e.allottedByName = ab;
        if (!ad.isEmpty()) e.allottedAt = ad;
        if (!po.isEmpty()) e.prevOwnerName = po;
        if (!cr.isEmpty()) e.createdAt = cr;
    }

    private static void setBoolAndEx(
            Enquiry e, String[] row, Map<String, Integer> cm, boolean n) {
        Boolean td = parseBool(get(row, cm, "test drive"));
        Boolean f2 = parseBool(get(row, cm, "f2f meet", "home / f2f meet"));
        Boolean fv = parseBool(get(row, cm, "favorite"));
        Boolean ex = parseBool(get(row, cm, "exchange"));
        if (td != null) e.testDrive = td; else if (n) e.testDrive = false;
        if (f2 != null) e.homeMeet = f2; else if (n) e.homeMeet = false;
        if (fv != null) e.favorite = fv; else if (n) e.favorite = false;
        if (ex != null) e.hasExchange = ex; else if (n) e.hasExchange = false;
        String xm = get(row, cm, "old model");
        String xy = get(row, cm, "old year");
        String xk = get(row, cm, "km");
        String xo = get(row, cm, "ownership");
        String xv = get(row, cm, "est. value", "approx value");
        String xr = get(row, cm, "exchange remark");
        if (n || !xm.isEmpty()) e.exchangeModel = xm;
        if (n || !xy.isEmpty()) e.exchangeYear = xy;
        if (n || !xk.isEmpty()) e.exchangeKm = xk;
        if (n || !xo.isEmpty()) e.exchangeOwnership = xo;
        if (n || !xv.isEmpty()) e.exchangeValue = xv;
        if (n || !xr.isEmpty()) e.exchangeRemark = xr;
    }

    private static void loadEnqIndex(
            EnquiryStore store, Map<String, Long> codeToId,
            Map<String, Long> nmMdToId) {
        List<Enquiry> list = store.getAll();
        for (int i = 0; i < list.size(); i++) {
            Enquiry e = list.get(i);
            if (!e.code.isEmpty())
                codeToId.put(e.code.toUpperCase(Locale.US), e.id);
            nmMdToId.put(nmKey(e.name, e.model), e.id);
        }
    }

    private static Set<String> tableCols(SQLiteDatabase sql, String tbl) {
        Set<String> out = new HashSet<String>();
        Cursor c = sql.rawQuery("PRAGMA table_info(" + tbl + ")", null);
        try {
            while (c.moveToNext()) out.add(safe(c.getString(1)));
        } finally { c.close(); }
        return out;
    }

    private static String readSyncUid(SQLiteDatabase sql, String tbl, long id) {
        Cursor c = sql.rawQuery("SELECT sync_uid FROM " + tbl
                + " WHERE id = ?", new String[]{String.valueOf(id)});
        try { return c.moveToFirst() ? safe(c.getString(0)) : ""; }
        finally { c.close(); }
    }

    private static void touchSync(
            SQLiteDatabase sql, String tbl, long id, Set<String> cols,
            String ownerKey, long now) {
        ContentValues cv = new ContentValues();
        if (cols.contains("sync_uid") && readSyncUid(sql, tbl, id).isEmpty())
            cv.put("sync_uid", UUID.randomUUID().toString());
        if (cols.contains("owner_key")) cv.put("owner_key", ownerKey);
        if (cols.contains("updated_at")) cv.put("updated_at", now);
        if (cols.contains("deleted")) cv.put("deleted", 0);
        if (cv.size() > 0) {
            sql.update(tbl, cv, "id = ?", new String[]{String.valueOf(id)});
        }
    }

    private static int readSeq(SQLiteDatabase sql) {
        Cursor c = sql.rawQuery("SELECT v FROM meta WHERE k = 'enq_seq'", null);
        try {
            return c.moveToFirst() ? Integer.parseInt(c.getString(0)) : 101;
        } catch (Exception e) { return 101; }
        finally { c.close(); }
    }

    private static void saveSeq(SQLiteDatabase sql, int seq) {
        ContentValues mv = new ContentValues();
        mv.put("k", "enq_seq");
        mv.put("v", String.valueOf(seq));
        sql.insertWithOnConflict("meta", null, mv,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static int parseEnqSeq(String code) {
        if (code == null || !code.toUpperCase(Locale.US).startsWith("ENQ-"))
            return 0;
        try { return Integer.parseInt(code.substring(4).trim()) + 1; }
        catch (Exception e) { return 0; }
    }

    private static Map<String, Integer> colMap(String[] hdr) {
        Map<String, Integer> m = new HashMap<String, Integer>();
        for (int i = 0; i < hdr.length; i++) {
            String k = safe(hdr[i]).toLowerCase(Locale.US);
            if (!k.isEmpty()) m.put(k, i);
        }
        return m;
    }

    private static String get(
            String[] row, Map<String, Integer> cm, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            Integer idx = cm.get(keys[i]);
            if (idx != null && idx < row.length) return safe(row[idx]);
        }
        return "";
    }

    private static Boolean parseBool(String s) {
        String t = safe(s).toLowerCase(Locale.US);
        if (t.isEmpty()) return null;
        if ("yes".equals(t) || "y".equals(t) || "true".equals(t)
                || "1".equals(t) || "done".equals(t)) return Boolean.TRUE;
        if ("no".equals(t) || "n".equals(t) || "false".equals(t)
                || "0".equals(t) || "pending".equals(t)) return Boolean.FALSE;
        return null;
    }

    private static String pmKey(String ph, String md) {
        String d = digits(ph);
        if (d.length() < 7 || safe(md).isEmpty()) return "";
        return d + "|" + safe(md).toLowerCase(Locale.US);
    }

    private static String nmKey(String nm, String md) {
        return safe(nm).toLowerCase(Locale.US) + "|"
                + safe(md).toLowerCase(Locale.US);
    }

    private static String digits(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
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
        try { enq = store.getAll().size(); } catch (Exception ignored) {}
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
            int iN = c.getColumnIndex("name"), iP = c.getColumnIndex("phone");
            int iC = c.getColumnIndex("city"), iNo = c.getColumnIndex("notes");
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
        } catch (Exception ignored) {}
        finally { if (c != null) c.close(); }
        return out;
    }

    private static LinearLayout makeCard(Activity a, ThemeEngine.Palette p) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(UiKit.dp(a, 16), UiKit.dp(a, 16),
                UiKit.dp(a, 16), UiKit.dp(a, 16));
        c.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(a, 1), UiKit.dp(a, 16)));
        return c;
    }

    private static TextView cardTitle(
            Activity a, ThemeEngine.Palette p, String t) {
        TextView tv = new TextView(a);
        tv.setText(t); tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private static TextView cardDesc(
            Activity a, ThemeEngine.Palette p, String t) {
        TextView tv = new TextView(a);
        tv.setText(t); tv.setTextColor(p.subtext);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        return tv;
    }

    private static LinearLayout.LayoutParams topMargin(
            Activity a, int botDp, int topDp) {
        LinearLayout.LayoutParams lp = UiKit.fullWidthLp(a, botDp);
        lp.topMargin = UiKit.dp(a, topDp);
        return lp;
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
        tvV.setText(val); tvV.setTextColor(p.accent);
        tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        tvV.setTypeface(Typeface.DEFAULT_BOLD);
        TextView tvL = new TextView(act);
        tvL.setText(lbl); tvL.setTextColor(p.subtext);
        tvL.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.addView(tvV); b.addView(tvL);
        return b;
    }

    private static LinearLayout.LayoutParams wLp(Activity a, int l, int r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = UiKit.dp(a, l);
        lp.rightMargin = UiKit.dp(a, r);
        return lp;
    }

    private static String safeSlug(String s) {
        String t = s == null ? "User"
                : s.replaceAll("[^A-Za-z0-9]+", "_").trim();
        return t.isEmpty() ? "User" : t;
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void toast(Activity a, String m) {
        Toast.makeText(a, m, Toast.LENGTH_SHORT).show();
    }
}

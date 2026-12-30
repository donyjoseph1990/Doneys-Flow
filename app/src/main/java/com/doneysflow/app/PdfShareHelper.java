package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PdfShareHelper {
    public static final int REQ_SAVE_PDF = 4403;
    private static final int PAGE_W = 595;
    private static final int PAGE_H = 842;
    private static final int MARGIN = 36;
    private static File pendingSaveFile = null;
    private static String pendingSaveName = "Flow-Report.pdf";

    public static void showEnquiryPdfOptions(
            final Activity act, final Enquiry e,
            final List<Enquiry.FollowUpLog> logs) {
        if (act == null || e == null) return;
        try {
            SharedPreferences sp = act.getSharedPreferences(
                    "doneys_flow_prefs", Context.MODE_PRIVATE);
            String execName = sp.getString("user_name", "Sales Executive");
            String execPhone = sp.getString("user_phone", "");
            String fn = safeName("Flow-" + e.code + "-" + e.name) + ".pdf";
            final File pdf = buildEnquiryPdf(
                    act, e, logs, execName, execPhone, fn);
            String msg = "Enquiry Summary: " + e.name + " (" + e.model + ")";
            showChooser(act, pdf, fn, msg);
        } catch (Exception ex) {
            toast(act, "PDF error: " + safe(ex.getMessage()));
        }
    }

    public static void showTeamEnquiryPdfOptions(
            Activity act, TeamAdminSync.TeamEnquiry te,
            List<TeamAdminSync.TeamLog> teamLogs) {
        if (act == null || te == null) return;
        Enquiry e = new Enquiry();
        e.code = te.code; e.name = te.name; e.phone = te.phone;
        e.model = te.model; e.city = te.city; e.source = te.source;
        e.finance = te.finance; e.budget = te.budget;
        e.followUpDate = te.followUpDate;
        e.nextFollowUpDate = te.nextFollowUpDate;
        e.status = te.status; e.subStatus = te.subStatus; e.currentActivity = te.currentActivity; e.remark = te.remark;
        e.testDrive = te.testDrive; e.homeMeet = te.homeMeet;
        e.favorite = te.favorite; e.hasExchange = te.hasExchange;
        e.exchangeModel = te.exchangeModel;
        e.exchangeYear = te.exchangeYear; e.exchangeKm = te.exchangeKm;
        e.exchangeValue = te.exchangeValue;
        e.exchangeOwnership = te.exchangeOwnership;
        e.exchangeRemark = te.exchangeRemark;
        e.allottedByName = te.allottedByName; e.allottedAt = te.allottedAt;
        e.prevOwnerName = te.prevOwnerName; e.createdAt = te.createdAt;
        List<Enquiry.FollowUpLog> logs = new ArrayList<Enquiry.FollowUpLog>();
        if (teamLogs != null) {
            for (int i = 0; i < teamLogs.size(); i++) {
                TeamAdminSync.TeamLog tl = teamLogs.get(i);
                if (!te.syncUid.isEmpty() && !te.syncUid.equals(tl.enquiryUid))
                    continue;
                Enquiry.FollowUpLog l = new Enquiry.FollowUpLog();
                l.logDate = tl.logDate; l.status = tl.status;
                l.subStatus = tl.subStatus; l.currentActivity = tl.currentActivity;
                l.remark = tl.remark;
                logs.add(l);
            }
        }
        showEnquiryPdfOptions(act, e, logs);
    }

    public static void showReportPdfOptions(
            Activity act, UserDb db, EnquiryStore store) {
        try {
            List<Enquiry> list = store.getAll();
            String fn = safeName("Flow-Report-" + db.getSessionName()
                    + "-" + EnquiryStore.todayIso()) + ".pdf";
            File pdf = buildSummaryReportPdf(
                    act, list, db.getSessionName(), db.getSessionPhone(), fn);
            showChooser(act, pdf, fn,
                    "Doney's Flow Enquiries Report (" + list.size() + " leads)");
        } catch (Exception ex) {
            toast(act, "PDF error: " + safe(ex.getMessage()));
        }
    }

    private static void showChooser(
            final Activity act, final File pdf,
            final String fileName, final String subject) {
        ThemeEngine.Palette p = ThemeEngine.current(act);
        String[] opts = {
                "Share PDF via WhatsApp Business",
                "Share PDF via Email / Other App",
                "Save PDF to Phone"
        };
        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("PDF: " + fileName)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) sharePdf(act, pdf, fileName, subject, true);
                        else if (w == 1)
                            sharePdf(act, pdf, fileName, subject, false);
                        else launchSavePdf(act, pdf, fileName);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void sharePdf(
            Activity act, File pdf, String fileName,
            String subject, boolean waBusinessOnly) {
        Uri uri = PdfShareProvider.uriForFile(pdf.getName());
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, subject);
        i.setClipData(ClipData.newRawUri(fileName, uri));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            if (waBusinessOnly) {
                i.setPackage("com.whatsapp.w4b");
                act.startActivity(i);
            } else {
                act.startActivity(Intent.createChooser(i, "Share PDF"));
            }
        } catch (ActivityNotFoundException ex) {
            toast(act, waBusinessOnly
                    ? "WhatsApp Business not installed"
                    : "No app available to share PDF");
        }
    }

    private static void launchSavePdf(Activity act, File pdf, String fileName) {
        pendingSaveFile = pdf;
        pendingSaveName = fileName;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_TITLE, fileName);
        try {
            act.startActivityForResult(i, REQ_SAVE_PDF);
        } catch (Exception ex) {
            pendingSaveFile = null;
            toast(act, "No file picker available");
        }
    }

    public static boolean handleActivityResult(
            Activity act, int req, int res, Intent data) {
        if (req != REQ_SAVE_PDF) return false;
        File src = pendingSaveFile;
        String name = pendingSaveName;
        pendingSaveFile = null;
        if (res != Activity.RESULT_OK || data == null
                || data.getData() == null || src == null || !src.isFile()) {
            return true;
        }
        try {
            java.io.FileInputStream fis = new java.io.FileInputStream(src);
            OutputStream os = act.getContentResolver()
                    .openOutputStream(data.getData());
            try {
                if (os == null) throw new Exception("Cannot write file");
                byte[] buf = new byte[4096];
                int n;
                while ((n = fis.read(buf)) != -1) os.write(buf, 0, n);
                os.flush();
            } finally {
                fis.close();
                if (os != null) os.close();
            }
            toast(act, "Saved: " + name);
        } catch (Exception ex) {
            toast(act, "Save failed: " + safe(ex.getMessage()));
        }
        return true;
    }

    private static File buildEnquiryPdf(
            Context ctx, Enquiry e, List<Enquiry.FollowUpLog> logs,
            String execName, String execPhone, String fileName)
            throws Exception {
        PdfDocument doc = new PdfDocument();
        int[] st = {1, MARGIN};
        PdfDocument.Page[] pg = {doc.startPage(
                new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, st[0]).create())};
        try {
            Canvas c = drawHeader(pg[0].getCanvas(), "ENQUIRY SUMMARY",
                    e.code + "  •  " + EnquiryStore.todayIso(),
                    execName + (execPhone.isEmpty() ? "" : " (" + execPhone + ")"),
                    st);
            c = drawSection(doc, pg, st, c, "CUSTOMER & VEHICLE");
            c = drawKv(doc, pg, st, c, "Customer Name", e.name);
            c = drawKv(doc, pg, st, c, "Phone", e.phone);
            c = drawKv(doc, pg, st, c, "City", valOrDash(e.city));
            c = drawKv(doc, pg, st, c, "Model / Variant", e.model);
            c = drawKv(doc, pg, st, c, "Source / Purchase",
                    valOrDash(e.source) + "  •  " + valOrDash(e.finance));
            if (!safe(e.budget).isEmpty())
                c = drawKv(doc, pg, st, c, "Budget", e.budget);
            c = drawKv(doc, pg, st, c, "Current Stage", e.status);
            if (!safe(e.subStatus).isEmpty())
                c = drawKv(doc, pg, st, c, "Current Status", e.subStatus);
            if (!safe(e.currentActivity).isEmpty())
                c = drawKv(doc, pg, st, c, "Current Activity", e.currentActivity);
            c = drawKv(doc, pg, st, c, "Follow-Up Date",
                    EnquiryStore.formatDate(e.followUpDate));
            c = drawKv(doc, pg, st, c, "Next Follow-Up",
                    EnquiryStore.formatDate(e.nextFollowUpDate));
            c = drawKv(doc, pg, st, c, "Test Drive",
                    e.testDrive ? "Yes" : "No");
            if (!safe(e.allottedByName).isEmpty()) {
                c = drawKv(doc, pg, st, c, "Allotted By", e.allottedByName
                        + (safe(e.allottedAt).isEmpty() ? "" : " (" + e.allottedAt + ")"));
            }
            if (!safe(e.prevOwnerName).isEmpty())
                c = drawKv(doc, pg, st, c, "Previous Owner", e.prevOwnerName);
            c = drawKv(doc, pg, st, c, "Customer Remarks",
                    e.remark.isEmpty() ? "-" : e.remark);

            if (e.hasExchange) {
                c = drawSection(doc, pg, st, c, "EXCHANGE VEHICLE DETAILS");
                c = drawKv(doc, pg, st, c, "Old Model", valOrDash(e.exchangeModel));
                c = drawKv(doc, pg, st, c, "Year / KM",
                        valOrDash(e.exchangeYear) + "  •  "
                        + valOrDash(e.exchangeKm));
                c = drawKv(doc, pg, st, c, "Ownership",
                        valOrDash(e.exchangeOwnership));
                c = drawKv(doc, pg, st, c, "Approx. Value",
                        valOrDash(e.exchangeValue));
                c = drawKv(doc, pg, st, c, "Claims / Damage",
                        valOrDash(e.exchangeRemark));
            }
            if (logs != null && !logs.isEmpty()) {
                c = drawSection(doc, pg, st, c,
                        "FOLLOW-UP HISTORY (" + logs.size() + ")");
                int max = Math.min(logs.size(), 25);
                for (int i = 0; i < max; i++) {
                    Enquiry.FollowUpLog l = logs.get(i);
                    c = drawKv(doc, pg, st, c,
                            EnquiryStore.formatDate(l.logDate) + " • " + EnquiryDialogs.fmtStageAct(l.status, l.subStatus, l.currentActivity),
                            valOrDash(l.remark));
                }
            }
            doc.finishPage(pg[0]);
            return writePdf(ctx, doc, fileName);
        } finally {
            doc.close();
        }
    }

    private static File buildSummaryReportPdf(
            Context ctx, List<Enquiry> list,
            String execName, String execPhone, String fileName)
            throws Exception {
        PdfDocument doc = new PdfDocument();
        int[] st = {1, MARGIN};
        PdfDocument.Page[] pg = {doc.startPage(
                new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, st[0]).create())};
        try {
            Canvas c = drawHeader(pg[0].getCanvas(), "ENQUIRIES REPORT",
                    list.size() + " Leads  •  " + EnquiryStore.todayIso(),
                    execName + (execPhone.isEmpty() ? "" : " (" + execPhone + ")"),
                    st);
            if (list.isEmpty()) {
                c = drawTextBlock(doc, pg, st, c, "No enquiries found.",
                        11f, Color.parseColor("#475569"), false, 12);
            }
            for (int i = 0; i < list.size(); i++) {
                Enquiry e = list.get(i);
                if (st[1] > PAGE_H - 96) {
                    doc.finishPage(pg[0]); st[0]++;
                    pg[0] = doc.startPage(new PdfDocument.PageInfo.Builder(
                            PAGE_W, PAGE_H, st[0]).create());
                    c = pg[0].getCanvas(); st[1] = MARGIN;
                }
                String title = (i + 1) + ". " + e.code + "  " + e.name
                        + "  [" + e.status + "]";
                String line2 = e.model + "  •  " + e.phone
                        + "  •  Next: " + EnquiryStore.formatDate(e.nextFollowUpDate)
                        + (e.testDrive ? "  •  TD" : "")
                        + (e.hasExchange ? "  •  Exch" : "");
                c = drawTextBlock(doc, pg, st, c, title, 10.5f,
                        Color.parseColor("#0F172A"), true, 2);
                c = drawTextBlock(doc, pg, st, c, line2, 9.2f,
                        Color.parseColor("#334155"), false, 2);
                if (!safe(e.remark).isEmpty()) {
                    c = drawTextBlock(doc, pg, st, c, "Remarks: " + e.remark,
                            8.8f, Color.parseColor("#64748B"), false, 2);
                }
                Paint div = new Paint();
                div.setColor(Color.parseColor("#E2E8F0"));
                c.drawLine(MARGIN, st[1] + 2, PAGE_W - MARGIN, st[1] + 2, div);
                st[1] += 10;
            }
            doc.finishPage(pg[0]);
            return writePdf(ctx, doc, fileName);
        } finally {
            doc.close();
        }
    }

    private static Canvas drawHeader(
            Canvas c, String title, String rightMeta, String sub, int[] st) {
        Paint bg = new Paint();
        bg.setColor(Color.parseColor("#0284C7"));
        c.drawRoundRect(new RectF(MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + 62),
                10, 10, bg);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.WHITE);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(16f);
        c.drawText("Doney's Flow  •  " + title, MARGIN + 16, MARGIN + 26, tp);
        tp.setTypeface(Typeface.DEFAULT);
        tp.setTextSize(10f);
        tp.setColor(Color.parseColor("#E0F2FE"));
        c.drawText(sub + "   |   " + rightMeta, MARGIN + 16, MARGIN + 46, tp);
        st[1] = MARGIN + 78;
        return c;
    }

    private static Canvas drawSection(
            PdfDocument doc, PdfDocument.Page[] pg, int[] st, Canvas c,
            String label) {
        if (st[1] > PAGE_H - 72) {
            doc.finishPage(pg[0]); st[0]++;
            pg[0] = doc.startPage(new PdfDocument.PageInfo.Builder(
                    PAGE_W, PAGE_H, st[0]).create());
            c = pg[0].getCanvas(); st[1] = MARGIN;
        }
        st[1] += 8;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor("#0284C7"));
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(10f);
        c.drawText(label, MARGIN, st[1] + 10, p);
        p.setColor(Color.parseColor("#BAE6FD"));
        c.drawLine(MARGIN, st[1] + 15, PAGE_W - MARGIN, st[1] + 15, p);
        st[1] += 22;
        return c;
    }

    private static Canvas drawKv(
            PdfDocument doc, PdfDocument.Page[] pg, int[] st, Canvas c,
            String key, String val) {
        int lw = 148;
        int vw = PAGE_W - MARGIN * 2 - lw;
        TextPaint vp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        vp.setColor(Color.parseColor("#0F172A"));
        vp.setTextSize(9.8f);
        String vTxt = safe(val).isEmpty() ? "-" : safe(val);
        StaticLayout sl = StaticLayout.Builder.obtain(
                vTxt, 0, vTxt.length(), vp, vw)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
        int rowH = Math.max(15, sl.getHeight() + 5);
        if (st[1] + rowH > PAGE_H - MARGIN) {
            doc.finishPage(pg[0]); st[0]++;
            pg[0] = doc.startPage(new PdfDocument.PageInfo.Builder(
                    PAGE_W, PAGE_H, st[0]).create());
            c = pg[0].getCanvas(); st[1] = MARGIN;
        }
        TextPaint kp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        kp.setColor(Color.parseColor("#475569"));
        kp.setTypeface(Typeface.DEFAULT_BOLD);
        kp.setTextSize(9.2f);
        StaticLayout kl = StaticLayout.Builder.obtain(
                safe(key), 0, safe(key).length(), kp, lw - 8).build();
        c.save(); c.translate(MARGIN, st[1]); kl.draw(c); c.restore();
        c.save(); c.translate(MARGIN + lw, st[1]); sl.draw(c); c.restore();
        st[1] += Math.max(rowH, kl.getHeight() + 5);
        return c;
    }

    private static Canvas drawTextBlock(
            PdfDocument doc, PdfDocument.Page[] pg, int[] st, Canvas c,
            String text, float sz, int color, boolean bold, int gapAfter) {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(color); tp.setTextSize(sz);
        if (bold) tp.setTypeface(Typeface.DEFAULT_BOLD);
        StaticLayout sl = StaticLayout.Builder.obtain(
                text, 0, text.length(), tp, PAGE_W - MARGIN * 2).build();
        if (st[1] + sl.getHeight() > PAGE_H - MARGIN) {
            doc.finishPage(pg[0]); st[0]++;
            pg[0] = doc.startPage(new PdfDocument.PageInfo.Builder(
                    PAGE_W, PAGE_H, st[0]).create());
            c = pg[0].getCanvas(); st[1] = MARGIN;
        }
        c.save(); c.translate(MARGIN, st[1]); sl.draw(c); c.restore();
        st[1] += sl.getHeight() + gapAfter;
        return c;
    }

    private static File writePdf(Context ctx, PdfDocument doc, String name)
            throws Exception {
        File dir = PdfShareProvider.getShareDir(ctx);
        File out = new File(dir, name);
        FileOutputStream fos = new FileOutputStream(out);
        try { doc.writeTo(fos); fos.flush(); } finally { fos.close(); }
        return out;
    }

    private static String safeName(String s) {
        String t = s.replaceAll("[^A-Za-z0-9_-]+", "_").trim();
        return t.length() > 48 ? t.substring(0, 48) : t;
    }

    private static String valOrDash(String s) {
        return safe(s).isEmpty() ? "-" : safe(s);
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void toast(Activity a, String m) {
        Toast.makeText(a, m, Toast.LENGTH_SHORT).show();
    }
}

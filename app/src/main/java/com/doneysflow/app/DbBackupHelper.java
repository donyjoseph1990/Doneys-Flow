package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class DbBackupHelper {
    public static final int REQ_EXPORT_DB = 4404;
    public static final int REQ_IMPORT_DB = 4405;
    private static final byte[] SQLITE_HDR = "SQLite format 3\u0000".getBytes();
    private static UserDb pendingDb = null;
    private static Runnable pendingRefresh = null;

    public static void launchExport(Activity act, UserDb db) {
        pendingDb = db;
        String fn = "Flow-DB-" + EnquiryStore.todayIso() + ".db";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, fn);
        try {
            act.startActivityForResult(i, REQ_EXPORT_DB);
        } catch (Exception ex) {
            pendingDb = null;
            toast(act, "No file picker available");
        }
    }

    public static void launchRestore(
            Activity act, UserDb db, Runnable onRefresh) {
        pendingDb = db;
        pendingRefresh = onRefresh;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            act.startActivityForResult(i, REQ_IMPORT_DB);
        } catch (Exception ex) {
            pendingDb = null; pendingRefresh = null;
            toast(act, "No file picker available");
        }
    }

    public static boolean handleActivityResult(
            Activity act, int req, int res, Intent data) {
        if (req == REQ_EXPORT_DB) {
            UserDb db = pendingDb; pendingDb = null;
            if (res != Activity.RESULT_OK || data == null
                    || data.getData() == null || db == null) return true;
            exportToUri(act, db, data.getData());
            return true;
        }
        if (req == REQ_IMPORT_DB) {
            UserDb db = pendingDb;
            Runnable ref = pendingRefresh;
            pendingDb = null; pendingRefresh = null;
            if (res != Activity.RESULT_OK || data == null
                    || data.getData() == null || db == null) return true;
            confirmAndRestore(act, db, data.getData(), ref);
            return true;
        }
        return false;
    }

    private static void exportToUri(Activity act, UserDb db, Uri uri) {
        try {
            Cursor ck = db.getWritableDatabase().rawQuery(
                    "PRAGMA wal_checkpoint(FULL)", null);
            try { ck.moveToFirst(); } finally { ck.close(); }
            File src = act.getDatabasePath("doneys_flow.db");
            if (!src.isFile()) throw new Exception("DB file not found");
            FileInputStream fis = new FileInputStream(src);
            OutputStream os = act.getContentResolver().openOutputStream(uri);
            try {
                if (os == null) throw new Exception("Cannot open destination");
                byte[] buf = new byte[8192]; int n;
                while ((n = fis.read(buf)) != -1) os.write(buf, 0, n);
                os.flush();
            } finally {
                fis.close();
                if (os != null) os.close();
            }
            toast(act, "SQLite backup (.db) saved");
        } catch (Exception ex) {
            toast(act, "DB export failed: " + safe(ex.getMessage()));
        }
    }

    private static void confirmAndRestore(
            final Activity act, final UserDb db, final Uri uri,
            final Runnable onRefresh) {
        ThemeEngine.Palette p = ThemeEngine.current(act);
        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Restore SQLite Backup?")
                .setMessage("This merges enquiries, follow-up logs, customers, "
                        + "vehicles & options from the backup file into your "
                        + "current account and syncs to cloud.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        runRestoreAsync(act, db, uri, onRefresh);
                    }
                }).show();
    }

    private static void runRestoreAsync(
            final Activity act, final UserDb db, final Uri uri,
            final Runnable onRefresh) {
        new Thread(new Runnable() {
            @Override public void run() {
                File tmp = new File(act.getCacheDir(), "restore_tmp.db");
                String msg; boolean ok = false;
                try {
                    InputStream is = act.getContentResolver().openInputStream(uri);
                    if (is == null) throw new Exception("Cannot open file");
                    FileOutputStream fos = new FileOutputStream(tmp, false);
                    try {
                        byte[] buf = new byte[8192]; int n;
                        while ((n = is.read(buf)) != -1) fos.write(buf, 0, n);
                        fos.flush();
                    } finally { is.close(); fos.close(); }

                    if (tmp.length() < 100) throw new Exception("Invalid DB file");
                    byte[] hdr = new byte[SQLITE_HDR.length];
                    FileInputStream hi = new FileInputStream(tmp);
                    try { hi.read(hdr); } finally { hi.close(); }
                    if (!Arrays.equals(hdr, SQLITE_HDR))
                        throw new Exception("Not a valid SQLite .db file");

                    SQLiteDatabase src = SQLiteDatabase.openDatabase(
                            tmp.getAbsolutePath(), null,
                            SQLiteDatabase.OPEN_READONLY);
                    try {
                        if (!tableExists(src, "enquiries"))
                            throw new Exception("Missing enquiries table");
                        msg = mergeFromDb(src, db.getWritableDatabase(),
                                db.getOwnerKey());
                        ok = true;
                    } finally { src.close(); }
                    AutoBackupManager.notifyDataChanged();
                } catch (Exception ex) {
                    msg = "Restore failed: " + safe(ex.getMessage());
                } finally {
                    if (tmp.exists()) tmp.delete();
                }
                final String out = msg; final boolean fOk = ok;
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        toast(act, out);
                        if (fOk && onRefresh != null) onRefresh.run();
                    }
                });
            }
        }).start();
    }

    private static String mergeFromDb(
            SQLiteDatabase src, SQLiteDatabase dst, String ownerKey) {
        long now = System.currentTimeMillis();
        int eCnt = 0, cCnt = 0, lCnt = 0;
        dst.beginTransaction();
        try {
            Map<Long, Long> idMap = new HashMap<Long, Long>();
            eCnt = copyTable(src, dst, "enquiries", ownerKey, now, idMap);
            lCnt = copyLogs(src, dst, ownerKey, now, idMap);
            cCnt = copyTable(src, dst, "customers", ownerKey, now, null);
            copyTable(src, dst, "vehicles", ownerKey, now, null);
            String opt = findOpt(src);
            if (opt != null && tableExists(dst, opt))
                copyTable(src, dst, opt, ownerKey, now, null);
            dst.setTransactionSuccessful();
        } finally { dst.endTransaction(); }
        return "Restored: " + eCnt + " enquiries, "
                + lCnt + " logs, " + cCnt + " customers";
    }

    private static int copyTable(
            SQLiteDatabase src, SQLiteDatabase dst, String tbl,
            String ownerKey, long now, Map<Long, Long> idMap) {
        if (!tableExists(src, tbl) || !tableExists(dst, tbl)) return 0;
        Set<String> dc = cols(dst, tbl);
        int cnt = 0;
        Cursor c = src.rawQuery("SELECT * FROM " + tbl, null);
        try {
            String[] sc = c.getColumnNames();
            while (c.moveToNext()) {
                long oldId = -1L;
                ContentValues cv = new ContentValues();
                String uid = "";
                for (int i = 0; i < sc.length; i++) {
                    String col = sc[i];
                    if ("id".equals(col)) { oldId = c.getLong(i); continue; }
                    if (!dc.contains(col)) continue;
                    if ("owner_key".equals(col)) { cv.put(col, ownerKey); continue; }
                    if ("updated_at".equals(col)) { cv.put(col, now); continue; }
                    if ("sync_uid".equals(col)) {
                        uid = safe(c.getString(i));
                        if (uid.isEmpty()) uid = UUID.randomUUID().toString();
                        cv.put(col, uid);
                        continue;
                    }
                    int tp = c.getType(i);
                    if (tp == Cursor.FIELD_TYPE_INTEGER) cv.put(col, c.getLong(i));
                    else if (tp == Cursor.FIELD_TYPE_FLOAT) cv.put(col, c.getDouble(i));
                    else if (tp == Cursor.FIELD_TYPE_STRING) cv.put(col, c.getString(i));
                }
                if (dc.contains("sync_uid") && uid.isEmpty()) {
                    uid = UUID.randomUUID().toString();
                    cv.put("sync_uid", uid);
                }
                if (dc.contains("owner_key")) cv.put("owner_key", ownerKey);
                if (dc.contains("updated_at")) cv.put("updated_at", now);
                long newId = -1L;
                if (dc.contains("sync_uid")) {
                    Cursor ex = dst.rawQuery("SELECT id FROM " + tbl
                            + " WHERE sync_uid = ? LIMIT 1", new String[]{uid});
                    try { if (ex.moveToFirst()) newId = ex.getLong(0); }
                    finally { ex.close(); }
                }
                if (newId > 0) dst.update(tbl, cv, "id = ?",
                        new String[]{String.valueOf(newId)});
                else newId = dst.insertWithOnConflict(
                        tbl, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                if (idMap != null && oldId > 0 && newId > 0)
                    idMap.put(oldId, newId);
                if (newId > 0) cnt++;
            }
        } finally { c.close(); }
        return cnt;
    }

    private static int copyLogs(
            SQLiteDatabase src, SQLiteDatabase dst, String ownerKey,
            long now, Map<Long, Long> idMap) {
        if (!tableExists(src, "follow_up_logs")
                || !tableExists(dst, "follow_up_logs")) return 0;
        Set<String> dc = cols(dst, "follow_up_logs");
        int cnt = 0;
        Cursor c = src.rawQuery("SELECT * FROM follow_up_logs", null);
        try {
            int iEid = c.getColumnIndex("enquiry_id");
            int iDt = c.getColumnIndex("log_date");
            int iSt = c.getColumnIndex("status");
            int iRm = c.getColumnIndex("remark");
            int iSub = c.getColumnIndex("sub_status");
            int iCa = c.getColumnIndex("current_activity");
            int iUid = c.getColumnIndex("sync_uid");
            int iEuid = c.getColumnIndex("enquiry_uid");
            while (c.moveToNext()) {
                Long newEid = iEid >= 0 ? idMap.get(c.getLong(iEid)) : null;
                if (newEid == null) continue;
                String uid = iUid >= 0 ? safe(c.getString(iUid)) : "";
                if (uid.isEmpty()) uid = UUID.randomUUID().toString();
                ContentValues cv = new ContentValues();
                cv.put("enquiry_id", newEid);
                if (iDt >= 0) cv.put("log_date", safe(c.getString(iDt)));
                if (iSt >= 0) cv.put("status", safe(c.getString(iSt)));
                if (iRm >= 0) cv.put("remark", safe(c.getString(iRm)));
                if (dc.contains("sub_status") && iSub >= 0) cv.put("sub_status", safe(c.getString(iSub)));
                if (dc.contains("current_activity") && iCa >= 0) cv.put("current_activity", safe(c.getString(iCa)));
                if (dc.contains("sync_uid")) cv.put("sync_uid", uid);
                if (dc.contains("enquiry_uid") && iEuid >= 0)
                    cv.put("enquiry_uid", safe(c.getString(iEuid)));
                if (dc.contains("owner_key")) cv.put("owner_key", ownerKey);
                if (dc.contains("updated_at")) cv.put("updated_at", now);
                if (dc.contains("deleted")) cv.put("deleted", 0);
                dst.insertWithOnConflict("follow_up_logs", null, cv,
                        SQLiteDatabase.CONFLICT_REPLACE);
                cnt++;
            }
        } finally { c.close(); }
        return cnt;
    }

    private static boolean tableExists(SQLiteDatabase d, String t) {
        Cursor c = d.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{t});
        try { return c.moveToFirst(); } finally { c.close(); }
    }

    private static Set<String> cols(SQLiteDatabase d, String t) {
        Set<String> s = new HashSet<String>();
        Cursor c = d.rawQuery("PRAGMA table_info(" + t + ")", null);
        try { while (c.moveToNext()) s.add(safe(c.getString(1))); }
        finally { c.close(); }
        return s;
    }

    private static String findOpt(SQLiteDatabase d) {
        String[] cands = {"options", "custom_options", "dropdown_options"};
        for (int i = 0; i < cands.length; i++)
            if (tableExists(d, cands[i])) return cands[i];
        return null;
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void toast(Activity a, String m) {
        Toast.makeText(a, m, Toast.LENGTH_SHORT).show();
    }
}

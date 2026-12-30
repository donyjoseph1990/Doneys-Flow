package com.doneysflow.app;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class AutoBackupManager {
    private static final String DIR_NAME = "auto_backups";
    private static final int JOB_ID = 4477;
    private static final long RT_DEBOUNCE_MS = 600L;
    private static final Object LOCK = new Object();
    private static final Object CAPTURE_LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService EXEC =
            Executors.newSingleThreadExecutor();
    private static final AtomicInteger SESSION_EPOCH = new AtomicInteger(0);
    private static volatile Context appCtx;
    private static volatile UserDb activeDb;
    private static volatile boolean flushing = false;

    private static final Runnable DEBOUNCED = new Runnable() {
        @Override public void run() {
            final Context app = appCtx;
            final UserDb db = activeDb;
            if (app == null || db == null) return;
            final int ep = SESSION_EPOCH.get();
            EXEC.execute(new Runnable() {
                @Override public void run() {
                    boolean saved;
                    synchronized (CAPTURE_LOCK) {
                        if (ep != SESSION_EPOCH.get() || !db.isLoggedIn())
                            return;
                        saved = doCaptureLocked(
                                app, db, System.currentTimeMillis());
                    }
                    if (saved) {
                        scheduleJob(app);
                        flushPendingAsync(app);
                    }
                }
            });
        }
    };

    private static final String[] ENQ_COLS = {
            "sync_uid", "owner_key", "code", "name", "phone", "model",
            "city", "source", "finance", "budget", "follow_up_date",
            "next_follow_up_date", "status", "remark", "test_drive",
            "home_meet", "created_at", "updated_at", "deleted",
            "is_favorite", "has_exchange", "exchange_model",
            "exchange_year", "exchange_km", "exchange_value",
            "exchange_ownership", "exchange_remark", "allotted_by_key",
            "allotted_by_name", "allotted_at", "prev_owner_name", "sub_status", "current_activity", "prev_models"
    };
    private static final String[] LOG_COLS = {
            "sync_uid", "owner_key", "enquiry_uid", "log_date",
            "status", "remark", "sub_status", "current_activity", "updated_at", "deleted"
    };
    private static final String[] CUST_COLS = {
            "sync_uid", "owner_key", "name", "phone", "city", "notes",
            "created_at", "updated_at", "deleted", "is_favorite"
    };
    private static final String[] VEH_COLS = {
            "sync_uid", "owner_key", "brand", "model", "variant", "fuel",
            "price", "stock", "td_available", "notes", "photo_front_b64", "photo_side_b64", "photo_back_b64", "created_at",
            "updated_at", "deleted"
    };
    private static final String[] OPT_COLS = {
            "sync_uid", "owner_key", "kind", "label", "sort_order",
            "updated_at", "deleted"
    };
    private static final Set<String> INT_COLS = new HashSet<String>(
            Arrays.asList("test_drive", "home_meet", "is_favorite",
                    "has_exchange", "td_available", "sort_order", "deleted"));
    private static final Set<String> LONG_COLS = new HashSet<String>(
            Arrays.asList("updated_at"));

    public static void init(Context ctx, UserDb db) {
        if (ctx != null) appCtx = ctx.getApplicationContext();
        activeDb = db;
        SESSION_EPOCH.incrementAndGet();
    }

    public static void invalidateSession() {
        MAIN.removeCallbacks(DEBOUNCED);
        SESSION_EPOCH.incrementAndGet();
    }

    public static void notifyDataChanged() {
        if (appCtx == null || activeDb == null) return;
        MAIN.removeCallbacks(DEBOUNCED);
        MAIN.postDelayed(DEBOUNCED, RT_DEBOUNCE_MS);
    }

    public static void captureForLogout(Context ctx, UserDb db) {
        if (ctx == null || db == null || !db.isLoggedIn()) return;
        MAIN.removeCallbacks(DEBOUNCED);
        SESSION_EPOCH.incrementAndGet();
        Context app = ctx.getApplicationContext();
        boolean saved;
        synchronized (CAPTURE_LOCK) {
            saved = doCaptureLocked(app, db, System.currentTimeMillis());
        }
        if (saved) {
            scheduleJob(app);
            flushPendingAsync(app);
        }
    }

    public static void captureSnapshotAndBackup(
            Context ctx, UserDb db, boolean force) {
        if (ctx == null || db == null || !db.isLoggedIn()) return;
        if (!force) {
            appCtx = ctx.getApplicationContext();
            activeDb = db;
            notifyDataChanged();
            return;
        }
        MAIN.removeCallbacks(DEBOUNCED);
        Context app = ctx.getApplicationContext();
        boolean saved;
        synchronized (CAPTURE_LOCK) {
            saved = doCaptureLocked(app, db, System.currentTimeMillis());
        }
        if (saved) {
            scheduleJob(app);
            flushPendingAsync(app);
        }
    }

    private static boolean doCaptureLocked(
            Context app, UserDb db, long now) {
        String ownerKey = safe(db.getOwnerKey());
        if (ownerKey.isEmpty() || "|".equals(ownerKey)) return false;
        try {
            JSONObject snap = buildSnapshot(db, ownerKey, now);
            String hash = sha256(ownerKey);
            byte[] data = snap.toString().getBytes(StandardCharsets.UTF_8);
            synchronized (LOCK) {
                File dir = backupDir(app);
                writeAtomic(new File(dir, "latest_" + hash + ".json"), data);
                writeAtomic(new File(dir, "pending_" + hash + ".json"), data);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void restorePendingIfAny(Context ctx, UserDb db) {
        if (ctx == null || db == null || !db.isLoggedIn()) return;
        String ownerKey = safe(db.getOwnerKey());
        if (ownerKey.isEmpty() || "|".equals(ownerKey)) return;
        String raw;
        synchronized (LOCK) {
            File pf = new File(backupDir(ctx.getApplicationContext()),
                    "pending_" + sha256(ownerKey) + ".json");
            if (!pf.isFile()) return;
            raw = readFile(pf);
        }
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONObject snap = new JSONObject(raw);
            if (!ownerKey.equals(snap.optString("owner_key", ""))) return;
            SQLiteDatabase sql = db.getWritableDatabase();
            sql.beginTransaction();
            try {
                Map<String, Long> uidToId = restoreTable(
                        sql, "enquiries", snap.optJSONArray("df_enquiries"),
                        ENQ_COLS, ownerKey, null);
                restoreTable(sql, "follow_up_logs",
                        snap.optJSONArray("df_follow_up_logs"),
                        LOG_COLS, ownerKey, uidToId);
                restoreTable(sql, "customers",
                        snap.optJSONArray("df_customers"),
                        CUST_COLS, ownerKey, null);
                restoreTable(sql, "vehicles",
                        snap.optJSONArray("df_vehicles"),
                        VEH_COLS, ownerKey, null);
                String optTbl = findOptionsTable(sql);
                if (optTbl != null) {
                    restoreTable(sql, optTbl,
                            snap.optJSONArray("df_options"),
                            OPT_COLS, ownerKey, null);
                }
                bumpEnqSeq(sql);
                sql.setTransactionSuccessful();
            } finally {
                sql.endTransaction();
            }
        } catch (Exception ignored) {
        }
    }

    private static JSONObject buildSnapshot(
            UserDb db, String ownerKey, long now) throws Exception {
        SQLiteDatabase sql = db.getWritableDatabase();
        JSONObject snap = new JSONObject();
        snap.put("owner_key", ownerKey);
        snap.put("snapshot_ts", now);
        JSONObject u = new JSONObject();
        u.put("owner_key", ownerKey);
        u.put("name", safe(db.getSessionName()));
        u.put("phone", safe(db.getSessionPhone()));
        u.put("email", safe(db.getSessionEmail()).toLowerCase(Locale.US));
        u.put("updated_at", readUserUpdatedAt(sql, db.getSessionPhone()));
        snap.put("user", u);
        snap.put("df_enquiries",
                readTable(sql, "enquiries", ENQ_COLS, ownerKey, null));
        Map<Long, String> idToUid = readEnqUidMap(sql);
        snap.put("df_follow_up_logs",
                readTable(sql, "follow_up_logs", LOG_COLS, ownerKey, idToUid));
        snap.put("df_customers",
                readTable(sql, "customers", CUST_COLS, ownerKey, null));
        snap.put("df_vehicles",
                readTable(sql, "vehicles", VEH_COLS, ownerKey, null));
        String optTbl = findOptionsTable(sql);
        snap.put("df_options", optTbl != null
                ? readTable(sql, optTbl, OPT_COLS, ownerKey, null)
                : new JSONArray());
        return snap;
    }

    private static JSONArray readTable(
            SQLiteDatabase sql, String tbl, String[] allow,
            String ownerKey, Map<Long, String> enqIdToUid) {
        JSONArray arr = new JSONArray();
        if (!tableExists(sql, tbl)) return arr;
        Set<String> cols = tableCols(sql, tbl);
        boolean hasId = cols.contains("id");
        boolean hasUid = cols.contains("sync_uid");
        boolean hasEnqId = cols.contains("enquiry_id");
        Cursor c = null;
        try {
            c = sql.rawQuery("SELECT * FROM " + tbl, null);
            while (c.moveToNext()) {
                JSONObject o = new JSONObject();
                String uid = "";
                if (hasUid) {
                    int iu = c.getColumnIndex("sync_uid");
                    uid = iu >= 0 ? safe(c.getString(iu)) : "";
                    if (uid.isEmpty()) {
                        uid = UUID.randomUUID().toString();
                        int ii = hasId ? c.getColumnIndex("id") : -1;
                        if (ii >= 0) {
                            ContentValues uv = new ContentValues();
                            uv.put("sync_uid", uid);
                            sql.update(tbl, uv, "id = ?",
                                    new String[]{String.valueOf(c.getLong(ii))});
                        }
                    }
                }
                for (int i = 0; i < allow.length; i++) {
                    String k = allow[i];
                    if ("owner_key".equals(k)) { o.put(k, ownerKey); continue; }
                    if ("sync_uid".equals(k)) { o.put(k, uid); continue; }
                    int ix = c.getColumnIndex(k);
                    if ("enquiry_uid".equals(k)) {
                        String eu = ix >= 0 ? safe(c.getString(ix)) : "";
                        if (eu.isEmpty() && enqIdToUid != null && hasEnqId) {
                            int ie = c.getColumnIndex("enquiry_id");
                            if (ie >= 0) {
                                String m = enqIdToUid.get(c.getLong(ie));
                                if (m != null) eu = m;
                            }
                        }
                        o.put(k, eu); continue;
                    }
                    if (INT_COLS.contains(k))
                        o.put(k, ix >= 0 ? c.getInt(ix) : 0);
                    else if (LONG_COLS.contains(k))
                        o.put(k, ix >= 0 ? c.getLong(ix) : 0L);
                    else
                        o.put(k, ix >= 0 ? safe(c.getString(ix)) : "");
                }
                if (hasUid && uid.isEmpty()) continue;
                if ("follow_up_logs".equals(tbl)
                        && o.optString("enquiry_uid", "").isEmpty()) continue;
                arr.put(o);
            }
        } catch (Exception ignored) {
        } finally { if (c != null) c.close(); }
        return arr;
    }

    private static Map<String, Long> restoreTable(
            SQLiteDatabase sql, String tbl, JSONArray arr,
            String[] allow, String ownerKey, Map<String, Long> enqUidToId) {
        Map<String, Long> out = new HashMap<String, Long>();
        if (arr == null || arr.length() == 0 || !tableExists(sql, tbl))
            return out;
        Set<String> cols = tableCols(sql, tbl);
        if (!cols.contains("sync_uid")) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.optJSONObject(i);
            if (r == null) continue;
            String uid = safe(r.optString("sync_uid", ""));
            if (uid.isEmpty()) continue;
            long rUpd = r.optLong("updated_at", 0L), localId = -1L, lUpd = -1L;
            Cursor c = sql.rawQuery(
                    "SELECT id" + (cols.contains("updated_at")
                            ? ", updated_at" : "")
                    + " FROM " + tbl + " WHERE sync_uid = ? LIMIT 1",
                    new String[]{uid});
            try {
                if (c.moveToFirst()) {
                    localId = c.getLong(0);
                    lUpd = cols.contains("updated_at") ? c.getLong(1) : 0L;
                }
            } finally { c.close(); }
            if (localId > 0 && lUpd >= rUpd) {
                if ("enquiries".equals(tbl)) out.put(uid, localId);
                continue;
            }
            ContentValues cv = new ContentValues();
            for (int j = 0; j < allow.length; j++) {
                String k = allow[j];
                if (!cols.contains(k)) continue;
                if ("owner_key".equals(k)) cv.put(k, ownerKey);
                else if (INT_COLS.contains(k)) cv.put(k, r.optInt(k, 0));
                else if (LONG_COLS.contains(k)) cv.put(k, r.optLong(k, 0L));
                else cv.put(k, safe(r.optString(k, "")));
            }
            if ("follow_up_logs".equals(tbl) && enqUidToId != null
                    && cols.contains("enquiry_id")) {
                Long eid = enqUidToId.get(safe(r.optString("enquiry_uid", "")));
                if (eid == null) continue;
                cv.put("enquiry_id", eid);
            }
            long id = localId > 0
                    ? localId
                    : sql.insertWithOnConflict(
                            tbl, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            if (localId > 0)
                sql.update(tbl, cv, "id = ?",
                        new String[]{String.valueOf(localId)});
            if ("enquiries".equals(tbl) && id > 0) out.put(uid, id);
        }
        return out;
    }

    private static long readUserUpdatedAt(SQLiteDatabase sql, String phone) {
        if (!tableExists(sql, "users")
                || !tableCols(sql, "users").contains("updated_at")) return 0L;
        Cursor c = sql.rawQuery(
                "SELECT updated_at FROM users WHERE phone = ? LIMIT 1",
                new String[]{safe(phone)});
        try { return c.moveToFirst() ? c.getLong(0) : 0L; }
        finally { c.close(); }
    }

    private static Map<Long, String> readEnqUidMap(SQLiteDatabase sql) {
        Map<Long, String> m = new HashMap<Long, String>();
        if (!tableExists(sql, "enquiries")
                || !tableCols(sql, "enquiries").contains("sync_uid")) return m;
        Cursor c = sql.rawQuery("SELECT id, sync_uid FROM enquiries", null);
        try { while (c.moveToNext()) m.put(c.getLong(0), safe(c.getString(1))); }
        finally { c.close(); }
        return m;
    }

    private static void bumpEnqSeq(SQLiteDatabase sql) {
        if (!tableExists(sql, "enquiries") || !tableExists(sql, "meta")) return;
        int max = 101;
        Cursor c = sql.rawQuery("SELECT code FROM enquiries", null);
        try {
            while (c.moveToNext()) {
                String cd = safe(c.getString(0)).toUpperCase(Locale.US);
                if (cd.startsWith("ENQ-")) {
                    try {
                        int n = Integer.parseInt(cd.substring(4).trim()) + 1;
                        if (n > max) max = n;
                    } catch (Exception ignored) {}
                }
            }
        } finally { c.close(); }
        Cursor mc = sql.rawQuery(
                "SELECT v FROM meta WHERE k = 'enq_seq' LIMIT 1", null);
        try {
            if (mc.moveToFirst()) {
                int cur = Integer.parseInt(mc.getString(0));
                if (cur > max) max = cur;
            }
        } catch (Exception ignored) {
        } finally { mc.close(); }
        ContentValues mv = new ContentValues();
        mv.put("k", "enq_seq"); mv.put("v", String.valueOf(max));
        sql.insertWithOnConflict("meta", null, mv,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static String findOptionsTable(SQLiteDatabase sql) {
        String[] cands = {"options", "custom_options", "dropdown_options"};
        for (int i = 0; i < cands.length; i++)
            if (tableExists(sql, cands[i])) return cands[i];
        return null;
    }

    public static void scheduleJob(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(
                    Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            JobInfo info = new JobInfo.Builder(JOB_ID,
                    new ComponentName(ctx, AutoBackupJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(30000L,
                            JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .build();
            js.schedule(info);
        } catch (Exception ignored) {}
    }

    public static void flushPendingAsync(final Context ctx) {
        if (ctx == null || flushing) return;
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() { flushPendingSync(app); }
        }).start();
    }

    public static boolean flushPendingSync(Context ctx) {
        if (ctx == null) return true;
        synchronized (LOCK) {
            if (flushing) return false;
            flushing = true;
        }
        boolean allOk = true;
        try {
            File dir = backupDir(ctx.getApplicationContext());
            boolean keepGoing = true;
            int passes = 0;
            while (keepGoing && passes < 5) {
                keepGoing = false;
                allOk = true;
                passes++;
                File[] files = dir.listFiles();
                if (files == null) break;
                for (int i = 0; i < files.length; i++) {
                    File f = files[i];
                    if (!f.isFile() || !f.getName().startsWith("pending_")
                            || !f.getName().endsWith(".json")) continue;
                    String raw;
                    synchronized (LOCK) { raw = readFile(f); }
                    if (raw == null || raw.isEmpty()) continue;
                    JSONObject snap = new JSONObject(raw);
                    long snapTs = snap.optLong("snapshot_ts", 0L);
                    if (uploadSnapshot(snap)) {
                        synchronized (LOCK) {
                            if (f.exists()) {
                                String cur = readFile(f);
                                long curTs = cur == null ? 0L
                                        : new JSONObject(cur).optLong(
                                                "snapshot_ts", 0L);
                                if (curTs <= snapTs) f.delete();
                                else keepGoing = true;
                            }
                        }
                    } else {
                        allOk = false;
                    }
                }
            }
        } catch (Exception ignored) {
            allOk = false;
        } finally {
            synchronized (LOCK) { flushing = false; }
        }
        return allOk;
    }

    private static boolean uploadSnapshot(JSONObject snap) {
        String ownerKey = safe(snap.optString("owner_key", ""));
        if (ownerKey.isEmpty() || "|".equals(ownerKey)) return true;
        try {
            JSONObject u = snap.optJSONObject("user");
            if (u != null) {
                long lTs = u.optLong("updated_at", 0L);
                JSONArray rArr = new JSONArray(httpGet(base()
                        + "/rest/v1/df_users?owner_key=eq." + enc(ownerKey)
                        + "&select=owner_key,updated_at"));
                long rTs = rArr.length() > 0
                        ? rArr.getJSONObject(0).optLong("updated_at", 0L) : -1L;
                if (rTs < 0 || lTs > rTs) {
                    JSONArray arr = new JSONArray(); arr.put(u);
                    httpUpsert("df_users", "owner_key", arr);
                }
            }
            String[] tables = {
                    "df_enquiries", "df_follow_up_logs",
                    "df_customers", "df_vehicles", "df_options"
            };
            for (int i = 0; i < tables.length; i++) {
                JSONArray rows = snap.optJSONArray(tables[i]);
                if (rows != null && rows.length() > 0)
                    uploadTableIfNewer(tables[i], ownerKey, rows);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void uploadTableIfNewer(
            String table, String ownerKey, JSONArray rows) throws Exception {
        JSONArray rArr = new JSONArray(httpGet(base() + "/rest/v1/" + table
                + "?owner_key=eq." + enc(ownerKey)
                + "&select=sync_uid,updated_at,deleted&limit=5000"));
        Map<String, Long> remoteTs = new HashMap<String, Long>();
        Set<String> remoteDeleted = new HashSet<String>();
        for (int i = 0; i < rArr.length(); i++) {
            JSONObject r = rArr.getJSONObject(i);
            String rUid = safe(r.optString("sync_uid", ""));
            if (rUid.isEmpty()) continue;
            remoteTs.put(rUid, r.optLong("updated_at", 0L));
            if (r.optInt("deleted", 0) != 0) remoteDeleted.add(rUid);
        }
        JSONArray chunk = new JSONArray();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject o = rows.getJSONObject(i);
            String uid = safe(o.optString("sync_uid", ""));
            if (uid.isEmpty()) continue;
            Long rt = remoteTs.get(uid);
            if (remoteDeleted.contains(uid)) continue;
            if (rt != null && rt >= o.optLong("updated_at", 0L)) continue;
            chunk.put(o);
            int maxChunk = "df_vehicles".equals(table) ? 8 : 40;
            if (chunk.length() >= maxChunk) {
                httpUpsert(table, "sync_uid", chunk);
                chunk = new JSONArray();
            }
        }
        if (chunk.length() > 0) httpUpsert(table, "sync_uid", chunk);
    }

    private static String base() {
        String u = CloudSync.SUPABASE_URL == null
                ? "" : CloudSync.SUPABASE_URL.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private static void applyAuth(HttpURLConnection c) {
        String k = CloudSync.SUPABASE_KEY == null
                ? "" : CloudSync.SUPABASE_KEY.trim();
        c.setRequestProperty("apikey", k);
        if (!k.startsWith("sb_publishable_"))
            c.setRequestProperty("Authorization", "Bearer " + k);
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection)
                new URL(urlStr).openConnection();
        try {
            c.setRequestMethod("GET");
            c.setConnectTimeout(10000); c.setReadTimeout(12000); applyAuth(c);
            int code = c.getResponseCode();
            String body = readStream(code >= 200 && code < 300
                    ? c.getInputStream() : c.getErrorStream());
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return body;
        } finally { c.disconnect(); }
    }

    private static void httpUpsert(
            String table, String onConflict, JSONArray body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base()
                + "/rest/v1/" + table + "?on_conflict="
                + enc(onConflict)).openConnection();
        try {
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setConnectTimeout(10000); c.setReadTimeout(15000); applyAuth(c);
            c.setRequestProperty("Content-Type",
                    "application/json; charset=utf-8");
            c.setRequestProperty("Prefer",
                    "resolution=merge-duplicates,return=minimal");
            OutputStream os = c.getOutputStream();
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            os.flush(); os.close();
            if (c.getResponseCode() < 200 || c.getResponseCode() >= 300)
                throw new Exception("HTTP " + c.getResponseCode());
        } finally { c.disconnect(); }
    }

    private static boolean tableExists(SQLiteDatabase sql, String tbl) {
        Cursor c = sql.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{tbl});
        try { return c.moveToFirst(); } finally { c.close(); }
    }

    private static Set<String> tableCols(SQLiteDatabase sql, String tbl) {
        Set<String> out = new HashSet<String>();
        Cursor c = sql.rawQuery("PRAGMA table_info(" + tbl + ")", null);
        try { while (c.moveToNext()) out.add(safe(c.getString(1))); }
        finally { c.close(); }
        return out;
    }

    private static File backupDir(Context app) {
        File d = new File(app.getFilesDir(), DIR_NAME);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static void writeAtomic(File target, byte[] data) throws Exception {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        FileOutputStream fos = new FileOutputStream(tmp, false);
        try { fos.write(data); fos.flush(); } finally { fos.close(); }
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete();
            tmp.renameTo(target);
        }
    }

    private static String readFile(File f) {
        try {
            FileInputStream fis = new FileInputStream(f);
            try { return readStream(fis); } finally { fis.close(); }
        } catch (Exception e) { return null; }
    }

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return "";
        BufferedReader br = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close(); return sb.toString();
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8 && i < d.length; i++)
                sb.append(String.format(Locale.US, "%02x", d[i]));
            return sb.toString();
        } catch (Exception e) { return "default"; }
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(safe(s), "UTF-8"); }
        catch (Exception e) { return safe(s); }
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
}

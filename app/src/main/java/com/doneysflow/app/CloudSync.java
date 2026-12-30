package com.doneysflow.app;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public class CloudSync {
    static final String SUPABASE_URL = "https://hvcvsegyqggqxtbuyftj.supabase.co";
    static final String SUPABASE_KEY = "sb_publishable_YTRReP-tgehSa2IhMxi_cQ_Fi2HDwSL";

    private static final AtomicBoolean BUSY = new AtomicBoolean(false);
    private static volatile String lastStatusLabel = "Cloud Ready";

    public interface UserLookupCallback {
        void onResult(boolean found, String name, String errorMsg);
    }

    public interface SyncCallback {
        void onComplete(boolean ok, boolean dataChanged, String message);
    }

    public static String getStatusLabel() {
        return lastStatusLabel;
    }

    public static boolean isBusy() {
        return BUSY.get();
    }

    public static void lookupUser(final String phone, final String email, final UserLookupCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        final String ownerKey = UserDb.computeOwnerKey(phone, email);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String q = SUPABASE_URL + "/rest/v1/df_users?owner_key=eq."
                            + URLEncoder.encode(ownerKey, "UTF-8")
                            + "&select=owner_key,name,phone,email,updated_at&limit=1";
                    String raw = httpGet(q);
                    JSONArray arr = new JSONArray(raw);
                    if (arr.length() > 0) {
                        JSONObject row = arr.getJSONObject(0);
                        final String nm = row.optString("name", "").trim();
                        if (!nm.isEmpty()) {
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    cb.onResult(true, nm, null);
                                }
                            });
                            return;
                        }
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(false, null, null);
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(false, null, e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    public static void upsertUserAsync(final String name, final String phone, final String email) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    pushUserRow(name, phone, email);
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    public static void syncNow(final UserDb db, final CatalogStore catalog, final SyncCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        if (db == null || !db.isLoggedIn()) {
            postSync(main, cb, false, false, "Not logged in");
            return;
        }
        if (!BUSY.compareAndSet(false, true)) {
            postSync(main, cb, true, false, "Sync already in progress");
            return;
        }
        lastStatusLabel = "Syncing...";

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String ownerKey = db.getOwnerKey();
                    final SQLiteDatabase sqlDb = db.getWritableDatabase();
                    db.backfillSyncIds(sqlDb);
                    catalog.ensureSeedsReady();
                    backfillOptionUids(sqlDb, catalog);

                    // 1. Sync user profile (last-write-wins)
                    boolean changed = syncUserProfile(db, ownerKey);

                    // 2. Push local records
                    java.util.HashSet<String> blk =
                            new java.util.HashSet<String>();
                    changed |= pushEnquiries(sqlDb, ownerKey, blk);
                    changed |= pushFollowUpLogs(sqlDb, ownerKey, blk);
                    pushCustomers(sqlDb, ownerKey);
                    pushVehicles(sqlDb, ownerKey);
                    pushModifiedOptions(sqlDb, ownerKey);

                    // 3. Pull & merge remote records
                    changed |= pullEnquiries(sqlDb, ownerKey);
                    changed |= pullFollowUpLogs(sqlDb, ownerKey);
                    changed |= pullCustomers(sqlDb, ownerKey);
                    changed |= pullVehicles(sqlDb, ownerKey);
                    changed |= pullOptions(sqlDb, ownerKey);

                    advanceEnquirySeq(sqlDb);

                    String stamp = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date());
                    db.setLastSyncText("Synced " + stamp);
                    lastStatusLabel = "Synced " + stamp;
                    BUSY.set(false);
                    postSync(main, cb, true, changed, "Cloud synced (" + stamp + ")");
                } catch (Exception e) {
                    lastStatusLabel = "Offline";
                    BUSY.set(false);
                    postSync(main, cb, false, false, "Sync paused: " + e.getMessage());
                }
            }
        }).start();
    }

    private static void backfillOptionUids(SQLiteDatabase d, CatalogStore catalog) {
        Cursor c = d.rawQuery(
                "SELECT id, kind, label, updated_at FROM custom_options "
                        + "WHERE sync_uid IS NULL OR sync_uid = '' OR updated_at <= 1", null);
        try {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String kind = safe(c.getString(1));
                String label = safe(c.getString(2));
                long upd = c.getLong(3);
                ContentValues cv = new ContentValues();
                cv.put("sync_uid", catalog.deterministicOptionUid(kind, label));
                if (upd <= 0L) cv.put("updated_at", 1L);
                d.update("custom_options", cv, "id = ?", new String[]{String.valueOf(id)});
            }
        } finally {
            c.close();
        }
    }

    private static void pushUserRow(String name, String phone, String email) throws Exception {
        JSONArray arr = new JSONArray();
        JSONObject o = new JSONObject();
        o.put("owner_key", UserDb.computeOwnerKey(phone, email));
        o.put("name", safe(name));
        o.put("phone", safe(phone));
        o.put("email", safe(email).toLowerCase(Locale.US));
        o.put("updated_at", System.currentTimeMillis());
        arr.put(o);
        httpUpsert("df_users", "owner_key", arr);
    }

    private static boolean pushEnquiries(SQLiteDatabase d, String ownerKey,
            java.util.HashSet<String> blk) throws Exception {
        java.util.HashMap<String, Long> rUpd =
                new java.util.HashMap<String, Long>();
        java.util.HashSet<String> rDel =
                new java.util.HashSet<String>();
        fetchMeta("df_enquiries", ownerKey, rUpd, rDel);
        java.util.ArrayList<String> mDel =
                new java.util.ArrayList<String>();
        JSONArray batch = new JSONArray();
        Cursor c = d.rawQuery(
                "SELECT sync_uid, code, name, phone, model, city, source, finance, budget, "
                        + "follow_up_date, next_follow_up_date, status, remark, test_drive, home_meet, "
                        + "created_at, updated_at, COALESCE(deleted, 0), is_favorite , has_exchange, exchange_model, exchange_year, exchange_km, exchange_value , exchange_ownership, exchange_remark , allotted_by_key, allotted_by_name, allotted_at, prev_owner_name, sub_status, current_activity, prev_models FROM enquiries", null);
        try {
            while (c.moveToNext()) {
                String uid = safe(c.getString(0));
                if (uid.isEmpty()) continue;
                if (rDel.contains(uid)) {
                    blk.add(uid);
                    if (c.getInt(17) == 0) mDel.add(uid);
                    continue;
                }
                Long rt = rUpd.get(uid);
                if (rt != null && rt >= c.getLong(16)) continue;
                JSONObject o = new JSONObject();
                o.put("sync_uid", uid);
                o.put("owner_key", ownerKey);
                o.put("code", safe(c.getString(1)));
                o.put("name", safe(c.getString(2)));
                o.put("phone", safe(c.getString(3)));
                o.put("model", safe(c.getString(4)));
                o.put("city", safe(c.getString(5)));
                o.put("source", safe(c.getString(6)));
                o.put("finance", safe(c.getString(7)));
                o.put("budget", safe(c.getString(8)));
                o.put("follow_up_date", safe(c.getString(9)));
                o.put("next_follow_up_date", safe(c.getString(10)));
                o.put("status", safe(c.getString(11)));
                o.put("remark", safe(c.getString(12)));
                o.put("test_drive", c.getInt(13));
                o.put("home_meet", c.getInt(14));
                int favIdxE = c.getColumnIndex("is_favorite");
                o.put("is_favorite", favIdxE >= 0 ? c.getInt(favIdxE) : 0);
                putExJson(o, c);
                o.put("created_at", safe(c.getString(15)));
                o.put("updated_at", c.getLong(16));
                o.put("deleted", c.getInt(17));
                batch.put(o);
                if (batch.length() >= 40) {
                    pushEnqSafe(batch, blk);
                    batch = new JSONArray();
                }
            }
        } finally {
            c.close();
        }
        if (batch.length() > 0) {
            pushEnqSafe(batch, blk);
        }
            return markDel(d, "enquiries", "sync_uid", mDel, rUpd, true);
    }

    private static boolean pushFollowUpLogs(SQLiteDatabase d, String ownerKey,
            java.util.HashSet<String> blk) throws Exception {
        java.util.HashMap<String, Long> rUpd =
                new java.util.HashMap<String, Long>();
        java.util.HashSet<String> rDel =
                new java.util.HashSet<String>();
        fetchMeta("df_follow_up_logs", ownerKey, rUpd, rDel);
        java.util.ArrayList<String> mDel =
                new java.util.ArrayList<String>();
        JSONArray batch = new JSONArray();
        Cursor c = d.rawQuery(
                "SELECT sync_uid, enquiry_uid, log_date, status, remark, updated_at, COALESCE(deleted, 0), COALESCE(sub_status, '') AS sub_status, COALESCE(current_activity, '') AS current_activity "
                        + "FROM follow_up_logs", null);
        try {
            while (c.moveToNext()) {
                String uid = safe(c.getString(0));
                String eUid = safe(c.getString(1));
                if (uid.isEmpty() || eUid.isEmpty()) continue;
                if (blk.contains(eUid)) continue;
                if (rDel.contains(uid)) {
                    if (c.getInt(6) == 0) mDel.add(uid);
                    continue;
                }
                Long rt = rUpd.get(uid);
                if (rt != null && rt >= c.getLong(5)) continue;
                JSONObject o = new JSONObject();
                o.put("sync_uid", uid);
                o.put("owner_key", ownerKey);
                o.put("enquiry_uid", eUid);
                o.put("log_date", safe(c.getString(2)));
                o.put("status", safe(c.getString(3)));
                int sIdx = c.getColumnIndex("sub_status");
                o.put("sub_status", sIdx >= 0 ? safe(c.getString(sIdx)) : "");
                int caIdx = c.getColumnIndex("current_activity");
                o.put("current_activity", caIdx >= 0 ? safe(c.getString(caIdx)) : "");
                o.put("remark", safe(c.getString(4)));
                o.put("updated_at", c.getLong(5));
                o.put("deleted", c.getInt(6));
                batch.put(o);
                if (batch.length() >= 50) {
                    httpUpsert("df_follow_up_logs", "sync_uid", batch);
                    batch = new JSONArray();
                }
            }
        } finally {
            c.close();
        }
        if (batch.length() > 0) {
            httpUpsert("df_follow_up_logs", "sync_uid", batch);
        }
            return markDel(d, "follow_up_logs", "sync_uid", mDel, rUpd, false);
    }

    private static void pushCustomers(SQLiteDatabase d, String ownerKey) throws Exception {
        JSONArray batch = new JSONArray();
        Cursor c = d.rawQuery(
                "SELECT sync_uid, name, phone, city, notes, created_at, updated_at, COALESCE(deleted, 0) "
                        + ", is_favorite FROM customers", null);
        try {
            while (c.moveToNext()) {
                String uid = safe(c.getString(0));
                if (uid.isEmpty()) continue;
                JSONObject o = new JSONObject();
                o.put("sync_uid", uid);
                o.put("owner_key", ownerKey);
                o.put("name", safe(c.getString(1)));
                o.put("phone", safe(c.getString(2)));
                o.put("city", safe(c.getString(3)));
                o.put("notes", safe(c.getString(4)));
                int favIdxC = c.getColumnIndex("is_favorite");
                o.put("is_favorite", favIdxC >= 0 ? c.getInt(favIdxC) : 0);
                o.put("created_at", safe(c.getString(5)));
                o.put("updated_at", c.getLong(6));
                o.put("deleted", c.getInt(7));
                batch.put(o);
                if (batch.length() >= 50) {
                    httpUpsert("df_customers", "sync_uid", batch);
                    batch = new JSONArray();
                }
            }
        } finally {
            c.close();
        }
        if (batch.length() > 0) {
            httpUpsert("df_customers", "sync_uid", batch);
        }
    }

    private static void pushVehicles(SQLiteDatabase d, String ownerKey) throws Exception {
        java.util.HashMap<String, Long> rUpd = new java.util.HashMap<String, Long>();
        java.util.HashSet<String> rDel = new java.util.HashSet<String>();
        fetchMeta("df_vehicles", ownerKey, rUpd, rDel);
        JSONArray batch = new JSONArray();
        Cursor c = d.rawQuery(
                "SELECT sync_uid, brand, model, variant, fuel, price, stock, td_available, notes, "
                        + "created_at, updated_at, COALESCE(deleted, 0), "
                        + "COALESCE(photo_front_b64, ''), COALESCE(photo_side_b64, ''), COALESCE(photo_back_b64, '') "
                        + "FROM vehicles", null);
        try {
            while (c.moveToNext()) {
                String uid = safe(c.getString(0));
                if (uid.isEmpty()) continue;
                Long rt = rUpd.get(uid);
                if (rt != null && rt >= c.getLong(10)) continue;
                JSONObject o = new JSONObject();
                o.put("sync_uid", uid);
                o.put("owner_key", ownerKey);
                o.put("brand", safe(c.getString(1)));
                o.put("model", safe(c.getString(2)));
                o.put("variant", safe(c.getString(3)));
                o.put("fuel", safe(c.getString(4)));
                o.put("price", safe(c.getString(5)));
                o.put("stock", safe(c.getString(6)));
                o.put("td_available", c.getInt(7));
                o.put("notes", safe(c.getString(8)));
                o.put("created_at", safe(c.getString(9)));
                o.put("updated_at", c.getLong(10));
                o.put("deleted", c.getInt(11));
                o.put("photo_front_b64", safe(c.getString(12)));
                o.put("photo_side_b64", safe(c.getString(13)));
                o.put("photo_back_b64", safe(c.getString(14)));
                batch.put(o);
                if (batch.length() >= 8) {
                    httpUpsert("df_vehicles", "sync_uid", batch);
                    batch = new JSONArray();
                }
            }
        } finally {
            c.close();
        }
        if (batch.length() > 0) {
            httpUpsert("df_vehicles", "sync_uid", batch);
        }
    }

    private static void pushModifiedOptions(SQLiteDatabase d, String ownerKey) throws Exception {
        JSONArray batch = new JSONArray();
        Cursor c = d.rawQuery(
                "SELECT sync_uid, kind, label, sort_order, updated_at, COALESCE(deleted, 0) "
                        + "FROM custom_options WHERE updated_at > 1", null);
        try {
            while (c.moveToNext()) {
                String uid = safe(c.getString(0));
                if (uid.isEmpty()) continue;
                JSONObject o = new JSONObject();
                o.put("sync_uid", uid);
                o.put("owner_key", ownerKey);
                o.put("kind", safe(c.getString(1)));
                o.put("label", safe(c.getString(2)));
                o.put("sort_order", c.getInt(3));
                o.put("updated_at", c.getLong(4));
                o.put("deleted", c.getInt(5));
                batch.put(o);
                if (batch.length() >= 50) {
                    httpUpsert("df_options", "sync_uid", batch);
                    batch = new JSONArray();
                }
            }
        } finally {
            c.close();
        }
        if (batch.length() > 0) {
            httpUpsert("df_options", "sync_uid", batch);
        }
    }

    // ---- PULL & MERGE ----

    private static boolean syncUserProfile(UserDb db, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_users?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=name,phone,email,updated_at&limit=1";
        JSONArray arr = new JSONArray(httpGet(url));
        long localUpd = db.getUserUpdatedAt();
        if (arr.length() > 0) {
            JSONObject r = arr.getJSONObject(0);
            String rName = safe(r.optString("name", ""));
            long rUpd = r.optLong("updated_at", 0L);
            if (!rName.isEmpty() && rUpd > localUpd) {
                if (!rName.equals(db.getSessionName())) {
                    db.updateUserProfile(db.getSessionPhone(), rName, db.getSessionPhone(), db.getSessionEmail());
                    db.setUserUpdatedAt(rUpd);
                    return true;
                }
                db.setUserUpdatedAt(rUpd);
                return false;
            }
        }
        pushUserRow(db.getSessionName(), db.getSessionPhone(), db.getSessionEmail());
        return false;
    }

    private static boolean pullEnquiries(SQLiteDatabase d, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_enquiries?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=*&limit=5000";
        JSONArray arr = new JSONArray(httpGet(url));
        boolean changed = false;
        d.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String uid = safe(r.optString("sync_uid", ""));
                if (uid.isEmpty()) continue;
                long rUpd = r.optLong("updated_at", 0L);
                int rDel = r.optInt("deleted", 0);
                long localId = -1, localUpd = -1;
                int localDel = 0;
                Cursor c = d.rawQuery(
                        "SELECT id, updated_at, COALESCE(deleted, 0) "
                        + "FROM enquiries WHERE sync_uid = ? LIMIT 1",
                        new String[]{uid});
                try {
                    if (c.moveToFirst()) {
                        localId = c.getLong(0);
                        localUpd = c.getLong(1);
                        localDel = c.getInt(2);
                    }
                } finally { c.close(); }
                if (rDel != 0) {
                    if (localId > 0 && (localDel == 0 || rUpd > localUpd)) {
                        ContentValues dv = new ContentValues();
                        dv.put("deleted", 1);
                        dv.put("updated_at", Math.max(localUpd, rUpd));
                        d.update("enquiries", dv, "id = ?",
                                new String[]{String.valueOf(localId)});
                        d.update("follow_up_logs", dv, "enquiry_uid = ?",
                                new String[]{uid});
                        if (localDel == 0) changed = true;
                    }
                    continue;
                }
                if (localId > 0 && localUpd >= rUpd) continue;

                String code = safe(r.optString("code", ""));
                if (localId < 0) {
                    code = resolveUniqueCode(d, code, uid);
                }

                ContentValues cv = new ContentValues();
                cv.put("sync_uid", uid);
                cv.put("code", code);
                cv.put("name", safe(r.optString("name", "")));
                cv.put("phone", safe(r.optString("phone", "")));
                cv.put("model", safe(r.optString("model", "")));
                cv.put("city", safe(r.optString("city", "")));
                cv.put("source", safe(r.optString("source", "")));
                cv.put("finance", safe(r.optString("finance", "")));
                cv.put("budget", safe(r.optString("budget", "")));
                cv.put("follow_up_date", safe(r.optString("follow_up_date", "")));
                cv.put("next_follow_up_date", safe(r.optString("next_follow_up_date", "")));
                cv.put("status", safe(r.optString("status", "Warm")));
                cv.put("remark", safe(r.optString("remark", "")));
                cv.put("test_drive", r.optInt("test_drive", 0));
                cv.put("home_meet", r.optInt("home_meet", 0));
                    cv.put("is_favorite", r.optInt("is_favorite", 0));
                    readExCv(cv, r);
                cv.put("created_at", safe(r.optString("created_at", "")));
                cv.put("updated_at", rUpd);
                cv.put("deleted", 0);

                if (localId > 0) {
                    d.update("enquiries", cv, "id = ?", new String[]{String.valueOf(localId)});
                } else {
                    d.insert("enquiries", null, cv);
                }
                changed = true;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return changed;
    }

    private static String resolveUniqueCode(SQLiteDatabase d, String desired, String uid) {
        String candidate = desired.isEmpty() ? "ENQ-" + (System.currentTimeMillis() % 10000) : desired;
        int suffix = 2;
        while (true) {
            Cursor c = d.rawQuery(
                    "SELECT sync_uid FROM enquiries WHERE code = ? LIMIT 1",
                    new String[]{candidate});
            boolean conflict = false;
            try {
                if (c.moveToFirst()) {
                    String existingUid = safe(c.getString(0));
                    if (!existingUid.equals(uid)) conflict = true;
                }
            } finally {
                c.close();
            }
            if (!conflict) return candidate;
            candidate = desired + "-" + suffix;
            suffix++;
        }
    }

    private static boolean pullFollowUpLogs(SQLiteDatabase d, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_follow_up_logs?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=*&limit=5000";
        JSONArray arr = new JSONArray(httpGet(url));
        boolean changed = false;
        d.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String uid = safe(r.optString("sync_uid", ""));
                String eUid = safe(r.optString("enquiry_uid", ""));
                if (uid.isEmpty() || eUid.isEmpty()) continue;
                long rUpd = r.optLong("updated_at", 0L);

                long parentId = findEnquiryIdByUid(d, eUid);
                if (parentId < 0) continue;

                long localId = -1;
                long localUpd = -1;
                Cursor c = d.rawQuery("SELECT id, updated_at FROM follow_up_logs WHERE sync_uid = ? LIMIT 1",
                        new String[]{uid});
                try {
                    if (c.moveToFirst()) {
                        localId = c.getLong(0);
                        localUpd = c.getLong(1);
                    }
                } finally {
                    c.close();
                }
                if (localId > 0 && localUpd >= rUpd) continue;

                ContentValues cv = new ContentValues();
                cv.put("sync_uid", uid);
                cv.put("enquiry_id", parentId);
                cv.put("enquiry_uid", eUid);
                cv.put("log_date", safe(r.optString("log_date", "")));
                cv.put("status", safe(r.optString("status", "")));
                cv.put("sub_status", safe(r.optString("sub_status", "")));
                cv.put("current_activity", safe(r.optString("current_activity", "")));
                cv.put("remark", safe(r.optString("remark", "")));
                cv.put("updated_at", rUpd);
                cv.put("deleted", r.optInt("deleted", 0));

                if (localId > 0) {
                    d.update("follow_up_logs", cv, "id = ?", new String[]{String.valueOf(localId)});
                } else {
                    d.insert("follow_up_logs", null, cv);
                }
                changed = true;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return changed;
    }

    private static long findEnquiryIdByUid(SQLiteDatabase d, String uid) {
        Cursor c = d.rawQuery("SELECT id FROM enquiries WHERE sync_uid = ? LIMIT 1", new String[]{uid});
        try {
            if (c.moveToFirst()) return c.getLong(0);
            return -1;
        } finally {
            c.close();
        }
    }

    private static boolean pullCustomers(SQLiteDatabase d, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_customers?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=*&limit=2000";
        JSONArray arr = new JSONArray(httpGet(url));
        boolean changed = false;
        d.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String uid = safe(r.optString("sync_uid", ""));
                if (uid.isEmpty()) continue;
                long rUpd = r.optLong("updated_at", 0L);

                long localId = -1;
                long localUpd = -1;
                Cursor c = d.rawQuery("SELECT id, updated_at FROM customers WHERE sync_uid = ? LIMIT 1",
                        new String[]{uid});
                try {
                    if (c.moveToFirst()) {
                        localId = c.getLong(0);
                        localUpd = c.getLong(1);
                    }
                } finally {
                    c.close();
                }
                if (localId > 0 && localUpd >= rUpd) continue;

                ContentValues cv = new ContentValues();
                cv.put("sync_uid", uid);
                cv.put("name", safe(r.optString("name", "")));
                cv.put("phone", safe(r.optString("phone", "")));
                cv.put("city", safe(r.optString("city", "")));
                cv.put("notes", safe(r.optString("notes", "")));
                    cv.put("is_favorite", r.optInt("is_favorite", 0));
                cv.put("created_at", safe(r.optString("created_at", "")));
                cv.put("updated_at", rUpd);
                cv.put("deleted", r.optInt("deleted", 0));

                if (localId > 0) {
                    d.update("customers", cv, "id = ?", new String[]{String.valueOf(localId)});
                } else {
                    d.insert("customers", null, cv);
                }
                changed = true;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return changed;
    }

    private static boolean pullVehicles(SQLiteDatabase d, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_vehicles?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=*&limit=2000";
        JSONArray arr = new JSONArray(httpGet(url));
        boolean changed = false;
        d.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String uid = safe(r.optString("sync_uid", ""));
                if (uid.isEmpty()) continue;
                long rUpd = r.optLong("updated_at", 0L);

                long localId = -1;
                long localUpd = -1;
                Cursor c = d.rawQuery("SELECT id, updated_at FROM vehicles WHERE sync_uid = ? LIMIT 1",
                        new String[]{uid});
                try {
                    if (c.moveToFirst()) {
                        localId = c.getLong(0);
                        localUpd = c.getLong(1);
                    }
                } finally {
                    c.close();
                }
                if (localId > 0 && localUpd >= rUpd) continue;

                ContentValues cv = new ContentValues();
                cv.put("sync_uid", uid);
                cv.put("brand", safe(r.optString("brand", "")));
                cv.put("model", safe(r.optString("model", "")));
                cv.put("variant", safe(r.optString("variant", "")));
                cv.put("fuel", safe(r.optString("fuel", "Petrol")));
                cv.put("price", safe(r.optString("price", "")));
                cv.put("stock", safe(r.optString("stock", "In Stock")));
                cv.put("td_available", r.optInt("td_available", 1));
                cv.put("notes", safe(r.optString("notes", "")));
                cv.put("photo_front_b64", safe(r.optString("photo_front_b64", "")));
                cv.put("photo_side_b64", safe(r.optString("photo_side_b64", "")));
                cv.put("photo_back_b64", safe(r.optString("photo_back_b64", "")));
                cv.put("created_at", safe(r.optString("created_at", "")));
                cv.put("updated_at", rUpd);
                cv.put("deleted", r.optInt("deleted", 0));

                if (localId > 0) {
                    d.update("vehicles", cv, "id = ?", new String[]{String.valueOf(localId)});
                } else {
                    d.insert("vehicles", null, cv);
                }
                changed = true;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return changed;
    }

    private static boolean pullOptions(SQLiteDatabase d, String ownerKey) throws Exception {
        String url = SUPABASE_URL + "/rest/v1/df_options?owner_key=eq."
                + URLEncoder.encode(ownerKey, "UTF-8") + "&select=*&limit=2000";
        JSONArray arr = new JSONArray(httpGet(url));
        boolean changed = false;
        d.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String uid = safe(r.optString("sync_uid", ""));
                String kind = safe(r.optString("kind", ""));
                String label = safe(r.optString("label", ""));
                if (uid.isEmpty() || kind.isEmpty() || label.isEmpty()) continue;
                long rUpd = r.optLong("updated_at", 0L);

                long localId = -1;
                long localUpd = -1;
                Cursor c = d.rawQuery("SELECT id, updated_at FROM custom_options WHERE sync_uid = ? LIMIT 1",
                        new String[]{uid});
                try {
                    if (c.moveToFirst()) {
                        localId = c.getLong(0);
                        localUpd = c.getLong(1);
                    }
                } finally {
                    c.close();
                }

                if (localId < 0) {
                    Cursor c2 = d.rawQuery(
                            "SELECT id, updated_at FROM custom_options WHERE kind = ? AND LOWER(label) = LOWER(?) LIMIT 1",
                            new String[]{kind, label});
                    try {
                        if (c2.moveToFirst()) {
                            localId = c2.getLong(0);
                            localUpd = c2.getLong(1);
                        }
                    } finally {
                        c2.close();
                    }
                }

                if (localId > 0 && localUpd >= rUpd) continue;

                ContentValues cv = new ContentValues();
                cv.put("sync_uid", uid);
                cv.put("kind", kind);
                cv.put("label", label);
                cv.put("sort_order", r.optInt("sort_order", 10));
                cv.put("updated_at", rUpd);
                cv.put("deleted", r.optInt("deleted", 0));

                if (localId > 0) {
                    d.update("custom_options", cv, "id = ?", new String[]{String.valueOf(localId)});
                } else {
                    d.insert("custom_options", null, cv);
                }
                changed = true;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return changed;
    }

    private static void advanceEnquirySeq(SQLiteDatabase d) {
        int maxNum = 100;
        Cursor c = d.rawQuery("SELECT code FROM enquiries", null);
        try {
            while (c.moveToNext()) {
                String code = safe(c.getString(0));
                if (code.startsWith("ENQ-")) {
                    String numPart = code.substring(4);
                    int dash = numPart.indexOf('-');
                    if (dash > 0) numPart = numPart.substring(0, dash);
                    try {
                        int n = Integer.parseInt(numPart);
                        if (n > maxNum) maxNum = n;
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } finally {
            c.close();
        }
        int curSeq = 101;
        Cursor mc = d.rawQuery("SELECT v FROM meta WHERE k = 'enq_seq' LIMIT 1", null);
        try {
            if (mc.moveToFirst()) {
                try {
                    curSeq = Integer.parseInt(mc.getString(0));
                } catch (NumberFormatException ignored) {
                }
            }
        } finally {
            mc.close();
        }
        if (maxNum + 1 > curSeq) {
            ContentValues mv = new ContentValues();
            mv.put("k", "enq_seq");
            mv.put("v", String.valueOf(maxNum + 1));
            d.insertWithOnConflict("meta", null, mv, SQLiteDatabase.CONFLICT_REPLACE);
        }
    }

    // ---- HTTP Helpers ----

    private static void applyAuthHeaders(HttpURLConnection conn) {
        conn.setRequestProperty("apikey", SUPABASE_KEY);
        if (SUPABASE_KEY.startsWith("eyJ")) {
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
        }
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            applyAuthHeaders(conn);
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            String body = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code + ": " + trimErr(body));
            }
            return body;
        } finally {
            conn.disconnect();
        }
    }

    private static void httpUpsert(String table, String conflictCol, JSONArray payload) throws Exception {
        String urlStr = SUPABASE_URL + "/rest/v1/" + table + "?on_conflict=" + conflictCol;
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            applyAuthHeaders(conn);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String err = readStream(conn.getErrorStream());
                throw new Exception("HTTP " + code + " (" + table + "): " + trimErr(err));
            }
        } finally {
            conn.disconnect();
        }
    }

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return "";
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        return sb.toString();
    }

    private static String trimErr(String s) {
        if (s == null) return "";
        return s.length() > 120 ? s.substring(0, 120) : s;
    }

    private static void postSync(Handler h, final SyncCallback cb,
                                 final boolean ok, final boolean changed, final String msg) {
        if (cb == null) return;
        h.post(new Runnable() {
            @Override
            public void run() {
                cb.onComplete(ok, changed, msg);
            }
        });
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static void putExJson(JSONObject o, Cursor c) throws Exception {
        int ih = c.getColumnIndex("has_exchange");
        o.put("has_exchange", ih >= 0 ? c.getInt(ih) : 0);
        String[] ks = {"exchange_model", "exchange_year", "exchange_km", "exchange_value", "exchange_ownership", "exchange_remark", "allotted_by_key", "allotted_by_name", "allotted_at", "prev_owner_name", "sub_status", "current_activity", "prev_models"};
        for (int i = 0; i < ks.length; i++) {
            int ix = c.getColumnIndex(ks[i]);
            o.put(ks[i], ix >= 0 ? safe(c.getString(ix)) : "");
        }
    }

    private static void readExCv(ContentValues cv, JSONObject r) {
        cv.put("has_exchange", r.optInt("has_exchange", 0));
        cv.put("exchange_model", safe(r.optString("exchange_model", "")));
        cv.put("exchange_year", safe(r.optString("exchange_year", "")));
        cv.put("exchange_km", safe(r.optString("exchange_km", "")));
        cv.put("exchange_value", safe(r.optString("exchange_value", "")));
        cv.put("exchange_ownership", safe(r.optString("exchange_ownership", "")));
        cv.put("exchange_remark", safe(r.optString("exchange_remark", "")));
        cv.put("allotted_by_key", safe(r.optString("allotted_by_key", "")));
        cv.put("allotted_by_name", safe(r.optString("allotted_by_name", "")));
        cv.put("allotted_at", safe(r.optString("allotted_at", "")));
        cv.put("prev_owner_name", safe(r.optString("prev_owner_name", "")));
        cv.put("sub_status", safe(r.optString("sub_status", "")));
        cv.put("prev_models", safe(r.optString("prev_models", "")));
                cv.put("current_activity", safe(r.optString("current_activity", "")));
    }

    private static void fetchMeta(
            String tbl, String ownerKey,
            java.util.HashMap<String, Long> upd,
            java.util.HashSet<String> del) throws Exception {
        String u = SUPABASE_URL + "/rest/v1/" + tbl
                + "?owner_key=eq." + URLEncoder.encode(ownerKey, "UTF-8")
                + "&select=sync_uid,updated_at,deleted&limit=5000";
        JSONArray a = new JSONArray(httpGet(u));
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.getJSONObject(i);
            String k = safe(r.optString("sync_uid", ""));
            if (k.isEmpty()) continue;
            upd.put(k, r.optLong("updated_at", 0L));
            if (r.optInt("deleted", 0) != 0) del.add(k);
        }
    }

    private static boolean markDel(
            SQLiteDatabase d, String tbl, String col,
            java.util.ArrayList<String> list,
            java.util.HashMap<String, Long> upd, boolean logs) {
        if (list.isEmpty()) return false;
        d.beginTransaction();
        try {
            for (int i = 0; i < list.size(); i++) {
                String uid = list.get(i);
                Long rt = upd.get(uid);
                ContentValues dv = new ContentValues();
                dv.put("deleted", 1);
                dv.put("updated_at", rt != null ? rt : System.currentTimeMillis());
                d.update(tbl, dv, col + " = ?", new String[]{uid});
                if (logs) d.update("follow_up_logs", dv,
                        "enquiry_uid = ?", new String[]{uid});
            }
            d.setTransactionSuccessful();
        } finally { d.endTransaction(); }
        return true;
    }

    private static boolean isDupErr(Exception ex) {
        String m = ex == null || ex.getMessage() == null
                ? "" : ex.getMessage().toLowerCase(Locale.US);
        return m.contains("409") || m.contains("23505")
                || m.contains("duplicate");
    }

    private static void pushEnqSafe(
            JSONArray batch, java.util.HashSet<String> blk) throws Exception {
        try {
            httpUpsert("df_enquiries", "sync_uid", batch);
        } catch (Exception ex) {
            if (!isDupErr(ex)) throw ex;
            for (int i = 0; i < batch.length(); i++) {
                JSONObject o = batch.getJSONObject(i);
                JSONArray one = new JSONArray();
                one.put(o);
                try {
                    httpUpsert("df_enquiries", "sync_uid", one);
                } catch (Exception e1) {
                    if (!isDupErr(e1)) throw e1;
                    String u = safe(o.optString("sync_uid", ""));
                    if (!u.isEmpty()) blk.add(u);
                }
            }
        }
    }
}

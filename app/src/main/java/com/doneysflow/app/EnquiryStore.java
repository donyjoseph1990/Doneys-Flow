package com.doneysflow.app;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class EnquiryStore {
    private static final String KEY_SEQ = "enq_seq";
    private final UserDb db;

    public EnquiryStore(UserDb db) {
        this.db = db;
    }

    public static String todayIso() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static Calendar parseIso(String iso) {
        Calendar c = Calendar.getInstance();
        try {
            if (iso != null && iso.trim().length() >= 10) {
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.trim().substring(0, 10));
                if (d != null) {
                    c.setTime(d);
                }
            }
        } catch (Exception ignored) {
        }
        return c;
    }

    public static String addDaysIso(String baseIso, int days) {
        Calendar c = parseIso(baseIso);
        c.add(Calendar.DAY_OF_MONTH, days);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    public static String formatDate(String iso) {
        if (iso == null || iso.trim().isEmpty()) {
            return "-";
        }
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.trim());
            if (d != null) {
                return new SimpleDateFormat("dd MMM yy", Locale.US).format(d);
            }
        } catch (Exception ignored) {
        }
        return iso;
    }

    public static String dueKind(Enquiry e) {
        if (e == null) return "none";
        if ("Delivered".equalsIgnoreCase(e.status) || "Lost".equalsIgnoreCase(e.status)) {
            return "closed";
        }
        if (e.nextFollowUpDate == null || e.nextFollowUpDate.trim().isEmpty()) {
            return "none";
        }
        String next = e.nextFollowUpDate.trim();
        String today = todayIso();
        int cmp = next.compareTo(today);
        if (cmp < 0) return "overdue";
        if (cmp == 0) return "today";
        return "upcoming";
    }

    private String nextCode(SQLiteDatabase sqlDb) {
        int seq = 101;
        Cursor c = sqlDb.rawQuery("SELECT v FROM meta WHERE k = ? LIMIT 1", new String[]{KEY_SEQ});
        try {
            if (c.moveToFirst()) {
                try {
                    seq = Integer.parseInt(c.getString(0));
                } catch (NumberFormatException ignored) {
                    seq = 101;
                }
            }
        } finally {
            c.close();
        }
        while (codeExists(sqlDb, "ENQ-" + seq)) {
            seq++;
        }
        ContentValues mv = new ContentValues();
        mv.put("k", KEY_SEQ);
        mv.put("v", String.valueOf(seq + 1));
        sqlDb.insertWithOnConflict("meta", null, mv, SQLiteDatabase.CONFLICT_REPLACE);
        return "ENQ-" + seq;
    }

    private boolean codeExists(SQLiteDatabase sqlDb, String code) {
        Cursor c = sqlDb.rawQuery("SELECT 1 FROM enquiries WHERE code = ? LIMIT 1", new String[]{code});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    private ContentValues toValues(Enquiry e, long now) {
        ContentValues cv = new ContentValues();
        cv.put("code", e.code);
        cv.put("name", e.name.trim());
        cv.put("phone", e.phone.trim());
        cv.put("model", e.model.trim());
        cv.put("city", safe(e.city));
        cv.put("source", safe(e.source));
        cv.put("finance", safe(e.finance));
        cv.put("budget", safe(e.budget));
        cv.put("follow_up_date", safe(e.followUpDate));
        cv.put("next_follow_up_date", safe(e.nextFollowUpDate));
        cv.put("status", safe(e.status).isEmpty() ? "Warm" : e.status);
        cv.put("sub_status", safe(e.subStatus));
        cv.put("current_activity", safe(e.currentActivity));
        cv.put("prev_models", safe(e.prevModels));
        cv.put("remark", safe(e.remark));
        cv.put("test_drive", e.testDrive ? 1 : 0);
        cv.put("home_meet", e.homeMeet ? 1 : 0);
        cv.put("is_favorite", e.favorite ? 1 : 0);
        cv.put("has_exchange", e.hasExchange ? 1 : 0);
        cv.put("exchange_model", safe(e.exchangeModel));
        cv.put("exchange_year", safe(e.exchangeYear));
        cv.put("exchange_km", safe(e.exchangeKm));
        cv.put("exchange_value", safe(e.exchangeValue));
        cv.put("exchange_ownership", safe(e.exchangeOwnership));
        cv.put("exchange_remark", safe(e.exchangeRemark));
        cv.put("allotted_by_key", safe(e.allottedByKey));
        cv.put("allotted_by_name", safe(e.allottedByName));
        cv.put("allotted_at", safe(e.allottedAt));
        cv.put("prev_owner_name", safe(e.prevOwnerName));
        cv.put("created_at", safe(e.createdAt));
        cv.put("updated_at", now);
        cv.put("deleted", 0);
        return cv;
    }

    public long insert(Enquiry e) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        long now = System.currentTimeMillis();
        sqlDb.beginTransaction();
        try {
            if (e.code == null || e.code.trim().isEmpty()) {
                e.code = nextCode(sqlDb);
            }
            if (e.createdAt == null || e.createdAt.trim().isEmpty()) {
                e.createdAt = todayIso();
            }
            String enqUid = "enq_" + UUID.randomUUID().toString();
            ContentValues cv = toValues(e, now);
            cv.put("sync_uid", enqUid);
            long rowId = sqlDb.insertOrThrow("enquiries", null, cv);
            e.id = rowId;
            if (e.remark != null && !e.remark.trim().isEmpty()) {
                ContentValues lv = new ContentValues();
                lv.put("enquiry_id", rowId);
                lv.put("enquiry_uid", enqUid);
                lv.put("sync_uid", "log_" + UUID.randomUUID().toString());
                lv.put("log_date", safe(e.followUpDate));
                lv.put("status", safe(e.status));
                lv.put("sub_status", safe(e.subStatus));
                lv.put("current_activity", safe(e.currentActivity));
                lv.put("remark", e.remark.trim());
                lv.put("updated_at", now);
                lv.put("deleted", 0);
                sqlDb.insert("follow_up_logs", null, lv);
            }
            sqlDb.setTransactionSuccessful();
            return rowId;
        } finally {
            sqlDb.endTransaction();
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void update(Enquiry e) {
        try {
            SQLiteDatabase sqlDb = db.getWritableDatabase();
            Cursor c = sqlDb.rawQuery(
                    "SELECT model, COALESCE(prev_models, '') FROM enquiries WHERE id = ? LIMIT 1",
                    new String[]{String.valueOf(e.id)});
            try {
                if (c.moveToFirst()) {
                    String oldModel = safe(c.getString(0));
                    String oldPrev = safe(c.getString(1));
                    String basePrev = (e.prevModels != null && !e.prevModels.trim().isEmpty())
                            ? e.prevModels : oldPrev;
                    String newModel = safe(e.model);
                    if (!oldModel.isEmpty() && !oldModel.equalsIgnoreCase(newModel)) {
                        e.prevModels = VehicleLookupHelper.appendPrevModel(
                                basePrev, oldModel, todayIso());
                    } else {
                        e.prevModels = basePrev;
                    }
                }
            } finally {
                c.close();
            }
            long now = System.currentTimeMillis();
            sqlDb.update("enquiries", toValues(e, now), "id = ?", new String[]{String.valueOf(e.id)});
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void updateToggle(long id, boolean isTestDrive, boolean value) {
        try {
        ContentValues cv = new ContentValues();
        cv.put(isTestDrive ? "test_drive" : "home_meet", value ? 1 : 0);
        cv.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("enquiries", cv, "id = ?", new String[]{String.valueOf(id)});
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void logFollowUp(long id, String date, String status, String remark,
                            String nextDate, boolean testDrive, boolean homeMeet) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        long now = System.currentTimeMillis();
        sqlDb.beginTransaction();
        try {
            String enqUid = getEnquirySyncUid(sqlDb, id);
            ContentValues cv = new ContentValues();
            cv.put("follow_up_date", safe(date));
            cv.put("status", safe(status));
            cv.put("remark", safe(remark));
            cv.put("next_follow_up_date", safe(nextDate));
            cv.put("test_drive", testDrive ? 1 : 0);
            cv.put("home_meet", homeMeet ? 1 : 0);
            cv.put("updated_at", now);
            sqlDb.update("enquiries", cv, "id = ?", new String[]{String.valueOf(id)});

            ContentValues lv = new ContentValues();
            lv.put("enquiry_id", id);
            lv.put("enquiry_uid", enqUid);
            lv.put("sync_uid", "log_" + UUID.randomUUID().toString());
            lv.put("log_date", safe(date));
            lv.put("status", safe(status));
            lv.put("remark", safe(remark));
            lv.put("updated_at", now);
            lv.put("deleted", 0);
            sqlDb.insert("follow_up_logs", null, lv);
            sqlDb.setTransactionSuccessful();
        } finally {
            sqlDb.endTransaction();
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    private String getEnquirySyncUid(SQLiteDatabase sqlDb, long id) {
        Cursor c = sqlDb.rawQuery("SELECT sync_uid FROM enquiries WHERE id = ? LIMIT 1",
                new String[]{String.valueOf(id)});
        try {
            if (c.moveToFirst()) {
                String uid = c.getString(0);
                if (uid != null && !uid.trim().isEmpty()) return uid;
            }
        } finally {
            c.close();
        }
        String fresh = "enq_" + UUID.randomUUID().toString();
        ContentValues cv = new ContentValues();
        cv.put("sync_uid", fresh);
        sqlDb.update("enquiries", cv, "id = ?", new String[]{String.valueOf(id)});
        return fresh;
    }

    public void delete(long id) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        long now = System.currentTimeMillis();
        sqlDb.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put("deleted", 1);
            cv.put("updated_at", now);
            sqlDb.update("follow_up_logs", cv, "enquiry_id = ?", new String[]{String.valueOf(id)});
            sqlDb.update("enquiries", cv, "id = ?", new String[]{String.valueOf(id)});
            sqlDb.setTransactionSuccessful();
        } finally {
            sqlDb.endTransaction();
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public List<Enquiry> getAll() {
        List<Enquiry> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, code, name, phone, model, city, source, finance, budget, "
                        + "follow_up_date, next_follow_up_date, status, remark, test_drive, home_meet, created_at "
                        + ", is_favorite , has_exchange, exchange_model, exchange_year, exchange_km, exchange_value , exchange_ownership, exchange_remark , allotted_by_key, allotted_by_name, allotted_at, prev_owner_name, sub_status, current_activity, prev_models FROM enquiries WHERE COALESCE(deleted, 0) = 0 ORDER BY id DESC", null);
        try {
            while (c.moveToNext()) {
                Enquiry e = new Enquiry();
                e.id = c.getLong(0);
                e.code = safe(c.getString(1));
                e.name = safe(c.getString(2));
                e.phone = safe(c.getString(3));
                e.model = safe(c.getString(4));
                e.city = safe(c.getString(5));
                e.source = safe(c.getString(6));
                e.finance = safe(c.getString(7));
                e.budget = safe(c.getString(8));
                e.followUpDate = safe(c.getString(9));
                e.nextFollowUpDate = safe(c.getString(10));
                e.status = safe(c.getString(11));
                if (e.status.isEmpty()) e.status = "Warm";
                e.remark = safe(c.getString(12));
                e.testDrive = c.getInt(13) == 1;
                e.homeMeet = c.getInt(14) == 1;
                int favCol = c.getColumnIndex("is_favorite");
                e.favorite = favCol >= 0 && c.getInt(favCol) == 1;
                int hx = c.getColumnIndex("has_exchange");
                e.hasExchange = hx >= 0 && c.getInt(hx) == 1;
                int xm = c.getColumnIndex("exchange_model");
                e.exchangeModel = xm >= 0 ? safe(c.getString(xm)) : "";
                int xy = c.getColumnIndex("exchange_year");
                e.exchangeYear = xy >= 0 ? safe(c.getString(xy)) : "";
                int xk = c.getColumnIndex("exchange_km");
                e.exchangeKm = xk >= 0 ? safe(c.getString(xk)) : "";
                int xv = c.getColumnIndex("exchange_value");
                e.exchangeValue = xv >= 0 ? safe(c.getString(xv)) : "";
                int xo = c.getColumnIndex("exchange_ownership");
                e.exchangeOwnership = xo >= 0 ? safe(c.getString(xo)) : "";
                int xr = c.getColumnIndex("exchange_remark");
                e.exchangeRemark = xr >= 0 ? safe(c.getString(xr)) : "";
                int ak = c.getColumnIndex("allotted_by_key");
                e.allottedByKey = ak >= 0 ? safe(c.getString(ak)) : "";
                int an = c.getColumnIndex("allotted_by_name");
                e.allottedByName = an >= 0 ? safe(c.getString(an)) : "";
                int aa = c.getColumnIndex("allotted_at");
                e.allottedAt = aa >= 0 ? safe(c.getString(aa)) : "";
                int po = c.getColumnIndex("prev_owner_name");
                e.prevOwnerName = po >= 0 ? safe(c.getString(po)) : "";
                int ss = c.getColumnIndex("sub_status");
                e.subStatus = ss >= 0 ? safe(c.getString(ss)) : "";
                int ca = c.getColumnIndex("current_activity");
                e.currentActivity = ca >= 0 ? safe(c.getString(ca)) : "";
                int pm = c.getColumnIndex("prev_models");
                e.prevModels = pm >= 0 ? safe(c.getString(pm)) : "";
                e.createdAt = safe(c.getString(15));
                list.add(e);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public static String formatDateTime(String isoDate, long ts) {
        if (ts > 0L) {
            try {
                return new SimpleDateFormat("dd MMM yy, hh:mm a", Locale.US)
                        .format(new Date(ts));
            } catch (Exception ignored) {
            }
        }
        return formatDate(isoDate);
    }

    public long addRemarkOnly(long id, String date, String status, String remark) {
        return addRemarkOnly(id, date, status, null, remark);
    }

    public long addRemarkOnly(long id, String date, String status,
                              String subStatus, String remark) {
        return addRemarkOnly(id, date, status, subStatus, null, remark);
    }

    public long addRemarkOnly(long id, String date, String status,
                              String subStatus, String currentActivity,
                              String remark) {
        long now = System.currentTimeMillis();
        try {
            SQLiteDatabase sqlDb = db.getWritableDatabase();
            sqlDb.beginTransaction();
            try {
                String enqUid = getEnquirySyncUid(sqlDb, id);
                ContentValues cv = new ContentValues();
                cv.put("follow_up_date", safe(date));
                cv.put("status", safe(status));
                if (subStatus != null) cv.put("sub_status", safe(subStatus));
                if (currentActivity != null) cv.put("current_activity", safe(currentActivity));
                cv.put("remark", safe(remark));
                cv.put("updated_at", now);
                sqlDb.update("enquiries", cv, "id = ?",
                        new String[]{String.valueOf(id)});

                ContentValues lv = new ContentValues();
                lv.put("enquiry_id", id);
                lv.put("enquiry_uid", enqUid);
                lv.put("sync_uid", "log_" + UUID.randomUUID().toString());
                lv.put("log_date", safe(date));
                lv.put("status", safe(status));
                if (subStatus != null) lv.put("sub_status", safe(subStatus));
                if (currentActivity != null) lv.put("current_activity", safe(currentActivity));
                lv.put("remark", safe(remark));
                lv.put("updated_at", now);
                lv.put("deleted", 0);
                sqlDb.insert("follow_up_logs", null, lv);
                sqlDb.setTransactionSuccessful();
            } finally {
                sqlDb.endTransaction();
            }
            return now;
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void updateFollowUpDetails(long id, String date, String status,
                                      String nextDate, boolean testDrive,
                                      boolean homeMeet) {
        updateFollowUpDetails(id, date, status, null, nextDate, testDrive, homeMeet);
    }

    public void updateFollowUpDetails(long id, String date, String status,
                                      String subStatus, String nextDate,
                                      boolean testDrive, boolean homeMeet) {
        updateFollowUpDetails(id, date, status, subStatus, null, nextDate, testDrive, homeMeet);
    }

    public void updateFollowUpDetails(long id, String date, String status,
                                      String subStatus, String currentActivity,
                                      String nextDate, boolean testDrive,
                                      boolean homeMeet) {
        try {
            SQLiteDatabase sqlDb = db.getWritableDatabase();
            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put("follow_up_date", safe(date));
            cv.put("status", safe(status));
            if (subStatus != null) cv.put("sub_status", safe(subStatus));
            if (currentActivity != null) cv.put("current_activity", safe(currentActivity));
            cv.put("next_follow_up_date", safe(nextDate));
            cv.put("test_drive", testDrive ? 1 : 0);
            cv.put("home_meet", homeMeet ? 1 : 0);
            cv.put("updated_at", now);
            sqlDb.update("enquiries", cv, "id = ?",
                    new String[]{String.valueOf(id)});
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public List<Enquiry.FollowUpLog> getLogs(long enquiryId) {
        List<Enquiry.FollowUpLog> logs = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, enquiry_id, log_date, status, remark, "
                        + "COALESCE(updated_at, 0), COALESCE(sub_status, ''), COALESCE(current_activity, '') FROM follow_up_logs "
                        + "WHERE enquiry_id = ? AND COALESCE(deleted, 0) = 0 "
                        + "ORDER BY COALESCE(updated_at, 0) DESC, id DESC",
                new String[]{String.valueOf(enquiryId)});
        try {
            while (c.moveToNext()) {
                Enquiry.FollowUpLog l = new Enquiry.FollowUpLog();
                l.id = c.getLong(0);
                l.enquiryId = c.getLong(1);
                l.logDate = safe(c.getString(2));
                l.status = safe(c.getString(3));
                l.remark = safe(c.getString(4));
                l.updatedAt = c.getLong(5);
                l.subStatus = safe(c.getString(6));
                l.currentActivity = safe(c.getString(7));
                logs.add(l);
            }
        } finally {
            c.close();
        }
        return logs;
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public void updateFavorite(long id, boolean value) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_favorite", value ? 1 : 0);
        try { cv.put("updated_at", System.currentTimeMillis()); } catch (Exception ignored) {}
        sqlDb.update("enquiries", cv, "id = ?", new String[]{String.valueOf(id)});
        Cursor c = sqlDb.rawQuery("SELECT phone FROM enquiries WHERE id = ? LIMIT 1", new String[]{String.valueOf(id)});
        try {
            if (c.moveToFirst()) syncCustomerFavByPhone(sqlDb, c.getString(0), value);
        } finally {
            c.close();
        }
        
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void setFavoriteByPhone(String phone, boolean value) {
        try {
        String norm = normDigits(phone);
        if (norm.isEmpty()) return;
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        Cursor c = sqlDb.rawQuery("SELECT id, phone FROM enquiries", null);
        try {
            while (c.moveToNext()) {
                if (norm.equals(normDigits(c.getString(1)))) {
                    ContentValues cv = new ContentValues();
                    cv.put("is_favorite", value ? 1 : 0);
                    try { cv.put("updated_at", System.currentTimeMillis()); } catch (Exception ignored) {}
                    sqlDb.update("enquiries", cv, "id = ?", new String[]{String.valueOf(c.getLong(0))});
                }
            }
        } finally {
            c.close();
        }
        
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    private void syncCustomerFavByPhone(SQLiteDatabase sqlDb, String phone, boolean value) {
        try {
        String norm = normDigits(phone);
        if (norm.isEmpty()) return;
        try {
            Cursor c = sqlDb.rawQuery("SELECT id, phone FROM customers", null);
            try {
                while (c.moveToNext()) {
                    if (norm.equals(normDigits(c.getString(1)))) {
                        ContentValues cv = new ContentValues();
                        cv.put("is_favorite", value ? 1 : 0);
                        try { cv.put("updated_at", System.currentTimeMillis()); } catch (Exception ignored) {}
                        sqlDb.update("customers", cv, "id = ?", new String[]{String.valueOf(c.getLong(0))});
                    }
                }
            } finally {
                c.close();
            }
        } catch (Exception ignored) {}
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public static String normDigits(String raw) {
        if (raw == null) return "";
        String d = raw.replaceAll("[^0-9]", "");
        return d.length() > 10 ? d.substring(d.length() - 10) : d;
    }

}

package com.doneysflow.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class UserDb extends SQLiteOpenHelper {
    private static final String PREFS = "doneys_flow_prefs";
    private static final int DB_VERSION = 11;
    private final Context appCtx;

    public UserDb(Context ctx) {
        super(ctx.getApplicationContext(), "doneys_flow.db", null, DB_VERSION);
        this.appCtx = ctx.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase d) {
        ensureSchema(d);
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int oldVersion, int newVersion) {
        ensureSchema(d);
    }

    private void ensureSchema(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "phone TEXT UNIQUE NOT NULL, "
                + "email TEXT NOT NULL, "
                + "created_at INTEGER)");

        d.execSQL("CREATE TABLE IF NOT EXISTS enquiries ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "code TEXT UNIQUE, "
                + "name TEXT NOT NULL, "
                + "phone TEXT NOT NULL, "
                + "model TEXT NOT NULL, "
                + "city TEXT, "
                + "source TEXT, "
                + "finance TEXT, "
                + "budget TEXT, "
                + "follow_up_date TEXT, "
                + "next_follow_up_date TEXT, "
                + "status TEXT, "
                + "remark TEXT, "
                + "test_drive INTEGER DEFAULT 0, "
                + "home_meet INTEGER DEFAULT 0, "
                + "created_at TEXT, "
                + "sync_uid TEXT, "
                + "updated_at INTEGER DEFAULT 0, "
                + "deleted INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS follow_up_logs ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "enquiry_id INTEGER NOT NULL, "
                + "log_date TEXT, "
                + "status TEXT, "
                + "remark TEXT, "
                + "sync_uid TEXT, "
                + "enquiry_uid TEXT, "
                + "updated_at INTEGER DEFAULT 0, "
                + "deleted INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS customers ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "phone TEXT NOT NULL, "
                + "city TEXT, "
                + "notes TEXT, "
                + "created_at TEXT, "
                + "sync_uid TEXT, "
                + "updated_at INTEGER DEFAULT 0, "
                + "deleted INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS vehicles ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "brand TEXT, "
                + "model TEXT NOT NULL, "
                + "variant TEXT, "
                + "fuel TEXT, "
                + "price TEXT, "
                + "stock TEXT, "
                + "td_available INTEGER DEFAULT 1, "
                + "notes TEXT, "
                + "created_at TEXT, "
                + "sync_uid TEXT, "
                + "updated_at INTEGER DEFAULT 0, "
                + "deleted INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS custom_options ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "kind TEXT NOT NULL, "
                + "label TEXT NOT NULL, "
                + "sort_order INTEGER DEFAULT 0, "
                + "sync_uid TEXT, "
                + "updated_at INTEGER DEFAULT 0, "
                + "deleted INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS meta ("
                + "k TEXT PRIMARY KEY, "
                + "v TEXT)");

        // Safe column additions for upgrades from v1/v2/v3
        String[] syncTables = {"enquiries", "follow_up_logs", "customers", "vehicles", "custom_options"};
        for (String tbl : syncTables) {
            ensureColumn(d, tbl, "sync_uid", "TEXT");
            ensureColumn(d, tbl, "updated_at", "INTEGER DEFAULT 0");
            ensureColumn(d, tbl, "deleted", "INTEGER DEFAULT 0");
        }
        ensureColumn(d, "follow_up_logs", "enquiry_uid", "TEXT");

        backfillSyncIds(d);
    
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN is_favorite INTEGER DEFAULT 0"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE customers ADD COLUMN is_favorite INTEGER DEFAULT 0"); } catch (Exception ignored) {}
    
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN has_exchange INTEGER DEFAULT 0"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_model TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_year TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_km TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_value TEXT DEFAULT ''"); } catch (Exception ignored) {}
    
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_ownership TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN exchange_remark TEXT DEFAULT ''"); } catch (Exception ignored) {}
    
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN allotted_by_key TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN allotted_by_name TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN allotted_at TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN prev_owner_name TEXT DEFAULT ''"); } catch (Exception ignored) {}
    
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN sub_status TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE follow_up_logs ADD COLUMN sub_status TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN current_activity TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE follow_up_logs ADD COLUMN current_activity TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE enquiries ADD COLUMN prev_models TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE vehicles ADD COLUMN photo_front_b64 TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE vehicles ADD COLUMN photo_side_b64 TEXT DEFAULT ''"); } catch (Exception ignored) {}
        try { d.execSQL("ALTER TABLE vehicles ADD COLUMN photo_back_b64 TEXT DEFAULT ''"); } catch (Exception ignored) {}
    }

    private void ensureColumn(SQLiteDatabase d, String table, String col, String def) {
        Set<String> cols = new HashSet<>();
        Cursor c = d.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            while (c.moveToNext()) {
                String name = c.getString(1);
                if (name != null) cols.add(name.toLowerCase(Locale.US));
            }
        } finally {
            c.close();
        }
        if (!cols.contains(col.toLowerCase(Locale.US))) {
            d.execSQL("ALTER TABLE " + table + " ADD COLUMN " + col + " " + def);
        }
    }

    public void backfillSyncIds(SQLiteDatabase d) {
        long now = System.currentTimeMillis();
        backfillTable(d, "enquiries", "enq_", now);
        backfillTable(d, "customers", "cus_", now);
        backfillTable(d, "vehicles", "veh_", now);
        backfillTable(d, "follow_up_logs", "log_", now);

        // Link follow_up_logs.enquiry_uid to parent enquiries.sync_uid
        d.execSQL("UPDATE follow_up_logs SET enquiry_uid = ("
                + "SELECT e.sync_uid FROM enquiries e WHERE e.id = follow_up_logs.enquiry_id LIMIT 1"
                + ") WHERE enquiry_uid IS NULL OR enquiry_uid = ''");
    }

    private void backfillTable(SQLiteDatabase d, String table, String prefix, long now) {
        Cursor c = d.rawQuery(
                "SELECT id FROM " + table + " WHERE sync_uid IS NULL OR sync_uid = ''", null);
        try {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                ContentValues cv = new ContentValues();
                cv.put("sync_uid", prefix + UUID.randomUUID().toString());
                cv.put("updated_at", now);
                d.update(table, cv, "id = ?", new String[]{String.valueOf(id)});
            }
        } finally {
            c.close();
        }
    }

    public static String computeOwnerKey(String phone, String email) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        while (digits.length() > 10 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (digits.length() == 10) {
            digits = "91" + digits;
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = "91" + digits.substring(1);
        }
        String em = email == null ? "" : email.trim().toLowerCase(java.util.Locale.US);
        return digits + "|" + em;
    }

    public String getOwnerKey() {
        return computeOwnerKey(getSessionPhone(), getSessionEmail());
    }

    public void registerUser(String name, String phone, String email) {
        try {
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("phone", phone.trim());
        cv.put("email", email.trim().toLowerCase(Locale.US));
        cv.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("users", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public String findUserName(String phone, String email) {
        String cleanDigits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT name, phone FROM users WHERE LOWER(email) = LOWER(?)",
                new String[]{email.trim()});
        try {
            while (c.moveToNext()) {
                String rowPhone = c.getString(1);
                String rowDigits = rowPhone == null ? "" : rowPhone.replaceAll("[^0-9]", "");
                if (rowDigits.equals(cleanDigits)) {
                    return c.getString(0);
                }
            }
            return null;
        } finally {
            c.close();
        }
    }

    public void updateUserProfile(String oldPhone, String newName, String newPhone, String newEmail) {
        try {
        SQLiteDatabase d = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", newName.trim());
        cv.put("phone", newPhone.trim());
        cv.put("email", newEmail.trim().toLowerCase(Locale.US));
        int rows = 0;
        if (oldPhone != null && !oldPhone.trim().isEmpty()) {
            rows = d.update("users", cv, "phone = ?", new String[]{oldPhone.trim()});
        }
        if (rows == 0) {
            cv.put("created_at", System.currentTimeMillis());
            d.insertWithOnConflict("users", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
        saveSession(newName, newPhone, newEmail);
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void saveSession(String name, String phone, String email) {
        SharedPreferences sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putBoolean("logged_in", true)
                .putString("user_name", name.trim())
                .putString("user_phone", phone.trim())
                .putString("user_email", email.trim().toLowerCase(Locale.US))
                .putLong("user_updated_at", System.currentTimeMillis())
                .apply();
    }

    public long getUserUpdatedAt() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("user_updated_at", 0L);
    }

    public void setUserUpdatedAt(long ts) {
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("user_updated_at", ts).apply();
    }

    public boolean isLoggedIn() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("logged_in", false);
    }

    public String getSessionName() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("user_name", "User");
    }

    public String getSessionPhone() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("user_phone", "");
    }

    public String getSessionEmail() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("user_email", "");
    }

    public String getLastSyncText() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("last_sync_text", "Not synced yet");
    }

    public void setLastSyncText(String txt) {
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("last_sync_text", txt).apply();
    }

    public void clearSession() {
        AutoBackupManager.invalidateSession();
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("logged_in", false)
                .remove("last_sync_text")
                .remove("role_owner_key")
                .remove("role_value")
                .remove("role_super")
                .apply();
    }

    public void clearWorkspaceData() {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            d.delete("follow_up_logs", null, null);
            d.delete("enquiries", null, null);
            d.delete("customers", null, null);
            d.delete("vehicles", null, null);
            d.delete("custom_options", null, null);
            d.delete("meta", null, null);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }
}

package com.doneysflow.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class UserDb extends SQLiteOpenHelper {
    private static final String PREFS = "doneys_flow_prefs";
    private static final int DB_VERSION = 3;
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
                + "created_at TEXT)");

        d.execSQL("CREATE TABLE IF NOT EXISTS follow_up_logs ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "enquiry_id INTEGER NOT NULL, "
                + "log_date TEXT, "
                + "status TEXT, "
                + "remark TEXT)");

        d.execSQL("CREATE TABLE IF NOT EXISTS customers ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "phone TEXT NOT NULL, "
                + "city TEXT, "
                + "notes TEXT, "
                + "created_at TEXT)");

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
                + "created_at TEXT)");

        d.execSQL("CREATE TABLE IF NOT EXISTS custom_options ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "kind TEXT NOT NULL, "
                + "label TEXT NOT NULL, "
                + "sort_order INTEGER DEFAULT 0)");

        d.execSQL("CREATE TABLE IF NOT EXISTS meta ("
                + "k TEXT PRIMARY KEY, "
                + "v TEXT)");
    }

    public void registerUser(String name, String phone, String email) {
        ContentValues cv = new ContentValues();
        cv.put("name", name.trim());
        cv.put("phone", phone.trim());
        cv.put("email", email.trim().toLowerCase());
        cv.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("users", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public String findUserName(String phone, String email) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT name FROM users WHERE phone = ? AND LOWER(email) = LOWER(?) LIMIT 1",
                new String[]{phone.trim(), email.trim()});
        try {
            if (c.moveToFirst()) {
                return c.getString(0);
            }
            return null;
        } finally {
            c.close();
        }
    }

    public void updateUserProfile(String oldPhone, String newName, String newPhone, String newEmail) {
        SQLiteDatabase d = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", newName.trim());
        cv.put("phone", newPhone.trim());
        cv.put("email", newEmail.trim().toLowerCase());
        int rows = 0;
        if (oldPhone != null && !oldPhone.trim().isEmpty()) {
            rows = d.update("users", cv, "phone = ?", new String[]{oldPhone.trim()});
        }
        if (rows == 0) {
            cv.put("created_at", System.currentTimeMillis());
            d.insertWithOnConflict("users", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
        saveSession(newName, newPhone, newEmail);
    }

    public void saveSession(String name, String phone, String email) {
        SharedPreferences sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putBoolean("logged_in", true)
                .putString("user_name", name.trim())
                .putString("user_phone", phone.trim())
                .putString("user_email", email.trim().toLowerCase())
                .apply();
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

    public void clearSession() {
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean("logged_in", false).apply();
    }
}

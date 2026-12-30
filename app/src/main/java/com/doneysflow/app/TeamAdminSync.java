package com.doneysflow.app;

import android.content.Context;
import android.content.SharedPreferences;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class TeamAdminSync {
    private static final String PREFS = "doneys_flow_prefs";
    private static final String KEY_ROLE_OWNER = "role_owner_key";
    private static final String KEY_ROLE_VAL = "role_value";
    private static final String KEY_SUPER_VAL = "role_super";

    public static class AdminEntry {
        public long id;
        public String email = "", phone = "", note = "";
        public long createdAt;
        public boolean isSuperAdmin;
    }

    public static class TeamUser {
        public String ownerKey = "", name = "", phone = "", email = "", role = "member";
        public long updatedAt;
        public boolean isAdmin;
        public boolean isSuperAdmin;
        public boolean isActive = true;
        public String avatarB64 = "";
    }

    public static class TeamEnquiry {
        public String syncUid = "", ownerKey = "", code = "", name = "", phone = "", model = "";
        public String city = "", source = "Walk-in", finance = "Finance", budget = "";
        public String followUpDate = "", nextFollowUpDate = "", status = "Warm", subStatus = "", currentActivity = "", prevModels = "", remark = "", createdAt = "";
        public boolean testDrive = false, homeMeet = false, favorite = false;
        public boolean hasExchange = false;
        public String exchangeModel = "", exchangeYear = "", exchangeKm = "", exchangeValue = "";
        public String exchangeOwnership = "", exchangeRemark = "";
        public String allottedByKey = "", allottedByName = "", allottedAt = "", prevOwnerName = "";
        public long updatedAt;
    }

    public static class TeamCustomer {
        public String syncUid = "", ownerKey = "", name = "", phone = "", city = "", notes = "", createdAt = "";
        public boolean favorite = false;
        public long updatedAt;
    }

    public static class TeamLog {
        public String syncUid = "", ownerKey = "", enquiryUid = "", logDate = "", status = "", subStatus = "", currentActivity = "", remark = "";
        public long updatedAt;
    }

    public static class TeamVehicle {
        public String syncUid = "", ownerKey = "", brand = "", model = "", variant = "";
        public String fuel = "Petrol", price = "", stock = "In Stock", notes = "";
        public String photoFrontB64 = "", photoSideB64 = "", photoBackB64 = "";
        public boolean tdAvailable = true;
        public long updatedAt;

        public String displayLabel() {
            StringBuilder sb = new StringBuilder();
            if (!safe(brand).isEmpty()) sb.append(safe(brand)).append(" ");
            sb.append(safe(model));
            if (!safe(variant).isEmpty()) sb.append(" - ").append(safe(variant));
            return sb.toString().trim();
        }
    }

    public static class TeamSnapshot {
        public List<TeamUser> users = new ArrayList<TeamUser>();
        public List<AdminEntry> admins = new ArrayList<AdminEntry>();
        public List<TeamEnquiry> enquiries = new ArrayList<TeamEnquiry>();
        public List<TeamCustomer> customers = new ArrayList<TeamCustomer>();
        public List<TeamLog> logs = new ArrayList<TeamLog>();
        public List<TeamVehicle> vehicles = new ArrayList<TeamVehicle>();
    }

    public interface RoleCallback { void onResult(boolean isAdmin); }
    public interface ActiveCallback { void onResult(boolean active); }
    public interface DirectoryCallback { void onResult(boolean ok, List<TeamUser> users, String error); }
    public interface DataCallback { void onResult(boolean ok, TeamSnapshot snap, String error); }
    public interface OpCallback { void onResult(boolean ok, String error); }
    public interface LogsCallback { void onResult(boolean ok, List<TeamLog> logs, String error); }

    public static boolean isAdmin(Context ctx, UserDb db) {
        if (ctx == null || db == null) return false;
        String myKey = UserDb.computeOwnerKey(db.getSessionPhone(), db.getSessionEmail());
        if (myKey == null || myKey.isEmpty()) return false;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return myKey.equals(sp.getString(KEY_ROLE_OWNER, ""))
                && "admin".equalsIgnoreCase(sp.getString(KEY_ROLE_VAL, "member"));
    }

    public static boolean isSuperAdmin(Context ctx, UserDb db) {
        if (ctx == null || db == null) return false;
        String myKey = UserDb.computeOwnerKey(db.getSessionPhone(), db.getSessionEmail());
        if (myKey == null || myKey.isEmpty()) return false;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return myKey.equals(sp.getString(KEY_ROLE_OWNER, ""))
                && "admin".equalsIgnoreCase(sp.getString(KEY_ROLE_VAL, "member"))
                && sp.getBoolean(KEY_SUPER_VAL, false);
    }

    private static void setCachedRoleEx(Context ctx, String ownerKey, boolean admin, boolean sup) {
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ROLE_OWNER, safe(ownerKey))
                .putString(KEY_ROLE_VAL, admin ? "admin" : "member")
                .putBoolean(KEY_SUPER_VAL, admin && sup).apply();
    }

    private static void setCachedRole(Context ctx, String ownerKey, boolean admin) {
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ROLE_OWNER, safe(ownerKey))
                .putString(KEY_ROLE_VAL, admin ? "admin" : "member").apply();
    }

    public static String normEmail(String s) { return s == null ? "" : s.trim().toLowerCase(Locale.US); }
    public static String normDigits(String s) { return s == null ? "" : s.replaceAll("[^0-9]", ""); }

    private static String stripZeros(String d) {
        int i = 0;
        while (i < d.length() - 1 && d.charAt(i) == '0') i++;
        return d.substring(i);
    }

    public static boolean phoneMatches(String a, String b) {
        String da = normDigits(a), db = normDigits(b);
        if (da.isEmpty() || db.isEmpty()) return false;
        if (da.equals(db)) return true;
        String za = stripZeros(da), zb = stripZeros(db);
        if (za.equals(zb)) return true;
        return Math.min(za.length(), zb.length()) >= 9 && (za.endsWith(zb) || zb.endsWith(za));
    }

    public static boolean matchesAllowlist(String email, String phone, List<AdminEntry> admins) {
        String ne = normEmail(email);
        for (int i = 0; i < admins.size(); i++) {
            AdminEntry a = admins.get(i);
            String ae = normEmail(a.email);
            if (!ae.isEmpty() && !ne.isEmpty() && ae.equals(ne)) return true;
            if (!normDigits(a.phone).isEmpty() && phoneMatches(phone, a.phone)) return true;
        }
        return false;
    }

    public static void refreshRoleAsync(final Context ctx, final UserDb db, final RoleCallback cb) {
        if (ctx == null || db == null) return;
        final Context appCtx = ctx.getApplicationContext();
        final String myPhone = safe(db.getSessionPhone()), myEmail = safe(db.getSessionEmail());
        final String myKey = UserDb.computeOwnerKey(myPhone, myEmail);
        new Thread(new Runnable() {
            @Override public void run() {
                boolean resolved = isAdmin(appCtx, db);
                try {
                    List<AdminEntry> admins = fetchAdminsRaw();
                    resolved = matchesAllowlist(myEmail, myPhone, admins);
                    boolean isSup = false;
                    for (int si = 0; si < admins.size(); si++) {
                        AdminEntry ae = admins.get(si);
                        if (!ae.isSuperAdmin) continue;
                        if ((!normEmail(ae.email).isEmpty() && normEmail(ae.email).equals(normEmail(myEmail)))
                                || (!normDigits(ae.phone).isEmpty() && phoneMatches(myPhone, ae.phone))) { isSup = true; break; }
                    }
                    setCachedRoleEx(appCtx, myKey, resolved, isSup);
                    String targetRole = resolved ? "admin" : "member";
                    JSONArray arr = new JSONArray(httpGet(base() + "/rest/v1/df_users?owner_key=eq."
                            + enc(myKey) + "&select=owner_key,name,phone,email,role,updated_at"));
                    if (arr.length() > 0) {
                        JSONObject r = arr.getJSONObject(0);
                        if (!targetRole.equalsIgnoreCase(safe(r.optString("role", "member")))) {
                            upsertUserRole(myKey, safe(r.optString("name", db.getSessionName())),
                                    safe(r.optString("phone", myPhone)), safe(r.optString("email", myEmail)),
                                    targetRole, r.optLong("updated_at", 0L));
                        }
                    }
                } catch (Exception ignored) {}
                final boolean out = resolved;
                postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(out); } });
            }
        }).start();
    }

    public static void fetchTeamDataAsync(final DataCallback cb) { fetchTeamDataAsync(true, cb); }
    public static void fetchTeamDataAsync(final boolean viewerIsSuper, final DataCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final TeamSnapshot snap = new TeamSnapshot();
                    snap.admins = fetchAdminsRaw();
                    JSONArray uArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?select=owner_key,name,phone,email,role,is_active,avatar_b64,updated_at&order=name.asc"));
                    for (int i = 0; i < uArr.length(); i++) {
                        JSONObject r = uArr.getJSONObject(i);
                        TeamUser u = new TeamUser();
                        u.ownerKey = safe(r.optString("owner_key", ""));
                        u.name = safe(r.optString("name", "User"));
                        u.phone = safe(r.optString("phone", ""));
                        u.email = safe(r.optString("email", ""));
                        u.role = safe(r.optString("role", "member"));
                        u.updatedAt = r.optLong("updated_at", 0L);
                        u.isActive = r.optInt("is_active", 1) != 0;
                        u.avatarB64 = safe(r.optString("avatar_b64", ""));
                        u.isAdmin = matchesAllowlist(u.email, u.phone, snap.admins);
                        u.isSuperAdmin = matchesSuper(u.email, u.phone, snap.admins);
                        snap.users.add(u);
                    }
                    JSONArray eArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_enquiries?deleted=eq.0&select=sync_uid,owner_key,code,name,phone,model,city,source,finance,budget,follow_up_date,next_follow_up_date,status,remark,test_drive,home_meet,created_at,updated_at,is_favorite,has_exchange,exchange_model,exchange_year,exchange_km,exchange_value,exchange_ownership,exchange_remark,allotted_by_key,allotted_by_name,allotted_at,prev_owner_name,sub_status,current_activity,prev_models&order=updated_at.desc&limit=5000"));
                    for (int i = 0; i < eArr.length(); i++) {
                        JSONObject r = eArr.getJSONObject(i);
                        TeamEnquiry e = new TeamEnquiry();
                        e.syncUid = safe(r.optString("sync_uid", "")); e.ownerKey = safe(r.optString("owner_key", ""));
                        e.code = safe(r.optString("code", "")); e.name = safe(r.optString("name", ""));
                        e.phone = safe(r.optString("phone", "")); e.model = safe(r.optString("model", ""));
                        e.city = safe(r.optString("city", "")); e.source = safe(r.optString("source", "Walk-in"));
                        e.finance = safe(r.optString("finance", "Finance")); e.budget = safe(r.optString("budget", ""));
                        e.followUpDate = safe(r.optString("follow_up_date", ""));
                        e.nextFollowUpDate = safe(r.optString("next_follow_up_date", ""));
                        e.status = safe(r.optString("status", "Warm"));
                        if (e.status.isEmpty()) e.status = "Warm";
                        e.subStatus = safe(r.optString("sub_status", ""));
                        e.currentActivity = safe(r.optString("current_activity", ""));
                        e.prevModels = safe(r.optString("prev_models", ""));
                        e.remark = safe(r.optString("remark", ""));
                        e.testDrive = r.optInt("test_drive", 0) == 1; e.homeMeet = r.optInt("home_meet", 0) == 1;
                        e.favorite = r.optInt("is_favorite", 0) == 1;
                        e.hasExchange = r.optInt("has_exchange", 0) == 1;
                        e.exchangeModel = safe(r.optString("exchange_model", ""));
                        e.exchangeYear = safe(r.optString("exchange_year", ""));
                        e.exchangeKm = safe(r.optString("exchange_km", ""));
                        e.exchangeValue = safe(r.optString("exchange_value", ""));
                        e.exchangeOwnership = safe(r.optString("exchange_ownership", ""));
                        e.exchangeRemark = safe(r.optString("exchange_remark", ""));
                        e.allottedByKey = safe(r.optString("allotted_by_key", ""));
                        e.allottedByName = safe(r.optString("allotted_by_name", ""));
                        e.allottedAt = safe(r.optString("allotted_at", ""));
                        e.prevOwnerName = safe(r.optString("prev_owner_name", ""));
                        e.createdAt = safe(r.optString("created_at", "")); e.updatedAt = r.optLong("updated_at", 0L);
                        snap.enquiries.add(e);
                    }
                    JSONArray cArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_customers?deleted=eq.0&select=sync_uid,owner_key,name,phone,city,notes,created_at,updated_at,is_favorite&order=name.asc&limit=5000"));
                    for (int i = 0; i < cArr.length(); i++) {
                        JSONObject r = cArr.getJSONObject(i);
                        TeamCustomer c = new TeamCustomer();
                        c.syncUid = safe(r.optString("sync_uid", "")); c.ownerKey = safe(r.optString("owner_key", ""));
                        c.name = safe(r.optString("name", "")); c.phone = safe(r.optString("phone", ""));
                        c.city = safe(r.optString("city", "")); c.notes = safe(r.optString("notes", ""));
                        c.favorite = r.optInt("is_favorite", 0) == 1;
                        c.createdAt = safe(r.optString("created_at", "")); c.updatedAt = r.optLong("updated_at", 0L);
                        snap.customers.add(c);
                    }
                    JSONArray lArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_follow_up_logs?deleted=eq.0&select=sync_uid,owner_key,enquiry_uid,log_date,status,sub_status,current_activity,remark,updated_at&order=updated_at.desc&limit=5000"));
                    for (int i = 0; i < lArr.length(); i++) {
                        JSONObject r = lArr.getJSONObject(i);
                        TeamLog l = new TeamLog();
                        l.syncUid = safe(r.optString("sync_uid", ""));
                        l.ownerKey = safe(r.optString("owner_key", ""));
                        l.enquiryUid = safe(r.optString("enquiry_uid", ""));
                        l.logDate = safe(r.optString("log_date", ""));
                        l.status = safe(r.optString("status", ""));
                        l.subStatus = safe(r.optString("sub_status", ""));
                        l.currentActivity = safe(r.optString("current_activity", ""));
                        l.remark = safe(r.optString("remark", ""));
                        l.updatedAt = r.optLong("updated_at", 0L);
                        snap.logs.add(l);
                    }
                    try {
                        JSONArray vArr = new JSONArray(httpGet(base()
                                + "/rest/v1/df_vehicles?deleted=eq.0&select=sync_uid,owner_key,brand,model,variant,fuel,price,stock,td_available,notes,photo_front_b64,photo_side_b64,photo_back_b64,updated_at&limit=500"));
                        for (int i = 0; i < vArr.length(); i++) {
                            JSONObject r = vArr.getJSONObject(i);
                            TeamVehicle tv = new TeamVehicle();
                            tv.syncUid = safe(r.optString("sync_uid", ""));
                            tv.ownerKey = safe(r.optString("owner_key", ""));
                            tv.brand = safe(r.optString("brand", ""));
                            tv.model = safe(r.optString("model", ""));
                            tv.variant = safe(r.optString("variant", ""));
                            tv.fuel = safe(r.optString("fuel", "Petrol"));
                            tv.price = safe(r.optString("price", ""));
                            tv.stock = safe(r.optString("stock", "In Stock"));
                            tv.tdAvailable = r.optInt("td_available", 1) == 1;
                            tv.notes = safe(r.optString("notes", ""));
                            tv.photoFrontB64 = safe(r.optString("photo_front_b64", ""));
                            tv.photoSideB64 = safe(r.optString("photo_side_b64", ""));
                            tv.photoBackB64 = safe(r.optString("photo_back_b64", ""));
                            tv.updatedAt = r.optLong("updated_at", 0L);
                            snap.vehicles.add(tv);
                        }
                    } catch (Exception ignored) {
                        try {
                            JSONArray vArr2 = new JSONArray(httpGet(base()
                                    + "/rest/v1/df_vehicles?deleted=eq.0&select=sync_uid,owner_key,brand,model,variant,fuel,price,stock,td_available,notes,updated_at&limit=500"));
                            for (int i = 0; i < vArr2.length(); i++) {
                                JSONObject r = vArr2.getJSONObject(i);
                                TeamVehicle tv = new TeamVehicle();
                                tv.syncUid = safe(r.optString("sync_uid", ""));
                                tv.ownerKey = safe(r.optString("owner_key", ""));
                                tv.brand = safe(r.optString("brand", ""));
                                tv.model = safe(r.optString("model", ""));
                                tv.variant = safe(r.optString("variant", ""));
                                tv.fuel = safe(r.optString("fuel", "Petrol"));
                                tv.price = safe(r.optString("price", ""));
                                tv.stock = safe(r.optString("stock", "In Stock"));
                                tv.tdAvailable = r.optInt("td_available", 1) == 1;
                                tv.notes = safe(r.optString("notes", ""));
                                tv.updatedAt = r.optLong("updated_at", 0L);
                                snap.vehicles.add(tv);
                            }
                        } catch (Exception ignored2) {}
                    }
                    if (!viewerIsSuper) filterOutSuper(snap);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, snap, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, new TeamSnapshot(), safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void fetchLogsAsync(final String enquiryUid, final LogsCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray arr = new JSONArray(httpGet(base() + "/rest/v1/df_follow_up_logs?enquiry_uid=eq."
                            + enc(enquiryUid) + "&deleted=eq.0&order=updated_at.desc"));
                    final List<TeamLog> list = new ArrayList<TeamLog>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        TeamLog l = new TeamLog();
                        l.syncUid = safe(r.optString("sync_uid", "")); l.enquiryUid = safe(r.optString("enquiry_uid", ""));
                        l.logDate = safe(r.optString("log_date", "")); l.status = safe(r.optString("status", ""));
                        l.subStatus = safe(r.optString("sub_status", "")); l.currentActivity = safe(r.optString("current_activity", ""));
                        l.remark = safe(r.optString("remark", "")); l.updatedAt = r.optLong("updated_at", 0L);
                        list.add(l);
                    }
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, list, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, new ArrayList<TeamLog>(), safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void updateEnquiryAsync(final TeamEnquiry e, final boolean deleted, final OpCallback cb) {
        if (deleted) {
            postMain(new Runnable() {
                @Override public void run() {
                    if (cb != null) cb.onResult(false, "Only Super Admin can delete other users' enquiries");
                }
            });
            return;
        }
        updateEnquiryInternalAsync(e, false, cb);
    }

    public static void deleteEnquiryAsync(
            final Context ctx, final UserDb db,
            final TeamEnquiry e, final OpCallback cb) {
        if (ctx == null || db == null || e == null) {
            postMain(new Runnable() {
                @Override public void run() {
                    if (cb != null) cb.onResult(false, "Invalid request");
                }
            });
            return;
        }
        final String myEmail = safe(db.getSessionEmail());
        final String myPhone = safe(db.getSessionPhone());
        final String myKey = UserDb.computeOwnerKey(myPhone, myEmail);
        final boolean isOwn = !myKey.isEmpty() && myKey.equals(safe(e.ownerKey));
        if (isOwn) {
            updateEnquiryInternalAsync(e, true, cb);
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                boolean allowed;
                try {
                    List<AdminEntry> admins = fetchAdminsRaw();
                    allowed = matchesSuper(myEmail, myPhone, admins);
                } catch (final Exception ex) {
                    postMain(new Runnable() {
                        @Override public void run() {
                            if (cb != null) cb.onResult(false, "Verify failed: " + safe(ex.getMessage()));
                        }
                    });
                    return;
                }
                if (!allowed) {
                    postMain(new Runnable() {
                        @Override public void run() {
                            if (cb != null) cb.onResult(false, "Only Super Admin can delete other users' enquiries");
                        }
                    });
                    return;
                }
                try {
                    JSONObject o = enqJson(e, System.currentTimeMillis(), true);
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_enquiries", "sync_uid", arr);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    private static void updateEnquiryInternalAsync(final TeamEnquiry e, final boolean deleted, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = enqJson(e, System.currentTimeMillis(), deleted);
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_enquiries", "sync_uid", arr);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { String em = safe(ex.getMessage());
if (em.contains("409") || em.contains("23505") || em.toLowerCase(Locale.US).contains("duplicate")) {
em = "Duplicate: another active enquiry already has the same Name & Phone.";
}
if (cb != null) cb.onResult(false, em); } });
                }
            }
        }).start();
    }

    public static void logFollowUpAsync(final TeamEnquiry e, final String logDate, final String status,
                                        final String remark, final String nextDate,
                                        final boolean td, final boolean keepHomeMeet, final OpCallback cb) {
        logFollowUpAsync(e, logDate, status, null, null, remark, nextDate, td, keepHomeMeet, cb);
    }

    public static void logFollowUpAsync(final TeamEnquiry e, final String logDate, final String status,
                                        final String subStatus, final String currentActivity,
                                        final String remark, final String nextDate,
                                        final boolean td, final boolean keepHomeMeet, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    long now = System.currentTimeMillis();
                    e.followUpDate = safe(logDate); e.nextFollowUpDate = safe(nextDate);
                    e.status = safe(status);
                    if (subStatus != null) e.subStatus = safe(subStatus);
                    if (currentActivity != null) e.currentActivity = safe(currentActivity);
                    e.remark = safe(remark); e.testDrive = td; e.homeMeet = keepHomeMeet;
                    JSONArray eArr = new JSONArray(); eArr.put(enqJson(e, now, false));
                    httpUpsert("df_enquiries", "sync_uid", eArr);

                    JSONObject lo = new JSONObject();
                    lo.put("sync_uid", UUID.randomUUID().toString()); lo.put("owner_key", e.ownerKey);
                    lo.put("enquiry_uid", e.syncUid); lo.put("log_date", e.followUpDate);
                    lo.put("status", e.status);
                    lo.put("sub_status", safe(e.subStatus));
                    lo.put("current_activity", safe(e.currentActivity));
                    lo.put("remark", e.remark);
                    lo.put("updated_at", now); lo.put("deleted", 0);
                    JSONArray lArr = new JSONArray(); lArr.put(lo);
                    httpUpsert("df_follow_up_logs", "sync_uid", lArr);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void updateCustomerAsync(final TeamCustomer c, final boolean deleted, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("sync_uid", c.syncUid); o.put("owner_key", c.ownerKey); o.put("name", c.name);
                    o.put("phone", c.phone); o.put("city", c.city); o.put("notes", c.notes);
                    o.put("is_favorite", c.favorite ? 1 : 0); o.put("created_at", c.createdAt);
                    o.put("updated_at", System.currentTimeMillis()); o.put("deleted", deleted ? 1 : 0);
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_customers", "sync_uid", arr);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void addAdminEntryAsync(final String email, final String phone, final String note, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("email", normEmail(email)); o.put("phone", safe(phone));
                    o.put("note", safe(note)); o.put("created_at", System.currentTimeMillis());
                    httpPostJson("df_admins", o);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void removeAdminEntryAsync(final long id, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    httpDelete(base() + "/rest/v1/df_admins?id=eq." + id);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void setUserAdminAsync(final TeamUser u, final boolean makeAdmin, final String actorName, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    List<AdminEntry> admins = fetchAdminsRaw();
                    if (makeAdmin) {
                        if (!matchesAllowlist(u.email, u.phone, admins)) {
                            JSONObject ao = new JSONObject();
                            ao.put("email", normEmail(u.email)); ao.put("phone", safe(u.phone));
                            ao.put("note", "Added by " + safe(actorName)); ao.put("created_at", System.currentTimeMillis());
                            httpPostJson("df_admins", ao);
                        }
                        upsertUserRole(u.ownerKey, u.name, u.phone, u.email, "admin", u.updatedAt);
                    } else {
                        for (int i = 0; i < admins.size(); i++) {
                            AdminEntry a = admins.get(i);
                            String ae = normEmail(a.email);
                            String ap = normDigits(a.phone);
                            boolean em = !ae.isEmpty() && ae.equals(normEmail(u.email));
                            boolean pm = !ap.isEmpty() && phoneMatches(u.phone, a.phone);
                            if (!em && !pm) continue;
                            boolean keepEm = !ae.isEmpty() && !em;
                            boolean keepPh = !ap.isEmpty() && !pm;
                            if (keepEm || keepPh) {
                                JSONObject po = new JSONObject();
                                po.put("id", a.id);
                                po.put("email", keepEm ? a.email : "");
                                po.put("phone", keepPh ? a.phone : "");
                                po.put("note", a.note);
                                po.put("created_at", a.createdAt);
                                JSONArray pa = new JSONArray();
                                pa.put(po);
                                httpUpsert("df_admins", "id", pa);
                            } else {
                                httpDelete(base() + "/rest/v1/df_admins?id=eq." + a.id);
                            }
                        }
                        upsertUserRole(u.ownerKey, u.name, u.phone, u.email, "member", u.updatedAt);
                    }
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    private static JSONObject enqJson(TeamEnquiry e, long now, boolean deleted) throws Exception {
        JSONObject o = new JSONObject();
        o.put("sync_uid", e.syncUid); o.put("owner_key", e.ownerKey); o.put("code", e.code);
        o.put("name", e.name); o.put("phone", e.phone); o.put("model", e.model); o.put("city", e.city);
        o.put("source", e.source); o.put("finance", e.finance); o.put("budget", e.budget);
        o.put("follow_up_date", e.followUpDate); o.put("next_follow_up_date", e.nextFollowUpDate);
        o.put("status", e.status); o.put("sub_status", safe(e.subStatus)); o.put("current_activity", safe(e.currentActivity)); o.put("prev_models", safe(e.prevModels)); o.put("remark", e.remark);
        o.put("test_drive", e.testDrive ? 1 : 0); o.put("home_meet", e.homeMeet ? 1 : 0);
        o.put("is_favorite", e.favorite ? 1 : 0);
        o.put("has_exchange", e.hasExchange ? 1 : 0);
        o.put("exchange_model", safe(e.exchangeModel));
        o.put("exchange_year", safe(e.exchangeYear));
        o.put("exchange_km", safe(e.exchangeKm));
        o.put("exchange_value", safe(e.exchangeValue));
        o.put("exchange_ownership", safe(e.exchangeOwnership));
        o.put("exchange_remark", safe(e.exchangeRemark));
        o.put("allotted_by_key", safe(e.allottedByKey));
        o.put("allotted_by_name", safe(e.allottedByName));
        o.put("allotted_at", safe(e.allottedAt));
        o.put("prev_owner_name", safe(e.prevOwnerName)); o.put("created_at", e.createdAt);
        o.put("updated_at", now); o.put("deleted", deleted ? 1 : 0);
        return o;
    }

    private static List<AdminEntry> fetchAdminsRaw() throws Exception {
        JSONArray arr = new JSONArray(httpGet(base() + "/rest/v1/df_admins?select=id,email,phone,note,created_at,is_super_admin&order=id.asc"));
        List<AdminEntry> list = new ArrayList<AdminEntry>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            AdminEntry a = new AdminEntry();
            a.id = r.optLong("id", 0L); a.email = safe(r.optString("email", ""));
            a.phone = safe(r.optString("phone", "")); a.note = safe(r.optString("note", ""));
            a.createdAt = r.optLong("created_at", 0L);
            a.isSuperAdmin = r.optInt("is_super_admin", 0) == 1;
            list.add(a);
        }
        return list;
    }

    private static void upsertUserRole(String ownerKey, String name, String phone, String email, String role, long updatedAt) throws Exception {
        JSONObject o = new JSONObject();
        o.put("owner_key", ownerKey); o.put("name", name); o.put("phone", phone);
        o.put("email", email); o.put("role", role); o.put("updated_at", updatedAt);
        JSONArray arr = new JSONArray(); arr.put(o);
        httpUpsert("df_users", "owner_key", arr);
    }

    private static String base() {
        String u = CloudSync.SUPABASE_URL == null ? "" : CloudSync.SUPABASE_URL.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private static void applyAuth(HttpURLConnection conn) {
        String key = CloudSync.SUPABASE_KEY == null ? "" : CloudSync.SUPABASE_KEY.trim();
        conn.setRequestProperty("apikey", key);
        if (!key.startsWith("sb_publishable_")) conn.setRequestProperty("Authorization", "Bearer " + key);
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("GET"); conn.setConnectTimeout(12000); conn.setReadTimeout(12000); applyAuth(conn);
            int code = conn.getResponseCode();
            String body = readAll(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + body);
            return body;
        } finally { conn.disconnect(); }
    }

    private static void httpPostJson(String table, JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(base() + "/rest/v1/" + table).openConnection();
        try {
            conn.setRequestMethod("POST"); conn.setDoOutput(true); conn.setConnectTimeout(12000); conn.setReadTimeout(12000);
            applyAuth(conn); conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Prefer", "return=minimal");
            OutputStream os = conn.getOutputStream(); os.write(body.toString().getBytes(StandardCharsets.UTF_8)); os.flush(); os.close();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + readAll(conn.getErrorStream()));
        } finally { conn.disconnect(); }
    }

    private static void httpUpsert(String table, String onConflict, JSONArray body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(base() + "/rest/v1/" + table + "?on_conflict=" + enc(onConflict)).openConnection();
        try {
            conn.setRequestMethod("POST"); conn.setDoOutput(true); conn.setConnectTimeout(12000); conn.setReadTimeout(12000);
            applyAuth(conn); conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
            OutputStream os = conn.getOutputStream(); os.write(body.toString().getBytes(StandardCharsets.UTF_8)); os.flush(); os.close();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + readAll(conn.getErrorStream()));
        } finally { conn.disconnect(); }
    }

    private static void httpDelete(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("DELETE"); conn.setConnectTimeout(12000); conn.setReadTimeout(12000); applyAuth(conn);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + readAll(conn.getErrorStream()));
        } finally { conn.disconnect(); }
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close(); return sb.toString();
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(safe(s), "UTF-8"); } catch (Exception e) { return safe(s); }
    }
    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void postMain(Runnable r) { new Handler(Looper.getMainLooper()).post(r); }

    private static boolean matchesSuper(
            String email, String phone, List<AdminEntry> admins) {
        String ne = normEmail(email);
        for (int i = 0; i < admins.size(); i++) {
            AdminEntry a = admins.get(i);
            if (!a.isSuperAdmin) continue;
            if ((!normEmail(a.email).isEmpty() && !ne.isEmpty()
                    && normEmail(a.email).equals(ne))
                    || (!normDigits(a.phone).isEmpty()
                    && phoneMatches(phone, a.phone))) return true;
        }
        return false;
    }

    private static void filterOutSuper(TeamSnapshot snap) {
        java.util.HashSet<String> hidden = new java.util.HashSet<String>();
        for (int i = snap.users.size() - 1; i >= 0; i--) {
            if (snap.users.get(i).isSuperAdmin) {
                hidden.add(snap.users.get(i).ownerKey);
                snap.users.remove(i);
            }
        }
        for (int i = snap.enquiries.size() - 1; i >= 0; i--) {
            if (hidden.contains(snap.enquiries.get(i).ownerKey))
                snap.enquiries.remove(i);
        }
        for (int i = snap.logs.size() - 1; i >= 0; i--) {
            if (hidden.contains(snap.logs.get(i).ownerKey))
                snap.logs.remove(i);
        }
        for (int i = snap.customers.size() - 1; i >= 0; i--) {
            if (hidden.contains(snap.customers.get(i).ownerKey))
                snap.customers.remove(i);
        }
        for (int i = snap.vehicles.size() - 1; i >= 0; i--) {
            if (hidden.contains(snap.vehicles.get(i).ownerKey))
                snap.vehicles.remove(i);
        }
        for (int i = snap.admins.size() - 1; i >= 0; i--) {
            if (snap.admins.get(i).isSuperAdmin) snap.admins.remove(i);
        }
    }

    public static void createEnquiryForMemberAsync(
            final TeamEnquiry e, final String targetKey,
            final String actorKey, final String actorName,
            final OpCallback cb) {
        createEnquiryForMemberAsync(
                e, targetKey, actorKey, actorName, false, cb);
    }

    public static void createEnquiryForMemberAsync(
            final TeamEnquiry e, final String targetKey,
            final String actorKey, final String actorName,
            final boolean viewerIsSuper, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    long now = System.currentTimeMillis();
                    e.syncUid = UUID.randomUUID().toString();
                    e.ownerKey = safe(targetKey);
                    e.allottedByKey = safe(actorKey);
                    e.allottedByName = safe(actorName);
                    e.allottedAt = EnquiryStore.todayIso();
                    e.createdAt = EnquiryStore.todayIso();
                    JSONObject body = new JSONObject();
                    body.put("p_row", enqJson(e, now, false));
                    body.put("p_viewer_is_super", viewerIsSuper);
                    JSONObject res = new JSONObject(
                            httpPostRpc("df_create_enquiry_checked", body));
                    if (res.optBoolean("ok", false)) {
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(true, "");
                        }});
                    } else if (res.optBoolean("duplicate", false)) {
                        String dm = safe(res.optString("message",
                                "Duplicate enquiry already exists."));
                        String cd = safe(res.optString("code", ""));
                        String md = safe(res.optString("model", ""));
                        final String extra = dm
                                + (cd.isEmpty() ? "" : "\n\nEnquiry: " + cd)
                                + (md.isEmpty() ? "" : "\nModel: " + md);
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(false, "DUP|" + extra);
                        }});
                    } else {
                        final String er = safe(
                                res.optString("error", "Create failed"));
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(false, er);
                        }});
                    }
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null)
                            cb.onResult(false, safe(ex.getMessage()));
                    }});
                }
            }
        }).start();
    }

    public static void allotEnquiryAsync(
            final TeamEnquiry oldEnq, final String newKey,
            final String oldOwnerName, final String actorKey,
            final String actorName, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (oldEnq.ownerKey.equals(newKey)) {
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(true, "");
                        }});
                        return;
                    }
                    long now = System.currentTimeMillis();
                    JSONObject body = new JSONObject();
                    body.put("p_old_uid", safe(oldEnq.syncUid));
                    body.put("p_expected_owner", safe(oldEnq.ownerKey));
                    body.put("p_new_uid", UUID.randomUUID().toString());
                    body.put("p_new_owner", safe(newKey));
                    body.put("p_old_owner_name", safe(oldOwnerName));
                    body.put("p_actor_key", safe(actorKey));
                    body.put("p_actor_name", safe(actorName));
                    body.put("p_today", EnquiryStore.todayIso());
                    body.put("p_now", now);
                    JSONObject res = new JSONObject(
                            httpPostRpc("df_allot_enquiry_atomic", body));
                    if (res.optBoolean("ok", false)) {
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(true, "");
                        }});
                    } else {
                        final String er = safe(res.optString("error",
                                "Allot failed. Please refresh."));
                        postMain(new Runnable() { @Override public void run() {
                            if (cb != null) cb.onResult(false, er);
                        }});
                    }
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null)
                            cb.onResult(false, safe(ex.getMessage()));
                    }});
                }
            }
        }).start();
    }

    public static void setUserActiveAsync(
            final TeamUser u, final boolean active, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("owner_key", u.ownerKey); o.put("name", u.name);
                    o.put("phone", u.phone); o.put("email", u.email);
                    o.put("role", u.role);
                    o.put("is_active", active ? 1 : 0);
                    o.put("updated_at", u.updatedAt);
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_users", "owner_key", arr);
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null) cb.onResult(true, "");
                    }});
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null) cb.onResult(false, safe(ex.getMessage()));
                    }});
                }
            }
        }).start();
    }

    public static void transferAllDataAsync(
            final TeamUser fromU, final TeamUser toU,
            final String actorKey, final String actorName,
            final boolean markInactive, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    long now = System.currentTimeMillis();
                    String today = EnquiryStore.todayIso();
                    JSONArray enqs = new JSONArray(httpGet(base()
                            + "/rest/v1/df_enquiries?owner_key=eq."
                            + enc(fromU.ownerKey) + "&deleted=eq.0"));
                    java.util.HashMap<String, String> idMap =
                            new java.util.HashMap<String, String>();
                    JSONArray delE = new JSONArray(), addE = new JSONArray();
                    for (int i = 0; i < enqs.length(); i++) {
                        JSONObject r = enqs.getJSONObject(i);
                        String oldId = r.optString("sync_uid", "");
                        String newId = UUID.randomUUID().toString();
                        if (!oldId.isEmpty()) idMap.put(oldId, newId);
                        JSONObject d0 = new JSONObject(r.toString());
                        d0.put("deleted", 1); d0.put("updated_at", now);
                        delE.put(d0);
                        JSONObject n0 = new JSONObject(r.toString());
                        n0.put("sync_uid", newId);
                        n0.put("owner_key", toU.ownerKey);
                        n0.put("prev_owner_name", fromU.name);
                        n0.put("allotted_by_key", safe(actorKey));
                        n0.put("allotted_by_name", safe(actorName));
                        n0.put("allotted_at", today);
                        n0.put("deleted", 0); n0.put("updated_at", now + 1);
                        addE.put(n0);
                    }
                    upsertBatched("df_enquiries", "sync_uid", delE);
                    upsertBatched("df_enquiries", "sync_uid", addE);

                    JSONArray logs = new JSONArray(httpGet(base()
                            + "/rest/v1/df_follow_up_logs?owner_key=eq."
                            + enc(fromU.ownerKey) + "&deleted=eq.0"));
                    JSONArray delL = new JSONArray(), addL = new JSONArray();
                    for (int i = 0; i < logs.length(); i++) {
                        JSONObject r = logs.getJSONObject(i);
                        String mapped = idMap.get(r.optString("enquiry_uid", ""));
                        if (mapped == null) continue;
                        JSONObject d0 = new JSONObject(r.toString());
                        d0.put("deleted", 1); d0.put("updated_at", now);
                        delL.put(d0);
                        JSONObject n0 = new JSONObject(r.toString());
                        n0.put("sync_uid", UUID.randomUUID().toString());
                        n0.put("owner_key", toU.ownerKey);
                        n0.put("enquiry_uid", mapped);
                        n0.put("deleted", 0); n0.put("updated_at", now + 1);
                        addL.put(n0);
                    }
                    upsertBatched("df_follow_up_logs", "sync_uid", delL);
                    upsertBatched("df_follow_up_logs", "sync_uid", addL);

                    JSONArray custs = new JSONArray(httpGet(base()
                            + "/rest/v1/df_customers?owner_key=eq."
                            + enc(fromU.ownerKey) + "&deleted=eq.0"));
                    JSONArray delC = new JSONArray(), addC = new JSONArray();
                    for (int i = 0; i < custs.length(); i++) {
                        JSONObject r = custs.getJSONObject(i);
                        JSONObject d0 = new JSONObject(r.toString());
                        d0.put("deleted", 1); d0.put("updated_at", now);
                        delC.put(d0);
                        JSONObject n0 = new JSONObject(r.toString());
                        n0.put("sync_uid", UUID.randomUUID().toString());
                        n0.put("owner_key", toU.ownerKey);
                        n0.put("deleted", 0); n0.put("updated_at", now + 1);
                        addC.put(n0);
                    }
                    upsertBatched("df_customers", "sync_uid", delC);
                    upsertBatched("df_customers", "sync_uid", addC);

                    if (markInactive) {
                        JSONObject uo = new JSONObject();
                        uo.put("owner_key", fromU.ownerKey);
                        uo.put("name", fromU.name); uo.put("phone", fromU.phone);
                        uo.put("email", fromU.email); uo.put("role", fromU.role);
                        uo.put("is_active", 0); uo.put("updated_at", fromU.updatedAt);
                        JSONArray ua = new JSONArray(); ua.put(uo);
                        httpUpsert("df_users", "owner_key", ua);
                    }
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null) cb.onResult(true, "");
                    }});
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() {
                        if (cb != null) cb.onResult(false, safe(ex.getMessage()));
                    }});
                }
            }
        }).start();
    }

    private static void upsertBatched(
            String table, String onConflict, JSONArray all) throws Exception {
        if (all == null || all.length() == 0) return;
        JSONArray chunk = new JSONArray();
        for (int i = 0; i < all.length(); i++) {
            chunk.put(all.getJSONObject(i));
            if (chunk.length() >= 40) {
                httpUpsert(table, onConflict, chunk);
                chunk = new JSONArray();
            }
        }
        if (chunk.length() > 0) httpUpsert(table, onConflict, chunk);
    }

    public static void checkActiveAsync(
            final Context ctx, final UserDb db, final ActiveCallback cb) {
        if (ctx == null || db == null || !db.isLoggedIn()) return;
        final Context app = ctx.getApplicationContext();
        final String myKey = UserDb.computeOwnerKey(
                db.getSessionPhone(), db.getSessionEmail());
        new Thread(new Runnable() {
            @Override public void run() {
                boolean active = true;
                try {
                    JSONArray arr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?owner_key=eq." + enc(myKey)
                            + "&select=is_active"));
                    if (arr.length() > 0) {
                        active = arr.getJSONObject(0).optInt("is_active", 1) != 0;
                        AuthCloudHelper.markDeactivatedLocal(app, myKey, !active);
                    }
                } catch (Exception ignored) {
                    return;
                }
                final boolean res = active;
                postMain(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.onResult(res);
                    }
                });
            }
        }).start();
    }

    public static void fetchDirectoryAsync(
            final boolean viewerIsSuper, final DirectoryCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    List<AdminEntry> admins = fetchAdminsRaw();
                    JSONArray uArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?select=owner_key,name,phone,email,role,is_active,avatar_b64&order=name.asc"));
                    final List<TeamUser> out = new ArrayList<TeamUser>();
                    for (int i = 0; i < uArr.length(); i++) {
                        JSONObject r = uArr.getJSONObject(i);
                        TeamUser u = new TeamUser();
                        u.ownerKey = safe(r.optString("owner_key", ""));
                        u.name = safe(r.optString("name", "User"));
                        u.phone = safe(r.optString("phone", ""));
                        u.email = safe(r.optString("email", ""));
                        u.role = safe(r.optString("role", "member"));
                        u.isActive = r.optInt("is_active", 1) != 0;
                        u.avatarB64 = safe(r.optString("avatar_b64", ""));
                        u.isAdmin = matchesAllowlist(u.email, u.phone, admins);
                        u.isSuperAdmin = matchesSuper(u.email, u.phone, admins);
                        if (!viewerIsSuper && (u.isSuperAdmin || !u.isActive))
                            continue;
                        out.add(u);
                    }
                    postMain(new Runnable() {
                        @Override public void run() {
                            if (cb != null) cb.onResult(true, out, "");
                        }
                    });
                } catch (final Exception ex) {
                    postMain(new Runnable() {
                        @Override public void run() {
                            if (cb != null)
                                cb.onResult(false, new ArrayList<TeamUser>(),
                                        safe(ex.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    public static class DupCheckResult {
        public boolean networkOk = false;
        public boolean exists = false;
        public String syncUid = "", code = "", model = "";
        public String ownerKey = "", ownerName = "", allottedByName = "";
        public String message = "", error = "";
    }

    public interface DupCallback { void onResult(DupCheckResult res); }

    public static void checkDuplicateEnquiryAsync(
            final boolean viewerIsSuper, final String name,
            final String phone, final String excludeUid,
            final DupCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                final DupCheckResult out = new DupCheckResult();
                try {
                    JSONObject body = new JSONObject();
                    body.put("p_name", safe(name));
                    body.put("p_phone", safe(phone));
                    body.put("p_exclude_uid", safe(excludeUid));
                    body.put("p_viewer_is_super", viewerIsSuper);
                    JSONObject r = new JSONObject(
                            httpPostRpc("df_check_duplicate_enquiry", body));
                    out.networkOk = true;
                    out.exists = r.optBoolean("exists", false);
                    if (out.exists) {
                        out.syncUid = safe(r.optString("sync_uid", ""));
                        out.code = safe(r.optString("code", ""));
                        out.model = safe(r.optString("model", ""));
                        out.ownerKey = safe(r.optString("owner_key", ""));
                        out.ownerName = safe(r.optString("owner_name", ""));
                        out.allottedByName = safe(
                                r.optString("allotted_by_name", ""));
                        out.message = safe(r.optString("message",
                                "Duplicate enquiry already exists."));
                    }
                } catch (Exception ex) {
                    out.networkOk = false;
                    out.error = safe(ex.getMessage());
                }
                postMain(new Runnable() { @Override public void run() {
                    if (cb != null) cb.onResult(out);
                }});
            }
        }).start();
    }

    public static void createEnquiryCheckedAsync(
            final boolean viewerIsSuper, final JSONObject row,
            final DupCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                final DupCheckResult out = new DupCheckResult();
                try {
                    JSONObject body = new JSONObject();
                    body.put("p_row", row);
                    body.put("p_viewer_is_super", viewerIsSuper);
                    JSONObject r = new JSONObject(
                            httpPostRpc("df_create_enquiry_checked", body));
                    out.networkOk = true;
                    if (r.optBoolean("ok", false)) {
                        out.exists = false;
                    } else if (r.optBoolean("duplicate", false)) {
                        out.exists = true;
                        out.syncUid = safe(r.optString("sync_uid", ""));
                        out.code = safe(r.optString("code", ""));
                        out.model = safe(r.optString("model", ""));
                        out.ownerKey = safe(r.optString("owner_key", ""));
                        out.ownerName = safe(r.optString("owner_name", ""));
                        out.allottedByName = safe(
                                r.optString("allotted_by_name", ""));
                        out.message = safe(r.optString("message",
                                "Duplicate enquiry already exists."));
                    } else {
                        out.error = safe(r.optString("error", "Save failed"));
                    }
                } catch (Exception ex) {
                    out.networkOk = false;
                    out.error = safe(ex.getMessage());
                }
                postMain(new Runnable() { @Override public void run() {
                    if (cb != null) cb.onResult(out);
                }});
            }
        }).start();
    }

    public static void markLocalEnquiryDeleted(UserDb db, String syncUid) {
        if (db == null || safe(syncUid).isEmpty()) return;
        try {
            android.database.sqlite.SQLiteDatabase sql =
                    db.getWritableDatabase();
            android.content.ContentValues cv =
                    new android.content.ContentValues();
            cv.put("deleted", 1);
            cv.put("updated_at", System.currentTimeMillis());
            sql.update("enquiries", cv, "sync_uid = ?",
                    new String[]{safe(syncUid)});
            sql.update("follow_up_logs", cv, "enquiry_uid = ?",
                    new String[]{safe(syncUid)});
        } catch (Exception ignored) {}
    }

    private static String httpPostRpc(
            String fnName, JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(
                base() + "/rest/v1/rpc/" + fnName).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            applyAuth(conn);
            conn.setRequestProperty("Content-Type",
                    "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String resp = readAll(code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream());
            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code + ": " + resp);
            }
            return resp;
        } finally { conn.disconnect(); }
    }
}

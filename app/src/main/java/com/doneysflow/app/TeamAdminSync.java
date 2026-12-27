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

    public static class AdminEntry {
        public long id;
        public String email = "", phone = "", note = "";
        public long createdAt;
    }

    public static class TeamUser {
        public String ownerKey = "", name = "", phone = "", email = "", role = "member";
        public long updatedAt;
        public boolean isAdmin;
    }

    public static class TeamEnquiry {
        public String syncUid = "", ownerKey = "", code = "", name = "", phone = "", model = "";
        public String city = "", source = "Walk-in", finance = "Finance", budget = "";
        public String followUpDate = "", nextFollowUpDate = "", status = "Warm", remark = "", createdAt = "";
        public boolean testDrive = false, homeMeet = false, favorite = false;
        public boolean hasExchange = false;
        public String exchangeModel = "", exchangeYear = "", exchangeKm = "", exchangeValue = "";
        public String exchangeOwnership = "", exchangeRemark = "";
        public long updatedAt;
    }

    public static class TeamCustomer {
        public String syncUid = "", ownerKey = "", name = "", phone = "", city = "", notes = "", createdAt = "";
        public boolean favorite = false;
        public long updatedAt;
    }

    public static class TeamLog {
        public String syncUid = "", enquiryUid = "", logDate = "", status = "", remark = "";
        public long updatedAt;
    }

    public static class TeamSnapshot {
        public List<TeamUser> users = new ArrayList<TeamUser>();
        public List<AdminEntry> admins = new ArrayList<AdminEntry>();
        public List<TeamEnquiry> enquiries = new ArrayList<TeamEnquiry>();
        public List<TeamCustomer> customers = new ArrayList<TeamCustomer>();
    }

    public interface RoleCallback { void onResult(boolean isAdmin); }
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
                    setCachedRole(appCtx, myKey, resolved);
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

    public static void fetchTeamDataAsync(final DataCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final TeamSnapshot snap = new TeamSnapshot();
                    snap.admins = fetchAdminsRaw();
                    JSONArray uArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?select=owner_key,name,phone,email,role,updated_at&order=name.asc"));
                    for (int i = 0; i < uArr.length(); i++) {
                        JSONObject r = uArr.getJSONObject(i);
                        TeamUser u = new TeamUser();
                        u.ownerKey = safe(r.optString("owner_key", ""));
                        u.name = safe(r.optString("name", "User"));
                        u.phone = safe(r.optString("phone", ""));
                        u.email = safe(r.optString("email", ""));
                        u.role = safe(r.optString("role", "member"));
                        u.updatedAt = r.optLong("updated_at", 0L);
                        u.isAdmin = matchesAllowlist(u.email, u.phone, snap.admins);
                        snap.users.add(u);
                    }
                    JSONArray eArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_enquiries?deleted=eq.0&select=sync_uid,owner_key,code,name,phone,model,city,source,finance,budget,follow_up_date,next_follow_up_date,status,remark,test_drive,home_meet,created_at,updated_at,is_favorite,has_exchange,exchange_model,exchange_year,exchange_km,exchange_value,exchange_ownership,exchange_remark&order=updated_at.desc"));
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
                        e.createdAt = safe(r.optString("created_at", "")); e.updatedAt = r.optLong("updated_at", 0L);
                        snap.enquiries.add(e);
                    }
                    JSONArray cArr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_customers?deleted=eq.0&select=sync_uid,owner_key,name,phone,city,notes,created_at,updated_at,is_favorite&order=name.asc"));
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
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = enqJson(e, System.currentTimeMillis(), deleted);
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_enquiries", "sync_uid", arr);
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(true, ""); } });
                } catch (final Exception ex) {
                    postMain(new Runnable() { @Override public void run() { if (cb != null) cb.onResult(false, safe(ex.getMessage())); } });
                }
            }
        }).start();
    }

    public static void logFollowUpAsync(final TeamEnquiry e, final String logDate, final String status,
                                        final String remark, final String nextDate,
                                        final boolean td, final boolean f2f, final OpCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    long now = System.currentTimeMillis();
                    e.followUpDate = safe(logDate); e.nextFollowUpDate = safe(nextDate);
                    e.status = safe(status); e.remark = safe(remark); e.testDrive = td; e.homeMeet = f2f;
                    JSONArray eArr = new JSONArray(); eArr.put(enqJson(e, now, false));
                    httpUpsert("df_enquiries", "sync_uid", eArr);

                    JSONObject lo = new JSONObject();
                    lo.put("sync_uid", UUID.randomUUID().toString()); lo.put("owner_key", e.ownerKey);
                    lo.put("enquiry_uid", e.syncUid); lo.put("log_date", e.followUpDate);
                    lo.put("status", e.status); lo.put("remark", e.remark);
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
        o.put("status", e.status); o.put("remark", e.remark);
        o.put("test_drive", e.testDrive ? 1 : 0); o.put("home_meet", e.homeMeet ? 1 : 0);
        o.put("is_favorite", e.favorite ? 1 : 0);
        o.put("has_exchange", e.hasExchange ? 1 : 0);
        o.put("exchange_model", safe(e.exchangeModel));
        o.put("exchange_year", safe(e.exchangeYear));
        o.put("exchange_km", safe(e.exchangeKm));
        o.put("exchange_value", safe(e.exchangeValue));
        o.put("exchange_ownership", safe(e.exchangeOwnership));
        o.put("exchange_remark", safe(e.exchangeRemark)); o.put("created_at", e.createdAt);
        o.put("updated_at", now); o.put("deleted", deleted ? 1 : 0);
        return o;
    }

    private static List<AdminEntry> fetchAdminsRaw() throws Exception {
        JSONArray arr = new JSONArray(httpGet(base() + "/rest/v1/df_admins?select=id,email,phone,note,created_at&order=id.asc"));
        List<AdminEntry> list = new ArrayList<AdminEntry>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            AdminEntry a = new AdminEntry();
            a.id = r.optLong("id", 0L); a.email = safe(r.optString("email", ""));
            a.phone = safe(r.optString("phone", "")); a.note = safe(r.optString("note", ""));
            a.createdAt = r.optLong("created_at", 0L);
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
}

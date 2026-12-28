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
import java.util.Locale;

public class AuthCloudHelper {
    private static final String PREFS = "doneys_flow_prefs";
    private static final String KEY_DEACT_KEYS = "deactivated_keys_csv";

    public static final String[] COUNTRY_LABELS = {
            "India (+91)", "UAE (+971)", "Saudi Arabia (+966)",
            "Kuwait (+965)", "Oman (+968)", "Qatar (+974)",
            "Bahrain (+973)", "UK (+44)", "USA (+1)",
            "Australia (+61)", "Singapore (+65)", "Malaysia (+60)",
            "Other"
    };
    public static final String[] COUNTRY_CODES = {
            "+91", "+971", "+966", "+965", "+968", "+974",
            "+973", "+44", "+1", "+61", "+65", "+60", ""
    };

    public static class CloudUser {
        public String ownerKey = "", name = "", phone = "", email = "";
        public boolean isActive = true;
    }

    public static class LookupResult {
        public boolean networkOk = false;
        public boolean exactMatch = false;
        public boolean emailTakenOtherPhone = false;
        public CloudUser user = null;
        public String error = "";
    }

    public interface LookupCallback {
        void onResult(LookupResult res);
    }

    public interface SaveCallback {
        void onResult(boolean ok, String err);
    }

    public static String formatPhone(String cc, String rawNumber) {
        String code = safe(cc);
        if (!code.startsWith("+")) code = "+" + code.replaceAll("[^0-9]", "");
        String digits = rawNumber == null ? "" : rawNumber.replaceAll("[^0-9]", "");
        if ("+91".equals(code) && digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        }
        if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return code + " " + digits;
    }

    public static void lookupAccountAsync(
            final String fullPhone, final String email,
            final LookupCallback cb) {
        final String em = safe(email).toLowerCase(Locale.US);
        final String myKey = UserDb.computeOwnerKey(fullPhone, em);
        new Thread(new Runnable() {
            @Override public void run() {
                final LookupResult out = new LookupResult();
                try {
                    JSONArray byEmail = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?email=eq." + enc(em)
                            + "&select=owner_key,name,phone,email,role,is_active,updated_at"));
                    out.networkOk = true;
                    JSONObject matched = null;
                    for (int i = 0; i < byEmail.length(); i++) {
                        JSONObject r = byEmail.getJSONObject(i);
                        String rp = safe(r.optString("phone", ""));
                        String rk = safe(r.optString("owner_key", ""));
                        if (rk.equals(myKey)
                                || TeamAdminSync.phoneMatches(fullPhone, rp)) {
                            matched = r;
                            break;
                        }
                    }
                    if (matched == null) {
                        JSONArray byKey = new JSONArray(httpGet(base()
                                + "/rest/v1/df_users?owner_key=eq." + enc(myKey)
                                + "&select=owner_key,name,phone,email,role,is_active,updated_at"));
                        if (byKey.length() > 0) matched = byKey.getJSONObject(0);
                    }
                    if (matched != null) {
                        CloudUser u = new CloudUser();
                        u.ownerKey = safe(matched.optString("owner_key", myKey));
                        u.name = safe(matched.optString("name", "User"));
                        u.phone = safe(matched.optString("phone", fullPhone));
                        u.email = safe(matched.optString("email", em))
                                .toLowerCase(Locale.US);
                        u.isActive = matched.optInt("is_active", 1) != 0;
                        out.exactMatch = true;
                        out.user = u;
                    } else if (byEmail.length() > 0) {
                        JSONObject r0 = byEmail.getJSONObject(0);
                        CloudUser u = new CloudUser();
                        u.ownerKey = safe(r0.optString("owner_key", ""));
                        u.name = safe(r0.optString("name", ""));
                        u.phone = safe(r0.optString("phone", ""));
                        u.email = em;
                        u.isActive = r0.optInt("is_active", 1) != 0;
                        out.emailTakenOtherPhone = true;
                        out.user = u;
                    }
                } catch (Exception ex) {
                    out.networkOk = false;
                    out.error = safe(ex.getMessage());
                }
                postMain(new Runnable() {
                    @Override public void run() { if (cb != null) cb.onResult(out); }
                });
            }
        }).start();
    }

    public static void createNewUserAsync(
            final String name, final String fullPhone, final String email,
            final SaveCallback cb) {
        final String em = safe(email).toLowerCase(Locale.US);
        final String key = UserDb.computeOwnerKey(fullPhone, em);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("owner_key", key);
                    o.put("name", safe(name));
                    o.put("phone", safe(fullPhone));
                    o.put("email", em);
                    o.put("role", "member");
                    o.put("is_active", 1);
                    o.put("updated_at", System.currentTimeMillis());
                    JSONArray arr = new JSONArray();
                    arr.put(o);
                    httpUpsert("df_users", "owner_key", arr);
                    postMain(new Runnable() {
                        @Override public void run() { if (cb != null) cb.onResult(true, ""); }
                    });
                } catch (final Exception ex) {
                    postMain(new Runnable() {
                        @Override public void run() {
                            if (cb != null) cb.onResult(false, safe(ex.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    public static void markDeactivatedLocal(
            Context ctx, String ownerKey, boolean deactivated) {
        if (ctx == null || safe(ownerKey).isEmpty()) return;
        SharedPreferences sp = ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String cur = sp.getString(KEY_DEACT_KEYS, "");
        String token = "|" + ownerKey + "|";
        boolean has = ("|" + cur + "|").contains(token);
        if (deactivated && !has) {
            sp.edit().putString(KEY_DEACT_KEYS,
                    cur.isEmpty() ? ownerKey : cur + "," + ownerKey).apply();
        } else if (!deactivated && has) {
            String[] parts = cur.split(",");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                String p = safe(parts[i]);
                if (p.isEmpty() || p.equals(ownerKey)) continue;
                if (sb.length() > 0) sb.append(",");
                sb.append(p);
            }
            sp.edit().putString(KEY_DEACT_KEYS, sb.toString()).apply();
        }
    }

    public static boolean isDeactivatedLocal(Context ctx, String ownerKey) {
        if (ctx == null || safe(ownerKey).isEmpty()) return false;
        String cur = ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_DEACT_KEYS, "");
        return ("," + cur + ",").contains("," + ownerKey + ",");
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
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            c.setRequestMethod("GET");
            c.setConnectTimeout(10000); c.setReadTimeout(12000);
            applyAuth(c);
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
            c.setConnectTimeout(10000); c.setReadTimeout(12000);
            applyAuth(c);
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

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return "";
        BufferedReader br = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close(); return sb.toString();
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(safe(s), "UTF-8"); }
        catch (Exception e) { return safe(s); }
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void postMain(Runnable r) {
        new Handler(Looper.getMainLooper()).post(r);
    }
}

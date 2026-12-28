package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class AppConfigHelper {
    private static final String PREFS = "doneys_flow_prefs";
    private static final String K_DEV = "cfg_dev_name";
    private static final String K_COMP = "cfg_company_name";
    private static final String K_WA = "cfg_wa_phone";

    public static final String DEF_DEV = "Doney Joseph";
    public static final String DEF_COMP = "Thornhill";
    public static final String DEF_WA = "+91 7012899276";

    private static WeakReference<LinearLayout> ribbonRef = null;
    private static WeakReference<View> topLineRef = null;
    private static WeakReference<TextView> textRef = null;
    private static WeakReference<TextView> waBadgeRef = null;

    public static String getDev(Context c) {
        return safeOr(sp(c).getString(K_DEV, DEF_DEV), DEF_DEV);
    }

    public static String getComp(Context c) {
        return safeOr(sp(c).getString(K_COMP, DEF_COMP), DEF_COMP);
    }

    public static String getWa(Context c) {
        return safeOr(sp(c).getString(K_WA, DEF_WA), DEF_WA);
    }

    public static LinearLayout buildFooterRibbon(
            final Activity act, final UserDb db) {
        LinearLayout wrap = new LinearLayout(act);
        wrap.setOrientation(LinearLayout.VERTICAL);

        View topLine = new View(act);
        wrap.addView(topLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout bar = new LinearLayout(act);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 6),
                UiKit.dp(act, 10), UiKit.dp(act, 6));

        TextView tv = new TextView(act);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bar.addView(tv, tLp);

        TextView wa = new TextView(act);
        wa.setText("WhatsApp");
        wa.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f);
        wa.setTypeface(Typeface.DEFAULT_BOLD);
        wa.setPadding(UiKit.dp(act, 7), UiKit.dp(act, 2),
                UiKit.dp(act, 7), UiKit.dp(act, 2));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        wLp.leftMargin = UiKit.dp(act, 6);
        bar.addView(wa, wLp);

        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String msg = "Hi " + getDev(act)
                        + ", contacting regarding Doney's Flow app.";
                EnquiryDialogs.openWhatsApp(act, getWa(act), msg);
            }
        });
        wrap.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ribbonRef = new WeakReference<LinearLayout>(wrap);
        topLineRef = new WeakReference<View>(topLine);
        textRef = new WeakReference<TextView>(tv);
        waBadgeRef = new WeakReference<TextView>(wa);
        applyTheme(act, wrap);
        refreshAsync(act, db);
        return wrap;
    }

    public static void applyTheme(Context ctx, View ribbon) {
        if (ctx == null) return;
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        LinearLayout wrap = ribbon instanceof LinearLayout
                ? (LinearLayout) ribbon
                : (ribbonRef != null ? ribbonRef.get() : null);
        if (wrap != null) wrap.setBackgroundColor(p.bg);
        View line = topLineRef != null ? topLineRef.get() : null;
        if (line != null) line.setBackgroundColor(
                Color.argb(120, Color.red(p.border),
                        Color.green(p.border), Color.blue(p.border)));
        TextView tv = textRef != null ? textRef.get() : null;
        if (tv != null) {
            String dev = getDev(ctx);
            String comp = getComp(ctx);
            String s1 = "Developed by " + dev + "  \u2022  ";
            SpannableStringBuilder sb = new SpannableStringBuilder(s1 + comp);
            sb.setSpan(new ForegroundColorSpan(p.muted), 0, s1.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(p.accent), s1.length(),
                    sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), s1.length(),
                    sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(sb);
        }
        TextView wa = waBadgeRef != null ? waBadgeRef.get() : null;
        if (wa != null) {
            wa.setTextColor(EnquiryDialogs.waFg(p));
            wa.setBackground(UiKit.roundedRect(
                    EnquiryDialogs.waBg(p), 0, 0, UiKit.dp(ctx, 999)));
        }
    }

    public static void refreshAsync(final Context ctx, final UserDb db) {
        if (ctx == null) return;
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray arr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_app_config?id=eq.footer"
                            + "&select=id,dev_name,company_name,wa_phone"));
                    if (arr.length() == 0) return;
                    JSONObject r = arr.getJSONObject(0);
                    String d = safeOr(r.optString("dev_name", ""), DEF_DEV);
                    String c = safeOr(r.optString("company_name", ""), DEF_COMP);
                    String w = safeOr(r.optString("wa_phone", ""), DEF_WA);
                    saveLocal(app, d, c, w);
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            applyTheme(app, null);
                        }
                    });
                } catch (Exception ignored) {}
            }
        }).start();
    }

    public static void showEditDialog(
            final Activity act, final UserDb db) {
        if (!TeamAdminSync.isSuperAdmin(act, db)) return;
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);

        final EditText etDev = UiKit.input(act, "Developer Name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etComp = UiKit.input(act, "Company / Brand Name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etWa = UiKit.input(act, "e.g. +91 7012899276",
                InputType.TYPE_CLASS_PHONE);
        etDev.setText(getDev(act));
        etComp.setText(getComp(act));
        etWa.setText(getWa(act));

        addF(act, form, "Developer Name *", etDev);
        addF(act, form, "Company / Brand Name *", etComp);
        addF(act, form, "WhatsApp Business Number *", etWa);

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Edit Footer Ribbon")
                .setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final String dv = etDev.getText().toString().trim();
                        final String cp = etComp.getText().toString().trim();
                        final String wa = etWa.getText().toString().trim();
                        if (dv.isEmpty() || cp.isEmpty() || wa.isEmpty()) {
                            Toast.makeText(act, "Fill all 3 fields",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        saveLocal(act, dv, cp, wa);
                        applyTheme(act, null);
                        saveCloudAsync(dv, cp, wa, act, dlg);
                    }
                });
            }
        });
        dlg.show();
    }

    private static void saveCloudAsync(
            final String dv, final String cp, final String wa,
            final Activity act, final AlertDialog dlg) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false; String err = "";
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", "footer");
                    o.put("dev_name", dv);
                    o.put("company_name", cp);
                    o.put("wa_phone", wa);
                    o.put("updated_at", System.currentTimeMillis());
                    JSONArray arr = new JSONArray(); arr.put(o);
                    httpUpsert("df_app_config", "id", arr);
                    ok = true;
                } catch (Exception ex) { err = safeOr(ex.getMessage(), "Error"); }
                final boolean fOk = ok; final String fErr = err;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(act,
                                fOk ? "Footer updated for all users"
                                    : "Saved locally (cloud: " + fErr + ")",
                                Toast.LENGTH_SHORT).show();
                        if (!act.isFinishing() && !act.isDestroyed()
                                && dlg.isShowing()) dlg.dismiss();
                    }
                });
            }
        }).start();
    }

    private static void addF(Activity a, LinearLayout par, String lbl, View v) {
        LinearLayout.LayoutParams lp = UiKit.fullWidthLp(a, 4);
        lp.topMargin = UiKit.dp(a, 8);
        par.addView(UiKit.label(a, lbl), lp);
        par.addView(v, UiKit.fullWidthLp(a, 0));
    }

    private static void saveLocal(Context c, String d, String co, String w) {
        sp(c).edit().putString(K_DEV, d).putString(K_COMP, co)
                .putString(K_WA, w).apply();
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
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
            c.setConnectTimeout(10000); c.setReadTimeout(10000); applyAuth(c);
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300
                    ? c.getInputStream() : c.getErrorStream();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(); String ln;
            while ((ln = br.readLine()) != null) sb.append(ln);
            br.close();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return sb.toString();
        } finally { c.disconnect(); }
    }

    private static void httpUpsert(
            String tbl, String conf, JSONArray body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base()
                + "/rest/v1/" + tbl + "?on_conflict="
                + URLEncoder.encode(conf, "UTF-8")).openConnection();
        try {
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setConnectTimeout(10000); c.setReadTimeout(12000); applyAuth(c);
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

    private static String safeOr(String s, String def) {
        return (s == null || s.trim().isEmpty()) ? def : s.trim();
    }
}

package com.doneysflow.app;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class AppConfigHelper {
  private static final String PREFS = "doneys_flow_prefs";
  private static final String K_DEV = "cfg_dev_name", K_COMP = "cfg_company_name", K_WA = "cfg_wa_phone";
  private static final String K_FT = "cfg_footer_text", K_FB = "cfg_footer_badge", K_FU = "cfg_website_url";
  private static final String CFG_ID = "footer_web";
  public static final String DEF_DEV = "Doney Joseph", DEF_COMP = "Thornhill", DEF_WA = "+91 7012899276";
  public static final String DEF_TEXT = "\u00A9 2027 Thornhill \u2022 crafted by Doney Joseph";
  public static final String DEF_BADGE = "Explore \u2197";
  public static final String DEF_URL = "https://www.aidvers.com";
  private static WeakReference<LinearLayout> ribbonRef = null;
  private static WeakReference<View> topLineRef = null;
  private static WeakReference<TextView> textRef = null;
  private static WeakReference<TextView> badgeRef = null;

  public static String getDev(Context c) { return safeOr(sp(c).getString(K_DEV, DEF_DEV), DEF_DEV); }
  public static String getComp(Context c) { return safeOr(sp(c).getString(K_COMP, DEF_COMP), DEF_COMP); }
  public static String getWa(Context c) { return safeOr(sp(c).getString(K_WA, DEF_WA), DEF_WA); }
  public static String getFooterText(Context c) { return safeOr(sp(c).getString(K_FT, DEF_TEXT), DEF_TEXT); }
  public static String getBadgeText(Context c) { return safeOr(sp(c).getString(K_FB, DEF_BADGE), DEF_BADGE); }
  public static String getWebsiteUrl(Context c) { return normUrl(sp(c).getString(K_FU, DEF_URL)); }

  public static LinearLayout buildFooterRibbon(final Activity act, final UserDb db) {
    LinearLayout wrap = new LinearLayout(act);
    wrap.setOrientation(LinearLayout.VERTICAL);
    View topLine = new View(act);
    wrap.addView(topLine, new LinearLayout.LayoutParams(-1, 1));
    LinearLayout bar = new LinearLayout(act);
    bar.setOrientation(LinearLayout.HORIZONTAL); bar.setGravity(Gravity.CENTER);
    bar.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 6), UiKit.dp(act, 8), UiKit.dp(act, 6));
    TextView tv = new TextView(act);
    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
    tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END); tv.setGravity(Gravity.CENTER);
    bar.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
    TextView badge = new TextView(act);
    badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f);
    badge.setTypeface(Typeface.DEFAULT_BOLD); badge.setSingleLine(true);
    badge.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 2), UiKit.dp(act, 8), UiKit.dp(act, 2));
    LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
    bLp.leftMargin = UiKit.dp(act, 6); bar.addView(badge, bLp);
    bar.setOnClickListener(new View.OnClickListener() {
      @Override public void onClick(View v) { openWebsite(act, getWebsiteUrl(act)); }
    });
    wrap.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    ribbonRef = new WeakReference<LinearLayout>(wrap); topLineRef = new WeakReference<View>(topLine);
    textRef = new WeakReference<TextView>(tv); badgeRef = new WeakReference<TextView>(badge);
    applyTheme(act, wrap); refreshAsync(act, db); return wrap;
  }

  public static void applyTheme(Context ctx, View ribbon) {
    if (ctx == null) return;
    ThemeEngine.Palette p = ThemeEngine.current(ctx);
    LinearLayout wrap = ribbon instanceof LinearLayout ? (LinearLayout) ribbon : (ribbonRef != null ? ribbonRef.get() : null);
    if (wrap != null) wrap.setBackgroundColor(p.bg);
    View line = topLineRef != null ? topLineRef.get() : null;
    if (line != null) line.setBackgroundColor(Color.argb(120, Color.red(p.border), Color.green(p.border), Color.blue(p.border)));
    TextView tv = textRef != null ? textRef.get() : null;
    if (tv != null) {
      String txt = getFooterText(ctx);
      SpannableStringBuilder sb = new SpannableStringBuilder(txt);
      sb.setSpan(new ForegroundColorSpan(p.muted), 0, txt.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      int idx = txt.indexOf("Thornhill");
      if (idx >= 0) {
        sb.setSpan(new ForegroundColorSpan(p.accent), idx, idx + 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), idx, idx + 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      }
      tv.setText(sb);
    }
    TextView bd = badgeRef != null ? badgeRef.get() : null;
    if (bd != null) {
      bd.setText(getBadgeText(ctx)); bd.setTextColor(p.accent);
      int r = Color.red(p.accent), g = Color.green(p.accent), b = Color.blue(p.accent);
      bd.setBackground(UiKit.roundedRect(Color.argb(p.isLight ? 28 : 42, r, g, b),
          Color.argb(p.isLight ? 90 : 120, r, g, b), UiKit.dp(ctx, 1), UiKit.dp(ctx, 999)));
    }
  }

  public static void openWebsite(Activity act, String rawUrl) {
    if (act == null) return;
    try {
      act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(normUrl(rawUrl))));
    } catch (Exception ex) {
      Toast.makeText(act, "Could not open website", Toast.LENGTH_SHORT).show();
    }
  }

  public static void refreshAsync(final Context ctx, final UserDb db) {
    if (ctx == null) return;
    final Context app = ctx.getApplicationContext();
    new Thread(new Runnable() {
      @Override public void run() {
        try {
          JSONArray arr = new JSONArray(httpGet(base()
              + "/rest/v1/df_app_config?id=eq." + CFG_ID
              + "&select=id,dev_name,company_name,wa_phone"));
          if (arr.length() == 0) return;
          JSONObject r = arr.getJSONObject(0);
          saveLocal(app, safeOr(r.optString("dev_name", ""), DEF_TEXT),
              safeOr(r.optString("company_name", ""), DEF_BADGE),
              normUrl(r.optString("wa_phone", "")));
          new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { applyTheme(app, null); }
          });
        } catch (Exception ignored) {}
      }
    }).start();
  }

  public static void showEditDialog(final Activity act, final UserDb db) {
    if (!TeamAdminSync.isSuperAdmin(act, db)) return;
    final ThemeEngine.Palette p = ThemeEngine.current(act);
    ScrollView sv = new ScrollView(act);
    LinearLayout form = new LinearLayout(act);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 14));
    sv.addView(form);
    final EditText etTxt = UiKit.input(act, "Footer Text", InputType.TYPE_CLASS_TEXT);
    final EditText etBd = UiKit.input(act, "Badge Label", InputType.TYPE_CLASS_TEXT);
    final EditText etUrl = UiKit.input(act, "https://www.aidvers.com",
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    etTxt.setText(getFooterText(act)); etBd.setText(getBadgeText(act)); etUrl.setText(getWebsiteUrl(act));
    addF(act, form, "Footer Text *", etTxt);
    addF(act, form, "Badge Label *", etBd);
    addF(act, form, "Website URL *", etUrl);
    final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
        .setTitle("Edit Footer Ribbon").setView(sv)
        .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
    dlg.setOnShowListener(new DialogInterface.OnShowListener() {
      @Override public void onShow(DialogInterface d) {
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
          @Override public void onClick(View v) {
            String ft = etTxt.getText().toString().trim();
            String bd = etBd.getText().toString().trim();
            String raw = etUrl.getText().toString().trim();
            if (ft.isEmpty() || bd.isEmpty() || raw.isEmpty()) {
              Toast.makeText(act, "Fill all 3 fields", Toast.LENGTH_SHORT).show(); return;
            }
            String ur = normUrl(raw);
            saveLocal(act, ft, bd, ur); applyTheme(act, null); saveCloudAsync(ft, bd, ur, act, dlg);
          }
        });
      }
    });
    dlg.show();
  }

  private static void saveCloudAsync(final String ft, final String bd, final String ur, final Activity act, final AlertDialog dlg) {
    new Thread(new Runnable() {
      @Override public void run() {
        boolean ok = false; String err = "";
        try {
          JSONObject o = new JSONObject();
          o.put("id", CFG_ID); o.put("dev_name", ft); o.put("company_name", bd);
          o.put("wa_phone", ur); o.put("updated_at", System.currentTimeMillis());
          httpUpsert("df_app_config", "id", new JSONArray().put(o)); ok = true;
        } catch (Exception ex) { err = safeOr(ex.getMessage(), "Error"); }
        final boolean fOk = ok; final String fErr = err;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
          @Override public void run() {
            Toast.makeText(act, fOk ? "Footer updated for all users" : "Saved locally (cloud: " + fErr + ")", Toast.LENGTH_SHORT).show();
            if (!act.isFinishing() && !act.isDestroyed() && dlg.isShowing()) dlg.dismiss();
          }
        });
      }
    }).start();
  }

  private static void addF(Activity a, LinearLayout par, String lbl, View v) {
    LinearLayout.LayoutParams lp = UiKit.fullWidthLp(a, 4); lp.topMargin = UiKit.dp(a, 8);
    par.addView(UiKit.label(a, lbl), lp); par.addView(v, UiKit.fullWidthLp(a, 0));
  }
  private static void saveLocal(Context c, String ft, String bd, String ur) {
    sp(c).edit().putString(K_FT, ft).putString(K_FB, bd).putString(K_FU, ur).apply();
  }
  private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
  private static String base() {
    String u = CloudSync.SUPABASE_URL == null ? "" : CloudSync.SUPABASE_URL.trim();
    while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
    return u;
  }
  private static void applyAuth(HttpURLConnection c) {
    String k = CloudSync.SUPABASE_KEY == null ? "" : CloudSync.SUPABASE_KEY.trim();
    c.setRequestProperty("apikey", k);
    if (!k.startsWith("sb_publishable_")) c.setRequestProperty("Authorization", "Bearer " + k);
  }
  private static String httpGet(String urlStr) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
    try {
      c.setRequestMethod("GET"); c.setConnectTimeout(10000); c.setReadTimeout(10000); applyAuth(c);
      int code = c.getResponseCode();
      InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
      BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder(); String ln;
      while ((ln = br.readLine()) != null) sb.append(ln);
      br.close();
      if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
      return sb.toString();
    } finally { c.disconnect(); }
  }
  private static void httpUpsert(String tbl, String conf, JSONArray body) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(base() + "/rest/v1/" + tbl + "?on_conflict=" + URLEncoder.encode(conf, "UTF-8")).openConnection();
    try {
      c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(10000); c.setReadTimeout(12000); applyAuth(c);
      c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
      c.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
      OutputStream os = c.getOutputStream(); os.write(body.toString().getBytes(StandardCharsets.UTF_8)); os.flush(); os.close();
      if (c.getResponseCode() < 200 || c.getResponseCode() >= 300) throw new Exception("HTTP " + c.getResponseCode());
    } finally { c.disconnect(); }
  }
  private static String normUrl(String u) {
    String s = safeOr(u, DEF_URL), lo = s.toLowerCase(Locale.US);
    return (!lo.startsWith("http://") && !lo.startsWith("https://")) ? "https://" + s : s;
  }
  private static String safeOr(String s, String def) { return (s == null || s.trim().isEmpty()) ? def : s.trim(); }
}

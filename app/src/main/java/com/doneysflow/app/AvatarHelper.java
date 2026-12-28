package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AvatarHelper {
    public static final int REQ_PICK_AVATAR = 4406;
    private static final String PREFS = "doneys_flow_prefs";
    private static final String KEY_PFX = "avatar_b64_";
    private static final Map<String, Bitmap> CACHE =
            new HashMap<String, Bitmap>();

    private static UserDb pendingDb = null;
    private static Runnable pendingDone = null;

    public static String getCached(Context ctx, String ownerKey) {
        if (ctx == null || safe(ownerKey).isEmpty()) return "";
        return ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PFX + ownerKey, "");
    }

    public static void saveCached(Context ctx, String ownerKey, String b64) {
        if (ctx == null || safe(ownerKey).isEmpty()) return;
        ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PFX + ownerKey, safe(b64)).apply();
    }

    public static void showOptions(
            final Activity act, final UserDb db, final Runnable onUpdated) {
        String key = db.getOwnerKey();
        boolean hasPhoto = !getCached(act, key).isEmpty();
        ThemeEngine.Palette p = ThemeEngine.current(act);
        String[] items = hasPhoto
                ? new String[]{"Choose / Change Photo", "Remove Photo"}
                : new String[]{"Choose Profile Photo"};
        new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Profile Photo (DP)")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) pickPhoto(act, db, onUpdated);
                        else removePhoto(act, db, onUpdated);
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    public static void pickPhoto(
            Activity act, UserDb db, Runnable onUpdated) {
        pendingDb = db; pendingDone = onUpdated;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            act.startActivityForResult(i, REQ_PICK_AVATAR);
        } catch (Exception ex) {
            try {
                Intent g = new Intent(Intent.ACTION_GET_CONTENT);
                g.setType("image/*");
                act.startActivityForResult(g, REQ_PICK_AVATAR);
            } catch (Exception e2) {
                pendingDb = null; pendingDone = null;
                toast(act, "No gallery picker available");
            }
        }
    }

    public static boolean handleActivityResult(
            final Activity act, int req, int res, Intent data) {
        if (req != REQ_PICK_AVATAR) return false;
        final UserDb db = pendingDb;
        final Runnable done = pendingDone;
        pendingDb = null; pendingDone = null;
        if (res != Activity.RESULT_OK || data == null
                || data.getData() == null || db == null) return true;
        final Uri uri = data.getData();
        toast(act, "Updating photo...");
        new Thread(new Runnable() {
            @Override public void run() {
                String err = ""; boolean ok = false;
                try {
                    String b64 = encodeAvatar(act, uri);
                    String key = db.getOwnerKey();
                    saveCached(act, key, b64);
                    uploadAvatarSync(key, db.getSessionName(),
                            db.getSessionPhone(), db.getSessionEmail(), b64);
                    ok = true;
                } catch (Exception ex) {
                    err = safe(ex.getMessage());
                }
                final boolean fOk = ok; final String fErr = err;
                postMain(new Runnable() {
                    @Override public void run() {
                        toast(act, fOk ? "Profile photo updated"
                                : "Photo error: " + fErr);
                        if (fOk && done != null) done.run();
                    }
                });
            }
        }).start();
        return true;
    }

    private static void removePhoto(
            final Activity act, final UserDb db, final Runnable onUpdated) {
        final String key = db.getOwnerKey();
        saveCached(act, key, "");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    uploadAvatarSync(key, db.getSessionName(),
                            db.getSessionPhone(), db.getSessionEmail(), "");
                } catch (Exception ignored) {}
                postMain(new Runnable() {
                    @Override public void run() {
                        toast(act, "Photo removed");
                        if (onUpdated != null) onUpdated.run();
                    }
                });
            }
        }).start();
    }

    public static void fetchMyAvatarAsync(
            final Context ctx, final UserDb db, final Runnable onChanged) {
        if (ctx == null || db == null || !db.isLoggedIn()) return;
        final Context app = ctx.getApplicationContext();
        final String key = db.getOwnerKey();
        if (safe(key).isEmpty()) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray arr = new JSONArray(httpGet(base()
                            + "/rest/v1/df_users?owner_key=eq." + enc(key)
                            + "&select=avatar_b64"));
                    if (arr.length() == 0) return;
                    String rem = safe(arr.getJSONObject(0)
                            .optString("avatar_b64", ""));
                    String loc = getCached(app, key);
                    if (!rem.equals(loc)) {
                        saveCached(app, key, rem);
                        postMain(new Runnable() {
                            @Override public void run() {
                                if (onChanged != null) onChanged.run();
                            }
                        });
                    }
                } catch (Exception ignored) {}
            }
        }).start();
    }

    private static String encodeAvatar(Context ctx, Uri uri) throws Exception {
        BitmapFactory.Options bo = new BitmapFactory.Options();
        bo.inJustDecodeBounds = true;
        InputStream s1 = ctx.getContentResolver().openInputStream(uri);
        if (s1 == null) throw new Exception("Cannot open image");
        try { BitmapFactory.decodeStream(s1, null, bo); }
        finally { s1.close(); }
        int sample = 1;
        while ((bo.outWidth / sample) > 480 || (bo.outHeight / sample) > 480)
            sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        InputStream s2 = ctx.getContentResolver().openInputStream(uri);
        Bitmap raw;
        try { raw = BitmapFactory.decodeStream(s2, null, opts); }
        finally { if (s2 != null) s2.close(); }
        if (raw == null) throw new Exception("Invalid image");

        int rot = readRotation(ctx, uri);
        if (rot != 0) {
            Matrix m = new Matrix(); m.postRotate(rot);
            Bitmap r = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(),
                    raw.getHeight(), m, true);
            if (r != raw) raw.recycle();
            raw = r;
        }
        int sq = Math.min(raw.getWidth(), raw.getHeight());
        int x = (raw.getWidth() - sq) / 2, y = (raw.getHeight() - sq) / 2;
        Bitmap crop = Bitmap.createBitmap(raw, x, y, sq, sq);
        if (crop != raw) raw.recycle();
        Bitmap scaled = Bitmap.createScaledBitmap(crop, 160, 160, true);
        if (scaled != crop) crop.recycle();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, 72, baos);
        if (baos.size() > 24000) {
            baos.reset();
            scaled.compress(Bitmap.CompressFormat.JPEG, 52, baos);
        }
        scaled.recycle();
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
    }

    private static int readRotation(Context ctx, Uri uri) {
        try {
            InputStream is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) return 0;
            try {
                ExifInterface ex = new ExifInterface(is);
                int o = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
                if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
                if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
            } finally { is.close(); }
        } catch (Exception ignored) {}
        return 0;
    }

    public static View buildMyHomeAvatar(
            final Context ctx, final UserDb db,
            final ThemeEngine.Palette p) {
        String key = db.getOwnerKey();
        final CircleView cv = new CircleView(ctx, p,
                db.getSessionName(), getCached(ctx, key));
        fetchMyAvatarAsync(ctx, db, new Runnable() {
            @Override public void run() {
                cv.setData(db.getSessionName(),
                        getCached(ctx, db.getOwnerKey()));
            }
        });
        return cv;
    }

    public static View buildAvatarView(
            Context ctx, ThemeEngine.Palette p,
            String ownerKey, String name, String b64, int sizeDp) {
        CircleView cv = new CircleView(ctx, p, name, b64);
        int px = UiKit.dp(ctx, sizeDp);
        cv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return cv;
    }

    public static void showDirectoryDialog(
            final Activity act, final UserDb db) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final boolean isSuper = TeamAdminSync.isSuperAdmin(act, db);
        final Dialog dlg = new Dialog(act, p.isLight
                ? android.R.style.Theme_DeviceDefault_Light_NoActionBar
                : android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        UiKit.applySafeInsets(root);

        LinearLayout hdr = new LinearLayout(act);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 14),
                UiKit.dp(act, 14), UiKit.dp(act, 10));
        TextView back = EnquiryViews.outlinedChip(act, p, "\u2190",
                new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        hdr.addView(back);
        TextView title = new TextView(act);
        title.setText("Team Members");
        title.setTextColor(p.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = UiKit.dp(act, 12);
        hdr.addView(title, tLp);
        root.addView(hdr);

        ScrollView sv = new ScrollView(act);
        final LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 6),
                UiKit.dp(act, 14), UiKit.dp(act, 24));
        TextView ld = new TextView(act);
        ld.setText("Loading team profiles...");
        ld.setTextColor(p.subtext);
        list.addView(ld);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
        dlg.show();

        TeamAdminSync.fetchDirectoryAsync(isSuper,
                new TeamAdminSync.DirectoryCallback() {
            @Override public void onResult(
                    boolean ok, List<TeamAdminSync.TeamUser> users, String err) {
                if (!dlg.isShowing() || act.isFinishing() || act.isDestroyed())
                    return;
                list.removeAllViews();
                if (!ok) {
                    TextView tv = new TextView(act);
                    tv.setText("Could not load team: " + err);
                    tv.setTextColor(p.err);
                    list.addView(tv);
                    return;
                }
                for (int i = 0; i < users.size(); i++) {
                    TeamAdminSync.TeamUser u = users.get(i);
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 10),
                            UiKit.dp(act, 12), UiKit.dp(act, 10));
                    row.setBackground(UiKit.roundedRect(p.card,
                            u.isAdmin ? p.accent : p.border,
                            UiKit.dp(act, 1), UiKit.dp(act, 14)));
                    View av = buildAvatarView(act, p, u.ownerKey,
                            u.name, u.avatarB64, 46);
                    LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                            UiKit.dp(act, 46), UiKit.dp(act, 46));
                    aLp.rightMargin = UiKit.dp(act, 12);
                    row.addView(av, aLp);

                    LinearLayout col = new LinearLayout(act);
                    col.setOrientation(LinearLayout.VERTICAL);
                    TextView nm = new TextView(act);
                    nm.setText(u.name); nm.setTextColor(p.text);
                    nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
                    nm.setTypeface(Typeface.DEFAULT_BOLD);
                    col.addView(nm);
                    TextView ph = new TextView(act);
                    ph.setText(u.phone); ph.setTextColor(p.subtext);
                    ph.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    col.addView(ph);
                    row.addView(col, new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView role = new TextView(act);
                    role.setText(u.isAdmin ? "ADMIN" : "MEMBER");
                    role.setTextColor(u.isAdmin ? p.accent : p.subtext);
                    role.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
                    role.setTypeface(Typeface.DEFAULT_BOLD);
                    int rBg = u.isAdmin ? Color.argb(44, Color.red(p.accent),
                            Color.green(p.accent), Color.blue(p.accent))
                            : p.inputBg;
                    role.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 4),
                            UiKit.dp(act, 9), UiKit.dp(act, 4));
                    role.setBackground(UiKit.roundedRect(
                            rBg, 0, 0, UiKit.dp(act, 999)));
                    row.addView(role);
                    list.addView(row, UiKit.fullWidthLp(act, 8));
                }
            }
        });
    }

    public static class CircleView extends View {
        private final ThemeEngine.Palette p;
        private String name = "";
        private String b64 = "";
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);

        public CircleView(Context c, ThemeEngine.Palette p,
                          String name, String b64) {
            super(c);
            this.p = p;
            this.name = safe(name);
            this.b64 = safe(b64);
            ring.setStyle(Paint.Style.STROKE);
            ring.setColor(p.accent);
            ring.setStrokeWidth((1.6f * c.getResources().getDisplayMetrics().density));
            txt.setColor(p.accent);
            txt.setTypeface(Typeface.DEFAULT_BOLD);
            txt.setTextAlign(Paint.Align.CENTER);
        }

        public void setData(String name, String b64) {
            this.name = safe(name);
            this.b64 = safe(b64);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float r = Math.min(w, h) / 2f - (1.2f * getContext().getResources().getDisplayMetrics().density);
            if (r <= 2f) return;
            Bitmap bm = decode(b64);
            if (bm != null) {
                Bitmap sc = Bitmap.createScaledBitmap(bm,
                        Math.max(1, Math.round(r * 2f)),
                        Math.max(1, Math.round(r * 2f)), true);
                BitmapShader sh = new BitmapShader(sc,
                        Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                m.setTranslate(w / 2f - r, h / 2f - r);
                sh.setLocalMatrix(m);
                paint.setShader(sh);
                c.drawCircle(w / 2f, h / 2f, r, paint);
                paint.setShader(null);
            } else {
                paint.setShader(null);
                paint.setColor(Color.argb(p.isLight ? 30 : 48,
                        Color.red(p.accent), Color.green(p.accent),
                        Color.blue(p.accent)));
                c.drawCircle(w / 2f, h / 2f, r, paint);
                txt.setTextSize(r * 0.72f);
                Paint.FontMetrics fm = txt.getFontMetrics();
                float cy = h / 2f - (fm.ascent + fm.descent) / 2f;
                c.drawText(initials(name), w / 2f, cy, txt);
            }
            c.drawCircle(w / 2f, h / 2f, r, ring);
        }
    }

    private static Bitmap decode(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        String ck = b64.length() + ":" + b64.hashCode();
        synchronized (CACHE) {
            if (CACHE.containsKey(ck)) return CACHE.get(ck);
        }
        try {
            byte[] bs = Base64.decode(b64, Base64.DEFAULT);
            Bitmap bm = BitmapFactory.decodeByteArray(bs, 0, bs.length);
            if (bm != null) {
                synchronized (CACHE) {
                    if (CACHE.size() > 60) CACHE.clear();
                    CACHE.put(ck, bm);
                }
            }
            return bm;
        } catch (Exception e) { return null; }
    }

    private static String initials(String n) {
        String s = safe(n);
        if (s.isEmpty()) return "U";
        String[] pts = s.split("\\s+");
        if (pts.length >= 2 && !pts[1].isEmpty())
            return ("" + pts[0].charAt(0) + pts[1].charAt(0))
                    .toUpperCase(Locale.US);
        return s.substring(0, Math.min(2, s.length())).toUpperCase(Locale.US);
    }

    private static void uploadAvatarSync(
            String key, String name, String phone, String email, String b64)
            throws Exception {
        JSONArray ex = new JSONArray(httpGet(base()
                + "/rest/v1/df_users?owner_key=eq." + enc(key)
                + "&select=owner_key,name,phone,email,role,is_active,updated_at"));
        JSONObject o = new JSONObject();
        if (ex.length() > 0) {
            JSONObject r = ex.getJSONObject(0);
            o.put("owner_key", key);
            o.put("name", r.optString("name", name));
            o.put("phone", r.optString("phone", phone));
            o.put("email", r.optString("email", email));
            o.put("role", r.optString("role", "member"));
            o.put("is_active", r.optInt("is_active", 1));
            o.put("updated_at", r.optLong("updated_at", 0L));
        } else {
            o.put("owner_key", key);
            o.put("name", name); o.put("phone", phone);
            o.put("email", email); o.put("role", "member");
            o.put("is_active", 1);
            o.put("updated_at", System.currentTimeMillis());
        }
        o.put("avatar_b64", b64);
        JSONArray arr = new JSONArray(); arr.put(o);
        httpUpsert("df_users", "owner_key", arr);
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
            c.setConnectTimeout(10000); c.setReadTimeout(12000); applyAuth(c);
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
                + "/rest/v1/" + tbl + "?on_conflict=" + enc(conf)).openConnection();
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

    private static String enc(String s) {
        try { return URLEncoder.encode(safe(s), "UTF-8"); }
        catch (Exception e) { return safe(s); }
    }
    private static String safe(String s) { return s == null ? "" : s.trim(); }
    private static void postMain(Runnable r) {
        new Handler(Looper.getMainLooper()).post(r);
    }
    private static void toast(Activity a, String m) {
        Toast.makeText(a, m, Toast.LENGTH_SHORT).show();
    }
}

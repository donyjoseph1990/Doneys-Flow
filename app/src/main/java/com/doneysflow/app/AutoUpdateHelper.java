package com.doneysflow.app;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class AutoUpdateHelper {
  public static final String UPDATE_URL = "https://github.com/donyjoseph1990/Doneys-Flow/releases/download/latest/update.json";
  public static final String EXTRA_UPD = "df_open_upd";
  public static final String ACTION_INST = "com.doneysflow.app.AUTO_UPD_RESULT";
  public static final int JOB_P = 202709, JOB_N = 202710;
  private static final String PREFS = "df_upd_prefs", CH = "df_upd_ch";
  private static final String K_NC = "notif_code", K_RC = "ready_code", K_RN = "ready_name", K_RU = "ready_notes";
  private static final int NID = 9027;
  private static final Handler H = new Handler(Looper.getMainLooper());
  private static final AtomicBoolean BUSY = new AtomicBoolean(false);
  private static long lastChk = 0L;
  private static int skipCode = -1;
  private static boolean visible = false;
  private static ConnectivityManager.NetworkCallback netCb;
  private static WeakReference<Activity> actRef;
  private static WeakReference<AlertDialog> dlgRef;
  private static Runnable netRun;

  static class Info { int code; String name, url, notes; }

  public static void onHostResume(Activity a) {
    if (dead(a)) return;
    visible = true; actRef = new WeakReference<Activity>(a);
    cleanOldIfUpdated(a);
    Intent in = a.getIntent();
    if (in != null && ACTION_INST.equals(in.getAction())) {
      in.setAction(null); handleInstallResult(a, in);
      scheduleJobs(a); regNet(a); return;
    }
    boolean fn = in != null && in.getBooleanExtra(EXTRA_UPD, false);
    if (fn) { in.removeExtra(EXTRA_UPD); skipCode = -1; cancelNotif(a); }
    scheduleJobs(a); regNet(a);
    File rf = readyApk(a);
    if (rf != null) {
      SharedPreferences sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
      if (fn) installApk(a, rf);
      else showReadyDlg(a, sp.getInt(K_RC, 0), sp.getString(K_RN, "latest"), sp.getString(K_RU, ""), rf);
    } else if (isOnline(a)) checkAndDlAsync(a, fn);
  }

  public static void onHostPause(Context c) {
    visible = false;
    if (netRun != null) { H.removeCallbacks(netRun); netRun = null; }
    if (c != null && netCb != null) {
      try {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) cm.unregisterNetworkCallback(netCb);
      } catch (Exception ignored) {}
    }
    netCb = null; actRef = null;
  }

  public static void onHostDestroy() {
    AlertDialog d = dlgRef != null ? dlgRef.get() : null; dlgRef = null;
    if (d != null) try { if (d.isShowing()) d.dismiss(); } catch (Exception ignored) {}
  }

  private static void regNet(Activity a) {
    if (netCb != null) return;
    ConnectivityManager cm = (ConnectivityManager) a.getSystemService(Context.CONNECTIVITY_SERVICE);
    if (cm == null) return;
    netCb = new ConnectivityManager.NetworkCallback() {
      @Override public void onAvailable(Network n) {
        if (netRun != null) H.removeCallbacks(netRun);
        netRun = new Runnable() { @Override public void run() {
          Activity cur = actRef != null ? actRef.get() : null;
          if (visible && !dead(cur)) checkAndDlAsync(cur, false);
        } };
        H.postDelayed(netRun, 1500L);
      }
    };
    try { cm.registerDefaultNetworkCallback(netCb); } catch (Exception e) { netCb = null; }
  }

  public static boolean isOnline(Context c) {
    try {
      ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
      Network n = cm != null ? cm.getActiveNetwork() : null;
      NetworkCapabilities nc = n != null ? cm.getNetworkCapabilities(n) : null;
      return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    } catch (Exception e) { return false; }
  }

  public static void scheduleJobs(Context c) {
    try {
      JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if (js == null) return;
      ComponentName cn = new ComponentName(c, AutoUpdateJobService.class);
      if (js.getPendingJob(JOB_P) == null)
        js.schedule(new JobInfo.Builder(JOB_P, cn)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(15L * 60L * 1000L).build());
      if (!isOnline(c))
        js.schedule(new JobInfo.Builder(JOB_N, cn)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    } catch (Exception ignored) {}
  }

  public static boolean checkBgSync(Context c) {
    if (c == null || visible) return true;
    Context app = c.getApplicationContext();
    if (!isOnline(app)) return false;
    if (!BUSY.compareAndSet(false, true)) return true;
    try {
      cleanOldIfUpdated(app);
      Info inf = fetch(); if (inf == null) return false;
      if (inf.code <= verCode(app) || !inf.url.startsWith("https://")) return true;
      SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
      File f = apkFile(app, inf.code);
      if (sp.getInt(K_RC, -1) != inf.code || !isValidApk(app, f)) {
        if (!downloadApk(app, inf, f)) return false;
        saveReady(sp, inf); deleteOthers(app, inf.code);
      }
      if (sp.getInt(K_NC, -1) != inf.code) {
        sp.edit().putInt(K_NC, inf.code).apply(); postReadyNotif(app, inf.name);
      }
      return true;
    } finally { BUSY.set(false); }
  }

  public static void checkAndDlAsync(Activity a, final boolean force) {
    if (dead(a)) return;
    long now = System.currentTimeMillis();
    if (!force && now - lastChk < 30000L) return;
    if (!BUSY.compareAndSet(false, true)) return;
    lastChk = now;
    final Context app = a.getApplicationContext();
    new Thread(new Runnable() { @Override public void run() {
      try {
        final Info inf = fetch();
        if (inf == null || inf.code <= verCode(app) || !inf.url.startsWith("https://")) return;
        final SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        final File f = apkFile(app, inf.code);
        if (sp.getInt(K_RC, -1) != inf.code || !isValidApk(app, f)) {
          if (force) H.post(new Runnable() { @Override public void run() {
            Toast.makeText(app, "Downloading update " + inf.name + "...", Toast.LENGTH_SHORT).show();
          } });
          if (!downloadApk(app, inf, f)) return;
          saveReady(sp, inf); deleteOthers(app, inf.code);
        }
        H.post(new Runnable() { @Override public void run() {
          Activity cur = actRef != null ? actRef.get() : null;
          if (visible && !dead(cur)) {
            cancelNotif(cur);
            if (force) installApk(cur, f);
            else showReadyDlg(cur, inf.code, inf.name, inf.notes, f);
          } else if (sp.getInt(K_NC, -1) != inf.code) {
            sp.edit().putInt(K_NC, inf.code).apply(); postReadyNotif(app, inf.name);
          }
        } });
      } finally { BUSY.set(false); }
    } }).start();
  }

  private static HttpURLConnection openFollow(String urlStr) throws Exception {
    String cur = urlStr;
    for (int hop = 0; hop < 6; hop++) {
      if (!cur.startsWith("https://")) throw new Exception("non-https");
      HttpURLConnection cn = (HttpURLConnection) new URL(cur).openConnection();
      cn.setInstanceFollowRedirects(false); cn.setUseCaches(false);
      cn.setConnectTimeout(15000); cn.setReadTimeout(30000);
      cn.setRequestProperty("Accept-Encoding", "identity");
      cn.setRequestProperty("User-Agent", "DoneysFlow-Updater");
      int c = cn.getResponseCode();
      if (c == 301 || c == 302 || c == 303 || c == 307 || c == 308) {
        String loc = cn.getHeaderField("Location"); URL base = cn.getURL(); cn.disconnect();
        if (loc == null || loc.trim().isEmpty()) throw new Exception("redirect");
        cur = new URL(base, loc.trim()).toString(); continue;
      }
      return cn;
    }
    throw new Exception("hops");
  }

  private static Info fetch() {
    HttpURLConnection cn = null;
    try {
      cn = openFollow(UPDATE_URL);
      if (cn.getResponseCode() < 200 || cn.getResponseCode() >= 300) return null;
      BufferedReader br = new BufferedReader(new InputStreamReader(cn.getInputStream(), "UTF-8"));
      StringBuilder sb = new StringBuilder(); String l;
      while ((l = br.readLine()) != null) sb.append(l);
      br.close(); JSONObject o = new JSONObject(sb.toString()); Info i = new Info();
      i.code = o.optInt("versionCode", o.optInt("version_code", 0));
      i.name = o.optString("versionName", o.optString("version_name", "v" + i.code));
      i.url = o.optString("apkUrl", o.optString("apk_url", o.optString("url", ""))).trim();
      i.notes = o.optString("notes", o.optString("releaseNotes", "New update ready.")).trim();
      return i;
    } catch (Exception e) { return null; } finally { if (cn != null) cn.disconnect(); }
  }

  private static boolean downloadApk(Context app, Info inf, File dest) {
    File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
    HttpURLConnection cn = null; InputStream in = null; OutputStream out = null;
    try {
      cn = openFollow(inf.url);
      if (cn.getResponseCode() < 200 || cn.getResponseCode() >= 300) return false;
      long exp = Build.VERSION.SDK_INT >= 24 ? cn.getContentLengthLong() : cn.getContentLength();
      in = cn.getInputStream(); out = new FileOutputStream(tmp, false);
      byte[] buf = new byte[16384]; int n;
      while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
      out.flush(); out.close(); out = null; in.close(); in = null;
      if (exp > 0L && tmp.length() != exp) { tmp.delete(); return false; }
      if (!isValidApk(app, tmp)) { tmp.delete(); return false; }
      if (dest.exists()) dest.delete();
      return tmp.renameTo(dest);
    } catch (Exception e) { tmp.delete(); return false; }
    finally {
      try { if (out != null) out.close(); } catch (Exception ignored) {}
      try { if (in != null) in.close(); } catch (Exception ignored) {}
      if (cn != null) cn.disconnect();
    }
  }

  private static boolean isValidApk(Context c, File f) {
    if (f == null || !f.isFile() || f.length() < 50000L) return false;
    try {
      FileInputStream fis = new FileInputStream(f);
      int b0 = fis.read(), b1 = fis.read(); fis.close();
      if (b0 != 0x50 || b1 != 0x4B) return false;
      PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
      return pi != null && c.getPackageName().equals(pi.packageName) && verOf(pi) > verCode(c);
    } catch (Exception e) { return false; }
  }

  private static void showReadyDlg(final Activity a, final int code, String name, String notes, final File apk) {
    if (skipCode == code || dead(a)) return;
    AlertDialog old = dlgRef != null ? dlgRef.get() : null;
    if (old != null && old.isShowing()) return;
    try {
      String msg = "Downloaded & ready to install." + (notes == null || notes.isEmpty() ? "" : "\n\n" + notes);
      AlertDialog d = new AlertDialog.Builder(a)
          .setTitle("Update Ready (" + name + ")").setMessage(msg)
          .setNegativeButton("Later", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int w) { skipCode = code; }
          })
          .setPositiveButton("Install Now", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int w) { installApk(a, apk); }
          }).create();
      dlgRef = new WeakReference<AlertDialog>(d); d.show();
    } catch (Exception ignored) {}
  }

  public static void installApk(final Activity a, final File apk) {
    if (dead(a) || apk == null || !apk.isFile()) return;
    if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
      Toast.makeText(a, "Allow 'Install unknown apps' to update", Toast.LENGTH_LONG).show();
      try {
        a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + a.getPackageName())));
      } catch (Exception ignored) {}
      return;
    }
    final Context app = a.getApplicationContext();
    new Thread(new Runnable() { @Override public void run() { runSession(app, apk); } }).start();
  }

  private static void runSession(final Context app, File apk) {
    PackageInstaller pi = app.getPackageManager().getPackageInstaller();
    PackageInstaller.Session ses = null; int sid = -1;
    try {
      PackageInstaller.SessionParams pr =
          new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
      pr.setSize(apk.length()); sid = pi.createSession(pr); ses = pi.openSession(sid);
      InputStream in = new FileInputStream(apk);
      OutputStream out = ses.openWrite("base.apk", 0, apk.length());
      byte[] buf = new byte[16384]; int n;
      while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
      ses.fsync(out); out.close(); in.close();
      Intent cb = new Intent(app, MainActivity.class).setAction(ACTION_INST);
      cb.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
      int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
      ses.commit(PendingIntent.getActivity(app, 90273, cb, fl).getIntentSender());
      ses.close(); ses = null;
    } catch (Exception e) {
      if (ses != null) try { ses.close(); } catch (Exception ignored) {}
      if (sid != -1) try { pi.abandonSession(sid); } catch (Exception ignored) {}
      H.post(new Runnable() { @Override public void run() {
        Toast.makeText(app, "Install failed to start", Toast.LENGTH_SHORT).show();
      } });
    }
  }

  @SuppressWarnings("deprecation")
  private static void handleInstallResult(Activity a, Intent in) {
    int st = in.getIntExtra(PackageInstaller.EXTRA_STATUS, -99);
    if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
      Intent ci = in.getParcelableExtra(Intent.EXTRA_INTENT);
      if (ci != null) try { a.startActivity(ci); } catch (Exception ignored) {}
    } else if (st == PackageInstaller.STATUS_SUCCESS) {
      clearReady(a); Toast.makeText(a, "App updated!", Toast.LENGTH_SHORT).show();
    } else if (st != -99) {
      skipCode = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(K_RC, -1);
      String m = in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
      Toast.makeText(a, "Update status: " + (m == null ? st : m), Toast.LENGTH_LONG).show();
    }
  }

  private static void postReadyNotif(Context c, String ver) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm == null) return;
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(CH, "App Updates", NotificationManager.IMPORTANCE_HIGH);
      ch.setDescription("Ready-to-install updates"); nm.createNotificationChannel(ch);
    }
    Intent op = new Intent(c, MainActivity.class).putExtra(EXTRA_UPD, true);
    op.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    PendingIntent pi = PendingIntent.getActivity(c, 90271, op, fl);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
    b.setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle("Update Ready (" + ver + ")")
        .setContentText("Downloaded! Tap to install now.")
        .setAutoCancel(true).setContentIntent(pi);
    try { nm.notify(NID, b.build()); } catch (SecurityException ignored) {}
  }

  private static void cancelNotif(Context c) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm != null) nm.cancel(NID);
  }
  private static void cleanOldIfUpdated(Context c) {
    int rc = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(K_RC, -1);
    if (rc > 0 && rc <= verCode(c)) { clearReady(c); cancelNotif(c); }
  }
  private static void clearReady(Context c) {
    deleteOthers(c, -1);
    c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(K_RC).remove(K_RN).remove(K_RU).apply();
  }
  private static void deleteOthers(Context c, int keep) {
    File[] fs = dirOf(c).listFiles(); String kn = "df_upd_" + keep + ".apk";
    if (fs != null) for (File f : fs) if (f.getName().startsWith("df_upd_") && !f.getName().equals(kn)) f.delete();
  }
  private static File readyApk(Context c) {
    int rc = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(K_RC, -1);
    if (rc <= verCode(c)) return null;
    File f = apkFile(c, rc); return isValidApk(c, f) ? f : null;
  }
  private static File apkFile(Context c, int code) { return new File(dirOf(c), "df_upd_" + code + ".apk"); }
  private static File dirOf(Context c) { File d = new File(c.getFilesDir(), "df_updates"); if (!d.exists()) d.mkdirs(); return d; }
  private static void saveReady(SharedPreferences sp, Info i) { sp.edit().putInt(K_RC, i.code).putString(K_RN, i.name).putString(K_RU, i.notes).apply(); }
  private static int verOf(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? (int) p.getLongVersionCode() : p.versionCode; }
  private static int verCode(Context c) { try { return verOf(c.getPackageManager().getPackageInfo(c.getPackageName(), 0)); } catch (Exception e) { return 0; } }
  private static boolean dead(Activity a) { return a == null || a.isFinishing() || a.isDestroyed(); }
}

package com.doneysflow.app;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.net.*;
import android.os.*;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class AutoUpdateHelper {
  public static final String UPDATE_URL = "https://github.com/donyjoseph1990/Doneys-Flow/releases/download/latest/update.json";
  public static final String EXTRA_UPD = "df_open_upd";
  public static final int JOB_P = 202709, JOB_N = 202710;
  private static final String PREFS = "df_upd_prefs", K_NC = "notif_code", CH = "df_upd_ch";
  private static final int NID = 9027;
  private static final Handler H = new Handler(Looper.getMainLooper());
  private static final AtomicBoolean BUSY = new AtomicBoolean(false);
  private static long lastChk = 0L, dlId = -1L;
  private static int skipCode = -1;
  private static boolean visible = false, dlReg = false;
  private static ConnectivityManager.NetworkCallback netCb;
  private static WeakReference<Activity> actRef;
  private static WeakReference<AlertDialog> dlgRef;
  private static Runnable netRun;

  static class Info { int code; String name, url, notes; }

  public static void onHostResume(Activity a) {
    if (dead(a)) return;
    visible = true; actRef = new WeakReference<Activity>(a);
    Intent in = a.getIntent();
    boolean fn = in != null && in.getBooleanExtra(EXTRA_UPD, false);
    if (fn) { in.removeExtra(EXTRA_UPD); skipCode = -1; cancelNotif(a); }
    scheduleJobs(a); regNet(a);
    if (isOnline(a)) checkAsync(a, fn);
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
        netRun = new Runnable() {
          @Override public void run() {
            Activity cur = actRef != null ? actRef.get() : null;
            if (visible && !dead(cur)) checkAsync(cur, false);
          }
        };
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
      Info inf = fetch(); if (inf == null) return false;
      if (inf.code <= verCode(app) || !inf.url.startsWith("https://")) return true;
      SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
      if (sp.getInt(K_NC, -1) == inf.code) return true;
      sp.edit().putInt(K_NC, inf.code).apply();
      postNotif(app, inf); return true;
    } finally { BUSY.set(false); }
  }

  public static void checkAsync(final Activity a, boolean force) {
    if (dead(a)) return;
    long now = System.currentTimeMillis();
    if (!force && now - lastChk < 30000L) return;
    if (!BUSY.compareAndSet(false, true)) return;
    lastChk = now;
    final Context app = a.getApplicationContext();
    new Thread(new Runnable() {
      @Override public void run() {
        try {
          final Info inf = fetch();
          if (inf == null || inf.code <= verCode(app) || !inf.url.startsWith("https://")) return;
          H.post(new Runnable() {
            @Override public void run() {
              Activity cur = actRef != null ? actRef.get() : null;
              if (visible && !dead(cur)) showDlg(cur, inf);
            }
          });
        } finally { BUSY.set(false); }
      }
    }).start();
  }

  private static Info fetch() {
    HttpURLConnection cn = null;
    try {
      cn = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
      cn.setUseCaches(false);
      cn.setRequestProperty("Cache-Control", "no-cache");
      cn.setConnectTimeout(8000); cn.setReadTimeout(8000);
      if (cn.getResponseCode() < 200 || cn.getResponseCode() >= 300) return null;
      BufferedReader br = new BufferedReader(new InputStreamReader(cn.getInputStream(), "UTF-8"));
      StringBuilder sb = new StringBuilder(); String l;
      while ((l = br.readLine()) != null) sb.append(l);
      br.close();
      JSONObject o = new JSONObject(sb.toString());
      Info i = new Info();
      i.code = o.optInt("versionCode", o.optInt("version_code", 0));
      i.name = o.optString("versionName", o.optString("version_name", "v" + i.code));
      i.url = o.optString("apkUrl", o.optString("apk_url", o.optString("url", ""))).trim();
      i.notes = o.optString("notes", o.optString("releaseNotes", "New update ready.")).trim();
      return i;
    } catch (Exception e) { return null; } finally { if (cn != null) cn.disconnect(); }
  }

  private static void showDlg(final Activity a, final Info inf) {
    if (skipCode == inf.code) return;
    AlertDialog old = dlgRef != null ? dlgRef.get() : null;
    if (old != null && old.isShowing()) return;
    try {
      AlertDialog d = new AlertDialog.Builder(a)
          .setTitle("Update Available (" + inf.name + ")")
          .setMessage(inf.notes.isEmpty() ? "Tap Update Now to install." : inf.notes)
          .setNegativeButton("Later", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int w) { skipCode = inf.code; }
          })
          .setPositiveButton("Update Now", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int w) { startDl(a, inf); }
          }).create();
      dlgRef = new WeakReference<AlertDialog>(d);
      d.show();
    } catch (Exception ignored) {}
  }

  private static void cancelNotif(Context c) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm != null) nm.cancel(NID);
  }

  private static void startDl(Activity a, Info inf) {
    Context app = a.getApplicationContext();
    try {
      File dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
      if (dir != null) {
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) if (f.getName().startsWith("df_upd_")) f.delete();
      }
      DownloadManager dm = (DownloadManager) app.getSystemService(Context.DOWNLOAD_SERVICE);
      if (dm == null) return;
      DownloadManager.Request r = new DownloadManager.Request(Uri.parse(inf.url))
          .setTitle("Doney's Flow " + inf.name).setDescription("Downloading update...")
          .setMimeType("application/vnd.android.package-archive")
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
          .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, "df_upd_" + inf.code + ".apk");
      regDl(app);
      dlId = dm.enqueue(r);
      Toast.makeText(app, "Downloading update " + inf.name + "...", Toast.LENGTH_LONG).show();
    } catch (Exception e) { Toast.makeText(app, "Download failed", Toast.LENGTH_SHORT).show(); }
  }

  private static void openInstall(Context c, Uri u) {
    Intent ins = new Intent(Intent.ACTION_VIEW);
    ins.setDataAndType(u, "application/vnd.android.package-archive");
    ins.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try { c.startActivity(ins); } catch (Exception e) { postInstallNotif(c, ins); }
    if (!visible) postInstallNotif(c, ins);
  }

  private static void regDl(Context app) {
    if (dlReg) return;
    BroadcastReceiver rx = new BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent i) {
        long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
        if (id != dlId || id <= 0L) return;
        dlId = -1L;
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null || !isDlOk(dm, id)) {
          Toast.makeText(c, "Update download failed", Toast.LENGTH_SHORT).show(); return;
        }
        Uri u = dm.getUriForDownloadedFile(id);
        if (u != null) openInstall(c, u);
      }
    };
    IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
    if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
    else app.registerReceiver(rx, f);
    dlReg = true;
  }

  private static boolean isDlOk(DownloadManager dm, long id) {
    Cursor cur = dm.query(new DownloadManager.Query().setFilterById(id));
    if (cur == null) return false;
    try {
      int st = cur.getColumnIndex(DownloadManager.COLUMN_STATUS);
      return cur.moveToFirst() && st >= 0 && cur.getInt(st) == DownloadManager.STATUS_SUCCESSFUL;
    } finally { cur.close(); }
  }

  private static void postNotif(Context c, Info inf) {
    Intent open = new Intent(c, MainActivity.class);
    open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    open.putExtra(EXTRA_UPD, true);
    int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    sendNotif(c, "Update Available (" + inf.name + ")", "Tap to download & install now.", PendingIntent.getActivity(c, 90271, open, fl));
  }

  private static void postInstallNotif(Context c, Intent ins) {
    int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    sendNotif(c, "Update Ready to Install", "Tap to finish installing Doney's Flow.", PendingIntent.getActivity(c, 90272, ins, fl));
  }

  private static void sendNotif(Context c, String title, String msg, PendingIntent pi) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm == null) return;
    NotificationChannel ch = new NotificationChannel(CH, "App Updates", NotificationManager.IMPORTANCE_HIGH);
    ch.setDescription("Automatic update alerts"); nm.createNotificationChannel(ch);
    Notification.Builder b = new Notification.Builder(c, CH)
        .setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle(title).setContentText(msg).setAutoCancel(true).setContentIntent(pi);
    try { nm.notify(NID, b.build()); } catch (SecurityException ignored) {}
  }

  private static int verCode(Context c) {
    try {
      PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
      return Build.VERSION.SDK_INT >= 28 ? (int) p.getLongVersionCode() : p.versionCode;
    } catch (Exception e) { return 0; }
  }

  private static boolean dead(Activity a) { return a == null || a.isFinishing() || a.isDestroyed(); }
}

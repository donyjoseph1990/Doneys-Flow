package com.doneysflow.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateManager {
    public static final String ACTION_INSTALL_RESULT = "com.doneysflow.app.ACTION_INSTALL_RESULT";
    private static final String UPDATE_JSON_URL =
            "https://github.com/donyjoseph1990/Doneys-Flow/releases/download/latest/update.json";

    public static class UpdateInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String notes;

        public UpdateInfo(int vc, String vn, String url, String notes) {
            this.versionCode = vc;
            this.versionName = vn;
            this.apkUrl = url;
            this.notes = notes;
        }
    }

    public interface CheckCallback {
        void onResult(boolean hasUpdate, UpdateInfo info, String message);
    }

    public interface DownloadCallback {
        void onProgress(int percent);
        void onFinished(boolean ok, String message);
    }

    @SuppressWarnings("deprecation")
    public static int getCurrentVersionCode(Activity act) {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                return (int) pi.getLongVersionCode();
            }
            return pi.versionCode;
        } catch (Exception e) {
            return 1;
        }
    }

    public static String getCurrentVersionName(Activity act) {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    public static void checkForUpdate(final Activity act, final CheckCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        final int localCode = getCurrentVersionCode(act);
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    conn = openFollowingRedirects(UPDATE_JSON_URL + "?t=" + System.currentTimeMillis());
                    int code = conn.getResponseCode();
                    if (code == 404) {
                        postCheck(main, cb, false, null,
                                "No public release found (HTTP 404). Make Doneys-Flow repo Public on GitHub for auto-updates.");
                        return;
                    }
                    if (code != 200) {
                        postCheck(main, cb, false, null, "Update server returned HTTP " + code);
                        return;
                    }
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();

                    JSONObject obj = new JSONObject(sb.toString());
                    int remoteCode = obj.optInt("versionCode", 0);
                    String remoteName = obj.optString("versionName", "1.0");
                    String apkUrl = obj.optString("apkUrl", "");
                    String notes = obj.optString("notes", "");
                    UpdateInfo info = new UpdateInfo(remoteCode, remoteName, apkUrl, notes);

                    if (remoteCode > localCode && !apkUrl.isEmpty()) {
                        postCheck(main, cb, true, info,
                                "Update available: v" + remoteName + " (Build " + remoteCode + ")");
                    } else {
                        postCheck(main, cb, false, info,
                                "You are on the latest version (v" + getCurrentVersionName(act) + " • Build " + localCode + ").");
                    }
                } catch (Exception e) {
                    postCheck(main, cb, false, null, "Could not check updates: " + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    public static void downloadAndInstall(final Activity act, final String apkUrl, final DownloadCallback cb) {
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + act.getPackageName()));
            act.startActivity(permIntent);
            cb.onFinished(false, "Enable 'Allow from this source' in Settings, then tap Download & Install again.");
            return;
        }

        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                PackageInstaller.Session session = null;
                try {
                    conn = openFollowingRedirects(apkUrl);
                    int code = conn.getResponseCode();
                    if (code != 200) {
                        postDone(main, cb, false, "APK download failed (HTTP " + code + ")");
                        return;
                    }
                    long total = conn.getContentLengthLong();
                    PackageInstaller pi = act.getPackageManager().getPackageInstaller();
                    PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                            PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                    int sessionId = pi.createSession(params);
                    session = pi.openSession(sessionId);

                    InputStream in = conn.getInputStream();
                    OutputStream out = session.openWrite("doneys_flow_update.apk", 0, total > 0 ? total : -1);
                    byte[] buf = new byte[16384];
                    long copied = 0;
                    int lastPct = -1;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        copied += n;
                        if (total > 0) {
                            final int pct = (int) Math.min(100, (copied * 100L) / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        cb.onProgress(pct);
                                    }
                                });
                            }
                        }
                    }
                    session.fsync(out);
                    out.close();
                    in.close();

                    Intent intent = new Intent(act, MainActivity.class);
                    intent.setAction(ACTION_INSTALL_RESULT);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 31) {
                        flags |= PendingIntent.FLAG_MUTABLE;
                    }
                    PendingIntent pending = PendingIntent.getActivity(act, 2001, intent, flags);
                    session.commit(pending.getIntentSender());
                    session.close();
                    session = null;
                    postDone(main, cb, true, "Opening installer...");
                } catch (Exception e) {
                    if (session != null) {
                        try { session.abandon(); } catch (Exception ignored) {}
                    }
                    postDone(main, cb, false, "Install error: " + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    private static HttpURLConnection openFollowingRedirects(String urlStr) throws Exception {
        String current = urlStr;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "DoneysFlow-Android");
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) {
                    throw new Exception("Empty redirect location");
                }
                current = new URL(new URL(current), loc).toString();
            } else {
                return conn;
            }
        }
        throw new Exception("Too many redirects");
    }

    private static void postCheck(Handler h, final CheckCallback cb, final boolean has,
                                  final UpdateInfo info, final String msg) {
        h.post(new Runnable() {
            @Override
            public void run() {
                cb.onResult(has, info, msg);
            }
        });
    }

    private static void postDone(Handler h, final DownloadCallback cb, final boolean ok, final String msg) {
        h.post(new Runnable() {
            @Override
            public void run() {
                cb.onFinished(ok, msg);
            }
        });
    }
}

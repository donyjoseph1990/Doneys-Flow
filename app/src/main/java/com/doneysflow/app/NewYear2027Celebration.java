package com.doneysflow.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;

public class NewYear2027Celebration {
  private static final String PREFS = "df_ny2027_prefs";
  private static final String K_FW = "fw_done", K_SKIP = "cd_skip", K_PERM = "p_ask";
  public static final String EXTRA_NOTIFY = "ny2027_notify";
  public static final int NOTIFY_ID = 2027;
  private static final Handler H = new Handler(Looper.getMainLooper());
  private static Runnable chkRun, tickRun, endRun;
  private static WeakReference<FrameLayout> ovRef;
  private static boolean visible, cdOn, fwOn, cdReal;
  private static long lastSec = -1L;

  public static boolean isVisible() { return visible; }

  public static long[] bounds() {
    Calendar c = Calendar.getInstance();
    c.set(2026, Calendar.DECEMBER, 31, 23, 59, 0);
    c.set(Calendar.MILLISECOND, 0);
    long s = c.getTimeInMillis();
    c.set(2027, Calendar.JANUARY, 1, 0, 0, 0);
    long m = c.getTimeInMillis();
    c.set(2027, Calendar.JANUARY, 2, 0, 0, 0);
    return new long[]{s, m, c.getTimeInMillis()};
  }

  public static void onHostResume(final Activity a, final String name) {
    if (dead(a) || rootOf(a) == null) return;
    visible = true;
    SharedPreferences sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    Intent in = a.getIntent();
    if (in != null && in.getBooleanExtra(EXTRA_NOTIFY, false)) {
      in.removeExtra(EXTRA_NOTIFY);
      sp.edit().putBoolean(K_SKIP, false).putBoolean(K_FW, false).apply();
    }
    long[] w = bounds();
    long now = System.currentTimeMillis();
    setAlarm(a, w[0], w[2], now);
    if (now >= w[0]) cancelNotif(a);
    if (now >= w[2]) return;
    if (now < w[1]) askPermOnce(a, sp);
    cancelAll();
    later(a, name, 150L);
  }

  public static void onHostPause() {
    visible = false; cancelAll(); cdOn = fwOn = cdReal = false; dropOv();
  }
  public static void onHostDestroy() { onHostPause(); }

  public static boolean dismissIfShowing(Activity a, String name) {
    if (ovRef == null || ovRef.get() == null) return false;
    boolean realCd = cdOn && cdReal;
    if (realCd && a != null)
      a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_SKIP, true).apply();
    fadeOut();
    if (realCd && !dead(a)) {
      long rem = bounds()[1] - System.currentTimeMillis();
      if (rem > 0L) later(a, name, rem + 50L);
    }
    return true;
  }

  private static void eval(Activity a, String name) {
    if (!visible || dead(a)) return;
    FrameLayout root = rootOf(a);
    if (root == null) return;
    SharedPreferences sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    long[] w = bounds();
    long now = System.currentTimeMillis();
    if (now >= w[2]) return;
    if (now >= w[0] && now < w[1]) {
      cancelNotif(a);
      if (!sp.getBoolean(K_SKIP, false)) {
        if (!cdOn && !fwOn) showCd(a, root, name, w[1], 60000L);
      } else {
        later(a, name, Math.max(50L, w[1] - now + 50L));
      }
    } else if (now >= w[1]) {
      cancelNotif(a);
      if (!fwOn && !sp.getBoolean(K_FW, false)) showFw(a, root, name);
    } else {
      long d = w[0] - now;
      later(a, name, d <= 65000L ? Math.max(50L, d + 50L) : Math.min(d - 60000L, 60000L));
    }
  }

  private static void later(final Activity a, final String name, long ms) {
    if (chkRun != null) H.removeCallbacks(chkRun);
    chkRun = new Runnable() { @Override public void run() { eval(a, name); } };
    H.postDelayed(chkRun, Math.max(50L, ms));
  }

  private static void showCd(final Activity a, final FrameLayout root,
      final String name, final long target, final long total) {
    if (dead(a)) return;
    cancelAll(); dropOv();
    cdOn = true; fwOn = false; cdReal = true; lastSec = -1L;
    FrameLayout ov = new FrameLayout(a);
    ov.setBackgroundColor(Color.parseColor("#F5050814"));
    ov.setFitsSystemWindows(true); ov.setClickable(true); ov.setAlpha(0f);
    final RingView ring = new RingView(a);
    ov.addView(ring, full());
    LinearLayout box = col(a);
    ov.addView(box, wrapCenter());
    box.addView(txt(a, "FINAL COUNTDOWN", "#FFD54F", 12f, true, 0.3f));
    box.addView(txt(a, "WELCOME 2027", "#E2E8F0", 15f, false, 0.16f), top(a, 4));
    final TextView num = txt(a, "", "#FFFFFF", 86f, true, 0f);
    box.addView(num, top(a, 10));
    box.addView(txt(a, "SECONDS", "#94A3B8", 11f, false, 0.26f));
    String nm = (name == null || name.trim().isEmpty()) ? "Team" : name.trim();
    box.addView(txt(a, "Get ready, " + nm + "!", "#38BDF8", 14.5f, true, 0f), top(a, 16));
    TextView hide = txt(a, "Hide", "#CBD5E1", 12.5f, false, 0f);
    hide.setPadding(dp(a, 22), dp(a, 9), dp(a, 22), dp(a, 9));
    hide.setBackground(pill(0x22FFFFFF, 0x44FFFFFF, dp(a, 1)));
    hide.setOnClickListener(new View.OnClickListener() {
      @Override public void onClick(View v) { dismissIfShowing(a, name); }
    });
    FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    hlp.bottomMargin = dp(a, 36);
    ov.addView(hide, hlp);
    ovRef = new WeakReference<FrameLayout>(ov);
    root.addView(ov, full());
    ov.animate().alpha(1f).setDuration(260L).start();
    startTick(a, root, name, target, total, ring, num);
  }

  private static void startTick(final Activity a, final FrameLayout root,
      final String name, final long target, final long total,
      final RingView ring, final TextView num) {
    tickRun = new Runnable() {
      @Override public void run() {
        if (!cdOn || dead(a)) return;
        long rem = target - System.currentTimeMillis();
        if (rem <= 0L) { ring.set(0f, true); showFw(a, root, name); return; }
        long sec = (rem + 999L) / 1000L; boolean u = sec <= 10L;
        ring.set(Math.max(0f, Math.min(1f, (float) rem / total)), u);
        if (sec != lastSec) {
          lastSec = sec; num.setText(String.valueOf(sec));
          num.setTextColor(Color.parseColor(u ? "#FFD54F" : "#FFFFFF"));
          num.setScaleX(1.15f); num.setScaleY(1.15f);
          num.animate().scaleX(1f).scaleY(1f).setDuration(250L)
              .setInterpolator(new DecelerateInterpolator()).start();
          if (u) num.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        H.postDelayed(this, 60L);
      }
    };
    H.post(tickRun);
  }

  private static void showFw(Activity a, FrameLayout root, String name) {
    if (dead(a)) return;
    cancelAll(); dropOv(); cdOn = false; fwOn = true; cdReal = false;
    a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_FW, true).apply();
    FrameLayout ov = new FrameLayout(a);
    ov.setBackgroundColor(Color.parseColor("#F0040712"));
    ov.setFitsSystemWindows(true); ov.setClickable(true);
    final FwView fw = new FwView(a);
    fw.setOnTouchListener(new View.OnTouchListener() {
      @Override public boolean onTouch(View v, MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) fw.burst(e.getX(), e.getY());
        return false;
      }
    });
    ov.addView(fw, full());
    LinearLayout box = col(a);
    box.setAlpha(0f); box.setScaleX(0.84f); box.setScaleY(0.84f);
    box.addView(txt(a, "HAPPY NEW YEAR", "#FFD54F", 13.5f, true, 0.3f));
    TextView yr = txt(a, "2027", "#FFFFFF", 66f, true, 0f);
    yr.setShadowLayer(26f, 0f, 0f, Color.parseColor("#CCFBBF24"));
    box.addView(yr);
    String nm = (name == null || name.trim().isEmpty()) ? "Team Doneys Flow" : name.trim();
    box.addView(txt(a, nm, "#38BDF8", 20f, true, 0f), top(a, 4));
    box.addView(txt(a, "Big bookings & smooth deliveries!", "#E2E8F0", 13.5f, false, 0f), top(a, 10));
    box.addView(txt(a, "Tap anywhere for more fireworks", "#94A3B8", 11f, false, 0f), top(a, 14));
    ov.addView(box, wrapCenter());
    TextView go = txt(a, "Let's Go 2027", "#1F1605", 14f, true, 0f);
    go.setPadding(dp(a, 28), dp(a, 12), dp(a, 28), dp(a, 12));
    go.setBackground(pill(0xFFFFD54F, 0, 0));
    go.setOnClickListener(new View.OnClickListener() {
      @Override public void onClick(View v) { fadeOut(); }
    });
    FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    glp.bottomMargin = dp(a, 40);
    ov.addView(go, glp);
    ovRef = new WeakReference<FrameLayout>(ov);
    root.addView(ov, full());
    box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650L)
        .setInterpolator(new DecelerateInterpolator(2f)).start();
    endRun = new Runnable() { @Override public void run() { fadeOut(); } };
    H.postDelayed(endRun, 12000L);
  }

  private static void fadeOut() {
    cancelAll(); cdOn = fwOn = cdReal = false;
    final FrameLayout t = ovRef != null ? ovRef.get() : null; ovRef = null;
    if (t == null) return;
    t.animate().cancel();
    t.animate().alpha(0f).setDuration(300L).withEndAction(new Runnable() {
      @Override public void run() {
        if (t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
      }
    }).start();
  }
  private static void dropOv() {
    FrameLayout t = ovRef != null ? ovRef.get() : null; ovRef = null;
    if (t == null) return;
    t.animate().cancel();
    if (t.getParent() instanceof ViewGroup) ((ViewGroup) t.getParent()).removeView(t);
  }
  private static void cancelAll() {
    if (chkRun != null) { H.removeCallbacks(chkRun); chkRun = null; }
    if (tickRun != null) { H.removeCallbacks(tickRun); tickRun = null; }
    if (endRun != null) { H.removeCallbacks(endRun); endRun = null; }
  }
  private static void setAlarm(Activity a, long t, long end, long now) {
    AlarmManager am = (AlarmManager) a.getSystemService(Context.ALARM_SERVICE);
    if (am == null) return;
    int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    PendingIntent pi = PendingIntent.getBroadcast(a, 202701, new Intent(a, NewYear2027Receiver.class), fl);
    if (now >= t || now >= end) { am.cancel(pi); return; }
    try {
      boolean ex = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
      if (ex && Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
      else if (ex) am.setExact(AlarmManager.RTC_WAKEUP, t, pi);
      else if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
      else am.set(AlarmManager.RTC_WAKEUP, t, pi);
    } catch (Exception ignored) {}
  }
  private static void cancelNotif(Activity a) {
    NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm != null) nm.cancel(NOTIFY_ID);
  }
  private static void askPermOnce(Activity a, SharedPreferences sp) {
    if (Build.VERSION.SDK_INT < 33 || sp.getBoolean(K_PERM, false)) return;
    if (a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED) return;
    sp.edit().putBoolean(K_PERM, true).apply();
    try { a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2027); } catch (Exception ignored) {}
  }
  private static boolean dead(Activity a) {
    return a == null || a.isFinishing() || (Build.VERSION.SDK_INT >= 17 && a.isDestroyed());
  }
  private static FrameLayout rootOf(Activity a) {
    View v = a.findViewById(android.R.id.content);
    return (v instanceof FrameLayout) ? (FrameLayout) v : null;
  }
  private static int dp(Context c, float v) {
    return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
  }
  private static GradientDrawable pill(int fill, int stroke, int sw) {
    GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(999f);
    if (sw > 0 && stroke != 0) g.setStroke(sw, stroke); return g;
  }
  private static FrameLayout.LayoutParams full() { return new FrameLayout.LayoutParams(-1, -1); }
  private static FrameLayout.LayoutParams wrapCenter() { return new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER); }
  private static LinearLayout col(Context c) {
    LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL);
    l.setGravity(Gravity.CENTER); int p = dp(c, 24); l.setPadding(p, p, p, p); return l;
  }
  private static LinearLayout.LayoutParams top(Context c, int d) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(c, d); return lp;
  }
  private static TextView txt(Context c, String s, String hex, float sp, boolean bold, float ls) {
    TextView t = new TextView(c); t.setText(s); t.setTextColor(Color.parseColor(hex));
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); t.setGravity(Gravity.CENTER);
    if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    if (ls > 0f) t.setLetterSpacing(ls); return t;
  }
  private static class RingView extends View {
    private final Paint tr = new Paint(Paint.ANTI_ALIAS_FLAG), gl = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ac = new Paint(Paint.ANTI_ALIAS_FLAG), st = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ov = new RectF();
    private final float[] sx = new float[36], sy = new float[36], sr = new float[36];
    private float p = 1f; private boolean u = false;
    RingView(Context c) {
      super(c); float d = c.getResources().getDisplayMetrics().density;
      tr.setStyle(Paint.Style.STROKE); tr.setStrokeWidth(7f * d); tr.setColor(0x26FFFFFF);
      gl.setStyle(Paint.Style.STROKE); gl.setStrokeCap(Paint.Cap.ROUND); gl.setStrokeWidth(16f * d);
      ac.setStyle(Paint.Style.STROKE); ac.setStrokeCap(Paint.Cap.ROUND); ac.setStrokeWidth(7f * d);
      Random r = new Random(2027L);
      for (int i = 0; i < sx.length; i++) {
        sx[i] = r.nextFloat(); sy[i] = r.nextFloat(); sr[i] = (0.8f + r.nextFloat() * 1.5f) * d;
      }
    }
    void set(float prog, boolean urgent) { p = prog; u = urgent; invalidate(); }
    @Override protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
      st.setColor(0x66FFF8E1);
      for (int i = 0; i < sx.length; i++) c.drawCircle(sx[i] * w, sy[i] * h, sr[i], st);
      float cx = w * 0.5f, cy = h * 0.5f, rad = Math.min(w, h) * 0.34f;
      ov.set(cx - rad, cy - rad, cx + rad, cy + rad); c.drawCircle(cx, cy, rad, tr);
      gl.setColor(u ? 0x55FB7185 : 0x4438BDF8); ac.setColor(u ? 0xFFFFD54F : 0xFF38BDF8);
      c.drawArc(ov, -90f, p * 360f, false, gl); c.drawArc(ov, -90f, p * 360f, false, ac);
    }
  }
  private static class P { float x, y, vx, vy, t, m, z; int c; }
  private static class FwView extends View {
    private static final int[] COL = {0xFFFFD54F, 0xFFFFF3C4, 0xFF38BDF8, 0xFFFB7185, 0xFF34D399, 0xFFC084FC};
    private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<P> rk = new ArrayList<P>(), sp = new ArrayList<P>();
    private final Random rn = new Random();
    private final float d; private boolean run; private long last, next; private int intro = 3;
    FwView(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }
    @Override protected void onAttachedToWindow() {
      super.onAttachedToWindow(); run = true; last = SystemClock.uptimeMillis(); next = last + 40L; intro = 3;
      postInvalidateOnAnimation();
    }
    @Override protected void onDetachedFromWindow() { run = false; rk.clear(); sp.clear(); super.onDetachedFromWindow(); }
    void burst(float x, float y) { boom(x, y, COL[rn.nextInt(COL.length)], 38); }
    private void boom(float x, float y, int col, int n) {
      if (sp.size() > 380) return;
      for (int i = 0; i < n; i++) {
        P s = new P(); double a = (Math.PI * 2.0 * i / n) + (rn.nextDouble() - 0.5) * 0.22;
        float v = (55f + rn.nextFloat() * 170f) * d;
        s.x = x; s.y = y; s.vx = (float) Math.cos(a) * v; s.vy = (float) Math.sin(a) * v;
        s.m = 0.85f + rn.nextFloat() * 0.7f; s.t = s.m; s.z = (2f + rn.nextFloat() * 2.2f) * d;
        s.c = rn.nextFloat() < 0.2f ? 0xFFFFFFFF : col; sp.add(s);
      }
    }
    @Override protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
      long now = SystemClock.uptimeMillis();
      float dt = Math.min(0.05f, Math.max(0.008f, (now - last) / 1000f)); last = now;
      if (now >= next) {
        if (intro-- > 0) {
          boom(w * (0.22f + rn.nextFloat() * 0.56f), h * (0.16f + rn.nextFloat() * 0.3f), COL[rn.nextInt(COL.length)], 40);
          next = now + 180L;
        } else {
          P r = new P(); r.x = w * (0.14f + rn.nextFloat() * 0.72f); r.y = h + 10f * d;
          r.vx = (rn.nextFloat() - 0.5f) * 35f * d; r.vy = -h * (0.68f + rn.nextFloat() * 0.25f);
          r.t = h * (0.14f + rn.nextFloat() * 0.34f); r.c = COL[rn.nextInt(COL.length)]; rk.add(r);
          next = now + 440L + rn.nextInt(400);
        }
      }
      pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(2.6f * d); pt.setStrokeCap(Paint.Cap.ROUND);
      for (Iterator<P> it = rk.iterator(); it.hasNext(); ) {
        P r = it.next(); float px = r.x, py = r.y; r.x += r.vx * dt; r.y += r.vy * dt; r.vy += 120f * d * dt;
        pt.setColor(r.c); c.drawLine(px, py, r.x, r.y + 12f * d, pt);
        if (r.y <= r.t || r.vy >= 0f) { boom(r.x, r.y, r.c, 36); it.remove(); }
      }
      pt.setStyle(Paint.Style.FILL); float drag = (float) Math.pow(0.28, dt), grav = 240f * d;
      for (Iterator<P> it = sp.iterator(); it.hasNext(); ) {
        P s = it.next(); s.x += s.vx * dt; s.y += s.vy * dt; s.vx *= drag; s.vy = s.vy * drag + grav * dt; s.t -= dt;
        if (s.t <= 0f) { it.remove(); continue; }
        float f = s.t / s.m; int cr = Color.red(s.c), cg = Color.green(s.c), cb = Color.blue(s.c);
        pt.setColor(Color.argb((int) (f * 70f), cr, cg, cb)); c.drawCircle(s.x, s.y, s.z * 2.4f, pt);
        pt.setColor(Color.argb((int) (f * 255f), cr, cg, cb)); c.drawCircle(s.x, s.y, s.z * (0.45f + 0.55f * f), pt);
      }
      if (run) postInvalidateOnAnimation();
    }
  }
}

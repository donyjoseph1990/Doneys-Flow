package com.doneysflow.app;

import android.app.*;
import android.content.*;
import android.os.Build;

public class NewYear2027Receiver extends BroadcastReceiver {
  private static final String CH = "ny2027_cd_ch";
  @Override public void onReceive(Context c, Intent i) {
    if (NewYear2027Celebration.isVisible()) return;
    if (System.currentTimeMillis() >= NewYear2027Celebration.bounds()[2]) return;
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm == null) return;
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(CH, "New Year 2027", NotificationManager.IMPORTANCE_HIGH);
      ch.setDescription("1-minute countdown to 2027");
      nm.createNotificationChannel(ch);
    }
    Intent open = new Intent(c, MainActivity.class);
    open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    open.putExtra(NewYear2027Celebration.EXTRA_NOTIFY, true);
    int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    PendingIntent pi = PendingIntent.getActivity(c, 202702, open, fl);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
    b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle("\uD83C\uDF89 1 Minute to 2027!")
        .setContentText("Tap now for the live countdown & fireworks!")
        .setAutoCancel(true).setContentIntent(pi);
    if (Build.VERSION.SDK_INT < 26) { b.setPriority(Notification.PRIORITY_HIGH); b.setDefaults(Notification.DEFAULT_ALL); }
    try { nm.notify(NewYear2027Celebration.NOTIFY_ID, b.build()); } catch (SecurityException ignored) {}
  }
}

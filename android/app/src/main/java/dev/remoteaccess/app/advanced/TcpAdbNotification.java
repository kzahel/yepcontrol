// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import dev.remoteaccess.app.MainActivity;
import dev.remoteaccess.app.R;

/** Persistent low-importance status notification shown while TCP ADB is armed. */
final class TcpAdbNotification {
  static final String CHANNEL_ID = "tcp_adb";
  static final String CHANNEL_NAME = "TCP ADB status";
  static final int NOTIFICATION_ID = 106;
  static final String ACTION_DISARM = "dev.remoteaccess.app.advanced.ACTION_DISARM_TCP_ADB";
  static final String EXTRA_PORT = "port";
  private static final int REQUEST_OPEN = 1060;
  private static final int REQUEST_DISARM = 1061;

  private TcpAdbNotification() {}

  static void show(Context context, int port) {
    Context app = context.getApplicationContext();
    if (Build.VERSION.SDK_INT >= 33
        && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      return;
    }
    NotificationManager nm = app.getSystemService(NotificationManager.class);
    if (nm == null || !nm.areNotificationsEnabled()) return;
    nm.createNotificationChannel(
        new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW));
    PendingIntent open =
        PendingIntent.getActivity(
            app,
            REQUEST_OPEN,
            new Intent(app, MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    PendingIntent disarm =
        PendingIntent.getBroadcast(
            app,
            REQUEST_DISARM,
            new Intent(app, TcpAdbActionReceiver.class)
                .setAction(ACTION_DISARM)
                .putExtra(EXTRA_PORT, port),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    String body =
        "Listening on TCP port " + port + " across active networks. Disarm when finished.";
    Notification notification =
        new Notification.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_adb)
            .setContentTitle("TCP ADB active")
            .setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null, "Disarm", disarm).build())
            .build();
    nm.notify(NOTIFICATION_ID, notification);
  }

  static void cancel(Context context) {
    Context app = context.getApplicationContext();
    NotificationManager nm = app.getSystemService(NotificationManager.class);
    if (nm != null) nm.cancel(NOTIFICATION_ID);
  }
}

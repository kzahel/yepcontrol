// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Non-exported receiver invoked by the TCP ADB armed notification's Disarm action. */
public final class TcpAdbActionReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context context, Intent intent) {
    if (intent == null || !TcpAdbNotification.ACTION_DISARM.equals(intent.getAction())) return;
    Context app = context.getApplicationContext();
    int port =
        TcpAdbPrefs.normalizePort(
            intent.getIntExtra(TcpAdbNotification.EXTRA_PORT, TcpAdbPrefs.port(app)));
    PendingResult pending = goAsync();
    TcpAdbArmer.disarmAsync(app, port, pending::finish);
  }
}

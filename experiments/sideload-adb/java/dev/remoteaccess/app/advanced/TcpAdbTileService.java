// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import dev.remoteaccess.app.MainActivity;

/** Personal sideload-only Quick Settings tile to arm TCP ADB (:5555) on-device. */
public final class TcpAdbTileService extends TileService {
  @Override
  public void onStartListening() {
    super.onStartListening();
    TcpAdbArmer.refreshAsync(getApplicationContext(), 5555);
    updateTile();
  }

  @Override
  public void onClick() {
    super.onClick();
    if (!AdvancedControl.paired(this)) {
      openMainActivity();
      return;
    }
    TcpAdbArmer.arm(this, 5555);
    updateTile();
  }

  @SuppressLint("StartActivityAndCollapseDeprecated")
  @SuppressWarnings("deprecation")
  private void openMainActivity() {
    Intent intent = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    if (Build.VERSION.SDK_INT >= 34) {
      PendingIntent pi =
          PendingIntent.getActivity(this, 5555, intent, PendingIntent.FLAG_IMMUTABLE);
      startActivityAndCollapse(pi);
    } else {
      startActivityAndCollapse(intent);
    }
  }

  private void updateTile() {
    Tile tile = getQsTile();
    if (tile == null) return;
    boolean armed = TcpAdbArmer.isLastArmed();
    tile.setState(armed ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    tile.setSubtitle(
        TcpAdbArmer.isBusy() ? "Arming…" : (armed ? ":5555 armed" : "Tap to arm"));
    tile.updateTile();
  }
}

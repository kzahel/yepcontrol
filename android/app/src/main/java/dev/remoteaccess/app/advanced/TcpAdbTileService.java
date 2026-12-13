// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import dev.remoteaccess.app.MainActivity;

/** Quick Settings tile to toggle TCP ADB (:5555) on-device after Wireless debugging pairing. */
public final class TcpAdbTileService extends TileService {
  @Override
  public void onStartListening() {
    super.onStartListening();
    TcpAdbArmer.refreshAsync(getApplicationContext(), TcpAdbArmer.port(this));
    updateTile();
  }

  @Override
  public void onClick() {
    super.onClick();
    if (!AdvancedControl.paired(this)) {
      openMainActivity();
      return;
    }
    if (TcpAdbArmer.isBusy()) {
      updateTile();
      return;
    }
    int port = TcpAdbArmer.port(this);
    if (TcpAdbArmer.isLastArmed()) {
      // Disarming is always safe, including from the lock screen.
      TcpAdbArmer.disarmAsync(this, port);
      updateTile();
      return;
    }
    Runnable armAction =
        () -> {
          if (!AdvancedControl.paired(this) || TcpAdbArmer.isBusy()) {
            updateTile();
            return;
          }
          TcpAdbArmer.armAsync(this, TcpAdbArmer.port(this));
          updateTile();
        };
    if (isLocked()) {
      unlockAndRun(armAction);
    } else {
      armAction.run();
    }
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
    if (!AdvancedControl.paired(this)) {
      tile.setState(Tile.STATE_UNAVAILABLE);
      tile.setSubtitle("Pair in app");
      tile.updateTile();
      return;
    }
    int port = TcpAdbArmer.port(this);
    boolean armed = TcpAdbArmer.isLastArmed();
    tile.setState(armed ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    tile.setSubtitle(
        TcpAdbArmer.isBusy() ? TcpAdbArmer.busyLabel() : (armed ? ":" + port + " armed" : "Tap to arm"));
    tile.updateTile();
  }
}

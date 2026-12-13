// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.widget.Toast;
import io.github.muntashirakon.adb.AdbStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Personal sideload-only helper that switches system adbd to TCP :5555 via paired local TLS ADB. */
public final class TcpAdbArmer {
  private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
  private static final AtomicBoolean BUSY = new AtomicBoolean(false);
  private static final AtomicBoolean PROBE_BUSY = new AtomicBoolean(false);
  private static volatile String stateText = "TCP ADB :5555 unknown";
  private static volatile boolean lastArmed = false;

  private TcpAdbArmer() {}

  public static String status(Context context) {
    refreshAsync(context.getApplicationContext(), 5555);
    return stateText;
  }

  public static boolean isLastArmed() {
    return lastArmed;
  }

  public static boolean isBusy() {
    return BUSY.get();
  }

  static void refreshAsync(Context app, int port) {
    if (BUSY.get() || !PROBE_BUSY.compareAndSet(false, true)) return;
    WORKER.execute(
        () -> {
          try {
            boolean open = isPortOpen(port);
            lastArmed = open;
            if (!BUSY.get()) {
              stateText = open ? ("TCP ADB :" + port + " armed") : ("TCP ADB :" + port + " off");
              requestTileRefresh(app);
            }
          } finally {
            PROBE_BUSY.set(false);
          }
        });
  }

  public static void arm(Context context, int port) {
    Context app = context.getApplicationContext();
    if (!BUSY.compareAndSet(false, true)) return;
    stateText = "Arming TCP ADB :" + port + "…";
    requestTileRefresh(app);
    WORKER.execute(
        () -> {
          try {
            if (isPortOpen(port)) {
              finish(app, true, "TCP ADB :" + port + " already armed");
              return;
            }
            if (!AdvancedControl.paired(app)) {
              finish(app, false, "Pair Wireless debugging in YepControl ADB first");
              return;
            }
            if (!hasWifi(app)) {
              finish(app, false, "Connect to Wi-Fi briefly to arm :" + port);
              return;
            }
            if (Settings.Global.getInt(app.getContentResolver(), "adb_wifi_enabled", 0) == 0) {
              if (app.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                  == PackageManager.PERMISSION_GRANTED) {
                Settings.Global.putInt(app.getContentResolver(), "adb_wifi_enabled", 1);
                Thread.sleep(1500);
              } else {
                finish(app, false, "Turn on Wireless debugging in Android Settings first");
                return;
              }
            }
            try (LocalDiscovery discovery = new LocalDiscovery(app, "_adb-tls-connect._tcp.");
                Identity adb = Identity.loadPaired(app)) {
              adb.setTimeout(8, TimeUnit.SECONDS);
              int tlsPort = discovery.await(12);
              if (!adb.connect("127.0.0.1", tlsPort)) {
                finish(app, false, "Wireless debugging connect failed · check pairing");
                return;
              }
              if (app.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                  != PackageManager.PERMISSION_GRANTED) {
                try {
                  Broker.shell(
                      adb,
                      "pm grant "
                          + app.getPackageName()
                          + " android.permission.WRITE_SECURE_SETTINGS");
                } catch (Exception ignored) {
                }
              }
              String reply = sendTcpip(adb, port);
              if (reply != null && reply.contains("error")) {
                finish(app, false, "adbd rejected tcpip:" + port);
                return;
              }
            }
            for (int i = 0; i < 15; i++) {
              if (isPortOpen(port)) {
                finish(app, true, "TCP ADB :" + port + " armed");
                return;
              }
              Thread.sleep(400);
            }
            finish(app, false, "Timed out waiting for :" + port + " listener");
          } catch (Exception e) {
            finish(app, false, "Arming failed · check Wi-Fi and Wireless debugging pairing");
          } finally {
            BUSY.set(false);
            requestTileRefresh(app);
          }
        });
  }

  private static String sendTcpip(Identity adb, int port) {
    try (AdbStream stream = adb.openStream("tcpip:" + port)) {
      InputStream in = stream.openInputStream();
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[512];
      long deadline = System.currentTimeMillis() + 5000;
      while (System.currentTimeMillis() < deadline) {
        int n = in.read(buf);
        if (n < 0) break;
        out.write(buf, 0, n);
        if (out.size() > 4096) break;
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
    } catch (Exception ignored) {
      // adbd exits and resets the TLS stream immediately when switching to TCP mode;
      // the caller verifies success by polling the :5555 listener directly.
      return "";
    }
  }

  private static boolean hasWifi(Context context) {
    ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
    if (cm == null) return false;
    for (Network network : cm.getAllNetworks()) {
      NetworkCapabilities caps = cm.getNetworkCapabilities(network);
      if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true;
    }
    return false;
  }

  private static boolean isPortOpen(int port) {
    try (Socket s = new Socket()) {
      s.connect(new InetSocketAddress("127.0.0.1", port), 400);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  private static void finish(Context app, boolean armed, String message) {
    lastArmed = armed;
    stateText = message;
    requestTileRefresh(app);
    new Handler(Looper.getMainLooper())
        .post(() -> Toast.makeText(app, message, Toast.LENGTH_SHORT).show());
  }

  private static void requestTileRefresh(Context app) {
    try {
      TileService.requestListeningState(app, new ComponentName(app, TcpAdbTileService.class));
    } catch (Exception ignored) {
    }
  }
}

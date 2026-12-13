// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.content.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Public integration surface. No generic shell or automatic boot start. */
public final class AdvancedControl {
  private AdvancedControl() {}

  public static JSONObject report(Context c) throws org.json.JSONException {
    boolean ready = ready();
    return new JSONObject()
        .put("paired", paired(c) || ready)
        .put("running", running() || ready)
        .put("ready", ready);
  }

  public static boolean paired(Context c) {
    return Store.prefs(c).getBoolean("paired", false);
  }

  public static boolean ready() {
    return Store.enabled(null) && Store.ready;
  }

  public static boolean running() {
    return Store.running;
  }

  public static String state() {
    return Store.phase;
  }

  public static void start(Context c) {
    c.startForegroundService(new Intent(c, AdvancedService.class));
  }

  public static void watchTvPairing(Context c) {
    if (running() && !paired(c))
      c.startForegroundService(new Intent(c, AdvancedService.class).setAction("tv-pairing"));
  }

  public static void stop(Context c) {
    Store.cancel();
    c.stopService(new Intent(c, AdvancedService.class));
  }

  public static void forget(Context c) throws Exception {
    synchronized (Store.class) {
      if (Store.running) throw new IllegalStateException("Stop advanced control first");
      AdbTls.forget();
      Vault.forget(c);
      Store.prefs(c).edit().clear().apply();
    }
  }

  /** Called only after normal controller, scene, keyguard and settings policy checks. */
  public static void touch(Context c, JSONObject packet) throws Exception {
    if (!ready()) throw new IllegalStateException("Advanced control is unavailable");
    Broker.call(c, packet.put("op", "touch"));
  }

  public static void cancel(Context c) {
    if (!Store.running) return;
    try {
      Broker.call(c, new JSONObject().put("op", "cancel"));
    } catch (Exception ignored) {
    }
  }

  public static boolean sideloadTcpAdbEnabled() {
    return dev.remoteaccess.app.BuildConfig.SIDELOAD_ADB_ARMER;
  }

  public static String sideloadTcpAdbState(Context c) {
    if (!dev.remoteaccess.app.BuildConfig.SIDELOAD_ADB_ARMER) return "";
    try {
      return (String)
          Class.forName("dev.remoteaccess.app.advanced.TcpAdbArmer")
              .getMethod("status", Context.class)
              .invoke(null, c);
    } catch (Exception e) {
      return "TCP ADB armer unavailable";
    }
  }

  public static void armTcpAdb(Context c, int port) {
    if (!dev.remoteaccess.app.BuildConfig.SIDELOAD_ADB_ARMER) return;
    try {
      Class.forName("dev.remoteaccess.app.advanced.TcpAdbArmer")
          .getMethod("arm", Context.class, int.class)
          .invoke(null, c, port);
    } catch (Exception ignored) {
    }
  }
}

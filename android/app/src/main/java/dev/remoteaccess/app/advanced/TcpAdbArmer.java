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
import android.os.UserManager;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.widget.Toast;
import dev.remoteaccess.app.RestartRecovery;
import io.github.muntashirakon.adb.AdbStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Arms and disarms system adbd TCP mode (:5555) via paired local Wireless debugging, with explicit
 * opt-in gating for post-unlock auto-arm and remote control.
 */
public final class TcpAdbArmer {
  public static final int ACTION_STATUS = 1;
  public static final int ACTION_ARM = 2;
  public static final int ACTION_DISARM = 3;

  private static final int POLL_ATTEMPTS = 12;
  private static final long POLL_INTERVAL_MS = 400L;
  private static final long ADB_DISCOVERY_TIMEOUT_SECONDS = 7L;
  private static final long ADB_CONNECT_TIMEOUT_SECONDS = 5L;
  private static final long ADB_COMMAND_TIMEOUT_MS = 5000L;

  private static final ExecutorService ACTION_EXECUTOR =
      Executors.newSingleThreadExecutor(daemonFactory("tcp-adb-action"));
  private static final ExecutorService PROBE_EXECUTOR =
      Executors.newSingleThreadExecutor(daemonFactory("tcp-adb-probe"));
  private static final ScheduledExecutorService WATCHDOG =
      Executors.newSingleThreadScheduledExecutor(daemonFactory("tcp-adb-watchdog"));
  private static final AtomicBoolean PROBE_BUSY = new AtomicBoolean(false);
  private static final CopyOnWriteArraySet<Runnable> LISTENERS = new CopyOnWriteArraySet<>();
  private static final Controller CONTROLLER = new Controller();

  private static ThreadFactory daemonFactory(String name) {
    return runnable -> {
      Thread thread = new Thread(runnable, name);
      thread.setDaemon(true);
      return thread;
    };
  }

  private TcpAdbArmer() {}

  enum TcpipOutcome {
    SENT,
    NEED_SETTINGS,
    CONNECT_FAILED,
    REJECTED
  }

  interface Host {
    boolean isUserUnlocked();

    boolean isPaired();

    boolean isAutoArmEnabled();

    boolean isRemoteAllowed();

    int configuredPort();

    boolean hasWifi();

    boolean isPortOpen(int port);

    TcpipOutcome sendTcpip(int port) throws Exception;

    boolean sendUsbOverTls() throws Exception;

    boolean sendUsbOverTcp(int port) throws Exception;

    void sleepMs(long ms) throws InterruptedException;

    void onNotification(boolean armed, int port);

    void setArmedByApp(boolean armed);

    void onStateChanged();
  }

  static final class Controller {
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private volatile boolean initialized = false;
    private volatile boolean lastArmed = false;
    private volatile String stateText = "TCP ADB :" + TcpAdbPrefs.DEFAULT_PORT + " off";
    private volatile String busyLabel = "Arming…";

    boolean isLastArmed() {
      return lastArmed;
    }

    boolean isBusy() {
      return busy.get();
    }

    String stateText() {
      return stateText;
    }

    String busyLabel() {
      return busyLabel;
    }

    synchronized boolean applyProbe(boolean open, int port) {
      if (busy.get()) return false;
      String nextState = open ? ("TCP ADB :" + port + " armed") : ("TCP ADB :" + port + " off");
      boolean changed = !initialized || lastArmed != open || !nextState.equals(stateText);
      initialized = true;
      lastArmed = open;
      stateText = nextState;
      return changed;
    }

    synchronized void reset() {
      initialized = false;
      lastArmed = false;
      stateText = "TCP ADB :" + TcpAdbPrefs.DEFAULT_PORT + " off";
      busyLabel = "Arming…";
    }

    TcpAdbResult statusBlocking(Host host, int port) {
      if (!TcpAdbPrefs.isValidPort(port)) {
        return makeResult(
            host,
            false,
            lastArmed,
            port,
            "TCP ADB port must be between 1024 and 65535",
            TcpAdbResult.REASON_UNSUPPORTED);
      }
      boolean open = host.isPortOpen(port);
      String text = open ? ("TCP ADB :" + port + " armed") : ("TCP ADB :" + port + " off");
      if (!busy.get()) {
        boolean changed = applyProbe(open, port);
        if (!open) host.setArmedByApp(false);
        host.onNotification(open, port);
        if (changed) host.onStateChanged();
      }
      return makeResult(host, true, open, port, text, TcpAdbResult.REASON_OK);
    }

    TcpAdbResult armBlocking(Host host, int port) {
      if (!TcpAdbPrefs.isValidPort(port)) {
        return makeResult(
            host,
            false,
            lastArmed,
            port,
            "TCP ADB port must be between 1024 and 65535",
            TcpAdbResult.REASON_UNSUPPORTED);
      }
      if (!busy.compareAndSet(false, true)) {
        return makeResult(
            host,
            false,
            lastArmed,
            port,
            "TCP ADB operation already in progress",
            TcpAdbResult.REASON_BUSY);
      }
      busyLabel = "Arming…";
      try {
        if (!host.isUserUnlocked()) {
          return finish(
              host,
              false,
              false,
              port,
              "Unlock this device before arming TCP ADB",
              TcpAdbResult.REASON_LOCKED);
        }
        if (!host.isPaired()) {
          return finish(
              host,
              false,
              false,
              port,
              "Pair Wireless debugging in YepControl first",
              TcpAdbResult.REASON_NOT_PAIRED);
        }
        if (host.isPortOpen(port)) {
          host.setArmedByApp(true);
          return finish(
              host, true, true, port, "TCP ADB :" + port + " armed", TcpAdbResult.REASON_OK);
        }
        stateText = "Arming TCP ADB :" + port + "…";
        host.onStateChanged();
        if (!host.hasWifi()) {
          return finish(
              host,
              false,
              false,
              port,
              "Connect to Wi-Fi briefly to arm :" + port,
              TcpAdbResult.REASON_WIFI_REQUIRED);
        }
        TcpipOutcome outcome = host.sendTcpip(port);
        if (outcome == TcpipOutcome.NEED_SETTINGS) {
          return finish(
              host,
              false,
              false,
              port,
              "Turn on Wireless debugging in Android Settings first",
              TcpAdbResult.REASON_FAILED);
        }
        if (outcome == TcpipOutcome.CONNECT_FAILED) {
          return finish(
              host,
              false,
              false,
              port,
              "Wireless debugging connect failed · check pairing",
              TcpAdbResult.REASON_FAILED);
        }
        if (outcome == TcpipOutcome.REJECTED) {
          return finish(
              host, false, false, port, "adbd rejected tcpip:" + port, TcpAdbResult.REASON_FAILED);
        }
        for (int i = 0; i < POLL_ATTEMPTS; i++) {
          if (host.isPortOpen(port)) {
            host.setArmedByApp(true);
            return finish(
                host, true, true, port, "TCP ADB :" + port + " armed", TcpAdbResult.REASON_OK);
          }
          host.sleepMs(POLL_INTERVAL_MS);
        }
        return finish(
            host,
            false,
            false,
            port,
            "Timed out waiting for :" + port + " listener",
            TcpAdbResult.REASON_FAILED);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        boolean open = host.isPortOpen(port);
        return finish(
            host,
            false,
            open,
            port,
            "Arming TCP ADB interrupted",
            TcpAdbResult.REASON_FAILED);
      } catch (Exception e) {
        boolean open = host.isPortOpen(port);
        return finish(
            host,
            false,
            open,
            port,
            "Arming failed · check Wi-Fi and Wireless debugging pairing",
            TcpAdbResult.REASON_FAILED);
      } finally {
        busy.set(false);
        host.onStateChanged();
      }
    }

    TcpAdbResult disarmBlocking(Host host, int port) {
      if (!TcpAdbPrefs.isValidPort(port)) {
        return makeResult(
            host,
            false,
            lastArmed,
            port,
            "TCP ADB port must be between 1024 and 65535",
            TcpAdbResult.REASON_UNSUPPORTED);
      }
      if (!busy.compareAndSet(false, true)) {
        return makeResult(
            host,
            false,
            lastArmed,
            port,
            "TCP ADB operation already in progress",
            TcpAdbResult.REASON_BUSY);
      }
      busyLabel = "Disarming…";
      try {
        if (!host.isPortOpen(port)) {
          host.setArmedByApp(false);
          return finish(
              host, true, false, port, "TCP ADB :" + port + " off", TcpAdbResult.REASON_OK);
        }
        if (!host.isUserUnlocked()) {
          return finish(
              host,
              false,
              true,
              port,
              "Unlock this device before disarming TCP ADB",
              TcpAdbResult.REASON_LOCKED);
        }
        if (!host.isPaired()) {
          return finish(
              host,
              false,
              true,
              port,
              "Pair Wireless debugging in YepControl first",
              TcpAdbResult.REASON_NOT_PAIRED);
        }
        stateText = "Disarming TCP ADB :" + port + "…";
        host.onStateChanged();
        boolean disarmed = false;
        if (host.hasWifi() && host.sendUsbOverTls()) {
          disarmed = awaitClosed(host, port);
        }
        if (!disarmed) {
          if (!host.isPortOpen(port)) {
            disarmed = true;
          } else if (host.sendUsbOverTcp(port)) {
            disarmed = awaitClosed(host, port);
          }
        }
        if (disarmed || !host.isPortOpen(port)) {
          host.setArmedByApp(false);
          return finish(
              host, true, false, port, "TCP ADB :" + port + " off", TcpAdbResult.REASON_OK);
        }
        return finish(
            host,
            false,
            true,
            port,
            "Couldn’t disarm TCP ADB :" + port,
            TcpAdbResult.REASON_FAILED);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        boolean open = host.isPortOpen(port);
        if (!open) host.setArmedByApp(false);
        return finish(
            host,
            !open,
            open,
            port,
            open ? "Disarming TCP ADB interrupted" : ("TCP ADB :" + port + " off"),
            open ? TcpAdbResult.REASON_FAILED : TcpAdbResult.REASON_OK);
      } catch (Exception e) {
        boolean open = host.isPortOpen(port);
        if (!open) host.setArmedByApp(false);
        return finish(
            host,
            !open,
            open,
            port,
            open ? ("Couldn’t disarm TCP ADB :" + port) : ("TCP ADB :" + port + " off"),
            open ? TcpAdbResult.REASON_FAILED : TcpAdbResult.REASON_OK);
      } finally {
        busy.set(false);
        host.onStateChanged();
      }
    }

    TcpAdbResult remoteCommandBlocking(Host host, int action, int port) {
      int configured = host.configuredPort();
      int targetPort = port == 0 ? configured : port;
      if (!TcpAdbPrefs.isValidPort(targetPort) || targetPort != configured) {
        return makeResult(
            host,
            false,
            lastArmed,
            configured,
            "Only configured TCP ADB port " + configured + " is supported",
            TcpAdbResult.REASON_UNSUPPORTED);
      }
      if (action == ACTION_STATUS) {
        return statusBlocking(host, targetPort);
      }
      if (action == ACTION_ARM) {
        if (!host.isRemoteAllowed()) {
          return makeResult(
              host,
              false,
              lastArmed,
              targetPort,
              "Remote TCP ADB is turned off on this phone",
              TcpAdbResult.REASON_DISABLED);
        }
        return armBlocking(host, targetPort);
      }
      if (action == ACTION_DISARM) {
        if (!host.isRemoteAllowed()) {
          return makeResult(
              host,
              false,
              lastArmed,
              targetPort,
              "Remote TCP ADB is turned off on this phone",
              TcpAdbResult.REASON_DISABLED);
        }
        return disarmBlocking(host, targetPort);
      }
      return makeResult(
          host,
          false,
          lastArmed,
          targetPort,
          "Unsupported TCP ADB action",
          TcpAdbResult.REASON_UNSUPPORTED);
    }

    private boolean awaitClosed(Host host, int port) throws InterruptedException {
      for (int i = 0; i < POLL_ATTEMPTS; i++) {
        if (!host.isPortOpen(port)) return true;
        host.sleepMs(POLL_INTERVAL_MS);
      }
      return !host.isPortOpen(port);
    }

    private TcpAdbResult finish(
        Host host, boolean ok, boolean armed, int port, String message, String reason) {
      initialized = true;
      lastArmed = armed;
      stateText = message;
      host.onNotification(armed, port);
      return makeResult(host, ok, armed, port, message, reason);
    }

    private TcpAdbResult makeResult(
        Host host, boolean ok, boolean armed, int port, String message, String reason) {
      return new TcpAdbResult(
          ok,
          armed,
          port,
          host.isRemoteAllowed(),
          host.isPaired(),
          host.isAutoArmEnabled(),
          message,
          reason);
    }
  }

  public static void addListener(Runnable listener) {
    LISTENERS.add(listener);
  }

  public static void removeListener(Runnable listener) {
    LISTENERS.remove(listener);
  }

  public static boolean autoArmEnabled(Context context) {
    return TcpAdbPrefs.autoArm(context);
  }

  public static void setAutoArmEnabled(Context context, boolean enabled) {
    Context app = context.getApplicationContext();
    TcpAdbPrefs.setAutoArm(app, enabled);
    if (!enabled) TcpAdbAutoArmWorker.cancel(app);
    RestartRecovery.syncReceiver(app);
    notifyListeners();
  }

  public static boolean remoteAllowed(Context context) {
    return TcpAdbPrefs.remoteAllowed(context);
  }

  public static void setRemoteAllowed(Context context, boolean enabled) {
    Context app = context.getApplicationContext();
    TcpAdbPrefs.setRemoteAllowed(app, enabled);
    notifyListeners();
  }

  public static int port(Context context) {
    return TcpAdbPrefs.port(context);
  }

  public static String cachedStatusText() {
    return CONTROLLER.stateText();
  }

  public static String statusText(Context context) {
    Context app = context.getApplicationContext();
    refreshAsync(app, TcpAdbPrefs.port(app));
    return CONTROLLER.stateText();
  }

  public static boolean isConfiguredPortOpen(Context context) {
    return isPortOpen(TcpAdbPrefs.port(context.getApplicationContext()));
  }

  public static boolean isLastArmed() {
    return CONTROLLER.isLastArmed();
  }

  public static boolean isBusy() {
    return CONTROLLER.isBusy();
  }

  static String busyLabel() {
    return CONTROLLER.busyLabel();
  }

  public static JSONObject reportState(Context context) throws JSONException {
    Context app = context.getApplicationContext();
    int port = TcpAdbPrefs.port(app);
    refreshAsync(app, port);
    return new JSONObject()
        .put("allowed", TcpAdbPrefs.remoteAllowed(app))
        .put("armed", CONTROLLER.isLastArmed())
        .put("autoArm", TcpAdbPrefs.autoArm(app))
        .put("port", port);
  }

  public static TcpAdbResult statusBlocking(Context context, int port) {
    return CONTROLLER.statusBlocking(new AndroidHost(context.getApplicationContext()), port);
  }

  public static TcpAdbResult armBlocking(Context context, int port) {
    return CONTROLLER.armBlocking(new AndroidHost(context.getApplicationContext()), port);
  }

  public static TcpAdbResult disarmBlocking(Context context, int port) {
    return CONTROLLER.disarmBlocking(new AndroidHost(context.getApplicationContext()), port);
  }

  public static TcpAdbResult remoteCommandBlocking(Context context, int action, int port) {
    return CONTROLLER.remoteCommandBlocking(
        new AndroidHost(context.getApplicationContext()), action, port);
  }

  public static void remoteCommandAsync(
      Context context, int action, int port, Consumer<TcpAdbResult> callback) {
    Context app = context.getApplicationContext();
    if (action != ACTION_STATUS && CONTROLLER.isBusy()) {
      int configured = TcpAdbPrefs.port(app);
      callback.accept(
          new TcpAdbResult(
              false,
              CONTROLLER.isLastArmed(),
              configured,
              TcpAdbPrefs.remoteAllowed(app),
              AdvancedControl.paired(app),
              TcpAdbPrefs.autoArm(app),
              "TCP ADB operation already in progress",
              TcpAdbResult.REASON_BUSY));
      return;
    }
    ACTION_EXECUTOR.execute(
        () -> {
          TcpAdbResult result;
          try {
            result = remoteCommandBlocking(app, action, port);
          } catch (Exception e) {
            int configured = TcpAdbPrefs.port(app);
            result =
                new TcpAdbResult(
                    false,
                    CONTROLLER.isLastArmed(),
                    configured,
                    TcpAdbPrefs.remoteAllowed(app),
                    AdvancedControl.paired(app),
                    TcpAdbPrefs.autoArm(app),
                    "TCP ADB command failed",
                    TcpAdbResult.REASON_FAILED);
          }
          callback.accept(result);
        });
  }

  public static void armAsync(Context context, int port) {
    armAsync(context, port, null);
  }

  public static void armAsync(Context context, int port, Runnable onComplete) {
    if (CONTROLLER.isBusy()) {
      if (onComplete != null) onComplete.run();
      return;
    }
    Context app = context.getApplicationContext();
    ACTION_EXECUTOR.execute(
        () -> {
          try {
            TcpAdbResult result = armBlocking(app, port);
            showToast(app, result.state);
          } finally {
            if (onComplete != null) onComplete.run();
          }
        });
  }

  public static void disarmAsync(Context context, int port) {
    disarmAsync(context, port, null);
  }

  public static void disarmAsync(Context context, int port, Runnable onComplete) {
    if (CONTROLLER.isBusy()) {
      if (onComplete != null) onComplete.run();
      return;
    }
    Context app = context.getApplicationContext();
    ACTION_EXECUTOR.execute(
        () -> {
          try {
            TcpAdbResult result = disarmBlocking(app, port);
            showToast(app, result.state);
          } finally {
            if (onComplete != null) onComplete.run();
          }
        });
  }

  static void refreshAsync(Context app, int port) {
    if (CONTROLLER.isBusy() || !PROBE_BUSY.compareAndSet(false, true)) return;
    Context target = app.getApplicationContext();
    PROBE_EXECUTOR.execute(
        () -> {
          try {
            boolean open = isPortOpen(port);
            if (!CONTROLLER.isBusy()) {
              boolean changed = CONTROLLER.applyProbe(open, port);
              if (changed) {
                if (open) {
                  TcpAdbNotification.show(target, port);
                } else {
                  TcpAdbNotification.cancel(target);
                }
                requestTileRefresh(target);
                notifyListeners();
              } else if (!open) {
                TcpAdbNotification.cancel(target);
              }
              if (!open) {
                TcpAdbPrefs.setArmedByApp(target, false);
              }
            }
          } finally {
            PROBE_BUSY.set(false);
          }
        });
  }

  static void onForget(Context context) {
    Context app = context.getApplicationContext();
    TcpAdbPrefs.clear(app);
    TcpAdbAutoArmWorker.cancel(app);
    TcpAdbNotification.cancel(app);
    CONTROLLER.reset();
    RestartRecovery.syncReceiver(app);
    requestTileRefresh(app);
    notifyListeners();
  }

  private static final class AndroidHost implements Host {
    private final Context app;

    AndroidHost(Context app) {
      this.app = app;
    }

    @Override
    public boolean isUserUnlocked() {
      UserManager um = app.getSystemService(UserManager.class);
      return um != null && um.isUserUnlocked();
    }

    @Override
    public boolean isPaired() {
      return AdvancedControl.paired(app);
    }

    @Override
    public boolean isAutoArmEnabled() {
      return TcpAdbPrefs.autoArm(app);
    }

    @Override
    public boolean isRemoteAllowed() {
      return TcpAdbPrefs.remoteAllowed(app);
    }

    @Override
    public int configuredPort() {
      return TcpAdbPrefs.port(app);
    }

    @Override
    public boolean hasWifi() {
      return TcpAdbArmer.hasWifi(app);
    }

    @Override
    public boolean isPortOpen(int port) {
      return TcpAdbArmer.isPortOpen(port);
    }

    @Override
    public TcpipOutcome sendTcpip(int port) throws Exception {
      boolean hasSecureSettings =
          app.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
              == PackageManager.PERMISSION_GRANTED;
      maybeEnableAdbWifi(app, hasSecureSettings);
      for (int attempt = 0; attempt < 2; attempt++) {
        if (attempt > 0) {
          Thread.sleep(1200);
        }
        try (LocalDiscovery discovery = new LocalDiscovery(app, "_adb-tls-connect._tcp.");
            Identity adb = Identity.loadPaired(app)) {
          adb.setTimeout(ADB_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
          int tlsPort;
          try {
            tlsPort = discovery.await(ADB_DISCOVERY_TIMEOUT_SECONDS);
          } catch (InterruptedException e) {
            throw e;
          } catch (Exception discoveryFailure) {
            if (attempt == 0) continue;
            return hasSecureSettings ? TcpipOutcome.CONNECT_FAILED : TcpipOutcome.NEED_SETTINGS;
          }
          boolean connected;
          try {
            connected = adb.connect("127.0.0.1", tlsPort);
          } catch (InterruptedException e) {
            throw e;
          } catch (Exception connectFailure) {
            connected = false;
          }
          if (!connected) {
            // Retry once in case NsdManager briefly returned a stale port right after adbd restart.
            if (attempt == 0) continue;
            return TcpipOutcome.CONNECT_FAILED;
          }
          if (!hasSecureSettings) {
            sendAdbCommand(
                adb,
                "shell:pm grant "
                    + app.getPackageName()
                    + " android.permission.WRITE_SECURE_SETTINGS");
          }
          String reply = sendAdbCommand(adb, "tcpip:" + port);
          if (reply != null && reply.toLowerCase(Locale.ROOT).contains("error")) {
            return TcpipOutcome.REJECTED;
          }
          return TcpipOutcome.SENT;
        }
      }
      return TcpipOutcome.CONNECT_FAILED;
    }

    @Override
    public boolean sendUsbOverTls() throws Exception {
      // Do not turn adb_wifi_enabled back on just to disarm; fall back to loopback TCP instead.
      if (app.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
              == PackageManager.PERMISSION_GRANTED
          && Settings.Global.getInt(app.getContentResolver(), "adb_wifi_enabled", 0) == 0) {
        return false;
      }
      try (LocalDiscovery discovery = new LocalDiscovery(app, "_adb-tls-connect._tcp.");
          Identity adb = Identity.loadPaired(app)) {
        adb.setTimeout(ADB_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        int tlsPort = discovery.await(ADB_DISCOVERY_TIMEOUT_SECONDS);
        if (!adb.connect("127.0.0.1", tlsPort)) return false;
        String reply = sendAdbCommand(adb, "usb:");
        return reply == null || !reply.toLowerCase(Locale.ROOT).contains("error");
      } catch (InterruptedException e) {
        throw e;
      } catch (Exception ignored) {
        return false;
      }
    }

    @Override
    public boolean sendUsbOverTcp(int port) throws Exception {
      try (Identity adb = Identity.loadPaired(app)) {
        adb.setTimeout(ADB_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!adb.connect("127.0.0.1", port)) return false;
        String reply = sendAdbCommand(adb, "usb:");
        return reply == null || !reply.toLowerCase(Locale.ROOT).contains("error");
      } catch (InterruptedException e) {
        throw e;
      } catch (Exception ignored) {
        return false;
      }
    }

    @Override
    public void sleepMs(long ms) throws InterruptedException {
      Thread.sleep(ms);
    }

    @Override
    public void onNotification(boolean armed, int port) {
      if (armed) {
        TcpAdbNotification.show(app, port);
      } else {
        TcpAdbNotification.cancel(app);
      }
    }

    @Override
    public void setArmedByApp(boolean armed) {
      TcpAdbPrefs.setArmedByApp(app, armed);
    }

    @Override
    public void onStateChanged() {
      requestTileRefresh(app);
      notifyListeners();
    }
  }

  private static void maybeEnableAdbWifi(Context app, boolean hasSecureSettings)
      throws InterruptedException {
    // Android 17+ may hide Settings.Global.adb_wifi_enabled until WRITE_SECURE_SETTINGS is
    // granted, so only toggle when permitted and always attempt local mDNS discovery afterward.
    if (!hasSecureSettings) return;
    if (Settings.Global.getInt(app.getContentResolver(), "adb_wifi_enabled", 0) != 0) {
      return;
    }
    Settings.Global.putInt(app.getContentResolver(), "adb_wifi_enabled", 1);
    Thread.sleep(1500);
  }

  private static String sendAdbCommand(Identity adb, String destination) {
    ScheduledFuture<?> timeout = null;
    try (AdbStream stream = adb.openStream(destination)) {
      timeout =
          WATCHDOG.schedule(
              () -> {
                try {
                  stream.close();
                } catch (Exception ignored) {
                }
              },
              ADB_COMMAND_TIMEOUT_MS,
              TimeUnit.MILLISECONDS);
      InputStream in = stream.openInputStream();
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[512];
      long deadline = System.currentTimeMillis() + ADB_COMMAND_TIMEOUT_MS;
      while (System.currentTimeMillis() < deadline) {
        int n = in.read(buf);
        if (n < 0) break;
        out.write(buf, 0, n);
        if (out.size() > 4096) break;
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
    } catch (Exception ignored) {
      // adbd exits and resets the stream immediately when switching transport modes;
      // the caller verifies success by polling the TCP listener directly.
      return "";
    } finally {
      if (timeout != null) timeout.cancel(false);
    }
  }

  @SuppressWarnings("deprecation")
  private static boolean hasWifi(Context context) {
    ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
    if (cm == null) return false;
    Network[] networks = cm.getAllNetworks();
    if (networks == null) return false;
    for (Network network : networks) {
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

  private static void showToast(Context app, String message) {
    if (message == null || message.isEmpty()) return;
    new Handler(Looper.getMainLooper())
        .post(() -> Toast.makeText(app, message, Toast.LENGTH_SHORT).show());
  }

  private static void requestTileRefresh(Context app) {
    try {
      TileService.requestListeningState(app, new ComponentName(app, TcpAdbTileService.class));
    } catch (Exception ignored) {
    }
  }

  private static void notifyListeners() {
    for (Runnable listener : LISTENERS) {
      try {
        listener.run();
      } catch (Exception ignored) {
      }
    }
  }
}

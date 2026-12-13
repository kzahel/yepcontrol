// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.Test;

public final class TcpAdbTest {
  @Test
  public void prefsDefaultsPersistenceAndForgetReset() {
    FakeSharedPreferences prefs = new FakeSharedPreferences();
    assertFalse(TcpAdbPrefs.autoArm(prefs));
    assertFalse(TcpAdbPrefs.remoteAllowed(prefs));
    assertFalse(TcpAdbPrefs.armedByApp(prefs));
    assertEquals(5555, TcpAdbPrefs.port(prefs));

    TcpAdbPrefs.setAutoArm(prefs, true);
    TcpAdbPrefs.setRemoteAllowed(prefs, true);
    TcpAdbPrefs.setArmedByApp(prefs, true);
    TcpAdbPrefs.setPort(prefs, 5556);
    assertTrue(TcpAdbPrefs.autoArm(prefs));
    assertTrue(TcpAdbPrefs.remoteAllowed(prefs));
    assertTrue(TcpAdbPrefs.armedByApp(prefs));
    assertEquals(5556, TcpAdbPrefs.port(prefs));

    TcpAdbPrefs.clear(prefs);
    assertFalse(TcpAdbPrefs.autoArm(prefs));
    assertFalse(TcpAdbPrefs.remoteAllowed(prefs));
    assertFalse(TcpAdbPrefs.armedByApp(prefs));
    assertEquals(5555, TcpAdbPrefs.port(prefs));
  }

  @Test
  public void prefsPortValidation() {
    FakeSharedPreferences prefs = new FakeSharedPreferences();
    assertTrue(TcpAdbPrefs.isValidPort(1024));
    assertTrue(TcpAdbPrefs.isValidPort(5555));
    assertTrue(TcpAdbPrefs.isValidPort(65535));
    assertFalse(TcpAdbPrefs.isValidPort(0));
    assertFalse(TcpAdbPrefs.isValidPort(1023));
    assertFalse(TcpAdbPrefs.isValidPort(65536));

    try {
      TcpAdbPrefs.setPort(prefs, 80);
      fail("Expected out-of-range port to be rejected");
    } catch (IllegalArgumentException expected) {
    }

    prefs.edit().putInt(TcpAdbPrefs.KEY_PORT, 22).apply();
    assertEquals(5555, TcpAdbPrefs.port(prefs));
  }

  @Test
  public void resultSchemaAndReasonInvariants() throws Exception {
    Set<String> expectedReasons =
        new HashSet<>(
            Arrays.asList(
                "ok",
                "disabled",
                "not_paired",
                "wifi_required",
                "busy",
                "locked",
                "failed",
                "unsupported"));
    assertEquals(expectedReasons, TcpAdbResult.VALID_REASONS);

    String longState = "x".repeat(220);
    TcpAdbResult result =
        new TcpAdbResult(true, true, 5555, false, true, false, longState, "ok");
    assertEquals(160, result.state.length());

    JSONObject json = result.toJson();
    assertEquals(8, json.length());
    assertTrue(json.getBoolean("ok"));
    assertTrue(json.getBoolean("armed"));
    assertEquals(5555, json.getInt("port"));
    assertFalse(json.getBoolean("allowed"));
    assertTrue(json.getBoolean("paired"));
    assertFalse(json.getBoolean("autoArm"));
    assertEquals(160, json.getString("state").length());
    assertEquals("ok", json.getString("reason"));

    for (String bad : new String[] {null, "", "unknown", "error", "OK"}) {
      try {
        new TcpAdbResult(false, false, 5555, false, false, false, "msg", bad);
        fail("Expected invalid reason to fail: " + bad);
      } catch (IllegalArgumentException expected) {
      }
    }
  }

  @Test
  public void remoteCommandRefusesArmAndDisarmWhenDisabledButAllowsStatus() throws Exception {
    FakeHost host = new FakeHost();
    host.remoteAllowed = false;
    host.paired = true;
    host.portOpen = true;
    TcpAdbArmer.Controller controller = new TcpAdbArmer.Controller();

    TcpAdbResult status = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_STATUS, 5555);
    assertTrue(status.ok);
    assertTrue(status.armed);
    assertFalse(status.allowed);
    assertFalse(host.armedByApp);
    assertEquals(TcpAdbResult.REASON_OK, status.reason);
    assertEquals("TCP ADB :5555 armed", status.state);
    assertTrue(host.notificationShown);

    TcpAdbResult arm = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_ARM, 5555);
    assertFalse(arm.ok);
    assertEquals(TcpAdbResult.REASON_DISABLED, arm.reason);
    assertEquals("Remote TCP ADB is turned off on this phone", arm.state);
    assertEquals(0, host.tcpipCalls);

    TcpAdbResult disarm = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_DISARM, 5555);
    assertFalse(disarm.ok);
    assertEquals(TcpAdbResult.REASON_DISABLED, disarm.reason);
    assertEquals(0, host.usbTlsCalls);
    assertEquals(0, host.usbTcpCalls);
  }

  @Test
  public void remoteCommandValidatesPortAndAction() {
    FakeHost host = new FakeHost();
    host.remoteAllowed = true;
    TcpAdbArmer.Controller controller = new TcpAdbArmer.Controller();

    TcpAdbResult badPort = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_STATUS, 80);
    assertFalse(badPort.ok);
    assertEquals(TcpAdbResult.REASON_UNSUPPORTED, badPort.reason);

    host.portOpen = true;
    for (int action :
        new int[] {TcpAdbArmer.ACTION_STATUS, TcpAdbArmer.ACTION_ARM, TcpAdbArmer.ACTION_DISARM}) {
      TcpAdbResult nonConfigured = controller.remoteCommandBlocking(host, action, 6000);
      assertFalse(nonConfigured.ok);
      assertEquals(TcpAdbResult.REASON_UNSUPPORTED, nonConfigured.reason);
      assertEquals(5555, nonConfigured.port);
      assertFalse(host.notificationShown);
      assertEquals(0, host.tcpipCalls);
    }

    TcpAdbResult badAction = controller.remoteCommandBlocking(host, 99, 5555);
    assertFalse(badAction.ok);
    assertEquals(TcpAdbResult.REASON_UNSUPPORTED, badAction.reason);

    TcpAdbResult defaultPort =
        controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_STATUS, 0);
    assertTrue(defaultPort.ok);
    assertEquals(5555, defaultPort.port);
  }

  @Test
  public void armAndDisarmGuardsAndTcpFallback() {
    FakeHost host = new FakeHost();
    host.remoteAllowed = true;
    TcpAdbArmer.Controller controller = new TcpAdbArmer.Controller();

    host.userUnlocked = false;
    TcpAdbResult locked = controller.armBlocking(host, 5555);
    assertFalse(locked.ok);
    assertEquals(TcpAdbResult.REASON_LOCKED, locked.reason);

    host.userUnlocked = true;
    host.paired = false;
    TcpAdbResult unpaired = controller.armBlocking(host, 5555);
    assertFalse(unpaired.ok);
    assertEquals(TcpAdbResult.REASON_NOT_PAIRED, unpaired.reason);

    host.paired = true;
    host.wifi = false;
    TcpAdbResult noWifi = controller.armBlocking(host, 5555);
    assertFalse(noWifi.ok);
    assertEquals(TcpAdbResult.REASON_WIFI_REQUIRED, noWifi.reason);

    host.wifi = true;
    host.openOnTcpip = true;
    TcpAdbResult armed = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_ARM, 5555);
    assertTrue(armed.ok);
    assertTrue(armed.armed);
    assertEquals(TcpAdbResult.REASON_OK, armed.reason);
    assertTrue(host.notificationShown);
    assertTrue(host.armedByApp);

    // Disarm works via direct TCP fallback even when Wi-Fi is off.
    host.wifi = false;
    host.closeOnUsbTcp = true;
    TcpAdbResult disarmed = controller.remoteCommandBlocking(host, TcpAdbArmer.ACTION_DISARM, 5555);
    assertTrue(disarmed.ok);
    assertFalse(disarmed.armed);
    assertEquals(TcpAdbResult.REASON_OK, disarmed.reason);
    assertEquals(0, host.usbTlsCalls);
    assertEquals(1, host.usbTcpCalls);
    assertFalse(host.notificationShown);
    assertFalse(host.armedByApp);
  }

  @Test
  public void concurrentArmReturnsBusy() throws Exception {
    CountDownLatch entered = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    FakeHost host = new FakeHost();
    host.remoteAllowed = true;
    host.onSendTcpip =
        () -> {
          entered.countDown();
          try {
            release.await(5, TimeUnit.SECONDS);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          host.portOpen = true;
        };
    TcpAdbArmer.Controller controller = new TcpAdbArmer.Controller();
    AtomicReference<TcpAdbResult> first = new AtomicReference<>();
    Thread worker = new Thread(() -> first.set(controller.armBlocking(host, 5555)));
    worker.start();
    assertTrue(entered.await(5, TimeUnit.SECONDS));

    TcpAdbResult second = controller.armBlocking(host, 5555);
    assertFalse(second.ok);
    assertEquals(TcpAdbResult.REASON_BUSY, second.reason);

    release.countDown();
    worker.join(5000);
    assertTrue(first.get().ok);
    assertTrue(first.get().armed);
  }

  private static final class FakeHost implements TcpAdbArmer.Host {
    boolean userUnlocked = true;
    boolean paired = true;
    boolean autoArm = false;
    boolean remoteAllowed = false;
    int port = 5555;
    boolean wifi = true;
    boolean portOpen = false;
    boolean openOnTcpip = false;
    boolean closeOnUsbTls = false;
    boolean closeOnUsbTcp = false;
    boolean notificationShown = false;
    boolean armedByApp = false;
    int tcpipCalls = 0;
    int usbTlsCalls = 0;
    int usbTcpCalls = 0;
    Runnable onSendTcpip = null;

    @Override
    public boolean isUserUnlocked() {
      return userUnlocked;
    }

    @Override
    public boolean isPaired() {
      return paired;
    }

    @Override
    public boolean isAutoArmEnabled() {
      return autoArm;
    }

    @Override
    public boolean isRemoteAllowed() {
      return remoteAllowed;
    }

    @Override
    public int configuredPort() {
      return port;
    }

    @Override
    public boolean hasWifi() {
      return wifi;
    }

    @Override
    public boolean isPortOpen(int port) {
      return portOpen;
    }

    @Override
    public TcpAdbArmer.TcpipOutcome sendTcpip(int port) {
      tcpipCalls++;
      if (onSendTcpip != null) onSendTcpip.run();
      if (openOnTcpip) portOpen = true;
      return TcpAdbArmer.TcpipOutcome.SENT;
    }

    @Override
    public boolean sendUsbOverTls() {
      usbTlsCalls++;
      if (closeOnUsbTls) portOpen = false;
      return closeOnUsbTls;
    }

    @Override
    public boolean sendUsbOverTcp(int port) {
      usbTcpCalls++;
      if (closeOnUsbTcp) portOpen = false;
      return closeOnUsbTcp;
    }

    @Override
    public void sleepMs(long ms) {}

    @Override
    public void onNotification(boolean armed, int port) {
      notificationShown = armed;
    }

    @Override
    public void setArmedByApp(boolean armed) {
      armedByApp = armed;
    }

    @Override
    public void onStateChanged() {}
  }

  private static final class FakeSharedPreferences implements SharedPreferences {
    private final Map<String, Object> values = new HashMap<>();

    @Override
    public Map<String, ?> getAll() {
      return new HashMap<>(values);
    }

    @Override
    public String getString(String key, String defValue) {
      Object v = values.get(key);
      return v instanceof String ? (String) v : defValue;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Set<String> getStringSet(String key, Set<String> defValues) {
      Object v = values.get(key);
      return v instanceof Set ? (Set<String>) v : defValues;
    }

    @Override
    public int getInt(String key, int defValue) {
      Object v = values.get(key);
      return v instanceof Integer ? (Integer) v : defValue;
    }

    @Override
    public long getLong(String key, long defValue) {
      Object v = values.get(key);
      return v instanceof Long ? (Long) v : defValue;
    }

    @Override
    public float getFloat(String key, float defValue) {
      Object v = values.get(key);
      return v instanceof Float ? (Float) v : defValue;
    }

    @Override
    public boolean getBoolean(String key, boolean defValue) {
      Object v = values.get(key);
      return v instanceof Boolean ? (Boolean) v : defValue;
    }

    @Override
    public boolean contains(String key) {
      return values.containsKey(key);
    }

    @Override
    public Editor edit() {
      return new FakeEditor();
    }

    @Override
    public void registerOnSharedPreferenceChangeListener(
        OnSharedPreferenceChangeListener listener) {}

    @Override
    public void unregisterOnSharedPreferenceChangeListener(
        OnSharedPreferenceChangeListener listener) {}

    private final class FakeEditor implements Editor {
      private boolean clearAll = false;
      private final Map<String, Object> updates = new HashMap<>();
      private final Set<String> removals = new HashSet<>();

      @Override
      public Editor putString(String key, String value) {
        updates.put(key, value);
        return this;
      }

      @Override
      public Editor putStringSet(String key, Set<String> values) {
        updates.put(key, values);
        return this;
      }

      @Override
      public Editor putInt(String key, int value) {
        updates.put(key, value);
        return this;
      }

      @Override
      public Editor putLong(String key, long value) {
        updates.put(key, value);
        return this;
      }

      @Override
      public Editor putFloat(String key, float value) {
        updates.put(key, value);
        return this;
      }

      @Override
      public Editor putBoolean(String key, boolean value) {
        updates.put(key, value);
        return this;
      }

      @Override
      public Editor remove(String key) {
        removals.add(key);
        return this;
      }

      @Override
      public Editor clear() {
        clearAll = true;
        return this;
      }

      @Override
      public boolean commit() {
        apply();
        return true;
      }

      @Override
      public void apply() {
        if (clearAll) values.clear();
        for (String key : removals) values.remove(key);
        values.putAll(updates);
      }
    }
  }
}

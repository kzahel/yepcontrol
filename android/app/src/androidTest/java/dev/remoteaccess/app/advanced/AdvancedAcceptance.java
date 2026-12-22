package dev.remoteaccess.app.advanced;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import dev.remoteaccess.app.DrawerSettlingKt;
import dev.remoteaccess.app.MainActivity;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

/** Phone-side setup. The desktop runner never pairs or grants privileged permissions. */
@RunWith(AndroidJUnit4.class)
public class AdvancedAcceptance {
  final Instrumentation inst = InstrumentationRegistry.getInstrumentation();
  final android.content.Context context = inst.getTargetContext();
  UiDevice device;

  interface Checked {
    boolean get() throws Exception;
  }

  void await(String label, Checked check) throws Exception {
    long until = SystemClock.elapsedRealtime() + 90000;
    while (SystemClock.elapsedRealtime() < until) {
      if (check.get()) return;
      Thread.sleep(500);
    }
    throw new AssertionError(
        label
            + " ("
            + AdvancedControl.state()
            + ")"
            + (label.startsWith("Protected")
                ? " focus="
                    + ProtectedFixture.focused
                    + " drawn="
                    + ProtectedFixture.drawn
                    + " events="
                    + ProtectedFixture.events
                    + " flags="
                    + ProtectedFixture.lastFlags
                    + " action="
                    + ProtectedFixture.lastAction
                : ""));
  }

  JSONObject receipt(String name) throws Exception {
    return new JSONObject(
        new String(
            Files.readAllBytes(new File(context.getNoBackupFilesDir(), name + ".json").toPath()),
            java.nio.charset.StandardCharsets.UTF_8));
  }

  void start(Class<?> activity) throws Exception {
    Intent intent =
        new Intent(context, activity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    inst.startActivitySync(intent);
    device.waitForIdle();
  }

  UiObject2 findText(String text) {
    return device.wait(Until.findObject(By.text(text)), 5000);
  }

  void click(String text) {
    UiObject2 v = findText(text);
    assertNotNull("Missing UI: " + text, v);
    v.click();
    device.waitForIdle();
  }

  void clickNativeId(String packageName, String id) throws Exception {
    // Initial local setup may use native semantic actions. Raw/helper and remote
    // recovery acceptance must exercise their actual input routes separately.
    long until = SystemClock.elapsedRealtime() + 10000;
    while (SystemClock.elapsedRealtime() < until) {
      android.view.accessibility.AccessibilityNodeInfo root =
          inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
              .getRootInActiveWindow();
      if (root != null
          && (packageName.contentEquals(root.getPackageName())
              || (packageName.equals("com.android.permissioncontroller")
                  && "com.google.android.permissioncontroller"
                      .contentEquals(root.getPackageName())))) {
        for (android.view.accessibility.AccessibilityNodeInfo node :
            root.findAccessibilityNodeInfosByViewId(id)) {
          if (node.isVisibleToUser()
              && node.isEnabled()
              && node.performAction(
                  android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) {
            return;
          }
        }
      }
      Thread.sleep(100);
    }
    throw new AssertionError("Native action unavailable: " + packageName + " / " + id);
  }

  void scrollTo(String text) throws Exception {
    for (int i = 0; i < 18; i++) {
      if (device.findObject(By.text(text)) != null) return;
      device.swipe(
          device.getDisplayWidth() / 2,
          device.getDisplayHeight() * 4 / 5,
          device.getDisplayWidth() / 2,
          device.getDisplayHeight() / 3,
          20);
      Thread.sleep(200);
    }
    throw new AssertionError("Missing settings row: " + text);
  }

  void advancedPage() throws Exception {
    start(MainActivity.class);
    UiObject2 menu =
        device.wait(Until.findObject(By.res(context.getPackageName(), "navigation_menu")), 15000);
    assertNotNull("Main navigation did not load", menu);
    menu.click();
    DrawerSettlingKt.awaitDrawer(true);
    UiObject2 settings =
        device.wait(Until.findObject(By.res(context.getPackageName(), "open_settings")), 10000);
    assertNotNull("Settings navigation missing", settings);
    settings.click();
    DrawerSettlingKt.awaitDrawer(false);
    assertNotNull(
        "Settings body did not load",
        device.wait(Until.findObject(By.res(context.getPackageName(), "screen_access")), 30000));
    new UiScrollable(new UiSelector().scrollable(true)).scrollToEnd(20);
    UiObject2 row =
        device.wait(Until.findObject(By.res(context.getPackageName(), "advanced_settings")), 10000);
    assertNotNull("Advanced control row missing after loading settings", row);
    // Navigation is idempotent. Resolve a live node after asynchronous readiness renders.
    long until = SystemClock.elapsedRealtime() + 15000;
    while (device.findObject(By.res(context.getPackageName(), "advanced_status")) == null
        && SystemClock.elapsedRealtime() < until) {
      android.view.accessibility.AccessibilityNodeInfo root =
          inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
              .getRootInActiveWindow();
      if (root != null)
        for (android.view.accessibility.AccessibilityNodeInfo node :
            root.findAccessibilityNodeInfosByViewId(
                context.getPackageName() + ":id/advanced_settings")) {
          if (node.isVisibleToUser())
            node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
        }
      Thread.sleep(200);
    }
    assertNotNull(
        "Advanced page did not open",
        device.findObject(By.res(context.getPackageName(), "advanced_status")));
  }

  @After
  public void saveUi() throws Exception {
    if (device != null)
      device.dumpWindowHierarchy(new File(context.getNoBackupFilesDir(), "advanced-test-ui.xml"));
  }

  void beginSetup() throws Exception {
    scrollTo("Set up advanced control");
    click("Set up advanced control");
    UiObject2 confirm = device.wait(Until.findObject(By.res("android", "button1")), 5000);
    assertNotNull("Setup confirmation", confirm);
    confirm.click();
    await("Service did not start", () -> AdvancedControl.running());
  }

  void openWirelessPage() throws Exception {
    context.startActivity(
        new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    device.waitForIdle();
    scrollTo("Wireless debugging");
    click("Wireless debugging");
    Thread.sleep(800);
    device.waitForIdle();
  }

  UiObject2 wirelessToggle() {
    UiObject2 toggle = device.findObject(By.res("com.android.settings", "switch_widget"));
    if (toggle == null) toggle = device.findObject(By.res("android", "switch_widget"));
    if (toggle == null) toggle = device.findObject(By.clazz("android.widget.Switch"));
    assertNotNull("Wireless debugging switch", toggle);
    return toggle;
  }

  UiObject2 openPairingDialog() throws Exception {
    // Native user-visible switch; no settings-provider writes from the harness.
    UiObject2 toggle = wirelessToggle();
    if (!toggle.isChecked()) toggle.click();
    long approvalDeadline = SystemClock.elapsedRealtime() + 45000;
    BySelector codeSelector = By.pkg("com.android.settings").text(Pattern.compile("[0-9]{6}"));
    while (SystemClock.elapsedRealtime() < approvalDeadline) {
      UiObject2 code = device.findObject(codeSelector);
      if (code != null) return code;
      UiObject2 trust =
          device.findObject(By.pkg("com.android.systemui").res("android:id/alwaysUse"));
      if (trust != null) {
        if (!trust.isChecked()) clickNativeId("com.android.systemui", "android:id/alwaysUse");
        clickNativeId("com.android.systemui", "android:id/button1");
      }
      // System UI can show the trust dialog after Settings has enabled the row.
      // Recheck both windows if the approval intercepted the pairing tap.
      UiObject2 pairing =
          device.findObject(By.pkg("com.android.settings").text("Pair device with pairing code"));
      if (pairing != null && pairing.isEnabled()) {
        try {
          pairing.click();
        } catch (StaleObjectException ignored) {
          // Resolve the row from the new Settings window on the next pass.
        }
        code = device.wait(Until.findObject(codeSelector), 2000);
        if (code != null) return code;
      } else {
        Thread.sleep(200);
      }
    }
    throw new AssertionError("Native pairing dialog did not open after wireless debugging approval");
  }

  void pairUsingPhoneUi() throws Exception {
    openWirelessPage();
    UiObject2 codeView = openPairingDialog();
    String code = codeView.getText();
    assertNotNull("Pairing code must be read on the phone", code);
    // Deliver exactly the notification RemoteInput path, without sending the secret to the host.
    NotificationManager notifications = context.getSystemService(NotificationManager.class);
    PendingIntent reply = null;
    RemoteInput[] fields = null;
    for (android.service.notification.StatusBarNotification n :
        notifications.getActiveNotifications()) {
      if (n.getId() == 47) {
        for (Notification.Action action : n.getNotification().actions) {
          if (action.getRemoteInputs() != null) {
            reply = action.actionIntent;
            fields = action.getRemoteInputs();
          }
        }
      }
    }
    assertNotNull("Pairing notification", reply);
    Intent fill = new Intent();
    Bundle answers = new Bundle();
    answers.putCharSequence("code", code);
    RemoteInput.addResultsToIntent(fields, fill, answers);
    reply.send(context, 0, fill);
    code = null;
    await("App did not authenticate a shell helper", () -> AdvancedControl.ready());
  }

  String clientTlsFingerprint() throws Exception {
    try (Identity owner = new Identity(context, Store.epoch)) {
      java.security.PrivateKey key = owner.getPrivateKey();
      java.security.cert.Certificate certificate = owner.getCertificate();
      Class<?> pairType = Class.forName("io.github.muntashirakon.adb.KeyPair");
      java.lang.reflect.Constructor<?> constructor =
          pairType.getDeclaredConstructor(
              java.security.PrivateKey.class, java.security.cert.Certificate.class);
      constructor.setAccessible(true);
      Object pair = constructor.newInstance(key, certificate);
      java.lang.reflect.Method factory =
          Class.forName("io.github.muntashirakon.adb.SslUtils")
              .getDeclaredMethod("getSslContext", pairType);
      factory.setAccessible(true);
      javax.net.ssl.SSLContext tls = (javax.net.ssl.SSLContext) factory.invoke(null, pair);
      try (LocalDiscovery discovery = new LocalDiscovery(context, "_adb-tls-connect._tcp.");
          java.net.Socket transport = new java.net.Socket()) {
        int port = discovery.await(12);
        transport.connect(new java.net.InetSocketAddress("127.0.0.1", port), 5000);
        transport.setSoTimeout(8000);
        // ADB starts in its packet protocol, then upgrades with STLS. Use the
        // exact library builders; only the bounded, empty STLS header is read here.
        Class<?> protocol = Class.forName("io.github.muntashirakon.adb.AdbProtocol");
        java.lang.reflect.Method connect = protocol.getDeclaredMethod("generateConnect", int.class);
        connect.setAccessible(true);
        transport
            .getOutputStream()
            .write((byte[]) connect.invoke(null, android.os.Build.VERSION.SDK_INT));
        transport.getOutputStream().flush();
        byte[] header = new byte[24];
        new java.io.DataInputStream(transport.getInputStream()).readFully(header);
        java.nio.ByteBuffer message =
            java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        assertEquals("ADB did not offer STLS", 0x534c5453, message.getInt(0));
        assertEquals("Unexpected STLS payload", 0, message.getInt(12));
        java.lang.reflect.Method upgrade = protocol.getDeclaredMethod("generateStls");
        upgrade.setAccessible(true);
        transport.getOutputStream().write((byte[]) upgrade.invoke(null));
        transport.getOutputStream().flush();
        // A fresh logical peer name bypasses resumption without altering the
        // library's cached credentials. No DNS lookup occurs on this connected socket.
        String peer = "identity-" + java.util.UUID.randomUUID() + ".localhost";
        try (javax.net.ssl.SSLSocket socket =
            (javax.net.ssl.SSLSocket)
                tls.getSocketFactory().createSocket(transport, peer, port, true)) {
          socket.setSoTimeout(8000);
          socket.startHandshake();
          java.security.cert.Certificate[] sent = socket.getSession().getLocalCertificates();
          assertNotNull("TLS client certificate missing", sent);
          assertTrue("TLS client certificate missing", sent.length > 0);
          byte[] digest =
              java.security.MessageDigest.getInstance("SHA-256")
                  .digest(sent[0].getPublicKey().getEncoded());
          StringBuilder result = new StringBuilder();
          for (byte value : digest)
            result.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
          return result.toString();
        }
      }
    }
  }

  @Test
  public void setupOnPhone() throws Exception {
    Configurator.getInstance()
        .setUiAutomationFlags(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
    device = UiDevice.getInstance(inst);
    device.wakeUp();
    device.pressHome();
    device.waitForIdle();
    assertFalse("No implicit start", AdvancedControl.running());
    assertFalse("Initially unpaired", AdvancedControl.paired(context));
    advancedPage();
    NotificationManager manager = context.getSystemService(NotificationManager.class);
    if (!manager.areNotificationsEnabled()) {
      scrollTo("Allow setup notifications");
      click("Allow setup notifications");
      UiObject2 allow =
          device.wait(
              Until.findObject(
                  By.res("com.android.permissioncontroller", "permission_allow_button")),
              5000);
      assertNotNull("Native notification permission", allow);
      clickNativeId(
          "com.android.permissioncontroller",
          "com.android.permissioncontroller:id/permission_allow_button");
      await("Notification consent did not complete", () -> manager.areNotificationsEnabled());
    }
    beginSetup();
    if (Settings.Global.getInt(
            context.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
        == 0) {
      context.startActivity(
          new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      device.waitForIdle();
      scrollTo("Build number");
      for (int i = 0;
          i < 12
              && Settings.Global.getInt(
                      context.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
                  == 0;
          i++) {
        // Toasts temporarily replace the active accessibility root. Resolve
        // each fresh row, and finish on the actual OS setting rather than a tap count.
        click("Build number");
        Thread.sleep(300);
      }
      assertEquals(
          "Native Developer options setup did not complete",
          1,
          Settings.Global.getInt(
              context.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0));
    }
    pairUsingPhoneUi();
    assertEquals(2000, Store.capability.uid);
    assertTrue(
        context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
            == android.content.pm.PackageManager.PERMISSION_GRANTED);
    Bundle forged = new Bundle();
    forged.putString("token", Store.capability.token);
    forged.putInt("port", Store.capability.port);
    try {
      context
          .getContentResolver()
          .call(
              android.net.Uri.parse("content://" + context.getPackageName() + ".bootstrap"),
              "attest",
              null,
              forged);
      fail("App UID must not attest as shell");
    } catch (SecurityException expected) {
    }
    // Input validation exercises the real helper, never a desktop shell input command.
    context.startActivity(
        new Intent(context, ProtectedFixture.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    await(
        "Protected fixture did not show",
        () -> ProtectedFixture.x > 0 && ProtectedFixture.focused && ProtectedFixture.drawn);
    device.waitForIdle();
    inst.waitForIdleSync();
    int before = ProtectedFixture.count;
    JSONObject packet =
        new JSONObject()
            .put("owner", "acceptance")
            .put("sequence", 0)
            .put("scene", 1)
            .put("gesture", 1)
            .put("duration", 50)
            .put(
                "contacts",
                new org.json.JSONArray()
                    .put(
                        new JSONObject()
                            .put("id", 0)
                            .put("held", false)
                            .put(
                                "path",
                                new org.json.JSONArray()
                                    .put(
                                        new org.json.JSONArray()
                                            .put(ProtectedFixture.x)
                                            .put(ProtectedFixture.y)))));
    AdvancedControl.touch(context, packet);
    await("Protected counter did not receive input", () -> ProtectedFixture.count == before + 1);
    int afterTap = ProtectedFixture.count;
    JSONObject held = new JSONObject(packet.toString()).put("owner", "held-pointers");
    org.json.JSONArray heldContacts = held.getJSONArray("contacts");
    JSONObject firstHeld = heldContacts.getJSONObject(0).put("held", true).put("id", 1000000);
    org.json.JSONArray samples = new org.json.JSONArray();
    for (int i = 0; i < 24; i++) samples.put(firstHeld.getJSONArray("path").getJSONArray(0));
    firstHeld.put("path", samples);
    for (int i = 1; i < 10; i++)
      heldContacts.put(new JSONObject(firstHeld.toString()).put("id", 1000000 - i));
    AdvancedControl.touch(context, held);
    Thread.sleep(1100);
    assertEquals(
        "Expired held input must cancel without a click", afterTap, ProtectedFixture.count);
    try {
      AdvancedControl.touch(context, new JSONObject(held.toString()).put("sequence", 1));
      fail("Expired contact continuation must be refused");
    } catch (java.io.IOException | SecurityException expected) {
    }
    AdvancedControl.touch(context, new JSONObject(packet.toString()).put("owner", "after-cancel"));
    await("Fresh input after cancellation failed", () -> ProtectedFixture.count == afterTap + 1);
    byte[] identity =
        Files.readAllBytes(new File(context.getNoBackupFilesDir(), "advanced-identity").toPath());
    assertFalse(
        "Private identity must be wrapped",
        new String(identity, java.nio.charset.StandardCharsets.UTF_8).contains("certificate"));
    advancedPage();
    assertFalse(
        "Paired Start/Stop remains remotely accessible",
        dev.remoteaccess.app.control.LocalSettingsProtection.INSTANCE.getBlocked());
    for (int i = 0; i < 18; i++) {
      UiObject2 setup = device.findObject(By.res(context.getPackageName(), "advanced_setup"));
      if (setup != null) {
        setup.click();
        break;
      }
      device.swipe(
          device.getDisplayWidth() / 2,
          device.getDisplayHeight() * 4 / 5,
          device.getDisplayWidth() / 2,
          device.getDisplayHeight() / 3,
          20);
    }
    await(
        "Pairing configuration must remain protected",
        () -> dev.remoteaccess.app.control.LocalSettingsProtection.INSTANCE.getBlocked());
    device.pressBack();
    await(
        "Runtime controls remained protected",
        () -> !dev.remoteaccess.app.control.LocalSettingsProtection.INSTANCE.getBlocked());
    Store.Capability stopped = Store.capability;
    scrollTo("Stop advanced control");
    click("Stop advanced control");
    await(
        "Stop did not revoke readiness",
        () -> !AdvancedControl.ready() && !AdvancedControl.running());
    assertTrue(AdvancedControl.paired(context));
    await(
        "Stopped helper is still accepting authenticated input",
        () -> {
          try {
            Broker.call(stopped, new JSONObject().put("op", "ping"));
            return false;
          } catch (Exception expected) {
            return true;
          }
        });

    String original = Store.prefs(context).getString("identity", "");
    assertFalse("Original identity missing", original.isEmpty());
    // Local Forget intentionally leaves Android's old authorization intact.
    // Observe the next wire certificate so an old, still-authorized key cannot
    // make Ready alone hide a stale client context.
    AdvancedControl.forget(context);
    assertFalse("Forget retained local pairing", AdvancedControl.paired(context));
    // The app process stays alive throughout: libadb's old singleton is present.
    advancedPage();
    beginSetup();
    pairUsingPhoneUi();
    assertFalse(
        "Setup reused the forgotten identity",
        original.equals(Store.prefs(context).getString("identity", "")));
    assertEquals(2000, Store.capability.uid);
    assertTrue(
        "ADB TLS reused a forgotten identity",
        Store.prefs(context).getString("identity", "").equals(clientTlsFingerprint()));
    AdvancedControl.stop(context);
    await(
        "Repaired setup did not stop",
        () -> !AdvancedControl.running() && !AdvancedControl.ready());
  }

  @Test
  public void holdForProcessDeath() throws Exception {
    assertTrue("Setup must already be paired", AdvancedControl.paired(context));
    inst.startActivitySync(
        new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    AdvancedControl.start(context);
    await("Restart did not authenticate a helper", () -> AdvancedControl.ready());
    // No capability or key leaves the phone. The owned runner can only observe
    // this loopback endpoint closing after abruptly killing the app process.
    Files.write(
        new File(context.getNoBackupFilesDir(), "advanced-process-death.json").toPath(),
        new JSONObject()
            .put("port", Store.capability.port)
            .put("pid", Store.capability.pid)
            .toString()
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    Thread.sleep(90000);
    fail("Owned runner did not terminate the process-death fixture");
  }

  @Test
  public void staleStartCannotPublishReadiness() throws Exception {
    Store.begin("first");
    Store.Capability first = Store.install(32123, "test-only", "first");
    first.uid = 2000;
    first.pid = 1;
    Store.markReady("first");
    assertTrue(AdvancedControl.ready());
    Store.cancel();
    assertFalse(AdvancedControl.ready());
    try {
      Store.markReady("first");
      fail("Cancelled start revived readiness");
    } catch (java.io.IOException expected) {
    }
    Store.end("first");
    Store.begin("replacement");
    try {
      Store.install(32124, "test-only", "first");
      fail("Stale bootstrap replaced current capability");
    } catch (java.io.IOException expected) {
    }
    Store.Capability replacement = Store.install(32125, "test-only", "replacement");
    replacement.uid = 2000;
    replacement.pid = 2;
    try {
      Store.markReady("first");
      fail("Stale completion revived readiness");
    } catch (java.io.IOException expected) {
    }
    assertFalse(AdvancedControl.ready());
    assertNull(Store.end("first"));
    assertTrue(Store.running);
    Store.markReady("replacement");
    assertTrue(AdvancedControl.ready());
    assertSame(replacement, Store.end("replacement"));
    assertFalse(AdvancedControl.ready());
  }

  @Test
  public void pairingPrimitive() throws Exception {
    byte[] own = "adb pair client\u0000".getBytes(java.nio.charset.StandardCharsets.UTF_8),
        peer = "adb pair server\u0000".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    io.github.muntashirakon.crypto.spake2.Spake2Context alice =
        new io.github.muntashirakon.crypto.spake2.Spake2Context(
            io.github.muntashirakon.crypto.spake2.Spake2Role.Alice, own, peer);
    io.github.muntashirakon.crypto.spake2.Spake2Context bob =
        new io.github.muntashirakon.crypto.spake2.Spake2Context(
            io.github.muntashirakon.crypto.spake2.Spake2Role.Bob, peer, own);
    try {
      byte[] password = new byte[70];
      new java.security.SecureRandom().nextBytes(password);
      byte[] a = alice.generateMessage(password), b = bob.generateMessage(password);
      assertArrayEquals(alice.processMessage(b), bob.processMessage(a));
      try {
        alice.generateMessage(password);
        fail("Must reject reuse");
      } catch (IllegalStateException expected) {
      }
    } finally {
      alice.destroy();
      bob.destroy();
    }
  }
}

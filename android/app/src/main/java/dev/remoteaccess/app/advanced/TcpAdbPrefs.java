// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.content.Context;
import android.content.SharedPreferences;

/** Credential-encrypted local preferences for TCP ADB (:5555) arming and gating. */
public final class TcpAdbPrefs {
  public static final String PREFS_NAME = "tcp_adb_prefs";
  public static final String KEY_AUTO_ARM = "auto_arm";
  public static final String KEY_REMOTE_ALLOWED = "remote_allowed";
  public static final String KEY_ARMED_BY_APP = "armed_by_app";
  public static final String KEY_PORT = "port";
  public static final int DEFAULT_PORT = 5555;
  public static final int MIN_PORT = 1024;
  public static final int MAX_PORT = 65535;

  private TcpAdbPrefs() {}

  static SharedPreferences prefs(Context context) {
    Context app = context.getApplicationContext();
    Context target = app != null ? app : context;
    return target.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
  }

  public static boolean isValidPort(int port) {
    return port >= MIN_PORT && port <= MAX_PORT;
  }

  public static int normalizePort(int port) {
    return isValidPort(port) ? port : DEFAULT_PORT;
  }

  public static boolean autoArm(SharedPreferences prefs) {
    return prefs.getBoolean(KEY_AUTO_ARM, false);
  }

  public static boolean autoArm(Context context) {
    return autoArm(prefs(context));
  }

  public static void setAutoArm(SharedPreferences prefs, boolean enabled) {
    prefs.edit().putBoolean(KEY_AUTO_ARM, enabled).apply();
  }

  public static void setAutoArm(Context context, boolean enabled) {
    setAutoArm(prefs(context), enabled);
  }

  public static boolean remoteAllowed(SharedPreferences prefs) {
    return prefs.getBoolean(KEY_REMOTE_ALLOWED, false);
  }

  public static boolean remoteAllowed(Context context) {
    return remoteAllowed(prefs(context));
  }

  public static void setRemoteAllowed(SharedPreferences prefs, boolean enabled) {
    prefs.edit().putBoolean(KEY_REMOTE_ALLOWED, enabled).apply();
  }

  public static void setRemoteAllowed(Context context, boolean enabled) {
    setRemoteAllowed(prefs(context), enabled);
  }

  public static boolean armedByApp(SharedPreferences prefs) {
    return prefs.getBoolean(KEY_ARMED_BY_APP, false);
  }

  public static boolean armedByApp(Context context) {
    return armedByApp(prefs(context));
  }

  public static void setArmedByApp(SharedPreferences prefs, boolean armed) {
    prefs.edit().putBoolean(KEY_ARMED_BY_APP, armed).apply();
  }

  public static void setArmedByApp(Context context, boolean armed) {
    setArmedByApp(prefs(context), armed);
  }

  public static int port(SharedPreferences prefs) {
    return normalizePort(prefs.getInt(KEY_PORT, DEFAULT_PORT));
  }

  public static int port(Context context) {
    return port(prefs(context));
  }

  public static void setPort(SharedPreferences prefs, int port) {
    if (!isValidPort(port)) {
      throw new IllegalArgumentException("TCP ADB port out of range: " + port);
    }
    prefs.edit().putInt(KEY_PORT, port).apply();
  }

  public static void setPort(Context context, int port) {
    setPort(prefs(context), port);
  }

  public static void clear(SharedPreferences prefs) {
    prefs.edit().clear().apply();
  }

  public static void clear(Context context) {
    clear(prefs(context));
  }
}

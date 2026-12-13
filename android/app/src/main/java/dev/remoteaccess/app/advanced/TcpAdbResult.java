// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

/** Structured wire/local result for TCP ADB status, arm, and disarm operations. */
public final class TcpAdbResult {
  public static final String REASON_OK = "ok";
  public static final String REASON_DISABLED = "disabled";
  public static final String REASON_NOT_PAIRED = "not_paired";
  public static final String REASON_WIFI_REQUIRED = "wifi_required";
  public static final String REASON_BUSY = "busy";
  public static final String REASON_LOCKED = "locked";
  public static final String REASON_FAILED = "failed";
  public static final String REASON_UNSUPPORTED = "unsupported";
  public static final int MAX_STATE_LENGTH = 160;

  public static final Set<String> VALID_REASONS =
      Collections.unmodifiableSet(
          new HashSet<>(
              Arrays.asList(
                  REASON_OK,
                  REASON_DISABLED,
                  REASON_NOT_PAIRED,
                  REASON_WIFI_REQUIRED,
                  REASON_BUSY,
                  REASON_LOCKED,
                  REASON_FAILED,
                  REASON_UNSUPPORTED)));

  public final boolean ok;
  public final boolean armed;
  public final int port;
  public final boolean allowed;
  public final boolean paired;
  public final boolean autoArm;
  public final String state;
  public final String reason;

  public TcpAdbResult(
      boolean ok,
      boolean armed,
      int port,
      boolean allowed,
      boolean paired,
      boolean autoArm,
      String state,
      String reason) {
    if (reason == null || !VALID_REASONS.contains(reason)) {
      throw new IllegalArgumentException("Invalid TCP ADB reason: " + reason);
    }
    String clean = state == null ? "" : state.trim();
    if (clean.length() > MAX_STATE_LENGTH) {
      clean = clean.substring(0, MAX_STATE_LENGTH);
    }
    this.ok = ok;
    this.armed = armed;
    this.port = port;
    this.allowed = allowed;
    this.paired = paired;
    this.autoArm = autoArm;
    this.state = clean;
    this.reason = reason;
  }

  public JSONObject toJson() throws JSONException {
    return new JSONObject()
        .put("ok", ok)
        .put("armed", armed)
        .put("port", port)
        .put("allowed", allowed)
        .put("paired", paired)
        .put("autoArm", autoArm)
        .put("state", state)
        .put("reason", reason);
  }
}

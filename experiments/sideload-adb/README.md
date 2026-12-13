# Personal Sideload TCP ADB Armer (`-PsideloadAdb=true`)

Opt-in personal debug overlay for YepControl that installs side-by-side as
`com.yepcontrol.app.sideload` (**YepControl ADB**), leaving Play Store
`com.yepcontrol.app` and release builds untouched.

## Capabilities

- Reuses YepControl's phone-local `libadb-android` Wireless debugging pairing
  and `WRITE_SECURE_SETTINGS` grant.
- Adds **Arm TCP ADB (:5555)** on **Settings → Advanced control** and a
  **Quick Settings tile** (`Arm ADB :5555`) that toggles `adb_wifi_enabled`,
  connects to loopback `_adb-tls-connect._tcp.`, sends `tcpip:5555`, and
  verifies `127.0.0.1:5555` is listening.
- Requires an active Wi-Fi connection (Android OS constraint for Wireless
  debugging) while arming; once `:5555` is armed, `adbd` survives switching
  Wi-Fi off onto cellular Tailscale until the next reboot.

## Build and install

```bash
cd android
./gradlew :app:assembleDebug -PsideloadAdb=true
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

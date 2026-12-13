package dev.remoteaccess.app

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import androidx.work.Data
import dev.remoteaccess.app.advanced.AdvancedControl
import dev.remoteaccess.app.advanced.TcpAdbArmer
import dev.remoteaccess.app.advanced.TcpAdbAutoArmWorker

/** Opt-in setup repair and TCP ADB re-arm after credential-protected storage unlocks; never a boot unlock. */
class RestartRecovery : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action
        if (action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED) ||
            !context.getSystemService(UserManager::class.java).isUserUnlocked
        ) {
            return
        }
        val restoreSetup = restoreSetupEnabled(context)
        val tcpAdbAutoArm =
            action == Intent.ACTION_BOOT_COMPLETED &&
                TcpAdbArmer.autoArmEnabled(context) &&
                AdvancedControl.paired(context)
        if (!restoreSetup && !tcpAdbAutoArm) {
            return
        }
        val pending = goAsync()
        HostRuntime.io.execute {
            try {
                if (restoreSetup) {
                    HostStore.get(context).load().record(
                        if (action == Intent.ACTION_BOOT_COMPLETED) "Setup restored after restart" else "Setup restored after update",
                    )
                    // WorkManager owns bounded work beyond this broadcast. No socket/foreground service starts here.
                    WakeSupport.enqueue(context, Data.EMPTY, registration = true)
                    WakeSupport.preferences(context).save { putLong("lastRestartRecovery", System.currentTimeMillis()) }
                }
                if (tcpAdbAutoArm) {
                    TcpAdbAutoArmWorker.enqueue(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val KEY_RESTORE_SETUP = "restart_recovery_restore_setup"

        private fun component(context: Context) = ComponentName(context, RestartRecovery::class.java)

        private fun componentEnabled(context: Context) =
            context.packageManager.getComponentEnabledSetting(component(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED

        @JvmStatic
        fun restoreSetupEnabled(context: Context): Boolean {
            val prefs = WakeSupport.preferences(context)
            if (!prefs.contains(KEY_RESTORE_SETUP)) {
                val legacy = componentEnabled(context)
                prefs.save { putBoolean(KEY_RESTORE_SETUP, legacy) }
                return legacy
            }
            return prefs.getBoolean(KEY_RESTORE_SETUP, false)
        }

        @JvmStatic
        fun enabled(context: Context) = restoreSetupEnabled(context)

        @JvmStatic
        fun setEnabled(
            context: Context,
            enabled: Boolean,
        ) {
            WakeSupport.preferences(context).save { putBoolean(KEY_RESTORE_SETUP, enabled) }
            syncReceiver(context)
        }

        @JvmStatic
        fun syncReceiver(context: Context) {
            val shouldEnable = restoreSetupEnabled(context) || TcpAdbArmer.autoArmEnabled(context)
            context.packageManager.setComponentEnabledSetting(
                component(context),
                if (shouldEnable) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP or if (Build.VERSION.SDK_INT >= 33) PackageManager.SYNCHRONOUS else 0,
            )
        }
    }
}

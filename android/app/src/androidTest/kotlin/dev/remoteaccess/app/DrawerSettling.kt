package dev.remoteaccess.app

import android.os.SystemClock
import android.view.View
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage

/**
 * Wait for the navigation drawer to finish sliding. DrawerLayout treats a finger that lands
 * mid-slide as catching the drawer and consumes the gesture, so a row tapped as soon as it is
 * visible, or a page scrolled as soon as it renders, can silently do nothing on a slow emulator.
 */
fun awaitDrawer(open: Boolean) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val deadline = SystemClock.elapsedRealtime() + 10000
    while (SystemClock.elapsedRealtime() < deadline) {
        var settled = false
        instrumentation.runOnMainSync {
            val row =
                ActivityLifecycleMonitorRegistry
                    .getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<MainActivity>()
                    .firstOrNull()
                    ?.findViewById<View>(R.id.open_home)
            val drawer = generateSequence(row?.parent) { it.parent }.filterIsInstance<DrawerLayout>().firstOrNull()
            settled = drawer != null &&
                if (open) drawer.isDrawerOpen(GravityCompat.START) else !drawer.isDrawerVisible(GravityCompat.START)
        }
        if (settled) return
        Thread.sleep(50)
    }
    error("Navigation drawer did not finish ${if (open) "opening" else "closing"}")
}

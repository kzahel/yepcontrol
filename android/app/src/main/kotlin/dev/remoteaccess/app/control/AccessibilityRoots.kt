package dev.remoteaccess.app.control

import android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION

/** Resolves an owned root. The caller must recycle a returned root. */
internal class AccessibilityRoots<Root>(
    private val activeRoot: () -> Root?,
    private val isVisible: (Root) -> Boolean,
    private val windowId: (Root) -> Int,
    private val recycle: (Root) -> Unit,
) {
    data class Window<Root>(
        val id: Int,
        val type: Int,
        val layer: Int,
        val root: () -> Root?,
    )

    fun select(
        expectedWindow: Int? = null,
        windows: () -> List<Window<Root>>,
    ): AccessibilityResult<Root> =
        accessibilityResult {
            val active = activeRoot()
            var invisible = false

            fun visibleRoot(
                root: Root?,
                expected: Int?,
            ): Root? {
                if (root == null) return null
                var keep = false
                try {
                    if (expected != null && windowId(root) != expected) return null
                    keep = isVisible(root)
                    if (!keep) invisible = true
                    return if (keep) root else null
                } finally {
                    if (!keep) recycle(root)
                }
            }

            visibleRoot(active, expectedWindow)?.let { return@accessibilityResult AccessibilityResult.Available(it) }
            // Android layers increase with z-order. Break ties by ascending window ID.
            for (window in windows()
                .filter { it.type == TYPE_APPLICATION && (expectedWindow == null || it.id == expectedWindow) }
                .sortedWith(compareByDescending<Window<Root>> { it.layer }.thenBy { it.id })) {
                val root = visibleRoot(window.root(), window.id) ?: continue
                return@accessibilityResult AccessibilityResult.Available(root)
            }
            if (invisible) AccessibilityRefusal.ROOT_NOT_VISIBLE else AccessibilityRefusal.NO_ACTIVE_WINDOW
        }
}

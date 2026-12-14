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
        val focused: Boolean,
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
                candidateWindow: Int?,
            ): Root? {
                if (root == null) return null
                var keep = false
                try {
                    if (candidateWindow != null && windowId(root) != candidateWindow) return null
                    keep = isVisible(root)
                    if (!keep) invisible = true
                    return if (keep) root else null
                } finally {
                    if (!keep) recycle(root)
                }
            }

            fun checkObservedWindow(root: Root): AccessibilityResult<Root> {
                var accepted = false
                try {
                    accepted = expectedWindow == null || windowId(root) == expectedWindow
                    return if (accepted) AccessibilityResult.Available(root) else AccessibilityRefusal.WINDOW_CHANGED
                } finally {
                    if (!accepted) recycle(root)
                }
            }

            visibleRoot(active, null)?.let { return@accessibilityResult checkObservedWindow(it) }
            // Android layers increase with z-order. Break ties by focus, then by ascending window ID.
            for (window in windows()
                .filter { it.type == TYPE_APPLICATION }
                .sortedWith(compareByDescending<Window<Root>> { it.layer }.thenByDescending { it.focused }.thenBy { it.id })) {
                val root = visibleRoot(window.root(), window.id) ?: continue
                return@accessibilityResult checkObservedWindow(root)
            }
            if (invisible) AccessibilityRefusal.ROOT_NOT_VISIBLE else AccessibilityRefusal.NO_ACTIVE_WINDOW
        }
}

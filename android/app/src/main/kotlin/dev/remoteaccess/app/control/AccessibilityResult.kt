package dev.remoteaccess.app.control

internal sealed interface AccessibilityResult<out T> {
    data class Available<T>(
        val value: T,
    ) : AccessibilityResult<T>
}

internal enum class AccessibilityRefusal(
    val cause: String,
) : AccessibilityResult<Nothing> {
    NO_ACTIVE_WINDOW("no_active_window"),
    ROOT_NOT_VISIBLE("root_not_visible"),
    WINDOW_CHANGED("window_changed"),
    EMPTY_TREE("empty_tree"),
    PAYLOAD_TOO_LARGE("payload_too_large"),
    POLICY_BLOCKED("policy_blocked"),
    EXCEPTION("exception"),
}

internal const val MAX_SNAPSHOT_PAYLOAD_BYTES = 524276

internal inline fun <T> accessibilityResult(block: () -> AccessibilityResult<T>): AccessibilityResult<T> =
    try {
        block()
    } catch (_: Exception) {
        AccessibilityRefusal.EXCEPTION
    }

internal fun snapshotRefusal(
    visibleNodes: Int,
    payloadBytes: Int = 0,
): AccessibilityRefusal? =
    when {
        visibleNodes == 0 -> AccessibilityRefusal.EMPTY_TREE
        payloadBytes > MAX_SNAPSHOT_PAYLOAD_BYTES -> AccessibilityRefusal.PAYLOAD_TOO_LARGE
        else -> null
    }

internal fun AccessibilityRefusal.diagnostic(query: Boolean): String = "op=${if (query) "query" else "snapshot"} cause=$cause"

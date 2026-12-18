package app.olauncher.pro

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import app.olauncher.R

/**
 * Detects YouTube Shorts and Instagram Reels via AccessibilityService view IDs
 * and performs a Back action when short-video blocking is enabled.
 */
object ShortVideoBlocker {

    private const val YT_PACKAGE = "com.google.android.youtube"
    private const val YT_REVANCED_PACKAGE = "app.revanced.android.youtube"
    private const val IG_PACKAGE = "com.instagram.android"

    private const val ACTION_COOLDOWN_MS = 1_500L
    private const val TOAST_COOLDOWN_MS = 4_000L

    private val YT_SHORT_IDS = listOf(
        "reel_recycler",
        "reel_watch_fragment_root",
        "reel_player_page_container",
        "shorts_player_container",
    )

    private val IG_REEL_IDS = listOf(
        "clips_viewer_view_pager",
        "clips_swipe_refresh_container",
        "clips_video_container",
    )

    private val SUPPORTED_PACKAGES = setOf(YT_PACKAGE, YT_REVANCED_PACKAGE, IG_PACKAGE)

    @Volatile
    private var lastActionMs = 0L

    @Volatile
    private var lastToastMs = 0L

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun viewIdsForPackage(packageName: String): List<String> = when (packageName) {
        YT_PACKAGE, YT_REVANCED_PACKAGE -> YT_SHORT_IDS.map { "$packageName:id/$it" }
        IG_PACKAGE -> IG_REEL_IDS.map { "$packageName:id/$it" }
        else -> emptyList()
    }

    fun isShortVideoViewId(packageName: String, viewId: String): Boolean =
        viewIdsForPackage(packageName).contains(viewId)

    fun onAccessibilityEvent(service: AccessibilityService, event: AccessibilityEvent) {
        if (!ProPrefs.isShortVideoBlockingActive(service.applicationContext)) return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg !in SUPPORTED_PACKAGES) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastActionMs < ACTION_COOLDOWN_MS) return

        val root = service.rootInActiveWindow ?: return
        val ids = viewIdsForPackage(pkg)
        val found = try {
            ids.any { id ->
                val nodes = root.findAccessibilityNodeInfosByViewId(id)
                nodes != null && nodes.any { it.isVisibleToUser }
            }
        } catch (_: Exception) {
            false
        }

        if (found) {
            lastActionMs = now
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            if (now - lastToastMs >= TOAST_COOLDOWN_MS) {
                lastToastMs = now
                mainHandler.post {
                    Toast.makeText(
                        service.applicationContext,
                        R.string.pro_short_video_blocked,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}

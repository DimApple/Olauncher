package app.olauncher.helper

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.pro.ShortVideoBlocker

class MyAccessibilityService : AccessibilityService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onServiceConnected() {
        Prefs(applicationContext).lockModeOn = true
        super.onServiceConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        try {
            when (event.eventType) {
                AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                    val source: AccessibilityNodeInfo = event.source ?: return
                    if (source.className != "android.widget.FrameLayout") return

                    when (source.contentDescription) {
                        getString(R.string.lock_layout_description) -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                        }
                        // Home button for recents feature disabled
                        // getString(R.string.recents_layout_description) -> {
                        //     performGlobalAction(GLOBAL_ACTION_RECENTS)
                        // }
                    }
                }

                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                    ShortVideoBlocker.onAccessibilityEvent(this, event)
                }
            }
        } catch (e: Exception) {
            return
        }
    }

    override fun onInterrupt() {

    }
}
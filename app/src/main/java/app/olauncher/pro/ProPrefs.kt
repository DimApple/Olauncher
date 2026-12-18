package app.olauncher.pro

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Preferences for the "Pro" features of this fork.
 * Kept in a separate file from [app.olauncher.data.Prefs] so the fork stays easy to rebase on upstream.
 * Every feature is OFF by default, so the launcher behaves like stock Olauncher until enabled.
 */
class ProPrefs(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("app.olauncher.pro", Context.MODE_PRIVATE)

    // ---------- Interrupt apps ----------
    var interruptEnabled: Boolean
        get() = prefs.getBoolean(INTERRUPT_ENABLED, false)
        set(value) = prefs.edit { putBoolean(INTERRUPT_ENABLED, value) }

    var interruptApps: Set<String>
        get() = prefs.getStringSet(INTERRUPT_APPS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit { putStringSet(INTERRUPT_APPS, value) }

    var interruptSeconds: Int
        get() = prefs.getInt(INTERRUPT_SECONDS, 7)
        set(value) = prefs.edit { putInt(INTERRUPT_SECONDS, value) }

    var interruptAskReason: Boolean
        get() = prefs.getBoolean(INTERRUPT_ASK_REASON, true)
        set(value) = prefs.edit { putBoolean(INTERRUPT_ASK_REASON, value) }

    fun isInterruptApp(packageName: String) = interruptEnabled && interruptApps.contains(packageName)

    /** Increments and returns today's open count for [packageName]. */
    fun incrementOpenCount(packageName: String): Int {
        val key = "$OPEN_COUNT_PREFIX${todayKey()}_$packageName"
        val count = prefs.getInt(key, 0) + 1
        prefs.edit { putInt(key, count) }
        return count
    }

    fun openCountToday(packageName: String): Int =
        prefs.getInt("$OPEN_COUNT_PREFIX${todayKey()}_$packageName", 0)

    private fun todayKey(): String {
        val c = java.util.Calendar.getInstance()
        return "${c.get(java.util.Calendar.YEAR)}${c.get(java.util.Calendar.DAY_OF_YEAR)}"
    }

    // ---------- Gestures ----------
    var swipeLeftAction: String
        get() = prefs.getString(SWIPE_LEFT_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(SWIPE_LEFT_ACTION, value) }

    var swipeRightAction: String
        get() = prefs.getString(SWIPE_RIGHT_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(SWIPE_RIGHT_ACTION, value) }

    var swipeUpAction: String
        get() = prefs.getString(SWIPE_UP_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(SWIPE_UP_ACTION, value) }

    var swipeDownAction: String
        get() = prefs.getString(SWIPE_DOWN_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(SWIPE_DOWN_ACTION, value) }

    var doubleTapAction: String
        get() = prefs.getString(DOUBLE_TAP_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(DOUBLE_TAP_ACTION, value) }

    var twoFingerSwipeUpAction: String
        get() = prefs.getString(TWO_FINGER_SWIPE_UP_ACTION, GestureAction.NONE.name) ?: GestureAction.NONE.name
        set(value) = prefs.edit { putString(TWO_FINGER_SWIPE_UP_ACTION, value) }

    var twoFingerSwipeDownAction: String
        get() = prefs.getString(TWO_FINGER_SWIPE_DOWN_ACTION, GestureAction.NONE.name) ?: GestureAction.NONE.name
        set(value) = prefs.edit { putString(TWO_FINGER_SWIPE_DOWN_ACTION, value) }

    var clockTapAction: String
        get() = prefs.getString(CLOCK_TAP_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(CLOCK_TAP_ACTION, value) }

    var dateTapAction: String
        get() = prefs.getString(DATE_TAP_ACTION, GestureAction.DEFAULT.name) ?: GestureAction.DEFAULT.name
        set(value) = prefs.edit { putString(DATE_TAP_ACTION, value) }

    fun setGestureApp(gestureKey: String, label: String, packageName: String, activityClassName: String?, user: String) {
        val obj = FolderApp(label, packageName, activityClassName, user).toJson()
        prefs.edit { putString("$GESTURE_APP_PREFIX$gestureKey", obj.toString()) }
    }

    fun getGestureApp(gestureKey: String): FolderApp? {
        val raw = prefs.getString("$GESTURE_APP_PREFIX$gestureKey", null) ?: return null
        return runCatching { FolderApp.fromJson(JSONObject(raw)) }.getOrNull()
    }

    fun clearGestureApp(gestureKey: String) {
        prefs.edit { remove("$GESTURE_APP_PREFIX$gestureKey") }
    }

    fun customGestureCount(): Int {
        var count = 0
        if (swipeLeftAction != GestureAction.DEFAULT.name) count++
        if (swipeRightAction != GestureAction.DEFAULT.name) count++
        if (swipeUpAction != GestureAction.DEFAULT.name) count++
        if (swipeDownAction != GestureAction.DEFAULT.name) count++
        if (doubleTapAction != GestureAction.DEFAULT.name) count++
        if (twoFingerSwipeUpAction != GestureAction.NONE.name) count++
        if (twoFingerSwipeDownAction != GestureAction.NONE.name) count++
        if (clockTapAction != GestureAction.DEFAULT.name) count++
        if (dateTapAction != GestureAction.DEFAULT.name) count++
        return count
    }

    // ---------- Weather ----------
    var weatherEnabled: Boolean
        get() = prefs.getBoolean(WEATHER_ENABLED, false)
        set(value) = prefs.edit { putBoolean(WEATHER_ENABLED, value) }

    var weatherCity: String
        get() = prefs.getString(WEATHER_CITY, "") ?: ""
        set(value) = prefs.edit { putString(WEATHER_CITY, value) }

    var weatherLat: Float
        get() = prefs.getFloat(WEATHER_LAT, Float.NaN)
        set(value) = prefs.edit { putFloat(WEATHER_LAT, value) }

    var weatherLon: Float
        get() = prefs.getFloat(WEATHER_LON, Float.NaN)
        set(value) = prefs.edit { putFloat(WEATHER_LON, value) }

    var weatherFahrenheit: Boolean
        get() = prefs.getBoolean(WEATHER_FAHRENHEIT, false)
        set(value) = prefs.edit { putBoolean(WEATHER_FAHRENHEIT, value) }

    var weatherCache: String
        get() = prefs.getString(WEATHER_CACHE, "") ?: ""
        set(value) = prefs.edit { putString(WEATHER_CACHE, value) }

    var weatherCacheTime: Long
        get() = prefs.getLong(WEATHER_CACHE_TIME, 0L)
        set(value) = prefs.edit { putLong(WEATHER_CACHE_TIME, value) }

    // ---------- Fonts ----------
    var fontFamily: String
        get() = prefs.getString(FONT_FAMILY, FontOption.DEFAULT.name) ?: FontOption.DEFAULT.name
        set(value) = prefs.edit { putString(FONT_FAMILY, value) }

    // ---------- Icons ----------
    /** 0 = off, 1 = monochrome, 2 = original colours */
    var iconMode: Int
        get() = prefs.getInt(ICON_MODE, ICONS_OFF)
        set(value) = prefs.edit { putInt(ICON_MODE, value) }

    // ---------- Short video blocker ----------
    var blockShortVideos: Boolean
        get() = prefs.getBoolean(BLOCK_SHORT_VIDEOS, false)
        set(value) {
            prefs.edit { putBoolean(BLOCK_SHORT_VIDEOS, value) }
            syncShortVideoMarker(value)
        }

    private fun syncShortVideoMarker(enabled: Boolean) {
        try {
            val marker = File(appContext.filesDir, BLOCK_SHORTS_MARKER)
            if (enabled) marker.createNewFile() else marker.delete()
        } catch (_: Exception) {
        }
    }

    // ---------- Widgets ----------
    var widgetIds: List<Int>
        get() = (prefs.getString(WIDGET_IDS, "") ?: "")
            .split(',').mapNotNull { it.trim().toIntOrNull() }
        set(value) = prefs.edit { putString(WIDGET_IDS, value.joinToString(",")) }

    fun widgetHeightDp(id: Int): Int = prefs.getInt("$WIDGET_HEIGHT_PREFIX$id", 0)
    fun setWidgetHeightDp(id: Int, dp: Int) = prefs.edit { putInt("$WIDGET_HEIGHT_PREFIX$id", dp) }

    // ---------- Notes & tasks ----------
    var notesText: String
        get() = prefs.getString(NOTES_TEXT, "") ?: ""
        set(value) = prefs.edit { putString(NOTES_TEXT, value) }

    var tasks: List<Task>
        get() = try {
            val arr = JSONArray(prefs.getString(TASKS, "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Task(o.getLong("id"), o.getString("text"), o.optBoolean("done", false))
            }
        } catch (e: Exception) {
            emptyList()
        }
        set(value) {
            val arr = JSONArray()
            value.forEach { arr.put(JSONObject().put("id", it.id).put("text", it.text).put("done", it.done)) }
            prefs.edit { putString(TASKS, arr.toString()) }
        }

    // ---------- Folders ----------
    var folders: List<Folder>
        get() = try {
            val arr = JSONArray(prefs.getString(FOLDERS, "[]"))
            (0 until arr.length()).map { Folder.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
        set(value) {
            val arr = JSONArray()
            value.forEach { arr.put(it.toJson()) }
            prefs.edit { putString(FOLDERS, arr.toString()) }
        }

    data class Task(val id: Long, val text: String, val done: Boolean)

    companion object {
        const val ICONS_OFF = 0
        const val ICONS_MONO = 1
        const val ICONS_COLOR = 2

        const val SWIPE_LEFT_ACTION = "SWIPE_LEFT_ACTION"
        const val SWIPE_RIGHT_ACTION = "SWIPE_RIGHT_ACTION"
        const val SWIPE_UP_ACTION = "SWIPE_UP_ACTION"
        const val SWIPE_DOWN_ACTION = "SWIPE_DOWN_ACTION"
        const val DOUBLE_TAP_ACTION = "DOUBLE_TAP_ACTION"
        const val TWO_FINGER_SWIPE_UP_ACTION = "TWO_FINGER_SWIPE_UP_ACTION"
        const val TWO_FINGER_SWIPE_DOWN_ACTION = "TWO_FINGER_SWIPE_DOWN_ACTION"
        const val CLOCK_TAP_ACTION = "CLOCK_TAP_ACTION"
        const val DATE_TAP_ACTION = "DATE_TAP_ACTION"

        private const val BLOCK_SHORTS_MARKER = "block_short_videos.enabled"

        /**
         * Cross-process check used by [app.olauncher.helper.MyAccessibilityService], which runs
         * in `:serviceProcess` and therefore cannot rely on SharedPreferences cache invalidation.
         */
        fun isShortVideoBlockingActive(context: Context): Boolean =
            File(context.applicationContext.filesDir, BLOCK_SHORTS_MARKER).exists()

        private const val INTERRUPT_ENABLED = "INTERRUPT_ENABLED"
        private const val INTERRUPT_APPS = "INTERRUPT_APPS"
        private const val INTERRUPT_SECONDS = "INTERRUPT_SECONDS"
        private const val INTERRUPT_ASK_REASON = "INTERRUPT_ASK_REASON"
        private const val OPEN_COUNT_PREFIX = "OPEN_COUNT_"
        private const val GESTURE_APP_PREFIX = "GESTURE_APP_"
        private const val WEATHER_ENABLED = "WEATHER_ENABLED"
        private const val WEATHER_CITY = "WEATHER_CITY"
        private const val WEATHER_LAT = "WEATHER_LAT"
        private const val WEATHER_LON = "WEATHER_LON"
        private const val WEATHER_FAHRENHEIT = "WEATHER_FAHRENHEIT"
        private const val WEATHER_CACHE = "WEATHER_CACHE"
        private const val WEATHER_CACHE_TIME = "WEATHER_CACHE_TIME"
        private const val FONT_FAMILY = "FONT_FAMILY"
        private const val ICON_MODE = "ICON_MODE"
        private const val BLOCK_SHORT_VIDEOS = "BLOCK_SHORT_VIDEOS"
        private const val WIDGET_IDS = "WIDGET_IDS"
        private const val WIDGET_HEIGHT_PREFIX = "WIDGET_HEIGHT_"
        private const val NOTES_TEXT = "NOTES_TEXT"
        private const val TASKS = "TASKS"
        private const val FOLDERS = "FOLDERS"
    }
}

/** Actions that can be bound to home screen gestures. DEFAULT keeps stock Olauncher behaviour. */
enum class GestureAction {
    DEFAULT, APP, NOTES, WIDGETS, APP_DRAWER, NOTIFICATIONS, LOCK, NONE
}

/** Font choices. Bundled fonts live in res/font, the rest are system font families. */
enum class FontOption(val label: String) {
    DEFAULT("Default (light)"),
    SANS("Sans serif"),
    SERIF("Serif"),
    MONO("Monospace"),
    CONDENSED("Condensed"),
    CASUAL("Casual"),
    CURSIVE("Cursive"),
    INTER("Inter"),
    JETBRAINS_MONO("JetBrains Mono"),
    LORA("Lora"),
}

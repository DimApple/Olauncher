package app.olauncher.pro

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.UserHandle
import android.util.LruCache
import android.view.Gravity
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.olauncher.R
import app.olauncher.data.Prefs

/** Custom font support. */
object ProFonts {

    fun option(context: Context): FontOption =
        runCatching { FontOption.valueOf(ProPrefs(context).fontFamily) }.getOrDefault(FontOption.DEFAULT)

    /** Theme overlay that sets ?attr/mainFontFamily, or null to keep the stock font. */
    fun themeOverlay(option: FontOption): Int? = when (option) {
        FontOption.DEFAULT -> null
        FontOption.SANS -> R.style.ProFont_Sans
        FontOption.SERIF -> R.style.ProFont_Serif
        FontOption.MONO -> R.style.ProFont_Mono
        FontOption.CONDENSED -> R.style.ProFont_Condensed
        FontOption.CASUAL -> R.style.ProFont_Casual
        FontOption.CURSIVE -> R.style.ProFont_Cursive
        FontOption.INTER -> R.style.ProFont_Inter
        FontOption.JETBRAINS_MONO -> R.style.ProFont_JetBrainsMono
        FontOption.LORA -> R.style.ProFont_Lora
    }

    /** Typeface for views that hardcode their font (clock, date, weather). Null = leave unchanged. */
    fun typeface(context: Context): Typeface? {
        val base = when (option(context)) {
            FontOption.DEFAULT -> return null
            FontOption.SANS -> Typeface.create("sans-serif", Typeface.NORMAL)
            FontOption.SERIF -> Typeface.create("serif", Typeface.NORMAL)
            FontOption.MONO -> Typeface.create("monospace", Typeface.NORMAL)
            FontOption.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            FontOption.CASUAL -> Typeface.create("casual", Typeface.NORMAL)
            FontOption.CURSIVE -> Typeface.create("cursive", Typeface.NORMAL)
            FontOption.INTER -> safeFont(context, R.font.inter)
            FontOption.JETBRAINS_MONO -> safeFont(context, R.font.jetbrains_mono)
            FontOption.LORA -> safeFont(context, R.font.lora)
        } ?: return null
        return if (Prefs(context).boldFont) Typeface.create(base, Typeface.BOLD) else base
    }

    fun apply(context: Context, vararg views: TextView) {
        val tf = typeface(context) ?: return
        views.forEach { it.typeface = tf }
    }

    private fun safeFont(context: Context, id: Int): Typeface? =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull()
}

/** Optional app icons next to app names. */
object ProIcons {

    private val cache = object : LruCache<String, Drawable>(200) {}

    private val monoFilter by lazy {
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    }

    fun clearCache() = cache.evictAll()

    /**
     * Sets (or clears) a compound drawable on [textView] with the app icon,
     * respecting the user's icon mode and the view's horizontal alignment.
     */
    fun bind(
        textView: TextView,
        packageName: String,
        activityClassName: String?,
        user: UserHandle?,
    ) {
        val context = textView.context
        val mode = ProPrefs(context).iconMode
        if (mode == ProPrefs.ICONS_OFF || packageName.isEmpty()) {
            textView.setCompoundDrawablesRelative(null, null, null, null)
            return
        }
        val icon = load(context, packageName, activityClassName, user, mode)
        applyDrawable(textView, icon)
    }

    /** Shows a tinted folder icon when icons are enabled, respecting alignment. */
    fun bindFolderIcon(textView: TextView) {
        val context = textView.context
        val mode = ProPrefs(context).iconMode
        if (mode == ProPrefs.ICONS_OFF) {
            textView.setCompoundDrawablesRelative(null, null, null, null)
            return
        }
        val icon = ContextCompat.getDrawable(context, R.drawable.ic_pro_folder)?.mutate()
        if (icon != null) {
            icon.setTint(textView.currentTextColor)
            if (mode == ProPrefs.ICONS_MONO) icon.alpha = 200
        }
        applyDrawable(textView, icon)
    }

    private fun applyDrawable(textView: TextView, icon: Drawable?) {
        if (icon == null) {
            textView.setCompoundDrawablesRelative(null, null, null, null)
            return
        }
        val size = (textView.textSize * 1.1f).toInt()
        icon.setBounds(0, 0, size, size)
        textView.compoundDrawablePadding = (textView.textSize * 0.5f).toInt()
        val horiz = Gravity.getAbsoluteGravity(textView.gravity, textView.layoutDirection) and Gravity.HORIZONTAL_GRAVITY_MASK
        val isRtl = textView.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
        val isEnd = if (isRtl) horiz == Gravity.LEFT else horiz == Gravity.RIGHT
        if (isEnd) {
            textView.setCompoundDrawablesRelative(null, null, icon, null)
        } else {
            textView.setCompoundDrawablesRelative(icon, null, null, null)
        }
    }

    private fun load(
        context: Context,
        packageName: String,
        activityClassName: String?,
        user: UserHandle?,
        mode: Int,
    ): Drawable? {
        val key = "$packageName|$activityClassName|$user"
        val base = cache.get(key) ?: try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            val handle = user ?: android.os.Process.myUserHandle()
            val activities = launcherApps.getActivityList(packageName, handle)
            val info = activities.firstOrNull {
                activityClassName != null && it.componentName == ComponentName(packageName, activityClassName)
            } ?: activities.firstOrNull()
            val raw = info?.getBadgedIcon(0) ?: context.packageManager.getApplicationIcon(packageName)
            val cloned = raw.constantState?.newDrawable(context.resources)?.mutate() ?: raw
            cache.put(key, cloned)
            cloned
        } catch (e: Exception) {
            return null
        }
        val copy = base.constantState?.newDrawable(context.resources)?.mutate() ?: return null
        if (mode == ProPrefs.ICONS_MONO) {
            copy.colorFilter = monoFilter
            copy.alpha = 200
        }
        return copy
    }
}

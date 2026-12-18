package app.olauncher.pro

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.showToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Dialog helpers for configuring Pro features from [app.olauncher.ui.SettingsFragment]. */
object ProSettingsDialogs {

    fun showInterruptDialog(
        context: Context,
        installedApps: List<AppModel.App>,
        onUpdated: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        val enabled = proPrefs.interruptEnabled
        val secondsOptions = listOf(3, 5, 7, 10, 15)
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_interrupt),
            actionText = context.getString(R.string.pro_done),
            neutralText = context.getString(if (enabled) R.string.pro_interrupt_disable else R.string.pro_interrupt_enable),
            onNeutral = {
                proPrefs.interruptEnabled = !enabled
                onUpdated()
            },
        ) { container, dialog ->
            container.addView(dialogRow(
                container.context,
                context.getString(R.string.pro_interrupt_choose_apps, proPrefs.interruptApps.size)
            ) {
                dialog.dismiss()
                showInterruptAppsPicker(context, installedApps) {
                    onUpdated()
                    showInterruptDialog(context, installedApps, onUpdated)
                }
            })
            container.addView(dialogRow(
                container.context,
                context.getString(R.string.pro_interrupt_countdown, proPrefs.interruptSeconds)
            ) {
                val idx = secondsOptions.indexOf(proPrefs.interruptSeconds)
                val next = secondsOptions[(idx + 1) % secondsOptions.size]
                proPrefs.interruptSeconds = next
                dialog.dismiss()
                onUpdated()
                showInterruptDialog(context, installedApps, onUpdated)
            })
            container.addView(dialogRow(
                container.context,
                context.getString(
                    if (proPrefs.interruptAskReason) R.string.pro_interrupt_ask_reason_on
                    else R.string.pro_interrupt_ask_reason_off
                )
            ) {
                proPrefs.interruptAskReason = !proPrefs.interruptAskReason
                dialog.dismiss()
                onUpdated()
                showInterruptDialog(context, installedApps, onUpdated)
            })
        }
    }

    private fun showInterruptAppsPicker(
        context: Context,
        installedApps: List<AppModel.App>,
        onSaved: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        val selected = proPrefs.interruptApps.toMutableSet()
        val sorted = installedApps.distinctBy { it.appPackage }.sortedBy { it.appLabel.lowercase() }
        val primary = context.getColorFromAttr(R.attr.primaryColor)
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_interrupt),
            actionText = context.getString(R.string.pro_save),
            neutralText = context.getString(R.string.pro_cancel),
            onAction = {
                proPrefs.interruptApps = selected
                if (selected.isNotEmpty()) proPrefs.interruptEnabled = true
                onSaved()
            },
        ) { container, _ ->
            sorted.forEach { app ->
                val cb = CheckBox(container.context).apply {
                    text = app.appLabel
                    isChecked = selected.contains(app.appPackage)
                    setTextColor(primary)
                    buttonTintList = android.content.res.ColorStateList.valueOf(primary)
                    textSize = 16f
                    ProFonts.apply(container.context, this)
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selected.add(app.appPackage) else selected.remove(app.appPackage)
                    }
                }
                container.addView(cb)
            }
        }
    }

    fun showWeatherDialog(
        context: Context,
        scope: CoroutineScope,
        onUpdated: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        val enabled = proPrefs.weatherEnabled
        val primary = context.getColorFromAttr(R.attr.primaryColor)
        val input = EditText(context).apply {
            setText(proPrefs.weatherCity)
            hint = context.getString(R.string.pro_weather_city_hint)
            setTextColor(primary)
            setHintTextColor(context.getColorFromAttr(R.attr.primaryColorTrans50))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            maxLines = 1
            ProFonts.apply(context, this)
        }
        val statusText = TextView(context).apply {
            text = proPrefs.weatherCity.ifBlank { context.getString(R.string.pro_weather_no_city) }
            setTextColor(primary)
            alpha = 0.7f
            textSize = 14f
            ProFonts.apply(context, this)
        }
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_weather),
            actionText = context.getString(R.string.pro_done),
            neutralText = context.getString(if (enabled) R.string.pro_weather_disable else R.string.pro_weather_enable),
            onNeutral = {
                proPrefs.weatherEnabled = !enabled
                onUpdated()
            },
        ) { container, dialog ->
            container.addView(statusText)
            val row = LinearLayout(container.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val top = (8 * container.context.resources.displayMetrics.density).toInt()
                setPadding(0, top, 0, top)
                addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(dialogRow(container.context, context.getString(R.string.pro_search)) {
                    val query = input.text?.toString()?.trim().orEmpty()
                    if (query.isEmpty()) return@dialogRow
                    statusText.text = context.getString(R.string.pro_weather_searching)
                    scope.launch {
                        val results = runCatching { WeatherRepository.searchCity(query) }.getOrNull()
                        if (results == null) {
                            statusText.text = context.getString(R.string.pro_weather_search_error)
                        } else if (results.isEmpty()) {
                            statusText.text = context.getString(R.string.pro_weather_not_found)
                        } else if (results.size == 1) {
                            applyCity(context, proPrefs, results[0])
                            dialog.dismiss()
                            onUpdated()
                        } else {
                            dialog.dismiss()
                            showCityPicker(context, proPrefs, results) {
                                onUpdated()
                            }
                        }
                    }
                })
            }
            container.addView(row)
            container.addView(dialogRow(
                container.context,
                context.getString(if (proPrefs.weatherFahrenheit) R.string.pro_weather_unit_f else R.string.pro_weather_unit_c)
            ) {
                proPrefs.weatherFahrenheit = !proPrefs.weatherFahrenheit
                proPrefs.weatherCache = ""
                proPrefs.weatherCacheTime = 0L
                dialog.dismiss()
                onUpdated()
                showWeatherDialog(context, scope, onUpdated)
            })
        }
    }

    private fun applyCity(context: Context, proPrefs: ProPrefs, city: WeatherRepository.GeoResult) {
        proPrefs.weatherCity = city.displayName
        proPrefs.weatherLat = city.lat.toFloat()
        proPrefs.weatherLon = city.lon.toFloat()
        proPrefs.weatherEnabled = true
        proPrefs.weatherCache = ""
        proPrefs.weatherCacheTime = 0L
        context.showToast(context.getString(R.string.pro_weather_city_set, city.name))
    }

    private fun showCityPicker(
        context: Context,
        proPrefs: ProPrefs,
        results: List<WeatherRepository.GeoResult>,
        onChosen: () -> Unit,
    ) {
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_weather_pick_city),
            actionText = context.getString(R.string.pro_cancel),
        ) { container, dialog ->
            results.forEach { city ->
                container.addView(dialogRow(container.context, city.displayName) {
                    applyCity(context, proPrefs, city)
                    dialog.dismiss()
                    onChosen()
                })
            }
        }
    }

    private data class GestureEntry(
        val key: String,
        val labelRes: Int,
        val get: (ProPrefs) -> String,
        val set: (ProPrefs, String) -> Unit,
    )

    private val GESTURES = listOf(
        GestureEntry(ProPrefs.SWIPE_LEFT_ACTION, R.string.pro_gesture_swipe_left, { it.swipeLeftAction }, { p, v -> p.swipeLeftAction = v }),
        GestureEntry(ProPrefs.SWIPE_RIGHT_ACTION, R.string.pro_gesture_swipe_right, { it.swipeRightAction }, { p, v -> p.swipeRightAction = v }),
        GestureEntry(ProPrefs.SWIPE_UP_ACTION, R.string.pro_gesture_swipe_up, { it.swipeUpAction }, { p, v -> p.swipeUpAction = v }),
        GestureEntry(ProPrefs.SWIPE_DOWN_ACTION, R.string.pro_gesture_swipe_down, { it.swipeDownAction }, { p, v -> p.swipeDownAction = v }),
        GestureEntry(ProPrefs.DOUBLE_TAP_ACTION, R.string.pro_gesture_double_tap, { it.doubleTapAction }, { p, v -> p.doubleTapAction = v }),
        GestureEntry(ProPrefs.TWO_FINGER_SWIPE_UP_ACTION, R.string.pro_gesture_two_finger_up, { it.twoFingerSwipeUpAction }, { p, v -> p.twoFingerSwipeUpAction = v }),
        GestureEntry(ProPrefs.TWO_FINGER_SWIPE_DOWN_ACTION, R.string.pro_gesture_two_finger_down, { it.twoFingerSwipeDownAction }, { p, v -> p.twoFingerSwipeDownAction = v }),
        GestureEntry(ProPrefs.CLOCK_TAP_ACTION, R.string.pro_gesture_clock_tap, { it.clockTapAction }, { p, v -> p.clockTapAction = v }),
        GestureEntry(ProPrefs.DATE_TAP_ACTION, R.string.pro_gesture_date_tap, { it.dateTapAction }, { p, v -> p.dateTapAction = v }),
    )

    fun gestureActionLabel(context: Context, proPrefs: ProPrefs, key: String, value: String): String {
        val action = runCatching { GestureAction.valueOf(value) }.getOrDefault(GestureAction.DEFAULT)
        return when (action) {
            GestureAction.DEFAULT -> context.getString(R.string.pro_gesture_action_default)
            GestureAction.APP -> proPrefs.getGestureApp(key)?.label ?: context.getString(R.string.pro_gesture_action_app)
            GestureAction.NOTES -> context.getString(R.string.pro_gesture_action_notes)
            GestureAction.WIDGETS -> context.getString(R.string.pro_gesture_action_widgets)
            GestureAction.APP_DRAWER -> context.getString(R.string.pro_gesture_action_app_drawer)
            GestureAction.NOTIFICATIONS -> context.getString(R.string.pro_gesture_action_notifications)
            GestureAction.LOCK -> context.getString(R.string.pro_gesture_action_lock)
            GestureAction.NONE -> context.getString(R.string.pro_gesture_action_none)
        }
    }

    fun showGesturesDialog(
        context: Context,
        installedApps: List<AppModel.App>,
        onUpdated: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_gestures),
            actionText = context.getString(R.string.pro_done),
        ) { container, dialog ->
            GESTURES.forEach { entry ->
                val summary = gestureActionLabel(context, proPrefs, entry.key, entry.get(proPrefs))
                container.addView(dialogRow(container.context, "${context.getString(entry.labelRes)}: $summary") {
                    dialog.dismiss()
                    showGestureActionPicker(context, entry, installedApps) {
                        onUpdated()
                        showGesturesDialog(context, installedApps, onUpdated)
                    }
                })
            }
        }
    }

    private fun showGestureActionPicker(
        context: Context,
        entry: GestureEntry,
        installedApps: List<AppModel.App>,
        onPicked: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        showProDialog(
            context = context,
            title = context.getString(entry.labelRes),
            actionText = context.getString(R.string.pro_cancel),
        ) { container, dialog ->
            GestureAction.entries.forEach { action ->
                val label = when (action) {
                    GestureAction.DEFAULT -> context.getString(R.string.pro_gesture_action_default)
                    GestureAction.APP -> context.getString(R.string.pro_gesture_action_app)
                    GestureAction.NOTES -> context.getString(R.string.pro_gesture_action_notes)
                    GestureAction.WIDGETS -> context.getString(R.string.pro_gesture_action_widgets)
                    GestureAction.APP_DRAWER -> context.getString(R.string.pro_gesture_action_app_drawer)
                    GestureAction.NOTIFICATIONS -> context.getString(R.string.pro_gesture_action_notifications)
                    GestureAction.LOCK -> context.getString(R.string.pro_gesture_action_lock)
                    GestureAction.NONE -> context.getString(R.string.pro_gesture_action_none)
                }
                container.addView(dialogRow(container.context, label) {
                    dialog.dismiss()
                    if (action == GestureAction.APP) {
                        showGestureAppPicker(context, entry, installedApps, onPicked)
                    } else {
                        entry.set(proPrefs, action.name)
                        proPrefs.clearGestureApp(entry.key)
                        onPicked()
                    }
                })
            }
        }
    }

    private fun showGestureAppPicker(
        context: Context,
        entry: GestureEntry,
        installedApps: List<AppModel.App>,
        onPicked: () -> Unit,
    ) {
        val proPrefs = ProPrefs(context)
        val sorted = installedApps.sortedBy { it.appLabel.lowercase() }
        showProDialog(
            context = context,
            title = context.getString(R.string.pro_gestures_pick_app),
            actionText = context.getString(R.string.pro_cancel),
        ) { container, dialog ->
            sorted.forEach { app ->
                container.addView(dialogRow(container.context, app.appLabel) {
                    proPrefs.setGestureApp(
                        entry.key,
                        app.appLabel,
                        app.appPackage,
                        app.activityClassName,
                        app.user.toString(),
                    )
                    entry.set(proPrefs, GestureAction.APP.name)
                    dialog.dismiss()
                    onPicked()
                })
            }
        }
    }
}

package app.olauncher.pro

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.databinding.FragmentWidgetsBinding
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.showToast
import app.olauncher.ui.BaseFragment

/**
 * Hosts user-selected Android home screen widgets via [AppWidgetHost].
 * Supports adding (with in-app picker + bind + configure), reordering, resizing and removing widgets.
 */
class WidgetsFragment : BaseFragment() {

    private var _binding: FragmentWidgetsBinding? = null
    private val binding get() = _binding!!

    private lateinit var proPrefs: ProPrefs
    private lateinit var viewModel: MainViewModel
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var editMode = false
    private var pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private val bindWidgetLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.suppressBackToHome = false
            val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                ?: pendingWidgetId
            if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val info = appWidgetManager.getAppWidgetInfo(widgetId)
                if (info == null) {
                    safeDeleteWidgetId(widgetId)
                } else {
                    finishOrConfigureWidget(widgetId, info)
                }
            } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                safeDeleteWidgetId(widgetId)
            }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentWidgetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val appCtx = requireContext().applicationContext
        proPrefs = ProPrefs(appCtx)
        viewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
        appWidgetManager = AppWidgetManager.getInstance(appCtx)
        appWidgetHost = AppWidgetHost(appCtx, HOST_ID)

        ProFonts.apply(requireContext(), binding.widgetsTitle, binding.widgetsEditBtn, binding.widgetsAddBtn, binding.widgetsEmpty)

        binding.widgetsClose.setOnClickListener { findNavController().popBackStack() }
        binding.widgetsAddBtn.setOnClickListener { showWidgetPicker() }
        binding.widgetsEditBtn.setOnClickListener {
            editMode = !editMode
            binding.widgetsEditBtn.setText(if (editMode) R.string.pro_done else R.string.pro_edit)
            renderWidgets()
        }

        viewModel.widgetConfigureResult.observe(viewLifecycleOwner) { (resultCode, returnedId) ->
            val widgetId = if (returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) returnedId else pendingWidgetId
            if (resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                saveWidgetId(widgetId)
            } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                safeDeleteWidgetId(widgetId)
            }
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        }

        renderWidgets()
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        runCatching { appWidgetHost.stopListening() }
        super.onStop()
    }

    override fun onDestroyView() {
        viewModel.suppressBackToHome = false
        super.onDestroyView()
        _binding = null
    }

    private fun showWidgetPicker() {
        val ctx = requireContext()
        val pm = ctx.packageManager
        val providers = runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())
        if (providers.isEmpty()) {
            ctx.showToast(getString(R.string.pro_widgets_none_available))
            return
        }
        val labeled = providers.mapNotNull { info ->
            val providerPkg = info.provider?.packageName ?: return@mapNotNull null
            val appLabel = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(providerPkg, 0)).toString()
            }.getOrDefault(providerPkg)
            val widgetLabel = runCatching { info.loadLabel(pm) }.getOrDefault(providerPkg)
            Triple(info, appLabel, widgetLabel)
        }.sortedWith(compareBy({ it.second.lowercase() }, { it.third.lowercase() }))

        showProDialog(
            context = ctx,
            title = getString(R.string.pro_widgets_pick_title),
            actionText = getString(R.string.pro_cancel),
        ) { container, dialog ->
            labeled.forEach { (info, appLabel, widgetLabel) ->
                val title = if (widgetLabel.equals(appLabel, ignoreCase = true)) {
                    appLabel
                } else {
                    "$appLabel — $widgetLabel"
                }
                container.addView(dialogRow(container.context, title) {
                    dialog.dismiss()
                    bindOrRequestWidget(info)
                })
            }
        }
    }

    private fun bindOrRequestWidget(info: AppWidgetProviderInfo) {
        val widgetId = runCatching { appWidgetHost.allocateAppWidgetId() }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            requireContext().showToast(getString(R.string.pro_widgets_add_failed))
            return
        }
        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, null)
        }.getOrDefault(false)

        if (bound) {
            finishOrConfigureWidget(widgetId, info)
            return
        }

        pendingWidgetId = widgetId
        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        }
        viewModel.suppressBackToHome = true
        try {
            bindWidgetLauncher.launch(bindIntent)
        } catch (_: Exception) {
            viewModel.suppressBackToHome = false
            safeDeleteWidgetId(widgetId)
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            requireContext().showToast(getString(R.string.pro_widgets_add_failed))
        }
    }

    private fun finishOrConfigureWidget(widgetId: Int, info: AppWidgetProviderInfo) {
        if (info.configure != null) {
            pendingWidgetId = widgetId
            viewModel.suppressBackToHome = true
            try {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    requireActivity(),
                    widgetId,
                    0,
                    Constants.REQUEST_CODE_CONFIGURE_WIDGET,
                    null,
                )
            } catch (_: ActivityNotFoundException) {
                viewModel.suppressBackToHome = false
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                saveWidgetId(widgetId)
            } catch (_: SecurityException) {
                viewModel.suppressBackToHome = false
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                saveWidgetId(widgetId)
            }
        } else {
            saveWidgetId(widgetId)
        }
    }

    private fun saveWidgetId(widgetId: Int) {
        val current = proPrefs.widgetIds.toMutableList()
        if (!current.contains(widgetId)) {
            current.add(widgetId)
            proPrefs.widgetIds = current
        }
        requireContext().showToast(getString(R.string.pro_widgets_added))
        renderWidgets()
    }

    private fun safeDeleteWidgetId(widgetId: Int) {
        runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
    }

    private fun renderWidgets() {
        val container = binding.widgetsContainer
        container.removeAllViews()
        val ctx = requireContext()
        val appCtx = ctx.applicationContext
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val savedIds = proPrefs.widgetIds
        val validIds = mutableListOf<Int>()
        for (id in savedIds) {
            if (appWidgetManager.getAppWidgetInfo(id) != null) {
                validIds.add(id)
            } else {
                safeDeleteWidgetId(id)
            }
        }
        if (validIds.size != savedIds.size) {
            proPrefs.widgetIds = validIds
        }

        binding.widgetsEmpty.isVisible = validIds.isEmpty()
        binding.widgetsScroll.isVisible = validIds.isNotEmpty()
        binding.widgetsEditBtn.isVisible = validIds.isNotEmpty()

        val screenWidthDp = (resources.displayMetrics.widthPixels / density).toInt() - 48
        val primary = ctx.getColorFromAttr(R.attr.primaryColor)

        validIds.forEachIndexed { index, widgetId ->
            val info = appWidgetManager.getAppWidgetInfo(widgetId) ?: return@forEachIndexed
            val defaultHeightDp = (info.minHeight / density).toInt().coerceIn(MIN_HEIGHT_DP, 320)
            val heightDp = proPrefs.widgetHeightDp(widgetId).takeIf { it > 0 } ?: defaultHeightDp

            val wrapper = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.rounded_rect_shade_color)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(12) }
            }

            if (editMode) {
                val bar = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), 0, dp(4), dp(6))
                }

                fun ctrl(label: String, enabled: Boolean = true, onClick: () -> Unit) = TextView(ctx).apply {
                    text = label
                    setTextColor(primary)
                    textSize = 16f
                    alpha = if (enabled) 1f else 0.3f
                    isEnabled = enabled
                    setPadding(dp(12), dp(4), dp(12), dp(4))
                    setOnClickListener { onClick() }
                }

                bar.addView(ctrl(getString(R.string.pro_widgets_smaller), heightDp > MIN_HEIGHT_DP) {
                    proPrefs.setWidgetHeightDp(widgetId, (heightDp - HEIGHT_STEP_DP).coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
                    renderWidgets()
                })
                bar.addView(TextView(ctx).apply {
                    text = getString(R.string.pro_widgets_height_dp, heightDp)
                    setTextColor(primary)
                    textSize = 13f
                    alpha = 0.7f
                })
                bar.addView(ctrl(getString(R.string.pro_widgets_larger), heightDp < MAX_HEIGHT_DP) {
                    proPrefs.setWidgetHeightDp(widgetId, (heightDp + HEIGHT_STEP_DP).coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
                    renderWidgets()
                })
                bar.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
                bar.addView(ctrl(getString(R.string.pro_widgets_move_up), index > 0) {
                    swapWidgets(index, index - 1)
                })
                bar.addView(ctrl(getString(R.string.pro_widgets_move_down), index < validIds.lastIndex) {
                    swapWidgets(index, index + 1)
                })
                bar.addView(ctrl("×") {
                    removeWidget(widgetId)
                })
                wrapper.addView(bar)
            }

            val hostHolder = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp))
            }
            val hostView = runCatching { appWidgetHost.createView(appCtx, widgetId, info) }.getOrNull()
            if (hostView != null) {
                hostView.setAppWidget(widgetId, info)
                @Suppress("DEPRECATION")
                runCatching {
                    hostView.updateAppWidgetSize(null, screenWidthDp, heightDp, screenWidthDp, heightDp)
                }
                hostHolder.addView(
                    hostView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                )
            }
            wrapper.addView(hostHolder)
            container.addView(wrapper)
        }
    }

    private fun swapWidgets(from: Int, to: Int) {
        val list = proPrefs.widgetIds.toMutableList()
        if (from !in list.indices || to !in list.indices) return
        val tmp = list[from]
        list[from] = list[to]
        list[to] = tmp
        proPrefs.widgetIds = list
        renderWidgets()
    }

    private fun removeWidget(widgetId: Int) {
        safeDeleteWidgetId(widgetId)
        proPrefs.widgetIds = proPrefs.widgetIds.filterNot { it == widgetId }
        requireContext().showToast(getString(R.string.pro_widgets_removed))
        renderWidgets()
    }

    companion object {
        const val HOST_ID = 1024
        private const val MIN_HEIGHT_DP = 80
        private const val MAX_HEIGHT_DP = 600
        private const val HEIGHT_STEP_DP = 40
    }
}

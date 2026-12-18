package app.olauncher.pro

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import app.olauncher.R
import app.olauncher.data.AppModel
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogBaseBinding
import app.olauncher.helper.OlDialog
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.getUserHandleFromString
import app.olauncher.helper.isPackageInstalled
import app.olauncher.helper.showToast
import java.util.UUID

/** Assigns [folder] to home screen slot [slot] (1..8), bumping homeAppsNum if needed. */
fun assignFolderToHomeSlot(prefs: Prefs, slot: Int, folder: Folder) {
    if (slot !in 1..8) return
    val pkg = Folder.makePackage(folder.id)
    when (slot) {
        1 -> { prefs.appName1 = folder.name; prefs.appPackage1 = pkg; prefs.appActivityClassName1 = ""; prefs.appUser1 = ""; prefs.isShortcut1 = false; prefs.shortcutId1 = "" }
        2 -> { prefs.appName2 = folder.name; prefs.appPackage2 = pkg; prefs.appActivityClassName2 = ""; prefs.appUser2 = ""; prefs.isShortcut2 = false; prefs.shortcutId2 = "" }
        3 -> { prefs.appName3 = folder.name; prefs.appPackage3 = pkg; prefs.appActivityClassName3 = ""; prefs.appUser3 = ""; prefs.isShortcut3 = false; prefs.shortcutId3 = "" }
        4 -> { prefs.appName4 = folder.name; prefs.appPackage4 = pkg; prefs.appActivityClassName4 = ""; prefs.appUser4 = ""; prefs.isShortcut4 = false; prefs.shortcutId4 = "" }
        5 -> { prefs.appName5 = folder.name; prefs.appPackage5 = pkg; prefs.appActivityClassName5 = ""; prefs.appUser5 = ""; prefs.isShortcut5 = false; prefs.shortcutId5 = "" }
        6 -> { prefs.appName6 = folder.name; prefs.appPackage6 = pkg; prefs.appActivityClassName6 = ""; prefs.appUser6 = ""; prefs.isShortcut6 = false; prefs.shortcutId6 = "" }
        7 -> { prefs.appName7 = folder.name; prefs.appPackage7 = pkg; prefs.appActivityClassName7 = ""; prefs.appUser7 = ""; prefs.isShortcut7 = false; prefs.shortcutId7 = "" }
        8 -> { prefs.appName8 = folder.name; prefs.appPackage8 = pkg; prefs.appActivityClassName8 = ""; prefs.appUser8 = ""; prefs.isShortcut8 = false; prefs.shortcutId8 = "" }
    }
    if (prefs.homeAppsNum < slot) prefs.homeAppsNum = slot
}

fun clearHomeSlot(prefs: Prefs, slot: Int) {
    when (slot) {
        1 -> { prefs.appName1 = ""; prefs.appPackage1 = ""; prefs.appActivityClassName1 = ""; prefs.appUser1 = ""; prefs.isShortcut1 = false; prefs.shortcutId1 = "" }
        2 -> { prefs.appName2 = ""; prefs.appPackage2 = ""; prefs.appActivityClassName2 = ""; prefs.appUser2 = ""; prefs.isShortcut2 = false; prefs.shortcutId2 = "" }
        3 -> { prefs.appName3 = ""; prefs.appPackage3 = ""; prefs.appActivityClassName3 = ""; prefs.appUser3 = ""; prefs.isShortcut3 = false; prefs.shortcutId3 = "" }
        4 -> { prefs.appName4 = ""; prefs.appPackage4 = ""; prefs.appActivityClassName4 = ""; prefs.appUser4 = ""; prefs.isShortcut4 = false; prefs.shortcutId4 = "" }
        5 -> { prefs.appName5 = ""; prefs.appPackage5 = ""; prefs.appActivityClassName5 = ""; prefs.appUser5 = ""; prefs.isShortcut5 = false; prefs.shortcutId5 = "" }
        6 -> { prefs.appName6 = ""; prefs.appPackage6 = ""; prefs.appActivityClassName6 = ""; prefs.appUser6 = ""; prefs.isShortcut6 = false; prefs.shortcutId6 = "" }
        7 -> { prefs.appName7 = ""; prefs.appPackage7 = ""; prefs.appActivityClassName7 = ""; prefs.appUser7 = ""; prefs.isShortcut7 = false; prefs.shortcutId7 = "" }
        8 -> { prefs.appName8 = ""; prefs.appPackage8 = ""; prefs.appActivityClassName8 = ""; prefs.appUser8 = ""; prefs.isShortcut8 = false; prefs.shortcutId8 = "" }
    }
}

private fun syncFolderNameOnHomeSlots(prefs: Prefs, folder: Folder) {
    val pkg = Folder.makePackage(folder.id)
    for (slot in 1..8) {
        if (prefs.getAppPackage(slot) == pkg) {
            when (slot) {
                1 -> prefs.appName1 = folder.name
                2 -> prefs.appName2 = folder.name
                3 -> prefs.appName3 = folder.name
                4 -> prefs.appName4 = folder.name
                5 -> prefs.appName5 = folder.name
                6 -> prefs.appName6 = folder.name
                7 -> prefs.appName7 = folder.name
                8 -> prefs.appName8 = folder.name
            }
        }
    }
}

internal fun showProDialog(
    context: Context,
    title: String,
    actionText: String = context.getString(R.string.okay),
    neutralText: String? = null,
    onNeutral: () -> Unit = {},
    onAction: () -> Unit = {},
    dismissOnAction: Boolean = true,
    buildContent: (LinearLayout, OlDialog) -> Unit,
): OlDialog {
    val dialog = OlDialog(context)
    val binding = DialogBaseBinding.inflate(LayoutInflater.from(dialog.context))
    binding.tvTitle.text = title
    binding.tvAction.text = actionText
    ProFonts.apply(dialog.context, binding.tvTitle, binding.tvAction, binding.tvNeutral)
    if (!neutralText.isNullOrEmpty()) {
        binding.tvNeutral.text = neutralText
        binding.tvNeutral.isVisible = true
    }
    val container = LinearLayout(dialog.context).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (4 * dialog.context.resources.displayMetrics.density).toInt()
        setPadding(0, (12 * dialog.context.resources.displayMetrics.density).toInt(), 0, pad)
    }
    buildContent(container, dialog)
    binding.contentContainer.addView(container)
    binding.contentContainer.isVisible = true
    dialog.setView(binding.root)
    binding.ivClose.setOnClickListener { dialog.dismiss() }
    binding.tvNeutral.setOnClickListener {
        onNeutral()
        dialog.dismiss()
    }
    binding.tvAction.setOnClickListener {
        onAction()
        if (dismissOnAction) dialog.dismiss()
    }
    dialog.showRespectingStatusBar()
    dialog.window?.clearFlags(
        android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
    )
    return dialog
}

internal fun dialogRow(context: Context, text: String, onClick: () -> Unit): TextView {
    val density = context.resources.displayMetrics.density
    val primary = context.getColorFromAttr(R.attr.primaryColor)
    return TextView(context).apply {
        this.text = text
        setTextColor(primary)
        textSize = 17f
        setPadding((4 * density).toInt(), (12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt())
        ProFonts.apply(context, this)
        setOnClickListener { onClick() }
    }
}

/** Opens the minimal app list popup for a home-screen folder. */
fun showFolderPopup(
    context: Context,
    folder: Folder,
    onAppClick: (FolderApp) -> Unit,
    onEdit: () -> Unit,
) {
    val installed = folder.apps.filter { isPackageInstalled(context, it.packageName, it.user) }
    showProDialog(
        context = context,
        title = folder.name,
        actionText = context.getString(R.string.close),
        neutralText = context.getString(R.string.pro_edit),
        onNeutral = onEdit,
    ) { container, dialog ->
        if (installed.isEmpty()) {
            container.addView(TextView(container.context).apply {
                text = context.getString(R.string.pro_folders_empty)
                setTextColor(context.getColorFromAttr(R.attr.primaryColor))
                alpha = 0.7f
                textSize = 15f
                ProFonts.apply(context, this)
            })
        } else {
            installed.forEach { app ->
                val row = dialogRow(container.context, app.label) {
                    dialog.dismiss()
                    onAppClick(app)
                }
                row.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                ProIcons.bind(row, app.packageName, app.activityClassName, getUserHandleFromString(context, app.user))
                container.addView(row)
            }
        }
    }
}

/** Lists all folders and lets the user create, rename, populate, place, or delete folders. */
fun showFolderManagerDialog(
    context: Context,
    prefs: Prefs,
    installedApps: List<AppModel.App>,
    onChanged: () -> Unit,
) {
    val proPrefs = ProPrefs(context)
    val folders = proPrefs.folders
    showProDialog(
        context = context,
        title = context.getString(R.string.pro_folders),
        actionText = context.getString(R.string.pro_folders_new),
        neutralText = context.getString(R.string.close),
        onAction = {
            showFolderNameDialog(context, "") { name ->
                val created = Folder(id = UUID.randomUUID().toString(), name = name, apps = emptyList())
                proPrefs.folders = proPrefs.folders + created
                onChanged()
                showFolderEditDialog(context, prefs, created, installedApps, onChanged)
            }
        },
    ) { container, dialog ->
        if (folders.isEmpty()) {
            container.addView(TextView(container.context).apply {
                text = context.getString(R.string.pro_folders_empty)
                setTextColor(context.getColorFromAttr(R.attr.primaryColor))
                alpha = 0.7f
                textSize = 15f
                ProFonts.apply(context, this)
            })
        } else {
            folders.forEach { folder ->
                container.addView(dialogRow(container.context, "${folder.name} (${folder.apps.size})") {
                    dialog.dismiss()
                    showFolderEditDialog(context, prefs, folder, installedApps, onChanged)
                })
            }
        }
    }
}

fun showFolderEditDialog(
    context: Context,
    prefs: Prefs,
    folder: Folder,
    installedApps: List<AppModel.App>,
    onChanged: () -> Unit,
) {
    val proPrefs = ProPrefs(context)
    showProDialog(
        context = context,
        title = folder.name,
        actionText = context.getString(R.string.close),
        neutralText = context.getString(R.string.pro_delete),
        onNeutral = {
            proPrefs.folders = proPrefs.folders.filterNot { it.id == folder.id }
            val pkg = Folder.makePackage(folder.id)
            for (slot in 1..8) {
                if (prefs.getAppPackage(slot) == pkg) clearHomeSlot(prefs, slot)
            }
            onChanged()
            context.showToast(context.getString(R.string.pro_folders_deleted))
        },
    ) { container, dialog ->
        container.addView(dialogRow(container.context, context.getString(R.string.pro_rename)) {
            dialog.dismiss()
            showFolderNameDialog(context, folder.name) { newName ->
                val updated = folder.copy(name = newName)
                proPrefs.folders = proPrefs.folders.map { if (it.id == folder.id) updated else it }
                syncFolderNameOnHomeSlots(prefs, updated)
                onChanged()
            }
        })
        container.addView(dialogRow(container.context, "${context.getString(R.string.pro_folders_select_apps)} (${folder.apps.size})") {
            dialog.dismiss()
            showFolderAppsPicker(context, folder, installedApps) { updated ->
                proPrefs.folders = proPrefs.folders.map { if (it.id == folder.id) updated else it }
                onChanged()
            }
        })
        container.addView(dialogRow(container.context, context.getString(R.string.pro_folders_place_home)) {
            dialog.dismiss()
            showProDialog(
                context = context,
                title = context.getString(R.string.pro_folders_choose_slot),
                actionText = context.getString(R.string.pro_cancel),
            ) { slotContainer, slotDialog ->
                for (slot in 1..8) {
                    val existing = prefs.getAppName(slot).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    slotContainer.addView(dialogRow(slotContainer.context, context.getString(R.string.pro_folders_slot_label, slot) + existing) {
                        assignFolderToHomeSlot(prefs, slot, folder)
                        onChanged()
                        slotDialog.dismiss()
                        context.showToast(context.getString(R.string.pro_folders_placed, folder.name, slot))
                    })
                }
            }
        })
    }
}

private fun showFolderNameDialog(context: Context, initial: String, onSave: (String) -> Unit) {
    val input = EditText(context).apply {
        setText(initial)
        hint = context.getString(R.string.pro_folders_name_hint)
        setTextColor(context.getColorFromAttr(R.attr.primaryColor))
        setHintTextColor(context.getColorFromAttr(R.attr.primaryColorTrans50))
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        maxLines = 1
        ProFonts.apply(context, this)
    }
    showProDialog(
        context = context,
        title = if (initial.isEmpty()) context.getString(R.string.pro_folders_new) else context.getString(R.string.pro_rename),
        actionText = context.getString(R.string.pro_save),
        neutralText = context.getString(R.string.pro_cancel),
        onAction = {
            val name = input.text?.toString()?.trim().orEmpty()
            if (name.isNotEmpty()) onSave(name)
        },
    ) { container, _ ->
        container.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
}

private fun showFolderAppsPicker(
    context: Context,
    folder: Folder,
    installedApps: List<AppModel.App>,
    onSaved: (Folder) -> Unit,
) {
    val selected = folder.apps.map { "${it.packageName}|${it.user}" }.toMutableSet()
    val sorted = installedApps.sortedBy { it.appLabel.lowercase() }
    val primary = context.getColorFromAttr(R.attr.primaryColor)
    showProDialog(
        context = context,
        title = context.getString(R.string.pro_folders_select_apps),
        actionText = context.getString(R.string.pro_save),
        neutralText = context.getString(R.string.pro_cancel),
        onAction = {
            val apps = sorted.filter { selected.contains("${it.appPackage}|${it.user}") }
                .map { FolderApp(it.appLabel, it.appPackage, it.activityClassName, it.user.toString()) }
            onSaved(folder.copy(apps = apps))
        },
    ) { container, _ ->
        sorted.forEach { app ->
            val key = "${app.appPackage}|${app.user}"
            val cb = CheckBox(container.context).apply {
                text = app.appLabel
                isChecked = selected.contains(key)
                setTextColor(primary)
                buttonTintList = android.content.res.ColorStateList.valueOf(primary)
                textSize = 16f
                ProFonts.apply(container.context, this)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(key) else selected.remove(key)
                }
            }
            container.addView(cb)
        }
    }
}

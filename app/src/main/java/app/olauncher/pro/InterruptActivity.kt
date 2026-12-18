package app.olauncher.pro

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.UserHandle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import app.olauncher.R

/**
 * "Interrupt" screen shown before opening an app the user marked as distracting.
 * Shows a short countdown, today's open count and an optional reason prompt.
 */
class InterruptActivity : AppCompatActivity() {

    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val proPrefs = ProPrefs(this)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: return finish()
        val className = intent.getStringExtra(EXTRA_CLASS) ?: return finish()
        val appLabel = intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() } ?: packageName
        val user: UserHandle? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_USER, UserHandle::class.java)
        else
            @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_USER)

        val count = if (savedInstanceState == null) {
            proPrefs.incrementOpenCount(packageName)
        } else {
            proPrefs.openCountToday(packageName)
        }
        val seconds = proPrefs.interruptSeconds.coerceIn(0, 60)

        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val bg = if (night) Color.BLACK else Color.WHITE
        val fg = if (night) Color.WHITE else Color.BLACK
        val tf = ProFonts.typeface(this)

        fun text(sizeSp: Float, value: String, alpha: Float = 1f) = TextView(this).apply {
            text = value
            setTextColor(fg)
            this.alpha = alpha
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            gravity = Gravity.CENTER
            tf?.let { typeface = it }
            setPadding(0, dp(8), 0, dp(8))
        }

        val countdown = text(56f, seconds.toString())
        val reason = EditText(this).apply {
            hint = getString(R.string.pro_interrupt_reason_hint)
            setTextColor(fg)
            setHintTextColor(Color.GRAY)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.CENTER
            maxLines = 2
        }
        val openButton = Button(this).apply {
            text = getString(R.string.pro_interrupt_open_anyway)
            isEnabled = seconds == 0
            alpha = if (isEnabled) 1f else 0.4f
            setOnClickListener {
                launchTarget(packageName, className, user)
                finish()
            }
        }
        val backButton = Button(this).apply {
            text = getString(R.string.pro_interrupt_go_back)
            setOnClickListener { finish() }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            setPadding(dp(32), dp(48), dp(32), dp(48))
            addView(text(28f, getString(R.string.pro_interrupt_title)))
            addView(text(18f, getString(R.string.pro_interrupt_subtitle, appLabel), 0.8f))
            addView(text(14f, resources.getQuantityString(R.plurals.pro_interrupt_count, count, count), 0.6f))
            addView(countdown)
            if (proPrefs.interruptAskReason) addView(reason, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(24), 0, 0)
                addView(backButton, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    marginEnd = dp(12)
                })
                addView(openButton)
            })
        }
        setContentView(root)

        if (seconds > 0) {
            timer = object : CountDownTimer(seconds * 1000L, 250L) {
                override fun onTick(millisUntilFinished: Long) {
                    countdown.text = ((millisUntilFinished + 999) / 1000).toString()
                }

                override fun onFinish() {
                    countdown.text = "✓"
                    openButton.isEnabled = true
                    openButton.alpha = 1f
                }
            }.start()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finish()
        })
    }

    private fun launchTarget(packageName: String, className: String, user: UserHandle?) {
        val launcher = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val component = ComponentName(packageName, className)
        try {
            launcher.startMainActivity(component, user ?: android.os.Process.myUserHandle(), null, null)
        } catch (e: Exception) {
            try {
                launcher.startMainActivity(component, android.os.Process.myUserHandle(), null, null)
            } catch (e: Exception) {
                Toast.makeText(this, R.string.unable_to_open_app, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_PACKAGE = "package"
        private const val EXTRA_CLASS = "class"
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_USER = "user"

        /** Returns true if the launch was intercepted (caller must not launch the app itself). */
        fun interceptIfNeeded(context: Context, component: ComponentName, user: UserHandle): Boolean {
            val proPrefs = ProPrefs(context)
            if (!proPrefs.isInterruptApp(component.packageName)) return false
            val label = runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(component.packageName, 0)).toString()
            }.getOrNull()
            context.startActivity(
                Intent(context, InterruptActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    .putExtra(EXTRA_PACKAGE, component.packageName)
                    .putExtra(EXTRA_CLASS, component.className)
                    .putExtra(EXTRA_LABEL, label)
                    .putExtra(EXTRA_USER, user)
            )
            return true
        }
    }
}

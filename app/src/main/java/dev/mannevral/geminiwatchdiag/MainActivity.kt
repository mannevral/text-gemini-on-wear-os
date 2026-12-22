package dev.mannevral.geminiwatchdiag

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 24, 18, 24)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        content.addView(TextView(this).apply {
            text = "Gemini diagnostics"
            textSize = 21f
            gravity = Gravity.CENTER
        })
        content.addView(TextView(this).apply {
            text = "v0.1 • Локальная диагностика, без API и сети"
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 14)
        })
        content.addView(actionButton("Проверить Gemini") { output.text = runScan() })
        content.addView(actionButton("Настройки специальных возможностей") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        content.addView(actionButton("Показать последний UI-снимок") {
            output.text = getSharedPreferences("probe", MODE_PRIVATE)
                .getString("last_snapshot", "Снимков пока нет. Включи службу и открой Gemini.")
        })
        content.addView(actionButton("Скопировать отчёт") {
            val report = output.text.toString()
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Gemini diagnostics", report))
            output.text = report + "\n\n[Отчёт скопирован]"
        })
        output = TextView(this).apply { textSize = 12f; setTextIsSelectable(true); text = "Нажми «Проверить Gemini»." }
        content.addView(output)
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll)
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 6 }
    }

    private fun runScan(): String {
        val pm = packageManager
        val sb = StringBuilder()
        sb.appendLine("GEMINI WATCH DIAGNOSTIC v0.1")
        sb.appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        sb.appendLine("Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
        sb.appendLine("\n== PACKAGE CHECK ==")
        val candidates = listOf(
            "com.google.android.wearable.assistant",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.wearables.maestro.companion"
        )
        for (pkg in candidates) {
            try {
                val info = pm.getPackageInfo(pkg, 0)
                sb.appendLine("$pkg : INSTALLED, version=${info.versionName}, code=${info.longVersionCode}")
                sb.appendLine("  launchIntent=${pm.getLaunchIntentForPackage(pkg)?.component ?: "none"}")
            } catch (_: Exception) { sb.appendLine("$pkg : not visible / not installed") }
        }
        sb.appendLine("\n== INTENT RESOLUTION ==")
        val tests = listOf(
            Intent(Intent.ACTION_ASSIST) to "ACTION_ASSIST",
            Intent(Intent.ACTION_VOICE_COMMAND) to "ACTION_VOICE_COMMAND",
            Intent(Intent.ACTION_WEB_SEARCH) to "ACTION_WEB_SEARCH"
        )
        for ((intent, label) in tests) {
            sb.appendLine("-- $label --")
            try {
                val results = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                if (results.isEmpty()) sb.appendLine("  no matching activities")
                results.take(30).forEach { r ->
                    val a = r.activityInfo
                    sb.appendLine("  ${a.packageName}/${a.name} exported=${a.exported}")
                }
            } catch (e: Exception) { sb.appendLine("  ERROR: ${e.javaClass.simpleName}: ${e.message}") }
        }
        sb.appendLine("\n== ACCESSIBILITY PROBE ==")
        sb.appendLine("Enabled service: ${GeminiAccessibilityProbe.isEnabled(this)}")
        sb.appendLine("Enable the service, open Gemini, wait, return and show the last UI snapshot.")
        sb.appendLine("\nNote: Android package visibility is limited; 'not visible' does not prove absence.")
        return sb.toString()
    }
}

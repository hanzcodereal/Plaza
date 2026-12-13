package com.decio.plaza

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object ProblemReport {
    private const val LOG_LINES = 250
    private const val LOG_CHARS = 40_000
    private const val CRASH_CHARS = 6_000

    private val queryRegex = Regex("(https?://[^\\s?]+)\\?\\S*")
    private val emailRegex = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+")
    private val secretRegex = Regex("(?i)(cookie|authorization|sapisid|sid|token|key)([=:]\\s*)\\S+")

    fun build(context: Context): String = buildString {
        appendLine("Plaza ${BuildConfig.VERSION_NAME}")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Locale: ${Locale.getDefault().toLanguageTag()}")
        appendLine("App language: ${AppLanguage.code}")
        appendLine("Content: ${LocaleSettings.language} / ${LocaleSettings.country}")
        appendLine("Signed in: ${Account.profile != null}")
        appendLine("Theme mode: ${ThemeSettings.mode}")
        val crash = runCatching { File(context.filesDir, "last-crash.txt").takeIf { it.exists() }?.readText() }.getOrNull()
        if (!crash.isNullOrBlank()) {
            appendLine()
            appendLine("── Last crash ──")
            appendLine(clean(crash.take(CRASH_CHARS)))
        }
        val log = recentLog()
        if (log.isNotBlank()) {
            appendLine()
            appendLine("── Recent log ──")
            appendLine(log.takeLast(LOG_CHARS))
        }
    }

    private fun recentLog(): String = runCatching {
        val process = ProcessBuilder("logcat", "-d", "-t", LOG_LINES.toString(), "-v", "time")
            .redirectErrorStream(true)
            .start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.destroy()
        clean(text)
    }.getOrDefault("")

    private fun clean(text: String): String = text
        .replace(queryRegex, "$1?…")
        .replace(emailRegex, "<email>")
        .replace(secretRegex, "$1$2<hidden>")
}

internal fun Context.openOrSay(intent: Intent) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, tr("No app can open this"), Toast.LENGTH_SHORT).show()
    }
}

internal fun Context.openLink(url: String) = openOrSay(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

internal fun Context.writeEmail(subject: String) =
    openOrSay(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${AboutInfo.EMAIL}")).putExtra(Intent.EXTRA_SUBJECT, subject))

@Composable
fun rememberProblemReportSender(): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prompt = tr("Describe what went wrong here:")
    val title = tr("Send problem report")
    return remember(context, scope, prompt, title) {
        val send: () -> Unit = {
            scope.launch {
                val report = withContext(Dispatchers.IO) { ProblemReport.build(context) }
                val subject = "Plaza ${BuildConfig.VERSION_NAME} problem report"
                val email = Intent(Intent.ACTION_SEND)
                    .putExtra(Intent.EXTRA_EMAIL, arrayOf(AboutInfo.EMAIL))
                    .putExtra(Intent.EXTRA_SUBJECT, subject)
                    .putExtra(Intent.EXTRA_TEXT, "$prompt\n\n\n────────\n$report")
                    .apply { selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")) }
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(email)
                } catch (_: ActivityNotFoundException) {
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, subject)
                        .putExtra(Intent.EXTRA_TEXT, report)
                    context.openOrSay(Intent.createChooser(share, title))
                }
            }
        }
        send
    }
}

package com.example.core.crash

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local crash handler that persists the last uncaught exception stack trace to
 * app-private storage so the user can inspect or copy it on next launch.
 */
object SonoraCrashHandler {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    @Volatile private var installed = false

    fun install(context: Context) {
        if (installed) return
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            writeCrashLog(appContext, thread, throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
        installed = true
    }

    internal fun formatCrashReport(
        threadName: String,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis(),
        appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        deviceInfo: String = "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            appendLine("Sonora Crash Report")
            appendLine("Time: ${formatter.format(Date(timestampMs))}")
            appendLine("App: $appVersion")
            appendLine("Device: $deviceInfo")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable::class.java.name}: ${throwable.message ?: "No message"}")
            appendLine()
            append(sw.toString())
        }
    }

    private fun writeCrashLog(context: Context, thread: Thread, throwable: Throwable) {
        try {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            val content = formatCrashReport(thread.name, throwable)
            file.writeText(content.take(64_000))
        } catch (_: Throwable) {
            // Avoid masking the original fatal exception during process termination
        }
    }

    fun readPendingCrashLog(context: Context): String? {
        return runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists() && file.length() > 0L) file.readText() else null
        }.getOrNull()
    }

    fun clearPendingCrashLog(context: Context) {
        runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        }
    }
}

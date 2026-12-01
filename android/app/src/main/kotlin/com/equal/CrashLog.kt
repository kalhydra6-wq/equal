package com.equal

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Local-only last-resort crash diagnostics, adapted from the same idea in Amla (Apache-2.0 project by kalhydra6-wq).
 *
 * An unexpected exit writes one readable text file into the app's private filesDir and then lets the previous handler
 * kill the app as usual - nothing is swallowed and nothing is sent anywhere (Equal has no INTERNET permission). The
 * person can read, copy or delete the report under ABOUT, PRIVACY & LICENCES. The file holds no profile data: only the
 * time, app/Android version, current page, the exception and a small ring buffer of navigation breadcrumbs.
 */
object CrashLog {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_EVENTS = 30

    private val events = ArrayDeque<String>()
    @Volatile
    private var screen = "Unknown"

    /** A short breadcrumb. Callers must pass fixed messages, never profile names or device data. */
    @Synchronized
    fun event(message: String) {
        events.addLast("${System.currentTimeMillis()}: $message")
        while (events.size > MAX_EVENTS) events.removeFirst()
    }

    /** The logical page last shown; set by the app shell as the pager settles. */
    @Synchronized
    fun setScreen(value: String) {
        screen = value
    }

    /** Install once at startup, before anything else can crash. */
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val app = context.applicationContext
                val version = runCatching {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                }.getOrNull() ?: "?"
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val breadcrumbs = synchronized(this) { events.toList() }
                val current = synchronized(this) { screen }
                File(app.filesDir, FILE_NAME).writeText(buildString {
                    appendLine("Equal crash report")
                    appendLine("time: $stamp")
                    appendLine("app: $version")
                    appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("thread: ${thread.name}")
                    appendLine("page: $current")
                    appendLine()
                    appendLine("Error: ${throwable.javaClass.name}: ${throwable.message}")
                    var cause = throwable.cause
                    while (cause != null) {
                        appendLine("Caused by: ${cause.javaClass.name}: ${cause.message}")
                        cause = cause.cause
                    }
                    appendLine()
                    appendLine("Stack trace:")
                    throwable.stackTrace.take(40).forEach { appendLine(it.toString()) }
                    appendLine()
                    appendLine("Last $MAX_EVENTS events:")
                    if (breadcrumbs.isEmpty()) appendLine("(none)") else breadcrumbs.forEach { appendLine(it) }
                })
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** The last report, or null when there was none. */
    fun read(context: Context): String? = runCatching {
        File(context.applicationContext.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** Delete the report after the person has read or copied it. */
    fun clear(context: Context) {
        runCatching { File(context.applicationContext.filesDir, FILE_NAME).delete() }
    }
}

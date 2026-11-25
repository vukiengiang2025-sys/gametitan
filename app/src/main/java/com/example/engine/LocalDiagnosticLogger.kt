package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GraphicsDiagnosticsSnapshot(
    val fps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val drawCalls: Int = 0,
    val triangleCount: Int = 0,
    val gpuBufferKb: Int = 0,
    val textureMemoryKb: Int = 0, // Procedural vertex colors used; 0 external bitmaps unless future texture maps loaded
    val renderWidth: Int = 0,
    val renderHeight: Int = 0,
    val resolutionScale: Float = 1.0f,
    val activePresetName: String = "MEDIUM",
    val glVendor: String = "Pending GL Init",
    val glRenderer: String = "OpenGL ES 3.0",
    val glVersion: String = "3.0",
    val shaderHealthy: Boolean = true,
    val lastGlError: String = "None",
    val autoFallbackCount: Int = 0,
    val isLowRamDevice: Boolean = false
)

object LocalDiagnosticLogger {
    private const val MAX_LOG_BYTES = 64 * 1024L
    private var logFile: File? = null
    @Volatile private var exceptionHandlerInstalled = false

    fun init(context: Context, versionName: String, versionCode: Int): Boolean {
        val dir = File(context.filesDir, "diagnostics").apply { mkdirs() }
        val file = File(dir, "titan_diagnostics.log")
        logFile = file

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true

        if (!exceptionHandlerInstalled) {
            exceptionHandlerInstalled = true
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                logError(
                    "FATAL_CRASH",
                    "Thread=${thread.name} SDK=${Build.VERSION.SDK_INT} Model=${Build.MANUFACTURER} ${Build.MODEL} v$versionName($versionCode)",
                    throwable
                )
                previous?.uncaughtException(thread, throwable)
            }
        }

        logInfo(
            "SESSION",
            "App v$versionName($versionCode) Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) ${Build.MANUFACTURER} ${Build.MODEL} lowRam=$isLowRam"
        )
        return isLowRam
    }

    @Synchronized
    fun logInfo(tag: String, message: String) {
        appendLine("I/$tag: $message")
    }

    @Synchronized
    fun logError(tag: String, message: String, error: Throwable? = null) {
        val stack = if (error != null) "\n${error.stackTraceToString().take(2400)}" else ""
        appendLine("E/$tag: $message$stack")
    }

    @Synchronized
    fun readRecentLogs(maxChars: Int = 3500): String {
        val file = logFile ?: return "Chưa khởi tạo tệp nhật ký cục bộ."
        if (!file.exists()) return "Chưa ghi nhận lỗi hoặc sự kiện chẩn đoán."
        val text = runCatching { file.readText() }.getOrDefault("")
        return if (text.length <= maxChars) text else "...\n" + text.takeLast(maxChars)
    }

    @Synchronized
    fun clearLogs() {
        val file = logFile ?: return
        runCatching { file.writeText("") }
    }

    private fun appendLine(entry: String) {
        val file = logFile ?: return
        runCatching {
            if (file.exists() && file.length() > MAX_LOG_BYTES) {
                val tail = file.readText().takeLast((MAX_LOG_BYTES / 2).toInt())
                file.writeText(tail)
            }
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            file.appendText("[$stamp] $entry\n")
        }
    }
}

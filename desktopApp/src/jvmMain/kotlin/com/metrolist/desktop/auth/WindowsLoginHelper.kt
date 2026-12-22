package com.metrolist.desktop.auth

import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class WebView2UnavailableException : IllegalStateException("WebView2 is unavailable")

internal suspend fun readWindowsLoginHelperOutput(builder: ProcessBuilder): String =
    withContext(Dispatchers.IO) {
        val process = builder.redirectErrorStream(false).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { process.destroyForcibly() }
                try {
                    val bytes = process.inputStream.use { it.readNBytes(MAX_HELPER_OUTPUT_BYTES + 1) }
                    check(bytes.size <= MAX_HELPER_OUTPUT_BYTES) { "Login helper output exceeded the size limit" }
                    val exitCode = process.waitFor()
                    if (exitCode != 0) YtLogger.w(TAG, "Windows login helper exited with code $exitCode")
                    if (exitCode == WEBVIEW2_UNAVAILABLE_EXIT_CODE) throw WebView2UnavailableException()
                    continuation.resume(if (exitCode == 0) bytes.decodeToString() else "")
                } catch (error: Exception) {
                    continuation.resumeWithException(error)
                }
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

private const val TAG = "WindowsLoginHelper"
private const val MAX_HELPER_OUTPUT_BYTES = 1024 * 1024

private const val WEBVIEW2_UNAVAILABLE_EXIT_CODE = 3

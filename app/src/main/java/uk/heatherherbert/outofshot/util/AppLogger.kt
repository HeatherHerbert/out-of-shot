package uk.heatherherbert.outofshot.util

import android.util.Log
import uk.heatherherbert.outofshot.BuildConfig

/**
 * Debug-only logging wrapper stripped by R8 in release builds.
 *
 * Never pass user file paths, project titles, caption text, or personal data to this logger.
 */
object AppLogger {
    private const val TAG = "OutOfShot"

    /** Logs a debug message when running a debug build. */
    fun d(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    /** Logs an informational message when running a debug build. */
    fun i(message: String) {
        if (BuildConfig.DEBUG) {
            Log.i(TAG, message)
        }
    }

    /** Logs a warning message when running a debug build. */
    fun w(
        message: String,
        throwable: Throwable? = null,
    ) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, message, throwable)
        }
    }

    /** Logs an error message when running a debug build. */
    fun e(
        message: String,
        throwable: Throwable? = null,
    ) {
        if (BuildConfig.DEBUG) {
            Log.e(TAG, message, throwable)
        }
    }
}

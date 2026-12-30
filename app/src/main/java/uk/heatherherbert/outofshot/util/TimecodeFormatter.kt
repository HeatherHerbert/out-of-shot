package uk.heatherherbert.outofshot.util

import java.util.Locale

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val MILLIS_PER_TENTH = 100L

/** Formats millisecond durations into human-readable timeline timecodes. */
object TimecodeFormatter {
    /**
     * Formats [durationMs] as `M:SS.t` (for example `0:06.0`), or `H:MM:SS.t` when at least one
     * hour long.
     */
    fun formatWithTenths(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / MILLIS_PER_SECOND
        val tenths = (safeMs % MILLIS_PER_SECOND) / MILLIS_PER_TENTH
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        val totalMinutes = totalSeconds / SECONDS_PER_MINUTE
        val minutes = totalMinutes % MINUTES_PER_HOUR
        val hours = totalMinutes / MINUTES_PER_HOUR

        return if (hours > 0L) {
            String.format(Locale.UK, "%d:%02d:%02d.%d", hours, minutes, seconds, tenths)
        } else {
            String.format(Locale.UK, "%d:%02d.%d", minutes, seconds, tenths)
        }
    }

    /** Formats [durationMs] as `MM:SS` for ruler ticks and media badges. */
    fun formatShort(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / MILLIS_PER_SECOND
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        val minutes = totalSeconds / SECONDS_PER_MINUTE
        return String.format(Locale.UK, "%02d:%02d", minutes, seconds)
    }
}

package uk.heatherherbert.outofshot.data.preferences

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Number of fresh app launches required before offering the one-time Teleprompter pop-up. */
const val TELEPROMPTER_PROMO_LAUNCH_THRESHOLD = 5

/** Public Play Store URL for the free, offline Teleprompter companion app. */
const val TELEPROMPTER_REPO_URL =
    "https://play.google.com/store/apps/details?id=uk.heatherherbert.teleprompter"

/** Pure decision helper for the one-time Teleprompter recommendation pop-up. */
object PromoPolicy {
    /**
     * Returns `true` only when the user has launched the app at least
     * [TELEPROMPTER_PROMO_LAUNCH_THRESHOLD] times and has not previously seen the pop-up.
     */
    fun shouldShowTeleprompterPromo(launchCount: Int, alreadyShown: Boolean): Boolean =
        !alreadyShown && launchCount >= TELEPROMPTER_PROMO_LAUNCH_THRESHOLD
}

/** Persists launch count and one-time pop-up state in app-private SharedPreferences. */
@Singleton
class PromoPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _showTeleprompterPromo = MutableStateFlow(false)

    /** Emits `true` when the one-time Teleprompter pop-up should be presented. */
    val showTeleprompterPromo: StateFlow<Boolean> = _showTeleprompterPromo.asStateFlow()

    /**
     * Records a single fresh app launch and triggers the pop-up if the threshold is reached.
     *
     * Marks the pop-up as shown immediately when triggered so the user never sees it twice.
     */
    suspend fun recordAppLaunch() = withContext(ioDispatcher) {
        val alreadyShown = prefs.getBoolean(KEY_PROMO_SHOWN, false)
        val nextCount = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1
        val shouldShow = PromoPolicy.shouldShowTeleprompterPromo(
            launchCount = nextCount,
            alreadyShown = alreadyShown,
        )
        prefs.edit {
            putInt(KEY_LAUNCH_COUNT, nextCount)
            if (shouldShow) {
                putBoolean(KEY_PROMO_SHOWN, true)
            }
        }
        if (shouldShow) {
            _showTeleprompterPromo.value = true
        }
    }

    /** Dismisses the pop-up and ensures it stays permanently suppressed. */
    fun dismissTeleprompterPromo() {
        _showTeleprompterPromo.value = false
    }

    private companion object {
        const val PREFS_NAME = "out_of_shot_promo_prefs"
        const val KEY_LAUNCH_COUNT = "launch_count"
        const val KEY_PROMO_SHOWN = "teleprompter_promo_shown"
    }
}

package uk.heatherherbert.outofshot.data.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromoPolicyTest {
    @Test
    fun shouldShowTeleprompterPromo_falseBeforeFifthLaunch() {
        for (launch in 0 until TELEPROMPTER_PROMO_LAUNCH_THRESHOLD) {
            assertFalse(
                PromoPolicy.shouldShowTeleprompterPromo(
                    launchCount = launch,
                    alreadyShown = false,
                ),
            )
        }
    }

    @Test
    fun shouldShowTeleprompterPromo_trueOnFifthLaunchWhenUnseen() {
        assertTrue(
            PromoPolicy.shouldShowTeleprompterPromo(
                launchCount = TELEPROMPTER_PROMO_LAUNCH_THRESHOLD,
                alreadyShown = false,
            ),
        )
    }

    @Test
    fun shouldShowTeleprompterPromo_falseOnceAlreadyShown() {
        assertFalse(
            PromoPolicy.shouldShowTeleprompterPromo(
                launchCount = 10,
                alreadyShown = true,
            ),
        )
    }
}

package uk.heatherherbert.outofshot

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp

/** Application entry point configuring Hilt and debug-mode StrictMode checks. */
@HiltAndroidApp
class OutOfShotApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build(),
            )
        }
    }
}

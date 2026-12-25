package org.simpmusic.crashlytics

import android.content.Context
import raut.mayur.domain.data.player.PlayerError
import raut.mayur.logger.Logger

// Sent crash to Sentry
fun reportCrash(throwable: Throwable) {
    Logger.e("Crashlytics", "NON-SENTRY crash: ${throwable.localizedMessage}")
}

fun setUsageStatsEnabled(enabled: Boolean) {}

fun trackUsageCount(
    feature: String,
    outcome: String = "used",
) {}

fun configCrashlytics(
    applicationContext: Context,
    dsn: String,
    shareUsageStats: Boolean = true,
) {
    Logger.d("Crashlytics", "NON-SENTRY start app")
}

fun pushPlayerError(error: PlayerError) {
    Logger.e("Crashlytics", "NON-SENTRY Player Error: ${error.message}, code: ${error.errorCode}, code name: ${error.errorCodeName}")
}
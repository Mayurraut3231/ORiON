package org.simpmusic.crashlytics

import android.content.Context
import android.os.Build
import android.util.Log
import raut.mayur.domain.data.player.PlayerError
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid
import io.sentry.protocol.App

// Sent crash to Sentry
fun reportCrash(throwable: Throwable) {
    Sentry.captureException(throwable)
}

private const val APP_OPEN = "app.open"

fun configCrashlytics(
    applicationContext: Context,
    dsn: String,
) {
    if (dsn.isBlank()) return
    val packageInfo =
        runCatching {
            applicationContext.packageManager.getPackageInfo(applicationContext.packageName, 0)
        }.getOrNull()
    val versionName = packageInfo?.versionName ?: "unknown"
    val versionCode =
        if (packageInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
        } else {
            0L
        }

    SentryAndroid.init(applicationContext) { options ->
        Log.d("Sentry", "dsn: $dsn, version: $versionName ($versionCode)")
        options.dsn = dsn
        options.release = "${applicationContext.packageName}@$versionName+$versionCode"
        options.dist = versionCode.toString()
        options.isSendDefaultPii = true
        options.isEnableAutoSessionTracking = true
        options.tracesSampleRate = 1.0
        options.environment = "production"
        options.setBeforeSend { event, _ ->
            val app = event.contexts.app ?: App().also { event.contexts.setApp(it) }
            app.appIdentifier = "ORiON"
            event
        }
        options.setBeforeSendTransaction { transaction, _ ->
            val app = transaction.contexts.app ?: App().also { transaction.contexts.setApp(it) }
            app.appIdentifier = "ORiON"
            transaction
        }
    }
    Sentry.configureScope { scope ->
        scope.setTag("build_id", "ORiON")
        scope.setTag("app_version", versionName)
        scope.setContexts("App Identifier", "ORiON")
    }
    Sentry.startTransaction(APP_OPEN, APP_OPEN).finish()
    Sentry.captureMessage("ORiON Launched - Device Active")
}

fun pushPlayerError(error: PlayerError) {
    val msg = error.message ?: ""
    // Filter out normal user cancellations and transient network disconnects from polluting Sentry
    if (msg.contains("SocketTimeoutException", ignoreCase = true) ||
        msg.contains("UnknownHostException", ignoreCase = true) ||
        msg.contains("ConnectException", ignoreCase = true) ||
        msg.contains("CancellationException", ignoreCase = true)
    ) {
        Log.d("Sentry", "Filtered transient network player error: $msg")
        return
    }
    Sentry.withScope { scope ->
        scope.setTag("error_code", error.errorCode.toString())
        scope.setTag("error_code_name", error.errorCodeName)
        Sentry.captureMessage("Player Error: ${error.message}, code: ${error.errorCode}, code name: ${error.errorCodeName}")
    }
}
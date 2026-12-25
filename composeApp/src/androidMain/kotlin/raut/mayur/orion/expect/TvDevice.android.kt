package raut.mayur.orion.expect

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import org.koin.mp.KoinPlatform.getKoin

actual fun isTvDevice(): Boolean =
    runCatching {
        val context: Context = getKoin().get()
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }.getOrDefault(false)

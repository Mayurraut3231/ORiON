package raut.mayur.orion.expect

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import org.koin.mp.KoinPlatform.getKoin
import raut.mayur.domain.manager.DataStoreManager

actual fun isAppIconChangeSupported(): Boolean = true

private val iconAliases =
    mapOf(
        DataStoreManager.APP_ICON_DEFAULT to "raut.mayur.orion.MainActivityDefault",
        DataStoreManager.APP_ICON_CHRISTMAS to "raut.mayur.orion.MainActivityChristmas",
        DataStoreManager.APP_ICON_DARK_GOLD to "raut.mayur.orion.MainActivityDarkGold",
        DataStoreManager.APP_ICON_PURPLE to "raut.mayur.orion.MainActivityPurple",
        DataStoreManager.APP_ICON_NAVY to "raut.mayur.orion.MainActivityNavy",
    )

actual fun applyAppIcon(iconKey: String) {
    val context: Context = getKoin().get()
    val pm = context.packageManager
    val targetAlias = iconAliases[iconKey] ?: iconAliases.getValue(DataStoreManager.APP_ICON_DEFAULT)
    // Enable the target alias before disabling the others so the launcher always has an active entry.
    pm.setComponentEnabledSetting(
        ComponentName(context.packageName, targetAlias),
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
    )
    iconAliases.values.forEach { alias ->
        if (alias != targetAlias) {
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, alias),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}

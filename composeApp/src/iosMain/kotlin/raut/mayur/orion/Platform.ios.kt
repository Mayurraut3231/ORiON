package raut.mayur.orion

actual fun getPlatform(): Platform = Platform.iOS

internal actual fun desktopOsName(): String = "jvm"

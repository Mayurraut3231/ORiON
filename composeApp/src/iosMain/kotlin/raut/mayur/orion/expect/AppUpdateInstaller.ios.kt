package raut.mayur.orion.expect

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual fun downloadAndInstallUpdate(
    downloadUrl: String,
    versionName: String,
    onProgress: (DownloadUpdateState) -> Unit,
) {
    val nsUrl = NSURL.URLWithString(downloadUrl)
    if (nsUrl != null) {
        UIApplication.sharedApplication.openURL(nsUrl, emptyMap<Any?, Any>(), null)
    }
    onProgress(DownloadUpdateState.Idle)
}

actual fun installDownloadedApk(filePath: String) {
    // APK installation is Android-only.
}

actual fun exitApplication() {
    // iOS apps do not programmatically exit.
}

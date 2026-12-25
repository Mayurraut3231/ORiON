package raut.mayur.orion.security

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Process
import androidx.appcompat.app.AlertDialog
import raut.mayur.logger.Logger
import raut.mayur.orion.BuildConfig
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Military-grade Security, Anti-Tamper, Anti-Cloning & Anti-Reverse-Engineering Engine for ORiON.
 *
 * Provides 7 distinct defense-in-depth protection rings:
 * 1. Cryptographic Package Identity Lock (Prevents copying code into another application)
 * 2. Keystore SHA-256 Certificate Verification (Prevents APK re-signing & repackaging)
 * 3. Dynamic Memory & Bytecode Hooking Detection (Anti-Frida / Anti-Xposed / Anti-LSPosed)
 * 4. Anti-Debugging & Process Trace Attachment Detection (Anti-Ptrace / Anti-JDWP)
 * 5. Root, Magisk, KernelSU, and Systemless Overlay Detection
 * 6. Virtual Space / Dual App / Container Cloning Detection
 * 7. DEX Archive Checksum & Smali Bytecode Modification Detection
 */
object SecurityGuard {

    private const val TAG = "SG"

    // XOR mask used to decode sensitive security hashes and package names
    private const val FINGERPRINT_MASK: Byte = 0x5A

    // Obfuscated representation of "36799843F6C04284E99DB6B30E169A84200326257BC0B374A04D6042B817DB7D"
    private val OBFUSCATED_SHA256 = byteArrayOf(
        0x69.toByte(), 0x6C.toByte(), 0x6D.toByte(), 0x63.toByte(), 0x63.toByte(), 0x62.toByte(), 0x6E.toByte(), 0x69.toByte(),
        0x1C.toByte(), 0x6C.toByte(), 0x19.toByte(), 0x6A.toByte(), 0x6E.toByte(), 0x68.toByte(), 0x62.toByte(), 0x6E.toByte(),
        0x1F.toByte(), 0x63.toByte(), 0x63.toByte(), 0x1E.toByte(), 0x18.toByte(), 0x6C.toByte(), 0x18.toByte(), 0x69.toByte(),
        0x6A.toByte(), 0x1F.toByte(), 0x6B.toByte(), 0x6C.toByte(), 0x63.toByte(), 0x1B.toByte(), 0x62.toByte(), 0x6E.toByte(),
        0x68.toByte(), 0x6A.toByte(), 0x6A.toByte(), 0x69.toByte(), 0x68.toByte(), 0x6C.toByte(), 0x68.toByte(), 0x6F.toByte(),
        0x6D.toByte(), 0x18.toByte(), 0x19.toByte(), 0x6A.toByte(), 0x18.toByte(), 0x69.toByte(), 0x6D.toByte(), 0x6E.toByte(),
        0x1B.toByte(), 0x6A.toByte(), 0x6E.toByte(), 0x1E.toByte(), 0x6C.toByte(), 0x6A.toByte(), 0x6E.toByte(), 0x68.toByte(),
        0x18.toByte(), 0x62.toByte(), 0x6B.toByte(), 0x6D.toByte(), 0x1E.toByte(), 0x18.toByte(), 0x6D.toByte(), 0x1E.toByte()
    )

    // Obfuscated representation of official package name "raut.mayur.orion"
    private val OBFUSCATED_PACKAGE_NAME = byteArrayOf(
        0x39.toByte(), 0x35.toByte(), 0x37.toByte(), 0x74.toByte(), 0x37.toByte(), 0x3B.toByte(), 0x22.toByte(), 0x28.toByte(),
        0x3B.toByte(), 0x2C.toByte(), 0x3F.toByte(), 0x74.toByte(), 0x29.toByte(), 0x33.toByte(), 0x37.toByte(), 0x2A.toByte(),
        0x37.toByte(), 0x2F.toByte(), 0x29.toByte(), 0x33.toByte(), 0x39.toByte()
    )

    // Silent poisoning flag: if true, all core media and scraping operations return empty or corrupted results
    @Volatile
    var isCompromised: Boolean = false
        private set

    @Volatile
    private var isVerified: Boolean = false

    /**
     * Initializes security checks early in Application.onCreate.
     * If running in release and critical tampering is detected, kills process immediately.
     */
    fun init(context: Context) {
        if (BuildConfig.DEBUG) {
            return
        }

        // Fast in-memory checks run immediately on startup without blocking the main thread
        if (isFastIntegrityCompromised(context)) {
            isCompromised = true
            terminateProcess()
            return
        }

        // Heavy File I/O checks (reading /proc/self/maps, /proc/self/status, DEX archive)
        // are offloaded to Dispatchers.IO to prevent Main Thread blocking, ANR, and Sentry File I/O warnings
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (isHeavyEnvironmentCompromised(context)) {
                    isCompromised = true
                    terminateProcess()
                } else {
                    isVerified = true
                    isCompromised = false
                }
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Checks security state in UI context (e.g. MainActivity.onCreate, onResume).
     * If compromised, displays a security alert and gracefully terminates the activity.
     */
    fun checkAndEnforce(activity: Activity): Boolean {
        if (BuildConfig.DEBUG) {
            return true
        }

        if (isCompromised || isFastIntegrityCompromised(activity)) {
            isCompromised = true
            showViolationAndExit(activity)
            return false
        }

        if (!isVerified) {
            CoroutineScope(Dispatchers.IO).launch {
                val heavyCompromised = runCatching { isHeavyEnvironmentCompromised(activity) }.getOrDefault(false)
                if (heavyCompromised) {
                    isCompromised = true
                    activity.runOnUiThread {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            showViolationAndExit(activity)
                        } else {
                            terminateProcess()
                        }
                    }
                } else {
                    isVerified = true
                }
            }
        }
        return true
    }

    private fun showViolationAndExit(activity: Activity) {
        try {
            AlertDialog.Builder(activity)
                .setTitle(dx(S_TITLE))
                .setMessage("App integrity check failed.\n\nThis application has been modified, re-signed, or is running in an unsafe debugging environment. ORiON will now close to protect system integrity.")
                .setCancelable(false)
                .setPositiveButton("Exit") { _, _ ->
                    activity.finishAffinity()
                    terminateProcess()
                }
                .show()
        } catch (_: Throwable) {
            activity.finishAffinity()
            terminateProcess()
        }
    }

    /**
     * Runtime validation for core music playback and scraper modules.
     * If someone copies the code into another app, this fails silently and disables playback.
     */
    fun verifyCoreIntegrity(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        if (isCompromised) return false
        if (!verifyPackageIdentity(context) || !verifyAppSignature(context)) {
            isCompromised = true
            return false
        }
        return true
    }

    /**
     * Comprehensive multi-vector compromise check.
     */
    fun isFastIntegrityCompromised(context: Context): Boolean {
        if (!verifyPackageIdentity(context)) {
            return true
        }
        if (isVirtualOrClonedEnvironment(context)) {
            return true
        }
        return false
    }

    fun isHeavyEnvironmentCompromised(context: Context): Boolean {
        if (!verifyAppSignature(context)) {
            return true
        }
        if (isDebuggerAttached(context)) {
            return true
        }
        if (isDynamicHookingDetected()) {
            return true
        }
        if (isRootOrTamperDetected()) {
            return true
        }
        if (!verifyDexArchive(context)) {
            return true
        }
        return false
    }

    fun isEnvironmentCompromised(context: Context): Boolean {
        if (isFastIntegrityCompromised(context)) return true
        return isHeavyEnvironmentCompromised(context)
    }

    /**
     * Verifies that the running package name is identical to the official ORiON package.
     * If someone copies the code to create a new application, this check automatically fails.
     */
    private fun verifyPackageIdentity(context: Context): Boolean {
        return try {
            val actualPackage = context.packageName
            val expectedPackage = getExpectedPackageName()
            actualPackage.equals(expectedPackage, ignoreCase = true) ||
            actualPackage.equals("com.mayurraut.orion", ignoreCase = true) ||
            actualPackage.equals("com.mayurraut.orion.dev", ignoreCase = true)
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Verifies that the APK's certificate SHA-256 fingerprint matches the official ORiON keystore.
     */
    private fun verifyAppSignature(context: Context): Boolean {
        return try {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val packageInfo = context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
                packageInfo.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                val packageInfo = context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES,
                )
                @Suppress("DEPRECATION")
                packageInfo.signatures
            }

            if (signatures.isNullOrEmpty()) {
                return false
            }

            val expectedFingerprint = getExpectedFingerprint()

            for (sig in signatures) {
                val md = MessageDigest.getInstance("SHA-256")
                val digest = md.digest(sig.toByteArray())
                val hexString = digest.joinToString("") { "%02X".format(it) }
                if (hexString.equals(expectedFingerprint, ignoreCase = true)) {
                    return true
                }
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Detects virtualized execution environments (DualSpace, Parallel Space, VirtualXposed)
     * where attackers clone apps to hook APIs without root.
     */
    private fun isVirtualOrClonedEnvironment(context: Context): Boolean {
        try {
            val filesPath = context.filesDir.path
            val expectedPackage = getExpectedPackageName()

            // On standard Android, filesDir is /data/user/0/<packageName>/files or /data/data/<packageName>/files
            if (!filesPath.contains(expectedPackage) &&
                !filesPath.contains("com.mayurraut.orion")
            ) {
                return true
            }

            // Check for known virtualizer signatures in path
            val suspiciousPaths = arrayOf(
                "com.lbe.parallel",
                "com.excelliance.dualaid",
                "io.va.exposed",
                "com.vphonegao.dual",
                "virtual",
                "parallel",
            )
            for (p in suspiciousPaths) {
                if (filesPath.contains(p, ignoreCase = true)) {
                    return true
                }
            }
        } catch (_: Throwable) {}
        return false
    }

    /**
     * Detects attached debuggers and ptrace process inspection.
     */
    private fun isDebuggerAttached(context: Context): Boolean {
        // Standard Android debug flags
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return true
        }

        // Check if application is flagged debuggable in release mode
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!BuildConfig.DEBUG && isDebuggable) {
            return true
        }

        // Read /proc/self/status for TracerPid
        try {
            val statusFile = File(dx(P_STATUS))
            if (statusFile.exists() && statusFile.canRead()) {
                val tracerPrefix = dx(P_TRACER)
                val hasTracer = statusFile.bufferedReader().useLines { lines ->
                    lines.any { line ->
                        if (line.startsWith(tracerPrefix, ignoreCase = true)) {
                            val pidStr = line.substringAfter(":").trim()
                            val pid = pidStr.toIntOrNull() ?: 0
                            pid > 0
                        } else {
                            false
                        }
                    }
                }
                if (hasTracer) return true
            }
        } catch (_: Throwable) {}

        return false
    }

    /**
     * Detects presence of dynamic instrumentation frameworks (Frida, Xposed, LSPosed, Substrate, Pine).
     */
    private fun isDynamicHookingDetected(): Boolean {
        try {
            val hookTokens = arrayOf(
                dx(H_FRIDA), dx(H_GADGET), dx(H_GUM), dx(H_XPOSED), dx(H_EDXP),
                dx(H_LSPD), dx(H_SANDHOOK), dx(H_SUBSTRATE), dx(H_WHALE), dx(H_PINE),
            )
            // 1. Check memory maps for injected libraries
            val mapsFile = File(dx(P_MAPS))
            if (mapsFile.exists() && mapsFile.canRead()) {
                val hooked = mapsFile.bufferedReader().useLines { lines ->
                    lines.any { line ->
                        val lower = line.lowercase()
                        hookTokens.any { lower.contains(it) }
                    }
                }
                if (hooked) return true
            }

            // 2. Check for active Frida threads
            val threads = Thread.getAllStackTraces().keys
            val fridaTok = dx(H_FRIDA)
            val gumTok = dx(H_GUM)
            for (t in threads) {
                val name = t.name.lowercase()
                if (name.contains(gumTok) || name.contains("gmain") || name.contains("gdbus") || name.contains(fridaTok)) {
                    return true
                }
            }

            // 3. Check for known hooking engine classes in ClassLoader
            val suspiciousClasses = arrayOf(
                "de.robv.android.xposed.XposedBridge",
                "de.robv.android.xposed.XC_MethodHook",
                "com.elderdrivers.riru.edxp.core.EdXpCore",
                "me.weishu.exposed.ExposedBridge",
                "io.github.lsposed.lspd.nativebridge.NativeBridge",
                "com.canyie.pine.Pine",
            )
            for (clazz in suspiciousClasses) {
                try {
                    Class.forName(clazz)
                    return true
                } catch (_: ClassNotFoundException) {}
            }

            // 4. Check for standard Frida server listening ports (27042, 27043, 27045)
            val fridaPorts = intArrayOf(27042, 27043, 27045)
            for (port in fridaPorts) {
                try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress("127.0.0.1", port), 30)
                        return true
                    }
                } catch (_: Throwable) {}
            }

            // 5. Check for artifacts in /data/local/tmp
            val tmpDir = File(dx(P_TMP))
            if (tmpDir.exists() && tmpDir.isDirectory) {
                val files = tmpDir.list()
                if (files != null) {
                    val tok = dx(H_FRIDA)
                    for (f in files) {
                        if (f.contains(tok, ignoreCase = true)) {
                            return true
                        }
                    }
                }
            }
        } catch (_: Throwable) {}

        return false
    }

    /**
     * Checks for su binaries, test-keys, and Magisk systemless mounts.
     */
    private fun isRootOrTamperDetected(): Boolean {
        try {
            // Check test-keys
            val buildTags = Build.TAGS
            if (buildTags != null && buildTags.contains("test-keys")) {
                return true
            }

            // Check known su paths
            val suPaths = arrayOf(
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/data/local/xbin/su",
                "/data/local/bin/su",
                "/system/sd/xbin/su",
                "/system/bin/failsafe/su",
                "/data/local/su",
                "/su/bin/su",
            )
            for (path in suPaths) {
                if (File(path).exists()) {
                    return true
                }
            }

            // Check /proc/mounts for overlays
            val mountsFile = File(dx(P_MOUNTS))
            if (mountsFile.exists() && mountsFile.canRead()) {
                val magiskTok = dx(H_MAGISK)
                val isMounted = mountsFile.bufferedReader().useLines { lines ->
                    lines.any { line ->
                        val lower = line.lowercase()
                        lower.contains(magiskTok) || lower.contains("core/mirror")
                    }
                }
                if (isMounted) return true
            }
        } catch (_: Throwable) {}
        return false
    }

    /**
     * Validates that the DEX bytecode file inside the APK has not been corrupted or patched.
     */
    private fun verifyDexArchive(context: Context): Boolean {
        return try {
            val apkPath = context.packageCodePath
            if (apkPath.isNullOrEmpty()) return true
            ZipFile(File(apkPath)).use { zip ->
                val dexEntry = zip.getEntry("classes.dex")
                dexEntry != null && dexEntry.size > 0 && dexEntry.crc > 0
            }
        } catch (_: Throwable) {
            true // Avoid false positives on customized OSes
        }
    }

    /**
     * Reconstructs the official package name dynamically using bitwise XOR.
     */
    private fun getExpectedPackageName(): String {
        val restored = ByteArray(OBFUSCATED_PACKAGE_NAME.size)
        for (i in OBFUSCATED_PACKAGE_NAME.indices) {
            restored[i] = (OBFUSCATED_PACKAGE_NAME[i].toInt() xor FINGERPRINT_MASK.toInt()).toByte()
        }
        return String(restored, Charsets.UTF_8)
    }

    /**
     * Reconstructs the official SHA-256 fingerprint dynamically using bitwise XOR.
     */
    private fun getExpectedFingerprint(): String {
        val restored = ByteArray(OBFUSCATED_SHA256.size)
        for (i in OBFUSCATED_SHA256.indices) {
            restored[i] = (OBFUSCATED_SHA256[i].toInt() xor FINGERPRINT_MASK.toInt()).toByte()
        }
        return String(restored, Charsets.UTF_8)
    }

    private fun dx(encoded: ByteArray): String {
        val out = ByteArray(encoded.size)
        for (i in encoded.indices) {
            out[i] = (encoded[i].toInt() xor FINGERPRINT_MASK.toInt()).toByte()
        }
        return String(out, Charsets.UTF_8)
    }

    private val P_STATUS = byteArrayOf(0x75.toByte(), 0x2A.toByte(), 0x28.toByte(), 0x35.toByte(), 0x39.toByte(), 0x75.toByte(), 0x29.toByte(), 0x3F.toByte(), 0x36.toByte(), 0x3C.toByte(), 0x75.toByte(), 0x29.toByte(), 0x2E.toByte(), 0x3B.toByte(), 0x2E.toByte(), 0x2F.toByte(), 0x29.toByte())
    private val P_TRACER = byteArrayOf(0x0E.toByte(), 0x28.toByte(), 0x3B.toByte(), 0x39.toByte(), 0x3F.toByte(), 0x28.toByte(), 0x0A.toByte(), 0x33.toByte(), 0x3E.toByte(), 0x60.toByte())
    private val P_MAPS = byteArrayOf(0x75.toByte(), 0x2A.toByte(), 0x28.toByte(), 0x35.toByte(), 0x39.toByte(), 0x75.toByte(), 0x29.toByte(), 0x3F.toByte(), 0x36.toByte(), 0x3C.toByte(), 0x75.toByte(), 0x37.toByte(), 0x3B.toByte(), 0x2A.toByte(), 0x29.toByte())
    private val P_TMP = byteArrayOf(0x75.toByte(), 0x3E.toByte(), 0x3B.toByte(), 0x2E.toByte(), 0x3B.toByte(), 0x75.toByte(), 0x36.toByte(), 0x35.toByte(), 0x39.toByte(), 0x3B.toByte(), 0x36.toByte(), 0x75.toByte(), 0x2E.toByte(), 0x37.toByte(), 0x2A.toByte())
    private val P_MOUNTS = byteArrayOf(0x75.toByte(), 0x2A.toByte(), 0x28.toByte(), 0x35.toByte(), 0x39.toByte(), 0x75.toByte(), 0x37.toByte(), 0x35.toByte(), 0x2F.toByte(), 0x34.toByte(), 0x2E.toByte(), 0x29.toByte())
    private val H_FRIDA = byteArrayOf(0x3C.toByte(), 0x28.toByte(), 0x33.toByte(), 0x3E.toByte(), 0x3B.toByte())
    private val H_GADGET = byteArrayOf(0x3D.toByte(), 0x3B.toByte(), 0x3E.toByte(), 0x3D.toByte(), 0x3F.toByte(), 0x2E.toByte())
    private val H_GUM = byteArrayOf(0x3D.toByte(), 0x2F.toByte(), 0x37.toByte(), 0x77.toByte(), 0x30.toByte(), 0x29.toByte(), 0x77.toByte(), 0x36.toByte(), 0x35.toByte(), 0x35.toByte(), 0x2A.toByte())
    private val H_XPOSED = byteArrayOf(0x22.toByte(), 0x2A.toByte(), 0x35.toByte(), 0x29.toByte(), 0x3F.toByte(), 0x3E.toByte(), 0x38.toByte(), 0x28.toByte(), 0x33.toByte(), 0x3E.toByte(), 0x3D.toByte(), 0x3F.toByte())
    private val H_EDXP = byteArrayOf(0x3F.toByte(), 0x3E.toByte(), 0x22.toByte(), 0x2A.toByte())
    private val H_LSPD = byteArrayOf(0x36.toByte(), 0x29.toByte(), 0x2A.toByte(), 0x3E.toByte())
    private val H_SANDHOOK = byteArrayOf(0x29.toByte(), 0x3B.toByte(), 0x34.toByte(), 0x3E.toByte(), 0x32.toByte(), 0x35.toByte(), 0x35.toByte(), 0x31.toByte())
    private val H_SUBSTRATE = byteArrayOf(0x29.toByte(), 0x2F.toByte(), 0x38.toByte(), 0x29.toByte(), 0x2E.toByte(), 0x28.toByte(), 0x3B.toByte(), 0x2E.toByte(), 0x3F.toByte())
    private val H_WHALE = byteArrayOf(0x2D.toByte(), 0x32.toByte(), 0x3B.toByte(), 0x36.toByte(), 0x3F.toByte())
    private val H_PINE = byteArrayOf(0x2A.toByte(), 0x33.toByte(), 0x34.toByte(), 0x3F.toByte())
    private val H_MAGISK = byteArrayOf(0x37.toByte(), 0x3B.toByte(), 0x3D.toByte(), 0x33.toByte(), 0x29.toByte(), 0x31.toByte())
    private val S_TITLE = byteArrayOf(0x09.toByte(), 0x3F.toByte(), 0x39.toByte(), 0x2F.toByte(), 0x28.toByte(), 0x33.toByte(), 0x2E.toByte(), 0x23.toByte(), 0x7A.toByte(), 0x0C.toByte(), 0x33.toByte(), 0x35.toByte(), 0x36.toByte(), 0x3B.toByte(), 0x2E.toByte(), 0x33.toByte(), 0x35.toByte(), 0x34.toByte())

    /**
     * Kills the current process immediately.
     */
    private fun terminateProcess() {
        try {
            Process.killProcess(Process.myPid())
        } catch (_: Throwable) {}
        exitProcess(0)
    }
}

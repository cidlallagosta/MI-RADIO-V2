package com.example.automotive

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.diagnostics.FeedbackReportBuilder

data class NativeRadioAppInfo(
    val packageName: String,
    val label: String,
)

/**
 * Detects and launches the preinstalled native hardware FM radio app on Android
 * car head units (Unisoc/Spreadtrum SC9863A, SPRD s9863a1h10_Natv, XYAuto, Topway, FYT, etc.)
 * where the physical NXP/SI47xx tuner is controlled by the MCU rather than standard Android APIs.
 */
object NativeCarRadioLauncher {

    /**
     * Ordered priority list of well-known automotive MCU FM radio packages.
     */
    val KNOWN_NATIVE_RADIO_PACKAGES: List<String> = listOf(
        "com.xyauto.radio",
        "com.tw.radio",
        "com.syu.radio",
        "com.ts.radio",
        "com.fyt.radio",
        "com.nwd.radio",
        "com.microntek.radio",
        "com.goodocom.radio",
        "com.zjinnova.radio",
        "com.sprd.fmradio",
        "com.android.fmradio",
        "com.mediatek.fmradio",
        "com.qualcomm.qti.fmradio",
        "com.android.radio",
    )

    private val EXCLUDED_KEYWORDS = listOf(
        "spotify",
        "tunein",
        "ivoox",
        "youtube",
        "audible",
        "pocketcasts",
        "podcast",
    )

    /**
     * Pure helper for package-matching rules (also used by JVM unit tests).
     */
    fun isCandidateRadioPackage(
        packageName: String,
        label: String,
        ownPackageName: String,
    ): Boolean {
        val pkg = packageName.lowercase()
        val own = ownPackageName.lowercase()
        if (pkg.isBlank() || pkg == own) return false
        if (EXCLUDED_KEYWORDS.any { pkg.contains(it) }) return false
        if (pkg in KNOWN_NATIVE_RADIO_PACKAGES) return true

        val normalizedLabel = label.lowercase()
        val pkgLooksLikeRadio = pkg.contains("fmradio") ||
            (pkg.contains(".radio") && !pkg.contains("radioline") && !pkg.contains("radioplayer")) ||
            pkg.contains("radio.fm") ||
            pkg.contains("car.radio") ||
            pkg.contains("mcu.radio")

        val labelLooksLikeNativeFm = normalizedLabel.contains("fm radio") ||
            normalizedLabel.contains("radio fm") ||
            normalizedLabel == "radio" ||
            normalizedLabel == "fm"

        return pkgLooksLikeRadio || (labelLooksLikeNativeFm && (pkg.contains("com.android") || pkg.contains("sprd") || pkg.contains("xyauto") || pkg.contains("syu") || pkg.contains("tw.") || pkg.contains("fyt")))
    }

    fun findNativeRadioApp(context: Context): NativeRadioAppInfo? {
        val pm = context.packageManager ?: return null
        val ownPkg = context.packageName

        // 1. Check prioritized known head-unit native FM packages directly
        for (pkg in KNOWN_NATIVE_RADIO_PACKAGES) {
            if (pkg.equals(ownPkg, ignoreCase = true)) continue
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (launchIntent != null) {
                val label = resolveAppLabel(pm, pkg) ?: "Radio FM"
                return NativeRadioAppInfo(packageName = pkg, label = label)
            }
        }

        // 2. Fallback: scan launcher activities declared via <queries> (no QUERY_ALL_PACKAGES needed)
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedList = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        for (info in resolvedList) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
            if (isCandidateRadioPackage(pkg, label, ownPkg)) {
                return NativeRadioAppInfo(
                    packageName = pkg,
                    label = label.ifBlank { "Radio FM" },
                )
            }
        }

        return null
    }

    fun launchNativeRadio(context: Context): NativeRadioAppInfo? {
        val target = findNativeRadioApp(context) ?: return null
        val pm = context.packageManager ?: return null
        val launchIntent = runCatching { pm.getLaunchIntentForPackage(target.packageName) }.getOrNull()
            ?: return null
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(launchIntent)
            FeedbackReportBuilder.logEvent("NativeFM", "Lanzada radio FM nativa: ${target.packageName}")
            target
        }.onFailure {
            FeedbackReportBuilder.logEvent("NativeFM", "Error al abrir ${target.packageName}: ${it.message}")
        }.getOrNull()
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String? {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}

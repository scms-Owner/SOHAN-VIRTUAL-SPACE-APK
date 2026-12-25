package com.example.data

import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

const val PKG_BIGO_LIVE = "sg.bigo.live"
const val PKG_BIGO_LITE = "sg.bigo.live.lite"

data class DeviceCompatInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val bigoInstalled: Boolean,
    val bigoVersionName: String?,
    val bigoLiteInstalled: Boolean,
    val bigoLiteVersionName: String?,
    val workProfileSupported: Boolean,
    val hasActiveWorkProfile: Boolean,
    val dualAppBrand: String,
    val dualAppSupported: Boolean,
    val dualAppFeatureName: String
)

object DeviceCompatHelper {

    fun inspect(context: Context): DeviceCompatInfo {
        val pm = context.packageManager
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Android" }
        val model = Build.MODEL.orEmpty().ifBlank { "Unknown" }
        val androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" }
        val sdkInt = Build.VERSION.SDK_INT

        val bigoVersion = getInstalledVersion(pm, PKG_BIGO_LIVE)
        val bigoLiteVersion = getInstalledVersion(pm, PKG_BIGO_LITE)

        val workProfileSupported = pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val activeProfiles = try {
            dpm?.activeAdmins?.isNotEmpty() == true
        } catch (_: Exception) {
            false
        }

        val mfgLower = manufacturer.lowercase()
        val (brandLabel, featureName, oemPkg) = when {
            mfgLower.contains("samsung") -> Triple("Samsung", "Dual Messenger", "com.samsung.android.da.daagent")
            mfgLower.contains("xiaomi") || mfgLower.contains("redmi") || mfgLower.contains("poco") ->
                Triple("Xiaomi / POCO", "Dual Apps", "com.miui.securitycore")
            mfgLower.contains("oppo") || mfgLower.contains("realme") || mfgLower.contains("oneplus") ->
                Triple("OPPO / Realme / OnePlus", "App Cloner", "com.oplus.multiapp")
            mfgLower.contains("vivo") || mfgLower.contains("iqoo") ->
                Triple("vivo / iQOO", "App Clone", "com.vivo.appclone")
            mfgLower.contains("huawei") || mfgLower.contains("honor") ->
                Triple("Huawei / Honor", "App Twin", "com.huawei.android.hwclone")
            mfgLower.contains("infinix") || mfgLower.contains("transsion") ->
                Triple("Infinix / Transsion", "XClone", null)
            else -> Triple(manufacturer, "Android Work Profile", null)
        }

        val dualAppSupported = oemPkg != null && (
            isPackageInstalled(pm, oemPkg) ||
            mfgLower.contains("samsung") ||
            mfgLower.contains("xiaomi") ||
            mfgLower.contains("redmi") ||
            mfgLower.contains("poco") ||
            mfgLower.contains("oppo") ||
            mfgLower.contains("realme") ||
            mfgLower.contains("oneplus") ||
            mfgLower.contains("vivo") ||
            mfgLower.contains("huawei") ||
            mfgLower.contains("honor") ||
            mfgLower.contains("infinix") ||
            mfgLower.contains("transsion")
        )

        return DeviceCompatInfo(
            manufacturer = manufacturer.replaceFirstChar { it.uppercase() },
            model = model,
            androidVersion = androidVersion,
            sdkInt = sdkInt,
            bigoInstalled = bigoVersion != null,
            bigoVersionName = bigoVersion,
            bigoLiteInstalled = bigoLiteVersion != null,
            bigoLiteVersionName = bigoLiteVersion,
            workProfileSupported = workProfileSupported,
            hasActiveWorkProfile = activeProfiles,
            dualAppBrand = brandLabel,
            dualAppSupported = dualAppSupported,
            dualAppFeatureName = featureName
        )
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getInstalledVersion(pm: PackageManager, packageName: String): String? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            info.versionName ?: "Installed"
        } catch (_: Exception) {
            null
        }
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openPlayStoreListing(context: Context, packageName: String): Boolean {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(marketIntent)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(webIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openDualAppsSettings(context: Context): String {
        val mfg = Build.MANUFACTURER.orEmpty().lowercase()
        val candidates = buildList {
            when {
                mfg.contains("samsung") -> {
                    add(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$DualMessengerActivity")))
                }
                mfg.contains("xiaomi") || mfg.contains("redmi") || mfg.contains("poco") -> {
                    add(Intent().setComponent(ComponentName("com.miui.securitycore", "com.miui.securityspace.ui.activity.DualAppMainActivity")))
                }
                mfg.contains("oppo") || mfg.contains("realme") || mfg.contains("oneplus") -> {
                    add(Intent().setComponent(ComponentName("com.oplus.multiapp", "com.oplus.multiapp.MainActivity")))
                    add(Intent().setComponent(ComponentName("com.coloros.athena", "com.coloros.athena.MainActivity")))
                }
                mfg.contains("vivo") || mfg.contains("iqoo") -> {
                    add(Intent().setComponent(ComponentName("com.vivo.appclone", "com.vivo.appclone.ui.AppCloneActivity")))
                }
                mfg.contains("huawei") || mfg.contains("honor") -> {
                    add(Intent().setComponent(ComponentName("com.huawei.android.hwclone", "com.huawei.android.hwclone.MainActivity")))
                }
            }
            add(Intent(Settings.ACTION_APPLICATION_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return if (intent.action == Settings.ACTION_SETTINGS || intent.action == Settings.ACTION_APPLICATION_SETTINGS) {
                    "Opened Android Settings — search for Dual Apps / Dual Messenger / App Cloner."
                } else {
                    "Opened your device's built-in Dual Apps settings."
                }
            } catch (_: Exception) {
                // Try next fallback
            }
        }
        return "Open your phone Settings manually and search for Dual Apps or App Twin."
    }

    fun openWorkProfileSettings(context: Context): String {
        val candidates = listOf(
            Intent(Settings.ACTION_ADD_ACCOUNT),
            Intent(Settings.ACTION_SYNC_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return "Opened Accounts & Work Profile settings."
            } catch (_: Exception) {
            }
        }
        return "Open Settings → Accounts to configure an Android Work Profile."
    }
}

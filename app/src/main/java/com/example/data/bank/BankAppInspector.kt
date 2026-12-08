package com.example.data.bank

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.domain.model.BankProfile
import com.example.domain.model.InstalledAppSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object BankAppInspector {

    private const val GOOGLE_PLAY_PACKAGE = "com.android.vending"
    private const val OUTDATED_THRESHOLD_DAYS = 90L

    private val BANKING_KEYWORDS = listOf(
        "bank", "pay", "wallet", "finance", "credit", "chase", "citi", "hsbc",
        "barclays", "monzo", "revolut", "wise", "nubank", "santander", "lloyds",
        "halifax", "natwest", "ing", "bbva", "amex", "capitalone", "wells",
        "bofa", "schwab", "fidelity", "paypal", "venmo", "cashapp", "stripe",
        "mbank", "raiffeisen", "unicredit", "bnp", "nordea", "starling", "bunq",
        "n26", "commbank", "anz", "westpac", "nab", "rbc", "td", "scotiabank",
        "icici", "hdfc", "sbi", "axis", "kotak", "gpay", "phonepe", "paytm"
    )

    suspend fun getLaunchableApps(context: Context): List<InstalledAppSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, 0)
                }

                val seen = HashSet<String>()
                resolveInfos.mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                    val combined = "$label $pkg".lowercase()
                    val likelyBank = BANKING_KEYWORDS.any { keyword -> combined.contains(keyword) }
                    InstalledAppSummary(
                        appName = label,
                        packageName = pkg,
                        isLikelyBankingApp = likelyBank
                    )
                }.sortedWith(
                    compareByDescending<InstalledAppSummary> { it.isLikelyBankingApp }
                        .thenBy { it.appName.lowercase() }
                )
            }.getOrDefault(emptyList())
        }

    suspend fun inspectBankApp(context: Context, packageName: String): BankProfile? =
        withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, 0)
                }
                val appInfo = pkgInfo.applicationInfo
                val appName = if (appInfo != null) {
                    runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(packageName)
                } else {
                    packageName
                }

                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.toLong()
                }

                val installer = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val source = pm.getInstallSourceInfo(packageName)
                        source.installingPackageName ?: source.initiatingPackageName
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getInstallerPackageName(packageName)
                    }
                }.getOrNull()

                val lastUpdated = pkgInfo.lastUpdateTime
                val ageDays = if (lastUpdated > 0L) {
                    TimeUnit.MILLISECONDS.toDays(
                        (System.currentTimeMillis() - lastUpdated).coerceAtLeast(0L)
                    )
                } else {
                    0L
                }

                BankProfile(
                    appName = appName,
                    packageName = packageName,
                    versionName = pkgInfo.versionName ?: "Unknown",
                    versionCode = versionCode,
                    installerPackage = installer,
                    installedFromGooglePlay = installer == GOOGLE_PLAY_PACKAGE,
                    lastUpdatedMillis = lastUpdated,
                    daysSinceLastUpdate = ageDays,
                    isLikelyOutdated = ageDays >= OUTDATED_THRESHOLD_DAYS
                )
            }.getOrNull()
        }
}

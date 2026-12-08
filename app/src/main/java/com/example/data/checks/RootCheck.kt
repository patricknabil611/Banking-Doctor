package com.example.data.checks

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException
import java.io.File

class RootCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val findings = mutableListOf<String>()

        val foundBinaries = SU_BINARY_PATHS.filter { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        if (foundBinaries.isNotEmpty()) {
            findings.add("Root binaries/paths: ${foundBinaries.joinToString(", ")}")
        }

        val pm = context.packageManager
        val foundPackages = ROOT_PACKAGES.filter { pkg -> isPackageInstalled(pm, pkg) }
        if (foundPackages.isNotEmpty()) {
            findings.add("Root management packages: ${foundPackages.joinToString(", ")}")
        }

        val buildTags = Build.TAGS.orEmpty()
        if (buildTags.contains("test-keys", ignoreCase = true)) {
            findings.add("Custom/test-keys firmware tag (Build.TAGS=\"$buildTags\")")
        }

        val writablePaths = SYSTEM_PATHS.filter { path ->
            runCatching {
                val file = File(path)
                file.exists() && file.canWrite()
            }.getOrDefault(false)
        }
        if (writablePaths.isNotEmpty()) {
            findings.add("Writable system paths: ${writablePaths.joinToString(", ")}")
        }

        if (findings.isNotEmpty()) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Best-effort root check found indicators of root access or a custom ROM: ${findings.joinToString("; ")}. Banking apps refuse to run on rooted devices or unofficial ROMs because superuser privileges can bypass Android's security sandbox.",
                status = CheckStatus.FAIL,
                riskLevel = RiskLevel.HIGH,
                fixAction = null,
                fixInstructions = "1. If you installed Magisk, SuperSU, KernelSU, or LSPosed, use the manager's built-in uninstall / restore stock boot image option.\n2. If your phone runs a custom ROM or unlocked bootloader, you will need to back up your data, flash your manufacturer's official stock firmware, and re-lock the bootloader.\n3. If you bought this phone second-hand and didn't modify it, contact your device manufacturer or a trusted repair shop.",
                noQuickFixReason = "No quick fix available: Root access, unlocked bootloaders, and custom ROMs cannot be turned off with an Android setting. Restoring official stock firmware is the only reliable fix."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Best-effort check passed: no common su binaries, Magisk/SuperSU packages, test-keys build tags, or writable system paths were found. Note: hidden root tools or an unlocked bootloader may still be flagged by banking apps via Play Integrity.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Keep official unmodified system firmware installed."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Best-effort root check could not complete: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.HIGH,
            fixAction = null,
            fixInstructions = "1. Check your app drawer for root manager apps such as Magisk, SuperSU, or KernelSU.\n2. Confirm your phone is running official stock firmware from the manufacturer.",
            noQuickFixReason = "No quick fix available: Root or custom ROM modifications cannot be toggled off from Settings."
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
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private companion object {
        const val CHECK_ID = "root_access"
        const val CHECK_TITLE = "Root & Custom ROM (Best-Effort)"

        val SU_BINARY_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/su",
            "/system/sbin/su",
            "/vendor/bin/su",
            "/su/bin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/data/local/su",
            "/system/app/Superuser.apk",
            "/data/adb/magisk",
            "/data/adb/ksu",
            "/data/adb/ap"
        )

        val ROOT_PACKAGES = listOf(
            "com.topjohnwu.magisk",
            "io.github.vvb2060.magisk",
            "io.github.huskydg.magisk",
            "me.weishu.kernelsu",
            "me.bmax.apatch",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "com.noshufou.android.su",
            "com.noshufou.android.su.elite",
            "com.thirdparty.superuser",
            "com.yellowes.su",
            "com.kingroot.kinguser",
            "com.kingo.root",
            "com.smedialink.oneclickroot",
            "com.zhiqupk.root.global",
            "de.robv.android.xposed.installer",
            "org.lsposed.manager"
        )

        val SYSTEM_PATHS = listOf(
            "/system",
            "/system/bin",
            "/system/sbin",
            "/system/xbin",
            "/vendor/bin",
            "/sbin",
            "/etc"
        )
    }
}

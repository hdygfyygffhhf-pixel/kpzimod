package com.example.kpzi.engine.loader

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.kpzi.domain.model.CompatibilityLevel
import com.example.kpzi.domain.model.GameDetectionResult
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.LoaderModuleDiagnostic
import com.example.kpzi.domain.model.ModManifest
import com.example.kpzi.domain.model.SmapiStatus
import com.example.kpzi.engine.installer.SmapiRuntimePackage

/**
 * Clean-room CompatibilityEngine: evaluates mod compatibility honestly across 4 tiers.
 * Never marks a mod as Android-verified without explicit evidence.
 */
class CompatibilityEngine {

    fun evaluateInstalledMod(
        manifest: ModManifest,
        installedUniqueIds: Set<String>,
        smapiVersion: String?,
    ): Pair<CompatibilityLevel, String?> {
        // 1. Check missing required dependencies
        val missingDeps = manifest.dependencies
            .filter { it.isRequired && it.uniqueId.isNotBlank() }
            .filter { dep -> installedUniqueIds.none { it.equals(dep.uniqueId, ignoreCase = true) } }

        if (missingDeps.isNotEmpty()) {
            return CompatibilityLevel.INCOMPATIBLE to
                "ขาดมอดที่ต้องใช้: ${missingDeps.joinToString { it.uniqueId }}"
        }

        // 2. Check ContentPackFor dependency
        val contentPackTarget = manifest.contentPackForUniqueId
        if (!contentPackTarget.isNullOrBlank() &&
            installedUniqueIds.none { it.equals(contentPackTarget, ignoreCase = true) }
        ) {
            return CompatibilityLevel.INCOMPATIBLE to
                "ต้องติดตั้งมอดหลัก: $contentPackTarget"
        }

        // 3. Check MinimumApiVersion against configured SMAPI version
        val minApi = manifest.minimumApiVersion
        if (!minApi.isNullOrBlank() && !smapiVersion.isNullOrBlank()) {
            val cleanSmapi = smapiVersion.substringBefore("-")
            if (compareVersions(cleanSmapi, minApi) < 0) {
                return CompatibilityLevel.INCOMPATIBLE to
                    "ต้องการ SMAPI เวอร์ชัน $minApi ขึ้นไป (ปัจจุบัน $cleanSmapi)"
            }
        }

        // 4. Content Packs without custom DLLs are typically portable across platforms
        if (manifest.entryDll.isNullOrBlank() && !contentPackTarget.isNullOrBlank()) {
            return CompatibilityLevel.LIKELY_COMPATIBLE to null
        }

        // 5. DLL mods without explicit Android verification remain UNVERIFIED
        return CompatibilityLevel.UNVERIFIED to null
    }

    fun compareVersions(v1: String, v2: String): Int {
        val p1 = v1.trim().split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val p2 = v2.trim().split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(p1.size, p2.size)
        for (i in 0 until maxLen) {
            val a = p1.getOrElse(i) { 0 }
            val b = p2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}

/**
 * Detects the internal SMAPI game host or a compatible standalone launcher.
 */
class SmapiIntegration(private val context: Context) {

    fun inspectSmapi(preferredVersion: String, detection: GameDetectionResult? = null): SmapiStatus {
        if (embeddedHost(context) != null) {
            val runtime = SmapiRuntimePackage(context.filesDir).state()
            val installed = runtime == SmapiRuntimePackage.State.INSTALLED
            return SmapiStatus(
                isInstalled = installed,
                loaderPackageName = context.packageName,
                targetSmapiVersion = preferredVersion,
                gameLoaderStateLabel = when {
                    runtime == SmapiRuntimePackage.State.INVALID -> "ไฟล์ SMAPI ที่บันทึกไว้เสียหาย กรุณานำเข้า ZIP ที่สมบูรณ์"
                    !installed -> "เลือก ZIP ของ SMAPI สำหรับ Android เพื่อติดตั้งใน Kpzi"
                    detection == null -> "ติดตั้ง SMAPI แล้ว กำลังตรวจสอบตัวเกม"
                    !detection.isGameInstalled -> "ติดตั้ง SMAPI แล้ว กรุณาติดตั้ง Stardew Valley บนเครื่อง"
                    else -> "ติดตั้ง SMAPI ใน Kpzi แล้ว"
                },
                isReadyToLaunch = installed && detection?.isGameInstalled == true,
                hasEmbeddedHost = true,
            )
        }

        val pm = context.packageManager
        val loaderPkg = SMAPI_LOADER_PACKAGES.firstNotNullOfOrNull { pkg ->
            if (pm.getLaunchIntentForPackage(pkg) == null) return@firstNotNullOfOrNull null
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
            }.getOrNull()
        }

        return SmapiStatus(
            isInstalled = loaderPkg != null,
            loaderPackageName = loaderPkg?.packageName,
            targetSmapiVersion = preferredVersion,
            gameLoaderStateLabel = when {
                loaderPkg == null -> "ไม่พบ SMAPI Launcher ที่เปิดได้"
                detection == null -> "พบ SMAPI Launcher กำลังตรวจสอบตัวเกม"
                !detection.isGameInstalled -> "พบ SMAPI Launcher แต่ยังไม่พบเกม Stardew Valley"
                else -> "พบ Launcher ภายนอก ใช้รุ่น Kpzi ที่มีตัวเปิดเกมในตัวเพื่อเล่นจาก Kpzi"
            },
            isReadyToLaunch = false,
            launcherVersion = loaderPkg?.versionName,
        )
    }

    companion object {
        const val SMAPI_LAUNCHER_PACKAGE = "abc.smapi.gameloader"
        private const val EMBEDDED_ACTIVITY_CLASS = "com.example.kpzi.smapi.GameHostActivity"

        internal fun embeddedHost(context: Context): ComponentName? {
            val name = ComponentName(context, EMBEDDED_ACTIVITY_CLASS)
            @Suppress("DEPRECATION")
            val info = try {
                context.packageManager.getActivityInfo(name, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            }
            return name.takeIf { info.enabled && !info.exported }
        }

        private val SMAPI_LOADER_PACKAGES = listOf(
            SMAPI_LAUNCHER_PACKAGE,
            "com.zane.smapiinstaller",
            "com.nrtnarathip.smapiloader",
            "com.smapi.loader",
        )
    }
}

data class PreLaunchReport(
    val canLaunch: Boolean,
    val activeModCount: Int,
    val issueCount: Int,
    val diagnostics: List<LoaderModuleDiagnostic>,
    val blockingReason: String?,
)

/**
 * Clean-room ModRuntime: validates enabled mods, dependencies, and duplicate UniqueIDs before launch.
 */
class ModRuntime(
    private val context: Context,
    private val assetManager: AssetManager,
) {
    fun buildDiagnostics(
        detection: GameDetectionResult,
        smapiStatus: SmapiStatus,
        installedMods: List<InstalledMod>,
    ): PreLaunchReport {
        val runtimeDiag = RuntimeManager().evaluate(detection)
        val assetDiag = assetManager.describeWorkspace()
        val nativeDiag = NativeLibraryManager().inspectNativeLibs(detection)

        val enabledMods = installedMods.filter { it.isEnabled }
        val issueMods = enabledMods.filter { it.issueMessage != null }

        val duplicateIds = enabledMods
            .groupBy { it.uniqueId.lowercase() }
            .filter { it.key.isNotBlank() && it.value.size > 1 }
            .keys

        val modRuntimeDiag = LoaderModuleDiagnostic(
            moduleName = "ModRuntime",
            statusOk = issueMods.isEmpty() && duplicateIds.isEmpty(),
            summaryTh = when {
                duplicateIds.isNotEmpty() -> "พบ UniqueID ซ้ำซ้อน ${duplicateIds.size} รายการ"
                issueMods.isNotEmpty() -> "พบมอดที่มีปัญหา ${issueMods.size} รายการ"
                else -> "ตรวจสอบมอดที่เปิดใช้งาน ${enabledMods.size} ตัวแล้ว"
            },
            detail = "เปิดใช้งาน ${enabledMods.size} / ทั้งหมด ${installedMods.size} มอด",
        )

        val smapiDiag = LoaderModuleDiagnostic(
            moduleName = "SmapiIntegration",
            statusOk = smapiStatus.isInstalled,
            summaryTh = smapiStatus.gameLoaderStateLabel,
            detail = smapiStatus.loaderPackageName ?: "เวอร์ชัน SMAPI ที่ใช้ตรวจความเข้ากันได้ ${smapiStatus.targetSmapiVersion}",
        )

        val blocking = when {
            !detection.isGameInstalled -> "ไม่พบเกม Stardew Valley บนอุปกรณ์นี้ กรุณาติดตั้งตัวเกมแท้จาก Google Play Store ก่อนเปิดเกม"
            !smapiStatus.isInstalled -> smapiStatus.gameLoaderStateLabel
            duplicateIds.isNotEmpty() -> "พบมอดที่มี UniqueID ซ้ำกัน กรุณาปิดหรือลบมอดที่ซ้ำก่อนเริ่มเกม"
            else -> null
        }

        return PreLaunchReport(
            canLaunch = detection.isGameInstalled && blocking == null,
            activeModCount = enabledMods.size,
            issueCount = issueMods.size + duplicateIds.size,
            diagnostics = listOf(runtimeDiag, nativeDiag, assetDiag, smapiDiag, modRuntimeDiag),
            blockingReason = blocking,
        )
    }
}

sealed interface LaunchOutcome {
    data class Launched(val targetPackage: String, val viaSmapi: Boolean) : LaunchOutcome
    data class Blocked(val reason: String) : LaunchOutcome
}

/**
 * Starts the private game host for Play. External apps require an explicit action.
 */
class GameLauncher(private val context: Context) {

    private val newFarmExtra = "com.example.kpzi.extra.NEW_FARM"

    enum class Mode { PLAY_SMAPI, OPEN_SMAPI, PLAY_VANILLA, NEW_FARM }

    fun launch(
        detection: GameDetectionResult,
        smapiStatus: SmapiStatus,
        logManager: LogManager,
        mode: Mode,
        activity: Activity? = null,
    ): LaunchOutcome {
        val viaSmapi = mode != Mode.PLAY_VANILLA
        if (mode != Mode.OPEN_SMAPI && !detection.isGameInstalled) {
            return LaunchOutcome.Blocked("ไม่พบเกม Stardew Valley บนเครื่อง")
        }
        val host = SmapiIntegration.embeddedHost(context)
        if ((mode == Mode.PLAY_SMAPI || mode == Mode.NEW_FARM) && host == null) {
            return LaunchOutcome.Blocked("รุ่นนี้ไม่มีตัวเปิดเกมใน Kpzi กรุณาติดตั้ง APK รุ่นที่มี SMAPI ในตัว")
        }
        val targetPackage = when {
            viaSmapi && host != null -> context.packageName
            viaSmapi -> smapiStatus.loaderPackageName
            else -> detection.packageName
        }
        if (targetPackage.isNullOrBlank()) {
            val msg = "ไม่พบ SMAPI Launcher ที่เปิดได้ กรุณาติดตั้งจากหน้าจัดการ SMAPI"
            logManager.warn("GameLauncher", msg)
            return LaunchOutcome.Blocked(msg)
        }

        val launchIntent = if (viaSmapi && host != null) {
            if (SmapiRuntimePackage(context.filesDir).state() != SmapiRuntimePackage.State.INSTALLED) {
                return LaunchOutcome.Blocked(smapiStatus.gameLoaderStateLabel)
            }
            Intent().setComponent(host).apply {
                if (mode == Mode.NEW_FARM) putExtra(newFarmExtra, true)
            }
        } else {
            context.packageManager.getLaunchIntentForPackage(targetPackage)
        }
        if (launchIntent == null) {
            val msg = "ระบบ Android ไม่อนุญาตให้เปิดแพ็กเกจ $targetPackage โดยตรง"
            logManager.error("GameLauncher", msg)
            return LaunchOutcome.Blocked(msg)
        }

        if (activity == null) launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            (activity ?: context).startActivity(launchIntent)
            logManager.info(
                "GameLauncher",
                "ส่งคำขอเปิดแพ็กเกจ $targetPackage ($mode)",
            )
            LaunchOutcome.Launched(targetPackage = targetPackage, viaSmapi = viaSmapi)
        }.getOrElse { err ->
            val msg = "ไม่สามารถเปิดเกมได้: ${err.localizedMessage ?: "Unknown error"}"
            logManager.error("GameLauncher", msg)
            LaunchOutcome.Blocked(msg)
        }
    }
}

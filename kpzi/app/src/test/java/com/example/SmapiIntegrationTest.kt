package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.data.local.InstalledModRepository
import com.example.kpzi.data.local.KpziDatabase
import com.example.kpzi.domain.model.GameDetectionResult
import com.example.kpzi.engine.installer.ModInstallationEngine
import com.example.kpzi.engine.installer.SmapiRuntimePackage
import com.example.kpzi.engine.loader.AssetManager
import com.example.kpzi.engine.loader.CompatibilityEngine
import com.example.kpzi.engine.loader.GameLauncher
import com.example.kpzi.engine.loader.LaunchOutcome
import com.example.kpzi.engine.loader.LogManager
import com.example.kpzi.engine.loader.SmapiIntegration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SmapiIntegrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val assets = AssetManager(context)
    private val log = LogManager(context, assets)
    private val gamePackage = "com.chucklefish.stardewvalley"
    private val launcherPackage = "abc.smapi.gameloader"
    private val detection = GameDetectionResult(
        isGameInstalled = true,
        packageName = gamePackage,
        versionName = "1.6.15",
        versionCode = 1,
        supportedAbis = listOf("arm64-v8a"),
        isArm64Supported = true,
        androidVersionLabel = "9",
        androidSdkInt = 28,
        availableStorageBytes = 0,
        totalStorageBytes = 0,
        baseApkPath = null,
        splitApkPaths = emptyList(),
        runtimeType = "Mono",
        hasSafModsPermission = false,
        safModsUri = null,
    )

    @Test
    fun `never uses an external launcher for the primary play action`() {
        addLaunchablePackage(launcherPackage, "1.2.3")
        val status = SmapiIntegration(context).inspectSmapi("4.3.2.5", detection)
        assertEquals(launcherPackage, status.loaderPackageName)
        assertEquals("1.2.3", status.launcherVersion)
        assertEquals("4.3.2.5", status.targetSmapiVersion)

        val launcher = GameLauncher(context)
        assertFalse(status.isReadyToLaunch)
        assertTrue(launcher.launch(detection, status, log, GameLauncher.Mode.PLAY_SMAPI) is LaunchOutcome.Blocked)
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)

        launcher.launch(detection, status, log, GameLauncher.Mode.OPEN_SMAPI)
        val setup = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(launcherPackage, setup.component?.packageName)
        assertFalse(setup.hasExtra("IsClickStartGame"))
    }

    @Test
    fun `missing SMAPI never opens the base game unless explicitly chosen`() {
        addLaunchablePackage(gamePackage, "1.6.15")
        val status = SmapiIntegration(context).inspectSmapi("4.3.2.5", detection)
        val launcher = GameLauncher(context)
        assertFalse(status.isReadyToLaunch)
        assertTrue(launcher.launch(detection, status, log, GameLauncher.Mode.PLAY_SMAPI) is LaunchOutcome.Blocked)
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)

        launcher.launch(detection, status, log, GameLauncher.Mode.PLAY_VANILLA)
        assertEquals(gamePackage, shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity.component?.packageName)
    }

    @Test
    fun `an embedded game stays in Kpzi and requires an installed runtime archive`() {
        val host = ComponentName(context, "com.example.kpzi.smapi.GameHostActivity")
        shadowOf(context.packageManager).addActivityIfNotPresent(host).exported = false
        addLaunchablePackage(launcherPackage, "1.1.7")
        val integration = SmapiIntegration(context)
        val launcher = GameLauncher(context)
        val beforeInstall = integration.inspectSmapi("4.3.2.5", detection)
        assertTrue(beforeInstall.hasEmbeddedHost)
        assertFalse(beforeInstall.isReadyToLaunch)
        assertTrue(launcher.launch(detection, beforeInstall, log, GameLauncher.Mode.PLAY_SMAPI) is LaunchOutcome.Blocked)

        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            mapOf(
                "StardewModdingAPI.dll" to "MZtest assembly",
                "smapi-internal/config.json" to "{}",
                "smapi-internal/i18n/default.json" to "{}",
            ).forEach { (name, contents) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents.toByteArray())
                zip.closeEntry()
            }
        }
        val runtime = SmapiRuntimePackage(context.filesDir)
        try {
            runtime.install(bytes.toByteArray().inputStream())
            val coldStart = SmapiIntegration(context).inspectSmapi("4.3.2.5")
            assertTrue(coldStart.hasEmbeddedHost && coldStart.isInstalled)
            assertEquals(context.packageName, coldStart.loaderPackageName)
            assertFalse(coldStart.isReadyToLaunch)
            val afterInstall = integration.inspectSmapi("4.3.2.5", detection)
            assertTrue(afterInstall.isReadyToLaunch)
            assertEquals(
                LaunchOutcome.Launched(context.packageName, viaSmapi = true),
                launcher.launch(detection, afterInstall, log, GameLauncher.Mode.PLAY_SMAPI),
            )
            assertEquals(host, shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity.component)
        } finally {
            runtime.installedArchive.delete()
        }
    }

    @Test
    fun `SMAPI pack contains enabled mod folders at the archive root`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, KpziDatabase::class.java).build()
        try {
            val installer = ModInstallationEngine(
                context, assets, CompatibilityEngine(), log, InstalledModRepository(database.modDao()),
            )
            writeMod("CropPack", "Test.CropPack")
            writeMod("Framework", "Test.Framework")
            writeMod(".Disabled", "Test.Disabled")
            val file = File(context.cacheDir, "export.zip")

            assertEquals(2, installer.exportEnabledModsForSmapi(Uri.fromFile(file)).getOrThrow())
            ZipFile(file).use { zip ->
                assertEquals(
                    setOf("CropPack/manifest.json", "Framework/manifest.json"),
                    zip.entries().asSequence().map { it.name }.toSet(),
                )
                val manifest = zip.getEntry("CropPack/manifest.json")
                assertTrue(zip.getInputStream(manifest).bufferedReader().use { it.readText() }.contains("Test.CropPack"))
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun `disabled and legacy hidden mods stay outside the runtime scan across reopen`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, KpziDatabase::class.java).build()
        fun installer() = ModInstallationEngine(context, assets, CompatibilityEngine(), log, InstalledModRepository(db.modDao()))
        try {
            writeMod("CropPack", "Test.CropPack")
            writeMod(".Old", "Test.Old")
            val first = installer()
            first.rescanInstalledMods(null)
            assertTrue(first.toggleModEnabled("Test.CropPack", null))
            assertFalse(assets.modsRootDir.walk().any { it.name == "manifest.json" })
            val reopened = installer()
            val mods = reopened.rescanInstalledMods(null)
            assertEquals(2, mods.count { !it.isEnabled })
            val archive = File(context.cacheDir, "update.zip")
            ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write("""{"UniqueID":"Test.CropPack","Name":"CropPack","Version":"2.0.0"}""".toByteArray())
                zip.closeEntry()
            }
            val update = reopened.stageLocalZipFile(archive).getOrThrow()
            assertTrue(reopened.commitPendingInstall(update, null) is com.example.kpzi.engine.installer.ModInstallResult.Success)
            assertFalse(assets.modsRootDir.walk().any { it.name == "manifest.json" })
            assertTrue(reopened.toggleModEnabled("Test.Old", null))
            assertTrue(File(assets.modsRootDir, "Old/manifest.json").isFile)
            assertTrue(reopened.uninstallMod("Test.CropPack", null))
        } finally {
            db.close()
        }
    }

    @Test
    fun `system restart cannot start a play timer without a bound game`() {
        val service = org.robolectric.Robolectric.buildService(com.example.kpzi.notifications.PlaytimeTrackingService::class.java).create().get()
        assertEquals(android.app.Service.START_NOT_STICKY, service.onStartCommand(null, 0, 1))
    }

    @Test
    fun `pause resume and interrupted recovery exclude time away from game`() = runBlocking {
        val prefs = com.example.kpzi.data.local.SettingsPreferences(context, "first process")
        prefs.resetPlayStats()
        prefs.startPlaytimeSession(1_000, gameId = "game")
        assertEquals(3L, prefs.stopPlaytimeSession(4_000)?.durationSeconds)
        prefs.startPlaytimeSession(60_000, gameId = "game")
        prefs.checkpointPlaytime(66_000)
        assertNull(prefs.stopPlaytimeSession(67_000, interruptedOnly = true))
        val reopened = com.example.kpzi.data.local.SettingsPreferences(context, "new process")
        assertNull(reopened.settingsFlow.first().activePlaytimeStartMs)
        assertEquals(6L, reopened.stopPlaytimeSession(900_000, interruptedOnly = true)?.durationSeconds)
        assertNull(reopened.stopPlaytimeSession(910_000))
        val stats = reopened.settingsFlow.first()
        assertEquals(9L, stats.totalPlaytimeSeconds)
        assertEquals(1, stats.totalLaunchCount)
    }

    @Test
    fun `releasing the game binding saves one interval even when the service is destroyed`() {
        val controller = org.robolectric.Robolectric.buildService(com.example.kpzi.notifications.PlaytimeTrackingService::class.java).create()
        val service = controller.get()
        val settings = com.example.kpzi.KpziContainer.getInstance(context).settingsPreferences
        val main = shadowOf(android.os.Looper.getMainLooper())
        fun awaitTracking(expected: Boolean) {
            val deadline = System.nanoTime() + 5_000_000_000L
            do {
                main.idle()
                val active = runBlocking { settings.settingsFlow.first().activePlaytimeStartMs != null }
                if (active == expected) return
                Thread.sleep(10)
            } while (System.nanoTime() < deadline)
            throw AssertionError("Expected active game timer = $expected")
        }
        runBlocking { settings.resetPlayStats() }
        val game = Intent().putExtra("gameId", "one-game")
        service.onBind(game)
        awaitTracking(true)
        main.idleFor(java.time.Duration.ofSeconds(4))
        service.onUnbind(game)
        controller.destroy()
        awaitTracking(false)
        main.idleFor(java.time.Duration.ofMinutes(2))
        val stored = runBlocking { settings.settingsFlow.first() }
        assertEquals(4L, stored.totalPlaytimeSeconds)
        assertEquals(1, stored.totalLaunchCount)
    }

    private fun writeMod(folder: String, id: String) {
        val dir = File(assets.modsRootDir, folder).apply { mkdirs() }
        File(dir, "manifest.json").writeText("""{"UniqueID":"$id","Name":"$id","Version":"1.0.0"}""")
    }

    private fun addLaunchablePackage(packageName: String, versionName: String) {
        val manager = shadowOf(context.packageManager)
        manager.installPackage(PackageInfo().apply {
            this.packageName = packageName
            this.versionName = versionName
        })
        val component = ComponentName(packageName, "$packageName.LauncherActivity")
        manager.addActivityIfNotPresent(component).exported = true
        manager.addIntentFilterForActivity(component, IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        })
    }
}

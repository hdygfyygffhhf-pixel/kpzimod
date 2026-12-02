package com.example.kpzi.engine

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.kpzi.data.local.InstalledModRepository
import com.example.kpzi.data.local.KpziDatabase
import com.example.kpzi.engine.installer.BatchStatus
import com.example.kpzi.engine.installer.ModInstallationEngine
import com.example.kpzi.engine.installer.ZipBatchImporter
import com.example.kpzi.engine.installer.ZipBatchState
import com.example.kpzi.engine.loader.AssetManager
import com.example.kpzi.engine.loader.CompatibilityEngine
import com.example.kpzi.engine.loader.LogManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ZipBatchImportTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val work = File(ctx.cacheDir, "zt").apply { deleteRecursively(); mkdirs() }

    private fun manifest(id: String, name: String, ver: String) =
        """{"Name":"$name","Author":"t","Version":"$ver","Description":"d","UniqueID":"$id","EntryDll":"$name.dll"}"""

    /** Builds a zip with the given mod folders; password null = plain. */
    private fun makeZip(fileName: String, mods: List<Triple<String, String, String>>, password: String? = null, aes: Boolean = true): File {
        val src = File(work, "src_$fileName").apply { mkdirs() }
        mods.forEach { (id, name, ver) ->
            File(src, name).apply { mkdirs() }
            File(src, "$name/manifest.json").writeText(manifest(id, name, ver))
            File(src, "$name/$name.dll").writeText("dll-$name")
        }
        val out = File(work, fileName)
        val zf = if (password != null) ZipFile(out, password.toCharArray()) else ZipFile(out)
        val params = ZipParameters().apply {
            if (password != null) {
                isEncryptFiles = true
                encryptionMethod = if (aes) EncryptionMethod.AES else EncryptionMethod.ZIP_STANDARD
                if (aes) aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            }
        }
        src.listFiles()!!.forEach { zf.addFolder(it, params) }
        return out
    }

    @Test fun batchRemovalOnlyDeletesSelectedCurrentModFoldersAndDoesNotFollowLinks() = runBlocking(Dispatchers.IO) {
        val assets = AssetManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, KpziDatabase::class.java).allowMainThreadQueries().build()
        val engine = ModInstallationEngine(ctx, assets, CompatibilityEngine(), LogManager(ctx, assets), InstalledModRepository(db.modDao()))
        val a = File(assets.modsRootDir, "RemoveA").apply { mkdirs() }
        val b = File(assets.disabledModsDir, "RemoveB").apply { mkdirs() }
        val untouched = File(assets.modsRootDir, "Keep").apply { mkdirs() }
        val outside = File(work, "outside").apply { mkdirs() }
        val note = File(outside, "keep.txt").apply { writeText("unchanged") }
        File(a, "manifest.json").writeText(manifest("Test.RemoveA", "RemoveA", "1.0.0"))
        File(b, "manifest.json").writeText(manifest("Test.RemoveB", "RemoveB", "1.0.0"))
        File(untouched, "manifest.json").writeText(manifest("Test.Keep", "Keep", "1.0.0"))
        java.nio.file.Files.createSymbolicLink(File(a, "outside-link").toPath(), outside.toPath())
        try {
            val snap = engine.rescanInstalledMods("4.3.2").associateBy { it.uniqueId }
            val first = snap.getValue("Test.RemoveA")
            val second = snap.getValue("Test.RemoveB")
            val stale = snap.getValue("Test.Keep")
            File(untouched, "manifest.json").writeText(manifest("Test.Keep", "Keep", "2.0.0"))
            val removed = engine.uninstallMods(listOf(first, first, second, stale), "4.3.2")
            assertEquals(listOf(first.uniqueId, second.uniqueId), removed.map { it.uniqueId })
            assertFalse(a.exists())
            assertFalse(b.exists())
            assertTrue(untouched.isDirectory)
            assertEquals("unchanged", note.readText())
            assertEquals("2.0.0", engine.installedMods.value.single { it.uniqueId == stale.uniqueId }.manifest.version)
        } finally {
            File(a, "outside-link").delete()
            a.deleteRecursively()
            b.deleteRecursively()
            untouched.deleteRecursively()
            db.close()
        }
    }

    @Test fun requiredRoomStagesDependenciesAcrossZipsAndRejectsWrongVersion() = runBlocking(Dispatchers.IO) {
        val assets = AssetManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, KpziDatabase::class.java).allowMainThreadQueries().build()
        val compatibility = CompatibilityEngine()
        val engine = ModInstallationEngine(ctx, assets, compatibility, LogManager(ctx, assets), InstalledModRepository(db.modDao()))
        val batch = ZipBatchImporter(engine, compatibility::compareVersions) {}
        val main = File(work, "required-main.zip")
        ZipOutputStream(main.outputStream()).use { archive ->
            archive.putNextEntry(ZipEntry("Main/manifest.json"))
            val data = manifest("Test.Main", "Main", "1.0.0").dropLast(1) +
                ""","Dependencies":[{"UniqueID":"Test.Required","MinimumVersion":"2.0.0"}]}"""
            archive.write(data.toByteArray())
            archive.closeEntry()
            archive.putNextEntry(ZipEntry("Main/Main.dll"))
            archive.write(byteArrayOf(1, 2))
            archive.closeEntry()
        }
        val wrong = makeZip("required-wrong.zip", listOf(Triple("Test.Required", "Required", "1.0.0")))
        val valid = makeZip("required-valid.zip", listOf(Triple("Test.Required", "Required", "2.0.0")))
        val room = com.example.kpzi.coop.RoomModRules(true, true, "4.3.2.5", listOf(
            com.example.kpzi.coop.RoomMod("Test.Main", "Main", "1.0.0", "t", emptyList()),
            com.example.kpzi.coop.RoomMod("Test.Required", "Required", "2.0.0", "t", emptyList()),
        ))
        suspend fun run(vararg zips: File) = batch.runValidated(zips.map(Uri::fromFile), room.smapiVersion) { pending ->
            com.example.kpzi.coop.planRoomModInstall(room, engine.rescanInstalledMods(room.smapiVersion), pending, room.smapiVersion, true)
        }
        try {
            run(main, wrong)
            assertEquals(2, batch.state.value?.failedCount)
            assertTrue(engine.rescanInstalledMods(room.smapiVersion).isEmpty())
            run(main)
            assertEquals(1, batch.state.value?.failedCount)
            assertTrue(engine.rescanInstalledMods(room.smapiVersion).isEmpty())
            run(main, valid)
            assertEquals(2, batch.state.value?.okCount)
            assertEquals(setOf("Test.Main", "Test.Required"), engine.rescanInstalledMods(room.smapiVersion).map { it.uniqueId }.toSet())
        } finally {
            File(assets.modsRootDir, "Main").deleteRecursively()
            File(assets.modsRootDir, "Required").deleteRecursively()
            db.close()
        }
    }

    @Test
    fun importsAnArchiveLargerThanTheOldSizeLimit() = runBlocking(Dispatchers.IO) {
        val assets = AssetManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, KpziDatabase::class.java).allowMainThreadQueries().build()
        val archive = File(work, "Mods.zip")
        val compat = CompatibilityEngine()
        val engine = ModInstallationEngine(ctx, assets, compat, LogManager(ctx, assets), InstalledModRepository(db.modDao()))
        val importer = ZipBatchImporter(engine, compat::compareVersions) {}
        val installed = File(assets.modsRootDir, "Large ZIP")
        // CI can exercise the old limit cheaply. Use the same path with a real ZIP64 file for release verification.
        val sizeMiB = if (System.getenv("KPZI_TEST_ZIP64") == "1") 4096L else 501L
        val payloadSize = sizeMiB * 1024L * 1024L
        val block = ByteArray(1024 * 1024)
        val crc = CRC32().apply { repeat(sizeMiB.toInt()) { update(block) } }
        try {
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("Mods/Large/manifest.json"))
                zip.write(manifest("Test.LargeZip", "Large ZIP", "1.0.0").toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("Mods/Large/assets.bin").apply {
                    method = ZipEntry.STORED
                    size = payloadSize
                    this.crc = crc.value
                })
                repeat(sizeMiB.toInt()) { zip.write(block) }
                zip.closeEntry()
            }
            importer.run(listOf(Uri.fromFile(archive))) { "4.3.2" }
            val item = importer.state.value!!.items.single()
            assertEquals(item.detail, BatchStatus.OK, item.status)
            assertEquals(payloadSize, File(installed, "assets.bin").length())
            assertEquals(listOf("Test.LargeZip"), engine.installedMods.value.map { it.uniqueId })
            assertFalse(ctx.cacheDir.listFiles().orEmpty().any { it.name.startsWith("pick_") || it.name.startsWith("stage_") })
        } finally {
            archive.delete()
            installed.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun hiddenSystemModAndBatchImportWithPasswords() = runBlocking(Dispatchers.IO) {
        val assets = AssetManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, KpziDatabase::class.java).allowMainThreadQueries().build()
        val logLines = mutableListOf<String>()
        val logs = LogManager(ctx, assets)
        val engine = ModInstallationEngine(ctx, assets, CompatibilityEngine(), logs, InstalledModRepository(db.modDao()))
        val compat = CompatibilityEngine()

        // our own mod, installed and loaded
        val coop = File(assets.modsRootDir, "KpziCoop").apply { mkdirs() }
        File(coop, "manifest.json").writeText(manifest("Kpzi.Coop", "Kpzi Co-op", "1.1.0"))
        File(coop, "KpziCoop.dll").writeText("x")
        // plus one ordinary mod already installed (old version) to test update/duplicate logic
        val existing = File(assets.modsRootDir, "Alpha").apply { mkdirs() }
        File(existing, "manifest.json").writeText(manifest("Test.Alpha", "Alpha", "1.0.0"))

        val visible = engine.rescanInstalledMods("4.3.2")
        assertEquals(listOf("Test.Alpha"), visible.map { it.uniqueId })
        assertTrue("KpziCoop folder must stay in Mods/", File(assets.modsRootDir, "KpziCoop/KpziCoop.dll").exists())
        assertFalse(engine.toggleModEnabled("Kpzi.Coop", "4.3.2"))
        assertFalse(engine.uninstallMod("Kpzi.Coop", "4.3.2"))
        assertTrue(File(assets.modsRootDir, "KpziCoop/KpziCoop.dll").exists())

        val files = listOf(
            makeZip("alpha-2.zip", listOf(Triple("Test.Alpha", "Alpha", "2.0.0"))),                 // update
            makeZip("alpha-2-copy.zip", listOf(Triple("Test.Alpha", "Alpha", "2.0.0"))),            // same version again
            makeZip("beta.zip", listOf(Triple("Test.Beta", "Beta", "1.0.0")), "secret-AES", true),  // AES password, 1 wrong try
            makeZip("gamma.zip", listOf(Triple("Test.Gamma", "Gamma", "1.0.0")), "hunter2", false), // ZipCrypto
            makeZip("delta.zip", listOf(Triple("Test.Delta", "Delta", "1.0.0")), "nope", true),     // user skips
            makeZip("pack.zip", listOf(Triple("Test.P1", "PackOne", "1.0.0"), Triple("Test.P2", "PackTwo", "1.0.0"))),
            makeZip("coop.zip", listOf(Triple("Kpzi.Coop", "KpziCoop", "9.9.9"))),
            File(work, "broken.zip").apply { writeText("this is not a zip") },
        )
        File(work, "alpha-2-copy.zip").let { copyOf -> /* identical bytes but different name */ }
        val uris = files.map { Uri.fromFile(it) }

        val importer = ZipBatchImporter(engine, compat::compareVersions) { logLines += it }
        val passwordsAsked = mutableListOf<String>()
        val responder = launch(Dispatchers.Default) {
            var betaAttempts = 0
            importer.state.collect { st ->
                val p = st?.prompt ?: return@collect
                passwordsAsked += "${p.name}:wrong=${p.wrong}"
                when (p.name) {
                    "beta.zip" -> importer.submitPassword((if (betaAttempts++ == 0) "wrong-pass" else "secret-AES").toCharArray())
                    "gamma.zip" -> importer.submitPassword("hunter2".toCharArray())
                    "delta.zip" -> importer.skipPassword()
                }
            }
        }
        importer.run(uris) { "4.3.2" }
        responder.cancel()

        val st: ZipBatchState = importer.state.value!!
        st.items.forEach { println("ITEM ${it.name} -> ${it.status} | ${it.detail?.replace("\n", " ; ")}") }
        val byName = st.items.associateBy { it.name }
        assertTrue(st.finished)
        assertEquals(BatchStatus.OK, byName["alpha-2.zip"]!!.status)
        assertEquals(BatchStatus.SKIPPED, byName["alpha-2-copy.zip"]!!.status)
        assertEquals(BatchStatus.OK, byName["beta.zip"]!!.status)
        assertEquals(BatchStatus.OK, byName["gamma.zip"]!!.status)
        assertEquals(BatchStatus.SKIPPED, byName["delta.zip"]!!.status)
        assertEquals(BatchStatus.OK, byName["pack.zip"]!!.status)
        assertEquals(BatchStatus.FAILED, byName["coop.zip"]!!.status)
        assertEquals(BatchStatus.FAILED, byName["broken.zip"]!!.status)
        assertEquals(listOf("beta.zip:wrong=false", "beta.zip:wrong=true", "gamma.zip:wrong=false", "delta.zip:wrong=false"), passwordsAsked)

        val after = engine.rescanInstalledMods("4.3.2").associateBy { it.uniqueId }
        assertEquals(setOf("Test.Alpha", "Test.Beta", "Test.Gamma", "Test.P1", "Test.P2"), after.keys)
        assertEquals("2.0.0", after["Test.Alpha"]!!.manifest.version)
        assertFalse(after.containsKey("Test.Delta"))
        // the real KpziCoop mod was not touched by the zip that tried to replace it
        assertEquals("x", File(assets.modsRootDir, "KpziCoop/KpziCoop.dll").readText())
        // passwords never reach the log
        val logText = logLines.joinToString("\n") + logs.logs.value.joinToString("\n") { it.message }
        listOf("wrong-pass", "secret-AES", "hunter2", "nope").forEach { assertFalse("log leaked a password", logText.contains(it)) }
        db.close()
    }
}

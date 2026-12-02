package com.example.kpzi.saves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.TemporaryFolder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GameSaveStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private lateinit var saves: File
    private lateinit var backups: File
    private lateinit var lock: File
    private lateinit var store: GameSaveStore
    private val slot = "Fern_918273645"

    @Before fun setup() {
        saves = temporary.newFolder("Saves")
        backups = File(temporary.root, "backups")
        lock = File(temporary.root, "game.lock")
        store = GameSaveStore(saves, backups, lock)
    }

    @Test fun realMetadataComesFromRootFieldsAndDetectsCoop() {
        val dir = farm(slot)
        File(dir, slot).writeText(main(farmhands = "<Farmer><name>Guest</name></Farmer>"))
        val result = store.inventory()
        val save = result.saves.single()
        assertEquals("Fern Farm", save.farm)
        assertEquals("Fern", save.farmer)
        assertEquals(14, save.day)
        assertEquals(2, save.season)
        assertEquals(3, save.year)
        assertEquals(52430L, save.gold)
        assertEquals(46056123L, save.playMillis)
        assertEquals(1_340_323_200_000L + 7_300_000 * 60_000L, save.lastPlayed)
        assertEquals("7", save.map)
        assertEquals("1.6.15", save.version)
        assertEquals(FarmMode.COOP, save.mode)
        assertEquals(dir.listFiles()!!.sumOf { it.length() }, result.totalBytes)
        assertTrue(result.capacity > 0)
    }

    @Test fun previewsInstallsAndCanRoundTripBackup() {
        val staged = archive(slot)
        assertNull(staged.existingFingerprint)
        assertFalse(File(saves, slot).exists())
        assertEquals(FarmMode.SOLO, staged.save.mode)
        assertNull(store.commit(staged, false, "1.6.15.3"))
        val saved = store.inventory().saves.single()
        assertEquals(staged.save.farm, saved.farm)
        val backup = store.delete(slot)
        assertFalse(File(saves, slot).exists())
        assertEquals(listOf(backup), store.listBackups())
        assertEquals(setOf("$slot/$slot", "$slot/SaveGameInfo"), ZipFile(backup).use { zip ->
            zip.entries().toList().map { it.name }.toSet()
        })
        val restored = store.stageZip { backup.inputStream() }
        store.commit(restored, false, "1.6.15.3")
        assertEquals(saved.gold, store.inventory().saves.single().gold)
    }

    @Test fun refusesReplacementWithoutConsentAndBacksUpBeforeReplacing() {
        val dir = farm(slot, "Original")
        val stage = archive(slot)
        assertNotNull(stage.existingFingerprint)
        expect(SaveIssue.CHANGED) { store.commit(stage, false, null) }
        assertTrue(File(dir, "SaveGameInfo").readText().contains("Original"))
        val backup = requireNotNull(store.commit(stage, true, "1.6.15.3"))
        ZipFile(backup).use { zip ->
            val summary = zip.getInputStream(zip.getEntry("$slot/SaveGameInfo")).bufferedReader().readText()
            assertTrue(summary.contains("Original"))
        }
        assertEquals("Fern Farm", store.inventory().saves.single().farm)
    }

    @Test fun backupFailureStopsDeleteAndReplacement() {
        val dir = farm(slot, "Keep me")
        backups.writeText("not a directory")
        val stage = archive(slot)
        expect(SaveIssue.BACKUP_FAILED) { store.delete(slot) }
        expect(SaveIssue.BACKUP_FAILED) { store.commit(stage, true, null) }
        assertTrue(File(dir, "SaveGameInfo").readText().contains("Keep me"))
    }

    @Test fun staleReplacementApprovalCannotReplaceUpdatedSave() {
        val original = farm(slot, "Original")
        val stage = archive(slot)
        File(original, "SaveGameInfo").writeText(info("Changed after preview"))
        expect(SaveIssue.CHANGED) { store.commit(stage, true, null) }
        assertTrue(File(original, "SaveGameInfo").readText().contains("Changed after preview"))
        assertTrue(store.listBackups().isEmpty())
    }

    @Test fun blocksTraversalForeignFilesMultipleSavesAndTruncatedZip() {
        val entries = validEntries(slot)
        for (unsafe in listOf("../outside.txt", "/outside.txt", "D:/outside.txt", "$slot/..\\outside.txt")) {
            expect(SaveIssue.UNSAFE_PATH) { stage(entries + (unsafe to byteArrayOf(1))) }
        }
        expect(SaveIssue.WRONG_TYPE) { stage(entries + ("$slot/unknown.apk" to byteArrayOf(1))) }
        expect(SaveIssue.MULTIPLE_FARMS) { stage(entries + validEntries("Birch_123")) }
        val broken = zip(entries).dropLast(15).toByteArray()
        expect(SaveIssue.INVALID_ARCHIVE) { store.stageZip { ByteArrayInputStream(broken) } }
        assertTrue(saves.listFiles().orEmpty().isEmpty())
        assertFalse(File(temporary.root, "outside.txt").exists())
    }

    @Test fun rejectsBadXmlMissingPairAndSavesFromNewerGame() {
        val entries = validEntries(slot)
        expect(SaveIssue.MISSING_FILES) { stage(entries - "$slot/$slot") }
        expect(SaveIssue.INVALID_SAVE) { stage(entries + ("$slot/$slot" to "<SaveGame><player/></SaveGam".toByteArray())) }
        expect(SaveIssue.INVALID_SAVE) { stage(entries + ("$slot/SaveGameInfo" to ("<!DOCTYPE Farmer SYSTEM \"file:///etc/hosts\">" + info()).toByteArray())) }
        expect(SaveIssue.INVALID_SAVE) { stage(entries + ("$slot/$slot" to "<SaveGame><player/></SaveGame>".toByteArray())) }
        expect(SaveIssue.INVALID_SAVE) { stage(entries + ("$slot/SaveGameInfo" to info("Another Farm").toByteArray())) }
        val fromNewer = stage(entries + ("$slot/$slot" to main(version = "1.7.2").toByteArray()))
        expect(SaveIssue.NEWER_VERSION) { store.commit(fromNewer, false, "1.6.15.3") }
        assertTrue(saves.listFiles().orEmpty().isEmpty())
    }

    @Test fun supportsFlatArchivesWithLegacyCompressedGame() {
        val compressed = ByteArrayOutputStream().also { output ->
            DeflaterOutputStream(output).bufferedWriter().use { it.write(main()) }
        }.toByteArray()
        val stage = stage(mapOf("SaveGameInfo" to info().toByteArray(), slot to compressed))
        assertEquals(slot, stage.save.slot)
        assertNull(store.commit(stage, false, "1.6.15.1"))
    }

    @Test fun refusesSymlinkAndProtectsOtherSlots() {
        val other = farm("Birch_123")
        val external = temporary.newFolder("outside")
        val victim = File(external, "outside.txt").apply { writeText("keep") }
        Files.createSymbolicLink(File(saves, slot).toPath(), external.toPath())
        expect(SaveIssue.UNSAFE_PATH) { store.delete(slot) }
        expect(SaveIssue.UNSAFE_PATH) { store.delete("../outside") }
        assertTrue(victim.isFile)
        assertTrue(other.isDirectory)
    }

    @Test fun gameLeaseBlocksWritesButAllowsRefresh() {
        val original = farm(slot)
        val pending = archive("Birch_123")
        RandomAccessFile(lock, "rw").use { storage ->
            storage.channel.lock().use {
                assertEquals(1, store.inventory().saves.size)
                expect(SaveIssue.GAME_RUNNING) { store.delete(slot) }
                expect(SaveIssue.GAME_RUNNING) { store.commit(pending, false, null) }
            }
        }
        assertTrue(original.isDirectory)
        assertNull(store.commit(pending, false, null))
    }

    @Test fun interruptedReplacementRestoresOriginalBeforeNextLaunch() {
        val original = farm(slot, "Restore me")
        val journal = File(temporary.root, ".kpzi-save-work/replace").apply { mkdirs() }
        File(journal, "slot").writeText(slot)
        assertTrue(original.renameTo(File(journal, "previous")))
        store.prepareForGame()
        assertEquals("Restore me", store.inventory().saves.single().farm)
        assertFalse(journal.exists())
    }

    private fun farm(name: String, title: String = "Fern Farm") = File(saves, name).apply {
        mkdirs()
        File(this, name).writeText(main())
        File(this, "SaveGameInfo").writeText(info(title))
    }

    private fun info(title: String = "Fern Farm") = """
        <Farmer><name>Fern</name><farmName>$title</farmName><money>52430</money>
        <millisecondsPlayed>46056123</millisecondsPlayed><saveTime>7300000</saveTime>
        <dayOfMonthForSaveGame>14</dayOfMonthForSaveGame><seasonForSaveGame>2</seasonForSaveGame>
        <yearForSaveGame>3</yearForSaveGame><gameVersion>1.6.15</gameVersion>
        <items><Item><name>Not the farmer</name><money>1</money></Item></items></Farmer>
    """.trimIndent()

    private fun main(farmhands: String = "", version: String = "1.6.15") =
        "<SaveGame><player><name>Fern</name><farmName>Fern Farm</farmName></player><gameVersion>$version</gameVersion>" +
            "<uniqueIDForThisGame>918273645</uniqueIDForThisGame><whichFarm>7</whichFarm>" +
            "<farmhands>$farmhands</farmhands><locations><GameLocation/></locations></SaveGame>"

    private fun validEntries(name: String) =
        mapOf("$name/$name" to main().toByteArray(), "$name/SaveGameInfo" to info().toByteArray())

    private fun archive(name: String) = stage(validEntries(name))

    private fun stage(entries: Map<String, ByteArray>) = store.stageZip { ByteArrayInputStream(zip(entries)) }

    private fun zip(entries: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { stream ->
            for ((path, bytes) in entries) {
                stream.putNextEntry(ZipEntry(path))
                stream.write(bytes)
                stream.closeEntry()
            }
        }
    }.toByteArray()

    private fun expect(issue: SaveIssue, operation: () -> Unit) {
        try {
            operation()
            fail("expected $issue")
        } catch (failure: SaveFailure) {
            assertEquals(issue, failure.issue)
        }
    }
}

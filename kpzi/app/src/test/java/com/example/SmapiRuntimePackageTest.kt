package com.example

import com.example.kpzi.engine.installer.SmapiRuntimePackage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class SmapiRuntimePackageTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `install places the runtime files at the archive root`() {
        val installer = SmapiRuntimePackage(folder.root)
        installer.install(zip(validEntries))

        ZipFile(installer.installedArchive).use { runtime ->
            assertEquals(
                setOf("StardewModdingAPI.dll", "smapi-internal/config.json", "smapi-internal/i18n/default.json"),
                runtime.entries().asSequence().map { it.name }.toSet(),
            )
        }
    }

    @Test
    fun `a cold start recognizes a previously imported archive and rejects a broken archive`() {
        val firstRun = SmapiRuntimePackage(folder.root)
        assertEquals(SmapiRuntimePackage.State.MISSING, firstRun.state())
        firstRun.install(zip(validEntries))
        val nextRun = SmapiRuntimePackage(folder.root)
        assertEquals(SmapiRuntimePackage.State.INSTALLED, nextRun.state())
        nextRun.installedArchive.writeText("incomplete archive after storage corruption")
        assertEquals(SmapiRuntimePackage.State.INVALID, SmapiRuntimePackage(folder.root).state())
    }

    @Test
    fun `rejecting an incomplete or unsafe update preserves the installed runtime`() {
        val installer = SmapiRuntimePackage(folder.root)
        installer.install(zip(validEntries))
        val installed = installer.installedArchive.readBytes()

        val incomplete = validEntries - "$root/smapi-internal/config.json"
        val unsafe = validEntries + ("$root/smapi-internal/../another.dll" to "wrong")
        for (entries in listOf(incomplete, unsafe)) {
            assertTrue(runCatching { installer.install(zip(entries)) }.isFailure)
            assertArrayEquals(installed, installer.installedArchive.readBytes())
        }
    }

    private fun zip(entries: Map<String, String>) = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray().inputStream()

    private val root = "SMAPI-Android-4.3.2.5"
    private val validEntries = mapOf(
        "$root/StardewModdingAPI.dll" to "MZtest assembly",
        "$root/smapi-internal/config.json" to "{}",
        "$root/smapi-internal/i18n/default.json" to "{}",
    )
}

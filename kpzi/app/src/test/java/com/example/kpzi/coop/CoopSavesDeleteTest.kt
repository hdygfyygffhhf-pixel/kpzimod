package com.example.kpzi.coop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CoopSavesDeleteTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun farm(saves: File, name: String) = File(saves, name).apply {
        mkdirs()
        File(this, name).writeText("main")
        File(this, "SaveGameInfo").writeText("info")
        File(this, name + "_old").writeText("old")
    }

    @Test
    fun deletesOnlyThatFarmFolder() {
        val saves = tmp.newFolder("Saves")
        val a = farm(saves, "Alpha_1"); val b = farm(saves, "Beta_2")
        val outside = tmp.newFile("keep.txt")
        assertEquals(CoopSaves.DeleteResult.Deleted, CoopSaves.delete(saves, "Alpha_1"))
        assertTrue(!a.exists()); assertTrue(b.isDirectory); assertTrue(File(b, "Beta_2").isFile); assertTrue(outside.isFile)
    }

    @Test
    fun refusesPathsOutsideSaves() {
        val saves = tmp.newFolder("Saves")
        val victim = tmp.newFolder("Victim"); File(victim, "x").writeText("x")
        for (bad in listOf("..", ".", "", "../Victim", "a/../../Victim", "/etc", "..\\Victim")) {
            assertEquals("slot '$bad'", CoopSaves.DeleteResult.Unsafe, CoopSaves.delete(saves, bad))
        }
        assertTrue(File(victim, "x").isFile)
    }

    @Test
    fun refusesSymlinkOutOfSaves() {
        val saves = tmp.newFolder("Saves")
        val victim = tmp.newFolder("Victim"); File(victim, "x").writeText("x")
        java.nio.file.Files.createSymbolicLink(File(saves, "Link_1").toPath(), victim.toPath())
        assertEquals(CoopSaves.DeleteResult.Unsafe, CoopSaves.delete(saves, "Link_1"))
        assertTrue(File(victim, "x").isFile)
    }

    @Test
    fun missingFarmIsNotFound() {
        val saves = tmp.newFolder("Saves")
        assertEquals(CoopSaves.DeleteResult.NotFound, CoopSaves.delete(saves, "Nope_9"))
    }
}

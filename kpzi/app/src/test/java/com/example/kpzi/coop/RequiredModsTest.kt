package com.example.kpzi.coop

import com.example.kpzi.domain.model.CompatibilityLevel
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.ModDependency
import com.example.kpzi.domain.model.ModManifest
import org.junit.Assert.*
import org.junit.Test

class RequiredModsTest {
    private fun mod(id: String, version: String = "1.2.0", enabled: Boolean = true, dependencies: List<ModDependency> = emptyList()) =
        InstalledMod(id, id, "", ModManifest(id, id, "Author", version, "", null, null, null, dependencies, emptyList()),
            enabled, CompatibilityLevel.UNVERIFIED)

    private val root = mod("Author.Root")
    private val draft = ModRoomDraft(enabled = true, ids = setOf("author.root"))
    private fun snapshot(vararg mods: InstalledMod) = RoomModSnapshot("1.6.15.3", "4.3.2.5", mods.toList())
    private fun room(rules: RoomModRules) = CoopRoom("123456", "Farm", 1, 4, "open", false, false,
        "1.6.15.3", "Host", modRules = rules)

    @Test fun classifiesMissingWrongDisabledExtraAndReady() {
        val rules = makeRoomModRules(draft.copy(onlyAllowed = true), snapshot(root))
        val room = room(rules)
        assertEquals(RoomModStatus.MISSING, checkRoomMods(room, snapshot()).rows.single().status)
        assertEquals(RoomModStatus.WRONG_VERSION, checkRoomMods(room, snapshot(mod(root.uniqueId, "1.2.0-beta"))).rows.single().status)
        assertEquals(RoomModStatus.DISABLED, checkRoomMods(room, snapshot(mod(root.uniqueId, enabled = false))).rows.single().status)
        val extra = checkRoomMods(room, snapshot(root, mod("Extra.Mod")))
        assertEquals(RoomModStatus.UNAPPROVED, extra.extra.single().status)
        assertFalse(extra.canJoin)
        assertTrue(checkRoomMods(room, snapshot(root)).canJoin)
        assertFalse(checkRoomMods(room, snapshot(root).copy(smapi = "4.3.2.1")).canJoin)
        assertFalse(checkRoomMods(room, snapshot(root).copy(game = null)).canJoin)
    }

    @Test fun dependenciesAreExpandedAndCheckedWithEnabledVersions() {
        val dependent = mod("Author.Root", dependencies = listOf(ModDependency("Author.Dep", "1.2")))
        val child = mod("Author.Dep")
        val room = room(makeRoomModRules(draft, snapshot(dependent, child)).copy(exactVersions = false))
        assertEquals(2, room.modRules?.mods?.size)
        assertEquals(RoomModStatus.DEPENDENCY, checkRoomMods(room, snapshot(dependent, mod(child.uniqueId, "1.2-beta"))).rows.first().status)
        assertEquals(RoomModStatus.DEPENDENCY, checkRoomMods(room, snapshot(dependent, mod(child.uniqueId, enabled = false))).rows.first().status)
        assertTrue(checkRoomMods(room, snapshot(dependent, child)).canJoin)
        assertThrows(ModRuleError::class.java) { makeRoomModRules(draft, snapshot(dependent)) }
    }

    @Test fun androidSmapiVersionUsesAssemblyMetadataInsteadOfUpstreamLabel() {
        val bytes = ByteArray(512)
        val buffer = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        fun copy(text: String, offset: Int, charset: java.nio.charset.Charset = Charsets.US_ASCII) {
            text.toByteArray(charset).copyInto(bytes, offset)
        }
        buffer.putShort(8, 42)
        buffer.putShort(10, 6)
        buffer.putShort(12, 1)
        copy("ProductVersion\u0000", 14, Charsets.UTF_16LE)
        copy("4.3.2\u0000", 44, Charsets.UTF_16LE)
        buffer.putShort(8, 48)
        val offset = 100
        copy("BSJB", offset)
        buffer.putInt(offset + 12, 12)
        copy("v4.0.30319\u0000", offset + 16)
        buffer.putShort(offset + 30, 2)
        buffer.putInt(offset + 32, 80)
        buffer.putInt(offset + 36, 32)
        copy("#Strings", offset + 40)
        buffer.putInt(offset + 52, 120)
        buffer.putInt(offset + 56, 24)
        copy("#US", offset + 60)
        copy("get_ApiVersionForAndroid\u0000", offset + 81)
        bytes[offset + 121] = 15
        copy("4.3.2.5", offset + 122, Charsets.UTF_16LE)
        assertEquals("4.3.2.5", com.example.kpzi.engine.installer.SmapiRuntimePackage.assemblyVersion(bytes))
    }

    @Test fun validOfficialSourcePagesOnly() {
        assertEquals("https://www.nexusmods.com/stardewvalley/mods/1915", urlFromUpdateKey("Nexus:1915@Android"))
        assertNotNull(trustedModUrl("https://github.com/Author/Mod/releases/tag/v1.2"))
        assertNull(trustedModUrl("https://github.com/Author/Mod/archive/zzz.zip"))
        assertNull(trustedModUrl("https://github.com@wrong.invalid/Author/Mod"))
        assertNull(trustedModUrl("https://www.nexusmods.com.evil.invalid/stardewvalley/mods/1915"))
    }
}

package com.example

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AssetLibraryV1Test {

    private fun locateRepoRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull { File(it, "ASSET_MANIFEST.md").exists() }
            ?: error("Could not locate repository root from working directory")
    }

    @Test
    fun `universal asset library v1 structure, profiles, and vanguard release gate are intact`() {
        val root = locateRepoRoot()
        assertTrue(File(root, "tools/asset_library_manager.py").exists())
        assertTrue(File(root, "game_assets/scripts/asset_library_manager.py").exists())
        assertTrue(File(root, "asset_library/RENDERER_PROFILES.json").exists())
        assertTrue(File(root, "licenses/CC0_1_0_EVIDENCE.json").exists())
        assertTrue(File(root, "projects/VANGUARD_MK_IV/approved/release_gate.json").exists())
        assertTrue(File(root, "projects/TITAN_LAST_PILOT/approved/release_gate.json").exists())

        val adapter = Moshi.Builder().build().adapter(Map::class.java)

        @Suppress("UNCHECKED_CAST")
        val profilesDoc = adapter.fromJson(File(root, "asset_library/RENDERER_PROFILES.json").readText()) as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val profiles = profilesDoc["profiles"] as Map<String, Any?>
        assertEquals(setOf("android-gles3", "android-filament", "godot4"), profiles.keys)

        @Suppress("UNCHECKED_CAST")
        val vgGate = adapter.fromJson(File(root, "projects/VANGUARD_MK_IV/approved/release_gate.json").readText()) as Map<String, Any?>
        assertEquals(false, vgGate["device_qa_passed"])
        @Suppress("UNCHECKED_CAST")
        val approvedModels = vgGate["approved_apk_models"] as List<String>
        assertEquals(5, approvedModels.size)

        @Suppress("UNCHECKED_CAST")
        val titanGate = adapter.fromJson(File(root, "projects/TITAN_LAST_PILOT/approved/release_gate.json").readText()) as Map<String, Any?>
        assertFalse((titanGate["allow_apk_release_export_when_locked"] as? Boolean) ?: true)
    }

    @Test
    fun `cc0 license evidence ledger verifies all external library assets`() {
        val root = locateRepoRoot()
        val adapter = Moshi.Builder().build().adapter(Map::class.java)
        @Suppress("UNCHECKED_CAST")
        val evDoc = adapter.fromJson(File(root, "licenses/CC0_1_0_EVIDENCE.json").readText()) as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val evidence = evDoc["evidence"] as List<Map<String, Any?>>
        assertTrue("Expected >= 15 verified CC0 records", evidence.size >= 15)
        evidence.forEach { rec ->
            assertEquals(true, rec["verified"])
            assertTrue((rec["source_url"] as String).startsWith("https://"))
            assertTrue((rec["license_url"] as String).startsWith("https://"))
            assertTrue((rec["sha256"] as String).isNotBlank())
        }
    }
}

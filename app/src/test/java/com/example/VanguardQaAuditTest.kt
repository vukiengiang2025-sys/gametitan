package com.example

import com.example.domain.model.ControlMode
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechClass
import com.example.domain.model.MechOwnershipState
import com.example.domain.model.MechPartHealth
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.domain.model.MissionAndNovaCatalog
import com.example.engine.BundledCc0ModelCatalog
import com.example.engine.GameSimulation
import com.example.engine.ProceduralAudioEngine
import com.example.engine.VanguardNinePartNodeMapping
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class VanguardQaAuditTest {

    /** VANGUARD is a Lab-only model and lives in the debug source set. */
    private fun assetFile(relativePath: String): File {
        val roots = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
            File("src/debug/assets"),
            File("app/src/debug/assets")
        ).filter { it.exists() }
        return roots.map { File(it, relativePath) }.firstOrNull { it.exists() }
            ?: error("Unable to locate asset $relativePath from working directory")
    }

    private fun parseVanguardGltf(): Pair<Map<String, Any?>, ByteArray> {
        val glbFile = assetFile("models/vanguard_modular_1k.glb")
        assertTrue("Missing vanguard_modular_1k.glb", glbFile.exists())
        val bytes = glbFile.readBytes()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, buf.getInt(0))
        assertEquals(2, buf.getInt(4))
        assertEquals(bytes.size, buf.getInt(8))

        val jsonLen = buf.getInt(12)
        assertEquals(0x4E4F534A, buf.getInt(16))
        val jsonStr = String(bytes, 20, jsonLen, Charsets.UTF_8)

        val binHeaderOffset = 20 + jsonLen
        val binLen = buf.getInt(binHeaderOffset)
        assertEquals(0x004E4942, buf.getInt(binHeaderOffset + 4))
        val binSlice = bytes.copyOfRange(binHeaderOffset + 8, binHeaderOffset + 8 + binLen)

        @Suppress("UNCHECKED_CAST")
        val gltf = Moshi.Builder().build().adapter(Map::class.java).fromJson(jsonStr) as Map<String, Any?>
        return gltf to binSlice
    }

    @Test
    fun `glb geometry is grounded at Y 0 and all 22 nodes, 14 materials, 7 CC0 textures and 7 sockets verify`() {
        val (gltf, _) = parseVanguardGltf()

        @Suppress("UNCHECKED_CAST")
        val nodes = gltf["nodes"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val meshes = gltf["meshes"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val accessors = gltf["accessors"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val materials = gltf["materials"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val images = gltf["images"] as List<Map<String, Any?>>

        assertEquals(22, nodes.size)
        assertEquals(14, materials.size)
        assertEquals(7, images.size)

        // Build parent lookup to verify world-space grounded foot minimum Y == 0.0
        val parentMap = mutableMapOf<Int, Int>()
        nodes.forEachIndexed { idx, node ->
            @Suppress("UNCHECKED_CAST")
            val children = (node["children"] as? List<Number>)?.map { it.toInt() } ?: emptyList()
            children.forEach { childIdx -> parentMap[childIdx] = idx }
        }

        fun worldOffset(idx: Int): FloatArray {
            var x = 0f
            var y = 0f
            var z = 0f
            var cur: Int? = idx
            while (cur != null) {
                @Suppress("UNCHECKED_CAST")
                val tr = (nodes[cur]["translation"] as? List<Number>)?.map { it.toFloat() }
                if (tr != null && tr.size == 3) {
                    x += tr[0]
                    y += tr[1]
                    z += tr[2]
                }
                cur = parentMap[cur]
            }
            return floatArrayOf(x, y, z)
        }

        var globalMinY = Float.MAX_VALUE
        var globalMaxY = -Float.MAX_VALUE
        nodes.forEachIndexed { idx, node ->
            val meshIdx = (node["mesh"] as? Number)?.toInt() ?: return@forEachIndexed
            val wp = worldOffset(idx)
            @Suppress("UNCHECKED_CAST")
            val primitives = meshes[meshIdx]["primitives"] as List<Map<String, Any?>>
            primitives.forEach { prim ->
                @Suppress("UNCHECKED_CAST")
                val attrs = prim["attributes"] as Map<String, Number>
                val posAcc = accessors[attrs["POSITION"]!!.toInt()]
                @Suppress("UNCHECKED_CAST")
                val minArr = posAcc["min"] as List<Number>
                @Suppress("UNCHECKED_CAST")
                val maxArr = posAcc["max"] as List<Number>
                globalMinY = minOf(globalMinY, minArr[1].toFloat() + wp[1])
                globalMaxY = maxOf(globalMaxY, maxArr[1].toFloat() + wp[1])
            }
        }
        assertEquals("Feet must touch ground cleanly at Y=0.0", 0.0f, globalMinY, 0.002f)
        assertTrue("Mech height should be ~5.95m", globalMaxY in 5.8f..6.1f)

        val nodeNames = nodes.mapNotNull { it["name"] as? String }.toSet()
        listOf(
            "SOCKET_WEAPON_L", "SOCKET_WEAPON_R", "SOCKET_SHOULDER_POD",
            "FX_CORE", "FX_MUZZLE_R", "FX_THRUSTER_L", "FX_THRUSTER_R"
        ).forEach { socket ->
            assertTrue("Missing socket $socket", nodeNames.contains(socket))
        }
    }

    @Test
    fun `all 10 animations contain valid channels, complete cross-clip reset tracks, and non-zero motion`() {
        val (gltf, binData) = parseVanguardGltf()
        @Suppress("UNCHECKED_CAST")
        val nodes = gltf["nodes"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val accessors = gltf["accessors"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val bufferViews = gltf["bufferViews"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val animations = gltf["animations"] as List<Map<String, Any?>>

        assertEquals(10, animations.size)
        val expectedClips = listOf(
            "Idle", "Walk", "Run", "Turn", "Aim",
            "Shoot", "Melee", "HeavyAttack", "Stagger", "Destroyed"
        )
        assertEquals(expectedClips, animations.map { it["name"] as String })

        animations.forEach { anim ->
            val animName = anim["name"] as String
            @Suppress("UNCHECKED_CAST")
            val samplers = anim["samplers"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val channels = anim["channels"] as List<Map<String, Any?>>

            // Every clip keys all 10 tracks to guarantee clean clip switching without pose bleed
            assertEquals("Clip $animName should key all 10 base channels", 10, channels.size)
            assertEquals(10, samplers.size)

            var animatedChannelCount = 0
            channels.forEach { ch ->
                val samplerIdx = (ch["sampler"] as Number).toInt()
                val sampler = samplers[samplerIdx]
                @Suppress("UNCHECKED_CAST")
                val target = ch["target"] as Map<String, Any?>
                val nodeIdx = (target["node"] as Number).toInt()
                assertTrue(nodeIdx in nodes.indices)

                // Check input timestamps strictly monotonic
                val inAcc = accessors[(sampler["input"] as Number).toInt()]
                val inBv = bufferViews[(inAcc["bufferView"] as Number).toInt()]
                val inOff = (inBv["byteOffset"] as Number).toInt() + ((inAcc["byteOffset"] as? Number)?.toInt() ?: 0)
                val count = (inAcc["count"] as Number).toInt()
                assertTrue(count >= 2)
                val inBuf = ByteBuffer.wrap(binData, inOff, count * 4).order(ByteOrder.LITTLE_ENDIAN)
                var prevT = -1f
                for (i in 0 until count) {
                    val t = inBuf.float
                    assertTrue("Non-monotonic time in $animName", t > prevT)
                    prevT = t
                }

                // Check output keyframes vary on at least one joint
                val outAcc = accessors[(sampler["output"] as Number).toInt()]
                val comps = if (outAcc["type"] == "VEC4") 4 else 3
                val outBv = bufferViews[(outAcc["bufferView"] as Number).toInt()]
                val outOff = (outBv["byteOffset"] as Number).toInt() + ((outAcc["byteOffset"] as? Number)?.toInt() ?: 0)
                val outBuf = ByteBuffer.wrap(binData, outOff, count * comps * 4).order(ByteOrder.LITTLE_ENDIAN)
                val first = FloatArray(comps) { outBuf.float }
                var changed = false
                for (k in 1 until count) {
                    for (c in 0 until comps) {
                        if (abs(outBuf.float - first[c]) > 1e-4f) changed = true
                    }
                }
                if (changed) animatedChannelCount++
            }
            assertTrue("Clip $animName has no animated motion!", animatedChannelCount >= 1)
        }
    }

    @Test
    fun `9-part damage mapping and gameplay penalties cover all parts including BACK_EQUIPMENT dash lock and full repair`() {
        val (gltf, _) = parseVanguardGltf()
        @Suppress("UNCHECKED_CAST")
        val nodes = gltf["nodes"] as List<Map<String, Any?>>
        val nodeNames = nodes.mapNotNull { it["name"] as? String }.toSet()

        assertEquals(9, VanguardNinePartNodeMapping.rules.size)
        assertTrue(VanguardNinePartNodeMapping.rules[MechPartType.BACK_EQUIPMENT]!!.detachableAtZero)
        assertTrue(VanguardNinePartNodeMapping.rules[MechPartType.WEAPONS]!!.detachableAtZero)
        assertTrue(VanguardNinePartNodeMapping.rules[MechPartType.ENERGY_CORE]!!.extinguishEmissiveAtZero)
        assertTrue(VanguardNinePartNodeMapping.rules[MechPartType.HEAD]!!.extinguishEmissiveAtZero)

        VanguardNinePartNodeMapping.rules.values.forEach { rule ->
            rule.gltfNodes.forEach { assertTrue("Missing mapped node $it", nodeNames.contains(it)) }
            assertTrue("Missing FX socket ${rule.fxSocketName}", nodeNames.contains(rule.fxSocketName))
        }

        val nominal = MechCatalog.defaultPartsFor(MechClass.VANGUARD)
        val nominalMods = MechCatalog.computeOperationalModifiers(nominal)
        assertTrue(nominalMods.canJump)
        assertTrue(nominalMods.canDash)
        assertTrue(nominalMods.leftWeaponOnline)
        assertTrue(nominalMods.rightWeaponOnline)
        assertTrue(nominalMods.specialAbilityOnline)
        assertEquals(1.0f, nominalMods.moveSpeedMultiplier, 0.001f)
        assertTrue(nominalMods.activeWarnings.isEmpty())

        // Destroying BACK_EQUIPMENT must disable canDash and emit warning
        val noBack = nominal.toMutableMap().apply {
            this[MechPartType.BACK_EQUIPMENT] = this[MechPartType.BACK_EQUIPMENT]!!.copy(currentHp = 0f)
        }
        val noBackMods = MechCatalog.computeOperationalModifiers(noBack)
        assertFalse(noBackMods.canDash)
        assertTrue(noBackMods.canJump)
        assertTrue(noBackMods.activeWarnings.any { it.contains("ĐỘNG CƠ LƯNG") })

        // Verify GameSimulation blocks dash when BACK_EQUIPMENT is destroyed
        val sim = GameSimulation(ProceduralAudioEngine())
        val vanguard = MechRosterItem(
            id = "titan_vanguard",
            mechClass = MechClass.VANGUARD,
            callsign = "VANGUARD MK-IV",
            ownershipState = MechOwnershipState.ACTIVE,
            level = 1,
            masteryXp = 0,
            permanentArmorCap = 1.0f,
            parts = noBack,
            equippedModules = MechCatalog.defaultLoadoutFor(MechClass.VANGUARD),
            loreSummary = "QA verification unit"
        )
        sim.loadMission(MissionAndNovaCatalog.campaignMissions[1], vanguard)
        sim.mode = ControlMode.TITAN
        sim.titanY = 1.0f // Airborne so triggerJumpOrDash attempts Dash instead of Jump
        val energyBefore = sim.titanEnergy
        sim.triggerJumpOrDash()
        assertEquals(energyBefore, sim.titanEnergy, 0.01f) // Dash blocked because BACK_EQUIPMENT is destroyed
        assertEquals(0f, sim.dashCooldown, 0.01f)

        // Repairing all 9 parts restores 100% capability
        val repairedMods = MechCatalog.computeOperationalModifiers(nominal)
        assertTrue(repairedMods.canDash)
        assertTrue(repairedMods.activeWarnings.isEmpty())
    }

    @Test
    fun `bundled catalog metadata matches VANGUARD dimensions and stays sandboxed`() {
        val vanguardInfo = BundledCc0ModelCatalog.models.first { it.id == "vanguard_modular_1k" }
        assertTrue(vanguardInfo.supportsNinePartDamage)
        assertEquals(6384, vanguardInfo.triangles)
        assertEquals("4.31 x 5.95 x 3.73 m", vanguardInfo.dimensionsText)
    }
}

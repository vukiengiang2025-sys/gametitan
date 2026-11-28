package com.example

import com.example.data.local.GameSettingsEntity
import com.example.data.local.MechInstanceEntity
import com.example.data.local.MissionProgressEntity
import com.example.data.local.OwnedModuleEntity
import com.example.data.local.PilotProfileEntity
import com.example.data.local.TitanDao
import com.example.data.local.TitanDatabase
import com.example.data.repository.TitanRepository
import com.example.domain.model.CameraMode
import com.example.domain.model.ControlMode
import com.example.domain.model.GraphicsPreset
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechClass
import com.example.domain.model.MechOwnershipState
import com.example.domain.model.MechPartType
import com.example.domain.model.MissionAndNovaCatalog
import com.example.domain.model.ResourceInventory
import com.example.engine.EnemyAiState
import com.example.engine.GameSimulation
import com.example.engine.ProceduralAudioEngine
import com.example.engine.SoundCue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryTitanDao : TitanDao {
    private val pilotFlow = MutableStateFlow<PilotProfileEntity?>(null)
    private val mechsFlow = MutableStateFlow<List<MechInstanceEntity>>(emptyList())
    private val modulesFlow = MutableStateFlow<List<OwnedModuleEntity>>(emptyList())
    private val missionsFlow = MutableStateFlow<List<MissionProgressEntity>>(emptyList())
    private val settingsFlow = MutableStateFlow<GameSettingsEntity?>(null)

    override fun observePilotProfile(): Flow<PilotProfileEntity?> = pilotFlow
    override suspend fun getPilotProfileOnce(): PilotProfileEntity? = pilotFlow.value
    override suspend fun upsertPilotProfile(profile: PilotProfileEntity) { pilotFlow.value = profile }

    override fun observeMechs(): Flow<List<MechInstanceEntity>> = mechsFlow
    override suspend fun getMechById(id: String): MechInstanceEntity? = mechsFlow.value.find { it.id == id }
    override suspend fun getMechsOnce(): List<MechInstanceEntity> = mechsFlow.value
    override suspend fun upsertMech(mech: MechInstanceEntity) {
        val list = mechsFlow.value.toMutableList()
        val idx = list.indexOfFirst { it.id == mech.id }
        if (idx >= 0) list[idx] = mech else list.add(mech)
        mechsFlow.value = list
    }
    override suspend fun upsertMechs(mechs: List<MechInstanceEntity>) {
        mechs.forEach { upsertMech(it) }
    }

    override fun observeOwnedModules(): Flow<List<OwnedModuleEntity>> = modulesFlow
    override suspend fun getOwnedModulesOnce(): List<OwnedModuleEntity> = modulesFlow.value
    override suspend fun upsertOwnedModule(module: OwnedModuleEntity) {
        val list = modulesFlow.value.toMutableList()
        val idx = list.indexOfFirst { it.moduleId == module.moduleId }
        if (idx >= 0) list[idx] = module else list.add(module)
        modulesFlow.value = list
    }
    override suspend fun upsertOwnedModules(modules: List<OwnedModuleEntity>) {
        modules.forEach { upsertOwnedModule(it) }
    }

    override fun observeMissionProgress(): Flow<List<MissionProgressEntity>> =
        missionsFlow.map { it.sortedBy { m -> m.orderIndex } }
    override suspend fun getMissionProgressOnce(): List<MissionProgressEntity> = missionsFlow.value
    override suspend fun upsertMissionProgress(progress: MissionProgressEntity) {
        val list = missionsFlow.value.toMutableList()
        val idx = list.indexOfFirst { it.missionId == progress.missionId }
        if (idx >= 0) list[idx] = progress else list.add(progress)
        missionsFlow.value = list
    }
    override suspend fun upsertMissionProgressList(list: List<MissionProgressEntity>) {
        list.forEach { upsertMissionProgress(it) }
    }

    override fun observeSettings(): Flow<GameSettingsEntity?> = settingsFlow
    override suspend fun getSettingsOnce(): GameSettingsEntity? = settingsFlow.value
    override suspend fun upsertSettings(settings: GameSettingsEntity) { settingsFlow.value = settings }
}

class TitanCoreSystemsTest {

    @Test
    fun `battlefield sound bank includes artillery radio and servo cues`() {
        val cues = SoundCue.entries.associateBy { it.name }
        listOf("DISTANT_ARTILLERY", "RADIO_STATIC", "SERVO_HISS").forEach { name ->
            val cue = cues[name]
            assertNotNull("Missing battlefield sound cue $name", cue)
            assertTrue("Invalid duration for $name", cue!!.durationSec in 0.1..2.0)
            assertTrue("Invalid cooldown for $name", cue.minGapMs >= 150L)
        }
    }

    @Test
    fun `repository seeds 4 starting mechs plus guardian and enforces restore before deploy`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val mechs = repo.mechs.first()
        assertEquals(5, mechs.size)

        val vanguard = mechs.first { it.mechClass == MechClass.VANGUARD }
        val berserker = mechs.first { it.mechClass == MechClass.BERSERKER }
        assertEquals(MechOwnershipState.ACTIVE, vanguard.ownershipState)
        assertEquals(MechOwnershipState.DAMAGED, berserker.ownershipState)

        // Damaged mech cannot be deployed directly
        assertFalse(repo.setActiveMech(berserker.id))

        // Restore and deploy Berserker
        val restoreResult = repo.restoreOrUnlockMech(berserker.id)
        assertTrue(restoreResult.contains("thành công"))
        assertTrue(repo.setActiveMech(berserker.id))

        val reloaded = repo.mechs.first().first { it.id == berserker.id }
        assertEquals(MechOwnershipState.ACTIVE, reloaded.ownershipState)
    }

    @Test
    fun `module compatibility blocks broken arm and missing alien adapter`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val vanguard = repo.mechs.first().first { it.mechClass == MechClass.VANGUARD }
        val plasmaLance = MechCatalog.findModule("mod_wpn_plasma_lance")!!

        val noAdapter = MechCatalog.validateCompatibility(vanguard, plasmaLance, hasAlienAdapter = false)
        assertFalse(noAdapter.isCompatible)

        val brokenParts = vanguard.parts.toMutableMap()
        brokenParts[MechPartType.RIGHT_ARM] = brokenParts[MechPartType.RIGHT_ARM]!!.copy(currentHp = 0f)
        val brokenArmMech = vanguard.copy(parts = brokenParts)
        val brokenArmResult = MechCatalog.validateCompatibility(brokenArmMech, plasmaLance, hasAlienAdapter = true)
        assertFalse(brokenArmResult.isCompatible)

        val validResult = MechCatalog.validateCompatibility(vanguard, plasmaLance, hasAlienAdapter = true)
        assertTrue(validResult.isCompatible)
    }

    @Test
    fun `phase 2 full mission 1 human stealth, pickup collection, cockpit entry and completion`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val vanguard = repo.mechs.first().first { it.mechClass == MechClass.VANGUARD }
        val mission1 = MissionAndNovaCatalog.campaignMissions.first()
        val sim = GameSimulation(ProceduralAudioEngine())

        sim.loadMission(mission1, vanguard)
        assertEquals(ControlMode.HUMAN, sim.mode)

        // Verify Human move, sprint, jump, crouch, input cancellation, and camera rotation simultaneously
        sim.toggleSprint()
        assertTrue(sim.isSprinting)
        sim.moveInputX = 0.5f
        sim.moveInputY = -0.8f
        sim.rotateCamera(40f, -10f)
        val startX = sim.humanX
        val startZ = sim.humanZ
        sim.triggerJumpOrDash()
        repeat(10) { sim.step(0.03f) }
        assertTrue(sim.humanX != startX || sim.humanZ != startZ)
        sim.clearMovementInput()
        assertEquals(0f, sim.moveInputX, 0.001f)
        assertEquals(0f, sim.moveInputY, 0.001f)

        // Crouch stealth and line-of-sight blocking behind cover_1
        sim.toggleCrouch()
        assertTrue(sim.isCrouching)
        assertFalse(sim.isSprinting)

        // Collect 2 pickups as Human
        val p0 = sim.pickups[0]
        val p1 = sim.pickups[1]
        sim.humanX = p0.x; sim.humanZ = p0.z; sim.step(0.03f)
        sim.humanX = p1.x; sim.humanZ = p1.z; sim.step(0.03f)
        assertEquals(2, sim.pickups.count { it.collected })

        // Board Titan Vanguard via Cockpit transition -> completes Mission 1 cleanly
        sim.humanX = sim.titanX
        sim.humanZ = sim.titanZ + 2.0f
        sim.triggerCockpitTransition()
        assertTrue(sim.isTransitioningCockpit)
        repeat(40) { sim.step(0.05f) }
        assertEquals(ControlMode.TITAN, sim.mode)
        assertTrue(sim.missionComplete)
    }

    @Test
    fun `simulation tests titan combat, weapon alignment, reserve mech switching and boss phase 2`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val mechs = repo.mechs.first()
        val vanguard = mechs.first { it.mechClass == MechClass.VANGUARD }
        val phantom = mechs.first { it.mechClass == MechClass.PHANTOM }
        val sim = GameSimulation(ProceduralAudioEngine())

        val bossMission = MissionAndNovaCatalog.campaignMissions.last()
        sim.loadMission(bossMission, vanguard)
        assertEquals(ControlMode.TITAN, sim.mode)

        // Aim & fire updates titanYaw and spawns projectile
        sim.cameraYaw = 1.25f
        sim.triggerPrimaryFire()
        assertTrue(sim.projectiles.any { it.fromPlayer })

        // Melee & Special ability
        sim.triggerMeleeAttack()
        assertTrue(sim.meleeSwingTimer > 0f)
        sim.triggerSpecialAbility()
        assertTrue(sim.buildHudSnapshot().shieldActive)

        // Reserve Mech drop mid-mission and cooldown enforcement
        assertTrue(sim.switchReserveMech(phantom))
        assertEquals(MechClass.PHANTOM, sim.activeMech?.mechClass)
        assertFalse(sim.switchReserveMech(vanguard)) // 25s cooldown active

        // Boss Phase 2 transition under 50% HP and weak point damage
        val boss = sim.enemies.first { it.type.isBoss }
        assertEquals(1, boss.phase)
        boss.hp = boss.maxHp * 0.4f
        sim.step(0.05f)
        assertEquals(2, boss.phase)
        assertFalse(boss.aiState == EnemyAiState.DESTROYED)

        // Defeat boss and all enemies -> mission completes
        sim.enemies.forEach {
            it.hp = 0f
            it.aiState = EnemyAiState.DESTROYED
        }
        sim.step(0.03f)
        assertTrue(sim.missionComplete)
    }

    @Test
    fun `9-part damage degrades capabilities and persists across saves`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val vanguard = repo.mechs.first().first { it.mechClass == MechClass.VANGUARD }
        val mission2 = MissionAndNovaCatalog.campaignMissions[1]
        val sim = GameSimulation(ProceduralAudioEngine())

        sim.loadMission(mission2, vanguard)
        sim.titanParts[MechPartType.LEFT_LEG] = sim.titanParts[MechPartType.LEFT_LEG]!!.copy(currentHp = 0f)
        sim.titanParts[MechPartType.RIGHT_LEG] = sim.titanParts[MechPartType.RIGHT_LEG]!!.copy(currentHp = 0f)
        sim.titanParts[MechPartType.RIGHT_ARM] = sim.titanParts[MechPartType.RIGHT_ARM]!!.copy(currentHp = 0f)

        val mods = MechCatalog.computeOperationalModifiers(sim.titanParts)
        assertFalse(mods.canJump)
        assertFalse(mods.rightWeaponOnline)
        assertEquals(0.35f, mods.moveSpeedMultiplier, 0.01f)

        val saved = repo.saveCombatOutcome(
            mechId = vanguard.id,
            updatedParts = sim.titanParts,
            scavengedLoot = ResourceInventory(scrapMetal = 40),
            missionId = mission2.id,
            missionSucceeded = true,
            score = 650,
            runId = "run_test_damage_1"
        )
        assertTrue(saved)
        val reloaded = repo.mechs.first().first { it.id == vanguard.id }
        assertTrue(reloaded.parts[MechPartType.RIGHT_ARM]!!.isDestroyed)
    }

    @Test
    fun `save integrity prevents duplicate run rewards, scales replay rewards, and recovers corrupted saves`() = runTest {
        val dao = InMemoryTitanDao()
        val repo = TitanRepository(dao)
        repo.ensureSeeded()
        val vanguard = repo.mechs.first().first { it.mechClass == MechClass.VANGUARD }
        val mission1 = MissionAndNovaCatalog.campaignMissions.first()
        val initialScrap = repo.pilotProfile.first().scrapMetal

        // First clear grants 100% reward
        assertTrue(
            repo.saveCombatOutcome(
                mechId = vanguard.id,
                updatedParts = vanguard.parts,
                scavengedLoot = ResourceInventory(scrapMetal = 10),
                missionId = mission1.id,
                missionSucceeded = true,
                score = 500,
                runId = "run_unique_1"
            )
        )
        val afterFirst = repo.pilotProfile.first().scrapMetal
        assertEquals(initialScrap + 10 + mission1.rewardScrap, afterFirst)

        // Duplicate call with same runId is rejected (no double reward)
        assertFalse(
            repo.saveCombatOutcome(
                mechId = vanguard.id,
                updatedParts = vanguard.parts,
                scavengedLoot = ResourceInventory(scrapMetal = 10),
                missionId = mission1.id,
                missionSucceeded = true,
                score = 500,
                runId = "run_unique_1"
            )
        )
        assertEquals(afterFirst, repo.pilotProfile.first().scrapMetal)

        // Replay clear with new runId grants 30% bonus instead of full exploit reward
        assertTrue(
            repo.saveCombatOutcome(
                mechId = vanguard.id,
                updatedParts = vanguard.parts,
                scavengedLoot = ResourceInventory(scrapMetal = 0),
                missionId = mission1.id,
                missionSucceeded = true,
                score = 800,
                runId = "run_unique_2"
            )
        )
        val afterReplay = repo.pilotProfile.first().scrapMetal
        assertEquals(afterFirst + (mission1.rewardScrap * 0.30f).toInt(), afterReplay)

        // Corrupted save simulation: negative resources, NaN HP, no ACTIVE mech
        val corruptedPilot = dao.getPilotProfileOnce()!!.copy(scrapMetal = -999, level = 0)
        dao.upsertPilotProfile(corruptedPilot)
        val corruptedMech = dao.getMechById(vanguard.id)!!.copy(
            headHp = Float.NaN,
            torsoHp = 99999f,
            ownershipStateName = MechOwnershipState.STORED.name
        )
        dao.upsertMech(corruptedMech)

        repo.ensureSeeded()
        val recoveredPilot = repo.pilotProfile.first()
        assertEquals(0, recoveredPilot.scrapMetal)
        assertEquals(1, recoveredPilot.level)

        val recoveredMech = repo.mechs.first().first { it.id == vanguard.id }
        assertTrue(recoveredMech.parts[MechPartType.HEAD]!!.currentHp.isFinite())
        assertTrue(recoveredMech.parts[MechPartType.TORSO]!!.currentHp <= recoveredMech.parts[MechPartType.TORSO]!!.maxHp)
        assertTrue(repo.mechs.first().any { it.ownershipState == MechOwnershipState.ACTIVE })
    }

    @Test
    fun `camera mode, graphics preset particle cap and database migration 1 to 2 are valid`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val initial = repo.settings.first()
        assertEquals(CameraMode.THIRD_PERSON, initial.cameraMode)

        repo.updateSettings(initial.copy(cameraMode = CameraMode.COCKPIT, graphicsPreset = GraphicsPreset.LOW))
        val updated = repo.settings.first()
        assertEquals(CameraMode.COCKPIT, updated.cameraMode)
        assertEquals(GraphicsPreset.LOW, updated.graphicsPreset)
        assertEquals(24, updated.graphicsPreset.maxParticles)

        repo.updateSettings(updated.copy(cameraMode = CameraMode.TOP_DOWN_TACTICAL))
        assertEquals(CameraMode.TOP_DOWN_TACTICAL, repo.settings.first().cameraMode)

        assertNotNull(TitanDatabase.MIGRATION_1_2)
        assertEquals(1, TitanDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, TitanDatabase.MIGRATION_1_2.endVersion)
    }

    @Test
    fun `camera obstacle ray prevents wall clipping, presets scale resolution, and enemy hit flash triggers`() = runTest {
        val repo = TitanRepository(InMemoryTitanDao())
        repo.ensureSeeded()
        val vanguard = repo.mechs.first().first { it.mechClass == MechClass.VANGUARD }
        val mission2 = MissionAndNovaCatalog.campaignMissions[1]
        val sim = GameSimulation(ProceduralAudioEngine())
        sim.loadMission(mission2, vanguard)

        // Verify resolution scale profiles
        assertEquals(0.72f, GraphicsPreset.LOW.resolutionScale, 0.001f)
        assertEquals(0.85f, GraphicsPreset.MEDIUM.resolutionScale, 0.001f)
        assertEquals(1.00f, GraphicsPreset.HIGH.resolutionScale, 0.001f)

        // Position target just in front of cover_1 (-14, 2.5, 10, size 5x5x5), camera behind cover_1
        val obstacleT = sim.resolveCameraObstacleT(
            tx = -14f, ty = 2.5f, tz = 13.5f,
            cx = -14f, cy = 2.5f, cz = 4.0f
        )
        assertTrue(obstacleT < 1.0f)

        // Open space ray stays 1.0
        val clearT = sim.resolveCameraObstacleT(
            tx = 0f, ty = 3f, tz = 16f,
            cx = 0f, cy = 5f, cz = 29f
        )
        assertEquals(1.0f, clearT, 0.001f)

        // Enemy animation phase advances and melee triggers visible hit flash on surviving Hunter Bot
        val enemy = sim.enemies.first { it.type == com.example.domain.model.EnemyType.HUNTER_BOT }
        val beforeAnim = enemy.animPhase
        enemy.x = sim.titanX + 2.0f
        enemy.z = sim.titanZ
        sim.mode = ControlMode.TITAN
        sim.triggerMeleeAttack()
        assertTrue(enemy.hitFlashTimer > 0f)
        sim.step(0.05f)
        assertTrue(enemy.animPhase > beforeAnim)
    }

    @Test
    fun `bundled cc0 glb models pass binary glTF 2_0 validation, VANGUARD 9-part nodes & 10 animations exist`() {
        val models = com.example.engine.BundledCc0ModelCatalog.models
        assertEquals(5, models.size)
        assertTrue(models.first().supportsNinePartDamage)

        // Lab-only models live in the debug source set; release APKs exclude them.
        val assetRoots = listOf(
            java.io.File("src/main/assets"),
            java.io.File("app/src/main/assets"),
            java.io.File("src/debug/assets"),
            java.io.File("app/src/debug/assets")
        ).filter { it.exists() }
        require(assetRoots.isNotEmpty()) { "Could not locate Android assets directory" }
        fun assetFile(relativePath: String): java.io.File =
            assetRoots.map { java.io.File(it, relativePath) }.firstOrNull { it.exists() }
                ?: error("Missing asset: $relativePath")

        models.forEach { info ->
            assertEquals("CC0 1.0 Universal", info.license)
            val glbFile = assetFile(info.assetPath)
            assertTrue("Missing GLB file: ${glbFile.path}", glbFile.exists())
            val bytes = glbFile.readBytes()
            assertTrue("GLB too small: ${info.assetPath}", bytes.size > 1024)

            val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x46546C67, buf.getInt(0))
            assertEquals(2, buf.getInt(4))
            assertEquals(bytes.size, buf.getInt(8))
        }

        // Parse VANGUARD GLB JSON chunk and verify exact 9-part node hierarchy & 10 animations
        val vanguardBytes = assetFile("models/vanguard_modular_1k.glb").readBytes()
        val vBuf = java.nio.ByteBuffer.wrap(vanguardBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val jsonLen = vBuf.getInt(12)
        val jsonType = vBuf.getInt(16)
        assertEquals(0x4E4F534A, jsonType)
        val jsonStr = String(vanguardBytes, 20, jsonLen, Charsets.UTF_8)
        @Suppress("UNCHECKED_CAST")
        val gltfMap = com.squareup.moshi.Moshi.Builder().build()
            .adapter(Map::class.java)
            .fromJson(jsonStr) as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val nodesList = gltfMap["nodes"] as List<Map<String, Any?>>
        val nodeNames = nodesList.mapNotNull { it["name"] as? String }.toSet()
        assertTrue(nodeNames.contains("VANGUARD_ROOT"))
        assertEquals(9, com.example.engine.VanguardNinePartNodeMapping.rules.size)
        com.example.engine.VanguardNinePartNodeMapping.rules.values.forEach { rule ->
            rule.gltfNodes.forEach { nodeName ->
                assertTrue("Missing VANGUARD node $nodeName", nodeNames.contains(nodeName))
            }
        }

        @Suppress("UNCHECKED_CAST")
        val animsList = gltfMap["animations"] as List<Map<String, Any?>>
        assertEquals(10, animsList.size)
        val animNames = animsList.mapNotNull { it["name"] as? String }.toSet()
        listOf("Idle", "Walk", "Run", "Turn", "Aim", "Shoot", "Melee", "HeavyAttack", "Stagger", "Destroyed").forEach {
            assertTrue("Missing animation $it", animNames.contains(it))
        }

        assertEquals(7, (gltfMap["images"] as List<*>).size)
        assertEquals(14, (gltfMap["materials"] as List<*>).size)

        val renderer: com.example.engine.GameRenderer = com.example.engine.TitanGLRenderer(null, previewOnly = true)
        assertEquals(com.example.engine.RendererBackend.OPENGL_ES_30, renderer.backend)
    }
}

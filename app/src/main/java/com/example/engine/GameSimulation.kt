package com.example.engine

import androidx.compose.runtime.Immutable
import com.example.domain.model.ControlMode
import com.example.domain.model.DistrictZone
import com.example.domain.model.EnemyType
import com.example.domain.model.GameSettings
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechClass
import com.example.domain.model.MechOperationalModifiers
import com.example.domain.model.MechPartHealth
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.domain.model.MissionAndNovaCatalog
import com.example.domain.model.MissionDefinition
import com.example.domain.model.ModuleSlotType
import com.example.domain.model.ResourceInventory
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class EnemyAiState {
    IDLE, PATROL, DETECT, INVESTIGATE, PURSUE, ATTACK, DEFEND, RETREAT, DESTROYED
}

data class WorldBlock(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val isDestructible: Boolean = false,
    var hp: Float = 100f,
    val isVentArch: Boolean = false,
    val r: Float = 0.22f,
    val g: Float = 0.26f,
    val b: Float = 0.32f
)

data class ResourcePickupNode(
    val id: String,
    val x: Float,
    val z: Float,
    val kind: String, // SCRAP, ENERGY, ALIEN, KIT
    var collected: Boolean = false
)

data class EnemyEntity(
    val id: String,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var hp: Float,
    val maxHp: Float,
    var aiState: EnemyAiState = EnemyAiState.PATROL,
    var patrolOriginX: Float,
    var patrolOriginZ: Float,
    var patrolAngle: Float = 0f,
    var attackCooldown: Float = 0f,
    var telegraphTimer: Float = 0f,
    var telegraphX: Float = 0f,
    var telegraphZ: Float = 0f,
    var telegraphRadius: Float = 7.5f,
    var phase: Int = 1,
    var weakShoulderHp: Float = 260f,
    var weakCoreHp: Float = 320f,
    var weakLegHp: Float = 260f,
    var alertTimer: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var animPhase: Float = 0f
)

data class ProjectileEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val fromPlayer: Boolean,
    val damage: Float,
    val isPlasma: Boolean,
    var life: Float = 2.6f
)

enum class ParticleKind { IMPACT, SPARK, SMOKE, DEBRIS }

data class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val kind: ParticleKind = ParticleKind.IMPACT
)

@Immutable
data class GameplayHudSnapshot(
    val mode: ControlMode = ControlMode.HUMAN,
    val humanHp: Float = 100f,
    val humanMaxHp: Float = 100f,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val nearCockpit: Boolean = false,
    val nearPickupLabel: String? = null,
    val isTransitioningCockpit: Boolean = false,
    val activeMechName: String = "TITAN VANGUARD",
    val activeMechClass: MechClass = MechClass.VANGUARD,
    val titanEnergy: Float = 100f,
    val titanMaxEnergy: Float = 100f,
    val dashCooldown: Float = 0f,
    val specialCooldown: Float = 0f,
    val reserveSwitchCooldown: Float = 0f,
    val shieldActive: Boolean = false,
    val parts: Map<MechPartType, MechPartHealth> = emptyMap(),
    val modifiers: MechOperationalModifiers = MechCatalog.computeOperationalModifiers(emptyMap()),
    val enemiesRemaining: Int = 0,
    val cratesCollected: Int = 0,
    val bossName: String? = null,
    val bossHpRatio: Float = 0f,
    val bossPhase: Int = 1,
    val bossWeakPointsAlive: Int = 0,
    val scavengedLoot: ResourceInventory = ResourceInventory(0, 0, 0, 0, 0, 0, 0, 0),
    val novaMessage: String = "",
    val missionTitle: String = "",
    val missionObjective: String = "",
    val missionComplete: Boolean = false,
    val missionFailed: Boolean = false,
    val score: Int = 0,
    val fps: Int = 60,
    val drawCalls: Int = 0,
    val activeParticles: Int = 0,
    val ramMb: Int = 0
)

class GameSimulation(
    private val audioEngine: ProceduralAudioEngine
) {
    val lock = Any()

    var currentMission: MissionDefinition = MissionAndNovaCatalog.campaignMissions.first()
        private set
    var currentRunId: String = ""
        private set
    var settings: GameSettings = GameSettings()

    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var cameraYaw: Float = 0f
    @Volatile var cameraPitch: Float = 0.22f
    @Volatile var isPaused: Boolean = false

    var mode: ControlMode = ControlMode.HUMAN
    var humanX: Float = 0f
    var humanY: Float = 0f
    var humanZ: Float = 26f
    var humanVy: Float = 0f
    var humanYaw: Float = 0f
    var humanHp: Float = 100f
    val humanMaxHp: Float = 100f
    var isCrouching: Boolean = false
    var isSprinting: Boolean = false

    var activeMech: MechRosterItem? = null
    var titanX: Float = 0f
    var titanY: Float = 0f
    var titanZ: Float = 14f
    var titanVx: Float = 0f
    var titanVy: Float = 0f
    var titanVz: Float = 0f
    var titanYaw: Float = 3.14159f
    var titanEnergy: Float = 100f
    var titanMaxEnergy: Float = 100f
    var titanParts: MutableMap<MechPartType, MechPartHealth> = mutableMapOf()
    var titanStridePhase: Float = 0f
    var meleeSwingTimer: Float = 0f
    var primaryCooldown: Float = 0f
    var heavyCooldown: Float = 0f
    var dashCooldown: Float = 0f
    var specialCooldown: Float = 0f
    var reserveSwitchCooldown: Float = 0f
    var shieldTimer: Float = 0f

    var isTransitioningCockpit: Boolean = false
    var transitionProgress: Float = 0f
    var transitionIntoTitan: Boolean = true

    val worldBlocks = mutableListOf<WorldBlock>()
    val pickups = mutableListOf<ResourcePickupNode>()
    val enemies = mutableListOf<EnemyEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val particles = mutableListOf<ParticleEntity>()

    var lootCollected = ResourceInventory(0, 0, 0, 0, 0, 0, 0, 0)
    var score: Int = 0
    var missionComplete: Boolean = false
    var missionFailed: Boolean = false
    var totalElapsedSec: Float = 0f
    private var stepEmitTimer: Float = 0f
    private var damageSmokeTimer: Float = 0f
    private var battlefieldAudioTimer: Float = 10f
    private var lastEventHint: String? = null
    private var lastEventHintTimer: Float = 0f

    @Volatile var measuredFps: Int = 60
    @Volatile var measuredFrameTimeMs: Float = 16.6f
    @Volatile var measuredDrawCalls: Int = 0
    @Volatile var measuredTriangles: Int = 0
    @Volatile var latestDiagnostics: GraphicsDiagnosticsSnapshot = GraphicsDiagnosticsSnapshot()
    @Volatile var onRequestQualityFallback: (() -> Unit)? = null

    fun clearMovementInput() {
        moveInputX = 0f
        moveInputY = 0f
    }

    fun loadMission(mission: MissionDefinition, mech: MechRosterItem) {
        synchronized(lock) {
            currentMission = mission
            currentRunId = "${mission.id}_${System.nanoTime()}"
            activeMech = mech
            titanParts = mech.parts.toMutableMap()
            val coreBonus = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.ENERGY_CORE])?.energyBonus ?: 0f
            titanMaxEnergy = mech.mechClass.baseEnergy + coreBonus
            titanEnergy = titanMaxEnergy

            mode = if (mission.orderIndex <= 2) ControlMode.HUMAN else ControlMode.TITAN
            humanX = 0f; humanY = 0f; humanZ = 28f; humanVy = 0f; humanHp = humanMaxHp
            isCrouching = false; isSprinting = false
            titanX = 0f; titanY = 0f; titanZ = 16f; titanVx = 0f; titanVy = 0f; titanVz = 0f
            titanYaw = PI.toFloat()
            cameraYaw = 0f
            cameraPitch = 0.25f
            clearMovementInput()

            isTransitioningCockpit = false
            transitionProgress = 0f
            primaryCooldown = 0f; heavyCooldown = 0f; dashCooldown = 0f; specialCooldown = 0f
            reserveSwitchCooldown = 0f; shieldTimer = 0f
            lootCollected = ResourceInventory(0, 0, 0, 0, 0, 0, 0, 0)
            score = 0
            missionComplete = false
            missionFailed = false
            isPaused = false
            lastEventHint = null
            lastEventHintTimer = 0f
            battlefieldAudioTimer = 8f + Random.nextFloat() * 7f
            projectiles.clear()
            particles.clear()

            buildDistrictLayout(mission.district)
            spawnPickups()
            spawnEnemies(mission)
        }
    }

    fun switchReserveMech(newMech: MechRosterItem): Boolean {
        synchronized(lock) {
            if (reserveSwitchCooldown > 0f || isTransitioningCockpit || titanY > 0.2f) {
                return false
            }
            activeMech = newMech
            titanParts = newMech.parts.toMutableMap()
            val coreBonus = MechCatalog.findModule(newMech.equippedModules[ModuleSlotType.ENERGY_CORE])?.energyBonus ?: 0f
            titanMaxEnergy = newMech.mechClass.baseEnergy + coreBonus
            titanEnergy = titanMaxEnergy
            reserveSwitchCooldown = 25f
            spawnBurstParticles(titanX, 2.5f, titanZ, 0.0f, 0.9f, 1.0f, 18)
            audioEngine.play(SoundCue.COCKPIT_SEAL, isNovaAlert = true)
            lastEventHint = "NOVA: Đã thả dù triển khai ${newMech.mechClass.displayName}!"
            lastEventHintTimer = 3.5f
            return true
        }
    }

    private fun buildDistrictLayout(district: DistrictZone) {
        worldBlocks.clear()
        val wallColor = when (district) {
            DistrictZone.RESIDENTIAL_RUINS -> Triple(0.22f, 0.24f, 0.28f)
            DistrictZone.INDUSTRIAL_YARD -> Triple(0.28f, 0.23f, 0.19f)
            DistrictZone.MILITARY_BUNKER -> Triple(0.18f, 0.25f, 0.23f)
            DistrictZone.RESEARCH_LAB -> Triple(0.20f, 0.25f, 0.34f)
            DistrictZone.ALIEN_FORTRESS -> Triple(0.22f, 0.14f, 0.29f)
        }
        val ringPositions = listOf(
            Triple(-38f, 12f, -38f), Triple(38f, 15f, -38f),
            Triple(-44f, 14f, 0f), Triple(44f, 18f, 0f),
            Triple(-38f, 11f, 38f), Triple(38f, 13f, 38f),
            Triple(0f, 16f, -48f)
        )
        ringPositions.forEachIndexed { idx, (px, h, pz) ->
            worldBlocks.add(
                WorldBlock("wall_$idx", px, h * 0.5f, pz, 12f, h, 12f, false, 999f, false, wallColor.first, wallColor.second, wallColor.third)
            )
        }
        worldBlocks.add(WorldBlock("cover_1", -14f, 2.5f, 10f, 5f, 5f, 5f, false, 999f, false, 0.26f, 0.30f, 0.36f))
        worldBlocks.add(WorldBlock("cover_2", 14f, 2.5f, 8f, 5f, 5f, 5f, false, 999f, false, 0.26f, 0.30f, 0.36f))
        worldBlocks.add(WorldBlock("crate_1", -9f, 1.4f, -4f, 3.2f, 2.8f, 3.2f, true, 75f, false, 0.55f, 0.34f, 0.14f))
        worldBlocks.add(WorldBlock("crate_2", 11f, 1.4f, -8f, 3.2f, 2.8f, 3.2f, true, 75f, false, 0.55f, 0.34f, 0.14f))
        worldBlocks.add(WorldBlock("vent_arch", -18f, 4.4f, 20f, 7f, 3.6f, 4f, false, 999f, true, 0.16f, 0.38f, 0.42f))
    }

    private fun spawnPickups() {
        pickups.clear()
        val coords = listOf(
            Triple(-10f, 22f, "SCRAP"),
            Triple(10f, 21f, "ENERGY"),
            Triple(-20f, -6f, "ALIEN"),
            Triple(18f, -12f, "KIT"),
            Triple(0f, -24f, "SCRAP")
        )
        coords.forEachIndexed { idx, (x, z, k) ->
            pickups.add(ResourcePickupNode("loot_$idx", x, z, k))
        }
    }

    private fun spawnEnemies(mission: MissionDefinition) {
        enemies.clear()
        val pool = when {
            mission.orderIndex == 1 -> listOf(EnemyType.SCOUT_DRONE, EnemyType.SCOUT_DRONE)
            mission.orderIndex == 2 -> listOf(EnemyType.SCOUT_DRONE, EnemyType.HUNTER_BOT, EnemyType.HUNTER_BOT)
            mission.orderIndex in 3..4 -> listOf(EnemyType.SCOUT_DRONE, EnemyType.HUNTER_BOT, EnemyType.ASSAULT_MECH, EnemyType.ASSAULT_MECH)
            mission.orderIndex in 5..7 -> listOf(EnemyType.HUNTER_BOT, EnemyType.ASSAULT_MECH, EnemyType.SIEGE_WALKER, EnemyType.ASSAULT_MECH, EnemyType.SIEGE_WALKER)
            else -> listOf(EnemyType.SCOUT_DRONE, EnemyType.ASSAULT_MECH, EnemyType.COLOSSUS_BOSS)
        }
        val count = if (mission.hasBoss) pool.size else mission.enemyCount.coerceAtMost(pool.size)
        for (i in 0 until count) {
            val type = pool[i]
            val angle = (i * 2f * PI.toFloat() / count.coerceAtLeast(1)) + 0.6f
            val dist = if (type.isBoss) 28f else 20f + (i % 3) * 6f
            val ex = sin(angle) * dist
            val ez = -cos(angle) * dist
            enemies.add(
                EnemyEntity(
                    id = "enemy_$i",
                    type = type,
                    x = ex,
                    y = if (type == EnemyType.SCOUT_DRONE) 3.2f else 0f,
                    z = ez,
                    hp = type.maxHp,
                    maxHp = type.maxHp,
                    patrolOriginX = ex,
                    patrolOriginZ = ez
                )
            )
        }
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            if (isPaused || missionComplete || missionFailed) return
            totalElapsedSec += dt
            battlefieldAudioTimer -= dt
            if (battlefieldAudioTimer <= 0f) {
                val cue = if (Random.nextFloat() < 0.68f) SoundCue.DISTANT_ARTILLERY else SoundCue.RADIO_STATIC
                audioEngine.play(
                    cue,
                    distance = 26f + Random.nextFloat() * 12f,
                    stereoPan = Random.nextFloat() * 1.4f - 0.7f
                )
                battlefieldAudioTimer = 14f + Random.nextFloat() * 12f
            }

            primaryCooldown = (primaryCooldown - dt).coerceAtLeast(0f)
            heavyCooldown = (heavyCooldown - dt).coerceAtLeast(0f)
            dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
            specialCooldown = (specialCooldown - dt).coerceAtLeast(0f)
            reserveSwitchCooldown = (reserveSwitchCooldown - dt).coerceAtLeast(0f)
            meleeSwingTimer = (meleeSwingTimer - dt).coerceAtLeast(0f)
            shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
            if (lastEventHintTimer > 0f) {
                lastEventHintTimer -= dt
                if (lastEventHintTimer <= 0f) lastEventHint = null
            }

            if (isTransitioningCockpit) {
                transitionProgress += dt * 1.15f
                if (transitionProgress >= 1f) {
                    isTransitioningCockpit = false
                    transitionProgress = 0f
                    mode = if (transitionIntoTitan) ControlMode.TITAN else ControlMode.HUMAN
                    if (!transitionIntoTitan) {
                        humanX = titanX + sin(titanYaw + 1.2f) * 3.4f
                        humanZ = titanZ + cos(titanYaw + 1.2f) * 3.4f
                        humanY = 0f
                    }
                    audioEngine.play(SoundCue.COCKPIT_SEAL)
                }
                return
            }

            if (mode == ControlMode.HUMAN) {
                stepHuman(dt)
            } else {
                stepTitan(dt)
            }

            stepPickups()
            stepEnemies(dt)
            stepProjectiles(dt)
            stepParticles(dt)
            checkMissionState()
        }
    }

    private fun stepHuman(dt: Float) {
        val speed = when {
            isCrouching -> 3.6f
            isSprinting -> 8.2f
            else -> 5.4f
        }
        val forwardX = sin(cameraYaw)
        val forwardZ = -cos(cameraYaw)
        val rightX = cos(cameraYaw)
        val rightZ = sin(cameraYaw)

        val dirX = forwardX * (-moveInputY) + rightX * moveInputX
        val dirZ = forwardZ * (-moveInputY) + rightZ * moveInputX
        val mag = hypot(dirX, dirZ)
        if (mag > 0.08f) {
            val nx = dirX / mag
            val nz = dirZ / mag
            val candX = (humanX + nx * speed * dt).coerceIn(-36f, 36f)
            val candZ = (humanZ + nz * speed * dt).coerceIn(-36f, 36f)
            if (!collidesWithBlocks(candX, humanZ, 0.5f, isHuman = true)) humanX = candX
            if (!collidesWithBlocks(humanX, candZ, 0.5f, isHuman = true)) humanZ = candZ
            humanYaw = atan2(nx, nz)
        }
        if (humanY > 0f || humanVy > 0f) {
            humanVy -= 24f * dt
            humanY += humanVy * dt
            if (humanY <= 0f) {
                humanY = 0f
                humanVy = 0f
            }
        }
    }

    private fun stepTitan(dt: Float) {
        val mech = activeMech ?: return
        val mods = MechCatalog.computeOperationalModifiers(titanParts)
        val speedBonus = mech.equippedModules.values.sumOf {
            (MechCatalog.findModule(it)?.speedBonus ?: 0f).toDouble()
        }.toFloat()
        val targetMaxSpeed = mech.mechClass.baseSpeed * (1f + speedBonus) * mods.moveSpeedMultiplier

        val forwardX = sin(cameraYaw)
        val forwardZ = -cos(cameraYaw)
        val rightX = cos(cameraYaw)
        val rightZ = sin(cameraYaw)

        val dirX = forwardX * (-moveInputY) + rightX * moveInputX
        val dirZ = forwardZ * (-moveInputY) + rightZ * moveInputX
        val mag = hypot(dirX, dirZ)

        val targetVx = if (mag > 0.08f) (dirX / mag) * targetMaxSpeed else 0f
        val targetVz = if (mag > 0.08f) (dirZ / mag) * targetMaxSpeed else 0f

        val accel = 18f * dt
        titanVx += (targetVx - titanVx) * accel.coerceAtMost(1f)
        titanVz += (targetVz - titanVz) * accel.coerceAtMost(1f)

        val candX = (titanX + titanVx * dt).coerceIn(-34f, 34f)
        val candZ = (titanZ + titanVz * dt).coerceIn(-34f, 34f)
        if (!collidesWithBlocks(candX, titanZ, 1.85f, isHuman = false)) titanX = candX else titanVx = 0f
        if (!collidesWithBlocks(titanX, candZ, 1.85f, isHuman = false)) titanZ = candZ else titanVz = 0f

        val horizSpeed = hypot(titanVx, titanVz)
        if (horizSpeed > 0.7f) {
            val desiredYaw = atan2(titanVx, titanVz)
            var diff = desiredYaw - titanYaw
            while (diff > PI) diff -= (2 * PI).toFloat()
            while (diff < -PI) diff += (2 * PI).toFloat()
            titanYaw += diff * (6.5f * dt).coerceAtMost(1f)
            titanStridePhase += horizSpeed * dt * 0.8f
            stepEmitTimer += dt
            if (stepEmitTimer >= 0.48f && titanY <= 0.05f) {
                stepEmitTimer = 0f
                audioEngine.play(SoundCue.STEP_HEAVY)
            }
        }

        if (titanY > 0f || titanVy > 0f) {
            titanVy -= 26f * dt
            titanY += titanVy * dt
            if (titanY <= 0f) {
                titanY = 0f
                titanVy = 0f
                spawnBurstParticles(titanX, 0.2f, titanZ, 0.8f, 0.7f, 0.5f, 8)
            }
        }

        titanEnergy = (titanEnergy + 9.5f * dt).coerceAtMost(titanMaxEnergy)

        damageSmokeTimer += dt
        if (damageSmokeTimer >= 0.35f) {
            damageSmokeTimer = 0f
            if (titanParts[MechPartType.LEFT_ARM]?.isDamaged == true || titanParts[MechPartType.LEFT_ARM]?.isDestroyed == true) {
                spawnBurstParticles(titanX - 1.4f, titanY + 3.4f, titanZ, 1.0f, 0.45f, 0.1f, 3)
            }
            if (titanParts[MechPartType.RIGHT_ARM]?.isDamaged == true || titanParts[MechPartType.RIGHT_ARM]?.isDestroyed == true) {
                spawnBurstParticles(titanX + 1.4f, titanY + 3.4f, titanZ, 1.0f, 0.45f, 0.1f, 3)
            }
            if (titanParts[MechPartType.TORSO]?.isDamaged == true) {
                spawnBurstParticles(titanX, titanY + 4.1f, titanZ, 0.45f, 0.48f, 0.52f, 3)
            }
        }
    }

    private fun collidesWithBlocks(nx: Float, nz: Float, radius: Float, isHuman: Boolean): Boolean {
        for (i in 0 until worldBlocks.size) {
            val b = worldBlocks[i]
            if (b.hp <= 0f) continue
            if (isHuman && b.isVentArch) continue
            val halfX = b.sx * 0.5f + radius
            val halfZ = b.sz * 0.5f + radius
            if (nx > b.x - halfX && nx < b.x + halfX && nz > b.z - halfZ && nz < b.z + halfZ) {
                return true
            }
        }
        return false
    }

    private fun hasLineOfSight(x0: Float, z0: Float, x1: Float, z1: Float, isHumanTarget: Boolean): Boolean {
        val steps = 8
        for (s in 1 until steps) {
            val t = s.toFloat() / steps
            val sx = x0 + (x1 - x0) * t
            val sz = z0 + (z1 - z0) * t
            for (i in 0 until worldBlocks.size) {
                val b = worldBlocks[i]
                if (b.hp <= 0f) continue
                if (isHumanTarget && b.isVentArch) continue
                if (sx > b.x - b.sx * 0.5f && sx < b.x + b.sx * 0.5f &&
                    sz > b.z - b.sz * 0.5f && sz < b.z + b.sz * 0.5f
                ) {
                    return false
                }
            }
        }
        return true
    }

    private fun stepPickups() {
        val px = if (mode == ControlMode.HUMAN) humanX else titanX
        val pz = if (mode == ControlMode.HUMAN) humanZ else titanZ
        val reach = if (mode == ControlMode.HUMAN) 2.5f else 4.0f
        for (i in 0 until pickups.size) {
            val node = pickups[i]
            if (node.collected) continue
            if (hypot(px - node.x, pz - node.z) <= reach) {
                collectPickup(node)
            }
        }
    }

    private fun collectPickup(node: ResourcePickupNode) {
        if (node.collected) return
        node.collected = true
        audioEngine.play(SoundCue.PICKUP_CHIME)
        score += 50
        lootCollected = when (node.kind) {
            "SCRAP" -> lootCollected.copy(scrapMetal = lootCollected.scrapMetal + 25, alloyPlates = lootCollected.alloyPlates + 4)
            "ENERGY" -> lootCollected.copy(energyCells = lootCollected.energyCells + 4, servoMotors = lootCollected.servoMotors + 2)
            "ALIEN" -> lootCollected.copy(alienTech = lootCollected.alienTech + 1, weaponCores = lootCollected.weaponCores + 1)
            else -> lootCollected.copy(repairKits = lootCollected.repairKits + 1)
        }
        if (mode == ControlMode.HUMAN) {
            humanHp = (humanHp + 15f).coerceAtMost(humanMaxHp)
        }
        lastEventHint = "NOVA: Đã thu thập gói ${node.kind} (+50 điểm)."
        lastEventHintTimer = 2.0f
    }

    private fun stepEnemies(dt: Float) {
        val targetX = if (mode == ControlMode.HUMAN) humanX else titanX
        val targetY = if (mode == ControlMode.HUMAN) humanY + 1.0f else titanY + 3.2f
        val targetZ = if (mode == ControlMode.HUMAN) humanZ else titanZ
        val isHumanTarget = mode == ControlMode.HUMAN

        for (i in 0 until enemies.size) {
            val enemy = enemies[i]
            if (enemy.aiState == EnemyAiState.DESTROYED) continue
            enemy.attackCooldown = (enemy.attackCooldown - dt).coerceAtLeast(0f)
            enemy.hitFlashTimer = (enemy.hitFlashTimer - dt).coerceAtLeast(0f)
            enemy.animPhase += dt * if (enemy.aiState == EnemyAiState.PURSUE || enemy.aiState == EnemyAiState.ATTACK) 5.5f else 2.2f

            val dx = targetX - enemy.x
            val dz = targetZ - enemy.z
            val dist = hypot(dx, dz)

            val detectRange = if (isHumanTarget) {
                if (isCrouching) 11f else 22f
            } else {
                36f
            }
            val canSee = hasLineOfSight(enemy.x, enemy.z, targetX, targetZ, isHumanTarget)

            if (enemy.type.isBoss && enemy.telegraphTimer > 0f) {
                enemy.telegraphTimer -= dt
                if (enemy.telegraphTimer <= 0f) {
                    spawnBurstParticles(enemy.telegraphX, 0.5f, enemy.telegraphZ, 0.85f, 0.2f, 1.0f, 22)
                    audioEngine.play(SoundCue.BOSS_ROAR, distance = dist, stereoPan = computeStereoPan(enemy.x, enemy.z))
                    if (hypot(targetX - enemy.telegraphX, targetZ - enemy.telegraphZ) <= enemy.telegraphRadius) {
                        applyIncomingPlayerDamage(enemy.type.damage * 1.4f, MechPartType.LEFT_LEG)
                    }
                }
            }

            val hpRatio = enemy.hp / enemy.maxHp
            if (enemy.type.isBoss && hpRatio < 0.5f && enemy.phase == 1) {
                enemy.phase = 2
                audioEngine.play(SoundCue.BOSS_ROAR, isNovaAlert = true)
            }

            when (enemy.aiState) {
                EnemyAiState.IDLE, EnemyAiState.PATROL -> {
                    enemy.patrolAngle += dt * 0.7f
                    val px = enemy.patrolOriginX + cos(enemy.patrolAngle) * 5.5f
                    val pz = enemy.patrolOriginZ + sin(enemy.patrolAngle) * 5.5f
                    moveEnemyToward(enemy, px, pz, enemy.type.moveSpeed * 0.45f, dt)
                    if (dist <= detectRange && canSee) {
                        enemy.aiState = if (isHumanTarget && isCrouching) {
                            EnemyAiState.INVESTIGATE
                        } else {
                            EnemyAiState.PURSUE
                        }
                        enemy.alertTimer = 2.0f
                    }
                }
                EnemyAiState.INVESTIGATE -> {
                    moveEnemyToward(enemy, targetX, targetZ, enemy.type.moveSpeed * 0.55f, dt)
                    enemy.alertTimer -= dt
                    if ((dist <= 7.5f && canSee) || (isHumanTarget && !isCrouching && dist <= 18f && canSee) || (!isHumanTarget && canSee)) {
                        enemy.aiState = EnemyAiState.PURSUE
                    } else if (enemy.alertTimer <= 0f && (!canSee || dist > 12f)) {
                        enemy.aiState = EnemyAiState.PATROL
                    }
                }
                EnemyAiState.DETECT, EnemyAiState.PURSUE -> {
                    if (!canSee && isHumanTarget && isCrouching) {
                        enemy.aiState = EnemyAiState.INVESTIGATE
                        enemy.alertTimer = 2.2f
                    } else if (dist > detectRange * 1.4f && isHumanTarget && isCrouching) {
                        enemy.aiState = EnemyAiState.PATROL
                    } else if (dist <= enemy.type.attackRange && canSee) {
                        enemy.aiState = EnemyAiState.ATTACK
                    } else {
                        moveEnemyToward(enemy, targetX, targetZ, enemy.type.moveSpeed, dt)
                    }
                }
                EnemyAiState.ATTACK -> {
                    enemy.yaw = atan2(dx, dz)
                    if (!canSee || dist > enemy.type.attackRange * 1.25f) {
                        enemy.aiState = EnemyAiState.PURSUE
                    } else if (!enemy.type.isBoss && hpRatio < 0.22f && enemy.type == EnemyType.SCOUT_DRONE) {
                        enemy.aiState = EnemyAiState.RETREAT
                    } else if (enemy.attackCooldown <= 0f) {
                        if (enemy.type.isBoss && Random.nextFloat() < 0.35f && enemy.telegraphTimer <= 0f) {
                            enemy.telegraphTimer = 1.6f
                            enemy.telegraphX = targetX
                            enemy.telegraphZ = targetZ
                            enemy.attackCooldown = if (enemy.phase == 2) 1.5f else 2.2f
                        } else {
                            fireEnemyProjectile(enemy, targetX, targetY, targetZ)
                            enemy.attackCooldown = if (enemy.type.isBoss && enemy.phase == 2) 1.05f else 1.75f
                        }
                    }
                }
                EnemyAiState.DEFEND, EnemyAiState.RETREAT -> {
                    val awayX = enemy.x - dx
                    val awayZ = enemy.z - dz
                    moveEnemyToward(enemy, awayX, awayZ, enemy.type.moveSpeed * 1.15f, dt)
                    if (dist > 26f) enemy.aiState = EnemyAiState.PATROL
                }
                EnemyAiState.DESTROYED -> Unit
            }
        }
    }

    private fun moveEnemyToward(enemy: EnemyEntity, tx: Float, tz: Float, speed: Float, dt: Float) {
        val dx = tx - enemy.x
        val dz = tz - enemy.z
        val dist = hypot(dx, dz)
        if (dist < 0.2f) return
        val nx = dx / dist
        val nz = dz / dist
        val radius = if (enemy.type.isBoss) 2.6f else 1.1f
        val isFlying = enemy.type == EnemyType.SCOUT_DRONE

        val candX = (enemy.x + nx * speed * dt).coerceIn(-36f, 36f)
        val candZ = (enemy.z + nz * speed * dt).coerceIn(-36f, 36f)
        if (isFlying || !collidesWithBlocks(candX, enemy.z, radius, isHuman = false)) {
            enemy.x = candX
        }
        if (isFlying || !collidesWithBlocks(enemy.x, candZ, radius, isHuman = false)) {
            enemy.z = candZ
        }
        enemy.yaw = atan2(nx, nz)
    }

    private fun computeStereoPan(worldX: Float, worldZ: Float): Float {
        val px = if (mode == ControlMode.HUMAN) humanX else titanX
        val pz = if (mode == ControlMode.HUMAN) humanZ else titanZ
        val rx = cos(cameraYaw)
        val rz = sin(cameraYaw)
        val dx = worldX - px
        val dz = worldZ - pz
        val d = hypot(dx, dz).coerceAtLeast(1f)
        return ((dx * rx + dz * rz) / d).coerceIn(-1f, 1f)
    }

    private fun fireEnemyProjectile(enemy: EnemyEntity, tx: Float, ty: Float, tz: Float) {
        val startY = enemy.y + if (enemy.type.isBoss) 5.5f else 2.4f
        val dx = tx - enemy.x
        val dy = ty - startY
        val dz = tz - enemy.z
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
        val speed = if (enemy.type.isBoss) 26f else 22f
        projectiles.add(
            ProjectileEntity(
                x = enemy.x,
                y = startY,
                z = enemy.z,
                vx = dx / len * speed,
                vy = dy / len * speed,
                vz = dz / len * speed,
                fromPlayer = false,
                damage = enemy.type.damage,
                isPlasma = true
            )
        )
        audioEngine.play(SoundCue.WEAPON_PLASMA, distance = len, stereoPan = computeStereoPan(enemy.x, enemy.z))
    }

    private fun stepProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.life -= dt
            if (p.life <= 0f || p.y < 0f) {
                iter.remove()
                continue
            }

            var hitBlock = false
            for (i in 0 until worldBlocks.size) {
                val b = worldBlocks[i]
                if (b.hp <= 0f || b.isVentArch) continue
                if (p.x > b.x - b.sx * 0.5f && p.x < b.x + b.sx * 0.5f &&
                    p.z > b.z - b.sz * 0.5f && p.z < b.z + b.sz * 0.5f &&
                    p.y < b.y + b.sy * 0.5f
                ) {
                    if (b.isDestructible && p.fromPlayer) {
                        b.hp -= p.damage
                        spawnBurstParticles(p.x, p.y, p.z, 1.0f, 0.5f, 0.1f, 6, ParticleKind.SPARK)
                    }
                    hitBlock = true
                    break
                }
            }
            if (hitBlock) {
                iter.remove()
                continue
            }

            if (p.fromPlayer) {
                var hitEnemy = false
                for (i in 0 until enemies.size) {
                    val enemy = enemies[i]
                    if (enemy.aiState == EnemyAiState.DESTROYED) continue
                    val hitRadius = if (enemy.type.isBoss) 4.2f else 2.2f
                    val dist = hypot(p.x - enemy.x, p.z - enemy.z)
                    if (dist <= hitRadius) {
                        var dmg = p.damage
                        if (enemy.type.isBoss) {
                            when {
                                p.y > 6.5f && enemy.weakShoulderHp > 0f -> {
                                    enemy.weakShoulderHp = (enemy.weakShoulderHp - dmg).coerceAtLeast(0f)
                                    dmg *= 1.5f
                                }
                                p.y in 3.5f..6.5f && enemy.weakCoreHp > 0f -> {
                                    enemy.weakCoreHp = (enemy.weakCoreHp - dmg).coerceAtLeast(0f)
                                    dmg *= 1.75f
                                }
                                p.y < 3.5f && enemy.weakLegHp > 0f -> {
                                    enemy.weakLegHp = (enemy.weakLegHp - dmg).coerceAtLeast(0f)
                                    dmg *= 1.35f
                                }
                            }
                        }
                        enemy.hp = (enemy.hp - dmg).coerceAtLeast(0f)
                        enemy.hitFlashTimer = 0.14f
                        spawnBurstParticles(p.x, p.y, p.z, 0.0f, 0.9f, 1.0f, 7, ParticleKind.SPARK)
                        if (enemy.hp <= 0f) {
                            enemy.aiState = EnemyAiState.DESTROYED
                            score += if (enemy.type.isBoss) 1200 else 200
                            spawnBurstParticles(enemy.x, 3.0f, enemy.z, 1.0f, 0.5f, 0.1f, 24, ParticleKind.SMOKE)
                            audioEngine.play(SoundCue.MELEE_IMPACT, stereoPan = computeStereoPan(enemy.x, enemy.z))
                        }
                        hitEnemy = true
                        break
                    }
                }
                if (hitEnemy) iter.remove()
            } else {
                if (mode == ControlMode.HUMAN) {
                    if (hypot(p.x - humanX, p.z - humanZ) <= 0.95f && p.y <= 2.1f) {
                        applyIncomingPlayerDamage(p.damage * 0.7f, MechPartType.TORSO)
                        iter.remove()
                    }
                } else {
                    if (hypot(p.x - titanX, p.z - titanZ) <= 2.4f && p.y <= 6.2f) {
                        val hitPart = mapHitHeightAndAngleToPart(p.x, p.y, p.z)
                        applyIncomingPlayerDamage(p.damage, hitPart)
                        iter.remove()
                    }
                }
            }
        }
    }

    private fun mapHitHeightAndAngleToPart(px: Float, py: Float, pz: Float): MechPartType {
        if (py > 4.9f) return MechPartType.HEAD
        if (py < 2.2f) return if (px < titanX) MechPartType.LEFT_LEG else MechPartType.RIGHT_LEG
        val relAngle = atan2(px - titanX, pz - titanZ) - titanYaw
        val side = sin(relAngle)
        return when {
            side < -0.35f -> MechPartType.LEFT_ARM
            side > 0.35f -> MechPartType.RIGHT_ARM
            Random.nextFloat() < 0.25f -> MechPartType.ENERGY_CORE
            else -> MechPartType.TORSO
        }
    }

    private fun applyIncomingPlayerDamage(rawDamage: Float, targetPart: MechPartType) {
        if (mode == ControlMode.HUMAN) {
            humanHp = (humanHp - rawDamage).coerceAtLeast(0f)
            spawnBurstParticles(humanX, 1.1f, humanZ, 1.0f, 0.2f, 0.2f, 6)
            if (humanHp <= 0f) {
                missionFailed = true
            }
            return
        }
        val mods = MechCatalog.computeOperationalModifiers(titanParts)
        val shieldMitigation = if (shieldTimer > 0f) 0.35f else 1.0f
        val armorScale = activeMech?.mechClass?.baseArmor ?: 1.0f
        val finalDmg = (rawDamage * mods.incomingDamageMultiplier * shieldMitigation) / armorScale

        val cur = titanParts[targetPart] ?: return
        val wasDestroyed = cur.isDestroyed
        val nextHp = (cur.currentHp - finalDmg).coerceAtLeast(0f)
        titanParts[targetPart] = cur.copy(currentHp = nextHp)
        spawnBurstParticles(titanX, 3.2f, titanZ, 1.0f, 0.45f, 0.1f, 8)
        if (!wasDestroyed && nextHp <= 0.5f) {
            audioEngine.play(SoundCue.PART_FAILURE, isNovaAlert = true)
        }
        if (titanParts[MechPartType.TORSO]?.isDestroyed == true) {
            audioEngine.play(SoundCue.PART_FAILURE, isNovaAlert = true)
            missionFailed = true
        }
    }

    private fun stepParticles(dt: Float) {
        val maxP = settings.graphicsPreset.maxParticles
        while (particles.size > maxP) {
            particles.removeAt(0)
        }
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val pt = iter.next()
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.z += pt.vz * dt
            when (pt.kind) {
                ParticleKind.SMOKE -> {
                    pt.vy += 1.2f * dt // buoyancy: smoke rises instead of falling
                    pt.vx *= (1f - 0.9f * dt).coerceIn(0f, 1f)
                    pt.vz *= (1f - 0.9f * dt).coerceIn(0f, 1f)
                    pt.size = (pt.size + 0.6f * dt).coerceAtMost(1.6f)
                }
                ParticleKind.SPARK -> {
                    pt.vy -= 14f * dt
                    pt.size = (pt.size - 0.15f * dt).coerceAtLeast(0.02f)
                }
                ParticleKind.DEBRIS -> pt.vy -= 9.8f * dt
                ParticleKind.IMPACT -> pt.vy -= 9.8f * dt
            }
            pt.life -= dt
            if (pt.life <= 0f) iter.remove()
        }
    }

    private fun spawnBurstParticles(
        x: Float,
        y: Float,
        z: Float,
        r: Float,
        g: Float,
        b: Float,
        count: Int,
        kind: ParticleKind = ParticleKind.IMPACT
    ) {
        val allowed = (settings.graphicsPreset.maxParticles - particles.size).coerceAtLeast(0).coerceAtMost(count)
        val spread = when (kind) {
            ParticleKind.SPARK -> 12.5f
            ParticleKind.SMOKE -> 3.2f
            else -> 9f
        }
        for (i in 0 until allowed) {
            val lift = when (kind) {
                ParticleKind.SMOKE -> 0.8f + Random.nextFloat() * 1.4f
                ParticleKind.SPARK -> Random.nextFloat() * 5f + 1f
                else -> Random.nextFloat() * 7f + 1.5f
            }
            val size = when (kind) {
                ParticleKind.SPARK -> 0.08f + Random.nextFloat() * 0.10f
                ParticleKind.SMOKE -> 0.50f + Random.nextFloat() * 0.60f
                ParticleKind.DEBRIS -> 0.30f + Random.nextFloat() * 0.30f
                ParticleKind.IMPACT -> 0.24f + Random.nextFloat() * 0.25f
            }
            val life = when (kind) {
                ParticleKind.SPARK -> 0.25f + Random.nextFloat() * 0.25f
                ParticleKind.SMOKE -> 1.0f + Random.nextFloat() * 0.6f
                else -> 0.45f + Random.nextFloat() * 0.35f
            }
            particles.add(
                ParticleEntity(
                    x = x, y = y, z = z,
                    vx = (Random.nextFloat() - 0.5f) * spread,
                    vy = lift,
                    vz = (Random.nextFloat() - 0.5f) * spread,
                    r = r, g = g, b = b,
                    size = size,
                    life = life,
                    maxLife = life,
                    kind = kind
                )
            )
        }
    }

    private fun checkMissionState() {
        val aliveEnemies = enemies.count { it.aiState != EnemyAiState.DESTROYED }
        if (currentMission.orderIndex == 1) {
            val collectedCount = pickups.count { it.collected }
            if (collectedCount >= 2 && mode == ControlMode.TITAN) {
                missionComplete = true
                return
            }
        }
        if (aliveEnemies == 0 && !missionFailed) {
            if (currentMission.orderIndex > 1 || mode == ControlMode.TITAN) {
                missionComplete = true
            }
        }
    }

    fun toggleCrouch() {
        synchronized(lock) {
            if (mode == ControlMode.HUMAN) {
                isCrouching = !isCrouching
                if (isCrouching) isSprinting = false
            }
        }
    }

    fun toggleSprint() {
        synchronized(lock) {
            if (mode == ControlMode.HUMAN) {
                isSprinting = !isSprinting
                if (isSprinting) isCrouching = false
            }
        }
    }

    fun triggerJumpOrDash() {
        synchronized(lock) {
            if (mode == ControlMode.HUMAN) {
                if (humanY <= 0.05f) humanVy = 9.5f
                return
            }
            val mods = MechCatalog.computeOperationalModifiers(titanParts)
            if (titanY <= 0.05f && mods.canJump) {
                titanVy = activeMech?.mechClass?.baseJumpForce ?: 10f
            } else if (dashCooldown <= 0f && mods.canDash && titanEnergy >= 18f) {
                titanEnergy -= 18f
                dashCooldown = 2.0f
                val fx = sin(cameraYaw)
                val fz = -cos(cameraYaw)
                titanVx += fx * 24f
                titanVz += fz * 24f
                audioEngine.play(SoundCue.SERVO_HISS)
            }
        }
    }

    fun triggerPrimaryFire() {
        synchronized(lock) {
            if (mode == ControlMode.HUMAN) {
                if (primaryCooldown > 0f) return
                primaryCooldown = 0.55f
                val fx = sin(cameraYaw)
                val fz = -cos(cameraYaw)
                humanYaw = atan2(fx, fz)
                projectiles.add(
                    ProjectileEntity(humanX, humanY + 1.25f, humanZ, fx * 28f, 0.2f, fz * 28f, true, 32f, false)
                )
                audioEngine.play(SoundCue.WEAPON_AUTOCANNON)
                return
            }
            val mods = MechCatalog.computeOperationalModifiers(titanParts)
            if (!mods.rightWeaponOnline || primaryCooldown > 0f) return
            val mech = activeMech ?: return
            val wpnMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.RIGHT_WEAPON])
            val isPlasma = wpnMod?.origin?.name == "ALIEN_HYBRID"
            primaryCooldown = if (isPlasma) 0.45f else 0.24f

            val fx = sin(cameraYaw)
            val fz = -cos(cameraYaw)
            titanYaw = atan2(fx, fz) // Visibly orient Titan toward aim direction when firing

            val scatter = (1f - mods.sensorAccuracy) * 0.22f
            val sx = fx + (Random.nextFloat() - 0.5f) * scatter
            val sz = fz + (Random.nextFloat() - 0.5f) * scatter
            val dmg = (38f + (wpnMod?.damageBonus ?: 0f) * 90f) * (1f + (mech.level - 1) * 0.08f)
            projectiles.add(
                ProjectileEntity(
                    x = titanX + cos(titanYaw) * 1.4f,
                    y = titanY + 3.4f,
                    z = titanZ - sin(titanYaw) * 1.4f,
                    vx = sx * 42f,
                    vy = -0.3f,
                    vz = sz * 42f,
                    fromPlayer = true,
                    damage = dmg,
                    isPlasma = isPlasma
                )
            )
            audioEngine.play(if (isPlasma) SoundCue.WEAPON_PLASMA else SoundCue.WEAPON_AUTOCANNON)
        }
    }

    fun triggerMeleeAttack() {
        synchronized(lock) {
            if (mode != ControlMode.TITAN) return
            val mods = MechCatalog.computeOperationalModifiers(titanParts)
            if (!mods.leftWeaponOnline || heavyCooldown > 0f) return
            heavyCooldown = 0.75f
            meleeSwingTimer = 0.45f
            titanYaw = atan2(sin(cameraYaw), -cos(cameraYaw))

            val mech = activeMech ?: return
            val leftMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.LEFT_WEAPON])
            val baseMelee = if (mech.mechClass == MechClass.BERSERKER) 125f else 85f
            val dmg = baseMelee * (1f + (leftMod?.damageBonus ?: 0f))

            var hitAny = false
            for (i in 0 until enemies.size) {
                val e = enemies[i]
                if (e.aiState == EnemyAiState.DESTROYED) continue
                val d = hypot(e.x - titanX, e.z - titanZ)
                if (d <= 7.2f) {
                    e.hp = (e.hp - dmg).coerceAtLeast(0f)
                    e.hitFlashTimer = 0.16f
                    spawnBurstParticles(e.x, 2.5f, e.z, 1.0f, 0.7f, 0.2f, 12, ParticleKind.SMOKE)
                    hitAny = true
                    if (e.hp <= 0f) {
                        e.aiState = EnemyAiState.DESTROYED
                        score += if (e.type.isBoss) 1200 else 200
                    }
                }
            }
            audioEngine.play(SoundCue.MELEE_IMPACT)
            if (hitAny && mech.mechClass == MechClass.BERSERKER) {
                val torso = titanParts[MechPartType.TORSO]
                if (torso != null) {
                    titanParts[MechPartType.TORSO] = torso.copy(currentHp = (torso.currentHp + 12f).coerceAtMost(torso.maxHp))
                }
            }
        }
    }

    fun triggerSpecialAbility() {
        synchronized(lock) {
            if (mode != ControlMode.TITAN) return
            val mods = MechCatalog.computeOperationalModifiers(titanParts)
            if (!mods.specialAbilityOnline || specialCooldown > 0f || titanEnergy < 35f) return
            val mech = activeMech ?: return
            titanEnergy -= 35f
            specialCooldown = 6.5f
            audioEngine.play(SoundCue.SHIELD_PULSE)

            when (mech.mechClass) {
                MechClass.VANGUARD, MechClass.GUARDIAN -> {
                    shieldTimer = 5.0f
                    spawnBurstParticles(titanX, 3.0f, titanZ, 0.0f, 0.9f, 1.0f, 18)
                }
                MechClass.PHANTOM -> {
                    dashCooldown = 0f
                    val fx = sin(cameraYaw)
                    val fz = -cos(cameraYaw)
                    titanVx = fx * 32f
                    titanVz = fz * 32f
                    spawnBurstParticles(titanX, 3.0f, titanZ, 0.0f, 0.9f, 1.0f, 16)
                }
                MechClass.ARTILLERY -> {
                    val fx = sin(cameraYaw)
                    val fz = -cos(cameraYaw)
                    for (i in -2..2) {
                        val spread = i * 0.14f
                        val vx = (fx * cos(spread) - fz * sin(spread)) * 34f
                        val vz = (fx * sin(spread) + fz * cos(spread)) * 34f
                        projectiles.add(ProjectileEntity(titanX, titanY + 4.8f, titanZ, vx, 0.4f, vz, true, 75f, true))
                    }
                }
                MechClass.BERSERKER -> {
                    shieldTimer = 3.5f
                    enemies.filter { it.aiState != EnemyAiState.DESTROYED && hypot(it.x - titanX, it.z - titanZ) <= 10f }
                        .forEach { e ->
                            e.hp = (e.hp - 150f).coerceAtLeast(0f)
                            if (e.hp <= 0f) {
                                e.aiState = EnemyAiState.DESTROYED
                                score += 200
                            }
                        }
                    spawnBurstParticles(titanX, 2.8f, titanZ, 1.0f, 0.25f, 0.25f, 22, ParticleKind.SMOKE)
                }
            }
        }
    }

    fun triggerCockpitTransition() {
        synchronized(lock) {
            if (isTransitioningCockpit) return
            if (mode == ControlMode.HUMAN) {
                if (hypot(humanX - titanX, humanZ - titanZ) <= 6.8f) {
                    clearMovementInput()
                    isTransitioningCockpit = true
                    transitionIntoTitan = true
                    transitionProgress = 0f
                    audioEngine.play(SoundCue.COCKPIT_SEAL)
                }
            } else {
                if (titanY <= 0.15f) {
                    clearMovementInput()
                    isTransitioningCockpit = true
                    transitionIntoTitan = false
                    transitionProgress = 0f
                }
            }
        }
    }

    fun rotateCamera(dx: Float, dy: Float) {
        val sens = 0.0045f * settings.touchSensitivity
        cameraYaw += dx * sens
        cameraPitch = (cameraPitch + dy * sens).coerceIn(-0.15f, 0.95f)
    }

    /**
     * Zero-allocation ray march against worldBlocks so third-person camera never clips inside walls.
     * Returns t in [0.22f..1.0f] scaling the vector from target to desired camera position.
     */
    fun resolveCameraObstacleT(
        tx: Float,
        ty: Float,
        tz: Float,
        cx: Float,
        cy: Float,
        cz: Float
    ): Float {
        val steps = 10
        for (s in 1..steps) {
            val t = s.toFloat() / steps
            val px = tx + (cx - tx) * t
            val py = ty + (cy - ty) * t
            val pz = tz + (cz - tz) * t
            for (i in 0 until worldBlocks.size) {
                val b = worldBlocks[i]
                if (b.hp <= 0f || b.isVentArch) continue
                val pad = 0.45f
                if (px > b.x - b.sx * 0.5f - pad && px < b.x + b.sx * 0.5f + pad &&
                    pz > b.z - b.sz * 0.5f - pad && pz < b.z + b.sz * 0.5f + pad &&
                    py < b.y + b.sy * 0.5f + pad && py > b.y - b.sy * 0.5f - pad
                ) {
                    return ((s - 1).toFloat() / steps).coerceAtLeast(0.24f)
                }
            }
        }
        return 1.0f
    }

    fun buildHudSnapshot(): GameplayHudSnapshot {
        synchronized(lock) {
            val nearCockpit = mode == ControlMode.HUMAN && hypot(humanX - titanX, humanZ - titanZ) <= 6.8f
            val px = if (mode == ControlMode.HUMAN) humanX else titanX
            val pz = if (mode == ControlMode.HUMAN) humanZ else titanZ
            var nearLoot: String? = null
            for (i in 0 until pickups.size) {
                val p = pickups[i]
                if (!p.collected && hypot(px - p.x, pz - p.z) <= 5.5f) {
                    nearLoot = "Gần hộp tiếp tế: ${p.kind}"
                    break
                }
            }
            val mods = MechCatalog.computeOperationalModifiers(titanParts)
            val boss = enemies.firstOrNull { it.type.isBoss && it.aiState != EnemyAiState.DESTROYED }
            val bossWp = if (boss != null) {
                (if (boss.weakShoulderHp > 0f) 1 else 0) +
                    (if (boss.weakCoreHp > 0f) 1 else 0) +
                    (if (boss.weakLegHp > 0f) 1 else 0)
            } else 0
            val rt = Runtime.getRuntime()
            val ramMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt()

            val novaText = lastEventHint ?: MissionAndNovaCatalog.contextualAlert(
                mode = mode,
                warnings = mods.activeWarnings,
                nearCockpit = nearCockpit,
                bossActive = boss != null
            )

            return GameplayHudSnapshot(
                mode = mode,
                humanHp = humanHp,
                humanMaxHp = humanMaxHp,
                isCrouching = isCrouching,
                isSprinting = isSprinting,
                nearCockpit = nearCockpit,
                nearPickupLabel = nearLoot,
                isTransitioningCockpit = isTransitioningCockpit,
                activeMechName = activeMech?.mechClass?.displayName ?: "TITAN VANGUARD",
                activeMechClass = activeMech?.mechClass ?: MechClass.VANGUARD,
                titanEnergy = titanEnergy,
                titanMaxEnergy = titanMaxEnergy,
                dashCooldown = dashCooldown,
                specialCooldown = specialCooldown,
                reserveSwitchCooldown = reserveSwitchCooldown,
                shieldActive = shieldTimer > 0f,
                parts = titanParts.toMap(),
                modifiers = mods,
                enemiesRemaining = enemies.count { it.aiState != EnemyAiState.DESTROYED },
                cratesCollected = pickups.count { it.collected },
                bossName = boss?.type?.displayName,
                bossHpRatio = if (boss != null) (boss.hp / boss.maxHp).coerceIn(0f, 1f) else 0f,
                bossPhase = boss?.phase ?: 1,
                bossWeakPointsAlive = bossWp,
                scavengedLoot = lootCollected,
                novaMessage = novaText,
                missionTitle = currentMission.titleVi,
                missionObjective = currentMission.objectiveVi,
                missionComplete = missionComplete,
                missionFailed = missionFailed,
                score = score,
                fps = measuredFps,
                drawCalls = measuredDrawCalls,
                activeParticles = particles.size,
                ramMb = ramMb
            )
        }
    }
}

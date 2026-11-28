package com.example.engine

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.domain.model.CameraMode
import com.example.domain.model.ControlMode
import com.example.domain.model.DistrictZone
import com.example.domain.model.EnemyType
import com.example.domain.model.GraphicsPreset
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechPartHealth
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.domain.model.ModuleSlotType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class GpuMesh(
    val vboId: Int,
    val vertexCount: Int,
    val byteSize: Int,
    val strideFloats: Int = 10
)

class TitanGLRenderer(
    private val simulation: GameSimulation?,
    private val previewOnly: Boolean = false,
    private val assetManager: AssetManager? = null
) : GLSurfaceView.Renderer, GameRenderer {

    override val backend: RendererBackend = RendererBackend.OPENGL_ES_30

    override fun isRendererReady(): Boolean = shaderHealthy

    override fun getTelemetrySnapshot(): GraphicsDiagnosticsSnapshot =
        simulation?.latestDiagnostics ?: GraphicsDiagnosticsSnapshot(
            glVendor = glVendor,
            glRenderer = glRenderer,
            glVersion = glVersion,
            shaderHealthy = shaderHealthy,
            lastGlError = lastGlError,
            isLowRamDevice = isLowRamDevice
        )

    private var programId = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uLightDirLoc = 0
    private var uTintLoc = 0
    private var uShadowModeLoc = 0
    private var uShadowOpacityLoc = 0
    private var uUseTextureLoc = 0
    private var uBaseColorTextureLoc = 0
    private var shadowPassActive = false
    private var texturePassActive = false
    private var uvAttributeEnabled = false

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Pre-allocated scratch buffers/fields to guarantee zero GC allocations in render loop
    private var outX = 0f
    private var outY = 0f
    private var outZ = 0f
    private val deleteBuf = IntArray(1)
    private val statusBuf = IntArray(1)

    // Static meshes
    private var groundMesh: GpuMesh? = null
    private var softShadowMesh: GpuMesh? = null
    private var humanMesh: GpuMesh? = null
    private var unitCube: GpuMesh? = null
    private var enemyScoutMesh: GpuMesh? = null
    private var enemyHunterMesh: GpuMesh? = null
    private var enemyAssaultMesh: GpuMesh? = null
    private var enemyBossMesh: GpuMesh? = null

    private var supplyCrateMesh: GpuMesh? = null
    private var fuelDrumMesh: GpuMesh? = null
    private var utilityCabinetMesh: GpuMesh? = null
    private var fieldGeneratorMesh: GpuMesh? = null
    private var importedBarrelMesh: GpuMesh? = null
    private var importedBarrel01Mesh: GpuMesh? = null
    private var importedBarrel03Mesh: GpuMesh? = null
    private var importedUtilityBoxMesh: GpuMesh? = null
    private var importedUtilityBox01Mesh: GpuMesh? = null
    private var importedShelvesMesh: GpuMesh? = null
    private var importedCrateMesh: GpuMesh? = null
    private var importedBarrelTexture = 0
    private var importedBarrel01Texture = 0
    private var importedBarrel03Texture = 0
    private var importedUtilityBoxTexture = 0
    private var importedUtilityBox01Texture = 0
    private var importedShelvesTexture = 0
    private var importedCrateTexture = 0
    // Non-collidable scenery instances; positions stay away from the combat lane.
    private val environmentPropPositions = arrayOf(
        floatArrayOf(-27f, 0f, -19f), floatArrayOf(27f, 0f, -19f),
        floatArrayOf(-28f, 0f, 17f), floatArrayOf(28f, 0f, 17f),
        floatArrayOf(-21f, 0f, -29f), floatArrayOf(21f, 0f, -29f),
        floatArrayOf(-31f, 0f, 1f), floatArrayOf(31f, 0f, 1f)
    )

    // Dynamic Mech part meshes (rebuilt when loadout/class changes or GL context recreates)
    private var mechHeadMesh: GpuMesh? = null
    private var mechTorsoMesh: GpuMesh? = null
    private var mechLeftArmMesh: GpuMesh? = null
    private var mechRightArmMesh: GpuMesh? = null
    private var mechLegMesh: GpuMesh? = null
    private var mechBackMesh: GpuMesh? = null
    private var cachedMechSignature: String = ""

    @Volatile var previewMech: MechRosterItem? = null
    @Volatile var previewAngleDeg: Float = 25f
    @Volatile var isLowRamDevice: Boolean = false

    private var lastFrameNs = System.nanoTime()
    private var fpsTimerSec = 0f
    private var fpsCounter = 0
    private var currentDrawCalls = 0
    private var currentTriangles = 0
    private var totalGpuBufferBytes = 0
    private var totalTextureBytes = 0
    private var aspectRatio = 16f / 9f
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    private var glVendor = "Unknown"
    private var glRenderer = "Unknown"
    private var glVersion = "Unknown"
    private var shaderHealthy = false
    private var lastGlError = "None"
    private var slowFrameStreak = 0
    private var fallbackCooldownSec = 0f
    private var autoFallbackCount = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.043f, 0.059f, 0.078f, 1.0f) // #0B0F14
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        glVendor = GLES30.glGetString(GLES30.GL_VENDOR) ?: "Unknown"
        glRenderer = GLES30.glGetString(GLES30.GL_RENDERER) ?: "Unknown"
        glVersion = GLES30.glGetString(GLES30.GL_VERSION) ?: "Unknown"

        // Reset cached handles & counters on EGL context creation / recreation
        cachedMechSignature = ""
        mechHeadMesh = null
        mechTorsoMesh = null
        mechLeftArmMesh = null
        mechRightArmMesh = null
        mechLegMesh = null
        mechBackMesh = null
        totalGpuBufferBytes = 0
        totalTextureBytes = 0
        texturePassActive = false
        uvAttributeEnabled = false
        shadowPassActive = false
        slowFrameStreak = 0
        lastFrameNs = System.nanoTime()

        if (programId > 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
        programId = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        shaderHealthy = programId > 0
        if (shaderHealthy) {
            uMvpLoc = GLES30.glGetUniformLocation(programId, "uMVP")
            uModelLoc = GLES30.glGetUniformLocation(programId, "uModel")
            uLightDirLoc = GLES30.glGetUniformLocation(programId, "uLightDir")
            uTintLoc = GLES30.glGetUniformLocation(programId, "uTint")
            uShadowModeLoc = GLES30.glGetUniformLocation(programId, "uShadowMode")
            uShadowOpacityLoc = GLES30.glGetUniformLocation(programId, "uShadowOpacity")
            uUseTextureLoc = GLES30.glGetUniformLocation(programId, "uUseTexture")
            uBaseColorTextureLoc = GLES30.glGetUniformLocation(programId, "uBaseColorTexture")
            GLES30.glUseProgram(programId)
            GLES30.glUniform1i(uBaseColorTextureLoc, 0)
        }

        groundMesh = uploadMesh(ProceduralMeshBuilder.buildGroundGrid(75f, 10f))
        softShadowMesh = uploadMesh(buildSoftShadowMesh())
        humanMesh = uploadMesh(ProceduralMeshBuilder.buildHumanFigure())
        unitCube = uploadMesh(ProceduralMeshBuilder.buildUnitCube(1f, 1f, 1f, 0f))
        supplyCrateMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(2.0f, 1.35f, 1.45f, 0.34f, 0.27f, 0.18f),
                ProceduralMeshBuilder.buildBox(2.12f, 0.16f, 1.55f, 0.72f, 0.40f, 0.12f, 0.1f, 0f, 0.48f, 0f),
                ProceduralMeshBuilder.buildBox(0.16f, 1.40f, 1.56f, 0.72f, 0.40f, 0.12f, 0.1f)
            )
        )
        fuelDrumMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(0.92f, 1.42f, 0.92f, 0.30f, 0.34f, 0.34f),
                ProceduralMeshBuilder.buildBox(0.98f, 0.14f, 0.98f, 0.78f, 0.30f, 0.12f, 0.05f, 0f, 0.38f, 0f),
                ProceduralMeshBuilder.buildBox(0.98f, 0.14f, 0.98f, 0.78f, 0.30f, 0.12f, 0.05f, 0f, -0.38f, 0f)
            )
        )
        utilityCabinetMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(1.1f, 2.2f, 0.75f, 0.22f, 0.30f, 0.34f),
                ProceduralMeshBuilder.buildBox(0.68f, 0.78f, 0.10f, 0.0f, 0.76f, 0.86f, 0.8f, 0f, 0.22f, 0.42f),
                ProceduralMeshBuilder.buildBox(0.82f, 0.10f, 0.12f, 0.68f, 0.74f, 0.76f, 0f, 0f, -0.35f, 0.43f)
            )
        )
        fieldGeneratorMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(1.8f, 1.35f, 1.15f, 0.27f, 0.32f, 0.31f),
                ProceduralMeshBuilder.buildBox(1.92f, 0.14f, 1.2f, 0.95f, 0.55f, 0.12f, 0.1f, 0f, 0.5f, 0f),
                ProceduralMeshBuilder.buildBox(0.22f, 0.75f, 0.16f, 0.0f, 0.82f, 0.90f, 0.9f, 0.48f, 0f, 0.62f),
                ProceduralMeshBuilder.buildBox(0.22f, 0.75f, 0.16f, 0.0f, 0.82f, 0.90f, 0.9f, -0.48f, 0f, 0.62f)
            )
        )

        importedBarrelMesh = loadPackedMesh("scenery/barrel_02.mesh")
        importedBarrel01Mesh = loadPackedMesh("scenery/barrel_01.mesh")
        importedBarrel03Mesh = loadPackedMesh("scenery/barrel_03.mesh")
        importedUtilityBoxMesh = loadPackedMesh("scenery/utility_box_02.mesh")
        importedUtilityBox01Mesh = loadPackedMesh("scenery/utility_box_01.mesh")
        importedShelvesMesh = loadPackedMesh("scenery/steel_frame_shelves_01.mesh")
        importedCrateMesh = loadPackedMesh("scenery/plastic_crate_02.mesh")
        importedBarrelTexture = loadBaseColorTexture("scenery/barrel_02_mat0_base.jpg")
        importedBarrel01Texture = loadBaseColorTexture("scenery/barrel_01_mat0_base.jpg")
        importedBarrel03Texture = loadBaseColorTexture("scenery/barrel_03_mat0_base.jpg")
        importedUtilityBoxTexture = loadBaseColorTexture("scenery/utility_box_02_mat0_base.jpg")
        importedUtilityBox01Texture = loadBaseColorTexture("scenery/utility_box_01_mat0_base.jpg")
        importedShelvesTexture = loadBaseColorTexture("scenery/steel_frame_shelves_01_mat0_base.jpg")
        importedCrateTexture = loadBaseColorTexture("scenery/plastic_crate_02_mat0_base.jpg")

        enemyScoutMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(1.5f, 0.55f, 1.7f, 0.25f, 0.18f, 0.34f, 0f, 0f, 0f, 0f),
                ProceduralMeshBuilder.buildBox(0.5f, 0.25f, 0.2f, 1.0f, 0.15f, 0.35f, 1.0f, 0f, 0f, 0.86f)
            )
        )
        enemyHunterMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(1.4f, 1.8f, 1.3f, 0.32f, 0.14f, 0.22f, 0f, 0f, 1.6f, 0f),
                ProceduralMeshBuilder.buildBox(0.4f, 1.4f, 0.4f, 0.18f, 0.18f, 0.22f, 0f, -0.55f, 0.7f, 0f),
                ProceduralMeshBuilder.buildBox(0.4f, 1.4f, 0.4f, 0.18f, 0.18f, 0.22f, 0f, 0.55f, 0.7f, 0f),
                ProceduralMeshBuilder.buildBox(0.9f, 0.22f, 0.2f, 1.0f, 0.25f, 0.3f, 1.0f, 0f, 2.0f, 0.68f)
            )
        )
        enemyAssaultMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildStylizedArmoredTorso(0.28f, 0.18f, 0.38f, 0.85f, 0.25f, 1.0f, 2, "VANGUARD").vertices,
                ProceduralMeshBuilder.buildBox(0.8f, 2.4f, 0.9f, 0.2f, 0.16f, 0.26f, 0f, -0.9f, -1.6f, 0f),
                ProceduralMeshBuilder.buildBox(0.8f, 2.4f, 0.9f, 0.2f, 0.16f, 0.26f, 0f, 0.9f, -1.6f, 0f)
            )
        )
        enemyBossMesh = uploadMesh(
            ProceduralMeshBuilder.combine(
                ProceduralMeshBuilder.buildBox(5.2f, 4.4f, 3.8f, 0.22f, 0.12f, 0.28f, 0f, 0f, 5.2f, 0f),
                ProceduralMeshBuilder.buildBox(1.6f, 3.4f, 1.6f, 0.16f, 0.10f, 0.20f, 0f, -1.7f, 1.7f, 0f),
                ProceduralMeshBuilder.buildBox(1.6f, 3.4f, 1.6f, 0.16f, 0.10f, 0.20f, 0f, 1.7f, 1.7f, 0f),
                ProceduralMeshBuilder.buildBox(1.4f, 1.4f, 2.8f, 0.75f, 0.22f, 1.0f, 0.9f, 3.2f, 7.1f, 0.8f),
                ProceduralMeshBuilder.buildBox(1.6f, 1.2f, 0.4f, 0.9f, 0.2f, 1.0f, 1.0f, 0f, 5.2f, 1.95f)
            )
        )

        val err = GLES30.glGetError()
        if (err != GLES30.GL_NO_ERROR) {
            lastGlError = "GL_ERR_0x${Integer.toHexString(err)}"
            LocalDiagnosticLogger.logError("TitanGL", "Context init error=$lastGlError vendor=$glVendor renderer=$glRenderer")
        } else {
            LocalDiagnosticLogger.logInfo("TitanGL", "Init OK: $glVendor | $glRenderer | $glVersion | VBO=${totalGpuBufferBytes / 1024}KB")
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width
        surfaceHeight = height
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspectRatio, 0.35f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDtSec = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat()
        val dt = rawDtSec.coerceIn(0.001f, 0.05f)
        val frameMs = (rawDtSec * 1000f).coerceIn(1f, 250f)
        lastFrameNs = nowNs

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (!shaderHealthy) return

        GLES30.glUseProgram(programId)
        GLES30.glUniform3f(uLightDirLoc, 0.45f, 0.82f, 0.35f)
        currentDrawCalls = 0
        currentTriangles = 0

        if (previewOnly) {
            drawMechTurntablePreview(dt)
            return
        }

        val sim = simulation ?: return
        sim.step(dt)

        if (fallbackCooldownSec > 0f) {
            fallbackCooldownSec = (fallbackCooldownSec - dt).coerceAtLeast(0f)
        }
        if (!sim.isPaused && frameMs > 46f && sim.settings.graphicsPreset != GraphicsPreset.LOW) {
            slowFrameStreak++
            if (slowFrameStreak >= 90 && fallbackCooldownSec <= 0f) {
                slowFrameStreak = 0
                fallbackCooldownSec = 8f
                autoFallbackCount++
                LocalDiagnosticLogger.logInfo("TitanGL", "Sustained slow frame (${frameMs.toInt()}ms); auto-stepping down GraphicsPreset")
                sim.onRequestQualityFallback?.invoke()
            }
        } else if (frameMs <= 34f) {
            slowFrameStreak = (slowFrameStreak - 1).coerceAtLeast(0)
        }

        synchronized(sim.lock) {
            val mech = sim.activeMech
            if (mech != null) ensureMechMeshes(mech)

            setupCamera(sim)
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            groundMesh?.let { drawMesh(it, 0f, 0f, 0f, 0f, 1f, 1f, 1f) }

            val camTargetX = if (sim.mode == ControlMode.HUMAN) sim.humanX else sim.titanX
            val camTargetZ = if (sim.mode == ControlMode.HUMAN) sim.humanZ else sim.titanZ
            val maxCullDist = when (sim.settings.graphicsPreset.drawDetailLevel) {
                1 -> 62f
                2 -> 82f
                else -> 115f
            }

            drawGroundShadows(sim, camTargetX, camTargetZ, maxCullDist)

            val cube = unitCube
            if (cube != null) {
                for (i in 0 until sim.worldBlocks.size) {
                    val b = sim.worldBlocks[i]
                    if (b.hp <= 0f) continue
                    if (hypot(b.x - camTargetX, b.z - camTargetZ) > maxCullDist) continue
                    drawMesh(cube, b.x, b.y, b.z, 0f, b.sx, b.sy, b.sz, b.r, b.g, b.b)
                }

                for (i in 0 until sim.pickups.size) {
                    val node = sim.pickups[i]
                    if (node.collected) continue
                    var r = 1.0f; var g = 0.55f; var b = 0.1f
                    when (node.kind) {
                        "ENERGY" -> { r = 0.0f; g = 0.9f; b = 1.0f }
                        "ALIEN" -> { r = 0.75f; g = 0.30f; b = 1.0f }
                        "KIT" -> { r = 0.2f; g = 0.95f; b = 0.55f }
                    }
                    val bob = sin(sim.totalElapsedSec * 3f + node.x) * 0.25f + 0.85f
                    drawMesh(cube, node.x, bob, node.z, sim.totalElapsedSec * 1.8f, 0.85f, 0.85f, 0.85f, r * 1.4f, g * 1.4f, b * 1.4f)
                }
            }

            drawBattlefieldDressing(sim, camTargetX, camTargetZ, maxCullDist)

            if (sim.mode == ControlMode.HUMAN || sim.isTransitioningCockpit) {
                humanMesh?.let {
                    val scaleY = if (sim.isCrouching) 0.62f else 1.0f
                    drawMesh(it, sim.humanX, sim.humanY, sim.humanZ, sim.humanYaw, 1f, scaleY, 1f)
                }
            }

            val hideTitanBodyForCockpit = sim.mode == ControlMode.TITAN &&
                sim.settings.cameraMode == CameraMode.COCKPIT &&
                !sim.isTransitioningCockpit
            if (!hideTitanBodyForCockpit && mech != null) {
                drawArticulatedTitan(
                    x = sim.titanX,
                    y = sim.titanY,
                    z = sim.titanZ,
                    yaw = sim.titanYaw,
                    stride = sim.titanStridePhase,
                    meleeTimer = sim.meleeSwingTimer,
                    parts = sim.titanParts,
                    shieldActive = sim.shieldTimer > 0f
                )
            }

            for (i in 0 until sim.enemies.size) {
                val enemy = sim.enemies[i]
                if (enemy.aiState == EnemyAiState.DESTROYED) continue
                val mesh = when (enemy.type) {
                    EnemyType.SCOUT_DRONE -> enemyScoutMesh
                    EnemyType.HUNTER_BOT -> enemyHunterMesh
                    EnemyType.ASSAULT_MECH, EnemyType.SIEGE_WALKER -> enemyAssaultMesh
                    EnemyType.COLOSSUS_BOSS -> enemyBossMesh
                }
                val scale = if (enemy.type == EnemyType.SIEGE_WALKER) 1.35f else 1.0f
                val baseOffset = if (enemy.type == EnemyType.ASSAULT_MECH || enemy.type == EnemyType.SIEGE_WALKER) 2.8f * scale else enemy.y
                val animBob = when {
                    enemy.type == EnemyType.SCOUT_DRONE -> sin(enemy.animPhase) * 0.28f
                    enemy.aiState == EnemyAiState.PURSUE || enemy.aiState == EnemyAiState.INVESTIGATE -> abs(sin(enemy.animPhase)) * 0.16f
                    else -> 0f
                }
                val flash = enemy.hitFlashTimer > 0f
                val tr = if (flash) 1.9f else if (enemy.type.isBoss && enemy.phase == 2) 1.35f else 1.0f
                val tg = if (flash) 1.65f else if (enemy.type.isBoss && enemy.phase == 2) 0.78f else 1.0f
                val tb = if (flash) 1.4f else 1.0f
                mesh?.let {
                    drawMesh(it, enemy.x, baseOffset + animBob, enemy.z, enemy.yaw, scale, scale, scale, tr, tg, tb)
                }
                if (enemy.type.isBoss && enemy.telegraphTimer > 0f && cube != null) {
                    val pulse = 0.85f + sin(sim.totalElapsedSec * 14f) * 0.25f
                    drawMesh(
                        cube,
                        enemy.telegraphX,
                        0.08f,
                        enemy.telegraphZ,
                        0f,
                        enemy.telegraphRadius * 2f,
                        0.12f,
                        enemy.telegraphRadius * 2f,
                        1.2f * pulse,
                        0.18f,
                        0.25f
                    )
                }
            }

            if (cube != null) {
                for (i in 0 until sim.projectiles.size) {
                    val p = sim.projectiles[i]
                    val r: Float; val g: Float; val b: Float
                    if (p.fromPlayer && p.isPlasma) {
                        r = 0.75f; g = 0.35f; b = 1.0f
                    } else if (p.fromPlayer) {
                        r = 0.0f; g = 0.95f; b = 1.0f
                    } else {
                        r = 1.0f; g = 0.25f; b = 0.35f
                    }
                    drawMesh(cube, p.x, p.y, p.z, 0f, 0.38f, 0.38f, 0.72f, r * 1.8f, g * 1.8f, b * 1.8f)
                }
                for (i in 0 until sim.particles.size) {
                    val pt = sim.particles[i]
                    drawMesh(cube, pt.x, pt.y, pt.z, 0f, pt.size, pt.size, pt.size, pt.r * 1.5f, pt.g * 1.5f, pt.b * 1.5f)
                }
            }

            sim.measuredDrawCalls = currentDrawCalls
            sim.measuredTriangles = currentTriangles
        }

        fpsCounter++
        fpsTimerSec += dt
        if (fpsTimerSec >= 0.5f) {
            val fpsVal = (fpsCounter / fpsTimerSec).toInt().coerceAtLeast(1)
            val err = GLES30.glGetError()
            if (err != GLES30.GL_NO_ERROR) {
                lastGlError = "GL_ERR_0x${Integer.toHexString(err)}"
                if (err == GLES30.GL_OUT_OF_MEMORY && sim.settings.graphicsPreset != GraphicsPreset.LOW) {
                    autoFallbackCount++
                    sim.onRequestQualityFallback?.invoke()
                }
            }
            sim.measuredFps = fpsVal
            sim.measuredFrameTimeMs = frameMs
            sim.latestDiagnostics = GraphicsDiagnosticsSnapshot(
                fps = fpsVal,
                frameTimeMs = frameMs,
                drawCalls = currentDrawCalls,
                triangleCount = currentTriangles,
                gpuBufferKb = (totalGpuBufferBytes / 1024).coerceAtLeast(1),
                textureMemoryKb = totalTextureBytes / 1024,
                renderWidth = surfaceWidth,
                renderHeight = surfaceHeight,
                resolutionScale = sim.settings.graphicsPreset.resolutionScale,
                activePresetName = sim.settings.graphicsPreset.name,
                glVendor = glVendor,
                glRenderer = glRenderer,
                glVersion = glVersion,
                shaderHealthy = shaderHealthy,
                lastGlError = lastGlError,
                autoFallbackCount = autoFallbackCount,
                isLowRamDevice = isLowRamDevice
            )
            fpsCounter = 0
            fpsTimerSec = 0f
        }
    }

    private fun drawMechTurntablePreview(dt: Float) {
        val mech = previewMech ?: return
        ensureMechMeshes(mech)
        previewAngleDeg = (previewAngleDeg + dt * 28f) % 360f
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 3.8f, 9.6f,
            0f, 2.7f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        unitCube?.let {
            drawMesh(it, 0f, -0.18f, 0f, 0f, 5.2f, 0.3f, 5.2f, 0.12f, 0.16f, 0.22f)
        }
        drawArticulatedTitan(
            x = 0f,
            y = 0f,
            z = 0f,
            yaw = Math.toRadians(previewAngleDeg.toDouble()).toFloat(),
            stride = 0f,
            meleeTimer = 0f,
            parts = mech.parts,
            shieldActive = false
        )
    }

    private fun drawGroundShadows(sim: GameSimulation, targetX: Float, targetZ: Float, maxCullDist: Float) {
        val mesh = softShadowMesh ?: return
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        if (sim.mode == ControlMode.HUMAN || sim.isTransitioningCockpit) {
            drawSoftShadow(mesh, sim.humanX, sim.humanZ, 0.78f, 0.56f, 0.20f, sim.humanY)
        }
        val hideTitanBodyForCockpit = sim.mode == ControlMode.TITAN &&
            sim.settings.cameraMode == CameraMode.COCKPIT && !sim.isTransitioningCockpit
        if (!hideTitanBodyForCockpit) {
            drawSoftShadow(mesh, sim.titanX, sim.titanZ, 2.8f, 2.15f, 0.22f, sim.titanY)
        }

        if (sim.settings.graphicsPreset.drawDetailLevel >= 2) {
            for (i in 0 until sim.enemies.size) {
                val enemy = sim.enemies[i]
                if (enemy.aiState == EnemyAiState.DESTROYED) continue
                if (hypot(enemy.x - targetX, enemy.z - targetZ) > maxCullDist) continue
                val isDrone = enemy.type == EnemyType.SCOUT_DRONE
                val radius = if (enemy.type.isBoss) 4.1f else if (isDrone) 1.15f else 2.0f
                val lift = if (isDrone) enemy.y + abs(sin(enemy.animPhase)) * 0.28f else 0f
                drawSoftShadow(mesh, enemy.x, enemy.z, radius, radius * 0.76f, if (isDrone) 0.16f else 0.20f, lift)
            }
        }

        if (sim.settings.graphicsPreset.drawDetailLevel >= 3) {
            for (i in environmentPropPositions.indices) {
                val pos = environmentPropPositions[i]
                if (hypot(pos[0] - targetX, pos[2] - targetZ) > maxCullDist) continue
                val radiusX = if (i == 2 || i == 5) 1.05f else if (i == 6 || i == 7) 1.35f else 1.2f
                val radiusZ = if (i == 2 || i == 5) 0.72f else 0.95f
                drawSoftShadow(mesh, pos[0], pos[2], radiusX, radiusZ, 0.15f, 0f)
            }
        }

        if (shadowPassActive) {
            GLES30.glUniform1i(uShadowModeLoc, 0)
            shadowPassActive = false
        }
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawSoftShadow(
        mesh: GpuMesh,
        x: Float,
        z: Float,
        radiusX: Float,
        radiusZ: Float,
        opacity: Float,
        height: Float
    ) {
        val heightFactor = 1f / (1f + height.coerceAtLeast(0f) * 0.10f)
        val spread = 1f + height.coerceAtLeast(0f) * 0.12f
        drawMesh(
            mesh, x, 0.035f, z, 0f,
            radiusX * spread, 1f, radiusZ * spread,
            shadowOpacity = opacity * heightFactor
        )
    }

    private fun buildSoftShadowMesh(): MeshData {
        val segments = 16
        val vertices = ArrayList<Float>(segments * 15 * 10)
        val step = (Math.PI * 2.0 / segments).toFloat()

        fun vertex(x: Float, z: Float, alpha: Float) {
            vertices.add(x); vertices.add(0f); vertices.add(z)
            vertices.add(0f); vertices.add(1f); vertices.add(0f)
            vertices.add(0.02f); vertices.add(0.03f); vertices.add(0.04f)
            vertices.add(alpha)
        }
        fun point(radius: Float, angle: Float): Pair<Float, Float> =
            Pair(cos(angle) * radius, sin(angle) * radius)

        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val p10 = point(0.42f, a0); val p11 = point(0.42f, a1)
            vertex(0f, 0f, 1f); vertex(p11.first, p11.second, 0.82f); vertex(p10.first, p10.second, 0.82f)

            val p20 = point(0.74f, a0); val p21 = point(0.74f, a1)
            vertex(p10.first, p10.second, 0.82f); vertex(p21.first, p21.second, 0.35f); vertex(p20.first, p20.second, 0.35f)
            vertex(p10.first, p10.second, 0.82f); vertex(p11.first, p11.second, 0.82f); vertex(p21.first, p21.second, 0.35f)

            val p30 = point(1f, a0); val p31 = point(1f, a1)
            vertex(p20.first, p20.second, 0.35f); vertex(p31.first, p31.second, 0f); vertex(p30.first, p30.second, 0f)
            vertex(p20.first, p20.second, 0.35f); vertex(p21.first, p21.second, 0.35f); vertex(p31.first, p31.second, 0f)
        }
        return MeshData(vertices.toFloatArray())
    }

    private fun drawBattlefieldDressing(sim: GameSimulation, targetX: Float, targetZ: Float, maxCullDist: Float) {
        val zone = sim.currentMission.district
        val tintR: Float
        val tintG: Float
        val tintB: Float
        when (zone) {
            DistrictZone.RESIDENTIAL_RUINS -> { tintR = 0.90f; tintG = 0.78f; tintB = 0.60f }
            DistrictZone.INDUSTRIAL_YARD -> { tintR = 1.0f; tintG = 0.86f; tintB = 0.68f }
            DistrictZone.MILITARY_BUNKER -> { tintR = 0.72f; tintG = 0.92f; tintB = 0.77f }
            DistrictZone.RESEARCH_LAB -> { tintR = 0.72f; tintG = 0.90f; tintB = 1.0f }
            DistrictZone.ALIEN_FORTRESS -> { tintR = 0.92f; tintG = 0.70f; tintB = 1.0f }
        }
        for (i in environmentPropPositions.indices) {
            val pos = environmentPropPositions[i]
            if (hypot(pos[0] - targetX, pos[2] - targetZ) > maxCullDist) continue
            when (i) {
                0, 3 -> {
                    val mesh = importedCrateMesh
                    if (mesh != null && importedCrateTexture > 0) {
                        drawMesh(mesh, pos[0], 0f, pos[2], if (i == 0) 0.15f else -0.35f,
                            3.4f, 3.4f, 3.4f, tintR, tintG, tintB, textureId = importedCrateTexture)
                    } else supplyCrateMesh?.let {
                        drawMesh(it, pos[0], 0.78f, pos[2], 0.15f, 1f, 1f, 1f)
                    }
                }
                1, 4 -> {
                    val useBarrel03 = i == 4 &&
                        (zone == DistrictZone.INDUSTRIAL_YARD || zone == DistrictZone.MILITARY_BUNKER)
                    val mesh = when {
                        i == 1 -> importedBarrelMesh
                        useBarrel03 -> importedBarrel03Mesh
                        else -> importedBarrel01Mesh
                    }
                    val texture = when {
                        i == 1 -> importedBarrelTexture
                        useBarrel03 -> importedBarrel03Texture
                        else -> importedBarrel01Texture
                    }
                    if (mesh != null && texture > 0) {
                        drawMesh(mesh, pos[0], 0f, pos[2], 0.25f, 1.45f, 1.15f, 1.45f,
                            tintR, tintG, tintB, textureId = texture)
                    } else fuelDrumMesh?.let {
                        drawMesh(it, pos[0], 0.72f, pos[2], 0.25f, 1f, 1f, 1f, tintR, tintG, tintB)
                    }
                }
                2, 5 -> {
                    val isUtilityBox02 = i == 2
                    val mesh = if (isUtilityBox02) importedUtilityBoxMesh else importedUtilityBox01Mesh
                    val texture = if (isUtilityBox02) importedUtilityBoxTexture else importedUtilityBox01Texture
                    if (mesh != null && texture > 0) {
                        val scaleX = if (isUtilityBox02) 1.1f else 1.8f
                        val scaleZ = if (isUtilityBox02) 1.1f else 1.15f
                        drawMesh(mesh, pos[0], 0f, pos[2], if (i == 2) 0f else Math.PI.toFloat(),
                            scaleX, 1.05f, scaleZ, tintR, tintG, tintB, textureId = texture)
                    } else utilityCabinetMesh?.let {
                        drawMesh(it, pos[0], 1.1f, pos[2], if (i == 2) 0f else Math.PI.toFloat(),
                            1f, 1f, 1f, tintR, tintG, tintB)
                    }
                }
                else -> {
                    val mesh = importedShelvesMesh
                    if (mesh != null && importedShelvesTexture > 0) {
                        drawMesh(mesh, pos[0], 0.02f, pos[2], if (i == 6) 0f else (Math.PI.toFloat() / 2f),
                            0.12f, 0.12f, 0.12f, tintR, tintG, tintB, textureId = importedShelvesTexture)
                    } else fieldGeneratorMesh?.let {
                        drawMesh(it, pos[0], 0.70f, pos[2], if (i == 6) 0f else (Math.PI.toFloat() / 2f), 1f, 1f, 1f)
                    }
                }
            }
        }
    }

    private fun computeWorldPos(
        baseX: Float,
        torsoY: Float,
        baseZ: Float,
        sinY: Float,
        cosY: Float,
        lx: Float,
        ly: Float,
        lz: Float
    ) {
        outX = baseX + lx * cosY + lz * sinY
        outY = torsoY + ly
        outZ = baseZ - lx * sinY + lz * cosY
    }

    private fun drawArticulatedTitan(
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        stride: Float,
        meleeTimer: Float,
        parts: Map<MechPartType, MechPartHealth>,
        shieldActive: Boolean
    ) {
        val torsoY = y + 3.4f + abs(sin(stride)) * 0.12f
        val sinY = sin(yaw)
        val cosY = cos(yaw)

        val torsoPart = parts[MechPartType.TORSO]
        val torsoDamaged = torsoPart?.isDamaged == true
        mechTorsoMesh?.let {
            drawMesh(
                it, x, torsoY, z, yaw, 1f, 1f, 1f,
                if (torsoDamaged) 1.0f else 1f,
                if (torsoDamaged) 0.65f else 1f,
                if (torsoDamaged) 0.55f else 1f
            )
        }

        if (parts[MechPartType.HEAD]?.isDestroyed != true) {
            mechHeadMesh?.let {
                computeWorldPos(x, torsoY, z, sinY, cosY, 0f, 1.05f, 0f)
                drawMesh(it, outX, outY, outZ, yaw, 1f, 1f, 1f)
            }
        }

        if (parts[MechPartType.BACK_EQUIPMENT]?.isDestroyed != true) {
            mechBackMesh?.let {
                drawMesh(it, x, torsoY, z, yaw, 1f, 1f, 1f)
            }
        }

        if (parts[MechPartType.LEFT_ARM]?.isDestroyed != true) {
            mechLeftArmMesh?.let {
                val swingOffset = if (meleeTimer > 0f) sin(meleeTimer * 8f) * 0.8f else 0f
                computeWorldPos(x, torsoY, z, sinY, cosY, -1.42f, 0.35f, swingOffset)
                drawMesh(it, outX, outY, outZ, yaw, 1f, 1f, 1f)
            }
        }

        if (parts[MechPartType.RIGHT_ARM]?.isDestroyed != true) {
            mechRightArmMesh?.let {
                computeWorldPos(x, torsoY, z, sinY, cosY, 1.42f, 0.35f, 0f)
                drawMesh(it, outX, outY, outZ, yaw, 1f, 1f, 1f)
            }
        }

        val legSwing = sin(stride) * 0.45f
        if (parts[MechPartType.LEFT_LEG]?.isDestroyed != true) {
            mechLegMesh?.let {
                computeWorldPos(x, torsoY, z, sinY, cosY, -0.72f, -0.75f, legSwing)
                drawMesh(it, outX, outY, outZ, yaw, 1f, 1f, 1f)
            }
        }
        if (parts[MechPartType.RIGHT_LEG]?.isDestroyed != true) {
            mechLegMesh?.let {
                computeWorldPos(x, torsoY, z, sinY, cosY, 0.72f, -0.75f, -legSwing)
                drawMesh(it, outX, outY, outZ, yaw, 1f, 1f, 1f)
            }
        }

        if (shieldActive) {
            unitCube?.let { cube ->
                drawMesh(cube, x, torsoY, z, yaw, 4.2f, 5.2f, 4.2f, 0.1f, 0.85f, 1.0f)
            }
        }
    }

    private fun setupCamera(sim: GameSimulation) {
        if (sim.isTransitioningCockpit) {
            val t = sim.transitionProgress.let { if (sim.transitionIntoTitan) it else 1f - it }
            val startX = sim.humanX - sin(sim.cameraYaw) * 6f
            val startY = sim.humanY + 3.2f
            val startZ = sim.humanZ + cos(sim.cameraYaw) * 6f
            val endX = sim.titanX + sin(sim.titanYaw) * 1.4f
            val endY = sim.titanY + 4.1f
            val endZ = sim.titanZ + cos(sim.titanYaw) * 1.4f
            val cx = startX + (endX - startX) * t
            val cy = startY + (endY - startY) * t
            val cz = startZ + (endZ - startZ) * t
            Matrix.setLookAtM(viewMatrix, 0, cx, cy, cz, sim.titanX, sim.titanY + 3.6f, sim.titanZ, 0f, 1f, 0f)
            return
        }

        val isHuman = sim.mode == ControlMode.HUMAN
        val targetX = if (isHuman) sim.humanX else sim.titanX
        val targetY = if (isHuman) (sim.humanY + (if (sim.isCrouching) 0.9f else 1.45f)) else (sim.titanY + 4.0f)
        val targetZ = if (isHuman) sim.humanZ else sim.titanZ

        when (sim.settings.cameraMode) {
            CameraMode.THIRD_PERSON -> {
                val dist = if (isHuman) 7.5f else 13.5f
                val height = if (isHuman) 3.4f else 6.2f
                val rawCamX = targetX - sin(sim.cameraYaw) * dist * cos(sim.cameraPitch)
                val rawCamY = (targetY + height * 0.45f + sin(sim.cameraPitch) * dist * 0.65f).coerceAtLeast(1.2f)
                val rawCamZ = targetZ + cos(sim.cameraYaw) * dist * cos(sim.cameraPitch)
                val clearT = sim.resolveCameraObstacleT(targetX, targetY, targetZ, rawCamX, rawCamY, rawCamZ)
                val camX = targetX + (rawCamX - targetX) * clearT
                val camY = (targetY + (rawCamY - targetY) * clearT).coerceAtLeast(1.05f)
                val camZ = targetZ + (rawCamZ - targetZ) * clearT
                Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, targetX, targetY, targetZ, 0f, 1f, 0f)
            }
            CameraMode.COCKPIT -> {
                val lookX = targetX + sin(sim.cameraYaw) * 18f
                val lookY = targetY - sin(sim.cameraPitch) * 8f
                val lookZ = targetZ - cos(sim.cameraYaw) * 18f
                Matrix.setLookAtM(viewMatrix, 0, targetX, targetY + 0.35f, targetZ, lookX, lookY, lookZ, 0f, 1f, 0f)
            }
            CameraMode.TOP_DOWN_TACTICAL -> {
                val dist = if (isHuman) 14f else 22f
                val height = if (isHuman) 22f else 32f
                val rawCamX = targetX - sin(sim.cameraYaw) * dist * 0.4f
                val rawCamY = targetY + height
                val rawCamZ = targetZ + cos(sim.cameraYaw) * dist * 0.4f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    rawCamX, rawCamY, rawCamZ,
                    targetX, targetY, targetZ,
                    0f, 1f, 0f
                )
            }
        }
    }

    private fun deleteMesh(mesh: GpuMesh?) {
        if (mesh != null && mesh.vboId > 0) {
            deleteBuf[0] = mesh.vboId
            GLES30.glDeleteBuffers(1, deleteBuf, 0)
            totalGpuBufferBytes = (totalGpuBufferBytes - mesh.byteSize).coerceAtLeast(0)
        }
    }

    private fun ensureMechMeshes(mech: MechRosterItem) {
        val sig = "${mech.mechClass.name}:${mech.equippedModules.values.joinToString(",")}"
        if (sig == cachedMechSignature) return
        cachedMechSignature = sig

        deleteMesh(mechHeadMesh)
        deleteMesh(mechTorsoMesh)
        deleteMesh(mechLeftArmMesh)
        deleteMesh(mechRightArmMesh)
        deleteMesh(mechLegMesh)
        deleteMesh(mechBackMesh)

        val pr = ((mech.mechClass.primaryColorHex shr 16) and 0xFF) / 255f
        val pg = ((mech.mechClass.primaryColorHex shr 8) and 0xFF) / 255f
        val pb = (mech.mechClass.primaryColorHex and 0xFF) / 255f

        val ar = ((mech.mechClass.accentColorHex shr 16) and 0xFF) / 255f
        val ag = ((mech.mechClass.accentColorHex shr 8) and 0xFF) / 255f
        val ab = (mech.mechClass.accentColorHex and 0xFF) / 255f

        val headMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.HEAD_SENSOR])
        val torsoMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.TORSO_ARMOR])
        val leftMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.LEFT_WEAPON])
        val rightMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.RIGHT_WEAPON])
        val backMod = MechCatalog.findModule(mech.equippedModules[ModuleSlotType.BACK_SYSTEM])

        mechHeadMesh = uploadMesh(
            ProceduralMeshBuilder.buildHeadUnit(pr, pg, pb, ar, ag, ab, hasAntenna = (headMod?.visualStyleId ?: 1) >= 2)
        )
        mechTorsoMesh = uploadMesh(
            ProceduralMeshBuilder.buildStylizedArmoredTorso(
                pr, pg, pb, ar, ag, ab,
                style = torsoMod?.visualStyleId ?: 1,
                chassisCode = mech.mechClass.name
            )
        )
        mechLeftArmMesh = uploadMesh(
            ProceduralMeshBuilder.buildArmUnit(pr, pg, pb, ar, ag, ab, style = leftMod?.visualStyleId ?: 2)
        )
        mechRightArmMesh = uploadMesh(
            ProceduralMeshBuilder.buildArmUnit(pr, pg, pb, ar, ag, ab, style = rightMod?.visualStyleId ?: 1)
        )
        mechLegMesh = uploadMesh(
            ProceduralMeshBuilder.buildLegUnit(pr, pg, pb, ar, ag, ab)
        )
        mechBackMesh = uploadMesh(
            ProceduralMeshBuilder.buildBackSystem(backMod?.visualStyleId ?: 1, ar, ag, ab)
        )
    }

    private fun drawMesh(
        mesh: GpuMesh,
        x: Float,
        y: Float,
        z: Float,
        yawRad: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        tr: Float = 1f,
        tg: Float = 1f,
        tb: Float = 1f,
        shadowOpacity: Float = 0f,
        textureId: Int = 0
    ) {
        val isShadow = shadowOpacity > 0f
        if (isShadow != shadowPassActive) {
            GLES30.glUniform1i(uShadowModeLoc, if (isShadow) 1 else 0)
            shadowPassActive = isShadow
        }
        if (isShadow) GLES30.glUniform1f(uShadowOpacityLoc, shadowOpacity.coerceIn(0f, 0.24f))
        val useTexture = textureId > 0 && mesh.strideFloats >= 12 && !isShadow
        if (useTexture != texturePassActive) {
            GLES30.glUniform1i(uUseTextureLoc, if (useTexture) 1 else 0)
            texturePassActive = useTexture
        }
        if (useTexture) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, (yawRad * 57.29578f), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uTintLoc, tr, tg, tb)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mesh.vboId)
        val stride = mesh.strideFloats * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 9 * 4)
        if (mesh.strideFloats >= 12) {
            GLES30.glEnableVertexAttribArray(4)
            GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, stride, 10 * 4)
            uvAttributeEnabled = true
        } else if (uvAttributeEnabled) {
            GLES30.glDisableVertexAttribArray(4)
            uvAttributeEnabled = false
        }

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mesh.vertexCount)
        currentDrawCalls++
        currentTriangles += mesh.vertexCount / 3
    }

    private fun uploadMesh(data: MeshData): GpuMesh {
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        val byteSize = data.vertices.size * 4
        val buffer: FloatBuffer = data.toFloatBuffer()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, byteSize, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        totalGpuBufferBytes += byteSize
        return GpuMesh(ids[0], data.vertexCount, byteSize, strideFloats = 10)
    }

    private fun loadPackedMesh(assetPath: String): GpuMesh? {
        val assets = assetManager ?: return null
        return try {
            val bytes = assets.open(assetPath).use { it.readBytes() }
            require(bytes.size >= 12) { "Packed mesh header is truncated: $assetPath" }
            val source = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(source.get().toInt() == 'T'.code && source.get().toInt() == 'M'.code &&
                source.get().toInt() == 'S'.code && source.get().toInt() == 'H'.code) {
                "Packed mesh magic mismatch: $assetPath"
            }
            val version = source.int
            val vertexCount = source.int
            require(version == 1 && vertexCount > 0 && vertexCount % 3 == 0 &&
                bytes.size == 12 + vertexCount * 12 * 4) { "Invalid packed mesh: $assetPath" }
            val floatBuffer = ByteBuffer.allocateDirect(vertexCount * 12 * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (i in 0 until vertexCount * 12) floatBuffer.put(source.float)
            floatBuffer.position(0)
            val ids = IntArray(1)
            GLES30.glGenBuffers(1, ids, 0)
            val byteSize = vertexCount * 12 * 4
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, byteSize, floatBuffer, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
            totalGpuBufferBytes += byteSize
            GpuMesh(ids[0], vertexCount, byteSize, strideFloats = 12)
        } catch (e: Exception) {
            LocalDiagnosticLogger.logError("TitanGL", "Could not load scenery mesh $assetPath: ${e.message}")
            null
        }
    }

    private fun loadBaseColorTexture(assetPath: String): Int {
        val assets = assetManager ?: return 0
        return try {
            val bitmap = assets.open(assetPath).use { BitmapFactory.decodeStream(it) } ?: return 0
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            totalTextureBytes += bitmap.width * bitmap.height * 4 * 4 / 3
            bitmap.recycle()
            ids[0]
        } catch (e: Exception) {
            LocalDiagnosticLogger.logError("TitanGL", "Could not load scenery texture $assetPath: ${e.message}")
            0
        }
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES30.glDeleteShader(vs)
            if (fs != 0) GLES30.glDeleteShader(fs)
            return 0
        }
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, statusBuf, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (statusBuf[0] == 0) {
            val info = GLES30.glGetProgramInfoLog(prog)
            lastGlError = "PROGRAM_LINK_FAIL: $info"
            LocalDiagnosticLogger.logError("TitanGL", lastGlError)
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, statusBuf, 0)
        if (statusBuf[0] == 0) {
            val info = GLES30.glGetShaderInfoLog(shader)
            val kind = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
            lastGlError = "${kind}_COMPILE_FAIL: $info"
            LocalDiagnosticLogger.logError("TitanGL", lastGlError)
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;
            layout(location = 3) in float aEmissive;
            layout(location = 4) in vec2 aUv;

            uniform mat4 uMVP;
            uniform mat4 uModel;

            out vec3 vNormal;
            out vec3 vColor;
            out float vEmissive;
            out vec3 vWorldPos;
            out vec2 vUv;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModel) * aNormal;
                vColor = aColor;
                vEmissive = aEmissive;
                vUv = aUv;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;

            in vec3 vNormal;
            in vec3 vColor;
            in float vEmissive;
            in vec3 vWorldPos;
            in vec2 vUv;

            uniform vec3 uLightDir;
            uniform vec3 uTint;
            uniform int uShadowMode;
            uniform float uShadowOpacity;
            uniform int uUseTexture;
            uniform sampler2D uBaseColorTexture;

            out vec4 fragColor;

            void main() {
                if (uShadowMode == 1) {
                    fragColor = vec4(vec3(0.015, 0.022, 0.030), clamp(vEmissive * uShadowOpacity, 0.0, 0.24));
                    return;
                }
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                float diff = max(dot(n, l), 0.0);
                float rim = pow(1.0 - max(n.y, 0.0), 2.0) * 0.25;
                vec3 baseColor = vColor;
                if (uUseTexture == 1) baseColor *= texture(uBaseColorTexture, vUv).rgb;
                vec3 lit = baseColor * uTint * (0.34 + 0.72 * diff + rim);
                vec3 finalCol = mix(lit, baseColor * uTint * 1.35, clamp(vEmissive, 0.0, 1.0));
                float dist = length(vWorldPos.xz);
                float fog = clamp((dist - 42.0) / 55.0, 0.0, 0.72);
                vec3 fogColor = vec3(0.043, 0.059, 0.078);
                fragColor = vec4(mix(finalCol, fogColor, fog), 1.0);
            }
        """
    }
}

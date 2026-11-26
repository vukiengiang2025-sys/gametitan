package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Debug
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceView
import com.example.domain.model.MechPartType
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class FilamentPrototypeStats(
    val initialized: Boolean = false,
    val loadedAssetPath: String = "",
    val entityCount: Int = 0,
    val resourceCount: Int = 0,
    val animations: List<String> = emptyList(),
    val activeAnimationName: String = "",
    val boundsText: String = "-",
    val fps: Int = 0,
    val glbLoadTimeMs: Long = 0L,
    val avgFrameTimeMs: Float = 0f,
    val maxFrameTimeMs: Float = 0f,
    val javaHeapUsedMb: Int = 0,
    val nativeHeapAllocatedMb: Int = 0,
    val errorMessage: String? = null
)

@SuppressLint("ViewConstructor")
class FilamentPrototypeView(
    context: Context,
    private val onStatsChanged: (FilamentPrototypeStats) -> Unit = {}
) : SurfaceView(context), GameRenderer {

    override val backend: RendererBackend = RendererBackend.FILAMENT_PBR

    private val lifecycleLock = Any()

    private var engine: Engine
    private var renderer: Renderer
    private var scene: Scene
    private var view: View
    private var camera: Camera
    private var cameraEntity: Int = 0
    private var sunEntity: Int = 0
    private var rimLightEntity: Int = 0
    private var skybox: Skybox
    private var indirectLight: IndirectLight

    private var materialProvider: MaterialProvider
    private var assetLoader: AssetLoader
    private var resourceLoader: ResourceLoader
    private var currentAsset: FilamentAsset? = null

    private var swapChain: SwapChain? = null
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val choreographer = Choreographer.getInstance()

    @Volatile
    private var isActive = false
    @Volatile
    private var isDestroyed = false
    private var autoRotate = true
    private var animationPlaying = true
    private var activeAnimIndex = 0
    private var animElapsedSec = 0f
    private var lastFrameTickNs = 0L

    private var orbitYawRad = 0.55f
    private var orbitPitchRad = 0.22f
    private var orbitDistance = 4.0f
    private var targetX = 0f
    private var targetY = 1.5f
    private var targetZ = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var lastLoadedPath = ""
    private var pendingDamageStates: Map<MechPartType, PartDamageVisual> =
        MechPartType.entries.associateWith { PartDamageVisual.HEALTHY }

    private var currentStats = FilamentPrototypeStats()
    private var lastFpsNs = System.nanoTime()
    private var frameCount = 0
    private var frameCpuTimeAccNs = 0L
    private var frameCpuMaxNs = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            synchronized(lifecycleLock) {
                if (!isActive || isDestroyed) return
                choreographer.postFrameCallback(this)

                val frameWorkStartNs = System.nanoTime()
                val dtSec = if (lastFrameTickNs == 0L) 0.016f
                else ((frameTimeNanos - lastFrameTickNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                lastFrameTickNs = frameTimeNanos

                if (autoRotate) {
                    orbitYawRad = (orbitYawRad + 0.007f) % (Math.PI.toFloat() * 2f)
                }

                currentAsset?.instance?.animator?.let { animator ->
                    val count = animator.animationCount
                    if (count > 0) {
                        val idx = activeAnimIndex.coerceIn(0, count - 1)
                        val animName = animator.getAnimationName(idx)
                        val dur = animator.getAnimationDuration(idx).coerceAtLeast(0.1f)
                        if (animationPlaying) {
                            val loop = !animName.equals("Destroyed", ignoreCase = true)
                            animElapsedSec = if (loop) {
                                (animElapsedSec + dtSec) % dur
                            } else {
                                (animElapsedSec + dtSec).coerceAtMost(dur)
                            }
                        }
                        animator.applyAnimation(idx, animElapsedSec)
                        animator.updateBoneMatrices()
                    }
                }

                updateCameraTransform()

                val sc = swapChain ?: return
                if (uiHelper.isReadyToRender && renderer.beginFrame(sc, frameTimeNanos)) {
                    renderer.render(view)
                    renderer.endFrame()

                    val workNs = (System.nanoTime() - frameWorkStartNs).coerceAtLeast(0L)
                    frameCpuTimeAccNs += workNs
                    if (workNs > frameCpuMaxNs) frameCpuMaxNs = workNs
                    frameCount++

                    val elapsedNs = frameTimeNanos - lastFpsNs
                    if (elapsedNs >= 500_000_000L) {
                        val measuredFps = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceAtLeast(1)
                        val avgMs = (frameCpuTimeAccNs / frameCount.coerceAtLeast(1)) / 1_000_000f
                        val maxMs = frameCpuMaxNs / 1_000_000f
                        val rt = Runtime.getRuntime()
                        val javaMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt()
                        val nativeMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()
                        currentStats = currentStats.copy(
                            fps = measuredFps,
                            avgFrameTimeMs = avgMs,
                            maxFrameTimeMs = maxMs,
                            javaHeapUsedMb = javaMb,
                            nativeHeapAllocatedMb = nativeMb
                        )
                        onStatsChanged(currentStats)
                        frameCount = 0
                        frameCpuTimeAccNs = 0L
                        frameCpuMaxNs = 0L
                        lastFpsNs = frameTimeNanos
                    }
                }
            }
        }
    }

    init {
        Utils.init()
        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        view.setVisibleLayers(0xFF, 0x01)
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        view.camera = camera
        view.scene = scene

        skybox = Skybox.Builder()
            .color(0.043f, 0.059f, 0.078f, 1.0f)
            .build(engine)
        scene.skybox = skybox

        indirectLight = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.88f, 0.94f, 1.0f))
            .intensity(36_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        // Key tactical sun light + cool cyan rim light for hard-surface armor edges
        sunEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.95f, 0.88f)
            .intensity(105_000f)
            .direction(-0.45f, -0.78f, -0.42f)
            .castShadows(true)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        rimLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.35f, 0.82f, 1.0f)
            .intensity(42_000f)
            .direction(0.60f, 0.25f, 0.75f)
            .castShadows(false)
            .build(engine, rimLightEntity)
        scene.addEntity(rimLightEntity)

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine)

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                synchronized(lifecycleLock) {
                    if (isDestroyed) return
                    swapChain?.let { engine.destroySwapChain(it) }
                    swapChain = engine.createSwapChain(surface)
                }
            }

            override fun onDetachedFromSurface() {
                synchronized(lifecycleLock) {
                    if (isDestroyed) return
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        swapChain = null
                    }
                    engine.flushAndWait()
                }
            }

            override fun onResized(width: Int, height: Int) {
                synchronized(lifecycleLock) {
                    if (isDestroyed) return
                    view.viewport = Viewport(0, 0, width, height)
                    val aspect = width.toDouble() / height.coerceAtLeast(1).toDouble()
                    camera.setProjection(45.0, aspect, 0.02, 120.0, Camera.Fov.VERTICAL)
                }
            }
        }
        uiHelper.attachTo(this)

        currentStats = currentStats.copy(initialized = true)
        onStatsChanged(currentStats)
    }

    fun setAutoRotate(enabled: Boolean) {
        autoRotate = enabled
    }

    fun setAnimationPlaying(playing: Boolean) {
        animationPlaying = playing
    }

    fun getActiveAnimationIndex(): Int = activeAnimIndex

    fun selectAnimation(index: Int) {
        synchronized(lifecycleLock) {
            if (isDestroyed) return
            val animator = currentAsset?.instance?.animator ?: return
            val count = animator.animationCount
            if (count <= 0) return
            activeAnimIndex = index.coerceIn(0, count - 1)
            animElapsedSec = 0f
            animator.applyAnimation(activeAnimIndex, 0f)
            animator.updateBoneMatrices()
            val name = animator.getAnimationName(activeAnimIndex).orEmpty()
            currentStats = currentStats.copy(activeAnimationName = name)
            onStatsChanged(currentStats)
        }
    }

    fun applyNinePartDamage(partStates: Map<MechPartType, PartDamageVisual>) {
        synchronized(lifecycleLock) {
            if (isDestroyed) return
            if (pendingDamageStates == partStates && currentAsset == null) return
            pendingDamageStates = partStates
            val asset = currentAsset ?: return
            val rm = engine.renderableManager

            partStates.forEach { (partType, state) ->
                val rule = VanguardNinePartNodeMapping.rules[partType] ?: return@forEach
                rule.gltfNodes.forEach { nodeName ->
                    val entity = asset.getFirstEntityByName(nodeName)
                    if (entity == 0) return@forEach
                    val ri = rm.getInstance(entity)
                    if (ri == 0) return@forEach

                    // Detach / hide destroyed weapons or backpack equipment via layer mask bit 0x01
                    val hidePart = state == PartDamageVisual.DESTROYED && rule.detachableAtZero
                    rm.setLayerMask(ri, 0xFF, if (hidePart) 0x00 else 0x01)

                    val primCount = rm.getPrimitiveCount(ri)
                    for (p in 0 until primCount) {
                        val mi = rm.getMaterialInstanceAt(ri, p)
                        applyMaterialDamageLook(mi, partType, nodeName, p, state)
                    }
                }
            }
        }
    }

    private fun applyMaterialDamageLook(
        mi: MaterialInstance,
        partType: MechPartType,
        nodeName: String,
        primitiveIndex: Int,
        state: PartDamageVisual
    ) {
        val mat = mi.material
        val baseColor = when (state) {
            PartDamageVisual.HEALTHY -> defaultBaseColorFor(partType, nodeName, primitiveIndex)
            PartDamageVisual.DAMAGED -> floatArrayOf(0.55f, 0.30f, 0.16f, 1.0f)
            PartDamageVisual.DESTROYED -> floatArrayOf(0.12f, 0.12f, 0.14f, 1.0f)
        }
        val emissive = when (state) {
            PartDamageVisual.HEALTHY -> defaultEmissiveFor(partType, primitiveIndex)
            PartDamageVisual.DAMAGED -> when {
                partType == MechPartType.ENERGY_CORE && primitiveIndex == 1 -> floatArrayOf(0.95f, 0.45f, 0.05f)
                partType == MechPartType.HEAD && primitiveIndex == 1 -> floatArrayOf(0.90f, 0.25f, 0.10f)
                else -> floatArrayOf(0.14f, 0.04f, 0.01f)
            }
            PartDamageVisual.DESTROYED -> floatArrayOf(0.0f, 0.0f, 0.0f)
        }

        setColorParamIfPresent(mat, mi, "baseColorFactor", baseColor)
        setColorParamIfPresent(mat, mi, "emissiveFactor", emissive)
    }

    private fun setColorParamIfPresent(
        mat: Material,
        mi: MaterialInstance,
        paramName: String,
        rgbaOrRgb: FloatArray
    ) {
        if (!mat.hasParameter(paramName)) return
        val param = mat.parameters.firstOrNull { it.name == paramName } ?: return
        when (param.type) {
            Material.Parameter.Type.FLOAT4 -> {
                val a = if (rgbaOrRgb.size >= 4) rgbaOrRgb[3] else 1.0f
                mi.setParameter(paramName, rgbaOrRgb[0], rgbaOrRgb[1], rgbaOrRgb[2], a)
            }
            Material.Parameter.Type.FLOAT3 -> {
                mi.setParameter(paramName, rgbaOrRgb[0], rgbaOrRgb[1], rgbaOrRgb[2])
            }
            else -> Unit
        }
    }

    private fun defaultBaseColorFor(
        partType: MechPartType,
        nodeName: String,
        primitiveIndex: Int
    ): FloatArray = when (partType) {
        MechPartType.TORSO -> if (primitiveIndex == 0) floatArrayOf(0.34f, 0.42f, 0.50f, 1.0f) else floatArrayOf(0.55f, 0.60f, 0.66f, 1.0f)
        MechPartType.HEAD -> if (primitiveIndex == 0) floatArrayOf(0.40f, 0.48f, 0.56f, 1.0f) else floatArrayOf(0.05f, 0.95f, 0.88f, 1.0f)
        MechPartType.ENERGY_CORE -> if (primitiveIndex == 0) floatArrayOf(0.24f, 0.28f, 0.32f, 1.0f) else floatArrayOf(0.0f, 0.92f, 1.0f, 1.0f)
        MechPartType.BACK_EQUIPMENT -> if (primitiveIndex == 0) floatArrayOf(0.36f, 0.41f, 0.46f, 1.0f) else floatArrayOf(0.88f, 0.90f, 0.92f, 1.0f)
        MechPartType.LEFT_ARM, MechPartType.RIGHT_ARM -> floatArrayOf(0.38f, 0.46f, 0.54f, 1.0f)
        MechPartType.WEAPONS -> if (nodeName == "VANGUARD_SHOULDER_POD") floatArrayOf(0.76f, 0.40f, 0.16f, 1.0f) else floatArrayOf(0.82f, 0.44f, 0.18f, 1.0f)
        MechPartType.LEFT_LEG, MechPartType.RIGHT_LEG -> floatArrayOf(0.30f, 0.36f, 0.42f, 1.0f)
    }

    private fun defaultEmissiveFor(partType: MechPartType, primitiveIndex: Int): FloatArray = when {
        partType == MechPartType.ENERGY_CORE && primitiveIndex == 1 -> floatArrayOf(0.0f, 1.9f, 2.5f)
        partType == MechPartType.HEAD && primitiveIndex == 1 -> floatArrayOf(0.0f, 1.6f, 1.4f)
        else -> floatArrayOf(0.0f, 0.0f, 0.0f)
    }

    fun loadGlbAsset(assetPath: String) {
        synchronized(lifecycleLock) {
            if (isDestroyed) return
            if (assetPath == lastLoadedPath && currentAsset != null) return
            lastLoadedPath = assetPath

            val loadStartNs = System.nanoTime()
            try {
                currentAsset?.let { old ->
                    scene.removeEntities(old.entities)
                    assetLoader.destroyAsset(old)
                    currentAsset = null
                }

                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                val buffer = ByteBuffer.allocateDirect(bytes.size)
                buffer.put(bytes)
                buffer.flip()

                val asset = assetLoader.createAsset(buffer)
                    ?: throw IllegalStateException("gltfio failed to parse $assetPath")
                resourceLoader.loadResources(asset)
                asset.releaseSourceData()
                scene.addEntities(asset.entities)
                currentAsset = asset

                val animator = asset.instance?.animator
                val animNames = if (animator != null && animator.animationCount > 0) {
                    (0 until animator.animationCount).map { animator.getAnimationName(it) }
                } else {
                    emptyList()
                }
                activeAnimIndex = 0
                animElapsedSec = 0f
                if (animator != null && animNames.isNotEmpty()) {
                    animator.applyAnimation(0, 0f)
                    animator.updateBoneMatrices()
                }

                val bbox = asset.boundingBox
                val center = bbox.center
                val half = bbox.halfExtent
                targetX = center[0]
                targetY = center[1]
                targetZ = center[2]
                val maxExtent = max(half[0], max(half[1], half[2])).coerceAtLeast(0.15f)
                orbitDistance = maxExtent * 2.75f

                if (assetPath.contains("vanguard")) {
                    applyNinePartDamage(pendingDamageStates)
                }

                val loadMs = ((System.nanoTime() - loadStartNs) / 1_000_000L).coerceAtLeast(1L)
                val rt = Runtime.getRuntime()
                val javaMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt()
                val nativeMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()

                currentStats = currentStats.copy(
                    initialized = true,
                    loadedAssetPath = assetPath,
                    entityCount = asset.entities.size,
                    resourceCount = asset.resourceUris.size,
                    animations = animNames,
                    activeAnimationName = animNames.firstOrNull().orEmpty(),
                    boundsText = String.format(
                        java.util.Locale.US,
                        "%.2f x %.2f x %.2f m",
                        half[0] * 2f,
                        half[1] * 2f,
                        half[2] * 2f
                    ),
                    glbLoadTimeMs = loadMs,
                    javaHeapUsedMb = javaMb,
                    nativeHeapAllocatedMb = nativeMb,
                    errorMessage = null
                )
                onStatsChanged(currentStats)
                LocalDiagnosticLogger.logInfo(
                    "FilamentLab",
                    "Loaded GLB $assetPath in ${loadMs}ms entities=${asset.entities.size} anims=${animNames.size} extent=${currentStats.boundsText} javaMb=$javaMb nativeMb=$nativeMb"
                )
            } catch (t: Throwable) {
                val msg = t.message ?: t.javaClass.simpleName
                currentStats = currentStats.copy(errorMessage = msg)
                onStatsChanged(currentStats)
                LocalDiagnosticLogger.logError("FilamentLab", "Failed to load GLB $assetPath: $msg")
            }
        }
    }

    private fun updateCameraTransform() {
        val cosP = cos(orbitPitchRad.toDouble())
        val sinP = sin(orbitPitchRad.toDouble())
        val cosY = cos(orbitYawRad.toDouble())
        val sinY = sin(orbitYawRad.toDouble())

        val eyeX = targetX + orbitDistance * cosP * sinY
        val eyeY = targetY + orbitDistance * sinP
        val eyeZ = targetZ + orbitDistance * cosP * cosY

        camera.lookAt(
            eyeX, eyeY, eyeZ,
            targetX.toDouble(), targetY.toDouble(), targetZ.toDouble(),
            0.0, 1.0, 0.0
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                autoRotate = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y
                orbitYawRad -= dx * 0.008f
                orbitPitchRad = (orbitPitchRad + dy * 0.006f).coerceIn(-0.9f, 1.25f)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        pauseRendering()
        super.onDetachedFromWindow()
    }

    fun resumeRendering() {
        synchronized(lifecycleLock) {
            if (isDestroyed || isActive) return
            isActive = true
            lastFrameTickNs = 0L
            lastFpsNs = System.nanoTime()
            frameCount = 0
            frameCpuTimeAccNs = 0L
            frameCpuMaxNs = 0L
            choreographer.postFrameCallback(frameCallback)
        }
    }

    fun pauseRendering() {
        isActive = false
        choreographer.removeFrameCallback(frameCallback)
    }

    fun destroyEngine() {
        synchronized(lifecycleLock) {
            if (isDestroyed) return
            isDestroyed = true
            pauseRendering()
        }

        uiHelper.detach()

        synchronized(lifecycleLock) {
            try {
                engine.flushAndWait()
            } catch (_: Throwable) {
            }

            currentAsset?.let {
                scene.removeEntities(it.entities)
                assetLoader.destroyAsset(it)
                currentAsset = null
            }
            resourceLoader.destroy()
            assetLoader.destroy()
            materialProvider.destroyMaterials()
            materialProvider.destroy()

            scene.removeEntity(sunEntity)
            engine.destroyEntity(sunEntity)
            EntityManager.get().destroy(sunEntity)

            scene.removeEntity(rimLightEntity)
            engine.destroyEntity(rimLightEntity)
            EntityManager.get().destroy(rimLightEntity)

            engine.destroyIndirectLight(indirectLight)
            engine.destroySkybox(skybox)
            engine.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            engine.destroyRenderer(renderer)
            engine.destroyView(view)
            engine.destroyScene(scene)
            swapChain?.let {
                engine.destroySwapChain(it)
                swapChain = null
            }
            engine.destroy()
        }
    }

    override fun isRendererReady(): Boolean = !isDestroyed && currentStats.initialized && currentStats.errorMessage == null

    override fun getTelemetrySnapshot(): GraphicsDiagnosticsSnapshot = GraphicsDiagnosticsSnapshot(
        fps = currentStats.fps,
        activePresetName = "FILAMENT_PBR",
        glRenderer = "Google Filament 1.75.1 (gltfio)",
        shaderHealthy = currentStats.errorMessage == null
    )
}

package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceView
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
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
    val boundsText: String = "-",
    val fps: Int = 0,
    val errorMessage: String? = null
)

@SuppressLint("ViewConstructor")
class FilamentPrototypeView(
    context: Context,
    private val onStatsChanged: (FilamentPrototypeStats) -> Unit = {}
) : SurfaceView(context), GameRenderer {

    override val backend: RendererBackend = RendererBackend.FILAMENT_PBR

    private var engine: Engine
    private var renderer: Renderer
    private var scene: Scene
    private var view: View
    private var camera: Camera
    private var cameraEntity: Int = 0
    private var sunEntity: Int = 0
    private var skybox: Skybox
    private var indirectLight: IndirectLight

    private var materialProvider: MaterialProvider
    private var assetLoader: AssetLoader
    private var resourceLoader: ResourceLoader
    private var currentAsset: FilamentAsset? = null

    private var swapChain: SwapChain? = null
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val choreographer = Choreographer.getInstance()

    private var isActive = false
    private var isDestroyed = false
    private var autoRotate = true
    private var orbitYawRad = 0.65f
    private var orbitPitchRad = 0.35f
    private var orbitDistance = 1.6f
    private var targetX = 0f
    private var targetY = 0.3f
    private var targetZ = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var lastLoadedPath = ""
    private var currentStats = FilamentPrototypeStats()
    private var lastFpsNs = System.nanoTime()
    private var frameCount = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isActive || isDestroyed) return
            choreographer.postFrameCallback(this)

            if (autoRotate) {
                orbitYawRad = (orbitYawRad + 0.008f) % (Math.PI.toFloat() * 2f)
            }
            updateCameraTransform()

            val sc = swapChain ?: return
            if (uiHelper.isReadyToRender && renderer.beginFrame(sc, frameTimeNanos)) {
                renderer.render(view)
                renderer.endFrame()

                frameCount++
                val elapsedNs = frameTimeNanos - lastFpsNs
                if (elapsedNs >= 500_000_000L) {
                    val measuredFps = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceAtLeast(1)
                    currentStats = currentStats.copy(fps = measuredFps)
                    onStatsChanged(currentStats)
                    frameCount = 0
                    lastFpsNs = frameTimeNanos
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
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        view.camera = camera
        view.scene = scene

        skybox = Skybox.Builder()
            .color(0.043f, 0.059f, 0.078f, 1.0f)
            .build(engine)
        scene.skybox = skybox

        // 1-band diffuse irradiance fallback IBL (runtime HDR -> KTX offline baking happens in external cmgen)
        indirectLight = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.85f, 0.90f, 0.98f))
            .intensity(32_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        sunEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.95f, 0.88f)
            .intensity(95_000f)
            .direction(-0.45f, -0.82f, -0.35f)
            .castShadows(true)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine)

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
                engine.flushAndWait()
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.coerceAtLeast(1).toDouble()
                camera.setProjection(45.0, aspect, 0.02, 120.0, Camera.Fov.VERTICAL)
            }
        }
        uiHelper.attachTo(this)

        currentStats = currentStats.copy(initialized = true)
        onStatsChanged(currentStats)
    }

    fun setAutoRotate(enabled: Boolean) {
        autoRotate = enabled
    }

    fun loadGlbAsset(assetPath: String) {
        if (isDestroyed) return
        if (assetPath == lastLoadedPath && currentAsset != null) return
        lastLoadedPath = assetPath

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

            val bbox = asset.boundingBox
            val center = bbox.center
            val half = bbox.halfExtent
            targetX = center[0]
            targetY = center[1]
            targetZ = center[2]
            val maxExtent = max(half[0], max(half[1], half[2])).coerceAtLeast(0.15f)
            orbitDistance = maxExtent * 3.1f

            currentStats = currentStats.copy(
                initialized = true,
                loadedAssetPath = assetPath,
                entityCount = asset.entities.size,
                resourceCount = asset.resourceUris.size,
                boundsText = String.format(
                    java.util.Locale.US,
                    "%.2f x %.2f x %.2f m",
                    half[0] * 2f,
                    half[1] * 2f,
                    half[2] * 2f
                ),
                errorMessage = null
            )
            onStatsChanged(currentStats)
            LocalDiagnosticLogger.logInfo(
                "FilamentLab",
                "Loaded GLB $assetPath entities=${asset.entities.size} extent=${currentStats.boundsText}"
            )
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            currentStats = currentStats.copy(errorMessage = msg)
            onStatsChanged(currentStats)
            LocalDiagnosticLogger.logError("FilamentLab", "Failed to load GLB $assetPath: $msg")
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

    fun resumeRendering() {
        if (isDestroyed || isActive) return
        isActive = true
        lastFpsNs = System.nanoTime()
        frameCount = 0
        choreographer.postFrameCallback(frameCallback)
    }

    fun pauseRendering() {
        if (!isActive) return
        isActive = false
        choreographer.removeFrameCallback(frameCallback)
    }

    fun destroyEngine() {
        if (isDestroyed) return
        pauseRendering()
        isDestroyed = true

        uiHelper.detach()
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

    override fun isRendererReady(): Boolean = !isDestroyed && currentStats.initialized && currentStats.errorMessage == null

    override fun getTelemetrySnapshot(): GraphicsDiagnosticsSnapshot = GraphicsDiagnosticsSnapshot(
        fps = currentStats.fps,
        activePresetName = "FILAMENT_PBR",
        glRenderer = "Google Filament 1.75.1 (gltfio)",
        shaderHealthy = currentStats.errorMessage == null
    )
}

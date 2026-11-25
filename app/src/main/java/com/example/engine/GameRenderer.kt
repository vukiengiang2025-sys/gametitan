package com.example.engine

/**
 * Supported 3D rendering backends in TITAN: LAST PILOT.
 * Allows GameSimulation & domain systems to remain completely independent
 * of raw OpenGL ES 3.0 vs Google Filament PBR rendering pipelines.
 */
enum class RendererBackend(val displayName: String) {
    OPENGL_ES_30("OpenGL ES 3.0 (Gameplay)"),
    FILAMENT_PBR("Google Filament PBR (glTF/GLB Prototype)")
}

/**
 * Engine-agnostic renderer status & diagnostic contract.
 */
interface GameRenderer {
    val backend: RendererBackend
    fun isRendererReady(): Boolean
    fun getTelemetrySnapshot(): GraphicsDiagnosticsSnapshot
}

/**
 * Bundled CC0 1.0 GLB models compiled into APK assets/models/ for Filament PBR inspection.
 */
data class BundledGlbAssetInfo(
    val id: String,
    val title: String,
    val assetPath: String,
    val author: String,
    val license: String,
    val triangles: Int,
    val dimensionsText: String
)

object BundledCc0ModelCatalog {
    val models: List<BundledGlbAssetInfo> = listOf(
        BundledGlbAssetInfo(
            id = "ammo_box_1k",
            title = "Military Ammo Box",
            assetPath = "models/ammo_box_1k.glb",
            author = "DanKit (Poly Haven)",
            license = "CC0 1.0 Universal",
            triangles = 4382,
            dimensionsText = "0.09 x 0.18 x 0.26 m"
        ),
        BundledGlbAssetInfo(
            id = "Barrel_01_1k",
            title = "Industrial Hazard Barrel 01",
            assetPath = "models/Barrel_01_1k.glb",
            author = "Jorge Camacho (Poly Haven)",
            license = "CC0 1.0 Universal",
            triangles = 2682,
            dimensionsText = "0.56 x 0.88 x 0.56 m"
        ),
        BundledGlbAssetInfo(
            id = "utility_box_01_1k",
            title = "Industrial Utility Junction Box",
            assetPath = "models/utility_box_01_1k.glb",
            author = "James Ray Cock (Poly Haven)",
            license = "CC0 1.0 Universal",
            triangles = 4404,
            dimensionsText = "0.52 x 1.12 x 0.43 m"
        ),
        BundledGlbAssetInfo(
            id = "portable_generator_1k",
            title = "Field Portable Power Generator",
            assetPath = "models/portable_generator_1k.glb",
            author = "James Ray Cock (Poly Haven)",
            license = "CC0 1.0 Universal",
            triangles = 26419,
            dimensionsText = "0.82 x 0.59 x 0.56 m"
        )
    )
}

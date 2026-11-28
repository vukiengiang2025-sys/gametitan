package com.example.engine

import com.example.domain.model.MechPartType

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

enum class PartDamageVisual(val labelVi: String) {
    HEALTHY("Ổn định"),
    DAMAGED("Hư hại"),
    DESTROYED("Phá hủy")
}

data class VanguardPartNodeRule(
    val partType: MechPartType,
    val gltfNodes: List<String>,
    val detachableAtZero: Boolean,
    val extinguishEmissiveAtZero: Boolean,
    val fxSocketName: String
)

object VanguardNinePartNodeMapping {
    val rules: Map<MechPartType, VanguardPartNodeRule> = mapOf(
        MechPartType.HEAD to VanguardPartNodeRule(
            partType = MechPartType.HEAD,
            gltfNodes = listOf("VANGUARD_HEAD"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = true,
            fxSocketName = "VANGUARD_HEAD"
        ),
        MechPartType.TORSO to VanguardPartNodeRule(
            partType = MechPartType.TORSO,
            gltfNodes = listOf("VANGUARD_TORSO"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = false,
            fxSocketName = "VANGUARD_TORSO"
        ),
        MechPartType.LEFT_ARM to VanguardPartNodeRule(
            partType = MechPartType.LEFT_ARM,
            gltfNodes = listOf("VANGUARD_LEFT_ARM"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = false,
            fxSocketName = "SOCKET_WEAPON_L"
        ),
        MechPartType.RIGHT_ARM to VanguardPartNodeRule(
            partType = MechPartType.RIGHT_ARM,
            gltfNodes = listOf("VANGUARD_RIGHT_ARM"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = false,
            fxSocketName = "SOCKET_WEAPON_R"
        ),
        MechPartType.LEFT_LEG to VanguardPartNodeRule(
            partType = MechPartType.LEFT_LEG,
            gltfNodes = listOf("VANGUARD_LEFT_LEG", "VANGUARD_LEFT_SHIN", "VANGUARD_LEFT_FOOT"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = false,
            fxSocketName = "VANGUARD_LEFT_SHIN"
        ),
        MechPartType.RIGHT_LEG to VanguardPartNodeRule(
            partType = MechPartType.RIGHT_LEG,
            gltfNodes = listOf("VANGUARD_RIGHT_LEG", "VANGUARD_RIGHT_SHIN", "VANGUARD_RIGHT_FOOT"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = false,
            fxSocketName = "VANGUARD_RIGHT_SHIN"
        ),
        MechPartType.BACK_EQUIPMENT to VanguardPartNodeRule(
            partType = MechPartType.BACK_EQUIPMENT,
            gltfNodes = listOf("VANGUARD_BACK_EQUIPMENT"),
            detachableAtZero = true,
            extinguishEmissiveAtZero = true,
            fxSocketName = "FX_THRUSTER_L"
        ),
        MechPartType.WEAPONS to VanguardPartNodeRule(
            partType = MechPartType.WEAPONS,
            gltfNodes = listOf("VANGUARD_WEAPONS", "VANGUARD_SHOULDER_POD"),
            detachableAtZero = true,
            extinguishEmissiveAtZero = false,
            fxSocketName = "FX_MUZZLE_R"
        ),
        MechPartType.ENERGY_CORE to VanguardPartNodeRule(
            partType = MechPartType.ENERGY_CORE,
            gltfNodes = listOf("VANGUARD_ENERGY_CORE"),
            detachableAtZero = false,
            extinguishEmissiveAtZero = true,
            fxSocketName = "FX_CORE"
        )
    )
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
    val dimensionsText: String,
    val supportsNinePartDamage: Boolean = false,
    val debugOnly: Boolean = false
)

object BundledCc0ModelCatalog {
    val models: List<BundledGlbAssetInfo> = listOf(
        BundledGlbAssetInfo(
            id = "vanguard_modular_1k",
            title = "VANGUARD MK-IV (Modular Mech)",
            assetPath = "models/vanguard_modular_1k.glb",
            author = "TITAN Modular Factory + Poly Haven / ambientCG",
            license = "CC0 1.0 Universal",
            triangles = 6384,
            dimensionsText = "4.31 x 5.95 x 3.73 m",
            supportsNinePartDamage = true,
            debugOnly = true
        ),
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
            dimensionsText = "0.82 x 0.59 x 0.56 m",
            debugOnly = true
        )
    )
}

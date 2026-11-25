# TITAN: LAST PILOT — ASSET MIGRATION & RENDERING PIPELINE PLAN

**Date:** 2026-11-25  
**Target Platform:** Android (`minSdk = 24`, `targetSdk = 36`, OpenGL ES 3.0 / Vulkan-capable devices via Google Filament)  
**Compliance Baseline:** 100% CC0 1.0 (Public Domain Dedication) for imported 3D/texture/HDRI assets + Apache 2.0 for Google Filament SDK.

---

## 1. CURRENT PROJECT AUDIT

### 1.1 Existing Rendering Architecture
- **`TitanGLRenderer` (`app/src/main/java/com/example/engine/TitanGLRenderer.kt`)**:
  - Uses raw `GLES30` (`GLSurfaceView.Renderer`) with a single Blinn-Phong / hemisphere vertex-color shader (`VERTEX_SHADER` / `FRAGMENT_SHADER`).
  - Geometry is 100% generated at runtime via `ProceduralMeshBuilder` (primitive boxes/panels for Mechs, Scout/Hunter/Assault/Boss enemies, terrain grid, buildings, pickups).
  - Strengths preserved: zero per-frame allocations, EGL context recovery, 9-part Titan damage visualization (`MechPartHealth`), camera wall-collision ray (`resolveCameraObstacleT`), auto quality fallback, `LocalDiagnosticLogger`, FPS/draw-call/VRAM telemetry.
  - Gaps for AAA realism: no glTF 2.0 / `.glb` mesh loader, no PBR metallic-roughness/normal-map/AO shading, no IBL environment reflections, no skeletal skinning animation playback.
- **`GameSimulation` (`app/src/main/java/com/example/engine/GameSimulation.kt`)**:
  - Cleanly decoupled headless 3D physics, Human Mode, Titan Mode, 9-part damage, state-driven Enemy AI (`PATROL`, `INVESTIGATE`, `PURSUE`, `ATTACK`, `RETREAT`, `DESTROYED`), Boss XENON multi-phase logic, and projectile/combat systems.
- **Persistence & UI**:
  - Room Database v2 (`TitanDatabase`), Jetpack Compose screens (`HangarHomeScreen`, `MechCollectionScreen`, `MechCustomizationScreen`, `MissionsScreen`, `GameplayScreen`, `NovaDocsScreen`, `SettingsScreen`).

### 1.2 Environment & Tooling Audit (Verified in Sandbox)
| Capability / Tool | Status | Impact & Decision |
|---|---|---|
| `python3` (3.11 stdlib), `curl`, `wget` | **AVAILABLE** | Used for verified CC0 asset download, GLB packing (`struct`+`json`), glTF 2.0 validation, SHA-256 hashing. |
| Outbound HTTPS + Maven Central | **AVAILABLE** | Verified `api.polyhaven.com`, `ambientcg.com`, `repo1.maven.org` (`com.google.android.filament` `1.75.1`). |
| `gradle` + Android SDK 36 | **AVAILABLE** | Builds real Debug/Release APKs and runs Robolectric/JUnit verification. |
| `blender` CLI | **NOT INSTALLED** | Cannot open `.blend` files, decimate/LOD-bake meshes, rig bones, or convert `.hdr` → KTX IBL using `cmgen`/Blender inside this container. |
| `numpy`, `Pillow`, `trimesh`, `pygltflib` | **NOT INSTALLED** | GLB binary packing & schema validation implemented cleanly with Python 3.11 standard library. |
| Android Emulator / `adb` device | **NOT CONNECTED** | No on-device GPU rendering screenshots or live Redmi 15 5G FPS traces can be captured inside this container. |

### 1.3 CC0 1.0 Realistic Asset Inventory Check
- **Poly Haven (`polyhaven.com/license` — CC0 1.0):** Verified industrial/military props (`ammo_box`, `Barrel_01`, etc.) and 1K HDRIs (`abandoned_tank_farm_01_1k.hdr`).
- **ambientCG (`docs.ambientcg.com/license` — CC0 1.0):** Verified PBR metallic/concrete texture sets (`Metal049A`, `Concrete034`).
- **Strict Shortage Finding:** Neither Poly Haven nor ambientCG hosts a rigged AAA realistic humanoid soldier, 9-part customizable military combat Mech (`Vanguard`), or multi-limb alien Boss under **CC0 1.0**. Quaternius (QAL), Mixamo (Adobe TOS), and non-CC0 Sketchfab models are **rejected** by license policy.

---

## 2. TARGET ARCHITECTURE (DECOUPLED 4-LAYER DESIGN)

```text
[1] Gameplay & Domain Simulation (Headless)
    └── GameSimulation / MechCatalog / Room Persistence (UNTOUCHED, source of truth)
            │
[2] Rendering Abstraction Layer
    └── GameRenderer.kt (Engine-agnostic snapshot + telemetry interface)
            │
    ┌───────┴─────────────────────────────────────────┐
    ▼                                                 ▼
[3A] Legacy Playable Renderer (Preserved)     [3B] Google Filament PBR Renderer (Prototype Lab)
    TitanGLRenderer (OpenGL ES 3.0)               FilamentPrototypeView + FilamentLabScreen
    - All missions, Human & Titan modes           - Real Engine / SwapChain / View / Scene
    - 9-part damage & Boss XENON playable         - gltfio AssetLoader + ResourceLoader
                                                  - Loads bundled CC0 1.0 .glb models from assets/models/
                                                  - PBR lighting + interactive 360° touch orbit
```

---

## 3. INCREMENTAL MIGRATION PHASES

1. **Phase A — Asset Factory & Strict Validation (`game_assets/`)**
   - Build `game_assets/{raw,processed,optimized/{low,medium,high},manifests,licenses}` hierarchy.
   - Download authentic CC0 1.0 industrial/military glTF models, HDRI, and PBR texture sets into `game_assets/raw/`.
   - Pack `.gltf` + `.bin` + PBR JPG textures into validated self-contained `.glb` files in `game_assets/processed/` and `app/src/main/assets/models/`.
   - Generate SHA-256 manifests (`ASSET_MANIFEST.json`), `LICENSE_MANIFEST.md`, and `VALIDATION_REPORT.md`.
2. **Phase B — Rendering Abstraction & Filament `1.75.1` Prototype Integration**
   - Add `filament-android`, `gltfio-android`, `filament-utils-android` (pinned `1.75.1`, highest version supporting `compileSdk = 36`) to `gradle/libs.versions.toml` and `app/build.gradle.kts`, plus JNI keep rules in `app/proguard-rules.pro`.
   - Create `GameRenderer.kt` interface and adapt `TitanGLRenderer` cleanly without altering gameplay behavior.
   - Implement `FilamentPrototypeView.kt` (`SurfaceView` + `UiHelper` + `Engine` + `AssetLoader` + `ResourceLoader` + directional/ambient lighting + touch orbit + lifecycle cleanup) and `FilamentLabScreen.kt` accessible from `SettingsScreen` (`ROUTE_FILAMENT_LAB`).
3. **Phase C — Verification & Device QA Handoff**
   - Compile Android app (`compile_applet`), run unit tests (`TitanCoreSystemsTest` + `ExampleUnitTest`), build Debug APK & verify R8 shrinking (`minifyReleaseWithR8`).
   - Document external Blender + `cmgen` KTX IBL pipeline & exact node hierarchy needed once custom CC0 rigged Mechs (`VANGUARD_ROOT`) are modeled externally.

---

## 4. BLENDER RIGGING & NODE HIERARCHY SPEC (FOR FUTURE CC0 MECHS)

When exporting custom CC0/original Mech `.glb` models in Blender for future replacement of `ProceduralMeshBuilder`:
- Root node: `VANGUARD_ROOT` (`+Y` up, `-Z` forward, `1 unit = 1 meter`, feet at `Y = 0`)
- Hierarchical damageable & detachable sockets matching `MechPartType`:
  - `BODY/Torso` (`TORSO`)
  - `BODY/Head` (`HEAD`)
  - `BODY/EnergyCore` (`ENERGY_CORE`)
  - `BODY/BackModule` (`BACK_EQUIPMENT`)
  - `BODY/Arm_Left` (`LEFT_ARM`) → socket `SOCKET_WEAPON_L`
  - `BODY/Arm_Right` (`RIGHT_ARM`) → socket `SOCKET_WEAPON_R`
  - `BODY/Leg_Left` (`LEFT_LEG`)
  - `BODY/Leg_Right` (`RIGHT_LEG`)

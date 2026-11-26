# TITAN MECH 3D ASSETS STATUS

- **`vanguard_modular_1k.glb` (VANGUARD MK-IV — IMPLEMENTED & BUNDLED):**
  - Location: `game_assets/processed/mechs/vanguard_modular_1k.glb` & `app/src/main/assets/models/vanguard_modular_1k.glb`
  - Built by `game_assets/scripts/generate_vanguard_glb.py` using verified **CC0 1.0** Poly Haven industrial pipe geometry (`modular_industrial_pipes_01`), **CC0 1.0** ambientCG PBR maps (`Metal049A`, `DiamondPlate008C`), chamfered armor geometry, telescopic pistons, braided cables, 9-part `MechPartType` nodes (`VANGUARD_ROOT` + 21 child/socket nodes), and 10 glTF 2.0 animations (`Idle`, `Walk`, `Run`, `Turn`, `Aim`, `Shoot`, `Melee`, `HeavyAttack`, `Stagger`, `Destroyed`).
- **External Blender Production Pipeline (`game_assets/scripts/blender/build_vanguard_mech.py`):**
  - Complete reproducible `bpy` script ready for desktop Blender 4.x (`vanguard_rigged.blend`), unexecuted in this container because Blender is absent.
- **Remaining Roster Mechs (`phantom`, `artillery`, `berserker`, `guardian`):**
  - Still rendered via `ProceduralMeshBuilder.kt` in OpenGL ES 3.0 gameplay until VANGUARD passes device QA on Redmi 15 5G.

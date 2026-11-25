# TITAN MECH 3D ASSETS STATUS

**Status:** `NO_VERIFIED_CC0_AAA_RIGGED_MECH_AVAILABLE`

Verified CC0 1.0 search across Poly Haven and ambientCG confirmed no genuine AAA rigged military combat Mech models exist under CC0 1.0 Public Domain Dedication.

- **Preserved Runtime Geometry:** `ProceduralMeshBuilder.kt` + `TitanGLRenderer.kt` (supports all 5 Mech classes and 9-part visual destruction).
- **Future External Blender Export Spec:**
  - Root Node: `VANGUARD_ROOT` (`+Y` up, `-Z` forward, `1 unit = 1 meter`, feet grounded at `Y = 0`)
  - Required Child Nodes for `MechPartType`: `BODY/Torso`, `BODY/Head`, `BODY/EnergyCore`, `BODY/BackModule`, `BODY/Arm_Left`, `BODY/Arm_Right`, `BODY/Leg_Left`, `BODY/Leg_Right`
  - Weapon Sockets: `SOCKET_WEAPON_L`, `SOCKET_WEAPON_R`, `SOCKET_COCKPIT`
  - PBR Textures: `Metal049A` (CC0 1.0 downloaded in `../processed/materials/Metal049A/`) ready for chassis shading.

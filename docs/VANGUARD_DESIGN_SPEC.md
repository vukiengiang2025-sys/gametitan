# VANGUARD MK-IV — MODULAR MILITARY ASSAULT MECH DESIGN SPECIFICATION

**Unit Designation:** `TITAN-01 // VANGUARD MK-IV`  
**Role:** Heavy Frontline Assault & Breach Mech  
**Art Direction:** Realistic Military Science Fiction (AAA Hard-Surface Industrial Mecha)  
**Scale & Coordinate System:** `+Y` Up, `-Z` Forward, `1 unit = 1 meter`, Total Height `6.20 m`, Shoulder Span `4.10 m`, Grounded `Y = 0.00 m`.

---

## 1. ARCHITECTURAL SILHOUETTE & MECHANICAL DETAILING

VANGUARD MK-IV rejects primitive blocky proportions in favor of an asymmetric, heavily armored combat silhouette:
- **Wide-Stance Hydraulic Legs (0.00 m – 2.75 m):** Heavy 3-toe articulated combat feet with toe-piston dampers; beveled shin armor shrouding twin external telescopic hydraulic cylinders; multi-bolt knee guard + `rusted_wheel_rim_01` rotary actuator hubs; sloped thigh plates with exposed rear servo linkage.
- **Armored Pelvis & Torso Chassis (2.75 m – 4.85 m):** Heavy pelvis waist turret ring supporting a layered angular forward chest glacis (`DiamondPlate008C` & `Metal049A` steel PBR layers), flanked by `power_box_01` armored junction housings, recessed hydraulic collar pistons, and braided actuator cables.
- **Glowing Chest Fusion Core (`3.65 m`):** Recessed hexagonal armored bezel housing a pulsing cyan plasma reactor cell (`#00E5FF`, emissive intensity modulated by `ENERGY_CORE` health).
- **Sensor Head (`4.95 m – 5.65 m`):** Low-profile sloped tactical sensor turret recessed between collar armor plates, featuring a crimson/cyan narrow dual-optic visor slit, dorsal `vintage_spacecraft_instrument` avionics detail, and dual swept comms whip antennas.
- **Asymmetric Combat Arms (`3.95 m` shoulders):**
  - **Left Arm (`VANGUARD_LEFT_ARM`):** Layered sloped shoulder pauldron + heavy elbow actuator cylinder + oversized forearm ballistic riot-shield plate with hazard edge bevels.
  - **Right Arm (`VANGUARD_RIGHT_ARM` + `VANGUARD_WEAPONS`):** Stabilized firing pauldron + servo piston linkage + twin-barrel rotary autocannon (`SOCKET_WEAPON_R`) with perforated cooling shroud and muzzle brake, plus dorsal **6-tube Shoulder Missile Pod** (`SOCKET_SHOULDER_POD`).
- **Back Fusion Reactor (`VANGUARD_BACK_EQUIPMENT`):** Twin pressurized canisters (`old_military_compressor`), coolant manifold pipes (`modular_industrial_pipes_01`), heat-sink louver vents, and dual angled vector jump-thruster bells.

---

## 2. MATERIAL & PBR SURFACE SYSTEM

| Material Slot | CC0 PBR Source | BaseColor / Tint | Roughness | Metallic | Normal / Emissive |
|---|---|---|---|---|---|
| `mat_chassis_gunmetal` | `Metal049A` (ambientCG) | `#4B545E` brushed gunmetal | `0.42` | `0.88` | `Metal049A_NormalGL` |
| `mat_armor_plate` | `DiamondPlate008C` (ambientCG) | `#33414F` tactical slate | `0.48` | `0.82` | `DiamondPlate008C_NormalGL` |
| `mat_hazard_accent` | `Metal049A` (ambientCG) | `#D96B27` tactical amber | `0.44` | `0.62` | `Metal049A_NormalGL` |
| `mat_hydraulic_chrome` | Clean procedural ORM | `#CFD6DE` piston chrome | `0.18` | `0.98` | Smooth cylinder specular |
| `mat_rubber_cable` | Procedural matte | `#1A1D21` braided cable | `0.82` | `0.08` | Ribbed tube rings |
| `mat_energy_core` | Emissive reactor | `#00E5FF` cyan plasma | `0.15` | `0.10` | Emissive `(0.0, 2.2, 2.8)` |
| `mat_sensor_optic` | Emissive visor | `#00FFD5` optic slit | `0.10` | `0.20` | Emissive `(0.0, 1.8, 1.6)` |

---

## 3. NINE-PART HIERARCHY & DAMAGE MAPPING (`MechPartType`)

Every damageable system in `GameModels.kt` (`MechPartType`) maps 1:1 to an addressable glTF 2.0 node and independent `MaterialInstance`:

| `MechPartType` | glTF Node Name(s) | Gameplay Penalty at `0%` HP | Visual Effect in Filament |
|---|---|---|---|
| `HEAD` | `VANGUARD_HEAD` | `sensorAccuracy -> 0.45f` | Visor optic extinguishes; charred scorched tint |
| `TORSO` | `VANGUARD_TORSO` | `incomingDamage -> 1.55x` | Layered chest armor scorched dark + ember sparks |
| `ENERGY_CORE` | `VANGUARD_ENERGY_CORE` | `specialAbilityOnline -> false` | Cyan core glow shuts off completely; dark crystal |
| `BACK_EQUIPMENT` | `VANGUARD_BACK_EQUIPMENT` | `canDash -> false` | Reactor thrusters & canisters darken / detach on 0% |
| `LEFT_ARM` | `VANGUARD_LEFT_ARM` | `leftWeaponOnline -> false` | Left shield-arm tilts/darkens; shield plate hides at 0% |
| `RIGHT_ARM` | `VANGUARD_RIGHT_ARM` | `rightWeaponOnline -> false` | Right firing arm drops aim & chars dark |
| `LEFT_LEG` | `VANGUARD_LEFT_LEG`, `VANGUARD_LEFT_SHIN`, `VANGUARD_LEFT_FOOT` | `moveSpeed *= 0.68` | Hydraulic shin/thigh darkened; asymmetric limp |
| `RIGHT_LEG` | `VANGUARD_RIGHT_LEG`, `VANGUARD_RIGHT_SHIN`, `VANGUARD_RIGHT_FOOT` | `moveSpeed *= 0.68`, `canJump -> false` (both) | Hydraulic shin/thigh darkened; knee actuator charred |
| `WEAPONS` | `VANGUARD_WEAPONS` | Weapon mount disabled | Shoulder missile pod & rotary barrel shroud detach (`LayerMask = 0x00`) at `0%` |

---

## 4. ANIMATION STATE MACHINE (10 CLIPS)

1. `Idle` (2.40s loop): Subtle torso breathing + reactor hum sway + slight rifle balance.
2. `Walk` (1.20s loop): Heavy bipedal stride, alternating leg lift & knee flex, counter-swinging arms, pelvis bob.
3. `Run` (0.76s loop): Forward torso lean, aggressive stride amplitude, thrusters flared, arms pumped tight.
4. `Turn` (0.80s): Torso leads yaw anticipation followed by pivoted hip/leg step.
5. `Aim` (0.60s hold/loop): Torso locks `-Z` target, `RIGHT_ARM` & `WEAPONS` elevate to firing plane, `LEFT_ARM` raises ballistic shield forward.
6. `Shoot` (0.36s burst): Crisp right-arm recoil kickback + torso bracing micro-shock.
7. `Melee` (0.70s): Full torso twist + sweeping left shield-bash & heavy forearm strike.
8. `HeavyAttack` (1.10s): Thruster wind-up + overhead two-limb seismic slam.
9. `Stagger` (0.65s): Asymmetric backward torso flinch, raised shield arm, head recoil.
10. `Destroyed` (1.20s): Core extinguishes, knees buckle (`-Y` drop), torso collapses forward `-28°`, arms go limp.

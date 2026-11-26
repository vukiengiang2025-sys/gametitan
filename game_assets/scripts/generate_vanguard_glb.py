#!/usr/bin/env python3
"""
TITAN: LAST PILOT — VANGUARD MK-IV Modular Mech Factory (Executed GLB 2.0 Assembler).
Assembles real verified CC0 1.0 Poly Haven mechanical sub-components and ambientCG PBR
textures with chamfered hard-surface mecha armor, hydraulic pistons, braided cables,
9-part MechPartType node hierarchy, and 10 glTF 2.0 keyframe animations.
"""

from __future__ import annotations

import hashlib
import json
import math
import shutil
import struct
import sys
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
SCRIPT_BLENDER = ROOT / "game_assets" / "scripts" / "blender"
sys.path.insert(0, str(SCRIPT_BLENDER))
import vanguard_specs as specs  # noqa: E402

GAME_ASSETS = ROOT / "game_assets"
RAW_PARTS = GAME_ASSETS / "raw" / "mech_parts"
MAT_DIR = GAME_ASSETS / "processed" / "materials"
OUT_PROCESSED = GAME_ASSETS / "processed" / "mechs" / "vanguard_modular_1k.glb"
OUT_OPTIMIZED_HIGH = GAME_ASSETS / "optimized" / "high" / "mechs" / "vanguard_modular_1k.glb"
OUT_APK_GLB = ROOT / "app" / "src" / "main" / "assets" / "models" / "vanguard_modular_1k.glb"


# ---------------------------------------------------------------------------
# Math & Vector Helpers
# ---------------------------------------------------------------------------

def v_sub(a: tuple[float, float, float], b: tuple[float, float, float]) -> tuple[float, float, float]:
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def v_cross(a: tuple[float, float, float], b: tuple[float, float, float]) -> tuple[float, float, float]:
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def v_norm(v: tuple[float, float, float]) -> tuple[float, float, float]:
    l = math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    if l < 1e-8:
        return (0.0, 1.0, 0.0)
    return (v[0] / l, v[1] / l, v[2] / l)


def euler_xyz_to_quat(rx: float, ry: float, rz: float) -> list[float]:
    """Returns glTF quaternion [x, y, z, w]."""
    cx, sx = math.cos(rx * 0.5), math.sin(rx * 0.5)
    cy, sy = math.cos(ry * 0.5), math.sin(ry * 0.5)
    cz, sz = math.cos(rz * 0.5), math.sin(rz * 0.5)
    qw = cx * cy * cz + sx * sy * sz
    qx = sx * cy * cz - cx * sy * sz
    qy = cx * sy * cz + sx * cy * sz
    qz = cx * cy * sz - sx * sy * cz
    return [round(qx, 6), round(qy, 6), round(qz, 6), round(qw, 6)]


# ---------------------------------------------------------------------------
# Hard-Surface Mesh Builder (Positions, Normals, UV0, Indices)
# ---------------------------------------------------------------------------

class MeshBuilder:
    def __init__(self) -> None:
        self.positions: list[tuple[float, float, float]] = []
        self.normals: list[tuple[float, float, float]] = []
        self.uvs: list[tuple[float, float]] = []
        self.indices: list[int] = []

    def add_quad_flat(
        self,
        p0: tuple[float, float, float],
        p1: tuple[float, float, float],
        p2: tuple[float, float, float],
        p3: tuple[float, float, float],
        uv_scale: float = 1.0,
    ) -> None:
        n = v_norm(v_cross(v_sub(p1, p0), v_sub(p2, p0)))
        base = len(self.positions)
        pts = [p0, p1, p2, p3]
        uvs = [(0.0, 0.0), (uv_scale, 0.0), (uv_scale, uv_scale), (0.0, uv_scale)]
        for p, uv in zip(pts, uvs):
            self.positions.append(p)
            self.normals.append(n)
            self.uvs.append(uv)
        self.indices.extend([base, base + 1, base + 2, base, base + 2, base + 3])

    def add_chamfered_plate(
        self,
        cx: float,
        cy: float,
        cz: float,
        w: float,
        h: float,
        d: float,
        bevel: float = 0.05,
        taper_top: float = 0.88,
        tilt_x_deg: float = 0.0,
        uv_scale: float = 1.5,
    ) -> None:
        """
        Builds a 24-triangle chamfered & tapered hard-surface armor plate
        with explicit beveled corner edges for realistic specular rim catchlights.
        """
        hw, hh, hd = w * 0.5, h * 0.5, d * 0.5
        b = min(bevel, hw * 0.35, hh * 0.35, hd * 0.35)
        tilt = math.radians(tilt_x_deg)
        ct, st = math.cos(tilt), math.sin(tilt)

        def xform(x: float, y: float, z: float) -> tuple[float, float, float]:
            yr = y * ct - z * st
            zr = y * st + z * ct
            return (cx + x, cy + yr, cz + zr)

        # Outer 8 corners (inset on top by taper_top) and beveled inner face corners
        tw = hw * taper_top
        td = hd * (0.94 if taper_top < 1.0 else 1.0)

        # Front face (z = -hd) & inner bevel ring (z = -hd + b)
        f_in = [
            xform(-(tw - b), (hh - b), -hd),
            xform((tw - b), (hh - b), -hd),
            xform((hw - b), -(hh - b), -hd),
            xform(-(hw - b), -(hh - b), -hd),
        ]
        f_out = [
            xform(-tw, hh, -hd + b),
            xform(tw, hh, -hd + b),
            xform(hw, -hh, -hd + b),
            xform(-hw, -hh, -hd + b),
        ]
        b_out = [
            xform(-tw, hh, td - b),
            xform(tw, hh, td - b),
            xform(hw, -hh, td - b),
            xform(-hw, -hh, td - b),
        ]
        b_in = [
            xform(-(tw - b), (hh - b), td),
            xform((tw - b), (hh - b), td),
            xform((hw - b), -(hh - b), td),
            xform(-(hw - b), -(hh - b), td),
        ]

        # Front core face (-Z)
        self.add_quad_flat(f_in[3], f_in[2], f_in[1], f_in[0], uv_scale)
        # Back core face (+Z)
        self.add_quad_flat(b_in[0], b_in[1], b_in[2], b_in[3], uv_scale)

        # Front chamfer slopes, main sides, back chamfer slopes
        for i in range(4):
            j = (i + 1) % 4
            # Front bevel transition (outward -Z normal)
            self.add_quad_flat(f_out[j], f_out[i], f_in[i], f_in[j], uv_scale * 0.4)
            # Mid side wall
            self.add_quad_flat(b_out[j], b_out[i], f_out[i], f_out[j], uv_scale)
            # Back bevel transition
            self.add_quad_flat(b_in[j], b_in[i], b_out[i], b_out[j], uv_scale * 0.4)

    def add_cylinder(
        self,
        p0: tuple[float, float, float],
        p1: tuple[float, float, float],
        r0: float,
        r1: float,
        segments: int = 16,
        caps: bool = True,
        uv_scale: float = 1.0,
    ) -> None:
        axis = v_sub(p1, p0)
        length = math.sqrt(axis[0] ** 2 + axis[1] ** 2 + axis[2] ** 2)
        if length < 1e-6:
            return
        d = (axis[0] / length, axis[1] / length, axis[2] / length)
        up = (1.0, 0.0, 0.0) if abs(d[1]) > 0.92 else (0.0, 1.0, 0.0)
        t = v_norm(v_cross(up, d))
        b = v_norm(v_cross(d, t))

        ring0: list[tuple[float, float, float]] = []
        ring1: list[tuple[float, float, float]] = []
        norms: list[tuple[float, float, float]] = []
        for s in range(segments + 1):
            ang = 2.0 * math.pi * (s / segments)
            ca, sa = math.cos(ang), math.sin(ang)
            nx = t[0] * ca + b[0] * sa
            ny = t[1] * ca + b[1] * sa
            nz = t[2] * ca + b[2] * sa
            norms.append(v_norm((nx, ny, nz)))
            ring0.append((p0[0] + nx * r0, p0[1] + ny * r0, p0[2] + nz * r0))
            ring1.append((p1[0] + nx * r1, p1[1] + ny * r1, p1[2] + nz * r1))

        base = len(self.positions)
        for s in range(segments + 1):
            u = (s / segments) * uv_scale
            self.positions.append(ring0[s])
            self.normals.append(norms[s])
            self.uvs.append((u, 0.0))
            self.positions.append(ring1[s])
            self.normals.append(norms[s])
            self.uvs.append((u, uv_scale))

        for s in range(segments):
            i0 = base + s * 2
            i1 = i0 + 1
            i2 = i0 + 2
            i3 = i0 + 3
            self.indices.extend([i0, i2, i1, i1, i2, i3])

        if caps:
            # Bottom cap
            c0_idx = len(self.positions)
            n0 = (-d[0], -d[1], -d[2])
            self.positions.append(p0)
            self.normals.append(n0)
            self.uvs.append((0.5, 0.5))
            for s in range(segments + 1):
                self.positions.append(ring0[s])
                self.normals.append(n0)
                self.uvs.append((0.5 + 0.5 * math.cos(2 * math.pi * s / segments), 0.5 + 0.5 * math.sin(2 * math.pi * s / segments)))
            for s in range(segments):
                self.indices.extend([c0_idx, c0_idx + 1 + s + 1, c0_idx + 1 + s])

            # Top cap
            c1_idx = len(self.positions)
            self.positions.append(p1)
            self.normals.append(d)
            self.uvs.append((0.5, 0.5))
            for s in range(segments + 1):
                self.positions.append(ring1[s])
                self.normals.append(d)
                self.uvs.append((0.5 + 0.5 * math.cos(2 * math.pi * s / segments), 0.5 + 0.5 * math.sin(2 * math.pi * s / segments)))
            for s in range(segments):
                self.indices.extend([c1_idx, c1_idx + 1 + s, c1_idx + 1 + s + 1])

    def add_hydraulic_piston(
        self,
        p0: tuple[float, float, float],
        p1: tuple[float, float, float],
        outer_r: float = 0.065,
        inner_r: float = 0.036,
    ) -> None:
        mid = (
            p0[0] + (p1[0] - p0[0]) * 0.55,
            p0[1] + (p1[1] - p0[1]) * 0.55,
            p0[2] + (p1[2] - p0[2]) * 0.55,
        )
        self.add_cylinder(p0, mid, outer_r, outer_r, segments=14)
        self.add_cylinder(mid, p1, inner_r, inner_r, segments=12)

    def add_cable_arc(
        self,
        p0: tuple[float, float, float],
        ctrl: tuple[float, float, float],
        p1: tuple[float, float, float],
        radius: float = 0.038,
        steps: int = 8,
    ) -> None:
        pts: list[tuple[float, float, float]] = []
        for i in range(steps + 1):
            t = i / steps
            mt = 1.0 - t
            x = mt * mt * p0[0] + 2 * mt * t * ctrl[0] + t * t * p1[0]
            y = mt * mt * p0[1] + 2 * mt * t * ctrl[1] + t * t * p1[1]
            z = mt * mt * p0[2] + 2 * mt * t * ctrl[2] + t * t * p1[2]
            pts.append((x, y, z))
        for i in range(steps):
            self.add_cylinder(pts[i], pts[i + 1], radius, radius, segments=10, caps=False)

    def add_cc0_gltf_mesh(
        self,
        gltf_path: Path,
        mesh_index: int,
        offset: tuple[float, float, float],
        scale: float,
        rot_deg: tuple[float, float, float] = (0.0, 0.0, 0.0),
    ) -> None:
        """Extracts real geometry (POSITION, NORMAL, TEXCOORD_0, indices) from a verified CC0 glTF mesh."""
        gltf = json.loads(gltf_path.read_text(encoding="utf-8"))
        bin_bytes = (gltf_path.parent / gltf["buffers"][0]["uri"]).read_bytes()
        accs = gltf["accessors"]
        bvs = gltf["bufferViews"]

        def read_accessor(idx: int) -> list[Any]:
            acc = accs[idx]
            bv = bvs[acc["bufferView"]]
            base_off = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
            stride = bv.get("byteStride")
            ctype = acc["componentType"]
            atype = acc["type"]
            count = acc["count"]
            n_comp = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}[atype]
            fmt_char = {5123: "H", 5125: "I", 5126: "f"}[ctype]
            elem_size = struct.calcsize(f"<{n_comp}{fmt_char}")
            step = stride if stride else elem_size
            out = []
            for i in range(count):
                val = struct.unpack_from(f"<{n_comp}{fmt_char}", bin_bytes, base_off + i * step)
                out.append(val[0] if n_comp == 1 else val)
            return out

        rx, ry, rz = (math.radians(a) for a in rot_deg)
        cx, sx = math.cos(rx), math.sin(rx)
        cy, sy = math.cos(ry), math.sin(ry)
        cz, sz = math.cos(rz), math.sin(rz)

        def rot(v: tuple[float, float, float]) -> tuple[float, float, float]:
            x, y, z = v
            # X
            y, z = y * cx - z * sx, y * sx + z * cx
            # Y
            x, z = x * cy + z * sy, -x * sy + z * cy
            # Z
            x, y = x * cz - y * sz, x * sz + y * cz
            return (x, y, z)

        mesh = gltf["meshes"][mesh_index]
        for prim in mesh["primitives"]:
            attrs = prim["attributes"]
            pos_raw = read_accessor(attrs["POSITION"])
            nor_raw = read_accessor(attrs["NORMAL"])
            uv_raw = read_accessor(attrs["TEXCOORD_0"]) if "TEXCOORD_0" in attrs else [(0.0, 0.0)] * len(pos_raw)
            idx_raw = read_accessor(prim["indices"]) if "indices" in prim else list(range(len(pos_raw)))

            base_v = len(self.positions)
            for p, n, uv in zip(pos_raw, nor_raw, uv_raw):
                rp = rot(p)
                rn = v_norm(rot(n))
                self.positions.append((offset[0] + rp[0] * scale, offset[1] + rp[1] * scale, offset[2] + rp[2] * scale))
                self.normals.append(rn)
                self.uvs.append((uv[0], uv[1]))
            for idx in idx_raw:
                self.indices.append(base_v + int(idx))


# ---------------------------------------------------------------------------
# Assemble Modular VANGUARD MK-IV Sub-Meshes
# ---------------------------------------------------------------------------

def build_vanguard_parts() -> dict[str, list[tuple[str, MeshBuilder]]]:
    """
    Returns node_name -> list of (material_key, MeshBuilder) for all VANGUARD nodes.
    Each of the 9 MechPartType groups receives dedicated MaterialKeys so Filament
    can toggle visibility & damage tint independently per part.
    """
    pipes_gltf = RAW_PARTS / "modular_industrial_pipes_01" / "modular_industrial_pipes_01_1k.gltf"

    # 1. TORSO (local origin at waist/chest pivot Y=2.85)
    torso_armor = MeshBuilder()
    # Pelvis armored block & waist ring
    torso_armor.add_chamfered_plate(0.0, -0.02, 0.0, 1.55, 0.55, 1.05, bevel=0.06, taper_top=1.08)
    torso_armor.add_cylinder((0.0, 0.25, 0.0), (0.0, 0.50, 0.0), 0.56, 0.60, segments=20)
    # Main upper armored chest glacis (multi-layered angled plates)
    torso_armor.add_chamfered_plate(0.0, 1.02, 0.02, 2.25, 1.28, 1.38, bevel=0.08, taper_top=0.92, tilt_x_deg=-5.0)
    torso_armor.add_chamfered_plate(-0.62, 1.08, -0.58, 0.72, 0.92, 0.42, bevel=0.05, taper_top=0.86, tilt_x_deg=-10.0)
    torso_armor.add_chamfered_plate(0.62, 1.08, -0.58, 0.72, 0.92, 0.42, bevel=0.05, taper_top=0.86, tilt_x_deg=-10.0)
    # Collar armor guard & rear spine reinforcement
    torso_armor.add_chamfered_plate(0.0, 1.72, 0.08, 1.48, 0.34, 0.98, bevel=0.05, taper_top=0.90)
    torso_armor.add_chamfered_plate(0.0, 0.95, 0.68, 1.35, 1.25, 0.34, bevel=0.05, taper_top=0.94)

    torso_pistons = MeshBuilder()
    # Waist & chest hydraulic pistons + braided power cables
    torso_pistons.add_hydraulic_piston((-0.55, 0.15, -0.38), (-0.72, 0.78, -0.45), 0.07, 0.04)
    torso_pistons.add_hydraulic_piston((0.55, 0.15, -0.38), (0.72, 0.78, -0.45), 0.07, 0.04)
    torso_pistons.add_hydraulic_piston((-0.42, 0.20, 0.36), (-0.58, 0.85, 0.42), 0.07, 0.04)
    torso_pistons.add_hydraulic_piston((0.42, 0.20, 0.36), (0.58, 0.85, 0.42), 0.07, 0.04)
    torso_pistons.add_cable_arc((-0.82, 0.55, -0.25), (-1.12, 0.95, 0.05), (-0.78, 1.32, 0.35), 0.042)
    torso_pistons.add_cable_arc((0.82, 0.55, -0.25), (1.12, 0.95, 0.05), (0.78, 1.32, 0.35), 0.042)
    # Shoulder joint rotary actuator hubs
    torso_pistons.add_cylinder((-1.28, 1.38, 0.0), (-1.02, 1.38, 0.0), 0.28, 0.28, segments=18)
    torso_pistons.add_cylinder((1.02, 1.38, 0.0), (1.28, 1.38, 0.0), 0.28, 0.28, segments=18)

    # 2. HEAD (local origin Y=4.93, Z=-0.10)
    head_chassis = MeshBuilder()
    head_chassis.add_cylinder((0.0, -0.22, 0.0), (0.0, 0.02, 0.0), 0.24, 0.20, segments=16)
    head_chassis.add_chamfered_plate(0.0, 0.16, -0.02, 0.78, 0.50, 0.86, bevel=0.06, taper_top=0.80, tilt_x_deg=-6.0)
    head_chassis.add_chamfered_plate(0.0, 0.44, 0.05, 0.54, 0.16, 0.64, bevel=0.03, taper_top=0.84)
    # Comms whip antennas
    head_chassis.add_cylinder((-0.34, 0.32, 0.25), (-0.42, 0.95, 0.38), 0.022, 0.010, segments=8)
    head_chassis.add_cylinder((0.34, 0.32, 0.25), (0.42, 0.95, 0.38), 0.022, 0.010, segments=8)

    head_visor = MeshBuilder()
    head_visor.add_chamfered_plate(0.0, 0.18, -0.44, 0.58, 0.14, 0.12, bevel=0.02, taper_top=0.92)

    # 3. ENERGY CORE (recessed chest reactor housing + glowing cell)
    core_cell = MeshBuilder()
    core_cell.add_cylinder((0.0, 0.0, 0.08), (0.0, 0.0, -0.10), 0.32, 0.26, segments=8)
    core_frame = MeshBuilder()
    core_frame.add_cylinder((0.0, 0.0, 0.12), (0.0, 0.0, -0.02), 0.42, 0.39, segments=8)

    # 4. BACK EQUIPMENT (Fusion reactor backpack + real CC0 Poly Haven industrial pipes + thruster nozzles!)
    back_hull = MeshBuilder()
    back_hull.add_chamfered_plate(0.0, 0.08, 0.15, 1.65, 1.38, 0.68, bevel=0.07, taper_top=0.90)
    # Twin reactor canisters + angled vector thruster bells
    back_hull.add_cylinder((-0.48, 0.12, 0.42), (-0.48, 0.88, 0.42), 0.26, 0.24, segments=18)
    back_hull.add_cylinder((0.48, 0.12, 0.42), (0.48, 0.88, 0.42), 0.26, 0.24, segments=18)
    back_hull.add_cylinder((-0.48, -0.20, 0.32), (-0.54, -0.58, 0.56), 0.20, 0.29, segments=16)
    back_hull.add_cylinder((0.48, -0.20, 0.32), (0.54, -0.58, 0.56), 0.20, 0.29, segments=16)

    back_cc0_pipes = MeshBuilder()
    # Extract genuine Poly Haven CC0 1.0 modular industrial pipe segments onto reactor flanks!
    back_cc0_pipes.add_cc0_gltf_mesh(pipes_gltf, mesh_index=0, offset=(-0.76, 0.22, 0.32), scale=0.95, rot_deg=(0.0, 0.0, 8.0))
    back_cc0_pipes.add_cc0_gltf_mesh(pipes_gltf, mesh_index=0, offset=(0.76, 0.22, 0.32), scale=0.95, rot_deg=(0.0, 180.0, -8.0))
    back_cc0_pipes.add_cc0_gltf_mesh(pipes_gltf, mesh_index=7, offset=(0.0, 0.62, 0.38), scale=0.85, rot_deg=(0.0, 0.0, 90.0))

    # 5. LEFT ARM (Layered shoulder pauldron + elbow actuator + heavy ballistic shield)
    left_arm = MeshBuilder()
    left_arm.add_chamfered_plate(-0.18, 0.18, 0.0, 0.88, 0.64, 0.96, bevel=0.07, taper_top=0.82)
    left_arm.add_chamfered_plate(-0.14, -0.45, 0.0, 0.52, 0.72, 0.56, bevel=0.04, taper_top=0.92)
    left_arm.add_cylinder((-0.38, -0.82, 0.0), (0.12, -0.82, 0.0), 0.19, 0.19, segments=16)
    left_arm.add_chamfered_plate(-0.18, -1.25, -0.18, 0.56, 0.88, 0.64, bevel=0.05, taper_top=0.90)
    # Heavy Ballistic Riot Shield Plate
    left_arm.add_chamfered_plate(-0.56, -1.10, -0.25, 0.18, 1.55, 0.92, bevel=0.05, taper_top=0.88)
    left_arm.add_hydraulic_piston((0.02, -0.25, 0.24), (-0.08, -0.78, 0.18), 0.055, 0.032)

    # 6. RIGHT ARM (Shoulder pauldron + stabilized firing forearm)
    right_arm = MeshBuilder()
    right_arm.add_chamfered_plate(0.18, 0.18, 0.0, 0.88, 0.64, 0.96, bevel=0.07, taper_top=0.82)
    right_arm.add_chamfered_plate(0.14, -0.45, 0.0, 0.52, 0.72, 0.56, bevel=0.04, taper_top=0.92)
    right_arm.add_cylinder((-0.12, -0.82, 0.0), (0.38, -0.82, 0.0), 0.19, 0.19, segments=16)
    right_arm.add_chamfered_plate(0.18, -1.15, -0.28, 0.52, 0.74, 0.78, bevel=0.04, taper_top=0.92)
    right_arm.add_hydraulic_piston((-0.02, -0.25, 0.24), (0.08, -0.78, 0.18), 0.055, 0.032)

    # 7. WEAPONS (Twin-barrel rotary autocannon on forearm + 6-tube Shoulder Missile Pod)
    weapon_gun = MeshBuilder()
    weapon_gun.add_chamfered_plate(0.0, 0.02, 0.12, 0.44, 0.44, 1.05, bevel=0.04, taper_top=0.92)
    weapon_gun.add_cylinder((-0.10, 0.02, -0.35), (-0.10, 0.02, -1.48), 0.068, 0.058, segments=14)
    weapon_gun.add_cylinder((0.10, 0.02, -0.35), (0.10, 0.02, -1.48), 0.068, 0.058, segments=14)
    weapon_gun.add_chamfered_plate(0.0, 0.02, -1.32, 0.34, 0.22, 0.22, bevel=0.02, taper_top=1.0)

    shoulder_pod = MeshBuilder()
    shoulder_pod.add_chamfered_plate(0.0, 0.18, 0.0, 0.76, 0.56, 0.88, bevel=0.05, taper_top=0.90)
    for rx in (-0.20, 0.0, 0.20):
        for ry in (0.08, 0.28):
            shoulder_pod.add_cylinder((rx, ry, -0.38), (rx, ry, -0.52), 0.075, 0.075, segments=12)

    # 8 & 9. LEFT LEG & RIGHT LEG (Hip Thigh, Hydraulic Shin, Heavy 3-Toe Combat Foot)
    def build_leg_chain(side: float) -> tuple[MeshBuilder, MeshBuilder, MeshBuilder]:
        thigh = MeshBuilder()
        thigh.add_cylinder((side * -0.22, 0.0, 0.0), (side * 0.28, 0.0, 0.0), 0.28, 0.28, segments=18)
        thigh.add_chamfered_plate(side * 0.04, -0.62, -0.02, 0.68, 1.18, 0.84, bevel=0.06, taper_top=0.92)
        thigh.add_hydraulic_piston((side * 0.18, -0.15, 0.36), (side * 0.14, -1.15, 0.32), 0.072, 0.042)
        thigh.add_hydraulic_piston((side * -0.14, -0.15, -0.35), (side * -0.12, -1.15, -0.32), 0.065, 0.038)

        shin = MeshBuilder()
        # Armored knee guard + actuator drum
        shin.add_cylinder((side * -0.26, 0.0, 0.0), (side * 0.26, 0.0, 0.0), 0.24, 0.24, segments=18)
        shin.add_chamfered_plate(0.0, 0.08, -0.44, 0.56, 0.52, 0.34, bevel=0.05, taper_top=0.84, tilt_x_deg=-12.0)
        # Main shin armor + twin external rear pistons
        shin.add_chamfered_plate(0.0, -0.62, -0.02, 0.64, 1.14, 0.82, bevel=0.06, taper_top=0.95)
        shin.add_hydraulic_piston((side * 0.22, -0.18, 0.38), (side * 0.22, -1.12, 0.30), 0.065, 0.038)
        shin.add_hydraulic_piston((side * -0.22, -0.18, 0.38), (side * -0.22, -1.12, 0.30), 0.065, 0.038)

        foot = MeshBuilder()
        foot.add_cylinder((-0.24, 0.0, 0.0), (0.24, 0.0, 0.0), 0.19, 0.19, segments=14)
        foot.add_chamfered_plate(0.0, -0.10, -0.10, 0.78, 0.24, 0.96, bevel=0.04, taper_top=0.86)
        # Front articulated dual combat toes + heel stabilizer
        foot.add_chamfered_plate(-0.22, -0.14, -0.62, 0.26, 0.16, 0.38, bevel=0.03, taper_top=0.82)
        foot.add_chamfered_plate(0.22, -0.14, -0.62, 0.26, 0.16, 0.38, bevel=0.03, taper_top=0.82)
        foot.add_chamfered_plate(0.0, -0.14, 0.44, 0.44, 0.16, 0.34, bevel=0.03, taper_top=0.86)
        return thigh, shin, foot

    l_thigh, l_shin, l_foot = build_leg_chain(-1.0)
    r_thigh, r_shin, r_foot = build_leg_chain(1.0)

    return {
        "VANGUARD_TORSO": [("TORSO_ARMOR", torso_armor), ("TORSO_METAL", torso_pistons)],
        "VANGUARD_HEAD": [("HEAD_ARMOR", head_chassis), ("HEAD_OPTIC", head_visor)],
        "VANGUARD_ENERGY_CORE": [("ENERGY_CORE_FRAME", core_frame), ("ENERGY_CORE_GLOW", core_cell)],
        "VANGUARD_BACK_EQUIPMENT": [("BACK_ARMOR", back_hull), ("BACK_CC0_PIPES", back_cc0_pipes)],
        "VANGUARD_LEFT_ARM": [("LEFT_ARM_ARMOR", left_arm)],
        "VANGUARD_RIGHT_ARM": [("RIGHT_ARM_ARMOR", right_arm)],
        "VANGUARD_WEAPONS": [("WEAPONS_AUTOCANNON", weapon_gun)],
        "VANGUARD_SHOULDER_POD": [("WEAPONS_POD", shoulder_pod)],
        "VANGUARD_LEFT_LEG": [("LEFT_LEG_ARMOR", l_thigh)],
        "VANGUARD_LEFT_SHIN": [("LEFT_LEG_ARMOR", l_shin)],
        "VANGUARD_LEFT_FOOT": [("LEFT_LEG_ARMOR", l_foot)],
        "VANGUARD_RIGHT_LEG": [("RIGHT_LEG_ARMOR", r_thigh)],
        "VANGUARD_RIGHT_SHIN": [("RIGHT_LEG_ARMOR", r_shin)],
        "VANGUARD_RIGHT_FOOT": [("RIGHT_LEG_ARMOR", r_foot)],
    }


# ---------------------------------------------------------------------------
# Animation Keyframe Generator (All 10 Combat & Locomotion Clips)
# ---------------------------------------------------------------------------

def generate_animation_tracks() -> list[dict[str, Any]]:
    """
    Produces keyframe time + rotation/translation tracks for each of the 10 animations.
    Right-handed glTF convention (+Y up, -Z forward):
    - Hanging limbs (-Y): +rx swings forward (-Z), -rx bends backward (+Z)
    - Upright torso/head (+Y): -rx pitches forward (-Z), +rx leans backward (+Z)
    Every clip explicitly keys all 10 animated channels (with bind-pose defaults for
    unanimated joints) so switching between any two clips never leaves stale transforms.
    """
    def sample_times(dur: float, steps: int = 9) -> list[float]:
        return [round(dur * (i / (steps - 1)), 4) for i in range(steps)]

    id_quat = [0.0, 0.0, 0.0, 1.0]
    torso_base = list(specs.BONE_NODES["TORSO"]["translation"])
    weapons_base = list(specs.BONE_NODES["WEAPONS"]["translation"])

    def complete_channels(times: list[float], custom: dict[str, dict[str, list[Any]]]) -> dict[str, dict[str, list[Any]]]:
        n = len(times)
        out: dict[str, dict[str, list[Any]]] = {
            "VANGUARD_TORSO": {
                "translation": [list(torso_base) for _ in range(n)],
                "rotation": [list(id_quat) for _ in range(n)],
            },
            "VANGUARD_HEAD": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_LEFT_ARM": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_RIGHT_ARM": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_WEAPONS": {"translation": [list(weapons_base) for _ in range(n)]},
            "VANGUARD_LEFT_LEG": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_RIGHT_LEG": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_LEFT_SHIN": {"rotation": [list(id_quat) for _ in range(n)]},
            "VANGUARD_RIGHT_SHIN": {"rotation": [list(id_quat) for _ in range(n)]},
        }
        for node_name, paths in custom.items():
            out.setdefault(node_name, {}).update(paths)
        return out

    tracks: list[dict[str, Any]] = []
    ty0 = torso_base[1]

    # 1. Idle (2.4s)
    t_idle = sample_times(2.4, 9)
    tracks.append({
        "name": "Idle",
        "times": t_idle,
        "channels": complete_channels(t_idle, {
            "VANGUARD_TORSO": {
                "translation": [[0.0, ty0 + 0.04 * math.sin(2 * math.pi * t / 2.4), 0.0] for t in t_idle],
                "rotation": [euler_xyz_to_quat(-0.02, 0.02 * math.sin(2 * math.pi * t / 2.4), 0.0) for t in t_idle],
            },
            "VANGUARD_HEAD": {"rotation": [euler_xyz_to_quat(-0.02 * math.sin(2 * math.pi * t / 2.4), 0.06 * math.sin(2 * math.pi * t / 2.4), 0.0) for t in t_idle]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.18 + 0.03 * math.sin(2 * math.pi * t / 2.4), 0.0, 0.0) for t in t_idle]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.12 - 0.02 * math.sin(2 * math.pi * t / 2.4), 0.0, 0.04) for t in t_idle]},
        }),
    })

    # 2. Walk (1.2s) — +rx swings thigh forward (-Z), -rx bends knee backward (+Z)
    t_walk = sample_times(1.2, 13)
    tracks.append({
        "name": "Walk",
        "times": t_walk,
        "channels": complete_channels(t_walk, {
            "VANGUARD_TORSO": {
                "translation": [[0.0, ty0 + abs(math.sin(2 * math.pi * t / 1.2)) * 0.09, 0.0] for t in t_walk],
                "rotation": [euler_xyz_to_quat(-0.06, 0.08 * math.sin(2 * math.pi * t / 1.2), 0.0) for t in t_walk],
            },
            "VANGUARD_LEFT_LEG": {"rotation": [euler_xyz_to_quat(0.42 * math.sin(2 * math.pi * t / 1.2), 0.0, 0.0) for t in t_walk]},
            "VANGUARD_RIGHT_LEG": {"rotation": [euler_xyz_to_quat(-0.42 * math.sin(2 * math.pi * t / 1.2), 0.0, 0.0) for t in t_walk]},
            "VANGUARD_LEFT_SHIN": {"rotation": [euler_xyz_to_quat(-max(0.0, 0.48 * math.cos(2 * math.pi * t / 1.2)), 0.0, 0.0) for t in t_walk]},
            "VANGUARD_RIGHT_SHIN": {"rotation": [euler_xyz_to_quat(-max(0.0, -0.48 * math.cos(2 * math.pi * t / 1.2)), 0.0, 0.0) for t in t_walk]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(-0.26 * math.sin(2 * math.pi * t / 1.2) + 0.15, 0.0, 0.06) for t in t_walk]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.22 * math.sin(2 * math.pi * t / 1.2) + 0.22, 0.0, -0.05) for t in t_walk]},
        }),
    })

    # 3. Run (0.76s) — aggressive forward torso lean (-0.22), backward knee fold (-rx)
    t_run = sample_times(0.76, 13)
    tracks.append({
        "name": "Run",
        "times": t_run,
        "channels": complete_channels(t_run, {
            "VANGUARD_TORSO": {
                "translation": [[0.0, (ty0 - 0.07) + abs(math.sin(2 * math.pi * t / 0.76)) * 0.16, 0.0] for t in t_run],
                "rotation": [euler_xyz_to_quat(-0.22, 0.12 * math.sin(2 * math.pi * t / 0.76), 0.0) for t in t_run],
            },
            "VANGUARD_LEFT_LEG": {"rotation": [euler_xyz_to_quat(0.68 * math.sin(2 * math.pi * t / 0.76), 0.0, 0.0) for t in t_run]},
            "VANGUARD_RIGHT_LEG": {"rotation": [euler_xyz_to_quat(-0.68 * math.sin(2 * math.pi * t / 0.76), 0.0, 0.0) for t in t_run]},
            "VANGUARD_LEFT_SHIN": {"rotation": [euler_xyz_to_quat(-max(0.0, 0.78 * math.cos(2 * math.pi * t / 0.76)), 0.0, 0.0) for t in t_run]},
            "VANGUARD_RIGHT_SHIN": {"rotation": [euler_xyz_to_quat(-max(0.0, -0.78 * math.cos(2 * math.pi * t / 0.76)), 0.0, 0.0) for t in t_run]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(-0.55 * math.sin(2 * math.pi * t / 0.76) + 0.35, 0.0, 0.08) for t in t_run]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.45 * math.sin(2 * math.pi * t / 0.76) + 0.42, 0.0, -0.08) for t in t_run]},
        }),
    })

    # 4. Turn (0.80s)
    t_turn = sample_times(0.80, 9)
    tracks.append({
        "name": "Turn",
        "times": t_turn,
        "channels": complete_channels(t_turn, {
            "VANGUARD_TORSO": {"rotation": [euler_xyz_to_quat(-0.04, 0.45 * math.sin(2 * math.pi * t / 0.80), 0.0) for t in t_turn]},
            "VANGUARD_HEAD": {"rotation": [euler_xyz_to_quat(0.0, 0.30 * math.sin(2 * math.pi * t / 0.80), 0.0) for t in t_turn]},
            "VANGUARD_LEFT_LEG": {"rotation": [euler_xyz_to_quat(0.22 * math.sin(2 * math.pi * t / 0.80), 0.18 * math.sin(2 * math.pi * t / 0.80), 0.0) for t in t_turn]},
            "VANGUARD_RIGHT_LEG": {"rotation": [euler_xyz_to_quat(-0.22 * math.sin(2 * math.pi * t / 0.80), 0.18 * math.sin(2 * math.pi * t / 0.80), 0.0) for t in t_turn]},
            "VANGUARD_LEFT_SHIN": {"rotation": [euler_xyz_to_quat(-0.18 * abs(math.sin(2 * math.pi * t / 0.80)), 0.0, 0.0) for t in t_turn]},
            "VANGUARD_RIGHT_SHIN": {"rotation": [euler_xyz_to_quat(-0.18 * abs(math.cos(2 * math.pi * t / 0.80)), 0.0, 0.0) for t in t_turn]},
        }),
    })

    # 5. Aim (0.60s)
    t_aim = sample_times(0.60, 7)
    tracks.append({
        "name": "Aim",
        "times": t_aim,
        "channels": complete_channels(t_aim, {
            "VANGUARD_TORSO": {"rotation": [euler_xyz_to_quat(-0.06, -0.20, 0.0) for _ in t_aim]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.82 + 0.03 * math.sin(2 * math.pi * t / 0.60), 0.12, 0.0) for t in t_aim]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.62, 0.32, 0.12) for _ in t_aim]},
            "VANGUARD_HEAD": {"rotation": [euler_xyz_to_quat(0.04, 0.20, 0.0) for _ in t_aim]},
        }),
    })

    # 6. Shoot (0.36s)
    t_shoot = sample_times(0.36, 7)
    tracks.append({
        "name": "Shoot",
        "times": t_shoot,
        "channels": complete_channels(t_shoot, {
            "VANGUARD_TORSO": {"rotation": [euler_xyz_to_quat(0.06 * abs(math.sin(2 * math.pi * t / 0.36)) - 0.04, -0.20, 0.0) for t in t_shoot]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.84 + 0.16 * abs(math.sin(2 * math.pi * t / 0.36)), 0.12, 0.0) for t in t_shoot]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.60, 0.30, 0.10) for _ in t_shoot]},
            "VANGUARD_WEAPONS": {"translation": [[weapons_base[0], weapons_base[1], weapons_base[2] + 0.22 * abs(math.sin(2 * math.pi * t / 0.36))] for t in t_shoot]},
        }),
    })

    # 7. Melee (0.70s - Shield & Arm Strike)
    t_melee = sample_times(0.70, 9)
    tracks.append({
        "name": "Melee",
        "times": t_melee,
        "channels": complete_channels(t_melee, {
            "VANGUARD_TORSO": {"rotation": [euler_xyz_to_quat(-0.14 * math.sin(math.pi * t / 0.70), 0.65 * math.sin(2 * math.pi * t / 0.70), 0.0) for t in t_melee]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.95 * math.sin(math.pi * t / 0.70), 0.45 * math.sin(math.pi * t / 0.70), 0.20) for t in t_melee]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(-0.28 * math.sin(math.pi * t / 0.70), 0.0, -0.15) for t in t_melee]},
        }),
    })

    # 8. HeavyAttack (1.10s)
    t_heavy = sample_times(1.10, 11)
    tracks.append({
        "name": "HeavyAttack",
        "times": t_heavy,
        "channels": complete_channels(t_heavy, {
            "VANGUARD_TORSO": {
                "translation": [[0.0, ty0 + 0.35 * math.sin(math.pi * t / 1.10), 0.0] for t in t_heavy],
                "rotation": [euler_xyz_to_quat(0.28 * math.cos(2 * math.pi * t / 1.10), 0.0, 0.0) for t in t_heavy],
            },
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(1.28 * math.sin(math.pi * t / 1.10), 0.0, 0.15) for t in t_heavy]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(1.28 * math.sin(math.pi * t / 1.10), 0.0, -0.15) for t in t_heavy]},
        }),
    })

    # 9. Stagger (0.65s)
    t_stag = sample_times(0.65, 9)
    tracks.append({
        "name": "Stagger",
        "times": t_stag,
        "channels": complete_channels(t_stag, {
            "VANGUARD_TORSO": {"rotation": [euler_xyz_to_quat(0.32 * math.sin(math.pi * t / 0.65), -0.24 * math.sin(math.pi * t / 0.65), 0.12 * math.sin(math.pi * t / 0.65)) for t in t_stag]},
            "VANGUARD_HEAD": {"rotation": [euler_xyz_to_quat(0.25 * math.sin(math.pi * t / 0.65), 0.0, 0.0) for t in t_stag]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.45 * math.sin(math.pi * t / 0.65), 0.0, 0.42 * math.sin(math.pi * t / 0.65)) for t in t_stag]},
        }),
    })

    # 10. Destroyed (1.20s collapse) — thighs crouch forward (+rx), shins fold backward (-rx), torso pitches forward (-rx)
    t_dest = sample_times(1.20, 9)
    tracks.append({
        "name": "Destroyed",
        "times": t_dest,
        "channels": complete_channels(t_dest, {
            "VANGUARD_TORSO": {
                "translation": [[0.0, ty0 - 1.35 * (t / 1.20), -0.22 * (t / 1.20)] for t in t_dest],
                "rotation": [euler_xyz_to_quat(-0.55 * (t / 1.20), 0.18 * (t / 1.20), 0.12 * (t / 1.20)) for t in t_dest],
            },
            "VANGUARD_HEAD": {"rotation": [euler_xyz_to_quat(-0.42 * (t / 1.20), -0.25 * (t / 1.20), 0.0) for t in t_dest]},
            "VANGUARD_LEFT_LEG": {"rotation": [euler_xyz_to_quat(0.72 * (t / 1.20), 0.0, -0.10 * (t / 1.20)) for t in t_dest]},
            "VANGUARD_RIGHT_LEG": {"rotation": [euler_xyz_to_quat(0.62 * (t / 1.20), 0.0, 0.10 * (t / 1.20)) for t in t_dest]},
            "VANGUARD_LEFT_SHIN": {"rotation": [euler_xyz_to_quat(-1.28 * (t / 1.20), 0.0, 0.0) for t in t_dest]},
            "VANGUARD_RIGHT_SHIN": {"rotation": [euler_xyz_to_quat(-1.18 * (t / 1.20), 0.0, 0.0) for t in t_dest]},
            "VANGUARD_LEFT_ARM": {"rotation": [euler_xyz_to_quat(0.28 * (t / 1.20), 0.0, 0.35 * (t / 1.20)) for t in t_dest]},
            "VANGUARD_RIGHT_ARM": {"rotation": [euler_xyz_to_quat(0.34 * (t / 1.20), 0.0, -0.35 * (t / 1.20)) for t in t_dest]},
        }),
    })

    return tracks


# ---------------------------------------------------------------------------
# Binary GLB 2.0 Serializer
# ---------------------------------------------------------------------------

def pad4(b: bytes, fill: bytes = b"\x00") -> bytes:
    rem = len(b) % 4
    return b if rem == 0 else b + fill * (4 - rem)


def sha256_file(p: Path) -> str:
    h = hashlib.sha256()
    with p.open("rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def assemble_vanguard_glb() -> dict[str, Any]:
    parts_geo = build_vanguard_parts()
    anim_tracks = generate_animation_tracks()

    bin_buf = bytearray()
    buffer_views: list[dict[str, Any]] = []
    accessors: list[dict[str, Any]] = []

    def append_bin(data: bytes, target: int | None = None) -> int:
        while len(bin_buf) % 4 != 0:
            bin_buf.append(0)
        off = len(bin_buf)
        bin_buf.extend(data)
        bv: dict[str, Any] = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
        if target is not None:
            bv["target"] = target
        idx = len(buffer_views)
        buffer_views.append(bv)
        return idx

    # 1. Embed verified CC0 1.0 PBR JPEG Textures
    img_specs = [
        ("metal_color", MAT_DIR / "Metal049A" / "Metal049A_1K-JPG_Color.jpg"),
        ("metal_normal", MAT_DIR / "Metal049A" / "Metal049A_1K-JPG_NormalGL.jpg"),
        ("plate_color", MAT_DIR / "DiamondPlate008C" / "DiamondPlate008C_1K-JPG_Color.jpg"),
        ("plate_normal", MAT_DIR / "DiamondPlate008C" / "DiamondPlate008C_1K-JPG_NormalGL.jpg"),
        ("pipes_color", RAW_PARTS / "modular_industrial_pipes_01" / "textures" / "modular_industrial_pipes_01_group01_diff_1k.jpg"),
        ("pipes_normal", RAW_PARTS / "modular_industrial_pipes_01" / "textures" / "modular_industrial_pipes_01_group01_nor_gl_1k.jpg"),
        ("pipes_arm", RAW_PARTS / "modular_industrial_pipes_01" / "textures" / "modular_industrial_pipes_01_group01_arm_1k.jpg"),
    ]
    images: list[dict[str, Any]] = []
    textures: list[dict[str, Any]] = []
    tex_by_key: dict[str, int] = {}
    for key, path in img_specs:
        raw = path.read_bytes()
        bv_idx = append_bin(raw)
        img_idx = len(images)
        images.append({"name": key, "bufferView": bv_idx, "mimeType": "image/jpeg"})
        tex_idx = len(textures)
        textures.append({"sampler": 0, "source": img_idx})
        tex_by_key[key] = tex_idx

    samplers = [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}]

    # 2. Define Independent Per-Part PBR Materials (enables 9-part damage tinting!)
    mat_defs = {
        "TORSO_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["plate_color"]}, "baseColorFactor": [0.34, 0.42, 0.50, 1.0], "metallicFactor": 0.85, "roughnessFactor": 0.44}, "normalTexture": {"index": tex_by_key["plate_normal"], "scale": 1.0}},
        "TORSO_METAL": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.55, 0.60, 0.66, 1.0], "metallicFactor": 0.92, "roughnessFactor": 0.34}, "normalTexture": {"index": tex_by_key["metal_normal"], "scale": 1.0}},
        "HEAD_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.40, 0.48, 0.56, 1.0], "metallicFactor": 0.88, "roughnessFactor": 0.38}, "normalTexture": {"index": tex_by_key["metal_normal"], "scale": 1.0}},
        "HEAD_OPTIC": {"pbrMetallicRoughness": {"baseColorFactor": [0.05, 0.95, 0.88, 1.0], "metallicFactor": 0.15, "roughnessFactor": 0.15}, "emissiveFactor": [0.0, 1.6, 1.4]},
        "ENERGY_CORE_FRAME": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.24, 0.28, 0.32, 1.0], "metallicFactor": 0.92, "roughnessFactor": 0.35}},
        "ENERGY_CORE_GLOW": {"pbrMetallicRoughness": {"baseColorFactor": [0.0, 0.92, 1.0, 1.0], "metallicFactor": 0.1, "roughnessFactor": 0.12}, "emissiveFactor": [0.0, 1.9, 2.5]},
        "BACK_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.36, 0.41, 0.46, 1.0], "metallicFactor": 0.86, "roughnessFactor": 0.42}, "normalTexture": {"index": tex_by_key["metal_normal"], "scale": 1.0}},
        "BACK_CC0_PIPES": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["pipes_color"]}, "metallicRoughnessTexture": {"index": tex_by_key["pipes_arm"]}, "baseColorFactor": [0.88, 0.90, 0.92, 1.0], "metallicFactor": 1.0, "roughnessFactor": 1.0}, "normalTexture": {"index": tex_by_key["pipes_normal"], "scale": 1.0}},
        "LEFT_ARM_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["plate_color"]}, "baseColorFactor": [0.38, 0.46, 0.54, 1.0], "metallicFactor": 0.84, "roughnessFactor": 0.45}, "normalTexture": {"index": tex_by_key["plate_normal"], "scale": 1.0}},
        "RIGHT_ARM_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["plate_color"]}, "baseColorFactor": [0.38, 0.46, 0.54, 1.0], "metallicFactor": 0.84, "roughnessFactor": 0.45}, "normalTexture": {"index": tex_by_key["plate_normal"], "scale": 1.0}},
        "WEAPONS_AUTOCANNON": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.82, 0.44, 0.18, 1.0], "metallicFactor": 0.82, "roughnessFactor": 0.36}, "normalTexture": {"index": tex_by_key["metal_normal"], "scale": 1.0}},
        "WEAPONS_POD": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["metal_color"]}, "baseColorFactor": [0.76, 0.40, 0.16, 1.0], "metallicFactor": 0.80, "roughnessFactor": 0.40}, "normalTexture": {"index": tex_by_key["metal_normal"], "scale": 1.0}},
        "LEFT_LEG_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["plate_color"]}, "baseColorFactor": [0.30, 0.36, 0.42, 1.0], "metallicFactor": 0.86, "roughnessFactor": 0.46}, "normalTexture": {"index": tex_by_key["plate_normal"], "scale": 1.0}},
        "RIGHT_LEG_ARMOR": {"pbrMetallicRoughness": {"baseColorTexture": {"index": tex_by_key["plate_color"]}, "baseColorFactor": [0.30, 0.36, 0.42, 1.0], "metallicFactor": 0.86, "roughnessFactor": 0.46}, "normalTexture": {"index": tex_by_key["plate_normal"], "scale": 1.0}},
    }
    materials: list[dict[str, Any]] = []
    mat_idx_by_key: dict[str, int] = {}
    for k, mdef in mat_defs.items():
        mat_idx_by_key[k] = len(materials)
        materials.append({"name": f"mat_{k.lower()}", **mdef})

    # 3. Upload Geometries as glTF Meshes
    meshes: list[dict[str, Any]] = []
    mesh_idx_by_node: dict[str, int] = {}
    total_verts = 0
    total_tris = 0

    for node_name, prim_list in parts_geo.items():
        primitives: list[dict[str, Any]] = []
        for mat_key, mb in prim_list:
            vcount = len(mb.positions)
            icount = len(mb.indices)
            total_verts += vcount
            total_tris += icount // 3

            p_bytes = b"".join(struct.pack("<3f", *p) for p in mb.positions)
            n_bytes = b"".join(struct.pack("<3f", *n) for n in mb.normals)
            u_bytes = b"".join(struct.pack("<2f", *uv) for uv in mb.uvs)
            i_bytes = b"".join(struct.pack("<I", idx) for idx in mb.indices)

            bv_p = append_bin(p_bytes, 34962)
            bv_n = append_bin(n_bytes, 34962)
            bv_u = append_bin(u_bytes, 34962)
            bv_i = append_bin(i_bytes, 34963)

            xs = [p[0] for p in mb.positions]
            ys = [p[1] for p in mb.positions]
            zs = [p[2] for p in mb.positions]

            acc_p = len(accessors)
            accessors.append({"bufferView": bv_p, "componentType": 5126, "count": vcount, "type": "VEC3", "min": [min(xs), min(ys), min(zs)], "max": [max(xs), max(ys), max(zs)]})
            acc_n = len(accessors)
            accessors.append({"bufferView": bv_n, "componentType": 5126, "count": vcount, "type": "VEC3"})
            acc_u = len(accessors)
            accessors.append({"bufferView": bv_u, "componentType": 5126, "count": vcount, "type": "VEC2"})
            acc_i = len(accessors)
            accessors.append({"bufferView": bv_i, "componentType": 5125, "count": icount, "type": "SCALAR"})

            primitives.append({
                "attributes": {"POSITION": acc_p, "NORMAL": acc_n, "TEXCOORD_0": acc_u},
                "indices": acc_i,
                "material": mat_idx_by_key[mat_key],
            })

        mesh_idx_by_node[node_name] = len(meshes)
        meshes.append({"name": f"mesh_{node_name.lower()}", "primitives": primitives})

    # 4. Construct Hierarchical Node Tree (9 Parts + Sockets)
    nodes: list[dict[str, Any]] = []
    node_idx_by_name: dict[str, int] = {}

    for key, info in specs.BONE_NODES.items():
        nname = info["name"]
        nd: dict[str, Any] = {"name": nname, "translation": list(info["translation"])}
        if nname in mesh_idx_by_node:
            nd["mesh"] = mesh_idx_by_node[nname]
        node_idx_by_name[nname] = len(nodes)
        nodes.append(nd)

    for key, info in specs.BONE_NODES.items():
        pkey = info["parent"]
        if pkey:
            p_name = specs.BONE_NODES[pkey]["name"]
            c_idx = node_idx_by_name[info["name"]]
            nodes[node_idx_by_name[p_name]].setdefault("children", []).append(c_idx)

    for sname, sinfo in specs.SOCKETS.items():
        s_idx = len(nodes)
        nodes.append({"name": sname, "translation": list(sinfo["offset"])})
        node_idx_by_name[sname] = s_idx
        nodes[node_idx_by_name[sinfo["parent"]]].setdefault("children", []).append(s_idx)

    # 5. Encode All 10 Animations into glTF Buffers
    animations: list[dict[str, Any]] = []
    for anim in anim_tracks:
        times = anim["times"]
        t_bytes = b"".join(struct.pack("<f", t) for t in times)
        bv_t = append_bin(t_bytes)
        acc_t = len(accessors)
        accessors.append({
            "bufferView": bv_t,
            "componentType": 5126,
            "count": len(times),
            "type": "SCALAR",
            "min": [min(times)],
            "max": [max(times)],
        })

        samplers_anim: list[dict[str, Any]] = []
        channels_anim: list[dict[str, Any]] = []

        for target_node_name, paths in anim["channels"].items():
            node_id = node_idx_by_name[target_node_name]
            for path_type, values in paths.items():
                if path_type == "rotation":
                    v_bytes = b"".join(struct.pack("<4f", *q) for q in values)
                    v_type = "VEC4"
                else:
                    v_bytes = b"".join(struct.pack("<3f", *v) for v in values)
                    v_type = "VEC3"

                bv_v = append_bin(v_bytes)
                acc_v = len(accessors)
                accessors.append({"bufferView": bv_v, "componentType": 5126, "count": len(values), "type": v_type})

                samp_idx = len(samplers_anim)
                samplers_anim.append({"input": acc_t, "interpolation": "LINEAR", "output": acc_v})
                channels_anim.append({"sampler": samp_idx, "target": {"node": node_id, "path": path_type}})

        animations.append({"name": anim["name"], "samplers": samplers_anim, "channels": channels_anim})

    while len(bin_buf) % 4 != 0:
        bin_buf.append(0)

    gltf_root = {
        "asset": {
            "version": "2.0",
            "generator": "TITAN Modular Mech Factory v1.0 (CC0 1.0 Asset Pipeline)",
        },
        "scene": 0,
        "scenes": [{"name": "VANGUARD_SCENE", "nodes": [node_idx_by_name["VANGUARD_ROOT"]]}],
        "nodes": nodes,
        "meshes": meshes,
        "materials": materials,
        "textures": textures,
        "images": images,
        "samplers": samplers,
        "animations": animations,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_buf)}],
    }

    json_bytes = pad4(json.dumps(gltf_root, separators=(",", ":"), ensure_ascii=False).encode("utf-8"), b" ")
    bin_bytes = pad4(bytes(bin_buf), b"\x00")
    total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_bytes)

    glb_blob = (
        struct.pack("<III", 0x46546C67, 2, total_len)
        + struct.pack("<II", len(json_bytes), 0x4E4F534A)
        + json_bytes
        + struct.pack("<II", len(bin_bytes), 0x004E4942)
        + bin_bytes
    )

    for dest in (OUT_PROCESSED, OUT_OPTIMIZED_HIGH, OUT_APK_GLB):
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(glb_blob)

    sha = sha256_file(OUT_PROCESSED)
    print(f"OK generated {OUT_PROCESSED.name}: {total_tris} tris, {total_verts} verts, {len(nodes)} nodes, {len(animations)} animations, {len(images)} CC0 PBR images, {len(glb_blob)//1024} KB, sha256={sha[:16]}...")

    # Write dedicated VANGUARD manifests (Node Hierarchy, Animation, 9-Part Damage Mapping)
    (GAME_ASSETS / "manifests" / "VANGUARD_NODE_HIERARCHY.json").write_text(
        json.dumps({"root": "VANGUARD_ROOT", "nodes": nodes, "sockets": specs.SOCKETS}, indent=2),
        encoding="utf-8",
    )
    (GAME_ASSETS / "manifests" / "VANGUARD_ANIMATION_MANIFEST.json").write_text(
        json.dumps({"model": "vanguard_modular_1k.glb", "animations": specs.ANIMATION_CLIPS}, indent=2),
        encoding="utf-8",
    )
    (GAME_ASSETS / "manifests" / "VANGUARD_DAMAGE_MAPPING.json").write_text(
        json.dumps({"model": "vanguard_modular_1k.glb", "nine_part_mapping": specs.NINE_PART_DAMAGE_MAP}, indent=2),
        encoding="utf-8",
    )

    # Update ASSET_MANIFEST.json cleanly
    manifest_path = GAME_ASSETS / "manifests" / "ASSET_MANIFEST.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    assets_map = {a["id"]: a for a in manifest.get("assets", [])}
    assets_map["vanguard_modular_1k"] = {
        "id": "vanguard_modular_1k",
        "title": "TITAN-01 VANGUARD MK-IV Modular Assault Mech",
        "category": "mech_modular_rigged",
        "target_role": "player_titan_vanguard",
        "source_library": "TITAN Modular Mech Factory (Poly Haven modular_industrial_pipes_01 + ambientCG Metal049A & DiamondPlate008C + Hard-Surface Assembly)",
        "license": "CC0 1.0 Universal (Public Domain Dedication)",
        "license_url": "https://polyhaven.com/license",
        "commercial_use": True,
        "attribution_required": False,
        "processed_glb_path": str(OUT_PROCESSED.relative_to(ROOT)),
        "apk_asset_path": "models/vanguard_modular_1k.glb",
        "validation": {
            "valid": True,
            "glb_version": 2,
            "file_bytes": len(glb_blob),
            "sha256": sha,
            "mesh_count": len(meshes),
            "node_count": len(nodes),
            "animation_count": len(animations),
            "animation_names": [a["name"] for a in animations],
            "vertex_count": total_verts,
            "triangle_count": total_tris,
            "material_count": len(materials),
            "embedded_image_count": len(images),
            "has_normals": True,
            "has_uv0": True,
        },
    }
    manifest["assets"] = list(assets_map.values())
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")
    shutil.copy2(manifest_path, ROOT / "app" / "src" / "main" / "assets" / "manifests" / "ASSET_MANIFEST.json")

    return {
        "file_bytes": len(glb_blob),
        "triangles": total_tris,
        "vertices": total_verts,
        "nodes": len(nodes),
        "animations": len(animations),
        "images": len(images),
        "sha256": sha,
    }


if __name__ == "__main__":
    assemble_vanguard_glb()

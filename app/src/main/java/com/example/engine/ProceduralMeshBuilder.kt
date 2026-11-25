package com.example.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Vertex layout: [x, y, z, nx, ny, nz, r, g, b, emissive] -> 10 floats per vertex (40 bytes)
 */
class MeshData(val vertices: FloatArray) {
    val vertexCount: Int get() = vertices.size / 10

    fun toFloatBuffer(): FloatBuffer {
        return ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }
    }
}

object ProceduralMeshBuilder {

    fun buildBox(
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        emissive: Float = 0f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        offsetZ: Float = 0f
    ): FloatArray {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val out = ArrayList<Float>(36 * 10)

        fun addTri(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            fun push(x: Float, y: Float, z: Float) {
                out.add(x + offsetX)
                out.add(y + offsetY)
                out.add(z + offsetZ)
                out.add(nx)
                out.add(ny)
                out.add(nz)
                out.add(r)
                out.add(g)
                out.add(b)
                out.add(emissive)
            }
            push(x1, y1, z1)
            push(x2, y2, z2)
            push(x3, y3, z3)
        }

        fun addQuad(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            x4: Float, y4: Float, z4: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz)
            addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, nx, ny, nz)
        }

        // Front (+Z)
        addQuad(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f)
        // Left (-X)
        addQuad(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f)
        // Right (+X)
        addQuad(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f)
        // Top (+Y)
        addQuad(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f)

        return out.toFloatArray()
    }

    fun combine(vararg parts: FloatArray): MeshData {
        val total = parts.sumOf { it.size }
        val result = FloatArray(total)
        var cursor = 0
        for (p in parts) {
            p.copyInto(result, cursor)
            cursor += p.size
        }
        return MeshData(result)
    }

    fun buildGroundGrid(halfExtent: Float = 85f, tileSize: Float = 10f): MeshData {
        val list = ArrayList<Float>()
        val steps = (halfExtent * 2f / tileSize).toInt()
        for (ix in 0 until steps) {
            for (iz in 0 until steps) {
                val x0 = -halfExtent + ix * tileSize
                val z0 = -halfExtent + iz * tileSize
                val checker = (ix + iz) % 2 == 0
                val r = if (checker) 0.09f else 0.12f
                val g = if (checker) 0.11f else 0.14f
                val b = if (checker) 0.14f else 0.18f
                val tile = buildBox(tileSize - 0.12f, 0.2f, tileSize - 0.12f, r, g, b, 0f, x0 + tileSize * 0.5f, -0.1f, z0 + tileSize * 0.5f)
                for (f in tile) list.add(f)
            }
        }
        return MeshData(list.toFloatArray())
    }

    fun buildStylizedArmoredTorso(
        r: Float,
        g: Float,
        b: Float,
        accentR: Float,
        accentG: Float,
        accentB: Float,
        style: Int,
        chassisCode: String = "VANGUARD"
    ): MeshData {
        val coreChest = buildBox(1.9f, 1.8f, 1.3f, r, g, b, 0f, 0f, 0f, 0f)
        val upperCollar = buildBox(2.3f, 0.5f, 1.45f, r * 0.85f, g * 0.85f, b * 0.85f, 0f, 0f, 0.78f, 0.05f)
        val reactorSlit = buildBox(0.65f, 0.65f, 0.18f, accentR, accentG, accentB, 1.0f, 0f, 0.1f, 0.68f)
        val armorLayer = when (style) {
            2 -> buildBox(2.55f, 0.4f, 0.9f, accentR * 0.8f, accentG * 0.8f, accentB * 0.8f, 0.25f, 0f, 0.4f, -0.3f)
            else -> buildBox(1.3f, 1.1f, 0.35f, r * 1.15f, g * 1.15f, b * 1.15f, 0f, 0f, 0.2f, 0.62f)
        }
        val silhouetteExtra = when (chassisCode) {
            "PHANTOM" -> combine(
                buildBox(0.25f, 1.5f, 1.4f, accentR, accentG, accentB, 0.65f, -1.25f, 0.8f, -0.75f),
                buildBox(0.25f, 1.5f, 1.4f, accentR, accentG, accentB, 0.65f, 1.25f, 0.8f, -0.75f)
            ).vertices
            "ARTILLERY" -> combine(
                buildBox(0.75f, 0.75f, 2.2f, r * 0.9f, g * 0.9f, b * 0.9f, 0f, -1.1f, 1.25f, 0.25f),
                buildBox(0.75f, 0.75f, 2.2f, r * 0.9f, g * 0.9f, b * 0.9f, 0f, 1.1f, 1.25f, 0.25f)
            ).vertices
            "BERSERKER" -> combine(
                buildBox(0.55f, 0.95f, 0.55f, accentR, accentG, accentB, 0.8f, -1.3f, 1.2f, 0f),
                buildBox(0.55f, 0.95f, 0.55f, accentR, accentG, accentB, 0.8f, 1.3f, 1.2f, 0f)
            ).vertices
            "GUARDIAN" -> combine(
                buildBox(0.45f, 2.1f, 1.3f, accentR * 0.8f, accentG * 0.8f, accentB * 0.8f, 0.35f, -1.45f, 0.4f, 0.2f),
                buildBox(0.45f, 2.1f, 1.3f, accentR * 0.8f, accentG * 0.8f, accentB * 0.8f, 0.35f, 1.45f, 0.4f, 0.2f)
            ).vertices
            else -> buildBox(2.5f, 0.45f, 0.65f, accentR * 0.7f, accentG * 0.7f, accentB * 0.7f, 0.2f, 0f, 1.0f, 0.1f)
        }
        return combine(coreChest, upperCollar, reactorSlit, armorLayer, silhouetteExtra)
    }

    fun buildHeadUnit(r: Float, g: Float, b: Float, visorR: Float, visorG: Float, visorB: Float, hasAntenna: Boolean): MeshData {
        val skull = buildBox(0.85f, 0.75f, 0.9f, r, g, b, 0f, 0f, 0.35f, 0f)
        val visor = buildBox(0.72f, 0.22f, 0.16f, visorR, visorG, visorB, 1.0f, 0f, 0.38f, 0.45f)
        return if (hasAntenna) {
            val fin = buildBox(0.12f, 0.55f, 0.28f, visorR, visorG, visorB, 0.4f, 0.36f, 0.82f, -0.1f)
            combine(skull, visor, fin)
        } else {
            combine(skull, visor)
        }
    }

    fun buildArmUnit(r: Float, g: Float, b: Float, accentR: Float, accentG: Float, accentB: Float, style: Int): MeshData {
        val shoulder = buildBox(0.85f, 0.75f, 0.9f, r * 1.1f, g * 1.1f, b * 1.1f, 0f, 0f, 0.15f, 0f)
        val forearm = buildBox(0.55f, 1.25f, 0.58f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, 0f, -0.75f, 0.12f)
        return when (style) {
            3 -> combine(
                // Alien Plasma Lance
                buildBox(0.32f, 0.36f, 2.2f, 0.22f, 0.16f, 0.34f, 0.1f, 0f, -1.1f, 0.85f),
                buildBox(0.16f, 0.18f, 2.35f, 0.72f, 0.30f, 1.0f, 1.0f, 0f, -1.1f, 0.92f)
            )
            2 -> combine(
                // Thermal Vibro Blade / Heavy Gauntlet
                buildBox(0.62f, 0.65f, 1.1f, r * 0.9f, g * 0.9f, b * 0.9f, 0f, 0f, -1.25f, 0.35f),
                buildBox(0.14f, 0.22f, 1.6f, accentR, accentG, accentB, 0.9f, 0f, -1.25f, 1.05f)
            )
            else -> combine(
                // 30mm Autocannon
                buildBox(0.36f, 0.38f, 1.75f, 0.24f, 0.27f, 0.31f, 0f, 0f, -1.05f, 0.75f),
                buildBox(0.18f, 0.18f, 0.3f, accentR, accentG, accentB, 0.9f, 0f, -1.05f, 1.65f)
            )
        }.let { weapon ->
            combine(shoulder, forearm, weapon.vertices)
        }
    }

    fun buildLegUnit(r: Float, g: Float, b: Float, jointR: Float, jointG: Float, jointB: Float): MeshData {
        val thigh = buildBox(0.65f, 1.15f, 0.75f, r, g, b, 0f, 0f, -0.55f, 0f)
        val knee = buildBox(0.45f, 0.35f, 0.55f, jointR, jointG, jointB, 0.3f, 0f, -1.15f, 0.14f)
        val shin = buildBox(0.58f, 1.25f, 0.68f, r * 0.85f, g * 0.85f, b * 0.85f, 0f, 0f, -1.85f, -0.06f)
        val foot = buildBox(0.78f, 0.32f, 1.15f, 0.18f, 0.21f, 0.26f, 0f, 0f, -2.55f, 0.18f)
        return combine(thigh, knee, shin, foot)
    }

    fun buildBackSystem(style: Int, accentR: Float, accentG: Float, accentB: Float): MeshData {
        return if (style == 3) {
            // Missile Pod
            combine(
                buildBox(1.55f, 0.85f, 0.7f, 0.28f, 0.31f, 0.36f, 0f, 0f, 0.55f, -0.8f),
                buildBox(0.45f, 0.45f, 0.2f, accentR, accentG, accentB, 0.85f, -0.45f, 0.65f, -0.45f),
                buildBox(0.45f, 0.45f, 0.2f, accentR, accentG, accentB, 0.85f, 0.45f, 0.65f, -0.45f)
            )
        } else {
            // Jump Thruster Pack
            combine(
                buildBox(1.1f, 1.0f, 0.55f, 0.22f, 0.26f, 0.32f, 0f, 0f, 0.1f, -0.78f),
                buildBox(0.28f, 0.45f, 0.28f, 0.0f, 0.9f, 1.0f, 1.0f, -0.35f, -0.35f, -0.88f),
                buildBox(0.28f, 0.45f, 0.28f, 0.0f, 0.9f, 1.0f, 1.0f, 0.35f, -0.35f, -0.88f)
            )
        }
    }

    fun buildHumanFigure(): MeshData {
        val legs = combine(
            buildBox(0.24f, 0.82f, 0.24f, 0.20f, 0.24f, 0.30f, 0f, -0.15f, 0.41f, 0f),
            buildBox(0.24f, 0.82f, 0.24f, 0.20f, 0.24f, 0.30f, 0f, 0.15f, 0.41f, 0f)
        )
        val torso = buildBox(0.56f, 0.72f, 0.34f, 0.85f, 0.45f, 0.16f, 0f, 0f, 1.18f, 0f)
        val backpack = buildBox(0.36f, 0.50f, 0.22f, 0.18f, 0.22f, 0.28f, 0.15f, 0f, 1.20f, -0.24f)
        val helmet = buildBox(0.34f, 0.34f, 0.34f, 0.78f, 0.83f, 0.90f, 0f, 0f, 1.74f, 0f)
        val visor = buildBox(0.28f, 0.12f, 0.08f, 0.0f, 0.90f, 1.0f, 1.0f, 0f, 1.75f, 0.16f)
        return combine(legs.vertices, torso, backpack, helmet, visor)
    }

    fun buildUnitCube(r: Float, g: Float, b: Float, emissive: Float = 0f): MeshData {
        return MeshData(buildBox(1f, 1f, 1f, r, g, b, emissive))
    }
}

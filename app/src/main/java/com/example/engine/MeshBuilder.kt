package com.example.engine

import android.opengl.GLES20
import com.example.data.CarBodyStyle
import com.example.data.SpoilerStyle
import com.example.data.WheelStyle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    val buffer: FloatBuffer,
    val vertexCount: Int,
    val strideFloats: Int,
    val hasColor: Boolean,
    val hasUv: Boolean
) {
    private var vboId: Int = 0

    fun ensureUploaded(): Int {
        if (vboId == 0) {
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            vboId = ids[0]
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            buffer.position(0)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                vertexCount * strideFloats * 4,
                buffer,
                GLES20.GL_STATIC_DRAW
            )
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
        return vboId
    }

    fun release() {
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }
}

class MeshDataBuilder(private val useColor: Boolean, private val useUv: Boolean) {
    private val data = ArrayList<Float>(4096)
    val stride = 3 + 3 + (if (useColor) 3 else 0) + (if (useUv) 2 else 0)

    fun addTri(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        ua: Float = 0f, va: Float = 0f,
        ub: Float = 1f, vb: Float = 0f,
        uc: Float = 1f, vc: Float = 1f
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        push(ax, ay, az, nx, ny, nz, r, g, b, ua, va)
        push(bx, by, bz, nx, ny, nz, r, g, b, ub, vb)
        push(cx, cy, cz, nx, ny, nz, r, g, b, uc, vc)
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f
    ) {
        addTri(ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b, u0, v1, u1, v1, u1, v0)
        addTri(ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b, u0, v1, u1, v0, u0, v0)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScaleX: Float = 1f, uvScaleY: Float = 1f,
        includeBottom: Boolean = false
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z Front
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, 0f, 0f, uvScaleX, uvScaleY)
        // -Z Back
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, 0f, 0f, uvScaleX, uvScaleY)
        // +X Right
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, 0f, 0f, uvScaleX, uvScaleY)
        // -X Left
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, 0f, 0f, uvScaleX, uvScaleY)
        // +Y Top
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, 0f, 0f, uvScaleX, uvScaleX)
        if (includeBottom) {
            addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, 0f, 0f, uvScaleX, uvScaleX)
        }
    }

    /** Tapered prism useful for sleek automotive hoods, cabins, and diffusers */
    fun addFrustumBox(
        y0: Float, y1: Float,
        x0Back: Float, x0Front: Float, z0Back: Float, z0Front: Float,
        x1Back: Float, x1Front: Float, z1Back: Float, z1Front: Float,
        r: Float, g: Float, b: Float
    ) {
        // Front (+Z)
        addQuad(-x0Front, y0, z0Front, x0Front, y0, z0Front, x1Front, y1, z1Front, -x1Front, y1, z1Front, r, g, b)
        // Back (-Z)
        addQuad(x0Back, y0, z0Back, -x0Back, y0, z0Back, -x1Back, y1, z1Back, x1Back, y1, z1Back, r, g, b)
        // Right (+X)
        addQuad(x0Front, y0, z0Front, x0Back, y0, z0Back, x1Back, y1, z1Back, x1Front, y1, z1Front, r, g, b)
        // Left (-X)
        addQuad(-x0Back, y0, z0Back, -x0Front, y0, z0Front, -x1Front, y1, z1Front, -x1Back, y1, z1Back, r, g, b)
        // Top (+Y)
        addQuad(-x1Front, y1, z1Front, x1Front, y1, z1Front, x1Back, y1, z1Back, -x1Back, y1, z1Back, r, g, b)
    }

    fun addCylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float,
        segments: Int, r: Float, g: Float, b: Float,
        capTop: Boolean = true,
        uvScaleX: Float = 1f, uvScaleY: Float = 1f
    ) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val u0 = (i.toFloat() / segments) * uvScaleX
            val u1 = ((i + 1).toFloat() / segments) * uvScaleX
            addQuad(
                cx + c0 * radiusBottom, y0, cz + s0 * radiusBottom,
                cx + c1 * radiusBottom, y0, cz + s1 * radiusBottom,
                cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                r, g, b, u0, 0f, u1, uvScaleY
            )
            if (capTop) {
                addTri(
                    cx, y1, cz,
                    cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                    cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                    r, g, b
                )
            }
        }
    }

    fun addCylinderX(
        x0: Float, x1: Float, cy: Float, cz: Float,
        radius: Float, segments: Int,
        r: Float, g: Float, b: Float,
        capEnds: Boolean = true
    ) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                x0, cy + c0 * radius, cz + s0 * radius,
                x1, cy + c0 * radius, cz + s0 * radius,
                x1, cy + c1 * radius, cz + s1 * radius,
                x0, cy + c1 * radius, cz + s1 * radius,
                r, g, b
            )
            if (capEnds) {
                addTri(
                    x1, cy, cz,
                    x1, cy + c0 * radius, cz + s0 * radius,
                    x1, cy + c1 * radius, cz + s1 * radius,
                    r, g, b
                )
                addTri(
                    x0, cy, cz,
                    x0, cy + c1 * radius, cz + s1 * radius,
                    x0, cy + c0 * radius, cz + s0 * radius,
                    r, g, b
                )
            }
        }
    }

    private fun push(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        u: Float, v: Float
    ) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        if (useColor) {
            data.add(r); data.add(g); data.add(b)
        }
        if (useUv) {
            data.add(u); data.add(v)
        }
    }

    fun build(): GlMesh {
        val arr = FloatArray(data.size)
        for (i in data.indices) arr[i] = data[i]
        val buf = ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(arr)
        buf.position(0)
        return GlMesh(buf, arr.size / stride, stride, useColor, useUv)
    }
}

object MeshFactory {

    /**
     * Builds a sculpted mini luxury supercar separated into:
     *  - bodyMesh (receives metallic paint override color)
     *  - trimMesh (carbon splitters, interior glass, grilles, diffuser)
     *  - headLightMesh (emissive LED headlights)
     *  - tailLightMesh (emissive brake/tail bar)
     */
    data class CarMeshBundle(
        val body: GlMesh,
        val trim: GlMesh,
        val headlights: GlMesh,
        val taillights: GlMesh
    ) {
        fun release() {
            body.release(); trim.release(); headlights.release(); taillights.release()
        }
    }

    fun buildCar(style: CarBodyStyle): CarMeshBundle {
        val body = MeshDataBuilder(useColor = true, useUv = false)
        val trim = MeshDataBuilder(useColor = true, useUv = false)
        val head = MeshDataBuilder(useColor = true, useUv = false)
        val tail = MeshDataBuilder(useColor = true, useUv = false)

        // Proportions: car faces +Z, width X (-1..+1), height Y (0..1.35)
        val halfW = when (style) {
            CarBodyStyle.HYPER_W16 -> 0.99f
            CarBodyStyle.WEDGE_V12 -> 0.98f
            CarBodyStyle.AERO_SCUDERIA -> 0.95f
            CarBodyStyle.GT_LONG_NOSE -> 0.93f
            CarBodyStyle.COUPE_SPORT -> 0.90f
        }
        val frontZ = when (style) {
            CarBodyStyle.GT_LONG_NOSE -> 2.15f
            CarBodyStyle.HYPER_W16 -> 2.08f
            else -> 2.00f
        }
        val backZ = -1.96f
        val roofTop = when (style) {
            CarBodyStyle.WEDGE_V12 -> 1.07f
            CarBodyStyle.HYPER_W16 -> 1.11f
            CarBodyStyle.AERO_SCUDERIA -> 1.09f
            CarBodyStyle.GT_LONG_NOSE -> 1.16f
            CarBodyStyle.COUPE_SPORT -> 1.22f
        }
        val beltY = 0.72f
        val cabinFrontZ = when (style) {
            CarBodyStyle.GT_LONG_NOSE -> 0.48f
            CarBodyStyle.WEDGE_V12 -> 1.02f
            CarBodyStyle.HYPER_W16 -> 0.88f
            else -> 0.75f
        }
        val cabinBackZ = when (style) {
            CarBodyStyle.GT_LONG_NOSE -> -1.48f
            CarBodyStyle.COUPE_SPORT -> -1.35f
            else -> -1.10f
        }

        // Lower chassis body skirt & sculpted side panels
        body.addFrustumBox(
            0.26f, beltY,
            halfW, halfW * 0.97f, backZ, frontZ,
            halfW * 0.94f, halfW * 0.89f, backZ + 0.08f, frontZ - 0.14f,
            1f, 1f, 1f
        )

        // Sculpted nose cone rake (sloping hood down into splitter)
        val noseTipY = when (style) {
            CarBodyStyle.WEDGE_V12 -> 0.56f
            CarBodyStyle.AERO_SCUDERIA -> 0.58f
            else -> 0.62f
        }
        body.addFrustumBox(
            0.30f, noseTipY,
            halfW * 0.90f, halfW * 0.85f, frontZ - 0.55f, frontZ + 0.08f,
            halfW * 0.84f, halfW * 0.72f, frontZ - 0.50f, frontZ - 0.04f,
            1f, 1f, 1f
        )

        // Wide muscular rear haunches (signature supercar hips!)
        body.addBox(-halfW * 0.74f, 0.58f, -1.16f, 0.48f, 0.42f, 1.32f, 1f, 1f, 1f)
        body.addBox(halfW * 0.74f, 0.58f, -1.16f, 0.48f, 0.42f, 1.32f, 1f, 1f, 1f)

        // Muscular front fenders
        body.addBox(-halfW * 0.74f, 0.54f, 1.24f, 0.44f, 0.36f, 1.18f, 1f, 1f, 1f)
        body.addBox(halfW * 0.74f, 0.54f, 1.24f, 0.44f, 0.36f, 1.18f, 1f, 1f, 1f)

        // Cabin canopy (painted roof cap + tinted glass surround)
        trim.addFrustumBox(
            beltY - 0.02f, roofTop - 0.04f,
            halfW * 0.82f, halfW * 0.78f, cabinBackZ, cabinFrontZ,
            halfW * 0.64f, halfW * 0.61f, cabinBackZ + 0.36f, cabinFrontZ - 0.56f,
            0.09f, 0.13f, 0.20f
        )
        // Painted roof arch cap
        body.addFrustumBox(
            roofTop - 0.05f, roofTop + 0.03f,
            halfW * 0.64f, halfW * 0.61f, cabinBackZ + 0.38f, cabinFrontZ - 0.58f,
            halfW * 0.56f, halfW * 0.54f, cabinBackZ + 0.46f, cabinFrontZ - 0.66f,
            1f, 1f, 1f
        )

        // Side wing mirrors
        body.addBox(-halfW - 0.08f, 0.78f, 0.46f, 0.18f, 0.09f, 0.16f, 1f, 1f, 1f)
        body.addBox(halfW + 0.08f, 0.78f, 0.46f, 0.18f, 0.09f, 0.16f, 1f, 1f, 1f)

        // Style-specific signature details
        when (style) {
            CarBodyStyle.HYPER_W16 -> {
                // Iconic Bugatti C-line side scoop & horseshoe front grille
                trim.addBox(0f, 0.42f, frontZ + 0.09f, 0.68f, 0.28f, 0.06f, 0.07f, 0.08f, 0.10f)
                body.addBox(0f, roofTop + 0.04f, -0.42f, 0.26f, 0.10f, 0.78f, 1f, 1f, 1f)
                trim.addBox(-halfW * 0.91f, 0.56f, -0.18f, 0.14f, 0.34f, 0.66f, 0.06f, 0.07f, 0.09f)
                trim.addBox(halfW * 0.91f, 0.56f, -0.18f, 0.14f, 0.34f, 0.66f, 0.06f, 0.07f, 0.09f)
            }
            CarBodyStyle.WEDGE_V12 -> {
                // Aggressive hexagonal side intakes & engine louver spine
                trim.addBox(-halfW * 0.91f, 0.56f, -0.32f, 0.16f, 0.28f, 0.85f, 0.07f, 0.08f, 0.10f)
                trim.addBox(halfW * 0.91f, 0.56f, -0.32f, 0.16f, 0.28f, 0.85f, 0.07f, 0.08f, 0.10f)
                for (i in 0..3) {
                    trim.addBox(0f, 0.78f - i * 0.015f, -0.95f - i * 0.22f, 0.72f, 0.04f, 0.12f, 0.08f, 0.09f, 0.12f)
                }
            }
            CarBodyStyle.AERO_SCUDERIA -> {
                // Sculpted hood S-duct & side aero blades
                trim.addBox(0f, 0.66f, 1.35f, 0.54f, 0.06f, 0.42f, 0.07f, 0.08f, 0.11f)
                trim.addBox(-halfW * 0.90f, 0.52f, -0.22f, 0.14f, 0.22f, 0.72f, 0.07f, 0.08f, 0.11f)
                trim.addBox(halfW * 0.90f, 0.52f, -0.22f, 0.14f, 0.22f, 0.72f, 0.07f, 0.08f, 0.11f)
            }
            CarBodyStyle.GT_LONG_NOSE -> {
                // Grand touring Panamericana chrome grille & sculpted hood ridges
                trim.addBox(0f, 0.44f, frontZ + 0.08f, 1.12f, 0.28f, 0.06f, 0.14f, 0.16f, 0.20f)
                for (i in -3..3) {
                    trim.addBox(i * 0.14f, 0.44f, frontZ + 0.11f, 0.03f, 0.24f, 0.04f, 0.78f, 0.80f, 0.86f)
                }
            }
            CarBodyStyle.COUPE_SPORT -> {
                // Iconic twin kidney front grilles & hood power dome
                trim.addBox(-0.24f, 0.44f, frontZ + 0.08f, 0.34f, 0.24f, 0.06f, 0.08f, 0.09f, 0.11f)
                trim.addBox(0.24f, 0.44f, frontZ + 0.08f, 0.34f, 0.24f, 0.06f, 0.08f, 0.09f, 0.11f)
                body.addBox(0f, 0.70f, 1.05f, 0.62f, 0.07f, 0.92f, 1f, 1f, 1f)
            }
        }

        // Carbon fiber front splitter, side skirts, rear diffuser & twin/quad exhaust tips
        trim.addBox(0f, 0.22f, frontZ + 0.04f, halfW * 1.98f, 0.06f, 0.28f, 0.08f, 0.09f, 0.11f)
        trim.addBox(-halfW * 0.96f, 0.24f, 0f, 0.12f, 0.07f, 3.0f, 0.08f, 0.09f, 0.11f)
        trim.addBox(halfW * 0.96f, 0.24f, 0f, 0.12f, 0.07f, 3.0f, 0.08f, 0.09f, 0.11f)
        trim.addBox(0f, 0.29f, backZ - 0.03f, halfW * 1.72f, 0.24f, 0.20f, 0.07f, 0.08f, 0.10f)
        // Chrome quad exhaust tips
        for (ex in listOf(-0.48f, -0.34f, 0.34f, 0.48f)) {
            trim.addBox(ex, 0.31f, backZ - 0.11f, 0.09f, 0.09f, 0.14f, 0.74f, 0.77f, 0.82f)
        }

        // Dark recessed wheel wells so tires pop sharply
        for (wx in listOf(-halfW * 0.78f, halfW * 0.78f)) {
            for (wz in listOf(1.24f, -1.24f)) {
                trim.addBox(wx, 0.38f, wz, 0.38f, 0.44f, 0.80f, 0.05f, 0.05f, 0.07f)
            }
        }

        // Signature glowing LED Headlights
        head.addBox(-halfW * 0.64f, 0.56f, frontZ + 0.03f, 0.38f, 0.09f, 0.14f, 0.95f, 0.98f, 1.0f)
        head.addBox(halfW * 0.64f, 0.56f, frontZ + 0.03f, 0.38f, 0.09f, 0.14f, 0.95f, 0.98f, 1.0f)
        // Crisp DRL accent blades
        head.addBox(-halfW * 0.70f, 0.47f, frontZ + 0.04f, 0.22f, 0.04f, 0.12f, 0.76f, 0.93f, 1.0f)
        head.addBox(halfW * 0.70f, 0.47f, frontZ + 0.04f, 0.22f, 0.04f, 0.12f, 0.76f, 0.93f, 1.0f)

        // Full-width or quad signature LED Taillights
        when (style) {
            CarBodyStyle.HYPER_W16, CarBodyStyle.GT_LONG_NOSE -> {
                tail.addBox(0f, 0.62f, backZ - 0.04f, halfW * 1.66f, 0.08f, 0.08f, 1.0f, 0.12f, 0.16f)
            }
            CarBodyStyle.AERO_SCUDERIA -> {
                for (tx in listOf(-0.68f, -0.44f, 0.44f, 0.68f)) {
                    tail.addBox(tx, 0.63f, backZ - 0.04f, 0.16f, 0.14f, 0.08f, 1.0f, 0.12f, 0.15f)
                }
            }
            else -> {
                tail.addBox(-halfW * 0.62f, 0.62f, backZ - 0.04f, 0.46f, 0.10f, 0.08f, 1.0f, 0.12f, 0.16f)
                tail.addBox(halfW * 0.62f, 0.62f, backZ - 0.04f, 0.46f, 0.10f, 0.08f, 1.0f, 0.12f, 0.16f)
            }
        }

        return CarMeshBundle(body.build(), trim.build(), head.build(), tail.build())
    }

    fun buildWheel(style: WheelStyle): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        // Low-profile wide rubber tire (radius 0.34, width 0.28)
        b.addCylinderX(-0.14f, 0.14f, 0f, 0f, 0.34f, 16, 0.09f, 0.09f, 0.11f)
        // Rim lip & spokes by style
        val (rr, rg, rb) = when (style) {
            WheelStyle.MULTI_SPOKE -> Triple(0.84f, 0.86f, 0.90f)
            WheelStyle.GOLD_DISH -> Triple(0.88f, 0.72f, 0.28f)
            WheelStyle.CARBON_FIVE -> Triple(0.24f, 0.26f, 0.31f)
            WheelStyle.AERO_TURBINE -> Triple(0.68f, 0.76f, 0.88f)
        }
        val spokeCount = when (style) {
            WheelStyle.MULTI_SPOKE -> 10
            WheelStyle.GOLD_DISH -> 8
            WheelStyle.CARBON_FIVE -> 5
            WheelStyle.AERO_TURBINE -> 7
        }
        // Inner rim barrel
        b.addCylinderX(-0.145f, 0.145f, 0f, 0f, 0.23f, 14, rr * 0.55f, rg * 0.55f, rb * 0.55f)
        // Outer hub cap
        b.addCylinderX(-0.155f, 0.155f, 0f, 0f, 0.07f, 10, 0.85f, 0.70f, 0.28f)
        // Spokes both sides
        for (i in 0 until spokeCount) {
            val a = (i.toFloat() / spokeCount) * (2f * PI.toFloat())
            val dy = cos(a) * 0.14f
            val dz = sin(a) * 0.14f
            val thick = if (style == WheelStyle.AERO_TURBINE) 0.048f else 0.032f
            b.addBox(0f, dy, dz, 0.305f, thick, thick, rr, rg, rb)
        }
        return b.build()
    }

    fun buildSpoiler(style: SpoilerStyle): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        when (style) {
            SpoilerStyle.NONE -> {
                // Degenerate zero-size invisible triangle so mesh draws cleanly
                b.addTri(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
            }
            SpoilerStyle.CARBON_LIP -> {
                b.addBox(0f, 0.78f, -1.88f, 1.56f, 0.06f, 0.22f, 0.12f, 0.13f, 0.16f)
            }
            SpoilerStyle.GT_WING -> {
                // Twin uprights
                b.addBox(-0.46f, 0.90f, -1.78f, 0.06f, 0.32f, 0.18f, 0.12f, 0.13f, 0.16f)
                b.addBox(0.46f, 0.90f, -1.78f, 0.06f, 0.32f, 0.18f, 0.12f, 0.13f, 0.16f)
                // Main wing blade
                b.addBox(0f, 1.07f, -1.82f, 1.88f, 0.055f, 0.34f, 0.12f, 0.14f, 0.18f)
                // Endplates with champagne highlight
                b.addBox(-0.94f, 1.07f, -1.82f, 0.04f, 0.22f, 0.40f, 0.85f, 0.70f, 0.28f)
                b.addBox(0.94f, 1.07f, -1.82f, 0.04f, 0.22f, 0.40f, 0.85f, 0.70f, 0.28f)
            }
            SpoilerStyle.DUAL_SWAN -> {
                // Swan-neck top mounts
                b.addBox(-0.36f, 0.96f, -1.68f, 0.05f, 0.42f, 0.22f, 0.15f, 0.16f, 0.20f)
                b.addBox(0.36f, 0.96f, -1.68f, 0.05f, 0.42f, 0.22f, 0.15f, 0.16f, 0.20f)
                // Wide twin-element hypercar aero wing
                b.addBox(0f, 1.15f, -1.84f, 2.02f, 0.05f, 0.36f, 0.11f, 0.12f, 0.15f)
                b.addBox(0f, 1.24f, -1.94f, 2.02f, 0.04f, 0.18f, 0.85f, 0.70f, 0.28f)
                b.addBox(-1.01f, 1.17f, -1.86f, 0.05f, 0.30f, 0.46f, 0.12f, 0.14f, 0.18f)
                b.addBox(1.01f, 1.17f, -1.86f, 0.05f, 0.30f, 0.46f, 0.12f, 0.14f, 0.18f)
            }
        }
        return b.build()
    }

    fun buildTexturedBoxUnit(uvX: Float, uvY: Float): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = true)
        b.addBox(0f, 0.5f, 0f, 1f, 1f, 1f, uvScaleX = uvX, uvScaleY = uvY, includeBottom = false)
        return b.build()
    }

    fun buildCylinderTowerUnit(): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = true)
        b.addCylinderY(0f, 0f, 1f, 0f, 0.5f, 0.46f, 16, 1f, 1f, 1f, capTop = true, uvScaleX = 3f, uvScaleY = 4f)
        return b.build()
    }

    fun buildGroundQuad(size: Float, uvRepeat: Float): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = true)
        val h = size * 0.5f
        b.addQuad(-h, 0f, h, h, 0f, h, h, 0f, -h, -h, 0f, -h, u0 = 0f, v0 = 0f, u1 = uvRepeat, v1 = uvRepeat)
        return b.build()
    }

    fun buildColoredQuad(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addQuad(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f, 1f, 1f, 1f)
        return b.build()
    }

    fun buildSpriteQuad(): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = true)
        b.addQuad(-0.5f, -0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f, u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f)
        return b.build()
    }

    fun buildFlatGroundGlow(): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = true)
        b.addQuad(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f, u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f)
        return b.build()
    }

    fun buildShowroomPedestal(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addCylinderY(0f, -0.2f, 0.08f, 0f, 4.4f, 4.2f, 32, 0.14f, 0.16f, 0.22f, capTop = true)
        b.addCylinderY(0f, 0.08f, 0.14f, 0f, 4.22f, 4.18f, 32, 0.86f, 0.71f, 0.29f, capTop = false)
        b.addCylinderY(0f, -0.35f, -0.2f, 0f, 5.2f, 4.6f, 32, 0.08f, 0.10f, 0.15f, capTop = true)
        return b.build()
    }

    fun buildPalmTree(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        // Curved warm trunk
        b.addCylinderY(0f, 0f, 5.4f, 0f, 0.26f, 0.16f, 7, 0.42f, 0.30f, 0.20f)
        // Crisp stylized luxury palm fronds radiating outwards
        val frondCount = 7
        for (i in 0 until frondCount) {
            val a = (i.toFloat() / frondCount) * (2f * PI.toFloat())
            val ca = cos(a); val sa = sin(a)
            val px = -sa * 0.45f; val pz = ca * 0.45f
            val tipX = ca * 2.5f; val tipZ = sa * 2.5f
            b.addTri(
                0f, 5.4f, 0f,
                ca * 1.1f + px, 5.9f, sa * 1.1f + pz,
                tipX, 4.5f, tipZ,
                0.15f, 0.56f, 0.28f
            )
            b.addTri(
                0f, 5.4f, 0f,
                tipX, 4.5f, tipZ,
                ca * 1.1f - px, 5.9f, sa * 1.1f - pz,
                0.18f, 0.62f, 0.32f
            )
        }
        return b.build()
    }

    fun buildStreetLamp(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addCylinderY(0f, 0f, 7.2f, 0f, 0.14f, 0.09f, 6, 0.22f, 0.25f, 0.30f)
        b.addBox(1.1f, 7.15f, 0f, 2.3f, 0.14f, 0.18f, 0.26f, 0.28f, 0.34f)
        return b.build()
    }

    fun buildTrafficLightPole(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addCylinderY(0f, 0f, 6.2f, 0f, 0.16f, 0.13f, 6, 0.18f, 0.20f, 0.25f)
        b.addBox(0f, 5.6f, 0f, 0.52f, 1.50f, 0.42f, 0.09f, 0.10f, 0.13f)
        return b.build()
    }

    fun buildCoinRing(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addCylinderX(-0.14f, 0.14f, 0f, 0f, 0.85f, 14, 0.96f, 0.78f, 0.24f)
        b.addCylinderX(-0.17f, 0.17f, 0f, 0f, 0.55f, 12, 1.0f, 0.90f, 0.50f)
        return b.build()
    }

    fun buildCheckpointGate(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        // Twin tall luxury racing pylons + overhead crossbar arch
        b.addBox(-7.2f, 4.2f, 0f, 0.8f, 8.4f, 0.8f, 1f, 1f, 1f)
        b.addBox(7.2f, 4.2f, 0f, 0.8f, 8.4f, 0.8f, 1f, 1f, 1f)
        b.addBox(0f, 8.2f, 0f, 15.2f, 0.85f, 0.85f, 1f, 1f, 1f)
        return b.build()
    }

    fun buildUnitCubeColored(): GlMesh {
        val b = MeshDataBuilder(useColor = true, useUv = false)
        b.addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, includeBottom = true)
        return b.build()
    }

    fun buildSkyDome(): GlMesh {
        val b = MeshDataBuilder(useColor = false, useUv = false)
        val rings = 12
        val segs = 24
        val r = 450f
        for (i in 0 until rings) {
            val phi0 = (i.toFloat() / rings - 0.15f) * PI.toFloat() * 0.68f
            val phi1 = ((i + 1).toFloat() / rings - 0.15f) * PI.toFloat() * 0.68f
            val y0 = sin(phi0) * r; val rad0 = cos(phi0) * r
            val y1 = sin(phi1) * r; val rad1 = cos(phi1) * r
            for (j in 0 until segs) {
                val t0 = (j.toFloat() / segs) * 2f * PI.toFloat()
                val t1 = ((j + 1).toFloat() / segs) * 2f * PI.toFloat()
                // Inward facing winding so we can view from inside
                b.addQuad(
                    cos(t0) * rad0, y0, sin(t0) * rad0,
                    cos(t0) * rad1, y1, sin(t0) * rad1,
                    cos(t1) * rad1, y1, sin(t1) * rad1,
                    cos(t1) * rad0, y0, sin(t1) * rad0
                )
            }
        }
        return b.build()
    }
}

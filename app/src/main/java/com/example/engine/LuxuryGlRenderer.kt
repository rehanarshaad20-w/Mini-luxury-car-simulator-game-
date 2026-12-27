package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CarBodyStyle
import com.example.data.PaintPalette
import com.example.data.ScreenRoute
import com.example.data.SpoilerStyle
import com.example.data.WheelStyle
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class LuxuryGlRenderer(
    private val sim: GameSimulation,
    private val onFrameTick: (dt: Float) -> Unit
) : GLSurfaceView.Renderer {

    private var litProg = 0
    private var cityProg = 0
    private var unlitProg = 0
    private var skyProg = 0

    // Attribute/Uniform caches for Lit shader
    private var litPos = 0; private var litNorm = 0; private var litCol = 0
    private var litMVP = 0; private var litModel = 0; private var litCamPos = 0
    private var litLightDir = 0; private var litLightCol = 0
    private var litAmbSky = 0; private var litAmbGnd = 0
    private var litFogCol = 0; private var litFogStart = 0; private var litFogEnd = 0
    private var litSpecPow = 0; private var litSpecStr = 0; private var litReflStr = 0
    private var litEmissive = 0; private var litOverrideCol = 0; private var litOverrideMix = 0
    private var litNightFac = 0

    // City textured shader handles
    private var cityPos = 0; private var cityNorm = 0; private var cityUv = 0
    private var cityMVP = 0; private var cityModel = 0; private var cityTex = 0
    private var cityCamPos = 0; private var cityLightDir = 0; private var cityLightCol = 0
    private var cityAmbSky = 0; private var cityAmbGnd = 0
    private var cityFogCol = 0; private var cityFogStart = 0; private var cityFogEnd = 0
    private var cityNightFac = 0; private var cityBuildGlow = 0; private var cityTint = 0

    // Unlit sprite/glow shader handles
    private var unlitPos = 0; private var unlitUv = 0; private var unlitMVP = 0
    private var unlitTex = 0; private var unlitColor = 0

    // Sky shader handles
    private var skyPos = 0; private var skyMVP = 0
    private var skyZenith = 0; private var skyHorizon = 0; private var skyGround = 0
    private var skySunDir = 0; private var skySunCol = 0; private var skyNight = 0

    // Textures
    private val facadeTex = IntArray(3)
    private var asphaltTex = 0
    private var marbleTex = 0
    private var glowTex = 0

    // Cached meshes
    private val carMeshes = mutableMapOf<CarBodyStyle, MeshFactory.CarMeshBundle>()
    private val wheelMeshes = mutableMapOf<WheelStyle, GlMesh>()
    private val spoilerMeshes = mutableMapOf<SpoilerStyle, GlMesh>()
    private lateinit var boxTowerMesh: GlMesh
    private lateinit var cylTowerMesh: GlMesh
    private lateinit var groundMesh: GlMesh
    private lateinit var coloredQuadMesh: GlMesh
    private lateinit var spriteQuadMesh: GlMesh
    private lateinit var flatGlowMesh: GlMesh
    private lateinit var pedestalMesh: GlMesh
    private lateinit var palmMesh: GlMesh
    private lateinit var lampMesh: GlMesh
    private lateinit var trafficPoleMesh: GlMesh
    private lateinit var coinMesh: GlMesh
    private lateinit var gateMesh: GlMesh
    private lateinit var cubeMesh: GlMesh
    private lateinit var skyDomeMesh: GlMesh

    // Pre-allocated zero-GC matrices
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val wheelBaseMat = FloatArray(16)

    // Lighting palette updated per frame
    private var sunDirX = 0.5f; private var sunDirY = 0.6f; private var sunDirZ = 0.4f
    private var sunR = 1f; private var sunG = 0.9f; private var sunB = 0.78f
    private var ambSkyR = 0.35f; private var ambSkyG = 0.42f; private var ambSkyB = 0.58f
    private var ambGndR = 0.16f; private var ambGndG = 0.16f; private var ambGndB = 0.20f
    private var fogR = 0.12f; private var fogG = 0.16f; private var fogB = 0.26f
    private var zenR = 0.08f; private var zenG = 0.14f; private var zenB = 0.28f

    private var aspect = 16f / 9f
    private var lastTimeNs = 0L
    private var spinTime = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glClearColor(0.05f, 0.07f, 0.12f, 1f)

        litProg = GlShaders.compileProgram(GlShaders.LIT_COLOR_VERT, GlShaders.LIT_COLOR_FRAG)
        cityProg = GlShaders.compileProgram(GlShaders.CITY_TEX_VERT, GlShaders.CITY_TEX_FRAG)
        unlitProg = GlShaders.compileProgram(GlShaders.UNLIT_TEX_VERT, GlShaders.UNLIT_TEX_FRAG)
        skyProg = GlShaders.compileProgram(GlShaders.SKY_VERT, GlShaders.SKY_FRAG)

        cacheUniforms()

        facadeTex[0] = ProceduralTextures.createSkyscraperFacade(0)
        facadeTex[1] = ProceduralTextures.createSkyscraperFacade(1)
        facadeTex[2] = ProceduralTextures.createSkyscraperFacade(2)
        asphaltTex = ProceduralTextures.createAsphaltTexture()
        marbleTex = ProceduralTextures.createMarbleFloorTexture()
        glowTex = ProceduralTextures.createRadialGlowTexture(0.55f)

        carMeshes.clear()
        CarBodyStyle.entries.forEach { carMeshes[it] = MeshFactory.buildCar(it) }
        wheelMeshes.clear()
        WheelStyle.entries.forEach { wheelMeshes[it] = MeshFactory.buildWheel(it) }
        spoilerMeshes.clear()
        SpoilerStyle.entries.forEach { spoilerMeshes[it] = MeshFactory.buildSpoiler(it) }

        boxTowerMesh = MeshFactory.buildTexturedBoxUnit(2f, 4f)
        cylTowerMesh = MeshFactory.buildCylinderTowerUnit()
        groundMesh = MeshFactory.buildGroundQuad(560f, 36f)
        coloredQuadMesh = MeshFactory.buildColoredQuad()
        spriteQuadMesh = MeshFactory.buildSpriteQuad()
        flatGlowMesh = MeshFactory.buildFlatGroundGlow()
        pedestalMesh = MeshFactory.buildShowroomPedestal()
        palmMesh = MeshFactory.buildPalmTree()
        lampMesh = MeshFactory.buildStreetLamp()
        trafficPoleMesh = MeshFactory.buildTrafficLightPole()
        coinMesh = MeshFactory.buildCoinRing()
        gateMesh = MeshFactory.buildCheckpointGate()
        cubeMesh = MeshFactory.buildUnitCubeColored()
        skyDomeMesh = MeshFactory.buildSkyDome()

        lastTimeNs = System.nanoTime()
    }

    private fun cacheUniforms() {
        litPos = GLES20.glGetAttribLocation(litProg, "aPos")
        litNorm = GLES20.glGetAttribLocation(litProg, "aNormal")
        litCol = GLES20.glGetAttribLocation(litProg, "aColor")
        litMVP = GLES20.glGetUniformLocation(litProg, "uMVP")
        litModel = GLES20.glGetUniformLocation(litProg, "uModel")
        litCamPos = GLES20.glGetUniformLocation(litProg, "uCamPos")
        litLightDir = GLES20.glGetUniformLocation(litProg, "uLightDir")
        litLightCol = GLES20.glGetUniformLocation(litProg, "uLightColor")
        litAmbSky = GLES20.glGetUniformLocation(litProg, "uAmbientSky")
        litAmbGnd = GLES20.glGetUniformLocation(litProg, "uAmbientGround")
        litFogCol = GLES20.glGetUniformLocation(litProg, "uFogColor")
        litFogStart = GLES20.glGetUniformLocation(litProg, "uFogStart")
        litFogEnd = GLES20.glGetUniformLocation(litProg, "uFogEnd")
        litSpecPow = GLES20.glGetUniformLocation(litProg, "uSpecPower")
        litSpecStr = GLES20.glGetUniformLocation(litProg, "uSpecStrength")
        litReflStr = GLES20.glGetUniformLocation(litProg, "uReflectStrength")
        litEmissive = GLES20.glGetUniformLocation(litProg, "uEmissive")
        litOverrideCol = GLES20.glGetUniformLocation(litProg, "uOverrideColor")
        litOverrideMix = GLES20.glGetUniformLocation(litProg, "uOverrideMix")
        litNightFac = GLES20.glGetUniformLocation(litProg, "uNightFactor")

        cityPos = GLES20.glGetAttribLocation(cityProg, "aPos")
        cityNorm = GLES20.glGetAttribLocation(cityProg, "aNormal")
        cityUv = GLES20.glGetAttribLocation(cityProg, "aUv")
        cityMVP = GLES20.glGetUniformLocation(cityProg, "uMVP")
        cityModel = GLES20.glGetUniformLocation(cityProg, "uModel")
        cityTex = GLES20.glGetUniformLocation(cityProg, "uTex")
        cityCamPos = GLES20.glGetUniformLocation(cityProg, "uCamPos")
        cityLightDir = GLES20.glGetUniformLocation(cityProg, "uLightDir")
        cityLightCol = GLES20.glGetUniformLocation(cityProg, "uLightColor")
        cityAmbSky = GLES20.glGetUniformLocation(cityProg, "uAmbientSky")
        cityAmbGnd = GLES20.glGetUniformLocation(cityProg, "uAmbientGround")
        cityFogCol = GLES20.glGetUniformLocation(cityProg, "uFogColor")
        cityFogStart = GLES20.glGetUniformLocation(cityProg, "uFogStart")
        cityFogEnd = GLES20.glGetUniformLocation(cityProg, "uFogEnd")
        cityNightFac = GLES20.glGetUniformLocation(cityProg, "uNightFactor")
        cityBuildGlow = GLES20.glGetUniformLocation(cityProg, "uBuildingGlow")
        cityTint = GLES20.glGetUniformLocation(cityProg, "uTint")

        unlitPos = GLES20.glGetAttribLocation(unlitProg, "aPos")
        unlitUv = GLES20.glGetAttribLocation(unlitProg, "aUv")
        unlitMVP = GLES20.glGetUniformLocation(unlitProg, "uMVP")
        unlitTex = GLES20.glGetUniformLocation(unlitProg, "uTex")
        unlitColor = GLES20.glGetUniformLocation(unlitProg, "uColor")

        skyPos = GLES20.glGetAttribLocation(skyProg, "aPos")
        skyMVP = GLES20.glGetUniformLocation(skyProg, "uMVP")
        skyZenith = GLES20.glGetUniformLocation(skyProg, "uZenithColor")
        skyHorizon = GLES20.glGetUniformLocation(skyProg, "uHorizonColor")
        skyGround = GLES20.glGetUniformLocation(skyProg, "uGroundColor")
        skySunDir = GLES20.glGetUniformLocation(skyProg, "uSunDir")
        skySunCol = GLES20.glGetUniformLocation(skyProg, "uSunColor")
        skyNight = GLES20.glGetUniformLocation(skyProg, "uNightFactor")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = (width.toFloat() / height.coerceAtLeast(1)).coerceIn(0.6f, 3.0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now
        spinTime += dt

        sim.step(dt)
        onFrameTick(dt)

        updateAtmosphere()

        val quality = sim.settings.graphicsQuality
        val isShowroom = sim.route != ScreenRoute.PLAYING
        val drawDist = if (isShowroom) 260f else quality.drawDistance
        val fogStart = drawDist * 0.42f
        val fogEnd = drawDist

        // Camera setup
        val cx: Float; val cy: Float; val cz: Float
        val lx: Float; val ly: Float; val lz: Float
        val fov: Float
        if (isShowroom) {
            val orbitDist = if (sim.route == ScreenRoute.GARAGE) 6.8f else 7.8f
            val sideBias = if (sim.route == ScreenRoute.GARAGE) -0.3f else 0.0f
            cx = sin(sim.showroomOrbitAngle) * orbitDist + sideBias
            cy = 1.95f + sin(sim.showroomPitch) * 2.2f
            cz = cos(sim.showroomOrbitAngle) * orbitDist
            lx = if (sim.route == ScreenRoute.MAIN_MENU) 1.0f else 0f
            ly = if (sim.route == ScreenRoute.GARAGE) 0.48f else 0.80f
            lz = 0f
            fov = 44f
        } else {
            cx = sim.camX; cy = sim.camY; cz = sim.camZ
            lx = sim.lookX; ly = sim.lookY; lz = sim.lookZ
            fov = sim.camFov
        }

        Matrix.perspectiveM(projMat, 0, fov, aspect, 0.8f, 500f)
        Matrix.setLookAtM(viewMat, 0, cx, cy, cz, lx, ly, lz, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        drawSkyDome(cx, cy, cz)

        if (isShowroom) {
            drawShowroomScene(cx, cy, cz, fogStart, fogEnd)
        } else {
            drawCityWorldScene(cx, cy, cz, drawDist, fogStart, fogEnd)
        }
    }

    private fun updateAtmosphere() {
        val t = sim.timeOfDay // 0=midnight, 0.25=dawn, 0.5=noon, 0.75=sunset
        val angle = t * 2f * PI.toFloat()
        val elev = -cos(angle) // -1 midnight .. +1 noon
        val horiz = sin(angle)

        sunDirX = horiz * 0.82f
        sunDirY = (if (elev >= 0f) elev else -elev * 0.55f).coerceAtLeast(0.14f)
        sunDirZ = 0.45f
        val dLen = kotlin.math.sqrt(sunDirX * sunDirX + sunDirY * sunDirY + sunDirZ * sunDirZ)
        sunDirX /= dLen; sunDirY /= dLen; sunDirZ /= dLen

        val sunsetBell = (1f - kotlin.math.abs(elev) * 2.8f).coerceIn(0f, 1f)
        val night = sim.nightFactor
        val day = (1f - night - sunsetBell * 0.6f).coerceIn(0f, 1f)

        // Blend Zenith, Horizon/Fog, Sun, Ambient
        zenR = day * 0.16f + sunsetBell * 0.24f + night * 0.03f
        zenG = day * 0.42f + sunsetBell * 0.18f + night * 0.05f
        zenB = day * 0.82f + sunsetBell * 0.36f + night * 0.13f

        fogR = day * 0.66f + sunsetBell * 0.86f + night * 0.06f
        fogG = day * 0.78f + sunsetBell * 0.48f + night * 0.08f
        fogB = day * 0.92f + sunsetBell * 0.36f + night * 0.16f

        sunR = day * 1.00f + sunsetBell * 1.00f + night * 0.34f
        sunG = day * 0.97f + sunsetBell * 0.62f + night * 0.46f
        sunB = day * 0.90f + sunsetBell * 0.38f + night * 0.76f

        ambSkyR = day * 0.46f + sunsetBell * 0.44f + night * 0.12f
        ambSkyG = day * 0.56f + sunsetBell * 0.34f + night * 0.16f
        ambSkyB = day * 0.72f + sunsetBell * 0.46f + night * 0.28f

        ambGndR = day * 0.24f + sunsetBell * 0.20f + night * 0.06f
        ambGndG = day * 0.25f + sunsetBell * 0.16f + night * 0.07f
        ambGndB = day * 0.28f + sunsetBell * 0.20f + night * 0.11f
    }

    private fun drawSkyDome(cx: Float, cy: Float, cz: Float) {
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyProg)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, cx, cy - 20f, cz)
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(skyMVP, 1, false, mvpMat, 0)
        GLES20.glUniform3f(skyZenith, zenR, zenG, zenB)
        GLES20.glUniform3f(skyHorizon, fogR, fogG, fogB)
        GLES20.glUniform3f(skyGround, ambGndR * 0.6f, ambGndG * 0.6f, ambGndB * 0.7f)
        GLES20.glUniform3f(skySunDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(skySunCol, sunR, sunG, sunB)
        GLES20.glUniform1f(skyNight, sim.nightFactor)

        val vbo = skyDomeMesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(skyPos)
        GLES20.glVertexAttribPointer(skyPos, 3, GLES20.GL_FLOAT, false, skyDomeMesh.strideFloats * 4, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(skyPos)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
    }

    private fun drawShowroomScene(cx: Float, cy: Float, cz: Float, fogStart: Float, fogEnd: Float) {
        // Luxury dark marble floor around turntable
        bindCityShader(cx, cy, cz, fogStart, fogEnd)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, marbleTex)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, -0.35f, 0f)
        GLES20.glUniform1f(cityBuildGlow, 0.25f)
        GLES20.glUniform3f(cityTint, 0.85f, 0.88f, 0.96f)
        drawCityMesh(groundMesh)

        // Subtle glowing ring of distant skyline towers for depth
        for (i in 0 until 12) {
            val a = (i / 12f) * 2f * PI.toFloat()
            val tx = sin(a) * 115f
            val tz = cos(a) * 115f
            val h = 42f + (i % 4) * 18f
            val w = 18f + (i % 3) * 5f
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, facadeTex[i % 3])
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, tx, -0.3f, tz)
            Matrix.scaleM(modelMat, 0, w, h, w)
            GLES20.glUniform1f(cityBuildGlow, 1.35f)
            GLES20.glUniform3f(cityTint, 0.90f, 0.94f, 1.0f)
            drawCityMesh(boxTowerMesh)
        }

        // Turntable circular pedestal
        bindLitShader(cx, cy, cz, fogStart, fogEnd)
        Matrix.setIdentityM(modelMat, 0)
        setLitMaterial(40f, 0.65f, 0.45f, 0.08f, 0f, 0f, 0f, 0f)
        drawLitMesh(pedestalMesh)

        // Soft glowing gold floor halo beneath car
        drawGroundGlow(0f, 0.095f, 0f, 6.2f, 6.2f, 0.92f, 0.76f, 0.34f, 0.24f)
        drawGroundGlow(0f, 0.10f, 0f, 4.4f, 3.0f, 0f, 0f, 0f, 0.62f, additive = false)

        // Render active customized luxury mini supercar on pedestal
        val paint = PaintPalette.byId(sim.activeCustomization.paintId)
        val wheelStyle = WheelStyle.entries.getOrNull(sim.activeCustomization.wheelId) ?: WheelStyle.MULTI_SPOKE
        val spoilerStyle = SpoilerStyle.entries.getOrNull(sim.activeCustomization.spoilerId) ?: SpoilerStyle.NONE
        bindLitShader(cx, cy, cz, fogStart, fogEnd)
        drawCar(
            spec = sim.activeSpec,
            x = 0f, y = 0.09f, z = 0f,
            headingRad = 0f,
            pitchRad = 0f, rollRad = 0f,
            paintR = paint.r, paintG = paint.g, paintB = paint.b,
            wheelStyle = wheelStyle,
            spoilerStyle = spoilerStyle,
            wheelSpin = 0f,
            steerRad = sim.steerVisualRad,
            headlightsOn = true,
            brakeLightsOn = false,
            drawHeadlightPool = false
        )
    }

    private fun drawCityWorldScene(cx: Float, cy: Float, cz: Float, drawDist: Float, fogStart: Float, fogEnd: Float) {
        val drawDistSq = drawDist * drawDist

        // 1. Base ground + sidewalks + boulevards
        bindCityShader(cx, cy, cz, fogStart, fogEnd)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, asphaltTex)
        GLES20.glUniform1f(cityBuildGlow, 0f)
        GLES20.glUniform3f(cityTint, 0.95f, 0.96f, 1.0f)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, -0.02f, 0f)
        drawCityMesh(groundMesh)

        // 2. Skyscrapers (culled cleanly by drawDistance)
        GLES20.glUniform1f(cityBuildGlow, 1.15f)
        for (i in CityWorld.buildings.indices) {
            val b = CityWorld.buildings[i]
            val dx = b.x - cx; val dz = b.z - cz
            if (dx * dx + dz * dz > drawDistSq * 1.18f) continue
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, facadeTex[b.styleIndex])
            GLES20.glUniform3f(cityTint, b.tintR, b.tintG, b.tintB)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, b.x, 0f, b.z)
            Matrix.scaleM(modelMat, 0, b.width, b.height, b.depth)
            drawCityMesh(if (b.isCylinder) cylTowerMesh else boxTowerMesh)
        }

        // 3. Lit solid props, road markings, sidewalks, trees, traffic lights, crowns, coins, gates
        bindLitShader(cx, cy, cz, fogStart, fogEnd)
        setLitMaterial(12f, 0.12f, 0.06f, 0f, 0f, 0f, 0f, 0f)

        // Subtle luxury sidewalk block pads + crisp avenue lane dashes
        for (ix in 0 until CityWorld.ROAD_COORDS.size - 1) {
            for (iz in 0 until CityWorld.ROAD_COORDS.size - 1) {
                val bx = (CityWorld.ROAD_COORDS[ix] + CityWorld.ROAD_COORDS[ix + 1]) * 0.5f
                val bz = (CityWorld.ROAD_COORDS[iz] + CityWorld.ROAD_COORDS[iz + 1]) * 0.5f
                if ((bx - cx) * (bx - cx) + (bz - cz) * (bz - cz) > drawDistSq * 1.25f) continue
                setLitMaterial(18f, 0.15f, 0.08f, 0f, 0.18f, 0.20f, 0.25f, 1f)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, bx, 0.08f, bz)
                Matrix.scaleM(modelMat, 0, 66f, 1f, 66f)
                drawLitMesh(coloredQuadMesh)
            }
        }

        // Crisp road center dashes (champagne-white reflections)
        setLitMaterial(10f, 0.2f, 0.05f, 0.22f + sim.nightFactor * 0.35f, 0.92f, 0.85f, 0.60f, 1f)
        for (rc in CityWorld.ROAD_COORDS) {
            for (pos in -180..180 step 14) {
                if (CityWorld.ROAD_COORDS.any { kotlin.math.abs(it - pos) < 11f }) continue
                val dz = pos - cz; val dx = rc - cx
                if (dx * dx + dz * dz < drawDistSq * 0.65f) {
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, rc, 0.03f, pos.toFloat())
                    Matrix.scaleM(modelMat, 0, 0.32f, 1f, 5.5f)
                    drawLitMesh(coloredQuadMesh)
                }
                val dx2 = pos - cx; val dz2 = rc - cz
                if (dx2 * dx2 + dz2 * dz2 < drawDistSq * 0.65f) {
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, pos.toFloat(), 0.03f, rc)
                    Matrix.scaleM(modelMat, 0, 5.5f, 1f, 0.32f)
                    drawLitMesh(coloredQuadMesh)
                }
            }
        }

        // Rooftop glowing neon crowns on landmark towers
        val crownGlow = 0.45f + sim.nightFactor * 0.95f
        for (i in CityWorld.buildings.indices) {
            val b = CityWorld.buildings[i]
            if (!b.hasCrown) continue
            val dx = b.x - cx; val dz = b.z - cz
            if (dx * dx + dz * dz > drawDistSq * 1.15f) continue
            setLitMaterial(12f, 0.2f, 0.1f, crownGlow, b.crownR, b.crownG, b.crownB, 1f)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, b.x, b.height + 0.5f, b.z)
            Matrix.scaleM(modelMat, 0, b.width * 0.94f, 0.9f, b.depth * 0.94f)
            drawLitMesh(cubeMesh)
        }

        // Palm trees
        setLitMaterial(10f, 0.12f, 0.05f, 0f, 0f, 0f, 0f, 0f)
        for (i in CityWorld.trees.indices) {
            val tr = CityWorld.trees[i]
            val dx = tr.x - cx; val dz = tr.z - cz
            if (dx * dx + dz * dz > drawDistSq * 0.7f) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, tr.x, 0f, tr.z)
            Matrix.rotateM(modelMat, 0, tr.rotYDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, tr.scale, tr.scale, tr.scale)
            drawLitMesh(palmMesh)
        }

        // Streetlamps & glowing heads
        val lampDrawSq = drawDistSq * 0.55f
        for (i in CityWorld.lamps.indices) {
            val l = CityWorld.lamps[i]
            val dx = l.x - cx; val dz = l.z - cz
            if (dx * dx + dz * dz > lampDrawSq) continue
            setLitMaterial(20f, 0.3f, 0.15f, 0f, 0f, 0f, 0f, 0f)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, l.x, 0f, l.z)
            Matrix.rotateM(modelMat, 0, l.rotYDeg, 0f, 1f, 0f)
            drawLitMesh(lampMesh)

            setLitMaterial(8f, 0.1f, 0f, 0.35f + sim.nightFactor * 1.15f, 1f, 0.88f, 0.62f, 1f)
            Matrix.translateM(modelMat, 0, 2.0f, 7.05f, 0f)
            Matrix.scaleM(modelMat, 0, 0.65f, 0.18f, 0.35f)
            drawLitMesh(cubeMesh)
        }

        // Traffic light gantries with LIVE Red/Yellow/Green signal lenses!
        for (i in CityWorld.trafficLightNodes.indices) {
            val tl = CityWorld.trafficLightNodes[i]
            val dx = tl.x - cx; val dz = tl.z - cz
            if (dx * dx + dz * dz > lampDrawSq) continue
            val sig = CityWorld.signals[tl.intersectionIndex]
            val st = if (tl.controlsNorthSouth) sig.nsState() else sig.ewState()

            setLitMaterial(18f, 0.25f, 0.12f, 0f, 0f, 0f, 0f, 0f)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, tl.x, 0f, tl.z)
            Matrix.rotateM(modelMat, 0, tl.rotYDeg, 0f, 1f, 0f)
            drawLitMesh(trafficPoleMesh)

            // Red / Yellow / Green lens box
            val (lr, lg, lb) = when (st) {
                0 -> Triple(0.12f, 1.0f, 0.36f)
                1 -> Triple(1.0f, 0.78f, 0.10f)
                else -> Triple(1.0f, 0.15f, 0.18f)
            }
            val ly = when (st) {
                0 -> 5.15f
                1 -> 5.60f
                else -> 6.05f
            }
            setLitMaterial(8f, 0.1f, 0f, 1.45f, lr, lg, lb, 1f)
            Matrix.translateM(modelMat, 0, 0f, ly, 0.22f)
            Matrix.scaleM(modelMat, 0, 0.28f, 0.28f, 0.10f)
            drawLitMesh(cubeMesh)
        }

        // Collectible Floating Golden Coins (Free Drive)
        if (sim.gameMode == com.example.data.GameMode.FREE_DRIVE) {
            setLitMaterial(48f, 0.9f, 0.55f, 0.35f, 1f, 0.80f, 0.24f, 0.5f)
            for (i in CityWorld.coins.indices) {
                val c = CityWorld.coins[i]
                if (c.collected) continue
                val dx = c.x - cx; val dz = c.z - cz
                if (dx * dx + dz * dz > drawDistSq * 0.75f) continue
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, c.x, 1.45f + sin(c.bobPhase) * 0.32f, c.z)
                Matrix.rotateM(modelMat, 0, (spinTime * 110f + c.bobPhase * 30f) % 360f, 0f, 1f, 0f)
                drawLitMesh(coinMesh)
            }
        }

        // Race Checkpoint Neon Arches (City Race)
        if (sim.gameMode == com.example.data.GameMode.CITY_RACE) {
            val nextIdx = sim.raceNextWaypoint
            val followingIdx = (nextIdx + 1) % CityWorld.raceWaypoints.size
            val wp = CityWorld.raceWaypoints[nextIdx]
            setLitMaterial(16f, 0.2f, 0.1f, 1.25f, 0.18f, 0.84f, 1.0f, 1f)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, wp.x, 0f, wp.z)
            Matrix.rotateM(modelMat, 0, Math.toDegrees(wp.headingRad.toDouble()).toFloat(), 0f, 1f, 0f)
            drawLitMesh(gateMesh)

            val wp2 = CityWorld.raceWaypoints[followingIdx]
            setLitMaterial(16f, 0.2f, 0.1f, 0.75f, 0.92f, 0.75f, 0.25f, 1f)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, wp2.x, 0f, wp2.z)
            Matrix.rotateM(modelMat, 0, Math.toDegrees(wp2.headingRad.toDouble()).toFloat(), 0f, 1f, 0f)
            drawLitMesh(gateMesh)
        }

        // 4. Cars (Player + Rivals + AI Traffic)
        val pPaint = PaintPalette.byId(sim.activeCustomization.paintId)
        val pWheel = WheelStyle.entries.getOrNull(sim.activeCustomization.wheelId) ?: WheelStyle.MULTI_SPOKE
        val pSpoiler = SpoilerStyle.entries.getOrNull(sim.activeCustomization.spoilerId) ?: SpoilerStyle.NONE
        val hlOn = sim.settings.headlightsOn || sim.nightFactor > 0.35f

        drawCar(
            spec = sim.activeSpec,
            x = sim.px, y = sim.py, z = sim.pz,
            headingRad = sim.headingRad,
            pitchRad = sim.bodyPitchRad,
            rollRad = sim.bodyRollRad,
            paintR = pPaint.r, paintG = pPaint.g, paintB = pPaint.b,
            wheelStyle = pWheel,
            spoilerStyle = pSpoiler,
            wheelSpin = sim.wheelSpinRad,
            steerRad = sim.steerVisualRad,
            headlightsOn = hlOn,
            brakeLightsOn = sim.brakeLightsOn,
            drawHeadlightPool = sim.settings.graphicsQuality.showHeadlightPools && hlOn && sim.nightFactor > 0.22f
        )

        if (sim.gameMode == com.example.data.GameMode.CITY_RACE) {
            for (i in sim.rivalCars.indices) {
                val r = sim.rivalCars[i]
                drawCar(
                    spec = r.spec,
                    x = r.x, y = 0f, z = r.z,
                    headingRad = r.headingRad,
                    pitchRad = 0f, rollRad = 0f,
                    paintR = r.paint.r, paintG = r.paint.g, paintB = r.paint.b,
                    wheelStyle = WheelStyle.CARBON_FIVE,
                    spoilerStyle = SpoilerStyle.GT_WING,
                    wheelSpin = r.wheelSpin,
                    steerRad = r.steerVisual,
                    headlightsOn = hlOn,
                    brakeLightsOn = false,
                    drawHeadlightPool = false
                )
            }
        }

        for (i in sim.trafficCars.indices) {
            val t = sim.trafficCars[i]
            val dx = t.x - cx; val dz = t.z - cz
            if (dx * dx + dz * dz > drawDistSq * 0.9f) continue
            drawCar(
                spec = com.example.data.CarCatalog.cars[i % 4],
                x = t.x, y = 0f, z = t.z,
                headingRad = t.headingRad,
                pitchRad = 0f, rollRad = 0f,
                paintR = t.colorR, paintG = t.colorG, paintB = t.colorB,
                wheelStyle = WheelStyle.MULTI_SPOKE,
                spoilerStyle = SpoilerStyle.NONE,
                wheelSpin = t.wheelSpin,
                steerRad = 0f,
                headlightsOn = hlOn,
                brakeLightsOn = t.braking,
                drawHeadlightPool = false
            )
        }

        // 5. Contact shadows + streetlamp ground pools + headlight pools
        drawGroundGlow(sim.px, 0.055f, sim.pz, 3.8f, 5.2f, 0f, 0f, 0f, 0.56f, additive = false, rotYRad = sim.headingRad)
        for (i in sim.trafficCars.indices) {
            val t = sim.trafficCars[i]
            val dx = t.x - cx; val dz = t.z - cz
            if (dx * dx + dz * dz > lampDrawSq) continue
            drawGroundGlow(t.x, 0.055f, t.z, 3.6f, 4.9f, 0f, 0f, 0f, 0.48f, additive = false, rotYRad = t.headingRad)
        }
        if (sim.settings.graphicsQuality.showHeadlightPools && sim.nightFactor > 0.25f) {
            val poolA = sim.nightFactor * 0.22f
            for (i in CityWorld.lamps.indices) {
                val l = CityWorld.lamps[i]
                val dx = l.x - cx; val dz = l.z - cz
                if (dx * dx + dz * dz > drawDistSq * 0.35f) continue
                drawGroundGlow(l.x, 0.06f, l.z, 13f, 13f, 1.0f, 0.85f, 0.55f, poolA, additive = true)
            }
        }

        // 6. Particles (smoke, sparks, nitro exhaust flames, coin bursts)
        drawParticles(cx, cy, cz)
    }

    private fun drawCar(
        spec: com.example.data.CarSpec,
        x: Float, y: Float, z: Float,
        headingRad: Float,
        pitchRad: Float, rollRad: Float,
        paintR: Float, paintG: Float, paintB: Float,
        wheelStyle: WheelStyle,
        spoilerStyle: SpoilerStyle,
        wheelSpin: Float,
        steerRad: Float,
        headlightsOn: Boolean,
        brakeLightsOn: Boolean,
        drawHeadlightPool: Boolean
    ) {
        val bundle = carMeshes[spec.bodyStyle] ?: return
        val wheelMesh = wheelMeshes[wheelStyle] ?: return
        val spoilerMesh = spoilerMeshes[spoilerStyle] ?: return

        val sx = spec.widthScale
        val sy = spec.heightScale
        val sz = spec.lengthScale
        val hDeg = Math.toDegrees(headingRad.toDouble()).toFloat()

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, hDeg, 0f, 1f, 0f)
        // Save wheel anchor frame (wheels stay grounded while body pitches/rolls on suspension!)
        System.arraycopy(modelMat, 0, wheelBaseMat, 0, 16)

        Matrix.rotateM(modelMat, 0, Math.toDegrees(pitchRad.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(modelMat, 0, Math.toDegrees(rollRad.toDouble()).toFloat(), 0f, 0f, 1f)
        Matrix.scaleM(modelMat, 0, sx, sy, sz)

        // Metallic Clear-Coat Body
        setLitMaterial(
            specPow = sim.settings.graphicsQuality.specularPower,
            specStr = 0.92f,
            reflStr = 0.62f,
            emissive = 0.04f,
            or = paintR, og = paintG, ob = paintB, omix = 1f
        )
        drawLitMesh(bundle.body)

        // Dark Carbon Trim / Tinted Glass / Diffuser
        setLitMaterial(32f, 0.52f, 0.34f, 0.02f, 0f, 0f, 0f, 0f)
        drawLitMesh(bundle.trim)

        // Active Rear Spoiler
        setLitMaterial(28f, 0.48f, 0.25f, 0.03f, 0f, 0f, 0f, 0f)
        drawLitMesh(spoilerMesh)

        // Emissive Headlights
        val hlGlow = if (headlightsOn) 1.35f + sim.nightFactor * 0.6f else 0.15f
        setLitMaterial(10f, 0.1f, 0f, hlGlow, 0.94f, 0.98f, 1.0f, 0.6f)
        drawLitMesh(bundle.headlights)

        // Emissive Taillights / Brake Flare
        val tlGlow = if (brakeLightsOn) 2.1f else 0.65f + sim.nightFactor * 0.45f
        setLitMaterial(10f, 0.1f, 0f, tlGlow, 1.0f, 0.10f, 0.14f, 0.7f)
        drawLitMesh(bundle.taillights)

        // 4 Independently rotating & steering wheels
        val wheelX = 0.88f * sx
        val frontZ = 1.24f * sz
        val rearZ = -1.24f * sz
        val spinDeg = Math.toDegrees(wheelSpin.toDouble()).toFloat()
        val steerDeg = Math.toDegrees(steerRad.toDouble()).toFloat()
        setLitMaterial(34f, 0.60f, 0.30f, 0.02f, 0f, 0f, 0f, 0f)

        // Front Left / Right (steer + spin)
        drawSingleWheel(wheelMesh, -wheelX, 0.34f, frontZ, steerDeg, spinDeg)
        drawSingleWheel(wheelMesh, wheelX, 0.34f, frontZ, steerDeg, spinDeg)
        // Rear Left / Right (spin only)
        drawSingleWheel(wheelMesh, -wheelX, 0.34f, rearZ, 0f, spinDeg)
        drawSingleWheel(wheelMesh, wheelX, 0.34f, rearZ, 0f, spinDeg)

        if (drawHeadlightPool) {
            val fx = sin(headingRad); val fz = cos(headingRad)
            drawGroundGlow(
                x + fx * 6.5f, 0.055f, z + fz * 6.5f,
                5.4f, 11.5f,
                0.92f, 0.96f, 1.0f, sim.nightFactor * 0.32f,
                additive = true, rotYRad = headingRad
            )
            // Restore lit shader for subsequent cars!
            bindLitShader(sim.camX, sim.camY, sim.camZ, sim.settings.graphicsQuality.drawDistance * 0.42f, sim.settings.graphicsQuality.drawDistance)
        }
    }

    private fun drawSingleWheel(mesh: GlMesh, lx: Float, ly: Float, lz: Float, steerDeg: Float, spinDeg: Float) {
        System.arraycopy(wheelBaseMat, 0, modelMat, 0, 16)
        Matrix.translateM(modelMat, 0, lx, ly, lz)
        if (steerDeg != 0f) Matrix.rotateM(modelMat, 0, steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, spinDeg, 1f, 0f, 0f)
        drawLitMesh(mesh)
    }

    private fun drawGroundGlow(
        x: Float, y: Float, z: Float,
        sx: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        additive: Boolean = true,
        rotYRad: Float = 0f
    ) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        if (additive) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        } else {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        }
        GLES20.glUseProgram(unlitProg)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, glowTex)
        GLES20.glUniform1i(unlitTex, 0)
        GLES20.glUniform4f(unlitColor, r, g, b, a)

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        if (rotYRad != 0f) Matrix.rotateM(modelMat, 0, Math.toDegrees(rotYRad.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(modelMat, 0, sx, 1f, sz)
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(unlitMVP, 1, false, mvpMat, 0)

        val vbo = flatGlowMesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = flatGlowMesh.strideFloats * 4
        GLES20.glEnableVertexAttribArray(unlitPos)
        GLES20.glEnableVertexAttribArray(unlitUv)
        GLES20.glVertexAttribPointer(unlitPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(unlitUv, 2, GLES20.GL_FLOAT, false, stride, 24)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, flatGlowMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(unlitPos)
        GLES20.glDisableVertexAttribArray(unlitUv)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawParticles(cx: Float, cy: Float, cz: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(unlitProg)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, glowTex)
        GLES20.glUniform1i(unlitTex, 0)

        val vbo = spriteQuadMesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = spriteQuadMesh.strideFloats * 4
        GLES20.glEnableVertexAttribArray(unlitPos)
        GLES20.glEnableVertexAttribArray(unlitUv)
        GLES20.glVertexAttribPointer(unlitPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(unlitUv, 2, GLES20.GL_FLOAT, false, stride, 24)

        val yawBillboard = Math.toDegrees(kotlin.math.atan2((cx - sim.px).toDouble(), (cz - sim.pz).toDouble())).toFloat()
        for (i in sim.particles.indices) {
            val p = sim.particles[i]
            if (!p.active) continue
            val lifeRatio = (p.life / p.maxLife).coerceIn(0f, 1f)
            val isFlameOrSpark = p.r > 0.85f && p.g < 0.88f || p.b > 0.9f
            if (isFlameOrSpark) {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            } else {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            }
            GLES20.glUniform4f(unlitColor, p.r, p.g, p.b, p.a * lifeRatio)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMat, 0, yawBillboard, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, p.size, p.size, 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            GLES20.glUniformMatrix4fv(unlitMVP, 1, false, mvpMat, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spriteQuadMesh.vertexCount)
        }

        GLES20.glDisableVertexAttribArray(unlitPos)
        GLES20.glDisableVertexAttribArray(unlitUv)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun bindLitShader(cx: Float, cy: Float, cz: Float, fogStart: Float, fogEnd: Float) {
        GLES20.glUseProgram(litProg)
        GLES20.glUniform3f(litCamPos, cx, cy, cz)
        GLES20.glUniform3f(litLightDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(litLightCol, sunR, sunG, sunB)
        GLES20.glUniform3f(litAmbSky, ambSkyR, ambSkyG, ambSkyB)
        GLES20.glUniform3f(litAmbGnd, ambGndR, ambGndG, ambGndB)
        GLES20.glUniform3f(litFogCol, fogR, fogG, fogB)
        GLES20.glUniform1f(litFogStart, fogStart)
        GLES20.glUniform1f(litFogEnd, fogEnd)
        GLES20.glUniform1f(litNightFac, sim.nightFactor)
    }

    private fun setLitMaterial(
        specPow: Float, specStr: Float, reflStr: Float, emissive: Float,
        or: Float, og: Float, ob: Float, omix: Float
    ) {
        GLES20.glUniform1f(litSpecPow, specPow)
        GLES20.glUniform1f(litSpecStr, specStr)
        GLES20.glUniform1f(litReflStr, reflStr)
        GLES20.glUniform1f(litEmissive, emissive)
        GLES20.glUniform3f(litOverrideCol, or, og, ob)
        GLES20.glUniform1f(litOverrideMix, omix)
    }

    private fun drawLitMesh(mesh: GlMesh) {
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(litMVP, 1, false, mvpMat, 0)
        GLES20.glUniformMatrix4fv(litModel, 1, false, modelMat, 0)
        val vbo = mesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = mesh.strideFloats * 4
        GLES20.glEnableVertexAttribArray(litPos)
        GLES20.glEnableVertexAttribArray(litNorm)
        GLES20.glEnableVertexAttribArray(litCol)
        GLES20.glVertexAttribPointer(litPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(litNorm, 3, GLES20.GL_FLOAT, false, stride, 12)
        GLES20.glVertexAttribPointer(litCol, 3, GLES20.GL_FLOAT, false, stride, 24)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(litPos)
        GLES20.glDisableVertexAttribArray(litNorm)
        GLES20.glDisableVertexAttribArray(litCol)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun bindCityShader(cx: Float, cy: Float, cz: Float, fogStart: Float, fogEnd: Float) {
        GLES20.glUseProgram(cityProg)
        GLES20.glUniform1i(cityTex, 0)
        GLES20.glUniform3f(cityCamPos, cx, cy, cz)
        GLES20.glUniform3f(cityLightDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(cityLightCol, sunR, sunG, sunB)
        GLES20.glUniform3f(cityAmbSky, ambSkyR, ambSkyG, ambSkyB)
        GLES20.glUniform3f(cityAmbGnd, ambGndR, ambGndG, ambGndB)
        GLES20.glUniform3f(cityFogCol, fogR, fogG, fogB)
        GLES20.glUniform1f(cityFogStart, fogStart)
        GLES20.glUniform1f(cityFogEnd, fogEnd)
        GLES20.glUniform1f(cityNightFac, sim.nightFactor)
    }

    private fun drawCityMesh(mesh: GlMesh) {
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(cityMVP, 1, false, mvpMat, 0)
        GLES20.glUniformMatrix4fv(cityModel, 1, false, modelMat, 0)
        val vbo = mesh.ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = mesh.strideFloats * 4
        GLES20.glEnableVertexAttribArray(cityPos)
        GLES20.glEnableVertexAttribArray(cityNorm)
        GLES20.glEnableVertexAttribArray(cityUv)
        GLES20.glVertexAttribPointer(cityPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(cityNorm, 3, GLES20.GL_FLOAT, false, stride, 12)
        GLES20.glVertexAttribPointer(cityUv, 2, GLES20.GL_FLOAT, false, stride, 24)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(cityPos)
        GLES20.glDisableVertexAttribArray(cityNorm)
        GLES20.glDisableVertexAttribArray(cityUv)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }
}

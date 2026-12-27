package com.example.engine

import com.example.data.CameraMode
import com.example.data.CarBodyStyle
import com.example.data.CarCatalog
import com.example.data.CarCustomizationState
import com.example.data.CarSpec
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HudSnapshot
import com.example.data.MiniMapDot
import com.example.data.PaintOption
import com.example.data.PaintPalette
import com.example.data.RaceFinishResult
import com.example.data.ScreenRoute
import com.example.data.TimeOfDayMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class ControlInput {
    @Volatile var steer: Float = 0f          // -1 (left) .. +1 (right)
    @Volatile var throttle: Float = 0f       // 0..1
    @Volatile var brake: Float = 0f          // 0..1
    @Volatile var nitroHeld: Boolean = false
    @Volatile var reverseGear: Boolean = false
    @Volatile var hornPressed: Boolean = false
    @Volatile var garageDragDeltaX: Float = 0f
}

data class TrafficCar(
    var x: Float,
    var z: Float,
    var headingRad: Float,
    var speed: Float,
    var axisNorthSouth: Boolean,
    var dirSign: Float,
    val roadCoord: Float,
    val bodyStyle: CarBodyStyle,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    var braking: Boolean = false,
    var wheelSpin: Float = 0f
)

data class RivalCar(
    val spec: CarSpec,
    val paint: PaintOption,
    var x: Float,
    var z: Float,
    var headingRad: Float,
    var speed: Float,
    var waypointIndex: Int,
    var lap: Int,
    var progressScore: Float,
    var wheelSpin: Float = 0f,
    var steerVisual: Float = 0f,
    var finished: Boolean = false,
    var finishTime: Float = 0f
)

class Particle {
    var active = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var life = 0f; var maxLife = 1f
    var size = 0.5f; var growRate = 0.6f
    var r = 1f; var g = 1f; var b = 1f; var a = 0.8f
}

class GameSimulation {
    val input = ControlInput()

    // Active screen / mode
    @Volatile var route: ScreenRoute = ScreenRoute.MAIN_MENU
    @Volatile var gameMode: GameMode = GameMode.FREE_DRIVE
    @Volatile var isPaused: Boolean = false
    @Volatile var cameraMode: CameraMode = CameraMode.CHASE_CLOSE

    // Active player car spec & customization
    @Volatile var activeSpec: CarSpec = CarCatalog.cars.first()
    @Volatile var activeCustomization: CarCustomizationState = CarCustomizationState(
        activeSpec.id, true, activeSpec.defaultPaintId, activeSpec.defaultWheelId, activeSpec.defaultSpoilerId, 0, 0, 0, 0
    )
    @Volatile var settings: GameSettings = GameSettings()

    // Player car physical state
    var px = 0f
    var py = 0f
    var pz = 0f
    var headingRad = 0f // 0 faces +Z
    var vx = 0f
    var vz = 0f
    var forwardSpeed = 0f // m/s signed (+ forward, - reverse)
    var steerVisualRad = 0f
    var wheelSpinRad = 0f
    var bodyPitchRad = 0f
    var bodyRollRad = 0f
    var brakeLightsOn = false
    var isDrifting = false
    var nitroCharge = 1f
    var isNitroActive = false
    var currentGear = 1
    var rpmRatio = 0.14f

    // Camera state
    var camX = 0f; var camY = 5f; var camZ = -10f
    var lookX = 0f; var lookY = 1.2f; var lookZ = 0f
    var camFov = 58f
    var showroomOrbitAngle = 0.68f
    var showroomPitch = 0.24f
    var showroomAutoSpin = true
    var garageDragCooldown = 0f

    // Day/night cycle (0=midnight, 0.25=dawn, 0.5=noon, 0.75=sunset)
    var timeOfDay = 0.72f
    var nightFactor = 0.35f

    // Traffic & Race rivals
    val trafficCars = ArrayList<TrafficCar>(30)
    val rivalCars = ArrayList<RivalCar>(3)

    // Pre-allocated zero-GC particle pool
    val particles = Array(96) { Particle() }
    private var particleCursor = 0
    private var smokeTimer = 0f

    // Session metrics & events callback
    var sessionCoinsEarned = 0
    var driftAccumMeters = 0f
    var pendingDriftMeters = 0f
    var driftBonusDisplay = 0
    var maxSpeedHitKmh = 0f
    var cruiseAccumMeters = 0f
    var nightAccumMeters = 0f
    var coinPickupCount = 0
    var lastCollisionIntensity = 0f
    var collisionCooldown = 0f
    var gearShiftCooldown = 0f

    // Race state
    var raceLap = 1
    val raceTotalLaps = 3
    var raceNextWaypoint = 1
    var raceTimeSec = 0f
    var raceCountdownSec = 0f
    var raceLastCountdownInt = 4
    var raceFinished = false
    var racePlayerPosition = 1

    // Event hooks for ViewModel / Audio
    var onCoinCollected: ((Int) -> Unit)? = null
    var onDriftReward: ((Int, Float) -> Unit)? = null
    var onCollision: ((Float) -> Unit)? = null
    var onGearShift: (() -> Unit)? = null
    var onCountdownBeep: ((Boolean) -> Unit)? = null
    var onRaceFinished: ((RaceFinishResult) -> Unit)? = null
    var onDistanceTick: ((cruiseM: Float, nightM: Float, topKmh: Float) -> Unit)? = null

    private var distanceEmitTimer = 0f
    private val rand = Random(991L)
    private var worldTime = 0f
    private var lastMissionToast: String? = null
    private var toastTimer = 0f

    init {
        spawnTraffic(22)
        resetForFreeDrive()
    }

    fun showToast(message: String) {
        lastMissionToast = message
        toastTimer = 3.2f
    }

    fun resetForFreeDrive() {
        gameMode = GameMode.FREE_DRIVE
        px = 4.5f
        pz = -26f
        py = 0f
        headingRad = 0f
        vx = 0f; vz = 0f; forwardSpeed = 0f
        steerVisualRad = 0f; bodyPitchRad = 0f; bodyRollRad = 0f
        nitroCharge = 1f; isNitroActive = false
        currentGear = 1; rpmRatio = 0.14f
        sessionCoinsEarned = 0
        driftAccumMeters = 0f; pendingDriftMeters = 0f; driftBonusDisplay = 0
        raceFinished = false; raceCountdownSec = 0f
        input.reverseGear = false
        snapCameraBehindPlayer()
        CityWorld.coins.forEach { it.collected = false; it.respawnTimer = 0f }
        spawnTraffic(settings.graphicsQuality.trafficCount)
    }

    fun resetForRace() {
        gameMode = GameMode.CITY_RACE
        val wp0 = CityWorld.raceWaypoints[0]
        val rightX = cos(wp0.headingRad)
        val rightZ = -sin(wp0.headingRad)
        val fwdX = sin(wp0.headingRad)
        val fwdZ = cos(wp0.headingRad)

        // Player starts P4 inside grid slot looking down the golden boulevard start line
        px = wp0.x - fwdX * 12f + rightX * 3.0f
        pz = wp0.z - fwdZ * 12f + rightZ * 3.0f
        py = 0f
        headingRad = wp0.headingRad
        vx = 0f; vz = 0f; forwardSpeed = 0f
        steerVisualRad = 0f; bodyPitchRad = 0f; bodyRollRad = 0f
        nitroCharge = 1f; isNitroActive = false
        currentGear = 1; rpmRatio = 0.16f
        raceLap = 1; raceNextWaypoint = 1; raceTimeSec = 0f
        raceCountdownSec = 3.2f; raceLastCountdownInt = 4
        raceFinished = false; racePlayerPosition = 4
        sessionCoinsEarned = 0
        input.reverseGear = false

        rivalCars.clear()
        val rivalIndices = listOf(4, 6, 8) // Ferrari F8, LaFerrari, Bugatti Chiron
        val slots = listOf(
            Pair(-3.0f, 0f),
            Pair(3.0f, -6f),
            Pair(-3.0f, -12f)
        )
        rivalIndices.forEachIndexed { idx, catIdx ->
            val rSpec = CarCatalog.cars[catIdx.coerceAtMost(CarCatalog.cars.lastIndex)]
            val rPaint = PaintPalette.byId(rSpec.defaultPaintId)
            val (lat, lon) = slots[idx]
            rivalCars.add(
                RivalCar(
                    spec = rSpec,
                    paint = rPaint,
                    x = wp0.x + fwdX * lon + rightX * lat,
                    z = wp0.z + fwdZ * lon + rightZ * lat,
                    headingRad = wp0.headingRad,
                    speed = 0f,
                    waypointIndex = 1,
                    lap = 1,
                    progressScore = lon * 0.001f
                )
            )
        }
        snapCameraBehindPlayer()
        spawnTraffic((settings.graphicsQuality.trafficCount * 0.6f).toInt().coerceAtLeast(4))
    }

    fun applyTrafficSetting() {
        spawnTraffic(
            if (!settings.trafficEnabled) 0
            else if (gameMode == GameMode.CITY_RACE) (settings.graphicsQuality.trafficCount * 0.55f).toInt().coerceAtLeast(4)
            else settings.graphicsQuality.trafficCount
        )
    }

    private fun spawnTraffic(count: Int) {
        trafficCars.clear()
        if (!settings.trafficEnabled || count <= 0) return
        val palette = listOf(
            Triple(0.86f, 0.88f, 0.92f),
            Triple(0.16f, 0.19f, 0.26f),
            Triple(0.68f, 0.16f, 0.22f),
            Triple(0.18f, 0.36f, 0.64f),
            Triple(0.76f, 0.66f, 0.42f),
            Triple(0.24f, 0.28f, 0.34f)
        )
        val styles = CarBodyStyle.entries
        for (i in 0 until count) {
            val axisNS = i % 2 == 0
            val rc = CityWorld.ROAD_COORDS[i % CityWorld.ROAD_COORDS.size]
            val dir = if (rand.nextBoolean()) 1f else -1f
            val lanePos = if (axisNS) rc + dir * CityWorld.LANE_OFFSET else rc - dir * CityWorld.LANE_OFFSET
            val along = (rand.nextFloat() * 340f) - 170f
            val x = if (axisNS) lanePos else along
            val z = if (axisNS) along else lanePos
            // Avoid spawning right on top of player start
            if (distSq(x, z, px, pz) < 400f) continue
            val heading = when {
                axisNS && dir > 0 -> 0f
                axisNS && dir < 0 -> PI.toFloat()
                !axisNS && dir > 0 -> PI.toFloat() * 0.5f
                else -> -PI.toFloat() * 0.5f
            }
            val c = palette[i % palette.size]
            trafficCars.add(
                TrafficCar(
                    x = x, z = z, headingRad = heading,
                    speed = 11f + rand.nextFloat() * 5.5f,
                    axisNorthSouth = axisNS, dirSign = dir, roadCoord = rc,
                    bodyStyle = styles[i % styles.size],
                    colorR = c.first, colorG = c.second, colorB = c.third
                )
            )
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) lastMissionToast = null
        }

        // Time of day update
        timeOfDay = when (settings.timeOfDayMode) {
            TimeOfDayMode.DAY -> 0.50f
            TimeOfDayMode.SUNSET -> 0.74f
            TimeOfDayMode.NIGHT -> 0.02f
            TimeOfDayMode.AUTO -> (timeOfDay + dt * 0.0085f) % 1.0f
        }
        // Smooth night factor: 0.0 at noon (0.5), 1.0 at midnight (0.0/1.0)
        val sunElevation = -cos(timeOfDay * 2f * PI.toFloat()) // -1 midnight .. +1 noon
        nightFactor = ((-sunElevation + 0.22f) / 0.90f).coerceIn(0f, 1f)

        // Menu / Garage showcase mode — smooth interactive orbit turntable
        if (route != ScreenRoute.PLAYING) {
            val drag = input.garageDragDeltaX
            if (abs(drag) > 0.0001f) {
                showroomOrbitAngle += drag * 0.0065f
                input.garageDragDeltaX = 0f
                garageDragCooldown = 2.6f
            } else if (garageDragCooldown > 0f) {
                garageDragCooldown -= dt
            } else if (showroomAutoSpin) {
                showroomOrbitAngle += dt * 0.42f
            }
            steerVisualRad = sin(worldTime * 0.8f) * 0.08f
            wheelSpinRad = 0f
            bodyRollRad = 0f
            bodyPitchRad = 0f
            brakeLightsOn = false
            isNitroActive = false
            updateParticles(dt)
            return
        }

        if (isPaused) return

        // Update intersection traffic light timers
        CityWorld.updateSignals(dt)

        // Handle Race countdown
        var inputLocked = false
        if (gameMode == GameMode.CITY_RACE && raceCountdownSec > 0f) {
            raceCountdownSec -= dt
            val currInt = kotlin.math.ceil(raceCountdownSec).toInt().coerceAtLeast(0)
            if (currInt != raceLastCountdownInt && currInt <= 3) {
                raceLastCountdownInt = currInt
                onCountdownBeep?.invoke(currInt == 0)
            }
            inputLocked = raceCountdownSec > 0f
            if (inputLocked) {
                // Idle revving sound preview while waiting for green!
                rpmRatio = (0.18f + input.throttle * 0.55f).coerceIn(0.15f, 0.82f)
            }
        }

        if (!inputLocked) {
            if (gameMode == GameMode.CITY_RACE && !raceFinished) {
                raceTimeSec += dt
            }
            updatePlayerPhysics(dt)
            updateCoins(dt)
            updateRaceProgress(dt)
        }

        updateTraffic(dt)
        if (gameMode == GameMode.CITY_RACE) {
            updateRivals(dt, inputLocked)
        }
        updateParticles(dt)
        updateCamera(dt)
    }

    private fun updatePlayerPhysics(dt: Float) {
        val spec = activeSpec
        val cust = activeCustomization
        val topSpeedMs = cust.effectiveTopSpeed(spec) / 3.6f * 0.58f // Scaled visually for mini-city feel while displaying real km/h
        val accelScale = cust.effectiveAccel(spec)
        val handlingScale = cust.effectiveHandling(spec)
        val brakeScale = cust.effectiveBraking(spec)
        val nitroScale = cust.effectiveNitro(spec)

        val steerInput = input.steer.coerceIn(-1f, 1f)
        val gasInput = input.throttle.coerceIn(0f, 1f)
        val brakeInput = input.brake.coerceIn(0f, 1f)
        val reverseToggle = input.reverseGear

        // Nitro boost logic
        isNitroActive = input.nitroHeld && nitroCharge > 0.06f && gasInput > 0.1f && !reverseToggle
        if (isNitroActive) {
            nitroCharge = (nitroCharge - dt * 0.34f).coerceAtLeast(0f)
        } else {
            val driftRecharge = if (isDrifting) 0.18f else 0.055f
            nitroCharge = (nitroCharge + dt * driftRecharge).coerceAtMost(1f)
        }

        val maxFwd = topSpeedMs * (if (isNitroActive) 1.32f * (0.9f + 0.1f * nitroScale) else 1f)
        val maxRev = -topSpeedMs * 0.38f

        // Smooth front wheel visual steer angle (OpenGL +Z forward with +Y up means right-turn decreases heading)
        val targetWheelAngle = -steerInput * 0.50f
        steerVisualRad += (targetWheelAngle - steerVisualRad) * (dt * 12f).coerceAtMost(1f)

        val fwdX = sin(headingRad)
        val fwdZ = cos(headingRad)
        val rightX = -cos(headingRad)
        val rightZ = sin(headingRad)

        // Decompose velocity into car-local forward and lateral components
        var localFwd = vx * fwdX + vz * fwdZ
        var localLat = vx * rightX + vz * rightZ

        // Longitudinal acceleration / braking / reverse
        var accelCmd = 0f
        brakeLightsOn = false
        if (reverseToggle) {
            // In Reverse gear: Gas accelerates backwards, Brake slows down
            if (gasInput > 0.05f) {
                accelCmd = -18f * accelScale * gasInput
                brakeLightsOn = true
            }
            if (brakeInput > 0.05f) {
                accelCmd += 28f * brakeScale * brakeInput
                brakeLightsOn = true
            }
        } else {
            if (gasInput > 0.05f) {
                val boostMult = if (isNitroActive) 1.55f else 1f
                accelCmd = (23f * accelScale * boostMult) * gasInput
            }
            if (brakeInput > 0.05f) {
                brakeLightsOn = true
                if (localFwd > 1.2f) {
                    accelCmd -= 34f * brakeScale * brakeInput
                } else {
                    // Auto-reverse when holding brake from a standstill
                    accelCmd -= 15f * accelScale * brakeInput
                }
            }
        }

        localFwd += accelCmd * dt
        // Natural rolling resistance & aerodynamic drag
        val drag = if (gasInput < 0.05f) 1.6f else 0.32f
        localFwd *= (1f - (drag * dt).coerceAtMost(0.25f))
        localFwd = localFwd.coerceIn(maxRev, maxFwd)

        // Speed-sensitive steering yaw rate
        val speedAbs = abs(localFwd)
        val steerFactor = (speedAbs / 5.5f).coerceIn(0f, 1f) * (1f - (speedAbs / (maxFwd * 2.2f)).coerceIn(0f, 0.42f))
        val dirSign = if (localFwd >= -0.2f) 1f else -1f
        val yawRate = steerInput * 2.35f * handlingScale * steerFactor * dirSign
        headingRad -= yawRate * dt

        // Lateral tire grip (drifting lets rear kick out smoothly!)
        val handbrakeSlide = brakeInput > 0.45f && speedAbs > 10f && abs(steerInput) > 0.35f
        val grip = if (handbrakeSlide) 2.2f else if (isDrifting) 4.2f else 8.8f
        // Add subtle centrifugal drift kick on fast hard turns
        if (abs(steerInput) > 0.45f && speedAbs > 16f) {
            localLat -= steerInput * (speedAbs * 0.22f) * dt
        }
        localLat *= (1f - (grip * dt).coerceAtMost(0.92f))

        isDrifting = abs(localLat) > 2.4f && speedAbs > 10f
        if (isDrifting) {
            val dm = abs(localLat) * dt * 2.1f
            driftAccumMeters += dm
            pendingDriftMeters += dm
            driftBonusDisplay = (pendingDriftMeters * 0.45f).toInt()
        } else if (pendingDriftMeters > 6f) {
            val reward = (pendingDriftMeters * 0.45f).toInt().coerceIn(5, 350)
            sessionCoinsEarned += reward
            onDriftReward?.invoke(reward, pendingDriftMeters)
            pendingDriftMeters = 0f
            driftBonusDisplay = 0
        } else {
            pendingDriftMeters = 0f
            driftBonusDisplay = 0
        }

        // Reconstruct world velocity after yaw update
        val nFwdX = sin(headingRad)
        val nFwdZ = cos(headingRad)
        val nRightX = -cos(headingRad)
        val nRightZ = sin(headingRad)
        vx = nFwdX * localFwd + nRightX * localLat
        vz = nFwdZ * localFwd + nRightZ * localLat
        forwardSpeed = localFwd

        px += vx * dt
        pz += vz * dt
        wheelSpinRad += localFwd * dt / 0.34f

        // Smooth dynamic weight transfer (pitch squat/dive & corner lean!)
        val targetPitch = (-accelCmd * 0.0022f).coerceIn(-0.075f, 0.075f)
        val targetRoll = (-steerInput * (speedAbs / maxFwd).coerceIn(0f, 1f) * 0.085f).coerceIn(-0.095f, 0.095f)
        bodyPitchRad += (targetPitch - bodyPitchRad) * (dt * 9f).coerceAtMost(1f)
        bodyRollRad += (targetRoll - bodyRollRad) * (dt * 9f).coerceAtMost(1f)

        // World collisions (Buildings, Perimeter Seawall, Traffic)
        resolvePlayerCollisions(dt)

        // Display speed in authentic luxury supercar km/h scale
        val displayKmh = (abs(localFwd) / 0.58f) * 3.6f
        if (displayKmh > maxSpeedHitKmh) maxSpeedHitKmh = displayKmh
        val traveled = speedAbs * dt * 1.4f
        cruiseAccumMeters += traveled
        if (nightFactor > 0.55f) nightAccumMeters += traveled

        distanceEmitTimer += dt
        if (distanceEmitTimer >= 1.5f) {
            onDistanceTick?.invoke(cruiseAccumMeters, nightAccumMeters, maxSpeedHitKmh)
            cruiseAccumMeters = 0f
            nightAccumMeters = 0f
            distanceEmitTimer = 0f
        }

        // 7-speed Automatic Gearbox + smooth RPM sawtooth
        if (gearShiftCooldown > 0f) gearShiftCooldown -= dt
        val speedNorm = (displayKmh / cust.effectiveTopSpeed(spec)).coerceIn(0f, 1.35f)
        val desiredGear = when {
            reverseToggle || localFwd < -0.6f -> -1
            displayKmh < 38f -> 1
            displayKmh < 78f -> 2
            displayKmh < 118f -> 3
            displayKmh < 160f -> 4
            displayKmh < 204f -> 5
            displayKmh < 252f -> 6
            else -> 7
        }
        if (desiredGear != currentGear && desiredGear > 0 && currentGear > 0 && gearShiftCooldown <= 0f) {
            gearShiftCooldown = 0.28f
            onGearShift?.invoke()
            // Pop exhaust flame burst on upshift at full throttle
            if (gasInput > 0.65f && desiredGear > currentGear) {
                emitExhaustFlame(1.0f, 0.55f, 0.15f, 3)
            }
        }
        currentGear = desiredGear
        val band = if (desiredGear < 0) (speedNorm * 2.5f) else ((speedNorm * 6.8f) % 1.0f)
        rpmRatio = if (gasInput < 0.05f && displayKmh < 5f) {
            0.14f
        } else {
            (0.28f + band * 0.68f + (if (isNitroActive) 0.12f else 0f)).coerceIn(0.14f, 1.0f)
        }

        // Tire smoke & nitro flames
        smokeTimer += dt
        val pScale = settings.graphicsQuality.particleScale
        if (smokeTimer > (0.045f / pScale.coerceAtLeast(0.3f))) {
            smokeTimer = 0f
            if (isDrifting) {
                emitWheelSmoke(nFwdX, nFwdZ, nRightX, nRightZ)
            }
            if (isNitroActive) {
                emitExhaustFlame(0.22f, 0.78f, 1.0f, 2)
            }
        }
    }

    private fun resolvePlayerCollisions(dt: Float) {
        if (collisionCooldown > 0f) collisionCooldown -= dt
        val carRad = 1.65f

        // Perimeter luxury seawall barrier
        val limit = CityWorld.WORLD_HALF_EXTENT - 4f
        if (px > limit) { px = limit; vx = -abs(vx) * 0.45f; triggerHit(0.55f) }
        if (px < -limit) { px = -limit; vx = abs(vx) * 0.45f; triggerHit(0.55f) }
        if (pz > limit) { pz = limit; vz = -abs(vz) * 0.45f; triggerHit(0.55f) }
        if (pz < -limit) { pz = -limit; vz = abs(vz) * 0.45f; triggerHit(0.55f) }

        // Buildings AABB push-out
        for (i in CityWorld.buildings.indices) {
            val b = CityWorld.buildings[i]
            val nearX = px.coerceIn(b.x - b.halfW, b.x + b.halfW)
            val nearZ = pz.coerceIn(b.z - b.halfD, b.z + b.halfD)
            val dx = px - nearX
            val dz = pz - nearZ
            val dSq = dx * dx + dz * dz
            if (dSq < carRad * carRad) {
                val dist = sqrt(dSq).coerceAtLeast(0.001f)
                val nx = dx / dist
                val nz = dz / dist
                val overlap = carRad - dist + 0.08f
                px += nx * overlap
                pz += nz * overlap
                val impact = abs(vx * nx + vz * nz)
                vx = (vx - 1.45f * (vx * nx + vz * nz) * nx) * 0.58f
                vz = (vz - 1.45f * (vx * nx + vz * nz) * nz) * 0.58f
                if (impact > 4f) triggerHit((impact / 28f).coerceIn(0.2f, 1f))
            }
        }

        // Traffic car bump
        for (i in trafficCars.indices) {
            val t = trafficCars[i]
            val dx = px - t.x
            val dz = pz - t.z
            val dSq = dx * dx + dz * dz
            val minD = 3.1f
            if (dSq < minD * minD && dSq > 0.001f) {
                val dist = sqrt(dSq)
                val nx = dx / dist
                val nz = dz / dist
                val push = (minD - dist) * 0.7f
                px += nx * push
                pz += nz * push
                vx *= 0.68f
                vz *= 0.68f
                t.speed *= 0.4f
                triggerHit(0.45f)
            }
        }
    }

    private fun triggerHit(intensity: Float) {
        if (collisionCooldown <= 0f) {
            collisionCooldown = 0.28f
            lastCollisionIntensity = intensity
            onCollision?.invoke(intensity)
            // Spark burst
            for (k in 0 until 6) {
                spawnParticle(
                    px + (rand.nextFloat() - 0.5f) * 1.4f,
                    0.55f,
                    pz + (rand.nextFloat() - 0.5f) * 1.4f,
                    (rand.nextFloat() - 0.5f) * 8f,
                    2.0f + rand.nextFloat() * 4f,
                    (rand.nextFloat() - 0.5f) * 8f,
                    0.25f, 0.26f, -0.3f,
                    1.0f, 0.78f, 0.25f, 0.95f
                )
            }
        }
    }

    private fun updateCoins(dt: Float) {
        for (i in CityWorld.coins.indices) {
            val c = CityWorld.coins[i]
            c.bobPhase += dt * 3.1f
            if (c.collected) {
                c.respawnTimer -= dt
                if (c.respawnTimer <= 0f) c.collected = false
                continue
            }
            if (distSq(px, pz, c.x, c.z) < 11.5f) {
                c.collected = true
                c.respawnTimer = 24f
                val value = 120
                sessionCoinsEarned += value
                coinPickupCount++
                onCoinCollected?.invoke(value)
                for (k in 0 until 10) {
                    val a = (k / 10f) * 2f * PI.toFloat()
                    spawnParticle(
                        c.x, 1.3f, c.z,
                        cos(a) * 4.5f, 2.5f + rand.nextFloat() * 2.5f, sin(a) * 4.5f,
                        0.48f, 0.35f, 0.2f,
                        1.0f, 0.86f, 0.28f, 1.0f
                    )
                }
            }
        }
    }

    private fun updateTraffic(dt: Float) {
        val signals = CityWorld.signals
        for (i in trafficCars.indices) {
            val t = trafficCars[i]
            var shouldStop = false

            // Check upcoming intersection traffic light!
            for (s in signals) {
                val sigState = if (t.axisNorthSouth) s.nsState() else s.ewState()
                if (sigState == 0) continue // Green -> keep going
                if (t.axisNorthSouth) {
                    if (abs(t.roadCoord - s.cx) > 2f) continue
                    val distAhead = (s.cz - t.z) * t.dirSign
                    if (distAhead in 10.5f..21f) shouldStop = true
                } else {
                    if (abs(t.roadCoord - s.cz) > 2f) continue
                    val distAhead = (s.cx - t.x) * t.dirSign
                    if (distAhead in 10.5f..21f) shouldStop = true
                }
            }

            // Simple safe-spacing check behind player
            val dxp = px - t.x; val dzp = pz - t.z
            val forwardDot = dxp * sin(t.headingRad) + dzp * cos(t.headingRad)
            if (forwardDot in 2.5f..11f && distSq(px, pz, t.x, t.z) < 120f) {
                shouldStop = true
            }

            t.braking = shouldStop
            val targetSpeed = if (shouldStop) 0f else 12.5f
            t.speed += (targetSpeed - t.speed) * (dt * (if (shouldStop) 4.8f else 2.0f)).coerceAtMost(1f)
            t.x += sin(t.headingRad) * t.speed * dt
            t.z += cos(t.headingRad) * t.speed * dt
            t.wheelSpin += t.speed * dt / 0.34f

            // Seamless wrap-around at city outer boulevard
            val lim = CityWorld.WORLD_HALF_EXTENT - 2f
            if (t.z > lim) t.z = -lim
            if (t.z < -lim) t.z = lim
            if (t.x > lim) t.x = -lim
            if (t.x < -lim) t.x = lim
        }
    }

    private fun updateRivals(dt: Float, locked: Boolean) {
        val wps = CityWorld.raceWaypoints
        val playerProg = raceLap * 100f + raceNextWaypoint * 5f -
            sqrt(distSq(px, pz, wps[raceNextWaypoint].x, wps[raceNextWaypoint].z)) * 0.05f

        for (i in rivalCars.indices) {
            val r = rivalCars[i]
            if (locked) continue
            val target = wps[r.waypointIndex]
            val dx = target.x - r.x
            val dz = target.z - r.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 14f) {
                r.waypointIndex = (r.waypointIndex + 1) % wps.size
                if (r.waypointIndex == 1 && !r.finished) {
                    r.lap++
                    if (r.lap > raceTotalLaps) {
                        r.finished = true
                        r.finishTime = raceTimeSec
                    }
                }
            }
            val desiredHeading = atan2(dx, dz)
            val diff = wrapAngle(desiredHeading - r.headingRad)
            r.headingRad += diff * (dt * 4.5f).coerceAtMost(1f)
            r.steerVisual = diff.coerceIn(-0.45f, 0.45f)

            // Fair rubber-banding so races stay thrilling from lap 1 to lap 3!
            val baseSpeed = 24f + i * 2.2f
            val cornerSlow = (1f - abs(diff) * 0.55f).coerceIn(0.55f, 1.0f)
            val catchup = ((playerProg - r.progressScore) * 0.14f).coerceIn(-4f, 5.5f)
            val targetSpd = (baseSpeed + catchup) * cornerSlow
            r.speed += (targetSpd - r.speed) * (dt * 2.4f).coerceAtMost(1f)
            r.x += sin(r.headingRad) * r.speed * dt
            r.z += cos(r.headingRad) * r.speed * dt
            r.wheelSpin += r.speed * dt / 0.34f
            r.progressScore = r.lap * 100f + r.waypointIndex * 5f - dist * 0.05f
        }

        // Compute player race standing (1..4)
        var ahead = 0
        for (r in rivalCars) {
            if (r.progressScore > playerProg) ahead++
        }
        racePlayerPosition = (ahead + 1).coerceIn(1, 4)
    }

    private fun updateRaceProgress(dt: Float) {
        if (gameMode != GameMode.CITY_RACE || raceFinished) return
        val wp = CityWorld.raceWaypoints[raceNextWaypoint]
        if (distSq(px, pz, wp.x, wp.z) < 22f * 22f) {
            raceNextWaypoint = (raceNextWaypoint + 1) % CityWorld.raceWaypoints.size
            // Burst of celebratory sparks passing gate
            spawnParticle(px, 1.4f, pz, 0f, 3f, 0f, 0.35f, 1.2f, 2f, 0.25f, 0.85f, 1.0f, 0.85f)
            if (raceNextWaypoint == 1) {
                raceLap++
                if (raceLap > raceTotalLaps) {
                    raceFinished = true
                    raceLap = raceTotalLaps
                    val reward = when (racePlayerPosition) {
                        1 -> 3000
                        2 -> 1800
                        3 -> 1100
                        else -> 650
                    }
                    sessionCoinsEarned += reward
                    onRaceFinished?.invoke(
                        RaceFinishResult(
                            placement = racePlayerPosition,
                            totalTimeSec = raceTimeSec,
                            coinReward = reward,
                            isNewBest = false, // ViewModel computes against stored best
                            playerCarName = activeSpec.fullName
                        )
                    )
                } else {
                    showToast("LAP $raceLap / $raceTotalLaps")
                }
            }
        }
    }

    private fun emitWheelSmoke(fx: Float, fz: Float, rx: Float, rz: Float) {
        for (side in floatArrayOf(-0.85f, 0.85f)) {
            spawnParticle(
                px - fx * 1.25f + rx * side,
                0.22f,
                pz - fz * 1.25f + rz * side,
                (rand.nextFloat() - 0.5f) * 1.6f,
                0.9f + rand.nextFloat() * 0.7f,
                (rand.nextFloat() - 0.5f) * 1.6f,
                0.65f, 0.45f, 1.4f,
                0.85f, 0.87f, 0.90f, 0.42f
            )
        }
    }

    private fun emitExhaustFlame(r: Float, g: Float, b: Float, count: Int) {
        val fx = sin(headingRad)
        val fz = cos(headingRad)
        val rx = cos(headingRad)
        val rz = -sin(headingRad)
        for (i in 0 until count) {
            val side = if (i % 2 == 0) -0.42f else 0.42f
            spawnParticle(
                px - fx * 2.08f + rx * side,
                0.34f,
                pz - fz * 2.08f + rz * side,
                -fx * 6f + (rand.nextFloat() - 0.5f) * 1.1f,
                (rand.nextFloat() - 0.2f) * 0.8f,
                -fz * 6f + (rand.nextFloat() - 0.5f) * 1.1f,
                0.16f, 0.34f, -0.8f,
                r, g, b, 0.95f
            )
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        life: Float, size: Float, growRate: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.active = true
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.life = life; p.maxLife = life
        p.size = size; p.growRate = growRate
        p.r = r; p.g = g; p.b = b; p.a = a
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) { p.active = false; continue }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.size = (p.size + p.growRate * dt).coerceAtLeast(0.05f)
        }
    }

    private fun snapCameraBehindPlayer() {
        val fx = sin(headingRad); val fz = cos(headingRad)
        camX = px - fx * 8.2f
        camY = 3.2f
        camZ = pz - fz * 8.2f
        lookX = px + fx * 3.5f
        lookY = 1.0f
        lookZ = pz + fz * 3.5f
    }

    private fun updateCamera(dt: Float) {
        val fx = sin(headingRad); val fz = cos(headingRad)
        val speedNorm = (abs(forwardSpeed) / 40f).coerceIn(0f, 1f)
        val targetFov: Float
        val tx: Float; val ty: Float; val tz: Float
        val lx: Float; val ly: Float; val lz: Float

        when (cameraMode) {
            CameraMode.CHASE_CLOSE -> {
                val dist = 7.4f + speedNorm * 1.4f
                tx = px - fx * dist; ty = 2.85f + speedNorm * 0.35f; tz = pz - fz * dist
                lx = px + fx * 4.5f; ly = 1.05f; lz = pz + fz * 4.5f
                targetFov = 58f + speedNorm * 12f
            }
            CameraMode.CHASE_FAR -> {
                val dist = 11.4f + speedNorm * 1.8f
                tx = px - fx * dist; ty = 4.6f; tz = pz - fz * dist
                lx = px + fx * 5.0f; ly = 1.15f; lz = pz + fz * 5.0f
                targetFov = 62f + speedNorm * 10f
            }
            CameraMode.HOOD -> {
                tx = px + fx * 0.85f; ty = 1.18f; tz = pz + fz * 0.85f
                lx = px + fx * 18.0f; ly = 1.0f; lz = pz + fz * 18.0f
                targetFov = 68f + speedNorm * 11f
            }
            CameraMode.ORBIT -> {
                val ang = headingRad + sin(worldTime * 0.45f) * 0.72f + PI.toFloat()
                tx = px + sin(ang) * 9.5f; ty = 3.9f; tz = pz + cos(ang) * 9.5f
                lx = px; ly = 1.1f; lz = pz
                targetFov = 56f
            }
        }

        val followLerp = if (cameraMode == CameraMode.HOOD) 1f else (dt * 7.8f).coerceAtMost(1f)
        camX += (tx - camX) * followLerp
        camY += (ty - camY) * followLerp
        camZ += (tz - camZ) * followLerp
        lookX += (lx - lookX) * (dt * 12f).coerceAtMost(1f)
        lookY += (ly - lookY) * (dt * 12f).coerceAtMost(1f)
        lookZ += (lz - lookZ) * (dt * 12f).coerceAtMost(1f)
        camFov += (targetFov - camFov) * (dt * 5f).coerceAtMost(1f)
    }

    fun buildHudSnapshot(): HudSnapshot {
        val displayKmh = ((abs(forwardSpeed) / 0.58f) * 3.6f).toInt()
        val gearLabel = if (currentGear < 0) "R" else "D$currentGear"
        val mapRange = CityWorld.WORLD_HALF_EXTENT
        val dots = ArrayList<MiniMapDot>(32)
        for (i in trafficCars.indices) {
            val t = trafficCars[i]
            dots.add(MiniMapDot(t.x / mapRange, t.z / mapRange, 0))
        }
        if (gameMode == GameMode.FREE_DRIVE) {
            for (i in CityWorld.coins.indices) {
                val c = CityWorld.coins[i]
                if (!c.collected) dots.add(MiniMapDot(c.x / mapRange, c.z / mapRange, 1))
            }
        } else {
            for (r in rivalCars) {
                dots.add(MiniMapDot(r.x / mapRange, r.z / mapRange, 2))
            }
            val cp = CityWorld.raceWaypoints[raceNextWaypoint]
            dots.add(MiniMapDot(cp.x / mapRange, cp.z / mapRange, 3))
        }

        // Nearest intersection traffic light signal state
        var nearestLight = 0
        var bestDist = 38f * 38f
        for (s in CityWorld.signals) {
            val d = distSq(px, pz, s.cx, s.cz)
            if (d < bestDist) {
                bestDist = d
                nearestLight = if (abs(cos(headingRad)) > abs(sin(headingRad))) s.nsState() else s.ewState()
            }
        }

        return HudSnapshot(
            speedKmh = displayKmh,
            gearLabel = gearLabel,
            rpmRatio = rpmRatio,
            nitroRatio = nitroCharge,
            isNitroActive = isNitroActive,
            isReverseGear = input.reverseGear,
            isDrifting = isDrifting,
            driftBonusCoins = driftBonusDisplay,
            sessionCoinsEarned = sessionCoinsEarned,
            timeOfDayNormalized = timeOfDay,
            cameraMode = cameraMode,
            raceLap = raceLap,
            raceTotalLaps = raceTotalLaps,
            racePosition = racePlayerPosition,
            raceTimeSec = raceTimeSec,
            raceCountdown = if (gameMode == GameMode.CITY_RACE && raceCountdownSec > 0f)
                kotlin.math.ceil(raceCountdownSec).toInt() else 0,
            trafficLightColor = nearestLight,
            playerNx = px / mapRange,
            playerNz = pz / mapRange,
            playerHeadingRad = headingRad,
            miniMapDots = dots,
            missionToast = lastMissionToast,
            steeringWheelAngleDeg = input.steer * 110f
        )
    }

    private fun distSq(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx; val dz = az - bz
        return dx * dx + dz * dz
    }

    private fun wrapAngle(a: Float): Float {
        var res = a
        while (res > PI) res -= (2f * PI.toFloat())
        while (res < -PI) res += (2f * PI.toFloat())
        return res
    }
}

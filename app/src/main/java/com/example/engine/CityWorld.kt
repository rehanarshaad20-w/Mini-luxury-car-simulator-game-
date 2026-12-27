package com.example.engine

import kotlin.math.abs
import kotlin.random.Random

data class Building(
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val styleIndex: Int, // 0, 1, 2 for facade texture
    val isCylinder: Boolean,
    val hasCrown: Boolean,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val crownR: Float,
    val crownG: Float,
    val crownB: Float
) {
    val halfW: Float get() = width * 0.5f
    val halfD: Float get() = depth * 0.5f
}

data class StreetLampProp(val x: Float, val z: Float, val rotYDeg: Float)

data class TreeProp(val x: Float, val z: Float, val scale: Float, val rotYDeg: Float)

data class TrafficLightNode(
    val x: Float,
    val z: Float,
    val rotYDeg: Float,
    val controlsNorthSouth: Boolean,
    val intersectionIndex: Int
)

class IntersectionSignal(
    val cx: Float,
    val cz: Float,
    var timerSec: Float,
    val cyclePeriod: Float = 18f
) {
    // 0=Green, 1=Yellow, 2=Red for North-South traffic
    fun nsState(): Int {
        val t = timerSec % cyclePeriod
        return when {
            t < 7.0f -> 0
            t < 9.0f -> 1
            else -> 2
        }
    }

    // 0=Green, 1=Yellow, 2=Red for East-West traffic
    fun ewState(): Int {
        val t = timerSec % cyclePeriod
        return when {
            t < 9.0f -> 2
            t < 16.0f -> 0
            else -> 1
        }
    }
}

data class CoinPickup(
    val x: Float,
    val z: Float,
    var collected: Boolean = false,
    var respawnTimer: Float = 0f,
    var bobPhase: Float = 0f
)

data class RaceWaypoint(
    val x: Float,
    val z: Float,
    val headingRad: Float
)

object CityWorld {
    // 5x5 grid of roads spaced every 84m -> world spans -210..+210m (420m x 420m drivable luxury core)
    const val ROAD_SPACING = 84f
    const val ROAD_WIDTH = 18f
    const val HALF_ROAD = ROAD_WIDTH * 0.5f
    const val LANE_OFFSET = 4.5f
    const val WORLD_HALF_EXTENT = 210f
    val ROAD_COORDS = floatArrayOf(-168f, -84f, 0f, 84f, 168f)

    // Showroom sits cleanly outside the central traffic grid at elevated coordinates (no visual clutter)
    const val SHOWROOM_X = 0f
    const val SHOWROOM_Z = 0f

    val buildings: List<Building>
    val lamps: List<StreetLampProp>
    val trees: List<TreeProp>
    val signals: List<IntersectionSignal>
    val trafficLightNodes: List<TrafficLightNode>
    val coins: MutableList<CoinPickup>
    val raceWaypoints: List<RaceWaypoint>

    init {
        val rand = Random(2026L)
        val bList = mutableListOf<Building>()
        val lList = mutableListOf<StreetLampProp>()
        val tList = mutableListOf<TreeProp>()
        val sList = mutableListOf<IntersectionSignal>()
        val tlList = mutableListOf<TrafficLightNode>()

        // Populate city blocks between roads (4x4 blocks = 16 luxury city blocks!)
        for (ix in 0 until ROAD_COORDS.size - 1) {
            for (iz in 0 until ROAD_COORDS.size - 1) {
                val blockMinX = ROAD_COORDS[ix] + HALF_ROAD + 4f
                val blockMaxX = ROAD_COORDS[ix + 1] - HALF_ROAD - 4f
                val blockMinZ = ROAD_COORDS[iz] + HALF_ROAD + 4f
                val blockMaxZ = ROAD_COORDS[iz + 1] - HALF_ROAD - 4f
                val bcx = (blockMinX + blockMaxX) * 0.5f
                val bcz = (blockMinZ + blockMaxZ) * 0.5f

                // Tall landmark skyscraper cluster in each block
                val isDowntown = abs(bcx) < 90f && abs(bcz) < 90f
                val towerCount = if (isDowntown) 2 else 3
                for (ti in 0 until towerCount) {
                    val ox = when (ti) {
                        0 -> if (isDowntown) -13f else -14f
                        1 -> if (isDowntown) 14f else 14f
                        else -> 0f
                    }
                    val oz = when (ti) {
                        0 -> -11f
                        1 -> 12f
                        else -> 13f
                    }
                    val w = if (isDowntown) 20f + rand.nextFloat() * 8f else 16f + rand.nextFloat() * 9f
                    val d = if (isDowntown) 20f + rand.nextFloat() * 8f else 16f + rand.nextFloat() * 9f
                    val h = (if (isDowntown) 46f else 28f) + rand.nextFloat() * (if (isDowntown) 58f else 36f)
                    val style = rand.nextInt(3)
                    val isCyl = isDowntown && ti == 0 && rand.nextFloat() < 0.45f
                    val (tr, tg, tb) = when (style) {
                        0 -> Triple(0.92f, 0.96f, 1.04f)
                        1 -> Triple(1.04f, 0.96f, 0.86f)
                        else -> Triple(0.84f, 0.88f, 0.96f)
                    }
                    val crownColor = when (rand.nextInt(3)) {
                        0 -> Triple(0.96f, 0.78f, 0.30f) // Champagne gold crown
                        1 -> Triple(0.24f, 0.76f, 1.00f) // Cyan skyline crown
                        else -> Triple(0.95f, 0.96f, 1.0f) // Platinum LED crown
                    }
                    bList.add(
                        Building(
                            x = bcx + ox,
                            z = bcz + oz,
                            width = w,
                            depth = d,
                            height = h,
                            styleIndex = style,
                            isCylinder = isCyl,
                            hasCrown = h > 42f,
                            tintR = tr, tintG = tg, tintB = tb,
                            crownR = crownColor.first, crownG = crownColor.second, crownB = crownColor.third
                        )
                    )
                }

                // Palm trees lining block corners for luxury resort-city ambiance
                val treeCorners = listOf(
                    Pair(blockMinX + 2.2f, blockMinZ + 2.2f),
                    Pair(blockMaxX - 2.2f, blockMinZ + 2.2f),
                    Pair(blockMinX + 2.2f, blockMaxZ - 2.2f),
                    Pair(blockMaxX - 2.2f, blockMaxZ - 2.2f)
                )
                for ((tx, tz) in treeCorners) {
                    tList.add(TreeProp(tx, tz, 0.88f + rand.nextFloat() * 0.36f, rand.nextFloat() * 360f))
                }
            }
        }

        // Sleek streetlamps along main boulevards
        for (rc in ROAD_COORDS) {
            for (pos in -152..152 step 42) {
                if (ROAD_COORDS.any { abs(it - pos) < 15f }) continue
                lList.add(StreetLampProp(rc - HALF_ROAD - 1.4f, pos.toFloat(), 0f))
                lList.add(StreetLampProp(rc + HALF_ROAD + 1.4f, pos.toFloat(), 180f))
                lList.add(StreetLampProp(pos.toFloat(), rc - HALF_ROAD - 1.4f, 270f))
                lList.add(StreetLampProp(pos.toFloat(), rc + HALF_ROAD + 1.4f, 90f))
            }
        }

        // Intersections & real cycling traffic lights
        var signalIdx = 0
        for (rx in ROAD_COORDS) {
            for (rz in ROAD_COORDS) {
                val isInner = abs(rx) < 160f && abs(rz) < 160f
                if (!isInner) continue
                sList.add(IntersectionSignal(rx, rz, timerSec = (signalIdx * 3.7f) % 18f))
                val off = HALF_ROAD + 1.8f
                tlList.add(TrafficLightNode(rx + off, rz - off, 180f, true, signalIdx))
                tlList.add(TrafficLightNode(rx - off, rz + off, 0f, true, signalIdx))
                tlList.add(TrafficLightNode(rx + off, rz + off, 270f, false, signalIdx))
                tlList.add(TrafficLightNode(rx - off, rz - off, 90f, false, signalIdx))
                signalIdx++
            }
        }

        buildings = bList
        lamps = lList
        trees = tList
        signals = sList
        trafficLightNodes = tlList

        // Floating golden coin rings placed down scenic luxury boulevards
        val cList = mutableListOf<CoinPickup>()
        var phase = 0f
        for (rc in listOf(-84f, 0f, 84f)) {
            for (z in listOf(-126f, -42f, 42f, 126f)) {
                cList.add(CoinPickup(rc + 4.2f, z, bobPhase = phase))
                phase += 0.65f
            }
        }
        for (x in listOf(-126f, -42f, 42f, 126f)) {
            cList.add(CoinPickup(x, 4.2f, bobPhase = phase))
            cList.add(CoinPickup(x, -88.2f, bobPhase = phase + 0.4f))
            phase += 0.55f
        }
        coins = cList

        // Sweeping outer+downtown 3-lap Grand Prix racing circuit (closed loop around main avenues)
        val rawPts = listOf(
            Pair(0f, -168f),
            Pair(84f, -168f),
            Pair(168f, -168f),
            Pair(168f, -84f),
            Pair(168f, 0f),
            Pair(84f, 0f),
            Pair(84f, 84f),
            Pair(84f, 168f),
            Pair(0f, 168f),
            Pair(-84f, 168f),
            Pair(-168f, 168f),
            Pair(-168f, 84f),
            Pair(-168f, 0f),
            Pair(-84f, 0f),
            Pair(-84f, -84f),
            Pair(-84f, -168f)
        )
        raceWaypoints = rawPts.mapIndexed { idx, p ->
            val next = rawPts[(idx + 1) % rawPts.size]
            val heading = kotlin.math.atan2(next.first - p.first, next.second - p.second)
            RaceWaypoint(p.first, p.second, heading)
        }
    }

    fun updateSignals(dt: Float) {
        for (i in signals.indices) {
            signals[i].timerSec = (signals[i].timerSec + dt) % signals[i].cyclePeriod
        }
    }
}

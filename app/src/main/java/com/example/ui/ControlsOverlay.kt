package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SteeringMode
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ChampagneBright
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MistGrey
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.RacingCrimson
import kotlin.math.atan2

@Composable
fun ControlsOverlay(
    steeringMode: SteeringMode,
    isReverseGear: Boolean,
    nitroRatio: Float,
    isNitroActive: Boolean,
    onSteerChange: (Float) -> Unit,
    onThrottleChange: (Float) -> Unit,
    onBrakeChange: (Float) -> Unit,
    onNitroChange: (Boolean) -> Unit,
    onHornChange: (Boolean) -> Unit,
    onToggleReverse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        // LEFT SIDE: Steering Wheel / Arrow Buttons / Tilt Badge
        Box(modifier = Modifier.align(Alignment.BottomStart)) {
            when (steeringMode) {
                SteeringMode.WHEEL -> LuxurySteeringWheel(onSteerChange = onSteerChange)
                SteeringMode.BUTTONS -> ArrowSteerPad(onSteerChange = onSteerChange)
                SteeringMode.TILT -> TiltIndicatorPill()
            }
        }

        // Bottom-left utility: Horn button above or beside steering
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = if (steeringMode == SteeringMode.WHEEL) 156.dp else 172.dp, bottom = 8.dp)
        ) {
            HoldIconCircleButton(
                icon = { Icon(Icons.Default.Campaign, contentDescription = stringResource(R.string.desc_horn_button), tint = ChampagneGold, modifier = Modifier.size(22.dp)) },
                borderColor = ChampagneGold.copy(alpha = 0.55f),
                testTag = "horn_button",
                onHold = onHornChange
            )
        }

        // RIGHT SIDE: Nitro + Gear R/D + Brake/Reverse + Accelerator pedals
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                NitroBoostButton(
                    ratio = nitroRatio,
                    active = isNitroActive,
                    onHold = onNitroChange
                )
                GearToggleChip(
                    isReverse = isReverseGear,
                    onToggle = onToggleReverse
                )
            }

            PedalButton(
                label = if (isReverseGear) "BRK" else "BRK\nREV",
                accent = RacingCrimson,
                widthDp = 68,
                heightDp = 96,
                contentDesc = stringResource(R.string.desc_brake_pedal),
                testTag = "brake_pedal",
                onPressChanged = { pressed -> onBrakeChange(if (pressed) 1f else 0f) }
            )

            PedalButton(
                label = if (isReverseGear) "REV" else "GAS",
                accent = if (isReverseGear) ChampagneGold else ElectricCyan,
                widthDp = 76,
                heightDp = 128,
                contentDesc = stringResource(R.string.desc_gas_pedal),
                testTag = "gas_pedal",
                onPressChanged = { pressed -> onThrottleChange(if (pressed) 1f else 0f) }
            )
        }
    }
}

@Composable
private fun LuxurySteeringWheel(onSteerChange: (Float) -> Unit) {
    var visualAngleDeg by remember { mutableFloatStateOf(0f) }
    val desc = stringResource(R.string.desc_steering_wheel)

    Box(
        modifier = Modifier
            .size(144.dp)
            .semantics { contentDescription = desc }
            .testTag("steering_wheel_control")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    var prevAngle = atan2(down.position.y - cy, down.position.x - cx)
                    var accumDeg = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()

                        val curAngle = atan2(change.position.y - cy, change.position.x - cx)
                        var delta = curAngle - prevAngle
                        while (delta > Math.PI) delta -= (2f * Math.PI.toFloat())
                        while (delta < -Math.PI) delta += (2f * Math.PI.toFloat())
                        prevAngle = curAngle

                        accumDeg = (accumDeg + Math.toDegrees(delta.toDouble()).toFloat()).coerceIn(-115f, 115f)
                        visualAngleDeg = accumDeg
                        onSteerChange((accumDeg / 95f).coerceIn(-1f, 1f))
                    }
                    visualAngleDeg = 0f
                    onSteerChange(0f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.44f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)

            // Soft backdrop disk for contrast over bright asphalt
            drawCircle(
                color = ObsidianGlass.copy(alpha = 0.55f),
                radius = radius + 12f,
                center = center
            )

            rotate(degrees = visualAngleDeg, pivot = center) {
                // Spokes
                val spokeColor = Color(0xFF2B3242)
                drawLine(spokeColor, Offset(center.x - radius * 0.92f, center.y), Offset(center.x + radius * 0.92f, center.y), strokeWidth = 20f, cap = StrokeCap.Round)
                drawLine(spokeColor, center, Offset(center.x, center.y + radius * 0.92f), strokeWidth = 22f, cap = StrokeCap.Round)

                // Outer stitched leather rim
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF33394A), Color(0xFF14171F)),
                        center = center,
                        radius = radius + 12f
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 22f)
                )
                // Champagne rim inner bevel highlight
                drawCircle(
                    color = ChampagneGold.copy(alpha = 0.50f),
                    radius = radius - 10f,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
                // Signature gold 12-o'clock center stripe!
                drawRoundRect(
                    color = ChampagneBright,
                    topLeft = Offset(center.x - 6f, center.y - radius - 10f),
                    size = Size(12f, 20f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                // Center boss hub with champagne ring
                drawCircle(color = ObsidianDeep, radius = radius * 0.34f, center = center)
                drawCircle(color = ChampagneGold, radius = radius * 0.34f, center = center, style = Stroke(width = 4f))
                drawCircle(color = ChampagneGold.copy(alpha = 0.78f), radius = radius * 0.11f, center = center)
            }
        }
    }
}

@Composable
private fun ArrowSteerPad(onSteerChange: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HoldSteerArrow(isLeft = true, onHold = { pressed -> onSteerChange(if (pressed) -1f else 0f) })
        HoldSteerArrow(isLeft = false, onHold = { pressed -> onSteerChange(if (pressed) 1f else 0f) })
    }
}

@Composable
private fun HoldSteerArrow(isLeft: Boolean, onHold: (Boolean) -> Unit) {
    var held by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (held) ChampagneGold.copy(alpha = 0.32f) else ObsidianGlass)
            .border(1.5.dp, if (held) ChampagneBright else ChampagneGold.copy(alpha = 0.48f), RoundedCornerShape(18.dp))
            .testTag(if (isLeft) "steer_left_button" else "steer_right_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    onHold(true)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                    }
                    held = false
                    onHold(false)
                }
            }
    ) {
        Icon(
            imageVector = if (isLeft) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = if (isLeft) "Steer left" else "Steer right",
            tint = if (held) ChampagneBright else Alabaster,
            modifier = Modifier.size(38.dp)
        )
    }
}

@Composable
private fun TiltIndicatorPill() {
    Surface(
        color = ObsidianGlass,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(1.dp, ChampagneGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(Icons.Default.ScreenRotation, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
            Text("TILT STEER", style = MaterialTheme.typography.labelLarge, color = Alabaster)
        }
    }
}

@Composable
private fun PedalButton(
    label: String,
    accent: Color,
    widthDp: Int,
    heightDp: Int,
    contentDesc: String,
    testTag: String,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    if (pressed) listOf(accent.copy(alpha = 0.48f), ObsidianDeep.copy(alpha = 0.90f))
                    else listOf(Color(0xCC1E2432), ObsidianGlass)
                )
            )
            .border(
                width = if (pressed) 2.dp else 1.2.dp,
                color = if (pressed) accent else accent.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp)
            )
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                    }
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(vertical = 10.dp)
        ) {
            // Brushed aluminum horizontal grip ribs
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .width((widthDp - 24).dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (pressed) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f))
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (pressed) Alabaster else accent,
                fontSize = 13.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NitroBoostButton(
    ratio: Float,
    active: Boolean,
    onHold: (Boolean) -> Unit
) {
    val desc = stringResource(R.string.desc_nitro_button)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (active) ElectricCyan.copy(alpha = 0.40f) else ObsidianGlass)
            .semantics { contentDescription = desc }
            .testTag("nitro_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onHold(true)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                    }
                    onHold(false)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            drawCircle(color = Color.White.copy(alpha = 0.14f), style = Stroke(width = 5f))
            drawArc(
                color = if (active) Color.White else ElectricCyan,
                startAngle = -90f,
                sweepAngle = ratio.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                style = Stroke(width = 5.5f, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Bolt, contentDescription = null, tint = if (active) Alabaster else ElectricCyan, modifier = Modifier.size(20.dp))
            Text("NOS", style = MaterialTheme.typography.labelSmall, color = Alabaster, fontSize = 9.sp)
        }
    }
}

@Composable
private fun GearToggleChip(
    isReverse: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        color = if (isReverse) RacingCrimson.copy(alpha = 0.85f) else ObsidianGlass,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .border(1.2.dp, if (isReverse) Alabaster.copy(alpha = 0.7f) else ChampagneGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .testTag("gear_toggle_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (isReverse) "R" else "D",
                style = MaterialTheme.typography.titleLarge,
                color = if (isReverse) Alabaster else ChampagneBright,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun HoldIconCircleButton(
    icon: @Composable () -> Unit,
    borderColor: Color,
    testTag: String,
    onHold: (Boolean) -> Unit
) {
    var held by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(if (held) ChampagneGold.copy(alpha = 0.30f) else ObsidianGlass)
            .border(1.2.dp, if (held) ChampagneBright else borderColor, CircleShape)
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    onHold(true)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                    }
                    held = false
                    onHold(false)
                }
            }
    ) {
        icon()
    }
}

package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.HudSnapshot
import com.example.data.MissionCatalog
import com.example.data.MissionProgressEntity
import com.example.data.RaceFinishResult
import com.example.data.SteeringMode
import com.example.data.TimeOfDayMode
import com.example.ui.theme.Alabaster
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.ChampagneBright
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MistGrey
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.SlateBorder
import java.util.Locale

@Composable
fun GameHudOverlay(
    uiState: UiState,
    hud: HudSnapshot,
    onCycleCamera: () -> Unit,
    onCycleTimeOfDay: () -> Unit,
    onToggleHeadlights: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        // TOP LEFT: Mini-map radar + Coin balance + Traffic Light status badge
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            MiniMapRadar(hud = hud)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CoinBalancePill(coins = uiState.coins)
                if (uiState.gameMode == GameMode.CITY_RACE) {
                    Surface(
                        color = ObsidianGlass.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text("P${hud.racePosition}/4", style = MaterialTheme.typography.titleLarge, color = ChampagneBright)
                            Text("LAP ${hud.raceLap}/${hud.raceTotalLaps}", style = MaterialTheme.typography.labelLarge, color = Alabaster)
                            Text(formatRaceTime(hud.raceTimeSec), style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        }
                    }
                } else {
                    // Nearest Traffic Light Indicator Pill
                    TrafficLightPill(state = hud.trafficLightColor)
                }
            }
        }

        // TOP CENTER: Speedometer Telemetry Cluster + Drift / Mission banner
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            SpeedometerCluster(hud = hud)
            AnimatedVisibility(visible = hud.isDrifting && hud.driftBonusCoins > 0) {
                Surface(
                    color = ChampagneGold.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "DRIFT +${hud.driftBonusCoins}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }
            AnimatedVisibility(visible = hud.missionToast != null) {
                Surface(
                    color = ObsidianCard.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(top = 4.dp).border(1.dp, ChampagneGold, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = hud.missionToast ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneBright,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // TOP RIGHT: Camera, Day/Night, Headlights, Restart, Pause
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            HeaderIconChip(
                icon = when (uiState.settings.timeOfDayMode) {
                    TimeOfDayMode.DAY -> Icons.Default.WbSunny
                    TimeOfDayMode.NIGHT -> Icons.Default.DarkMode
                    else -> Icons.Default.BrightnessAuto
                },
                contentDesc = stringResource(R.string.desc_day_night_button),
                testTag = "hud_day_night_button",
                tint = ChampagneBright,
                onClick = onCycleTimeOfDay
            )
            HeaderIconChip(
                icon = Icons.Default.Highlight,
                contentDesc = stringResource(R.string.desc_headlights_button),
                testTag = "hud_headlights_button",
                tint = if (uiState.settings.headlightsOn) ElectricCyan else MistGrey,
                onClick = onToggleHeadlights
            )
            HeaderIconChip(
                icon = Icons.Default.Videocam,
                contentDesc = stringResource(R.string.desc_camera_button),
                testTag = "hud_camera_button",
                onClick = onCycleCamera
            )
            HeaderIconChip(
                icon = Icons.Default.Refresh,
                contentDesc = stringResource(R.string.action_restart),
                testTag = "hud_restart_button",
                onClick = onRestart
            )
            HeaderIconChip(
                icon = Icons.Default.Pause,
                contentDesc = stringResource(R.string.desc_pause_button),
                testTag = "hud_pause_button",
                tint = ChampagneGold,
                onClick = onPause
            )
        }

        // CENTER: Race 3-2-1 Countdown
        if (hud.raceCountdown > 0) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                Text(
                    text = "${hud.raceCountdown}",
                    style = MaterialTheme.typography.displayLarge,
                    color = ChampagneBright,
                    fontSize = 86.sp
                )
            }
        }
    }
}

@Composable
private fun SpeedometerCluster(hud: HudSnapshot) {
    Surface(
        color = ObsidianGlass.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${hud.speedKmh}",
                    style = MaterialTheme.typography.displayMedium,
                    color = if (hud.isNitroActive) ElectricCyan else Alabaster,
                    fontSize = 30.sp,
                    lineHeight = 30.sp
                )
                Text("KM/H", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.padding(bottom = 3.dp))
                Surface(
                    color = if (hud.isReverseGear) RacingCrimson else ChampagneGold.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = hud.gearLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.isReverseGear) Alabaster else ChampagneBright,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            // RPM LED bar
            LinearProgressIndicator(
                progress = { hud.rpmRatio.coerceIn(0f, 1f) },
                color = when {
                    hud.rpmRatio > 0.86f -> RacingCrimson
                    hud.rpmRatio > 0.65f -> ChampagneBright
                    else -> ElectricCyan
                },
                trackColor = ObsidianDeep,
                modifier = Modifier.width(126.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun TrafficLightPill(state: Int) {
    Surface(
        color = ObsidianGlass.copy(alpha = 0.82f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(if (state == 2) RacingCrimson else Color(0xFF3A1A1E)))
            Box(Modifier.size(9.dp).clip(CircleShape).background(if (state == 1) AmberSignal else Color(0xFF3B3016)))
            Box(Modifier.size(9.dp).clip(CircleShape).background(if (state == 0) EmeraldSignal else Color(0xFF153824)))
        }
    }
}

@Composable
private fun MiniMapRadar(hud: HudSnapshot) {
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .background(ObsidianGlass.copy(alpha = 0.84f))
            .border(1.5.dp, ChampagneGold.copy(alpha = 0.58f), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width; val h = size.height
            val cx = w * 0.5f; val cy = h * 0.5f

            // Subtle boulevard grid lines
            val roadColor = Color.White.copy(alpha = 0.16f)
            for (f in floatArrayOf(0.15f, 0.32f, 0.5f, 0.68f, 0.85f)) {
                drawLine(roadColor, Offset(f * w, 0f), Offset(f * w, h), strokeWidth = 1.6f)
                drawLine(roadColor, Offset(0f, f * h), Offset(w, f * h), strokeWidth = 1.6f)
            }

            // World dots (traffic=grey, coin=gold, rival=red, checkpoint=cyan ring)
            for (d in hud.miniMapDots) {
                val dx = (-d.nx * 0.44f + 0.5f) * w
                val dz = (-d.nz * 0.44f + 0.5f) * h
                when (d.type) {
                    0 -> drawCircle(Color.White.copy(alpha = 0.45f), 2.3f, Offset(dx, dz))
                    1 -> drawCircle(ChampagneBright, 3.2f, Offset(dx, dz))
                    2 -> drawCircle(RacingCrimson, 4.2f, Offset(dx, dz))
                    3 -> drawCircle(ElectricCyan, 5.5f, Offset(dx, dz), style = Stroke(width = 2.2f))
                }
            }

            // Player directional chevron
            val px = (-hud.playerNx * 0.44f + 0.5f) * w
            val pz = (-hud.playerNz * 0.44f + 0.5f) * h
            val deg = Math.toDegrees(hud.playerHeadingRad.toDouble()).toFloat()
            rotate(degrees = -deg, pivot = Offset(px, pz)) {
                val path = Path().apply {
                    moveTo(px, pz - 7f)
                    lineTo(px - 4.5f, pz + 4.5f)
                    lineTo(px + 4.5f, pz + 4.5f)
                    close()
                }
                drawPath(path, color = ElectricCyan)
            }
            // Radar outer accent ring
            drawCircle(ChampagneGold.copy(alpha = 0.18f), radius = w * 0.5f, center = Offset(cx, cy), style = Stroke(width = 1f))
        }
    }
}

@Composable
fun PauseModal(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(ObsidianDeep.copy(alpha = 0.72f))
    ) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 360.dp)
                .border(1.4.dp, ChampagneGold.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(22.dp)
            ) {
                Text(stringResource(R.string.label_pause).uppercase(), style = MaterialTheme.typography.headlineLarge, color = ChampagneBright)
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
                ) {
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_restart_button")
                ) {
                    Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.titleLarge, color = Alabaster)
                }
                OutlinedButton(
                    onClick = onSettings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
                ) {
                    Text(stringResource(R.string.label_settings).uppercase(), style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button")
                ) {
                    Text(stringResource(R.string.action_main_menu), style = MaterialTheme.typography.titleLarge, color = MistGrey)
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    settings: GameSettings,
    onUpdate: (GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(ObsidianDeep.copy(alpha = 0.78f)).padding(16.dp)
    ) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .fillMaxWidth(0.84f)
                .border(1.2.dp, ChampagneGold.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.label_settings).uppercase(), style = MaterialTheme.typography.headlineMedium, color = ChampagneBright)
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianDeep),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(40.dp).testTag("settings_close_button")
                    ) {
                        Text(stringResource(R.string.action_close), style = MaterialTheme.typography.labelLarge)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(232.dp)
                ) {
                    item {
                        Text("CONTROLS", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            SteeringMode.entries.forEach { mode ->
                                SegmentedChoice(
                                    label = mode.label,
                                    selected = settings.steeringMode == mode,
                                    onClick = { onUpdate(settings.copy(steeringMode = mode)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    item {
                        Text("GRAPHICS QUALITY (Low-End Phone Optimization)", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            GraphicsQuality.entries.forEach { q ->
                                SegmentedChoice(
                                    label = q.label,
                                    selected = settings.graphicsQuality == q,
                                    onClick = { onUpdate(settings.copy(graphicsQuality = q)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    item {
                        Text("DAY & NIGHT SYSTEM", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            TimeOfDayMode.entries.forEach { t ->
                                SegmentedChoice(
                                    label = t.label,
                                    selected = settings.timeOfDayMode == t,
                                    onClick = { onUpdate(settings.copy(timeOfDayMode = t)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Master Audio ${(settings.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = Alabaster)
                                Slider(
                                    value = settings.masterVolume,
                                    onValueChange = { onUpdate(settings.copy(masterVolume = it)) },
                                    colors = SliderDefaults.colors(thumbColor = ChampagneBright, activeTrackColor = ChampagneGold)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Engine Volume ${(settings.engineVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = Alabaster)
                                Slider(
                                    value = settings.engineVolume,
                                    onValueChange = { onUpdate(settings.copy(engineVolume = it)) },
                                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("AI Traffic & Signals", style = MaterialTheme.typography.bodyLarge, color = Alabaster)
                            Switch(
                                checked = settings.trafficEnabled,
                                onCheckedChange = { onUpdate(settings.copy(trafficEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianDeep, checkedTrackColor = ChampagneGold)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Haptic Feedback", style = MaterialTheme.typography.bodyLarge, color = Alabaster)
                            Switch(
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { onUpdate(settings.copy(hapticsEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianDeep, checkedTrackColor = ChampagneGold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ChampagneGold else ObsidianDeep)
            .border(1.dp, if (selected) ChampagneBright else SlateBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ObsidianDeep else Alabaster,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun MissionsModal(
    missions: Map<String, MissionProgressEntity>,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(ObsidianDeep.copy(alpha = 0.78f)).padding(16.dp)
    ) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .fillMaxWidth(0.84f)
                .border(1.2.dp, ChampagneGold.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = ChampagneBright)
                        Text(stringResource(R.string.label_missions).uppercase(), style = MaterialTheme.typography.headlineMedium, color = ChampagneBright)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianDeep),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(40.dp).testTag("missions_close_button")
                    ) {
                        Text(stringResource(R.string.action_close), style = MaterialTheme.typography.labelLarge)
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(226.dp)) {
                    items(MissionCatalog.missions, key = { it.id }) { m ->
                        val st = missions[m.id]
                        val prog = st?.progress ?: 0
                        val done = st?.completed ?: false
                        val ratio = (prog.toFloat() / m.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Surface(
                            color = ObsidianDeep,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (done) EmeraldSignal.copy(alpha = 0.6f) else SlateBorder, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(m.title, style = MaterialTheme.typography.titleMedium, color = Alabaster)
                                    if (done) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = EmeraldSignal, modifier = Modifier.size(16.dp))
                                            Text("CLAIMED", style = MaterialTheme.typography.labelSmall, color = EmeraldSignal)
                                        }
                                    } else {
                                        Text("+${m.rewardCoins} C", style = MaterialTheme.typography.labelLarge, color = ChampagneBright)
                                    }
                                }
                                Text(m.description, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = if (done) EmeraldSignal else ElectricCyan,
                                    trackColor = ObsidianCard,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RaceFinishOverlay(
    result: RaceFinishResult,
    onRaceAgain: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(ObsidianDeep.copy(alpha = 0.80f))
    ) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 420.dp)
                .border(1.8.dp, ChampagneGold, RoundedCornerShape(24.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                val suffix = when (result.placement) { 1 -> "ST"; 2 -> "ND"; 3 -> "RD"; else -> "TH" }
                Text("RACE COMPLETE", style = MaterialTheme.typography.labelLarge, color = ChampagneGold, letterSpacing = 2.sp)
                Text("${result.placement}$suffix PLACE", style = MaterialTheme.typography.displayMedium, color = if (result.placement == 1) ChampagneBright else Alabaster)
                Text(result.playerCarName, style = MaterialTheme.typography.bodyLarge, color = MistGrey)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TIME", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Text(formatRaceTime(result.totalTimeSec), style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("REWARD", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Text("+${result.coinReward} C", style = MaterialTheme.typography.titleLarge, color = ChampagneBright)
                    }
                }
                if (result.isNewBest) {
                    Text("NEW BEST LAP RECORD!", style = MaterialTheme.typography.labelLarge, color = EmeraldSignal)
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("MENU", style = MaterialTheme.typography.labelLarge, color = Alabaster)
                    }
                    Button(
                        onClick = onRaceAgain,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianDeep),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_race_again), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private fun formatRaceTime(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    val ms = ((sec - total) * 100).toInt().coerceIn(0, 99)
    return String.format(Locale.US, "%d:%02d.%02d", m, s, ms)
}

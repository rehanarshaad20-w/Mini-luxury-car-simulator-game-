package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CarCatalog
import com.example.data.CarCustomizationState
import com.example.data.CarSpec
import com.example.data.PaintPalette
import com.example.data.SpoilerStyle
import com.example.data.WheelStyle
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ChampagneBright
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MistGrey
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder

@Composable
fun MainMenuOverlay(
    uiState: UiState,
    onFreeDrive: () -> Unit,
    onCityRace: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCar = CarCatalog.byId(uiState.selectedCarId)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_luxury_city_banner_1798330278973)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0.0f to ObsidianDeep.copy(alpha = 0.88f),
                    0.46f to ObsidianDeep.copy(alpha = 0.42f),
                    1.0f to Color.Transparent
                )
            )
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Top-right Coin Wallet + Missions + Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            CoinBalancePill(coins = uiState.coins)
            HeaderIconChip(
                icon = Icons.Default.EmojiEvents,
                contentDesc = stringResource(R.string.label_missions),
                testTag = "menu_missions_button",
                onClick = onOpenMissions
            )
            HeaderIconChip(
                icon = Icons.Default.Settings,
                contentDesc = stringResource(R.string.label_settings),
                testTag = "menu_settings_button",
                onClick = onOpenSettings
            )
        }

        // Bottom-right subtle showroom label + drag hint
        Surface(
            color = ObsidianGlass.copy(alpha = 0.78f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .border(1.dp, ChampagneGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = activeCar.brand.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = activeCar.model,
                    style = MaterialTheme.typography.titleMedium,
                    color = Alabaster
                )
                Text(
                    text = "Drag to spin 3D • ${activeCar.soundType.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGrey,
                    fontSize = 10.sp
                )
            }
        }

        // Left floating luxury brand header + mode selector stack
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .widthIn(max = 310.dp)
                .padding(vertical = 4.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.menu_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    letterSpacing = 2.4.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "MINI LUXURY",
                    style = MaterialTheme.typography.displayMedium,
                    color = Alabaster,
                    fontSize = 36.sp,
                    lineHeight = 36.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DRIVE",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ChampagneBright,
                        fontSize = 26.sp
                    )
                    Surface(
                        color = ChampagneGold,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "3D",
                            style = MaterialTheme.typography.labelLarge,
                            color = ObsidianDeep,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Hero Free Drive Action Card with subtle twilight city artwork
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.4.dp, ChampagneGold.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onFreeDrive)
                        .testTag("start_free_drive_button")
                ) {
                    AsyncImage(
                        model = R.drawable.img_luxury_city_banner_1798330278973,
                        contentDescription = null,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ObsidianDeep.copy(alpha = 0.90f), ObsidianDeep.copy(alpha = 0.45f))
                                )
                            )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.mode_free_drive), style = MaterialTheme.typography.titleLarge, color = ChampagneBright)
                            Text(stringResource(R.string.mode_free_drive_sub), style = MaterialTheme.typography.bodyMedium, color = Alabaster.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ChampagneGold)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ObsidianDeep, modifier = Modifier.size(24.dp))
                        }
                    }
                }

                MenuActionCard(
                    title = stringResource(R.string.mode_city_race),
                    subtitle = stringResource(R.string.mode_city_race_sub),
                    icon = Icons.Default.Flag,
                    accent = ElectricCyan,
                    testTag = "start_race_button",
                    onClick = onCityRace
                )

                MenuActionCard(
                    title = stringResource(R.string.mode_garage),
                    subtitle = stringResource(R.string.mode_garage_sub),
                    icon = Icons.Default.DirectionsCar,
                    accent = ChampagneGold,
                    testTag = "open_garage_button",
                    onClick = onOpenGarage
                )
            }
        }
    }
}

@Composable
private fun MenuActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = ObsidianGlass.copy(alpha = 0.86f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Alabaster)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MistGrey, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun GarageOverlay(
    uiState: UiState,
    onBack: () -> Unit,
    onBrowseCar: (String) -> Unit,
    onEquipOrBuy: (String) -> Unit,
    onPaintSelected: (String, Int) -> Unit,
    onWheelSelected: (String, WheelStyle) -> Unit,
    onSpoilerSelected: (String, SpoilerStyle) -> Unit,
    onUpgradeStat: (String, String) -> Unit,
    onDriveNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val carSpec = CarCatalog.byId(uiState.browsingCarId)
    val carState = uiState.carStates[carSpec.id] ?: CarCustomizationState(
        carSpec.id, carSpec.price == 0, carSpec.defaultPaintId, carSpec.defaultWheelId, carSpec.defaultSpoilerId, 0, 0, 0, 0
    )
    val isEquipped = uiState.selectedCarId == carSpec.id
    var tabIndex by remember { mutableIntStateOf(0) } // 0=Paint, 1=Wheels, 2=Spoiler, 3=Upgrades

    Box(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // Top-left Back + Car Title + Engine tag
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            HeaderIconChip(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDesc = "Back to menu",
                testTag = "garage_back_button",
                onClick = onBack
            )
            Column {
                Text(carSpec.brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = ChampagneGold, letterSpacing = 2.sp)
                Text(carSpec.model, style = MaterialTheme.typography.headlineMedium, color = Alabaster)
            }
        }

        // Top-right coin balance
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            CoinBalancePill(coins = uiState.coins)
        }

        // Right-side Customization & Stats Panel
        Surface(
            color = ObsidianGlass.copy(alpha = 0.88f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(top = 42.dp, bottom = 74.dp)
                .width(268.dp)
                .fillMaxHeight()
                .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact Tab Row
                val tabs = listOf("PAINT", "WHEELS", "WING", "TUNE")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        val active = tabIndex == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) ChampagneGold else ObsidianCard)
                                .clickable { tabIndex = idx }
                                .testTag("garage_tab_$idx")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ObsidianDeep else MistGrey,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Tab Content
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (tabIndex) {
                        0 -> PaintPickerPanel(carSpec.id, carState, onPaintSelected)
                        1 -> WheelPickerPanel(carSpec.id, carState, onWheelSelected)
                        2 -> SpoilerPickerPanel(carSpec.id, carState, onSpoilerSelected)
                        else -> UpgradePanel(carSpec, carState, onUpgradeStat)
                    }
                }

                // Action Row: Equip / Buy + Drive
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onEquipOrBuy(carSpec.id) },
                        enabled = !isEquipped,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (carState.isUnlocked) ElectricCyan else ChampagneGold,
                            contentColor = ObsidianDeep,
                            disabledContainerColor = EmeraldSignal.copy(alpha = 0.25f),
                            disabledContentColor = EmeraldSignal
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("garage_equip_buy_button")
                    ) {
                        val label = when {
                            isEquipped -> stringResource(R.string.action_equipped)
                            carState.isUnlocked -> stringResource(R.string.action_select)
                            else -> "${carSpec.price} C"
                        }
                        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    if (isEquipped) {
                        Button(
                            onClick = onDriveNow,
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianDeep),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp).testTag("garage_drive_button")
                        ) {
                            Text(stringResource(R.string.action_drive), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Bottom 10-Car Luxury Carousel
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            items(CarCatalog.cars, key = { it.id }) { spec ->
                val state = uiState.carStates[spec.id]
                val selected = spec.id == uiState.browsingCarId
                val unlocked = state?.isUnlocked ?: (spec.price == 0)
                val equipped = spec.id == uiState.selectedCarId
                CarCarouselCard(
                    spec = spec,
                    selected = selected,
                    unlocked = unlocked,
                    equipped = equipped,
                    onClick = { onBrowseCar(spec.id) }
                )
            }
        }

        // Transient status toast
        AnimatedVisibility(
            visible = uiState.statusBanner != null,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
        ) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.dp, ChampagneGold, RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = uiState.statusBanner ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneBright,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PaintPickerPanel(
    carId: String,
    state: CarCustomizationState,
    onSelect: (String, Int) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(PaintPalette.options, key = { it.id }) { paint ->
            val active = state.paintId == paint.id
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) ChampagneGold.copy(alpha = 0.22f) else ObsidianCard)
                    .border(1.dp, if (active) ChampagneBright else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { onSelect(carId, paint.id) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(paint.color)
                            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    )
                    Text(paint.name, style = MaterialTheme.typography.bodyLarge, color = Alabaster)
                }
                Text(
                    text = if (active) "ON" else if (paint.price == 0) "FREE" else "${paint.price}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) EmeraldSignal else ChampagneGold
                )
            }
        }
    }
}

@Composable
private fun WheelPickerPanel(
    carId: String,
    state: CarCustomizationState,
    onSelect: (String, WheelStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        WheelStyle.entries.forEach { w ->
            val active = state.wheelId == w.id
            OptionRow(
                title = w.label,
                badge = if (active) "EQUIPPED" else if (w.price == 0) "FREE" else "${w.price} C",
                active = active,
                icon = Icons.Default.Speed,
                onClick = { onSelect(carId, w) }
            )
        }
    }
}

@Composable
private fun SpoilerPickerPanel(
    carId: String,
    state: CarCustomizationState,
    onSelect: (String, SpoilerStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SpoilerStyle.entries.forEach { s ->
            val active = state.spoilerId == s.id
            OptionRow(
                title = s.label,
                badge = if (active) "EQUIPPED" else if (s.price == 0) "FREE" else "${s.price} C",
                active = active,
                icon = Icons.Default.Tune,
                onClick = { onSelect(carId, s) }
            )
        }
    }
}

@Composable
private fun OptionRow(
    title: String,
    badge: String,
    active: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) ChampagneGold.copy(alpha = 0.22f) else ObsidianCard)
            .border(1.dp, if (active) ChampagneBright else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = if (active) ChampagneBright else MistGrey, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Alabaster)
        }
        Text(badge, style = MaterialTheme.typography.labelSmall, color = if (active) EmeraldSignal else ChampagneGold)
    }
}

@Composable
private fun UpgradePanel(
    spec: CarSpec,
    state: CarCustomizationState,
    onUpgrade: (String, String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val rows = listOf(
            Triple("engine", "Top Speed", Pair(state.engineLevel, state.effectiveTopSpeed(spec) / 360f)),
            Triple("turbo", "Accel / Turbo", Pair(state.turboLevel, state.effectiveAccel(spec) / 1.25f)),
            Triple("handling", "Handling", Pair(state.handlingLevel, state.effectiveHandling(spec) / 1.28f)),
            Triple("brake", "Braking", Pair(state.brakeLevel, state.effectiveBraking(spec) / 1.25f))
        )
        items(rows, key = { it.first }) { (key, title, lvlPair) ->
            val level = lvlPair.first
            val ratio = lvlPair.second.coerceIn(0f, 1f)
            val cost = state.upgradeCost(level)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCard)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(title, style = MaterialTheme.typography.bodyMedium, color = Alabaster, fontWeight = FontWeight.SemiBold)
                        Text("Lv.$level/5", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = ElectricCyan,
                        trackColor = ObsidianDeep,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                }
                Surface(
                    onClick = { onUpgrade(spec.id, key) },
                    enabled = level < 5,
                    color = if (level < 5) ChampagneGold else EmeraldSignal.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp).testTag("upgrade_${key}_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = if (level < 5) "$cost" else "MAX",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (level < 5) ObsidianDeep else EmeraldSignal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarCarouselCard(
    spec: CarSpec,
    selected: Boolean,
    unlocked: Boolean,
    equipped: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) ChampagneGold.copy(alpha = 0.24f) else ObsidianGlass.copy(alpha = 0.88f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(126.dp)
            .height(62.dp)
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) ChampagneBright else SlateBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .testTag("car_card_${spec.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(spec.brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = ChampagneGold, fontSize = 9.sp)
                when {
                    equipped -> Icon(Icons.Default.CheckCircle, contentDescription = "Equipped", tint = EmeraldSignal, modifier = Modifier.size(14.dp))
                    !unlocked -> Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MistGrey, modifier = Modifier.size(13.dp))
                }
            }
            Text(spec.model, style = MaterialTheme.typography.bodyMedium, color = Alabaster, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (unlocked) "${spec.baseTopSpeedKmh.toInt()} km/h" else "${spec.price} C",
                style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) ElectricCyan else ChampagneBright,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun CoinBalancePill(coins: Int, modifier: Modifier = Modifier) {
    Surface(
        color = ObsidianGlass.copy(alpha = 0.86f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(1.dp, ChampagneGold.copy(alpha = 0.6f), RoundedCornerShape(50))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.MonetizationOn, contentDescription = "Coins", tint = ChampagneBright, modifier = Modifier.size(18.dp))
            Text(text = "$coins", style = MaterialTheme.typography.titleLarge, color = Alabaster, fontSize = 17.sp)
        }
    }
}

@Composable
fun HeaderIconChip(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    tint: Color = Alabaster
) {
    Surface(
        color = ObsidianGlass.copy(alpha = 0.86f),
        shape = CircleShape,
        modifier = Modifier.border(1.dp, SlateBorder, CircleShape)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

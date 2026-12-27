package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ScreenRoute
import com.example.ui.ControlsOverlay
import com.example.ui.GameCanvasView
import com.example.ui.GameHudOverlay
import com.example.ui.GameViewModel
import com.example.ui.GarageOverlay
import com.example.ui.MainMenuOverlay
import com.example.ui.MissionsModal
import com.example.ui.PauseModal
import com.example.ui.RaceFinishOverlay
import com.example.ui.SettingsModal
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBarsForImmersiveGame()

        setContent {
            MyApplicationTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val hudState by viewModel.hudState.collectAsStateWithLifecycle()

                // Auto-clear transient garage/reward toast messages
                LaunchedEffect(uiState.statusBanner) {
                    if (uiState.statusBanner != null) {
                        delay(2600L)
                        viewModel.clearStatusBanner()
                    }
                }

                // Graceful back navigation across screens/modals
                BackHandler(
                    enabled = uiState.showSettings || uiState.showMissions || uiState.route != ScreenRoute.MAIN_MENU
                ) {
                    when {
                        uiState.showSettings -> viewModel.setSettingsVisible(false)
                        uiState.showMissions -> viewModel.setMissionsVisible(false)
                        uiState.route == ScreenRoute.GARAGE -> viewModel.returnToMainMenu()
                        uiState.route == ScreenRoute.PLAYING -> viewModel.togglePause()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Live Full-Bleed Real-Time 3D OpenGL ES World / Showroom
                    GameCanvasView(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Safe-area UI overlay shell
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        when (uiState.route) {
                            ScreenRoute.MAIN_MENU -> {
                                MainMenuOverlay(
                                    uiState = uiState,
                                    onFreeDrive = { viewModel.startFreeDrive() },
                                    onCityRace = { viewModel.startCityRace() },
                                    onOpenGarage = { viewModel.openGarage() },
                                    onOpenSettings = { viewModel.setSettingsVisible(true) },
                                    onOpenMissions = { viewModel.setMissionsVisible(true) }
                                )
                            }
                            ScreenRoute.GARAGE -> {
                                GarageOverlay(
                                    uiState = uiState,
                                    onBack = { viewModel.returnToMainMenu() },
                                    onBrowseCar = { viewModel.browseCar(it) },
                                    onEquipOrBuy = { viewModel.equipOrBuyCar(it) },
                                    onPaintSelected = { id, paint -> viewModel.applyPaint(id, paint) },
                                    onWheelSelected = { id, w -> viewModel.applyWheel(id, w) },
                                    onSpoilerSelected = { id, s -> viewModel.applySpoiler(id, s) },
                                    onUpgradeStat = { id, k -> viewModel.upgradeStat(id, k) },
                                    onDriveNow = { viewModel.startFreeDrive() }
                                )
                            }
                            ScreenRoute.PLAYING -> {
                                GameHudOverlay(
                                    uiState = uiState,
                                    hud = hudState,
                                    onCycleCamera = { viewModel.cycleCameraMode() },
                                    onCycleTimeOfDay = { viewModel.cycleTimeOfDay() },
                                    onToggleHeadlights = { viewModel.toggleHeadlights() },
                                    onPause = { viewModel.togglePause() },
                                    onRestart = { viewModel.restartCurrentMode() }
                                )

                                if (!uiState.isPaused && uiState.raceResult == null) {
                                    ControlsOverlay(
                                        steeringMode = uiState.settings.steeringMode,
                                        isReverseGear = hudState.isReverseGear,
                                        nitroRatio = hudState.nitroRatio,
                                        isNitroActive = hudState.isNitroActive,
                                        onSteerChange = { viewModel.sim.input.steer = it },
                                        onThrottleChange = { viewModel.sim.input.throttle = it },
                                        onBrakeChange = { viewModel.sim.input.brake = it },
                                        onNitroChange = { viewModel.sim.input.nitroHeld = it },
                                        onHornChange = { viewModel.sim.input.hornPressed = it },
                                        onToggleReverse = { viewModel.toggleReverseGear() }
                                    )
                                }

                                if (uiState.isPaused && !uiState.showSettings) {
                                    PauseModal(
                                        onResume = { viewModel.togglePause() },
                                        onRestart = { viewModel.restartCurrentMode() },
                                        onSettings = { viewModel.setSettingsVisible(true) },
                                        onMainMenu = { viewModel.returnToMainMenu() }
                                    )
                                }

                                uiState.raceResult?.let { res ->
                                    RaceFinishOverlay(
                                        result = res,
                                        onRaceAgain = { viewModel.startCityRace() },
                                        onMainMenu = { viewModel.returnToMainMenu() }
                                    )
                                }
                            }
                        }

                        if (uiState.showSettings) {
                            SettingsModal(
                                settings = uiState.settings,
                                onUpdate = { viewModel.updateSettings(it) },
                                onDismiss = { viewModel.setSettingsVisible(false) }
                            )
                        }

                        if (uiState.showMissions) {
                            MissionsModal(
                                missions = uiState.missions,
                                onDismiss = { viewModel.setMissionsVisible(false) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBarsForImmersiveGame()
    }

    private fun hideSystemBarsForImmersiveGame() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

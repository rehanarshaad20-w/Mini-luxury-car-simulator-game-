package com.example.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.EngineAudioEngine
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarCustomizationState
import com.example.data.CarStateEntity
import com.example.data.GameDatabase
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.HudSnapshot
import com.example.data.MissionCatalog
import com.example.data.MissionProgressEntity
import com.example.data.PaintPalette
import com.example.data.PlayerProfileEntity
import com.example.data.RaceFinishResult
import com.example.data.ScreenRoute
import com.example.data.SpoilerStyle
import com.example.data.SteeringMode
import com.example.data.TimeOfDayMode
import com.example.data.WheelStyle
import com.example.engine.GameSimulation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UiState(
    val route: ScreenRoute = ScreenRoute.MAIN_MENU,
    val gameMode: GameMode = GameMode.FREE_DRIVE,
    val isPaused: Boolean = false,
    val showSettings: Boolean = false,
    val showMissions: Boolean = false,
    val coins: Int = 3500,
    val selectedCarId: String = "bmw_m4",
    val browsingCarId: String = "bmw_m4",
    val carStates: Map<String, CarCustomizationState> = emptyMap(),
    val missions: Map<String, MissionProgressEntity> = emptyMap(),
    val settings: GameSettings = GameSettings(),
    val bestRaceTimeSec: Float = 0f,
    val racesWon: Int = 0,
    val raceResult: RaceFinishResult? = null,
    val statusBanner: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {
    private val repo = GameRepository(GameDatabase.getInstance(application).gameDao())
    val sim = GameSimulation()
    val audio = EngineAudioEngine()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val displayManager = application.getSystemService(DisplayManager::class.java)

    private var hudEmitAccum = 0f
    private var tiltSteerFiltered = 0f

    init {
        bindSimCallbacks()
        audio.start()

        viewModelScope.launch(Dispatchers.IO) {
            repo.ensureSeeded()
        }

        viewModelScope.launch {
            repo.profileFlow.collect { profile ->
                if (profile != null) {
                    val cur = _uiState.value
                    _uiState.value = cur.copy(
                        coins = profile.coins,
                        selectedCarId = profile.selectedCarId,
                        browsingCarId = if (cur.route == ScreenRoute.GARAGE) cur.browsingCarId else profile.selectedCarId,
                        bestRaceTimeSec = profile.bestRaceTimeSec,
                        racesWon = profile.racesWon
                    )
                    syncSimActiveCar()
                }
            }
        }

        viewModelScope.launch {
            repo.carStatesFlow.collect { list ->
                val map = list.associate { it.carId to repo.toDomainCarState(it) }
                _uiState.value = _uiState.value.copy(carStates = map)
                syncSimActiveCar()
            }
        }

        viewModelScope.launch {
            repo.missionsFlow.collect { list ->
                _uiState.value = _uiState.value.copy(missions = list.associateBy { it.missionId })
            }
        }

        viewModelScope.launch {
            repo.settingsFlow.collect { entity ->
                val s = repo.toDomainSettings(entity)
                _uiState.value = _uiState.value.copy(settings = s)
                sim.settings = s
                updateTiltRegistration()
            }
        }
    }

    private fun bindSimCallbacks() {
        sim.onCoinCollected = { amount ->
            audio.playCoinChime()
            vibrate(25L)
            viewModelScope.launch(Dispatchers.IO) {
                val p = repo.getProfileOnce()
                val newCoinsCollected = p.totalCoinsCollected + 1
                repo.saveProfile(p.copy(coins = p.coins + amount, totalCoinsCollected = newCoinsCollected))
                checkMission("coin_hunter", newCoinsCollected)
            }
        }

        sim.onDriftReward = { reward, meters ->
            audio.playCoinChime()
            sim.showToast("DRIFT +$reward COINS (${meters.toInt()}m)")
            viewModelScope.launch(Dispatchers.IO) {
                val p = repo.getProfileOnce()
                val totalDrift = p.totalDriftMeters + meters.toInt()
                repo.saveProfile(p.copy(coins = p.coins + reward, totalDriftMeters = totalDrift))
                checkMission("drift_artist", totalDrift)
            }
        }

        sim.onCollision = { intensity ->
            audio.playCollision(intensity)
            vibrate((35L + (intensity * 45L).toLong()).coerceAtMost(85L))
        }

        sim.onGearShift = {
            audio.playGearShiftPop()
        }

        sim.onCountdownBeep = { isGo ->
            audio.playCountdownBeep(isGo)
        }

        sim.onDistanceTick = { cruiseM, nightM, topKmh ->
            viewModelScope.launch(Dispatchers.IO) {
                val p = repo.getProfileOnce()
                val totCruise = p.totalCruiseMeters + cruiseM.toInt()
                val totNight = p.totalNightMeters + nightM.toInt()
                repo.saveProfile(p.copy(totalCruiseMeters = totCruise, totalNightMeters = totNight))
                checkMission("city_explorer", totCruise)
                checkMission("night_cruiser", totNight)
                checkMission("speed_demon", topKmh.toInt())
            }
        }

        sim.onRaceFinished = { rawResult ->
            audio.playCoinChime()
            viewModelScope.launch(Dispatchers.IO) {
                val p = repo.getProfileOnce()
                val isNewBest = rawResult.placement == 1 &&
                    (p.bestRaceTimeSec <= 0f || rawResult.totalTimeSec < p.bestRaceTimeSec)
                val nextBest = if (isNewBest) rawResult.totalTimeSec else p.bestRaceTimeSec
                val nextWins = if (rawResult.placement == 1) p.racesWon + 1 else p.racesWon
                repo.saveProfile(
                    p.copy(
                        coins = p.coins + rawResult.coinReward,
                        bestRaceTimeSec = nextBest,
                        racesWon = nextWins
                    )
                )
                if (rawResult.placement == 1) checkMission("podium_finish", 1)
                _uiState.value = _uiState.value.copy(
                    raceResult = rawResult.copy(isNewBest = isNewBest)
                )
            }
        }
    }

    private suspend fun checkMission(missionId: String, currentValue: Int) {
        val def = MissionCatalog.missions.firstOrNull { it.id == missionId } ?: return
        val existing = repo.getMissionsOnce().firstOrNull { it.missionId == missionId }
        if (existing?.completed == true) return
        val clamped = currentValue.coerceAtMost(def.targetValue)
        val completed = clamped >= def.targetValue
        repo.saveMission(MissionProgressEntity(missionId, clamped, completed))
        if (completed) {
            val p = repo.getProfileOnce()
            repo.saveProfile(p.copy(coins = p.coins + def.rewardCoins))
            sim.showToast("MISSION COMPLETE: ${def.title} (+${def.rewardCoins})")
            audio.playCoinChime()
        }
    }

    /** Called smoothly from GL thread tick (throttled state emission to Compose) */
    fun onEngineFrame(dt: Float) {
        val st = _uiState.value
        audio.updateState(
            rpmRatio = sim.rpmRatio,
            throttle = sim.input.throttle,
            isDrifting = sim.isDrifting,
            isNitro = sim.isNitroActive,
            hornActive = sim.input.hornPressed,
            soundType = sim.activeSpec.soundType,
            masterVolume = st.settings.masterVolume,
            engineVolume = st.settings.engineVolume,
            isPlaying = st.route == ScreenRoute.PLAYING && !st.isPaused
        )

        hudEmitAccum += dt
        if (st.route == ScreenRoute.PLAYING && hudEmitAccum >= 0.04f) {
            hudEmitAccum = 0f
            _hudState.value = sim.buildHudSnapshot()
        }
    }

    private fun syncSimActiveCar() {
        val st = _uiState.value
        val displayId = if (st.route == ScreenRoute.GARAGE) st.browsingCarId else st.selectedCarId
        val spec = CarCatalog.byId(displayId)
        val cust = st.carStates[displayId] ?: CarCustomizationState(
            displayId, spec.price == 0, spec.defaultPaintId, spec.defaultWheelId, spec.defaultSpoilerId, 0, 0, 0, 0
        )
        sim.activeSpec = spec
        sim.activeCustomization = cust
    }

    fun startFreeDrive() {
        _uiState.value = _uiState.value.copy(
            route = ScreenRoute.PLAYING,
            gameMode = GameMode.FREE_DRIVE,
            isPaused = false,
            showSettings = false,
            showMissions = false,
            raceResult = null
        )
        sim.route = ScreenRoute.PLAYING
        sim.isPaused = false
        syncSimActiveCar()
        sim.resetForFreeDrive()
        updateTiltRegistration()
    }

    fun startCityRace() {
        _uiState.value = _uiState.value.copy(
            route = ScreenRoute.PLAYING,
            gameMode = GameMode.CITY_RACE,
            isPaused = false,
            showSettings = false,
            showMissions = false,
            raceResult = null
        )
        sim.route = ScreenRoute.PLAYING
        sim.isPaused = false
        syncSimActiveCar()
        sim.resetForRace()
        updateTiltRegistration()
    }

    fun openGarage() {
        val cur = _uiState.value
        _uiState.value = cur.copy(
            route = ScreenRoute.GARAGE,
            browsingCarId = cur.selectedCarId,
            isPaused = false,
            showSettings = false,
            showMissions = false,
            raceResult = null
        )
        sim.route = ScreenRoute.GARAGE
        sim.showroomAutoSpin = true
        syncSimActiveCar()
        updateTiltRegistration()
    }

    fun returnToMainMenu() {
        _uiState.value = _uiState.value.copy(
            route = ScreenRoute.MAIN_MENU,
            isPaused = false,
            showSettings = false,
            showMissions = false,
            raceResult = null
        )
        sim.route = ScreenRoute.MAIN_MENU
        sim.isPaused = false
        sim.showroomAutoSpin = true
        resetControls()
        syncSimActiveCar()
        updateTiltRegistration()
    }

    fun togglePause() {
        val next = !_uiState.value.isPaused
        _uiState.value = _uiState.value.copy(isPaused = next, showSettings = false)
        sim.isPaused = next
        if (next) resetControls()
    }

    fun restartCurrentMode() {
        resetControls()
        if (_uiState.value.gameMode == GameMode.CITY_RACE) {
            startCityRace()
        } else {
            startFreeDrive()
        }
    }

    fun setSettingsVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showSettings = visible)
    }

    fun setMissionsVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showMissions = visible)
    }

    fun browseCar(carId: String) {
        _uiState.value = _uiState.value.copy(browsingCarId = carId)
        syncSimActiveCar()
    }

    fun equipOrBuyCar(carId: String) {
        val spec = CarCatalog.byId(carId)
        val cur = _uiState.value
        val state = cur.carStates[carId] ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (state.isUnlocked) {
                val p = repo.getProfileOnce()
                repo.saveProfile(p.copy(selectedCarId = carId))
                audio.playCoinChime()
                showTransientBanner("${spec.fullName} Equipped")
            } else {
                val p = repo.getProfileOnce()
                if (p.coins >= spec.price) {
                    repo.saveProfile(p.copy(coins = p.coins - spec.price, selectedCarId = carId))
                    repo.saveCarState(
                        CarStateEntity(
                            carId, true, state.paintId, state.wheelId, state.spoilerId,
                            state.engineLevel, state.turboLevel, state.handlingLevel, state.brakeLevel
                        )
                    )
                    audio.playCoinChime()
                    showTransientBanner("Unlocked ${spec.fullName}!")
                } else {
                    showTransientBanner("Need ${spec.price - p.coins} more coins")
                }
            }
        }
    }

    fun applyPaint(carId: String, paintId: Int) {
        val paint = PaintPalette.byId(paintId)
        val state = _uiState.value.carStates[carId] ?: return
        if (!state.isUnlocked) {
            showTransientBanner("Unlock car first to customize")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.getProfileOnce()
            if (state.paintId == paintId) return@launch
            if (paint.price > 0 && p.coins < paint.price) {
                showTransientBanner("Need ${paint.price - p.coins} more coins for ${paint.name}")
                return@launch
            }
            if (paint.price > 0) repo.saveProfile(p.copy(coins = p.coins - paint.price))
            repo.saveCarState(
                CarStateEntity(
                    carId, true, paintId, state.wheelId, state.spoilerId,
                    state.engineLevel, state.turboLevel, state.handlingLevel, state.brakeLevel
                )
            )
            audio.playCoinChime()
        }
    }

    fun applyWheel(carId: String, wheelStyle: WheelStyle) {
        val state = _uiState.value.carStates[carId] ?: return
        if (!state.isUnlocked) {
            showTransientBanner("Unlock car first to customize")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.getProfileOnce()
            if (state.wheelId == wheelStyle.id) return@launch
            if (wheelStyle.price > 0 && p.coins < wheelStyle.price) {
                showTransientBanner("Need ${wheelStyle.price - p.coins} more coins")
                return@launch
            }
            if (wheelStyle.price > 0) repo.saveProfile(p.copy(coins = p.coins - wheelStyle.price))
            repo.saveCarState(
                CarStateEntity(
                    carId, true, state.paintId, wheelStyle.id, state.spoilerId,
                    state.engineLevel, state.turboLevel, state.handlingLevel, state.brakeLevel
                )
            )
            audio.playCoinChime()
        }
    }

    fun applySpoiler(carId: String, spoilerStyle: SpoilerStyle) {
        val state = _uiState.value.carStates[carId] ?: return
        if (!state.isUnlocked) {
            showTransientBanner("Unlock car first to customize")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.getProfileOnce()
            if (state.spoilerId == spoilerStyle.id) return@launch
            if (spoilerStyle.price > 0 && p.coins < spoilerStyle.price) {
                showTransientBanner("Need ${spoilerStyle.price - p.coins} more coins")
                return@launch
            }
            if (spoilerStyle.price > 0) repo.saveProfile(p.copy(coins = p.coins - spoilerStyle.price))
            repo.saveCarState(
                CarStateEntity(
                    carId, true, state.paintId, state.wheelId, spoilerStyle.id,
                    state.engineLevel, state.turboLevel, state.handlingLevel, state.brakeLevel
                )
            )
            audio.playCoinChime()
        }
    }

    fun upgradeStat(carId: String, statKey: String) {
        val state = _uiState.value.carStates[carId] ?: return
        if (!state.isUnlocked) {
            showTransientBanner("Unlock car first to upgrade")
            return
        }
        val level = when (statKey) {
            "engine" -> state.engineLevel
            "turbo" -> state.turboLevel
            "handling" -> state.handlingLevel
            else -> state.brakeLevel
        }
        if (level >= 5) {
            showTransientBanner("Already maxed out!")
            return
        }
        val cost = state.upgradeCost(level)
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.getProfileOnce()
            if (p.coins < cost) {
                showTransientBanner("Need ${cost - p.coins} more coins")
                return@launch
            }
            repo.saveProfile(p.copy(coins = p.coins - cost))
            val updated = CarStateEntity(
                carId = carId,
                isUnlocked = true,
                paintId = state.paintId,
                wheelId = state.wheelId,
                spoilerId = state.spoilerId,
                engineLevel = if (statKey == "engine") level + 1 else state.engineLevel,
                turboLevel = if (statKey == "turbo") level + 1 else state.turboLevel,
                handlingLevel = if (statKey == "handling") level + 1 else state.handlingLevel,
                brakeLevel = if (statKey == "brake") level + 1 else state.brakeLevel
            )
            repo.saveCarState(updated)
            audio.playCoinChime()
            showTransientBanner("Upgraded ${statKey.uppercase()} Lv.${level + 1}")
        }
    }

    fun cycleCameraMode() {
        val modes = CameraMode.entries
        val next = modes[(modes.indexOf(sim.cameraMode) + 1) % modes.size]
        sim.cameraMode = next
        _hudState.value = _hudState.value.copy(cameraMode = next)
    }

    fun cycleTimeOfDay() {
        val modes = TimeOfDayMode.entries
        val cur = _uiState.value.settings
        val next = modes[(modes.indexOf(cur.timeOfDayMode) + 1) % modes.size]
        updateSettings(cur.copy(timeOfDayMode = next))
    }

    fun toggleHeadlights() {
        val cur = _uiState.value.settings
        updateSettings(cur.copy(headlightsOn = !cur.headlightsOn))
    }

    fun toggleReverseGear() {
        sim.input.reverseGear = !sim.input.reverseGear
    }

    fun updateSettings(next: GameSettings) {
        val prevTraffic = _uiState.value.settings.trafficEnabled
        val prevQuality = _uiState.value.settings.graphicsQuality
        _uiState.value = _uiState.value.copy(settings = next)
        sim.settings = next
        if (prevTraffic != next.trafficEnabled || prevQuality != next.graphicsQuality) {
            sim.applyTrafficSetting()
        }
        updateTiltRegistration()
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveSettings(next)
        }
    }

    fun setSteeringMode(mode: SteeringMode) = updateSettings(_uiState.value.settings.copy(steeringMode = mode))
    fun setGraphicsQuality(quality: GraphicsQuality) = updateSettings(_uiState.value.settings.copy(graphicsQuality = quality))
    fun setTimeOfDayMode(mode: TimeOfDayMode) = updateSettings(_uiState.value.settings.copy(timeOfDayMode = mode))

    fun clearStatusBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private fun showTransientBanner(msg: String) {
        _uiState.value = _uiState.value.copy(statusBanner = msg)
    }

    private fun resetControls() {
        sim.input.steer = 0f
        sim.input.throttle = 0f
        sim.input.brake = 0f
        sim.input.nitroHeld = false
        sim.input.hornPressed = false
    }

    private fun updateTiltRegistration() {
        val wantsTilt = _uiState.value.route == ScreenRoute.PLAYING &&
            _uiState.value.settings.steeringMode == SteeringMode.TILT &&
            !_uiState.value.isPaused
        sensorManager.unregisterListener(this)
        if (wantsTilt && accelSensor != null) {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val rawTilt = when (rotation) {
            Surface.ROTATION_90 -> event.values[1]
            Surface.ROTATION_270 -> -event.values[1]
            Surface.ROTATION_180 -> event.values[0]
            else -> -event.values[0]
        }
        val normalized = (rawTilt / 4.8f).coerceIn(-1f, 1f)
        val deadzone = if (kotlin.math.abs(normalized) < 0.08f) 0f else normalized
        tiltSteerFiltered += (deadzone - tiltSteerFiltered) * 0.28f
        if (_uiState.value.settings.steeringMode == SteeringMode.TILT) {
            sim.input.steer = tiltSteerFiltered
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun vibrate(ms: Long) {
        if (!_uiState.value.settings.hapticsEnabled) return
        val app = getApplication<Application>()
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(ms)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.unregisterListener(this)
        audio.release()
    }
}

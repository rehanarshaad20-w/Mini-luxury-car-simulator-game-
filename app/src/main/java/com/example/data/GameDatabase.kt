package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 3500,
    val selectedCarId: String = "bmw_m4",
    val bestRaceTimeSec: Float = 0f,
    val totalDriftMeters: Int = 0,
    val totalCruiseMeters: Int = 0,
    val totalNightMeters: Int = 0,
    val totalCoinsCollected: Int = 0,
    val racesWon: Int = 0
)

@Entity(tableName = "car_states")
data class CarStateEntity(
    @PrimaryKey val carId: String,
    val isUnlocked: Boolean,
    val paintId: Int,
    val wheelId: Int,
    val spoilerId: Int,
    val engineLevel: Int,
    val turboLevel: Int,
    val handlingLevel: Int,
    val brakeLevel: Int
)

@Entity(tableName = "mission_progress")
data class MissionProgressEntity(
    @PrimaryKey val missionId: String,
    val progress: Int,
    val completed: Boolean
)

@Entity(tableName = "game_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val steeringModeName: String = SteeringMode.WHEEL.name,
    val timeOfDayModeName: String = TimeOfDayMode.AUTO.name,
    val graphicsQualityName: String = GraphicsQuality.HIGH.name,
    val masterVolume: Float = 0.85f,
    val engineVolume: Float = 0.80f,
    val trafficEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val headlightsOn: Boolean = true
)

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM car_states")
    fun observeCarStates(): Flow<List<CarStateEntity>>

    @Query("SELECT * FROM car_states WHERE carId = :carId")
    suspend fun getCarStateOnce(carId: String): CarStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCarState(state: CarStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCarStates(states: List<CarStateEntity>)

    @Query("SELECT * FROM mission_progress")
    fun observeMissions(): Flow<List<MissionProgressEntity>>

    @Query("SELECT * FROM mission_progress")
    suspend fun getMissionsOnce(): List<MissionProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMission(mission: MissionProgressEntity)

    @Query("SELECT * FROM game_settings WHERE id = 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM game_settings WHERE id = 1")
    suspend fun getSettingsOnce(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SettingsEntity)
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        CarStateEntity::class,
        MissionProgressEntity::class,
        SettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "mini_luxury_drive.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class GameRepository(private val dao: GameDao) {
    val profileFlow: Flow<PlayerProfileEntity?> = dao.observeProfile()
    val carStatesFlow: Flow<List<CarStateEntity>> = dao.observeCarStates()
    val missionsFlow: Flow<List<MissionProgressEntity>> = dao.observeMissions()
    val settingsFlow: Flow<SettingsEntity?> = dao.observeSettings()

    suspend fun ensureSeeded() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
        val existingCars = CarCatalog.cars.mapNotNull { dao.getCarStateOnce(it.id)?.carId }.toSet()
        val missing = CarCatalog.cars.filter { it.id !in existingCars }.map { spec ->
            CarStateEntity(
                carId = spec.id,
                isUnlocked = spec.price == 0,
                paintId = spec.defaultPaintId,
                wheelId = spec.defaultWheelId,
                spoilerId = spec.defaultSpoilerId,
                engineLevel = 0,
                turboLevel = 0,
                handlingLevel = 0,
                brakeLevel = 0
            )
        }
        if (missing.isNotEmpty()) {
            dao.upsertCarStates(missing)
        }
        if (dao.getSettingsOnce() == null) {
            dao.upsertSettings(SettingsEntity())
        }
        val existingMissions = dao.getMissionsOnce().map { it.missionId }.toSet()
        MissionCatalog.missions.filter { it.id !in existingMissions }.forEach {
            dao.upsertMission(MissionProgressEntity(it.id, 0, false))
        }
    }

    suspend fun saveProfile(profile: PlayerProfileEntity) = dao.upsertProfile(profile)
    suspend fun getProfileOnce(): PlayerProfileEntity = dao.getProfileOnce() ?: PlayerProfileEntity()
    suspend fun saveCarState(state: CarStateEntity) = dao.upsertCarState(state)
    suspend fun getCarStateOnce(carId: String): CarStateEntity? = dao.getCarStateOnce(carId)
    suspend fun saveMission(mission: MissionProgressEntity) = dao.upsertMission(mission)
    suspend fun getMissionsOnce(): List<MissionProgressEntity> = dao.getMissionsOnce()
    suspend fun saveSettings(settings: GameSettings) {
        dao.upsertSettings(
            SettingsEntity(
                id = 1,
                steeringModeName = settings.steeringMode.name,
                timeOfDayModeName = settings.timeOfDayMode.name,
                graphicsQualityName = settings.graphicsQuality.name,
                masterVolume = settings.masterVolume,
                engineVolume = settings.engineVolume,
                trafficEnabled = settings.trafficEnabled,
                hapticsEnabled = settings.hapticsEnabled,
                headlightsOn = settings.headlightsOn
            )
        )
    }

    fun toDomainSettings(entity: SettingsEntity?): GameSettings {
        if (entity == null) return GameSettings()
        return GameSettings(
            steeringMode = runCatching { SteeringMode.valueOf(entity.steeringModeName) }.getOrDefault(SteeringMode.WHEEL),
            timeOfDayMode = runCatching { TimeOfDayMode.valueOf(entity.timeOfDayModeName) }.getOrDefault(TimeOfDayMode.AUTO),
            graphicsQuality = runCatching { GraphicsQuality.valueOf(entity.graphicsQualityName) }.getOrDefault(GraphicsQuality.HIGH),
            masterVolume = entity.masterVolume,
            engineVolume = entity.engineVolume,
            trafficEnabled = entity.trafficEnabled,
            hapticsEnabled = entity.hapticsEnabled,
            headlightsOn = entity.headlightsOn
        )
    }

    fun toDomainCarState(entity: CarStateEntity): CarCustomizationState = CarCustomizationState(
        carId = entity.carId,
        isUnlocked = entity.isUnlocked,
        paintId = entity.paintId,
        wheelId = entity.wheelId,
        spoilerId = entity.spoilerId,
        engineLevel = entity.engineLevel,
        turboLevel = entity.turboLevel,
        handlingLevel = entity.handlingLevel,
        brakeLevel = entity.brakeLevel
    )
}

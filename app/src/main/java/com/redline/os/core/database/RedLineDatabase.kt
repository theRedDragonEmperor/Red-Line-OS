package com.redline.os.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "rides")
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startedAt: Long,
    val endedAt: Long? = null, // null while active (crash recovery)
    val distanceMeters: Double = 0.0,
    val durationMovingMs: Long = 0L,
    val maxSpeedKmh: Float = 0f,
    val maxLeanLeftDeg: Float = 0f,
    val maxLeanRightDeg: Float = 0f,
    val maxAccelG: Float = 0f,
    val maxBrakeG: Float = 0f,
    val zeroToSixtyMs: Long? = null,
    val zeroToHundredMs: Long? = null,
    val gpxFilePath: String? = null
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = RideEntity::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["rideId", "timestamp"])]
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long,
    val timestamp: Long,
    val lat: Double,
    val lng: Double,
    val altitudeM: Float,
    val speedKmh: Float,
    val leanDeg: Float
)

@Entity(tableName = "bike_profiles")
data class BikeProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val plate: String,
    val odometerKm: Double,
    val avgKml: Float,
    val tankCapacityL: Float,
    val tpmsFrontPsi: Float? = 32f,
    val tpmsRearPsi: Float? = 36f
)

@Entity(tableName = "service_items")
data class ServiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bikeId: Long = 1,
    val name: String,
    val intervalKm: Int,
    val lastDoneOdoKm: Int,
    val lastDoneAt: Long
)

@Entity(tableName = "fuel_logs")
data class FuelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long? = null,
    val odometerKm: Double,
    val liters: Float,
    val totalCost: Float,
    val computedKml: Float? = null,
    val loggedAt: Long
)

@Entity(tableName = "rider_badges")
data class RiderBadgeEntity(
    @PrimaryKey val badgeId: String,
    val title: String,
    val unlockedAt: Long? = null
)

@Entity(tableName = "hazard_pins")
data class HazardPinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val lat: Double,
    val lng: Double,
    val createdAt: Long
)

@Entity(tableName = "voice_memos")
data class VoiceMemoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val note: String,
    val lat: Double,
    val lng: Double,
    val audioPath: String? = null,
    val createdAt: Long
)

@Entity(tableName = "document_vault")
data class DocumentVaultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docType: String, // RC / Insurance / PUC
    val identifier: String,
    val expiryEpochMs: Long
)

@Entity(tableName = "parking_pins")
data class ParkingPinEntity(
    @PrimaryKey val id: Int = 1,
    val lat: Double,
    val lng: Double,
    val label: String,
    val savedAt: Long
)

@Entity(tableName = "ice_card")
data class IceCardEntity(
    @PrimaryKey val id: Int = 1,
    val riderName: String = "Rider",
    val bloodGroup: String = "O+",
    val allergies: String = "None",
    val emergencyPhone: String = "112",
    val emergencyContactName: String = "Emergency"
)

@Entity(tableName = "route_history")
data class RouteHistoryEntity(
    @PrimaryKey val placeKey: String,
    val label: String,
    val displayAddress: String,
    val destLat: Double,
    val destLng: Double,
    val profileName: String = "FASTEST",
    val visitCount: Int = 1,
    val lastUsedMs: Long
)

@Dao
interface RideDao {
    @Query("SELECT * FROM rides ORDER BY startedAt DESC")
    fun observeRides(): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveRide(): RideEntity?

    @Query("SELECT * FROM track_points WHERE rideId = :rideId ORDER BY timestamp ASC")
    suspend fun getTrackPointsForRide(rideId: Long): List<TrackPointEntity>

    @Insert
    suspend fun insertRide(ride: RideEntity): Long

    @Query("UPDATE rides SET endedAt = :endedAt, distanceMeters = :dist, maxSpeedKmh = :maxSpd, gpxFilePath = :gpxPath WHERE id = :id")
    suspend fun finishRide(id: Long, endedAt: Long, dist: Double, maxSpd: Float, gpxPath: String? = null)

    @Query("UPDATE rides SET gpxFilePath = :gpxPath WHERE id = :id")
    suspend fun updateRideGpx(id: Long, gpxPath: String)

    @Query("UPDATE rides SET title = :title WHERE id = :id")
    suspend fun renameRide(id: Long, title: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoints(points: List<TrackPointEntity>)

    @Query("DELETE FROM rides WHERE id = :id")
    suspend fun deleteRideById(id: Long)
}

@Dao
interface GarageDao {
    @Query("SELECT * FROM bike_profiles ORDER BY id ASC")
    fun observeBikes(): Flow<List<BikeProfileEntity>>

    @Query("SELECT COUNT(*) FROM bike_profiles")
    suspend fun countBikes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBike(bike: BikeProfileEntity): Long

    @Query("SELECT * FROM service_items ORDER BY intervalKm ASC")
    fun observeServices(): Flow<List<ServiceItemEntity>>

    @Query("SELECT COUNT(*) FROM service_items")
    suspend fun countServices(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertService(item: ServiceItemEntity)

    @Query("SELECT * FROM fuel_logs ORDER BY loggedAt DESC LIMIT 20")
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>

    @Insert
    suspend fun insertFuelLog(log: FuelLogEntity)

    @Query("SELECT * FROM rider_badges ORDER BY badgeId ASC")
    fun observeBadges(): Flow<List<RiderBadgeEntity>>

    @Query("SELECT COUNT(*) FROM rider_badges")
    suspend fun countBadges(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBadge(badge: RiderBadgeEntity)
}

@Dao
interface SafetyDao {
    @Query("SELECT * FROM hazard_pins ORDER BY createdAt DESC LIMIT 50")
    fun observeHazards(): Flow<List<HazardPinEntity>>

    @Insert
    suspend fun insertHazard(pin: HazardPinEntity)

    @Query("DELETE FROM hazard_pins WHERE id = :id")
    suspend fun deleteHazardById(id: Long)

    @Query("DELETE FROM hazard_pins")
    suspend fun clearHazards()

    @Query("SELECT * FROM voice_memos ORDER BY createdAt DESC LIMIT 50")
    fun observeMemos(): Flow<List<VoiceMemoEntity>>

    @Insert
    suspend fun insertMemo(memo: VoiceMemoEntity)

    @Query("DELETE FROM voice_memos WHERE id = :id")
    suspend fun deleteMemoById(id: Long)

    @Query("DELETE FROM voice_memos")
    suspend fun clearMemos()

    @Query("SELECT * FROM document_vault ORDER BY expiryEpochMs ASC")
    fun observeDocuments(): Flow<List<DocumentVaultEntity>>

    @Query("SELECT COUNT(*) FROM document_vault")
    suspend fun countDocuments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: DocumentVaultEntity)

    @Query("SELECT * FROM parking_pins WHERE id = 1 LIMIT 1")
    fun observeParkingPin(): Flow<ParkingPinEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParkingPin(pin: ParkingPinEntity)

    @Query("DELETE FROM parking_pins")
    suspend fun clearParkingPin()

    @Query("SELECT * FROM ice_card WHERE id = 1 LIMIT 1")
    fun observeIceCard(): Flow<IceCardEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIceCard(card: IceCardEntity)

    @Query("SELECT * FROM route_history ORDER BY visitCount DESC, lastUsedMs DESC LIMIT 25")
    fun observeRouteHistory(): Flow<List<RouteHistoryEntity>>

    @Query("SELECT * FROM route_history WHERE placeKey = :placeKey LIMIT 1")
    suspend fun getRouteHistoryByKey(placeKey: String): RouteHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRouteHistory(entry: RouteHistoryEntity)

    @Query("DELETE FROM route_history WHERE placeKey = :placeKey")
    suspend fun deleteRouteHistoryByKey(placeKey: String)

    @Query("DELETE FROM route_history")
    suspend fun clearRouteHistory()
}

@Database(
    entities = [
        RideEntity::class,
        TrackPointEntity::class,
        BikeProfileEntity::class,
        ServiceItemEntity::class,
        FuelLogEntity::class,
        RiderBadgeEntity::class,
        HazardPinEntity::class,
        VoiceMemoEntity::class,
        DocumentVaultEntity::class,
        ParkingPinEntity::class,
        IceCardEntity::class,
        RouteHistoryEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class RedLineDatabase : RoomDatabase() {
    abstract fun rideDao(): RideDao
    abstract fun garageDao(): GarageDao
    abstract fun safetyDao(): SafetyDao
}

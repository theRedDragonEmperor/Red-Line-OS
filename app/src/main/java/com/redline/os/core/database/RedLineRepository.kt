package com.redline.os.core.database

import android.content.Context
import com.redline.os.feature.navigation.GpxExporter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unified Room persistence layer for Rides (with 10s batched TrackPoints + crash recovery),
 * BikeProfiles, ServiceItems, FuelLogs (auto km/L), RiderBadges, HazardPins, VoiceMemos,
 * DocumentVault, ParkingPin ("Where Did I Park?"), and Medical ICE Card.
 */
@Singleton
class RedLineRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val rideDao: RideDao,
    private val garageDao: GarageDao,
    private val safetyDao: SafetyDao
) {
    val rides: Flow<List<RideEntity>> = rideDao.observeRides()
    val bikes: Flow<List<BikeProfileEntity>> = garageDao.observeBikes()
    val services: Flow<List<ServiceItemEntity>> = garageDao.observeServices()
    val fuelLogs: Flow<List<FuelLogEntity>> = garageDao.observeFuelLogs()
    val badges: Flow<List<RiderBadgeEntity>> = garageDao.observeBadges()
    val hazards: Flow<List<HazardPinEntity>> = safetyDao.observeHazards()
    val memos: Flow<List<VoiceMemoEntity>> = safetyDao.observeMemos()
    val documents: Flow<List<DocumentVaultEntity>> = safetyDao.observeDocuments()
    val parkingPin: Flow<ParkingPinEntity?> = safetyDao.observeParkingPin()
    val iceCard: Flow<IceCardEntity?> = safetyDao.observeIceCard()
    val routeHistory: Flow<List<RouteHistoryEntity>> = safetyDao.observeRouteHistory()

    private val pendingPoints = mutableListOf<TrackPointEntity>()
    private var lastFlushMs = 0L

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        // Intentionally left blank: no dummy bikes/OBD/service data seeded until user connects a bike/OBD.
    }

    suspend fun getOrStartActiveRide(title: String = "Active Ride"): Pair<Long, Boolean> = withContext(Dispatchers.IO) {
        val existing = rideDao.getActiveRide()
        if (existing != null) return@withContext existing.id to true
        val id = rideDao.insertRide(RideEntity(title = title, startedAt = System.currentTimeMillis()))
        id to false
    }

    suspend fun bufferTrackPoint(rideId: Long, lat: Double, lng: Double, altM: Int, speedKmh: Float, leanDeg: Float, forceFlush: Boolean = false) {
        val now = System.currentTimeMillis()
        synchronized(pendingPoints) {
            pendingPoints.add(
                TrackPointEntity(
                    rideId = rideId,
                    timestamp = now,
                    lat = lat,
                    lng = lng,
                    altitudeM = altM.toFloat(),
                    speedKmh = speedKmh,
                    leanDeg = leanDeg
                )
            )
            if (forceFlush || now - lastFlushMs >= 8_000L || pendingPoints.size >= 8) {
                val batch = pendingPoints.toList()
                pendingPoints.clear()
                lastFlushMs = now
                return@synchronized batch
            }
            return@synchronized null
        }?.let { batch ->
            withContext(Dispatchers.IO) { rideDao.insertTrackPoints(batch) }
        }
    }

    suspend fun finishRide(
        rideId: Long,
        distMeters: Double,
        maxSpeedKmh: Float,
        lastLat: Double,
        lastLng: Double,
        bikeLabel: String? = null
    ): File? =
        withContext(Dispatchers.IO) {
            val batch = synchronized(pendingPoints) {
                pendingPoints.toList().also { pendingPoints.clear() }
            }
            if (batch.isNotEmpty()) rideDao.insertTrackPoints(batch)
            val points = rideDao.getTrackPointsForRide(rideId)
            val ride = RideEntity(
                id = rideId,
                title = "Ride_$rideId",
                startedAt = points.firstOrNull()?.timestamp ?: System.currentTimeMillis(),
                endedAt = System.currentTimeMillis(),
                distanceMeters = distMeters,
                maxSpeedKmh = maxSpeedKmh
            )
            val file = if (points.size >= 2) GpxExporter.exportRide(context, ride, points, bikeLabel) else null
            rideDao.finishRide(rideId, System.currentTimeMillis(), distMeters, maxSpeedKmh, file?.absolutePath)
            saveParkingPin(lastLat, lastLng, "Last Ride End")
            file
        }

    suspend fun exportRideToGpx(ride: RideEntity, bikeLabel: String? = null): File? = withContext(Dispatchers.IO) {
        val points = rideDao.getTrackPointsForRide(ride.id)
        if (points.size < 2) return@withContext null
        val file = GpxExporter.exportRide(context, ride, points, bikeLabel) ?: return@withContext null
        rideDao.updateRideGpx(ride.id, file.absolutePath)
        file
    }

    suspend fun getTrackPoints(rideId: Long): List<TrackPointEntity> = withContext(Dispatchers.IO) {
        rideDao.getTrackPointsForRide(rideId)
    }

    suspend fun renameRide(rideId: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val clean = newTitle.trim().take(60)
        if (clean.isNotEmpty()) rideDao.renameRide(rideId, clean)
    }

    suspend fun deleteRide(ride: RideEntity) = withContext(Dispatchers.IO) {
        synchronized(pendingPoints) {
            pendingPoints.removeAll { it.rideId == ride.id }
        }
        ride.gpxFilePath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) f.delete()
            }
        }
        rideDao.deleteRideById(ride.id)
    }

    suspend fun logFuel(odometerKm: Double, liters: Float, totalCost: Float, prevOdoKm: Double) =
        withContext(Dispatchers.IO) {
            val delta = (odometerKm - prevOdoKm).takeIf { it > 0.5 }
            val kml = if (delta != null && liters > 0f) (delta / liters).toFloat() else null
            garageDao.insertFuelLog(
                FuelLogEntity(
                    odometerKm = odometerKm,
                    liters = liters,
                    totalCost = totalCost,
                    computedKml = kml,
                    loggedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun saveHazardPin(label: String, lat: Double, lng: Double) = withContext(Dispatchers.IO) {
        safetyDao.insertHazard(HazardPinEntity(label = label, lat = lat, lng = lng, createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteHazardPin(id: Long) = withContext(Dispatchers.IO) {
        safetyDao.deleteHazardById(id)
    }

    suspend fun saveVoiceMemo(note: String, lat: Double, lng: Double) = withContext(Dispatchers.IO) {
        safetyDao.insertMemo(VoiceMemoEntity(note = note, lat = lat, lng = lng, createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteVoiceMemo(id: Long) = withContext(Dispatchers.IO) {
        safetyDao.deleteMemoById(id)
    }

    suspend fun saveParkingPin(lat: Double, lng: Double, label: String) = withContext(Dispatchers.IO) {
        safetyDao.upsertParkingPin(ParkingPinEntity(id = 1, lat = lat, lng = lng, label = label, savedAt = System.currentTimeMillis()))
    }

    suspend fun clearParkingPin() = withContext(Dispatchers.IO) {
        safetyDao.clearParkingPin()
    }

    suspend fun clearAllPins() = withContext(Dispatchers.IO) {
        safetyDao.clearHazards()
        safetyDao.clearMemos()
        safetyDao.clearParkingPin()
    }

    suspend fun saveIceCard(card: IceCardEntity) = withContext(Dispatchers.IO) {
        safetyDao.upsertIceCard(card.copy(id = 1))
    }

    suspend fun addDocument(docType: String, identifier: String, expiryEpochMs: Long) = withContext(Dispatchers.IO) {
        safetyDao.upsertDocument(DocumentVaultEntity(docType = docType, identifier = identifier, expiryEpochMs = expiryEpochMs))
    }

    suspend fun markServiceDone(item: ServiceItemEntity, currentOdoKm: Int) = withContext(Dispatchers.IO) {
        garageDao.upsertService(item.copy(lastDoneOdoKm = currentOdoKm, lastDoneAt = System.currentTimeMillis()))
    }

    suspend fun recordDestinationVisit(
        label: String,
        displayAddress: String,
        destLat: Double,
        destLng: Double,
        profileName: String
    ) = withContext(Dispatchers.IO) {
        val cleanLabel = label.trim().ifBlank { "Destination" }
        val latBucket = kotlin.math.round(destLat * 650.0).toInt()
        val lngBucket = kotlin.math.round(destLng * 650.0).toInt()
        val norm = cleanLabel.lowercase(java.util.Locale.US).replace(Regex("[^a-z0-9]"), "").take(16)
        val key = "$latBucket:$lngBucket:$norm"
        val existing = safetyDao.getRouteHistoryByKey(key)
        safetyDao.upsertRouteHistory(
            RouteHistoryEntity(
                placeKey = key,
                label = cleanLabel,
                displayAddress = displayAddress.ifBlank { cleanLabel },
                destLat = destLat,
                destLng = destLng,
                profileName = profileName,
                visitCount = (existing?.visitCount ?: 0) + 1,
                lastUsedMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteRouteHistory(placeKey: String) = withContext(Dispatchers.IO) {
        safetyDao.deleteRouteHistoryByKey(placeKey)
    }

    suspend fun clearRouteHistory() = withContext(Dispatchers.IO) {
        safetyDao.clearRouteHistory()
    }
}

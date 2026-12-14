package com.example.ridetrack.data.bike

import android.content.Context
import com.example.ridetrack.data.local.BikeDao
import com.example.ridetrack.data.local.BikeEntity
import com.example.ridetrack.domain.model.Bike
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Persistence for bike profiles plus the last bike chosen at record time. */
@Singleton
class BikeRepository @Inject constructor(
    private val bikeDao: BikeDao,
    @param:ApplicationContext context: Context
) {

    private val prefs = context.getSharedPreferences("ride_prefs", Context.MODE_PRIVATE)

    fun observeBikes(): Flow<List<Bike>> =
        bikeDao.observeBikes().map { bikes -> bikes.map { it.toDomain() } }

    suspend fun getBike(bikeId: Long): Bike? = bikeDao.getBike(bikeId)?.toDomain()

    /** Inserts a new bike when [id] is null, otherwise updates the existing row. */
    suspend fun saveBike(id: Long?, model: String, tyres: String, engineCapacityCc: Int?) {
        val entity = BikeEntity(
            id = id ?: 0L,
            model = model.trim(),
            tyres = tyres.trim(),
            engineCapacityCc = engineCapacityCc
        )
        if (id == null) {
            bikeDao.insert(entity)
        } else {
            bikeDao.update(entity)
        }
    }

    /** Deletes the bike; past rides stay but lose the reference to it. */
    suspend fun deleteBike(bikeId: Long) {
        bikeDao.deleteAndDetach(bikeId)
    }

    /** Bike preselected next time the rider taps record. */
    var lastUsedBikeId: Long?
        get() = prefs.getLong(KEY_LAST_BIKE, NO_BIKE).takeIf { it > 0L }
        set(value) {
            prefs.edit().putLong(KEY_LAST_BIKE, value ?: NO_BIKE).apply()
        }

    private fun BikeEntity.toDomain(): Bike = Bike(
        id = id,
        model = model,
        tyres = tyres,
        engineCapacityCc = engineCapacityCc
    )

    private companion object {
        const val KEY_LAST_BIKE = "last_used_bike_id"
        const val NO_BIKE = -1L
    }
}

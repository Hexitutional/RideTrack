package com.example.ridetrack.di

import android.content.Context
import androidx.room.Room
import com.example.ridetrack.data.local.BikeDao
import com.example.ridetrack.data.local.MIGRATION_1_2
import com.example.ridetrack.data.local.MIGRATION_2_3
import com.example.ridetrack.data.local.MIGRATION_3_4
import com.example.ridetrack.data.local.MIGRATION_4_5
import com.example.ridetrack.data.local.MIGRATION_5_6
import com.example.ridetrack.data.local.MIGRATION_6_7
import com.example.ridetrack.data.local.RideDao
import com.example.ridetrack.data.local.RideTrackDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Builds the single local database and exposes its DAOs. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RideTrackDatabase =
        Room.databaseBuilder(context, RideTrackDatabase::class.java, "ridetrack.db")
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()

    @Provides
    fun provideRideDao(database: RideTrackDatabase): RideDao = database.rideDao()

    @Provides
    fun provideBikeDao(database: RideTrackDatabase): BikeDao = database.bikeDao()
}

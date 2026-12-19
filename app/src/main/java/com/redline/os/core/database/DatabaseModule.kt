package com.redline.os.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RedLineDatabase =
        Room.databaseBuilder(context, RedLineDatabase::class.java, "redline_os.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideRideDao(db: RedLineDatabase): RideDao = db.rideDao()

    @Provides
    fun provideGarageDao(db: RedLineDatabase): GarageDao = db.garageDao()

    @Provides
    fun provideSafetyDao(db: RedLineDatabase): SafetyDao = db.safetyDao()
}

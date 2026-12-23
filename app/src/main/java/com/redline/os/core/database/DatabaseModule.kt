package com.redline.os.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `route_history` (
                `placeKey` TEXT NOT NULL,
                `label` TEXT NOT NULL,
                `displayAddress` TEXT NOT NULL,
                `destLat` REAL NOT NULL,
                `destLng` REAL NOT NULL,
                `profileName` TEXT NOT NULL,
                `visitCount` INTEGER NOT NULL,
                `lastUsedMs` INTEGER NOT NULL,
                PRIMARY KEY(`placeKey`)
            )
            """.trimIndent()
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RedLineDatabase =
        Room.databaseBuilder(context, RedLineDatabase::class.java, "redline_os.db")
            .addMigrations(MIGRATION_3_4)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideRideDao(db: RedLineDatabase): RideDao = db.rideDao()

    @Provides
    fun provideGarageDao(db: RedLineDatabase): GarageDao = db.garageDao()

    @Provides
    fun provideSafetyDao(db: RedLineDatabase): SafetyDao = db.safetyDao()
}

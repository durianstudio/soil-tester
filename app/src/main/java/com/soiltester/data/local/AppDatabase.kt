package com.soiltester.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.soiltester.data.model.AppNotification
import com.soiltester.data.model.Plot
import com.soiltester.data.model.SoilReading

@Database(entities = [SoilReading::class, Plot::class, AppNotification::class], version = 7, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun soilReadingDao(): SoilReadingDao
    abstract fun plotDao(): PlotDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN photoPath TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN deviceName TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN soilType TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN soilTypeConfidence REAL DEFAULT NULL")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN crop TEXT DEFAULT NULL")
            }
        }

        /**
         * Plots become their own table. Every distinct reading label turns into a plot
         * (crop and location from its latest reading) and readings are linked by plotId.
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS plots (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, crop TEXT NOT NULL, " +
                        "size REAL, sizeUnit TEXT NOT NULL, latitude REAL, longitude REAL, " +
                        "createdAt INTEGER NOT NULL, retestDueAt INTEGER)"
                )
                db.execSQL(
                    "INSERT INTO plots (name, crop, sizeUnit, latitude, longitude, createdAt) " +
                        "SELECT r.label, " +
                        "COALESCE((SELECT c.crop FROM soil_readings c WHERE c.label = r.label AND c.crop IS NOT NULL ORDER BY c.timestamp DESC LIMIT 1), 'general'), " +
                        "'m2', " +
                        "(SELECT g.latitude FROM soil_readings g WHERE g.label = r.label AND g.latitude IS NOT NULL ORDER BY g.timestamp DESC LIMIT 1), " +
                        "(SELECT g.longitude FROM soil_readings g WHERE g.label = r.label AND g.longitude IS NOT NULL ORDER BY g.timestamp DESC LIMIT 1), " +
                        "MIN(r.timestamp) " +
                        "FROM soil_readings r WHERE r.label IS NOT NULL AND TRIM(r.label) != '' GROUP BY r.label"
                )
                db.execSQL("ALTER TABLE soil_readings ADD COLUMN plotId INTEGER DEFAULT NULL")
                db.execSQL("UPDATE soil_readings SET plotId = (SELECT p.id FROM plots p WHERE p.name = soil_readings.label)")
            }
        }

        /** In-app notification inbox (screen 15). */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS notifications (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind TEXT NOT NULL, title TEXT NOT NULL, " +
                        "body TEXT NOT NULL, createdAt INTEGER NOT NULL, read INTEGER NOT NULL, plotId INTEGER, dedupeKey TEXT)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notifications_dedupeKey ON notifications (dedupeKey)")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "soiltester.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}

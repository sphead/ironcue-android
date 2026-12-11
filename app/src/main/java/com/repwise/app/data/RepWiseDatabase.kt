package com.repwise.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutEntity::class,
        SetEntity::class,
        CoachNoteEntity::class,
        ProfileEntity::class,
        FeedbackEntity::class,
        BodyLogEntity::class,
    ],
    version = 9,
    exportSchema = true,
)
abstract class RepWiseDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        /** v0.1 → v0.2: supersets, session length, pain logs, coach feedback. Keeps all logged data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `supersetGroup` INTEGER")
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `sessionMinutes` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pain_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`joint` TEXT NOT NULL, " +
                        "`severity` INTEGER NOT NULL, " +
                        "`loggedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `feedback` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`exerciseId` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)",
                )
            }
        }

        /** v0.3 → v0.4: kg/lb preference, optional sex and age for starting-weight estimates. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `useLbs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `sex` TEXT")
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `age` INTEGER")
            }
        }

        /** v0.5 → v0.6: display name and member-since date. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `displayName` TEXT")
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `createdAt` INTEGER")
            }
        }

        /** v0.6 → v0.7: pain mode replaced by session-only "Avoid an area today"; stored pain history is deleted. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `pain_logs`")
            }
        }

        /** v0.7 → v0.8: custom exercises. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `isCustom` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v0.9 → v0.10: sample workouts for testing. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workouts` ADD COLUMN `isSample` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v1.1: body weight and measurements log. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_log` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`metric` TEXT NOT NULL, " +
                        "`value` REAL NOT NULL, " +
                        "`takenAt` INTEGER NOT NULL)",
                )
            }
        }

        /** v1.3: drop sets. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sets` ADD COLUMN `dropSet` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): RepWiseDatabase =
            Room.databaseBuilder(context, RepWiseDatabase::class.java, "ironcue.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                .build()
    }
}

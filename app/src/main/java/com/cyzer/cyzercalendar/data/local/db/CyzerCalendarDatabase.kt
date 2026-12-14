package com.cyzer.cyzercalendar.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.cyzer.cyzercalendar.data.holiday.BrazilianHolidayEngine
import com.cyzer.cyzercalendar.data.local.dao.CalendarDao
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import com.cyzer.cyzercalendar.data.security.KeystoreManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.time.LocalDate

@Database(entities = [EventEntity::class, HolidayEntity::class, CalendarEntity::class], version = 8, exportSchema = true)
abstract class CyzerCalendarDatabase : RoomDatabase() {
    abstract fun calendarDao(): CalendarDao

    companion object {
        @Volatile private var INSTANCE: CyzerCalendarDatabase? = null

        fun getInstance(context: Context): CyzerCalendarDatabase {
            return INSTANCE ?: synchronized(this) {
                val passphrase = KeystoreManager.getOrCreatePassphrase(context)
                val factory = SupportOpenHelperFactory(passphrase)

                val db = Room.databaseBuilder(
                    context.applicationContext,
                    CyzerCalendarDatabase::class.java,
                    "cyzercalendar.db"
                )
                    .openHelperFactory(factory)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Fresh installs never run MIGRATION_2_3, so seed the default calendar
                            // here too. Without this row `visibleCalendarIds` is empty and the month
                            // grid silently filters out every event (LIST mode still shows them).
                            db.execSQL(
                                "INSERT OR IGNORE INTO calendars " +
                                    "(id, name, colorHex, isVisible, isDefault, reminderMinutes) " +
                                    "VALUES (1, 'Personal', 4281269332, 1, 1, 10)"
                            )
                            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                            scope.launch {
                                try {
                                    val dao = getInstance(context).calendarDao()
                                    val currentYear = LocalDate.now().year
                                    val holidays = mutableListOf<HolidayEntity>()
                                    for (year in (currentYear - 1)..(currentYear + 1)) {
                                        holidays.addAll(BrazilianHolidayEngine.holidaysForYear(year))
                                    }
                                    dao.insertHolidays(holidays)
                                } catch (e: Exception) {
                                    Log.e("CyzerCalendarDB", "Failed to seed holidays", e)
                                }
                            }
                        }
                    })
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .build()
                INSTANCE = db
                db
            }
        }

        /** Drops the cached handle so the next [getInstance] re-opens storage (recovery/retry). */
        fun resetInstance() {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {
                    // Already closed / storage unavailable — nothing else to release.
                }
                INSTANCE = null
            }
        }

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE events ADD COLUMN startHour INTEGER NOT NULL DEFAULT 9")
                db.execSQL("ALTER TABLE events ADD COLUMN startMinute INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE events ADD COLUMN endHour INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE events ADD COLUMN endMinute INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // 1. calendars table + default "Personal" calendar
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS calendars (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        colorHex INTEGER NOT NULL,
                        isVisible INTEGER NOT NULL DEFAULT 1,
                        isDefault INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("INSERT OR IGNORE INTO calendars (id, name, colorHex, isVisible, isDefault) VALUES (1, 'Personal', 4281269332, 1, 1)")

                // 2. new events table
                db.execSQL("DROP TABLE IF EXISTS events_v3")
                db.execSQL("""
                    CREATE TABLE events_v3 (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        startEpochDay INTEGER NOT NULL,
                        startMinuteOfDay INTEGER NOT NULL DEFAULT 540,
                        endMinuteOfDay INTEGER NOT NULL DEFAULT 600,
                        isAllDay INTEGER NOT NULL DEFAULT 0,
                        spanDays INTEGER NOT NULL DEFAULT 1,
                        recurrence TEXT NOT NULL DEFAULT 'NONE',
                        recurrenceInterval INTEGER NOT NULL DEFAULT 1,
                        recurrenceEndType TEXT NOT NULL DEFAULT 'NEVER',
                        recurrenceEndCount INTEGER NOT NULL DEFAULT 0,
                        recurrenceEndEpochDay INTEGER NOT NULL DEFAULT 0,
                        calendarId INTEGER NOT NULL DEFAULT 1,
                        energyLevel TEXT NOT NULL DEFAULT 'MODERATE',
                        state TEXT NOT NULL DEFAULT 'ACTIVE'
                    )
                """.trimIndent())

                // 3. copy old rows
                db.execSQL("""
                    INSERT INTO events_v3 (id, title, description, startEpochDay, startMinuteOfDay, endMinuteOfDay, recurrence)
                    SELECT id, title, description,
                           epochMillis / 86400000,
                           startHour * 60 + startMinute,
                           endHour * 60 + endMinute,
                           recurrence
                    FROM events
                """.trimIndent())

                db.execSQL("DROP TABLE IF EXISTS events_old")
                db.execSQL("ALTER TABLE events RENAME TO events_old")
                db.execSQL("ALTER TABLE events_v3 RENAME TO events")
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN exceptionEpochDays TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS events_v6")
                db.execSQL("""
                    CREATE TABLE events_v6 (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        startEpochDay INTEGER NOT NULL,
                        startMinuteOfDay INTEGER NOT NULL DEFAULT 540,
                        endMinuteOfDay INTEGER NOT NULL DEFAULT 600,
                        isAllDay INTEGER NOT NULL DEFAULT 0,
                        spanDays INTEGER NOT NULL DEFAULT 1,
                        recurrence TEXT NOT NULL DEFAULT 'NONE',
                        recurrenceInterval INTEGER NOT NULL DEFAULT 1,
                        recurrenceEndType TEXT NOT NULL DEFAULT 'NEVER',
                        recurrenceEndCount INTEGER NOT NULL DEFAULT 0,
                        recurrenceEndEpochDay INTEGER NOT NULL DEFAULT 0,
                        calendarId INTEGER NOT NULL DEFAULT 1,
                        energyLevel TEXT NOT NULL DEFAULT 'MODERATE',
                        state TEXT NOT NULL DEFAULT 'ACTIVE',
                        exceptionEpochDays TEXT NOT NULL DEFAULT '',
                        uuid TEXT NOT NULL DEFAULT ''
                    )
                """.trimIndent())

                db.execSQL("""
                    INSERT INTO events_v6 (id, title, description, startEpochDay, startMinuteOfDay, endMinuteOfDay, isAllDay, spanDays, recurrence, recurrenceInterval, recurrenceEndType, recurrenceEndCount, recurrenceEndEpochDay, calendarId, energyLevel, state, exceptionEpochDays, uuid)
                    SELECT id, title, description, startEpochDay, startMinuteOfDay, endMinuteOfDay, isAllDay, spanDays, recurrence, recurrenceInterval, recurrenceEndType, recurrenceEndCount, recurrenceEndEpochDay, calendarId, energyLevel, state, exceptionEpochDays, uuid
                    FROM events
                """.trimIndent())

                db.execSQL("DROP TABLE events")
                db.execSQL("ALTER TABLE events_v6 RENAME TO events")
            }
        }

        private val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Per-calendar default reminder lead time (minutes before start).
                db.execSQL("ALTER TABLE calendars ADD COLUMN reminderMinutes INTEGER NOT NULL DEFAULT 10")
                // Per-event override: -1 = inherit calendar default, <= -2 = reminders disabled.
                db.execSQL("ALTER TABLE events ADD COLUMN reminderMinutes INTEGER NOT NULL DEFAULT -1")
            }
        }

        private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE brazilian_holidays ADD COLUMN isFacultativo INTEGER NOT NULL DEFAULT 0")
                // Recompute the surrounding years so existing installs pick up the corrected
                // Feriado Nacional / Ponto Facultativo classification (and Nov 20, added 2024+).
                val currentYear = LocalDate.now().year
                for (year in (currentYear - 1)..(currentYear + 1)) {
                    BrazilianHolidayEngine.holidaysForYear(year).forEach { h ->
                        db.execSQL(
                            "INSERT OR REPLACE INTO brazilian_holidays (date, nameEn, namePt, isFacultativo) VALUES (?, ?, ?, ?)",
                            arrayOf(h.date, h.nameEn, h.namePt, if (h.isFacultativo) 1 else 0)
                        )
                    }
                }
            }
        }
    }
}

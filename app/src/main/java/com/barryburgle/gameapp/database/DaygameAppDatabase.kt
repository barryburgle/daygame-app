package com.barryburgle.gameapp.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.barryburgle.gameapp.dao.challenge.ChallengeDao
import com.barryburgle.gameapp.dao.date.AggregatedDatesDao
import com.barryburgle.gameapp.dao.date.DateDao
import com.barryburgle.gameapp.dao.date.DateModelDao
import com.barryburgle.gameapp.dao.date.DatePhaseDao
import com.barryburgle.gameapp.dao.lead.LeadDao
import com.barryburgle.gameapp.dao.ping.PingDao
import com.barryburgle.gameapp.dao.ping.SentPingDao
import com.barryburgle.gameapp.dao.pinpoint.PinPointDao
import com.barryburgle.gameapp.dao.recording.RecordingReviewDao
import com.barryburgle.gameapp.dao.session.AbstractSessionDao
import com.barryburgle.gameapp.dao.session.AggregatedSessionsDao
import com.barryburgle.gameapp.dao.set.SetDao
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.model.challenge.Challenge
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.date.DateModel
import com.barryburgle.gameapp.model.date.DatePhase
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.ping.Ping
import com.barryburgle.gameapp.model.ping.SentPing
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.session.PinPoint
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.model.setting.Setting

@Database(
    entities = [
        AbstractSession::class,
        Setting::class,
        Lead::class,
        Date::class,
        SingleSet::class,
        Challenge::class,
        PinPoint::class,
        Ping::class,
        SentPing::class,
        DateModel::class,
        DatePhase::class,
        RecordingReview::class
    ],
    version = 10
)
@TypeConverters(Converters::class)
abstract class DaygameAppDatabase : RoomDatabase() {
    abstract val abstractSessionDao: AbstractSessionDao
    abstract val aggregatedSessionsDao: AggregatedSessionsDao
    abstract val aggregatedDatesDao: AggregatedDatesDao
    abstract val settingDao: SettingDao
    abstract val leadDao: LeadDao
    abstract val pingDao: PingDao
    abstract val sentPingDao: SentPingDao
    abstract val dateDao: DateDao
    abstract val setDao: SetDao
    abstract val challengeDao: ChallengeDao
    abstract val pinPointDao: PinPointDao
    abstract val dateModelDao: DateModelDao
    abstract val datePhaseDao: DatePhaseDao
    abstract val recordingReviewDao: RecordingReviewDao

    companion object {
        private const val DATABASE_NAME = "game_app_db"
        private var INSTANCE: DaygameAppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS setting (id TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL);"
                            + "INSERT INTO setting(id,value) VALUES ('${SettingDao.EXPORT_SESSIONS_FILE_NAME_ID}','daygame_export')"
                            + "INSERT INTO setting(id,value) VALUES ('${SettingDao.IMPORT_SESSIONS_FILE_NAME_ID}','daygame_export_yyyy_mm_dd_hh_mm.csv')"
                            + "INSERT INTO setting(id,value) VALUES ('${SettingDao.EXPORT_FOLDER_ID}','Download')"
                            + "INSERT INTO setting(id,value) VALUES ('${SettingDao.LAST_SESSION_AVERAGE_QUANTITY_ID}','4')"
                            + "INSERT INTO setting(id,value) VALUES ('${SettingDao.NOTIFICATION_TIME_ID}','18:00')"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS lead (id INTEGER NOT NULL PRIMARY KEY, insert_time TEXT NOT NULL, session_id INTEGER NULL, name TEXT NULL, contact TEXT NULL, nationality TEXT NULL, age INTEGER NOT NULL);"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS meeting (id INTEGER NOT NULL PRIMARY KEY, insert_time TEXT NULL, lead_id INTEGER NULL, location TEXT NULL, meeting_date TEXT NULL, start_hour TEXT NULL, end_hour TEXT NULL, cost INTEGER NULL, date_number INTEGER NOT NULL, date_type TEXT NOT NULL, pull INTEGER NOT NULL, bounce INTEGER NOT NULL, kiss INTEGER NOT NULL, lay INTEGER NOT NULL, recorded INTEGER NOT NULL, sticking_points TEXT NULL, tweet_url TEXT NULL, date_time INTEGER NULL, day_of_week INTEGER NULL, week_number INTEGER NULL);"
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS single_set (id INTEGER NOT NULL PRIMARY KEY, insert_time TEXT NULL, start_hour TEXT NULL, end_hour TEXT NULL, set_date TEXT NULL, session_id INTEGER NULL, location TEXT NULL, conversation INTEGER NOT NULL, contact INTEGER NOT NULL, instant_date INTEGER NOT NULL, recorded INTEGER NOT NULL, lead_id INTEGER NULL, date_id INTEGER NULL, sticking_points TEXT NULL, tweet_url TEXT NULL, set_time INTEGER NULL, day_of_week INTEGER NULL, week_number INTEGER NULL);"
                )
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS challenge (id INTEGER NOT NULL PRIMARY KEY, insert_time TEXT NOT NULL, name TEXT NULL, description TEXT NULL, start_date TEXT NOT NULL, end_date TEXT NOT NULL, challenge_type TEXT NOT NULL, goal INTEGER NOT NULL, tweet_url TEXT NULL, day_of_week INTEGER NOT NULL);"
                )
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE lead ADD COLUMN contact_lookup_key TEXT")
                database.execSQL("ALTER TABLE lead ADD COLUMN instagram_url TEXT")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pinpoint` (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `source_event_id` INTEGER NOT NULL, `source_event_type` TEXT NOT NULL, `pinpoint_type` TEXT NOT NULL, `local_timestamp` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, day_of_week INTEGER NOT NULL);"
                )
                database.execSQL("ALTER TABLE lead ADD COLUMN pinpoint_id INTEGER NULL")
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ping` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NULL, `web_url` TEXT NULL, `local_media_uri` TEXT NULL)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sent_ping` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ping_id` INTEGER NOT NULL, `lead_id` INTEGER NOT NULL, `sent_hour` TEXT NOT NULL, `reaction` TEXT NULL)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `date_model` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NULL, `phases` TEXT NOT NULL)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `date_phase` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `duration` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recording_review` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `event_type` TEXT NOT NULL,`event_id` INTEGER,`recording_path` TEXT,`recording_date` TEXT,`body` TEXT)"
                )
            }
        }

        fun getInstance(context: Context): DaygameAppDatabase? {
            if (INSTANCE == null) {
                synchronized(DaygameAppDatabase::class) {
                    INSTANCE = Room.databaseBuilder(
                        context.applicationContext,
                        DaygameAppDatabase::class.java, DATABASE_NAME
                    ).addMigrations(MIGRATION_1_2)
                        .addMigrations(MIGRATION_2_3)
                        .addMigrations(MIGRATION_3_4)
                        .addMigrations(MIGRATION_4_5)
                        .addMigrations(MIGRATION_5_6)
                        .addMigrations(MIGRATION_6_7)
                        .addMigrations(MIGRATION_7_8)
                        .addMigrations(MIGRATION_8_9)
                        .addMigrations(MIGRATION_9_10)
                        .build()
                }
            }
            return INSTANCE
        }

        fun destroyInstance() {
            INSTANCE = null
        }
    }
}
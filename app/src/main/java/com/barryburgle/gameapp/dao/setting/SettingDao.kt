package com.barryburgle.gameapp.dao.setting

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.OnConflictStrategy.Companion.REPLACE
import androidx.room.Query
import com.barryburgle.gameapp.model.setting.Setting
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingDao {
    companion object {
        const val LATEST_AVAILABLE_ID: String = "latest_available"
        const val LATEST_PUBLISH_DATE_ID: String = "latest_publish_date"
        const val LATEST_CHANGELOG_ID: String = "latest_changelog"
        const val LATEST_DOWNLOAD_URL_ID: String = "latest_download_url"
        const val EXPORT_FOLDER_ID: String = "export_folder"
        const val IMPORT_FOLDER_ID: String = "import_folder"
        const val BACKUP_FOLDER_ID: String = "backup_folder"
        const val RECORDINGS_FOLDER_ID: String = "recordings_folder"
        const val RECORDINGS_ENABLED_ID: String = "recordings_enabled"
        const val SYNC_LEGACY_RECORDINGS_ID: String = "sync_legacy_recordings"
        const val LEGACY_RECORDINGS_FOLDER_ID: String = "legacy_recordings_folder"
        const val RADIO_FOLDER_ID: String = "radio_folder"
        const val RADIO_ENABLED_ID: String = "radio_enabled"
        const val RADIO_START_FROM_BEGINNING_ID: String = "radio_start_from_beginning"
        const val NOISE_SUPPRESSION_ENABLED_ID: String = "noise_suppression_enabled"
        const val NOISE_SUPPRESSION_PERCENT_ID: String = "noise_suppression_percent"
        const val AUDIO_COMPRESSION_ENABLED_ID: String = "audio_compression_enabled"
        const val AUDIO_COMPRESSION_PERCENT_ID: String = "audio_compression_percent"
        const val EXPORT_HEADER_ID: String = "export_header"
        const val IMPORT_HEADER_ID: String = "import_header"
        const val BACKUP_ACTIVE_ID: String = "backup_active"
        const val BACKUP_NUMBER_ID: String = "backup_number"
        const val LAST_SESSION_AVERAGE_QUANTITY_ID: String = "average_last"
        const val LAST_SESSIONS_SHOWN_ID: String = "last_sessions"
        const val LAST_WEEKS_SHOWN_ID: String = "last_weeks"
        const val LAST_MONTHS_SHOWN_ID: String = "last_months"
        const val NOTIFICATION_TIME_ID: String = "notification_time"
        const val DEFAULT_MOVING_AVERAGE_WINDOW: Int = 4
        const val DEFAULT_LAST_SESSIONS_SHOWN: Int = 14
        const val DEFAULT_LAST_WEEKS_SHOWN: Int = 8
        const val DEFAULT_LAST_MONTHS_SHOWN: Int = 4
        const val EXPORT_SESSIONS_FILE_NAME_ID: String = "export_sessions_file_name"
        const val IMPORT_SESSIONS_FILE_NAME_ID: String = "import_sessions_file_name"
        const val DEFAULT_SESSIONS_EXPORT_FILE_NAME: String = "sessions_export"
        const val DEFAULT_SESSIONS_IMPORT_FILE_NAME: String = "sessions_export_yyyy_mm_dd_hh_mm.csv"
        const val EXPORT_LEADS_FILE_NAME_ID: String = "export_leads_file_name"
        const val IMPORT_LEADS_FILE_NAME_ID: String = "import_leads_file_name"
        const val EXPORT_DATES_FILE_NAME_ID: String = "export_dates_file_name"
        const val IMPORT_DATES_FILE_NAME_ID: String = "import_dates_file_name"
        const val EXPORT_SETS_FILE_NAME_ID: String = "export_sets_file_name"
        const val IMPORT_SETS_FILE_NAME_ID: String = "import_sets_file_name"
        const val EXPORT_CHALLENGES_FILE_NAME_ID: String = "export_challenges_file_name"
        const val IMPORT_CHALLENGES_FILE_NAME_ID: String = "import_challenges_file_name"
        const val EXPORT_PINPOINTS_FILE_NAME_ID: String = "export_pinpoints_file_name"
        const val IMPORT_PINPOINTS_FILE_NAME_ID: String = "import_pinpoints_file_name"
        const val EXPORT_PINGS_FILE_NAME_ID: String = "export_pings_file_name"
        const val IMPORT_PINGS_FILE_NAME_ID: String = "import_pings_file_name"
        const val EXPORT_SENT_PINGS_FILE_NAME_ID: String = "export_sent_pings_file_name"
        const val IMPORT_SENT_PINGS_FILE_NAME_ID: String = "import_sent_pings_file_name"
        const val EXPORT_DATE_PHASES_FILE_NAME_ID: String = "export_date_phases_file_name"
        const val IMPORT_DATE_PHASES_FILE_NAME_ID: String = "import_date_phases_file_name"
        const val EXPORT_DATE_MODELS_FILE_NAME_ID: String = "export_date_models_file_name"
        const val IMPORT_DATE_MODELS_FILE_NAME_ID: String = "import_date_models_file_name"
        const val EXPORT_RECORDING_REVIEWS_FILE_NAME_ID: String = "export_recording_reviews_file_name"
        const val IMPORT_RECORDING_REVIEWS_FILE_NAME_ID: String = "import_recording_reviews_file_name"
        const val EXPORT_SETTINGS_FILE_NAME_ID: String = "export_settings_file_name"
        const val IMPORT_SETTINGS_FILE_NAME_ID: String = "import_settings_file_name"
        const val GENERATE_IDATE_ID: String = "generate_idate"
        const val PINPOINT_INTERACTIONS_ID: String = "pinpoint_interactions"
        const val FOLLOW_COUNT_ID: String = "follow_count"
        const val SUGGEST_LEADS_NATIONALITY_ID: String = "suggest_leads_nationality"
        const val SHOWN_NATIONALITIES_ID: String = "shown_nationalities"
        const val ARCHIVE_BACKUP_FOLDER_ID: String = "archive_backup"
        const val IS_CLEANING_ID: String = "is_cleaning"
        const val THEME_SYS_FOLLOW_ID: String = "theme_sys_follow"
        const val SIMPLE_PLUS_ONE_REPORT_ID: String = "simple_plus_one_report"
        const val NEVER_SHARE_LEAD_INFO_ID: String = "never_share_lead_info"
        const val COPY_REPORT_ON_CLIPBOARD_ID: String = "copy_report_on_clipboard"
        const val SHOW_CURRENT_WEEK_SUMMARY_ID: String = "show_current_week_summary"
        const val SHOW_CURRENT_MONTH_SUMMARY_ID: String = "show_current_month_summary"
        const val SHOW_CURRENT_CHALLENGE_SUMMARY_ID: String = "show_current_challenge_summary"
        const val INCREMENT_CHALLENGE_GOAL_ID: String = "increment_challenge_goal"
        const val DEFAULT_CHALLENGE_GOAL_ID: String = "default_challenge_goal"
        const val THEME_ID: String = "theme_id"
        const val LIVE_SESSION_NOTIFICATION_ENABLED_ID: String = "live_session_notification_enabled"
        const val SHOW_STICKING_POINTS_IN_LIVE_SESSION_NOTIFICATION_ID: String = "show_sticking_points_in_live_session_notification"
        const val LIVE_SESSION_SITTING_REMINDER_ENABLED_ID: String =
            "live_session_sitting_reminder_enabled"
        const val LIVE_SESSION_SITTING_REMINDER_INTERVAL_ID: String =
            "live_session_sitting_reminder_interval"

        const val WRITE_HER_REMINDER_ENABLED_ID: String =
            "write_her_reminder_enabled"

        const val WRITE_HER_REMINDER_INTERVAL_ID: String =
            "write_her_reminder_interval"
        const val LIVE_SESSION_SHARE_ENABLED_ID: String = "live_session_share_enabled"
        const val LIVE_SESSION_SHAKE_DICE_ENABLED_ID: String = "live_session_shake_dice_enabled"

        const val PULL_O_CLOCK_REMINDER_INTERVAL_ID: String =
            "pull_o_clock_reminder_interval"

        const val AUDIO_RECORDING_QUALITY_ID: String =
            "audio_recording_quality"
        const val TRIGGER_PULL_O_CLOCK_WITH_RECORDINGS_ENABLED_ID: String = "trigger_pull_o_clock_with_recordings_enabled"
        const val STOP_RECORDING_ON_NEW_ENTRY_ENABLED_ID: String = "stop_recording_on_new_entry_enabled"
        const val DEFAULT_LEADS_EXPORT_FILE_NAME: String = "leads_export"
        const val DEFAULT_LEADS_IMPORT_FILE_NAME: String = "leads_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_DATES_EXPORT_FILE_NAME: String = "dates_export"
        const val DEFAULT_DATES_IMPORT_FILE_NAME: String = "dates_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_SETS_EXPORT_FILE_NAME: String = "sets_export"
        const val DEFAULT_SETS_IMPORT_FILE_NAME: String = "sets_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_CHALLENGES_EXPORT_FILE_NAME: String = "challenges_export"
        const val DEFAULT_CHALLENGES_IMPORT_FILE_NAME: String =
            "challenges_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_PINPOINTS_EXPORT_FILE_NAME: String = "pinpoints_export"
        const val DEFAULT_PINPOINTS_IMPORT_FILE_NAME: String =
            "pinpoints_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_PINGS_EXPORT_FILE_NAME: String = "pings_export"
        const val DEFAULT_PINGS_IMPORT_FILE_NAME: String =
            "pings_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_SENT_PINGS_EXPORT_FILE_NAME: String = "sent_pings_export"
        const val DEFAULT_SENT_PINGS_IMPORT_FILE_NAME: String =
            "sent_pings_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_DATE_PHASES_EXPORT_FILE_NAME: String = "date_phases_export"
        const val DEFAULT_DATE_PHASES_IMPORT_FILE_NAME: String =
            "date_phases_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_DATE_MODELS_EXPORT_FILE_NAME: String = "date_models_export"
        const val DEFAULT_DATE_MODELS_IMPORT_FILE_NAME: String =
            "date_models_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_RECORDING_REVIEWS_EXPORT_FILE_NAME: String = "recording_reviews_export"
        const val DEFAULT_RECORDING_REVIEWS_IMPORT_FILE_NAME: String =
            "recording_reviews_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_SETTINGS_EXPORT_FILE_NAME: String = "settings_export"
        const val DEFAULT_SETTINGS_IMPORT_FILE_NAME: String =
            "settings_export_yyyy_mm_dd_hh_mm.csv"
        const val DEFAULT_LATEST_AVAILABLE: String = ""
        const val DEFAULT_LATEST_PUBLISH_DATE: String = ""
        const val DEFAULT_LATEST_CHANGELOG: String = ""
        const val DEFAULT_LATEST_DOWNLOAD_URL: String = ""
        const val DEFAULT_EXPORT_FOLDER: String = "Download"
        const val DEFAULT_IMPORT_FOLDER: String = "Download"
        const val DEFAULT_BACKUP_FOLDER: String = "Backup_Daygame"
        const val DEFAULT_RECORDINGS_FOLDER: String = "dg_recordings"
        const val DEFAULT_LEGACY_RECORDINGS_FOLDER: String = "Recordings"
        const val DEFAULT_RADIO_FOLDER: String = "DaygameRadio"
        const val DEFAULT_RADIO_ENABLED_FLAG: String = "false"
        const val DEFAULT_RADIO_START_FROM_BEGINNING_FLAG: String = "false"

        // off until the user enables it, which is also when the mic permission is asked for
        const val DEFAULT_RECORDINGS_ENABLED_FLAG: String = "false"
        const val DEFAULT_SYNC_LEGACY_RECORDINGS_FLAG: String = "false"
        const val DEFAULT_NOISE_SUPPRESSION_ENABLED_FLAG: String = "false"
        const val DEFAULT_AUDIO_COMPRESSION_ENABLED_FLAG: String = "false"
        // 50% amount, matching AudioPlaybackEffectPercent.getDefault()
        const val DEFAULT_PLAYBACK_EFFECT_PERCENT: String = "50"
        const val DEFAULT_EXPORT_HEADER_FLAG: String = "false"
        const val DEFAULT_IMPORT_HEADER_FLAG: String = "false"
        const val DEFAULT_BACKUP_ACTIVE_FLAG: String = "true"
        const val DEFAULT_GENERATE_IDATE_FLAG: String = "true"
        const val DEFAULT_PINPOINT_INTERACTIONS_FLAG: String = "true"
        const val DEFAULT_FOLLOW_COUNT_FLAG: String = "true"
        const val DEFAULT_SUGGEST_LEADS_NATIONALITY_FLAG: String = "true"
        const val DEFAULT_WRITE_HER_REMINDER_ENABLED_FLAG: String = "true"
        const val DEFAULT_WRITE_HER_REMINDER_INTERVAL: String = "60"
        const val DEFAULT_PULL_O_CLOCK_INTERVAL: String = "7"
        const val DEFAULT_AUDIO_RECORDING_QUALITY: String = "medium"
        const val DEFAULT_TRIGGER_PULL_O_CLOCK_WITH_RECORDINGS_ENABLED: String = "false"
        const val DEFAULT_STOP_RECORDING_ON_NEW_ENTRY_ENABLED: String = "false"
        const val DEFAULT_SHOWN_NATIONALITIES: String = "6"
        const val DEFAULT_ARCHIVE_BACKUP_FOLDER_FLAG: String = "true"
        const val DEFAULT_IS_CLEANING_FLAG: String = "false"
        const val THEME_SYS_FOLLOW_FLAG: String = "true"
        const val SIMPLE_PLUS_ONE_REPORT_FLAG: String = "true"
        const val NEVER_SHARE_LEAD_INFO_FLAG: String = "true"
        const val COPY_REPORT_ON_CLIPBOARD_FLAG: String = "true"
        const val SHOW_CURRENT_WEEK_SUMMARY_FLAG: String = "false"
        const val SHOW_CURRENT_MONTH_SUMMARY_FLAG: String = "false"
        const val SHOW_CURRENT_CHALLENGE_SUMMARY_FLAG: String = "false"
        const val DEFAULT_INCREMENT_CHALLENGE_GOAL: Int = 5
        const val DEFAULT_CHALLENGE_GOAL: Int = 20
        const val THEME_VALUE: String = "light"
        const val DEFAULT_BACKUP_NUMBER: String = "3"
        const val DEFAULT_NOTIFICATION_TIME: String = "18:00"

        const val DEFAULT_LIVE_SESSION_NOTIFICATION_FLAG: String = "true"
        const val DEFAULT_SHOW_STICKING_POINTS_IN_LIVE_SESSION_NOTIFICATION_FLAG: String = "false"
        const val DEFAULT_LIVE_SESSION_SITTING_REMINDER_FLAG: String = "true"
        const val DEFAULT_LIVE_SESSION_SITTING_REMINDER_INTERVAL: String = "30"
        const val DEFAULT_LIVE_SESSION_SHARE_FLAG: String = "false"
        const val DEFAULT_LIVE_SESSION_SHAKE_DICE_FLAG: String = "true"
        const val QUERY_LAST_SESSIONS_SHOWN =
            "SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LAST_SESSIONS_SHOWN}' ELSE value END FROM setting WHERE id = '${LAST_SESSIONS_SHOWN_ID}'"
        const val QUERY_LAST_WEEKS_SHOWN =
            "SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LAST_WEEKS_SHOWN}' ELSE value END FROM setting WHERE id = '${LAST_WEEKS_SHOWN_ID}'"
        const val QUERY_LAST_MONTHS_SHOWN =
            "SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LAST_MONTHS_SHOWN}' ELSE value END FROM setting WHERE id = '${LAST_MONTHS_SHOWN_ID}'"

        const val QUERY_SHOWN_NATIONALITIES =
            "SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SHOWN_NATIONALITIES}' ELSE value END FROM setting WHERE id = '${SHOWN_NATIONALITIES_ID}'"
    }

    @Insert(onConflict = REPLACE)
    suspend fun batchInsert(challenges: List<Setting>)

    @Query("SELECT * from setting")
    fun getAll(): Flow<List<Setting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(setting: Setting)

    @Query("DELETE FROM setting")
    suspend fun deleteAll()

    @Query("DELETE FROM setting WHERE id=:id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM setting WHERE id=:id")
    fun getById(id: String): Flow<Setting>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SESSIONS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_SESSIONS_FILE_NAME_ID}'")
    fun getExportSessionsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SESSIONS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_SESSIONS_FILE_NAME_ID}'")
    fun getImportSessionsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LEADS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_LEADS_FILE_NAME_ID}'")
    fun getExportLeadsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LEADS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_LEADS_FILE_NAME_ID}'")
    fun getImportLeadsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATES_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_DATES_FILE_NAME_ID}'")
    fun getExportDatesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATES_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_DATES_FILE_NAME_ID}'")
    fun getImportDatesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SETS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_SETS_FILE_NAME_ID}'")
    fun getExportSetsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SETS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_SETS_FILE_NAME_ID}'")
    fun getImportSetsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_CHALLENGES_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_CHALLENGES_FILE_NAME_ID}'")
    fun getExportChallengesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_CHALLENGES_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_CHALLENGES_FILE_NAME_ID}'")
    fun getImportChallengesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PINPOINTS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_PINPOINTS_FILE_NAME_ID}'")
    fun getExportPinPointsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PINPOINTS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_PINPOINTS_FILE_NAME_ID}'")
    fun getImportPinPointsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PINGS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_PINGS_FILE_NAME_ID}'")
    fun getExportPingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PINGS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_PINGS_FILE_NAME_ID}'")
    fun getImportPingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SENT_PINGS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_SENT_PINGS_FILE_NAME_ID}'")
    fun getExportSentPingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SENT_PINGS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_SENT_PINGS_FILE_NAME_ID}'")
    fun getImportSentPingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATE_PHASES_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_DATE_PHASES_FILE_NAME_ID}'")
    fun getExportDatePhasesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATE_PHASES_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_DATE_PHASES_FILE_NAME_ID}'")
    fun getImportDatePhasesFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATE_MODELS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_DATE_MODELS_FILE_NAME_ID}'")
    fun getExportDateModelsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_DATE_MODELS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_DATE_MODELS_FILE_NAME_ID}'")
    fun getImportDateModelsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RECORDING_REVIEWS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_RECORDING_REVIEWS_FILE_NAME_ID}'")
    fun getExportRecordingReviewsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RECORDING_REVIEWS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_RECORDING_REVIEWS_FILE_NAME_ID}'")
    fun getImportRecordingReviewsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SETTINGS_EXPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${EXPORT_SETTINGS_FILE_NAME_ID}'")
    fun getExportSettingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SETTINGS_IMPORT_FILE_NAME}' ELSE value END FROM setting WHERE id = '${IMPORT_SETTINGS_FILE_NAME_ID}'")
    fun getImportSettingsFilename(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_EXPORT_FOLDER}' ELSE value END FROM setting WHERE id = '${EXPORT_FOLDER_ID}'")
    fun getExportFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_IMPORT_FOLDER}' ELSE value END FROM setting WHERE id = '${IMPORT_FOLDER_ID}'")
    fun getImportFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_BACKUP_FOLDER}' ELSE value END FROM setting WHERE id = '${BACKUP_FOLDER_ID}'")
    fun getBackupFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RECORDINGS_FOLDER}' ELSE value END FROM setting WHERE id = '${RECORDINGS_FOLDER_ID}'")
    fun getRecordingsFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RECORDINGS_ENABLED_FLAG}' ELSE value END FROM setting WHERE id = '${RECORDINGS_ENABLED_ID}'")
    fun getRecordingsEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SYNC_LEGACY_RECORDINGS_FLAG}' ELSE value END FROM setting WHERE id = '${SYNC_LEGACY_RECORDINGS_ID}'")
    fun getSyncLegacyRecordings(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LEGACY_RECORDINGS_FOLDER}' ELSE value END FROM setting WHERE id = '${LEGACY_RECORDINGS_FOLDER_ID}'")
    fun getLegacyRecordingsFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RADIO_FOLDER}' ELSE value END FROM setting WHERE id = '${RADIO_FOLDER_ID}'")
    fun getRadioFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RADIO_ENABLED_FLAG}' ELSE value END FROM setting WHERE id = '${RADIO_ENABLED_ID}'")
    fun getRadioEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_RADIO_START_FROM_BEGINNING_FLAG}' ELSE value END FROM setting WHERE id = '${RADIO_START_FROM_BEGINNING_ID}'")
    fun getRadioStartFromBeginning(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_NOISE_SUPPRESSION_ENABLED_FLAG}' ELSE value END FROM setting WHERE id = '${NOISE_SUPPRESSION_ENABLED_ID}'")
    fun getNoiseSuppressionEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PLAYBACK_EFFECT_PERCENT}' ELSE value END FROM setting WHERE id = '${NOISE_SUPPRESSION_PERCENT_ID}'")
    fun getNoiseSuppressionPercent(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_AUDIO_COMPRESSION_ENABLED_FLAG}' ELSE value END FROM setting WHERE id = '${AUDIO_COMPRESSION_ENABLED_ID}'")
    fun getAudioCompressionEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PLAYBACK_EFFECT_PERCENT}' ELSE value END FROM setting WHERE id = '${AUDIO_COMPRESSION_PERCENT_ID}'")
    fun getAudioCompressionPercent(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_EXPORT_HEADER_FLAG}' ELSE value END FROM setting WHERE id = '${EXPORT_HEADER_ID}'")
    fun getExportHeaderFlag(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_IMPORT_HEADER_FLAG}' ELSE value END FROM setting WHERE id = '${IMPORT_HEADER_ID}'")
    fun getImportHeaderFlag(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_BACKUP_ACTIVE_FLAG}' ELSE value END FROM setting WHERE id = '${BACKUP_ACTIVE_ID}'")
    fun getBackupActiveFlag(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_BACKUP_NUMBER}' ELSE value END FROM setting WHERE id = '${BACKUP_NUMBER_ID}'")
    fun getBackupNumber(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_MOVING_AVERAGE_WINDOW}' ELSE value END FROM setting WHERE id = '${LAST_SESSION_AVERAGE_QUANTITY_ID}'")
    fun getAverageLast(): Flow<Int>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_GENERATE_IDATE_FLAG}' ELSE value END FROM setting WHERE id = '${GENERATE_IDATE_ID}'")
    fun getGenerateiDate(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PINPOINT_INTERACTIONS_FLAG}' ELSE value END FROM setting WHERE id = '${PINPOINT_INTERACTIONS_ID}'")
    fun getPinPointInteractions(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_FOLLOW_COUNT_FLAG}' ELSE value END FROM setting WHERE id = '${FOLLOW_COUNT_ID}'")
    fun getFollowCount(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SUGGEST_LEADS_NATIONALITY_FLAG}' ELSE value END FROM setting WHERE id = '${SUGGEST_LEADS_NATIONALITY_ID}'")
    fun getSuggestLeadsNationality(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_WRITE_HER_REMINDER_ENABLED_FLAG}' ELSE value END FROM setting WHERE id = '${WRITE_HER_REMINDER_ENABLED_ID}'")
    fun getWriteHerAfterReminderEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_WRITE_HER_REMINDER_INTERVAL}' ELSE value END FROM setting WHERE id = '${WRITE_HER_REMINDER_INTERVAL_ID}'")
    fun getWriteHerReminderInterval(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_PULL_O_CLOCK_INTERVAL}' ELSE value END FROM setting WHERE id = '${PULL_O_CLOCK_REMINDER_INTERVAL_ID}'")
    fun getPullOClockReminderInterval(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_AUDIO_RECORDING_QUALITY}' ELSE value END FROM setting WHERE id = '${AUDIO_RECORDING_QUALITY_ID}'")
    fun getAudioRecordingQuality(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_TRIGGER_PULL_O_CLOCK_WITH_RECORDINGS_ENABLED}' ELSE value END FROM setting WHERE id = '${TRIGGER_PULL_O_CLOCK_WITH_RECORDINGS_ENABLED_ID}'")
    fun getTriggerPullOClockWithRecordingsEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_STOP_RECORDING_ON_NEW_ENTRY_ENABLED}' ELSE value END FROM setting WHERE id = '${STOP_RECORDING_ON_NEW_ENTRY_ENABLED_ID}'")
    fun getStopRecordingOnNewEntryEnabled(): Flow<String>

    @Query(QUERY_SHOWN_NATIONALITIES)
    fun getShownNationalities(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_ARCHIVE_BACKUP_FOLDER_FLAG}' ELSE value END FROM setting WHERE id = '${ARCHIVE_BACKUP_FOLDER_ID}'")
    fun getArchiveBackupFolder(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_IS_CLEANING_FLAG}' ELSE value END FROM setting WHERE id = '${IS_CLEANING_ID}'")
    fun getIsCleaning(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${THEME_SYS_FOLLOW_FLAG}' ELSE value END FROM setting WHERE id = '${THEME_SYS_FOLLOW_ID}'")
    fun getThemeSysFollow(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${SIMPLE_PLUS_ONE_REPORT_FLAG}' ELSE value END FROM setting WHERE id = '${SIMPLE_PLUS_ONE_REPORT_ID}'")
    fun getSimplePlusOneReport(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${NEVER_SHARE_LEAD_INFO_FLAG}' ELSE value END FROM setting WHERE id = '${NEVER_SHARE_LEAD_INFO_ID}'")
    fun getNeverShareLeadInfo(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${COPY_REPORT_ON_CLIPBOARD_FLAG}' ELSE value END FROM setting WHERE id = '${COPY_REPORT_ON_CLIPBOARD_ID}'")
    fun getCopyReportOnClipboard(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${SHOW_CURRENT_WEEK_SUMMARY_FLAG}' ELSE value END FROM setting WHERE id = '${SHOW_CURRENT_WEEK_SUMMARY_ID}'")
    fun getShowCurrentWeekSummary(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${SHOW_CURRENT_MONTH_SUMMARY_FLAG}' ELSE value END FROM setting WHERE id = '${SHOW_CURRENT_MONTH_SUMMARY_ID}'")
    fun getShowCurrentMonthSummary(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${SHOW_CURRENT_CHALLENGE_SUMMARY_FLAG}' ELSE value END FROM setting WHERE id = '${SHOW_CURRENT_CHALLENGE_SUMMARY_ID}'")
    fun getShowCurrentChallengeSummary(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_INCREMENT_CHALLENGE_GOAL}' ELSE value END FROM setting WHERE id = '${INCREMENT_CHALLENGE_GOAL_ID}'")
    fun getIncrementChallengeGoal(): Flow<Int>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_CHALLENGE_GOAL}' ELSE value END FROM setting WHERE id = '${DEFAULT_CHALLENGE_GOAL_ID}'")
    fun getDefaultChallengeGoal(): Flow<Int>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${THEME_VALUE}' ELSE value END FROM setting WHERE id = '${THEME_ID}'")
    fun getTheme(): Flow<String>

    @Query(QUERY_LAST_SESSIONS_SHOWN)
    fun getLastSessionsShown(): Flow<Int>

    @Query(QUERY_LAST_WEEKS_SHOWN)
    fun getLastWeeksShown(): Flow<Int>

    @Query(QUERY_LAST_MONTHS_SHOWN)
    fun getLastMonthsShown(): Flow<Int>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_NOTIFICATION_TIME}' ELSE value END FROM setting WHERE id = '${NOTIFICATION_TIME_ID}'")
    fun getNotificationTime(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LATEST_AVAILABLE}' ELSE value END FROM setting WHERE id = '${LATEST_AVAILABLE_ID}'")
    fun getLatestAvailable(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LATEST_PUBLISH_DATE}' ELSE value END FROM setting WHERE id = '${LATEST_PUBLISH_DATE_ID}'")
    fun getLatestPublishDate(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LATEST_CHANGELOG}' ELSE value END FROM setting WHERE id = '${LATEST_CHANGELOG_ID}'")
    fun getLatestChangelog(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LATEST_DOWNLOAD_URL}' ELSE value END FROM setting WHERE id = '${LATEST_DOWNLOAD_URL_ID}'")
    fun getLatestDownloadUrl(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LIVE_SESSION_NOTIFICATION_FLAG}' ELSE value END FROM setting WHERE id = '${LIVE_SESSION_NOTIFICATION_ENABLED_ID}'")
    fun getLiveSessionNotificationEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_SHOW_STICKING_POINTS_IN_LIVE_SESSION_NOTIFICATION_FLAG}' ELSE value END FROM setting WHERE id = '${SHOW_STICKING_POINTS_IN_LIVE_SESSION_NOTIFICATION_ID}'")
    fun getShowStickingPointsInLiveSessionNotificationEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LIVE_SESSION_SITTING_REMINDER_FLAG}' ELSE value END FROM setting WHERE id = '${LIVE_SESSION_SITTING_REMINDER_ENABLED_ID}'")
    fun getLiveSessionSittingReminderEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LIVE_SESSION_SITTING_REMINDER_INTERVAL}' ELSE value END FROM setting WHERE id = '${LIVE_SESSION_SITTING_REMINDER_INTERVAL_ID}'")
    fun getLiveSessionSittingReminderInterval(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LIVE_SESSION_SHARE_FLAG}' ELSE value END FROM setting WHERE id = '${LIVE_SESSION_SHARE_ENABLED_ID}'")
    fun getLiveSessionShareEnabled(): Flow<String>

    @Query("SELECT CASE COUNT(*) WHEN 0 THEN '${DEFAULT_LIVE_SESSION_SHAKE_DICE_FLAG}' ELSE value END FROM setting WHERE id = '${LIVE_SESSION_SHAKE_DICE_ENABLED_ID}'")
    fun getLiveSessionShakeDiceEnabled(): Flow<String>
}
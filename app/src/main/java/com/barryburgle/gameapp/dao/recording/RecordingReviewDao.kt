package com.barryburgle.gameapp.dao.recording

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy.Companion.REPLACE
import androidx.room.Query
import androidx.room.Update
import com.barryburgle.gameapp.model.recording.RecordingReview
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingReviewDao {

    @Insert(onConflict = REPLACE)
    suspend fun insert(review: RecordingReview): Long

    @Insert(onConflict = REPLACE)
    suspend fun batchInsert(reviews: List<RecordingReview>)

    @Update
    suspend fun update(review: RecordingReview)

    @Query("DELETE FROM recording_review")
    suspend fun deleteAll()

    @Query("SELECT * FROM recording_review ORDER BY id DESC")
    fun getAll(): Flow<List<RecordingReview>>

    @Query(
        """
        SELECT * FROM recording_review
        WHERE event_type = :eventType
        AND ((event_id IS NULL AND :eventId IS NULL) OR event_id = :eventId)
        AND ((recording_path IS NULL AND :recordingPath IS NULL) OR recording_path = :recordingPath)
        ORDER BY id DESC
        LIMIT 1
        """
    )
    suspend fun getByKey(
        eventType: String,
        eventId: Long?,
        recordingPath: String?
    ): RecordingReview?
}
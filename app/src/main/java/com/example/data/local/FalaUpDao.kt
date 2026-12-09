package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FalaUpDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM session_records ORDER BY createdAtMs DESC")
    fun observeSessions(): Flow<List<SessionRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionRecordEntity): Long

    @Query("SELECT * FROM saved_phrases ORDER BY createdAtMs DESC")
    fun observePhrases(): Flow<List<SavedPhraseEntity>>

    @Query("SELECT COUNT(*) FROM saved_phrases")
    suspend fun getPhraseCount(): Int

    @Query("SELECT * FROM saved_phrases WHERE LOWER(englishText) = LOWER(:englishText) LIMIT 1")
    suspend fun findPhraseByEnglish(englishText: String): SavedPhraseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrase(phrase: SavedPhraseEntity): Long

    @Query("UPDATE saved_phrases SET mastered = :mastered, practiceCount = practiceCount + 1 WHERE id = :id")
    suspend fun updatePhraseMastery(id: Long, mastered: Boolean)

    @Query("DELETE FROM saved_phrases WHERE id = :id")
    suspend fun deletePhraseById(id: Long)
}

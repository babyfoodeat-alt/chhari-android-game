package com.chhari.game.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_matches")
data class SavedMatchEntity(
    @PrimaryKey val id: Int = 1,
    val matchId: String,
    val serializedState: String,
    val updatedAtMillis: Long,
)

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val gameMode: String,
    val kuttMode: String,
    val captureBonusMode: String,
    val winnerLabel: String,
    val winnerColor: String?,
    val winnerTeamId: String?,
    val totalCaptures: Int,
    val durationMillis: Long,
    val playedAtMillis: Long,
    val summaryJson: String,
)

@Entity(tableName = "player_profiles")
data class PlayerProfileEntity(
    @PrimaryKey val profileId: String,
    val displayName: String,
    val wins: Int = 0,
    val matchesPlayed: Int = 0,
    val totalCaptures: Int = 0,
    val lastUsedAtMillis: Long = 0L,
)

@Dao
interface SavedMatchDao {
    @Query("SELECT * FROM saved_matches WHERE id = 1 LIMIT 1")
    fun observeSavedMatch(): Flow<SavedMatchEntity?>

    @Query("SELECT * FROM saved_matches WHERE id = 1 LIMIT 1")
    suspend fun getSavedMatch(): SavedMatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMatch(entity: SavedMatchEntity)

    @Query("DELETE FROM saved_matches WHERE id = 1")
    suspend fun clearSavedMatch()
}

@Dao
interface MatchHistoryDao {
    @Query("SELECT * FROM match_history ORDER BY playedAtMillis DESC LIMIT 50")
    fun observeRecentMatches(): Flow<List<MatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: MatchHistoryEntity)

    @Query("DELETE FROM match_history")
    suspend fun clearHistory()
}

@Dao
interface PlayerProfileDao {
    @Query("SELECT * FROM player_profiles ORDER BY lastUsedAtMillis DESC")
    fun observeProfiles(): Flow<List<PlayerProfileEntity>>

    @Query("SELECT * FROM player_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun getProfile(profileId: String): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)
}

@Database(
    entities = [
        SavedMatchEntity::class,
        MatchHistoryEntity::class,
        PlayerProfileEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ChhariDatabase : RoomDatabase() {
    abstract fun savedMatchDao(): SavedMatchDao
    abstract fun matchHistoryDao(): MatchHistoryDao
    abstract fun playerProfileDao(): PlayerProfileDao

    companion object {
        @Volatile
        private var instance: ChhariDatabase? = null

        fun getInstance(context: Context): ChhariDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChhariDatabase::class.java,
                    "chhari_database",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}

package com.ammu_the_ai_assistant

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "activity_logs")
data class ActivityLog(
    @PrimaryKey(autoGenerate = true) var id: Int = 0,
    val type: String,
    val sender: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface LogDao {
    @Insert
    suspend fun insert(log: ActivityLog)

    @Query("SELECT * FROM activity_logs WHERE type = :type ORDER BY timestamp DESC")
    fun getLogsByType(type: String): Flow<List<ActivityLog>>

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Database(entities = [ActivityLog::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun logDao(): LogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ammu_activity_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
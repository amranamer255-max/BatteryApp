package com.example.batterysaver

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "logs")
data class BatteryLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val level: Int,
    val temp: Float,
    val charging: Boolean
)

@Dao
interface LogDao {
    @Insert suspend fun insert(l: BatteryLog)
    @Query("SELECT * FROM logs WHERE time >= :since ORDER BY time") fun since(since: Long): Flow<List<BatteryLog>>
    @Query("DELETE FROM logs WHERE time < :before") suspend fun prune(before: Long)
}

@Database(entities = [BatteryLog::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): LogDao
    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "battery.db")
                .build().also { inst = it }
        }
    }
}

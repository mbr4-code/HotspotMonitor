package com.hotspotmonitor.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** سجل الجهاز الدائم، بمعرّفه MAC، مع الاسم الذي سمّاه المستخدم. */
@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val mac: String,
    val customName: String = "",
    val vendor: String,
    val lastIp: String,
    val lastSeen: Long,
    val firstSeen: Long,
)

/** عيّنة من عدّاد الواجهة الكلي، تُحفظ عند كل تحديث لحساب الاستهلاك اليومي والأسبوعي. */
@Entity(tableName = "usage_samples")
data class UsageSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val rxBytes: Long,
    val txBytes: Long,
)

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val mac: String,
    val type: String, // "CONNECTED" أو "DISCONNECTED"
)

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastSeen DESC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Upsert
    suspend fun upsert(device: DeviceEntity)

    @Query("SELECT * FROM devices WHERE mac = :mac LIMIT 1")
    suspend fun findByMac(mac: String): DeviceEntity?

    @Query("UPDATE devices SET customName = :name WHERE mac = :mac")
    suspend fun rename(mac: String, name: String)

    @Insert
    suspend fun insertEvent(event: EventEntity)

    @Query("SELECT * FROM events ORDER BY timestamp DESC LIMIT 200")
    fun observeEvents(): Flow<List<EventEntity>>

    @Insert
    suspend fun insertSample(sample: UsageSampleEntity)

    @Query("SELECT * FROM usage_samples WHERE timestamp >= :since ORDER BY timestamp ASC")
    suspend fun samplesSince(since: Long): List<UsageSampleEntity>

    /** حذف السجل الأقدم من ٣٠ يوماً، حسب الاتفاق على خصوصية البيانات. */
    @Query("DELETE FROM events WHERE timestamp < :cutoff")
    suspend fun pruneEvents(cutoff: Long)
}

@Database(
    entities = [DeviceEntity::class, UsageSampleEntity::class, EventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
}

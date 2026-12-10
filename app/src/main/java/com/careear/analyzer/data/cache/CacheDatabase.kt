package com.careear.analyzer.data.cache

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

/** One cached value (search page, ad detail or company reviews) stored as JSON. */
@Entity(tableName = "cache")
data class CacheEntry(
    @PrimaryKey @ColumnInfo(name = "cache_key") val key: String,
    val json: String,
    @ColumnInfo(name = "saved_at") val savedAt: Long,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE cache_key = :key")
    suspend fun get(key: String): CacheEntry?

    @Upsert
    suspend fun put(entry: CacheEntry)
}

@Database(entities = [CacheEntry::class], version = 1, exportSchema = false)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cache(): CacheDao
}

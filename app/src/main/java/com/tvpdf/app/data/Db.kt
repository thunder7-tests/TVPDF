package com.tvpdf.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recent")
data class RecentFile(
    @PrimaryKey val uri: String,
    val name: String,
    val lastPage: Int,
    val pageCount: Int,
    val sizeBytes: Long,
    val lastOpened: Long
)

@Dao
interface RecentDao {
    @Query("SELECT * FROM recent ORDER BY lastOpened DESC LIMIT 30")
    fun recents(): Flow<List<RecentFile>>

    @Query("SELECT * FROM recent WHERE uri = :uri")
    suspend fun get(uri: String): RecentFile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: RecentFile)

    @Query("UPDATE recent SET lastPage = :page, lastOpened = :time WHERE uri = :uri")
    suspend fun setPage(uri: String, page: Int, time: Long)

    @Query("DELETE FROM recent")
    suspend fun clear()
}

@Database(entities = [RecentFile::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): RecentDao
}

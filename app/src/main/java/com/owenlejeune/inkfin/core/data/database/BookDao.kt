package com.owenlejeune.inkfin.core.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY lastUpdatedMs DESC")
    fun getAllBooks(): Flow<List<JellyfinItemDto>>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: String): JellyfinItemDto?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<JellyfinItemDto>)

    @Query("UPDATE books SET playbackPositionTicks = :positionTicks, playedPercentage = :playedPercentage WHERE id = :id")
    suspend fun updateReadingProgress(id: String, positionTicks: Long, playedPercentage: Double)

    @Query("DELETE FROM books")
    suspend fun clearAll()
}

package com.dogwalkmap.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WalkDao {
    @Query("SELECT * FROM walks ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<Walk>>

    @Query("SELECT * FROM walks WHERE id = :id")
    fun observe(id: Long): Flow<Walk?>

    @Query("SELECT * FROM walks WHERE id = :id")
    suspend fun get(id: Long): Walk?

    @Query("SELECT * FROM walks WHERE endedAt IS NULL LIMIT 1")
    suspend fun findActive(): Walk?

    @Insert
    suspend fun insert(walk: Walk): Long

    @Update
    suspend fun update(walk: Walk)

    @Delete
    suspend fun delete(walk: Walk)

    @Insert
    suspend fun insertPoint(point: WalkPoint): Long

    @Query("SELECT * FROM walk_points WHERE walkId = :walkId ORDER BY timestamp ASC")
    fun observePoints(walkId: Long): Flow<List<WalkPoint>>

    @Query("SELECT * FROM walk_points WHERE walkId = :walkId ORDER BY timestamp DESC LIMIT 1")
    suspend fun lastPoint(walkId: Long): WalkPoint?
}

@Dao
interface PlaceNoteDao {
    @Query("SELECT * FROM place_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaceNote>>

    @Query("SELECT * FROM place_notes WHERE id = :id")
    suspend fun get(id: Long): PlaceNote?

    @Upsert
    suspend fun upsert(note: PlaceNote): Long

    @Delete
    suspend fun delete(note: PlaceNote)
}

@Dao
interface DogContactDao {
    @Query("SELECT * FROM dog_contacts ORDER BY category, name COLLATE NOCASE")
    fun observeAll(): Flow<List<DogContact>>

    @Query("SELECT * FROM dog_contacts WHERE id = :id")
    suspend fun get(id: Long): DogContact?

    @Upsert
    suspend fun upsert(contact: DogContact): Long

    @Delete
    suspend fun delete(contact: DogContact)
}

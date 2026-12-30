package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicProjectDao {
    @Query("SELECT * FROM music_projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<MusicProjectEntity>>

    @Query("SELECT * FROM music_projects WHERE generationType = :type ORDER BY updatedAt DESC")
    fun getProjectsByType(type: String): Flow<List<MusicProjectEntity>>

    @Query("SELECT * FROM music_projects WHERE id = :id LIMIT 1")
    fun observeProjectById(id: Long): Flow<MusicProjectEntity?>

    @Query("SELECT * FROM music_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Long): MusicProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: MusicProjectEntity): Long

    @Update
    suspend fun updateProject(project: MusicProjectEntity)

    @Query("DELETE FROM music_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    @Query("SELECT COUNT(*) FROM music_projects")
    fun observeProjectCount(): Flow<Int>
}

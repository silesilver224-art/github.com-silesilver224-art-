package com.example.data.local

import android.content.Context
import com.example.util.FileStorageUtil
import kotlinx.coroutines.flow.Flow

class MusicProjectRepository(
    private val dao: MusicProjectDao,
    private val context: Context
) {
    val allProjects: Flow<List<MusicProjectEntity>> = dao.getAllProjects()
    val projectCount: Flow<Int> = dao.observeProjectCount()

    fun observeProject(id: Long): Flow<MusicProjectEntity?> = dao.observeProjectById(id)

    suspend fun getProject(id: Long): MusicProjectEntity? = dao.getProjectById(id)

    suspend fun saveProject(project: MusicProjectEntity): Long {
        val now = System.currentTimeMillis()
        return if (project.id == 0L) {
            dao.insertProject(project.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateProject(project.copy(updatedAt = now))
            project.id
        }
    }

    suspend fun renameProject(id: Long, newTitle: String) {
        val existing = dao.getProjectById(id) ?: return
        dao.updateProject(existing.copy(songTitle = newTitle.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateProjectDetails(
        id: Long,
        title: String,
        artistName: String,
        genre: String,
        subgenre: String,
        mood: String,
        language: String,
        musicPrompt: String,
        artworkPrompt: String,
        tempoBpm: Int
    ) {
        val existing = dao.getProjectById(id) ?: return
        dao.updateProject(
            existing.copy(
                songTitle = title.trim().ifBlank { existing.songTitle },
                artistName = artistName.trim().ifBlank { existing.artistName },
                genre = genre.trim().ifBlank { existing.genre },
                subgenre = subgenre.trim(),
                mood = mood.trim().ifBlank { existing.mood },
                language = language.trim().ifBlank { existing.language },
                musicPrompt = musicPrompt.trim(),
                artworkPrompt = artworkPrompt.trim(),
                tempoBpm = tempoBpm.coerceIn(40, 220),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateLyrics(id: Long, lyrics: String) {
        val existing = dao.getProjectById(id) ?: return
        dao.updateProject(existing.copy(lyrics = lyrics, updatedAt = System.currentTimeMillis()))
    }

    suspend fun attachArtwork(id: Long, artworkPath: String, artworkPrompt: String? = null) {
        val existing = dao.getProjectById(id) ?: return
        existing.artworkPath?.let { oldPath ->
            if (oldPath != artworkPath) FileStorageUtil.deleteIfPrivateFile(context, oldPath)
        }
        dao.updateProject(
            existing.copy(
                artworkPath = artworkPath,
                artworkPrompt = artworkPrompt ?: existing.artworkPrompt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun attachAudio(id: Long, audioPath: String) {
        val existing = dao.getProjectById(id) ?: return
        existing.audioPath?.let { oldPath ->
            if (oldPath != audioPath) FileStorageUtil.deleteIfPrivateFile(context, oldPath)
        }
        dao.updateProject(
            existing.copy(
                audioPath = audioPath,
                isDemoPlaceholder = false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProject(id: Long) {
        val existing = dao.getProjectById(id)
        if (existing != null) {
            FileStorageUtil.deleteIfPrivateFile(context, existing.artworkPath)
            FileStorageUtil.deleteIfPrivateFile(context, existing.audioPath)
        }
        dao.deleteProjectById(id)
    }
}

package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.GenerationType
import java.io.File

@Entity(tableName = "music_projects")
data class MusicProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songTitle: String,
    val artistName: String,
    val genre: String,
    val subgenre: String = "",
    val mood: String,
    val language: String,
    val voiceStyle: String,
    val description: String,
    val lyrics: String,
    val songStructure: String,
    val musicPrompt: String,
    val artworkPrompt: String,
    val artworkPath: String? = null,
    val audioPath: String? = null,
    val instruments: String = "",
    val tempoBpm: Int = 92,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val generationType: String = GenerationType.VOCAL.name,
    val isDemoPlaceholder: Boolean = false
) {
    val parsedGenerationType: GenerationType
        get() = runCatching { GenerationType.valueOf(generationType) }
            .getOrDefault(GenerationType.VOCAL)

    val hasAudioFile: Boolean
        get() {
            val path = audioPath
            if (path.isNullOrBlank()) return false
            val file = File(path)
            return file.exists() && file.isFile && file.length() > 0L
        }

    val hasArtworkFile: Boolean
        get() {
            val path = artworkPath
            if (path.isNullOrBlank()) return false
            val file = File(path)
            return file.exists() && file.isFile && file.length() > 0L
        }

    val genreDisplay: String
        get() = if (subgenre.isNotBlank()) "$genre / $subgenre" else genre
}

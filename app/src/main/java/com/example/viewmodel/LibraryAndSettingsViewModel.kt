package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.MusicProjectEntity
import com.example.data.local.MusicProjectRepository
import com.example.data.model.GenerationType
import com.example.data.model.ThemeMode
import com.example.data.model.VoicePreference
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioSettings
import com.example.util.FileStorageUtil
import com.example.util.StorageSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    VOCAL("Vocal"),
    INSTRUMENTAL("Instrumental"),
    LYRICS("Lyrics"),
    ARTWORK("Artwork"),
    PLAYABLE("With Audio")
}

class LibraryViewModel(
    private val appContext: Context,
    private val projectRepository: MusicProjectRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filter = MutableStateFlow(LibraryFilter.ALL)
    val filter: StateFlow<LibraryFilter> = _filter.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val projects: StateFlow<List<MusicProjectEntity>> = combine(
        projectRepository.allProjects,
        _searchQuery,
        _filter
    ) { all, query, activeFilter ->
        all.filter { project ->
            val matchesFilter = when (activeFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.VOCAL -> project.parsedGenerationType == GenerationType.VOCAL
                LibraryFilter.INSTRUMENTAL -> project.parsedGenerationType == GenerationType.INSTRUMENTAL
                LibraryFilter.LYRICS -> project.parsedGenerationType == GenerationType.LYRICS_ONLY
                LibraryFilter.ARTWORK -> project.parsedGenerationType == GenerationType.ARTWORK_ONLY
                LibraryFilter.PLAYABLE -> project.hasAudioFile
            }
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                project.songTitle.lowercase().contains(q) ||
                project.genre.lowercase().contains(q) ||
                project.subgenre.lowercase().contains(q) ||
                project.mood.lowercase().contains(q) ||
                project.language.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allProjectsRaw: StateFlow<List<MusicProjectEntity>> = projectRepository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun observeProject(id: Long) = projectRepository.observeProject(id)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: LibraryFilter) {
        _filter.value = filter
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun notifyMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun renameProject(id: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            projectRepository.renameProject(id, newTitle)
            _feedbackMessage.value = "Project renamed to \"${newTitle.trim()}\"."
        }
    }

    fun updateProjectDetails(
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
        viewModelScope.launch {
            projectRepository.updateProjectDetails(
                id = id,
                title = title,
                artistName = artistName,
                genre = genre,
                subgenre = subgenre,
                mood = mood,
                language = language,
                musicPrompt = musicPrompt,
                artworkPrompt = artworkPrompt,
                tempoBpm = tempoBpm
            )
            _feedbackMessage.value = "Project details updated offline."
        }
    }

    fun updateProjectLyrics(id: Long, lyrics: String) {
        viewModelScope.launch {
            projectRepository.updateLyrics(id, lyrics)
            _feedbackMessage.value = "Lyrics saved offline."
        }
    }

    fun importAudioForProject(id: Long, uri: Uri) {
        viewModelScope.launch {
            FileStorageUtil.importAudioFromUri(appContext, uri)
                .onSuccess { (path, fileName) ->
                    projectRepository.attachAudio(id, path)
                    _feedbackMessage.value = "Imported \"$fileName\" for local playback."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to import audio file."
                }
        }
    }

    fun exportFile(sourcePath: String?, destinationUri: Uri, label: String) {
        if (sourcePath.isNullOrBlank()) {
            _feedbackMessage.value = "No $label file is attached to this project."
            return
        }
        viewModelScope.launch {
            FileStorageUtil.exportFileToUri(appContext, sourcePath, destinationUri)
                .onSuccess { _feedbackMessage.value = "$label exported successfully." }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not export $label."
                }
        }
    }

    fun exportPackageText(content: String, destinationUri: Uri) {
        viewModelScope.launch {
            FileStorageUtil.exportTextToUri(appContext, content, destinationUri)
                .onSuccess { _feedbackMessage.value = "Music package exported (.txt)." }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not export package."
                }
        }
    }

    fun deleteProject(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            projectRepository.deleteProject(id)
            _feedbackMessage.value = "Project and local files removed."
            onDeleted()
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            projectRepository: MusicProjectRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { LibraryViewModel(context.applicationContext, projectRepository) }
        }
    }
}

class SettingsViewModel(
    private val appContext: Context,
    private val preferences: StudioPreferences
) : ViewModel() {

    val settings: StateFlow<StudioSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioSettings()
    )

    private val _storageSummary = MutableStateFlow(StorageSummary(0L, 0L, 0L))
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    init {
        refreshStorage()
        viewModelScope.launch {
            preferences.purgeLegacyCloudCredentials()
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            _storageSummary.value = FileStorageUtil.getStorageSummary(appContext)
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
            _feedback.value = "Theme switched to ${mode.label}."
        }
    }

    fun setDefaultLanguage(language: String) {
        viewModelScope.launch {
            preferences.setDefaultLanguage(language)
            _feedback.value = "Default language saved: $language."
        }
    }

    fun setDefaultVoice(voice: VoicePreference) {
        viewModelScope.launch {
            preferences.setDefaultVoice(voice)
            _feedback.value = "Default voice saved: ${voice.label}."
        }
    }

    fun setDefaultDurationSeconds(seconds: Int) {
        viewModelScope.launch {
            preferences.setDefaultDurationSeconds(seconds)
            _feedback.value = "Default target duration saved: ${seconds}s."
        }
    }

    fun setArtistName(name: String) {
        viewModelScope.launch {
            preferences.setArtistName(name)
            _feedback.value = "Artist name saved."
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            preferences: StudioPreferences
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(context.applicationContext, preferences)
            }
        }
    }
}

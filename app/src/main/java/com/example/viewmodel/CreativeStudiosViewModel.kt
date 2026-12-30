package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiMusicService
import com.example.data.local.MusicProjectEntity
import com.example.data.local.MusicProjectRepository
import com.example.data.model.GenerationType
import com.example.data.model.LyricsAction
import com.example.data.model.SongBlueprint
import com.example.data.preferences.StudioPreferences
import com.example.util.FileStorageUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "CreativeStudiosVM"

data class LyricsStudioUiState(
    val linkedProjectId: Long? = null,
    val title: String = "",
    val topic: String = "",
    val genre: String = "Reggae",
    val mood: String = "Emotional",
    val language: String = "English",
    val lyrics: String = "",
    val streamingPreview: String? = null,
    val lastAction: LyricsAction? = null,
    val asyncState: StudioAsyncState = StudioAsyncState.Idle
)

data class ArtworkStudioUiState(
    val linkedProjectId: Long? = null,
    val title: String = "",
    val artistName: String = "My Studio",
    val genre: String = "Afrobeats",
    val mood: String = "Atmospheric",
    val lyricsSnippet: String = "",
    val prompt: String = "",
    val showTitleOverlay: Boolean = true,
    val showArtistOverlay: Boolean = true,
    val generatedBitmap: Bitmap? = null,
    val savedArtworkPath: String? = null,
    val asyncState: StudioAsyncState = StudioAsyncState.Idle
)

class CreativeStudiosViewModel(
    private val appContext: Context,
    private val geminiService: GeminiMusicService,
    private val projectRepository: MusicProjectRepository,
    private val preferences: StudioPreferences
) : ViewModel() {

    val projects: StateFlow<List<MusicProjectEntity>> = projectRepository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _lyricsState = MutableStateFlow(LyricsStudioUiState())
    val lyricsState: StateFlow<LyricsStudioUiState> = _lyricsState.asStateFlow()

    private val _artworkState = MutableStateFlow(ArtworkStudioUiState())
    val artworkState: StateFlow<ArtworkStudioUiState> = _artworkState.asStateFlow()

    init {
        viewModelScope.launch {
            val s = preferences.settings.first()
            _lyricsState.update { it.copy(language = s.defaultLanguage) }
            _artworkState.update { it.copy(artistName = s.artistName) }
        }
    }

    // --- Lyrics Studio ---
    fun updateLyricsTitle(v: String) = _lyricsState.update { it.copy(title = v) }
    fun updateLyricsTopic(v: String) = _lyricsState.update { it.copy(topic = v) }
    fun updateLyricsGenre(v: String) = _lyricsState.update { it.copy(genre = v) }
    fun updateLyricsMood(v: String) = _lyricsState.update { it.copy(mood = v) }
    fun updateLyricsLanguage(v: String) = _lyricsState.update { it.copy(language = v) }
    fun updateLyricsText(v: String) = _lyricsState.update { it.copy(lyrics = v) }
    fun clearLyricsStatus() = _lyricsState.update { it.copy(asyncState = StudioAsyncState.Idle) }

    fun notifyLyricsCopied() {
        _lyricsState.update { it.copy(asyncState = StudioAsyncState.Success("Lyrics copied to clipboard.")) }
    }

    fun insertSectionHeader(header: String) {
        _lyricsState.update { state ->
            val prefix = if (state.lyrics.isBlank()) "" else "${state.lyrics.trimEnd()}\n\n"
            state.copy(lyrics = "$prefix$header\n")
        }
    }

    fun loadBlueprintIntoLyrics(blueprint: SongBlueprint, topic: String) {
        _lyricsState.update {
            it.copy(
                linkedProjectId = null,
                title = blueprint.songTitle,
                topic = topic,
                genre = blueprint.genre,
                mood = blueprint.mood,
                language = blueprint.suggestedLanguages.firstOrNull() ?: it.language,
                lyrics = blueprint.lyrics,
                asyncState = StudioAsyncState.Success("Loaded blueprint lyrics into Lyrics Studio.")
            )
        }
    }

    fun loadProjectIntoLyrics(project: MusicProjectEntity) {
        _lyricsState.update {
            it.copy(
                linkedProjectId = project.id,
                title = project.songTitle,
                topic = project.description,
                genre = project.genre,
                mood = project.mood,
                language = project.language.ifBlank { it.language },
                lyrics = project.lyrics,
                asyncState = StudioAsyncState.Idle
            )
        }
    }

    fun retryLastLyricsAction() {
        val action = _lyricsState.value.lastAction ?: LyricsAction.GENERATE
        runLyricsAction(action)
    }

    fun runLyricsAction(action: LyricsAction) {
        val state = _lyricsState.value
        if (action == LyricsAction.GENERATE && state.topic.isBlank() && state.title.isBlank()) {
            _lyricsState.update { it.copy(asyncState = StudioAsyncState.Error("Enter a song idea or title first.")) }
            return
        }
        if (action != LyricsAction.GENERATE && state.lyrics.isBlank()) {
            _lyricsState.update { it.copy(asyncState = StudioAsyncState.Error("Write or generate lyrics first before using ${action.label}.")) }
            return
        }
        if (!FileStorageUtil.hasNetworkConnection(appContext)) {
            _lyricsState.update { it.copy(lastAction = action, asyncState = StudioAsyncState.Error("No internet connection.")) }
            return
        }
        viewModelScope.launch {
            _lyricsState.update { it.copy(lastAction = action, asyncState = StudioAsyncState.Loading, streamingPreview = "") }
            try {
                val result = geminiService.streamLyricsEdit(
                    action = action,
                    currentLyrics = state.lyrics,
                    topic = state.topic.ifBlank { state.title },
                    genre = state.genre,
                    mood = state.mood,
                    language = state.language,
                    onPartial = { partial ->
                        _lyricsState.update { it.copy(streamingPreview = partial) }
                    }
                )
                _lyricsState.update {
                    it.copy(
                        lyrics = result,
                        streamingPreview = null,
                        asyncState = StudioAsyncState.Success("${action.label} complete.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lyrics action ${action.name} failed", e)
                _lyricsState.update {
                    it.copy(
                        streamingPreview = null,
                        asyncState = StudioAsyncState.Error(geminiService.readableError(e))
                    )
                }
            }
        }
    }

    fun saveLyricsToLibrary() {
        val state = _lyricsState.value
        if (state.lyrics.isBlank()) {
            _lyricsState.update { it.copy(asyncState = StudioAsyncState.Error("There are no lyrics to save yet.")) }
            return
        }
        viewModelScope.launch {
            val existingId = state.linkedProjectId
            if (existingId != null && projectRepository.getProject(existingId) != null) {
                projectRepository.updateLyrics(existingId, state.lyrics)
                _lyricsState.update {
                    it.copy(asyncState = StudioAsyncState.Success("Updated lyrics in \"${state.title}\"."))
                }
            } else {
                val s = preferences.settings.first()
                val title = state.title.ifBlank { "Untitled Lyrics Draft" }
                val newId = projectRepository.saveProject(
                    MusicProjectEntity(
                        songTitle = title,
                        artistName = s.artistName,
                        genre = state.genre,
                        mood = state.mood,
                        language = state.language,
                        voiceStyle = s.defaultVoice.label,
                        description = state.topic,
                        lyrics = state.lyrics,
                        songStructure = "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro",
                        musicPrompt = "",
                        artworkPrompt = "",
                        generationType = GenerationType.LYRICS_ONLY.name,
                        isDemoPlaceholder = false
                    )
                )
                _lyricsState.update {
                    it.copy(
                        linkedProjectId = newId,
                        asyncState = StudioAsyncState.Success("Saved lyrics draft \"$title\" to Library.")
                    )
                }
            }
        }
    }

    // --- Artwork Studio ---
    fun updateArtworkTitle(v: String) = _artworkState.update { it.copy(title = v) }
    fun updateArtworkArtist(v: String) = _artworkState.update { it.copy(artistName = v) }
    fun updateArtworkPrompt(v: String) = _artworkState.update { it.copy(prompt = v) }
    fun toggleTitleOverlay(v: Boolean) = _artworkState.update { it.copy(showTitleOverlay = v) }
    fun toggleArtistOverlay(v: Boolean) = _artworkState.update { it.copy(showArtistOverlay = v) }
    fun clearArtworkStatus() = _artworkState.update { it.copy(asyncState = StudioAsyncState.Idle) }

    fun loadProjectIntoArtwork(project: MusicProjectEntity) {
        _artworkState.update {
            it.copy(
                linkedProjectId = project.id,
                title = project.songTitle,
                artistName = project.artistName,
                genre = project.genre,
                mood = project.mood,
                lyricsSnippet = project.lyrics.take(500),
                prompt = project.artworkPrompt,
                generatedBitmap = null,
                savedArtworkPath = project.artworkPath,
                asyncState = StudioAsyncState.Idle
            )
        }
    }

    fun importArtworkFromPhone(uri: Uri) {
        viewModelScope.launch {
            _artworkState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            FileStorageUtil.importArtworkFromUri(appContext, uri)
                .onSuccess { savedPath ->
                    val linkedId = _artworkState.value.linkedProjectId
                    if (linkedId != null && projectRepository.getProject(linkedId) != null) {
                        projectRepository.attachArtwork(linkedId, savedPath, _artworkState.value.prompt)
                    }
                    _artworkState.update {
                        it.copy(
                            generatedBitmap = null,
                            savedArtworkPath = savedPath,
                            asyncState = StudioAsyncState.Success(
                                if (linkedId != null) "Imported cover art and attached it to \"${it.title}\"."
                                else "Imported cover art from your phone! Save to Library or export anytime."
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _artworkState.update {
                        it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to import image."))
                    }
                }
        }
    }

    fun generateArtworkPromptFromContext() {
        val state = _artworkState.value
        if (!FileStorageUtil.hasNetworkConnection(appContext)) {
            _artworkState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) }
            return
        }
        viewModelScope.launch {
            _artworkState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val prompt = geminiService.generateArtworkPrompt(
                    title = state.title,
                    genre = state.genre,
                    mood = state.mood,
                    lyricsSnippet = state.lyricsSnippet
                )
                _artworkState.update {
                    it.copy(
                        prompt = prompt,
                        asyncState = StudioAsyncState.Success("Artwork prompt generated. Edit it, import cover art, or save the prompt.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Artwork prompt generation failed", e)
                _artworkState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun saveArtworkToLibrary() {
        val state = _artworkState.value
        val path = state.savedArtworkPath
        if (path.isNullOrBlank()) {
            _artworkState.update { it.copy(asyncState = StudioAsyncState.Error("Import artwork from your phone first before saving to Library.")) }
            return
        }
        viewModelScope.launch {
            val linkedId = state.linkedProjectId
            if (linkedId != null && projectRepository.getProject(linkedId) != null) {
                projectRepository.attachArtwork(linkedId, path, state.prompt)
                _artworkState.update {
                    it.copy(asyncState = StudioAsyncState.Success("Cover art updated on \"${state.title}\"."))
                }
            } else {
                val newId = projectRepository.saveProject(
                    MusicProjectEntity(
                        songTitle = state.title.ifBlank { "Artwork Concept" },
                        artistName = state.artistName.ifBlank { "My Studio" },
                        genre = state.genre,
                        mood = state.mood,
                        language = "Visual",
                        voiceStyle = "Artwork",
                        description = state.prompt,
                        lyrics = state.lyricsSnippet,
                        songStructure = "",
                        musicPrompt = "",
                        artworkPrompt = state.prompt,
                        artworkPath = path,
                        generationType = GenerationType.ARTWORK_ONLY.name,
                        isDemoPlaceholder = false
                    )
                )
                _artworkState.update {
                    it.copy(
                        linkedProjectId = newId,
                        asyncState = StudioAsyncState.Success("Artwork saved to Library.")
                    )
                }
            }
        }
    }

    fun exportArtworkToUri(destinationUri: Uri) {
        val state = _artworkState.value
        viewModelScope.launch {
            val result = when {
                state.generatedBitmap != null -> FileStorageUtil.exportBitmapToUri(appContext, state.generatedBitmap, destinationUri)
                !state.savedArtworkPath.isNullOrBlank() -> FileStorageUtil.exportFileToUri(appContext, state.savedArtworkPath, destinationUri)
                else -> Result.failure(IllegalStateException("No artwork available to export yet."))
            }
            result.onSuccess {
                _artworkState.update { it.copy(asyncState = StudioAsyncState.Success("Artwork exported to device.")) }
            }.onFailure { err ->
                _artworkState.update {
                    it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to export artwork."))
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            geminiService: GeminiMusicService,
            projectRepository: MusicProjectRepository,
            preferences: StudioPreferences
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CreativeStudiosViewModel(
                    context.applicationContext,
                    geminiService,
                    projectRepository,
                    preferences
                )
            }
        }
    }
}

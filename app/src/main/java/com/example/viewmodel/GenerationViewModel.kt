package com.example.viewmodel

import android.content.Context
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
import com.example.data.model.LyricsMode
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.SongBlueprint
import com.example.data.model.TitleSuggestion
import com.example.data.model.VoicePreference
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioSettings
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

private const val TAG = "GenerationViewModel"

sealed interface StudioAsyncState {
    data object Idle : StudioAsyncState
    data object Loading : StudioAsyncState
    data class Success(val message: String) : StudioAsyncState
    data class Error(val message: String) : StudioAsyncState
}

enum class VocalWizardStep(val label: String, val subtitle: String) {
    IDEA_TITLE("Idea & Title", "Start with a concept or let AI suggest 5 original titles"),
    STYLE_TEMPO("Style & Tempo", "Choose genre, subgenre, mood, BPM & target duration"),
    VOICE_LANGUAGE("Voice & Language", "Pick male, female, duet & language preferences"),
    LYRICS("Lyrics", "Write your own or generate and refine original lyrics"),
    MUSIC_PROMPT("Music Prompt", "Shape the production prompt describing your sound"),
    ARTWORK_PROMPT("Artwork Prompt", "Craft a 1:1 album cover concept with no text"),
    REVIEW("Review & Export", "Copy, export, or save your complete vocal song package")
}

enum class InstrumentalWizardStep(val label: String, val subtitle: String) {
    IDEA_TITLE("Idea & Title", "Describe your instrumental mood or brainstorm titles"),
    STYLE_TEMPO("Style & Tempo", "Pick genre, subgenre, mood, BPM & target duration"),
    INSTRUMENTS("Instruments", "Select lead and backing instruments (no vocals)"),
    PROMPTS("Prompts", "Refine your vocal-free music & album artwork prompts"),
    REVIEW("Review & Export", "Copy, export, or save your instrumental package")
}

data class DirectorUiState(
    val idea: String = "",
    val preferredLanguage: String = "English",
    val preferredVoice: VoicePreference = VoicePreference.ANY,
    val preferredGenre: String = "",
    val preferredMood: String = "",
    val allowMixedLanguage: Boolean = true,
    val blueprint: SongBlueprint? = null,
    val asyncState: StudioAsyncState = StudioAsyncState.Idle,
    val lastSavedProjectId: Long? = null
)

data class CreateSongUiState(
    val currentStep: VocalWizardStep = VocalWizardStep.IDEA_TITLE,
    val title: String = "",
    val idea: String = "",
    val titleSuggestions: List<TitleSuggestion> = emptyList(),
    val genre: String = "Afrobeats",
    val subgenre: String = "",
    val mood: String = "Emotional",
    val voice: VoicePreference = VoicePreference.MALE,
    val language: String = "English",
    val allowMixedLanguage: Boolean = true,
    val lyricsMode: LyricsMode = LyricsMode.AI_GENERATED,
    val lyrics: String = "",
    val streamingLyricsPreview: String? = null,
    val songStructure: String = "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro",
    val musicPrompt: String = "",
    val artworkPrompt: String = "",
    val tempoBpm: Int = 96,
    val durationSeconds: Int = 180,
    val asyncState: StudioAsyncState = StudioAsyncState.Idle,
    val lastSavedProjectId: Long? = null
) {
    fun buildPackage(): String = MusicPackageFormatter.buildVocalPackage(
        title = title,
        idea = idea,
        genre = genre,
        subgenre = subgenre,
        mood = mood,
        voiceStyle = voice.label,
        language = language,
        allowMixedLanguage = allowMixedLanguage,
        tempoBpm = tempoBpm,
        durationSeconds = durationSeconds,
        songStructure = songStructure,
        lyrics = lyrics,
        musicPrompt = musicPrompt,
        artworkPrompt = artworkPrompt
    )
}

data class InstrumentalUiState(
    val currentStep: InstrumentalWizardStep = InstrumentalWizardStep.IDEA_TITLE,
    val title: String = "",
    val description: String = "",
    val titleSuggestions: List<TitleSuggestion> = emptyList(),
    val genre: String = "Lo-Fi",
    val subgenre: String = "",
    val mood: String = "Peaceful",
    val selectedInstruments: Set<String> = setOf("Grand Piano", "Synth Pads", "Soft Drums"),
    val arrangementNotes: String = "Intro • Main Groove • Breakdown • Build • Outro (Instrumental)",
    val tempoBpm: Int = 84,
    val durationSeconds: Int = 180,
    val musicPrompt: String = "",
    val artworkPrompt: String = "",
    val asyncState: StudioAsyncState = StudioAsyncState.Idle,
    val lastSavedProjectId: Long? = null
) {
    fun buildPackage(): String = MusicPackageFormatter.buildInstrumentalPackage(
        title = title,
        description = description,
        genre = genre,
        subgenre = subgenre,
        mood = mood,
        instruments = selectedInstruments.toList(),
        tempoBpm = tempoBpm,
        durationSeconds = durationSeconds,
        arrangementNotes = arrangementNotes,
        musicPrompt = musicPrompt,
        artworkPrompt = artworkPrompt
    )
}

class GenerationViewModel(
    private val appContext: Context,
    private val geminiService: GeminiMusicService,
    private val projectRepository: MusicProjectRepository,
    private val preferences: StudioPreferences
) : ViewModel() {

    val settings: StateFlow<StudioSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioSettings()
    )

    private val _directorState = MutableStateFlow(DirectorUiState())
    val directorState: StateFlow<DirectorUiState> = _directorState.asStateFlow()

    private val _songState = MutableStateFlow(CreateSongUiState())
    val songState: StateFlow<CreateSongUiState> = _songState.asStateFlow()

    private val _instrumentalState = MutableStateFlow(InstrumentalUiState())
    val instrumentalState: StateFlow<InstrumentalUiState> = _instrumentalState.asStateFlow()

    init {
        viewModelScope.launch {
            val s = preferences.settings.first()
            _directorState.update {
                it.copy(preferredLanguage = s.defaultLanguage, preferredVoice = s.defaultVoice)
            }
            _songState.update {
                it.copy(
                    language = s.defaultLanguage,
                    voice = s.defaultVoice,
                    durationSeconds = s.defaultDurationSeconds
                )
            }
            _instrumentalState.update {
                it.copy(durationSeconds = s.defaultDurationSeconds)
            }
        }
    }

    // --- AI Music Director ---
    fun updateDirectorIdea(value: String) = _directorState.update { it.copy(idea = value) }
    fun updateDirectorLanguage(value: String) = _directorState.update { it.copy(preferredLanguage = value) }
    fun updateDirectorVoice(value: VoicePreference) = _directorState.update { it.copy(preferredVoice = value) }
    fun updateDirectorGenre(value: String) = _directorState.update { it.copy(preferredGenre = value) }
    fun updateDirectorMood(value: String) = _directorState.update { it.copy(preferredMood = value) }
    fun toggleMixedLanguage(value: Boolean) = _directorState.update { it.copy(allowMixedLanguage = value) }
    fun clearDirectorStatus() = _directorState.update { it.copy(asyncState = StudioAsyncState.Idle) }
    fun notifyDirectorCopied() = _directorState.update {
        it.copy(asyncState = StudioAsyncState.Success("Complete blueprint package copied to clipboard."))
    }

    fun updateBlueprint(transform: (SongBlueprint) -> SongBlueprint) {
        _directorState.update { state ->
            state.copy(blueprint = state.blueprint?.let(transform))
        }
    }

    fun runMusicDirector() {
        val current = _directorState.value
        if (current.idea.isBlank()) {
            _directorState.update {
                it.copy(asyncState = StudioAsyncState.Error("Describe your song idea first so Gemini can direct it."))
            }
            return
        }
        if (!FileStorageUtil.hasNetworkConnection(appContext)) {
            _directorState.update {
                it.copy(asyncState = StudioAsyncState.Error("No internet connection. Connect to run AI Music Director."))
            }
            return
        }
        viewModelScope.launch {
            _directorState.update { it.copy(asyncState = StudioAsyncState.Loading, lastSavedProjectId = null) }
            try {
                val bp = geminiService.generateSongBlueprint(
                    idea = current.idea,
                    preferredLanguage = current.preferredLanguage,
                    preferredVoice = current.preferredVoice.label,
                    preferredGenre = current.preferredGenre.takeIf { it.isNotBlank() },
                    preferredMood = current.preferredMood.takeIf { it.isNotBlank() },
                    allowMixedLanguage = current.allowMixedLanguage
                )
                _directorState.update {
                    it.copy(
                        blueprint = bp,
                        asyncState = StudioAsyncState.Success("Blueprint ready! Edit, regenerate, copy, or open in the guided workflow.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Music Director failed", e)
                _directorState.update {
                    it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e)))
                }
            }
        }
    }

    fun regenerateDirectorLyrics() {
        val state = _directorState.value
        val bp = state.blueprint ?: return
        if (!ensureOnline { _directorState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _directorState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val newLyrics = geminiService.streamLyricsEdit(
                    action = LyricsAction.GENERATE,
                    currentLyrics = "",
                    topic = state.idea.ifBlank { bp.songTitle },
                    genre = bp.genreDisplay(),
                    mood = bp.mood,
                    language = bp.suggestedLanguages.firstOrNull() ?: state.preferredLanguage,
                    onPartial = {}
                )
                _directorState.update {
                    it.copy(
                        blueprint = it.blueprint?.copy(lyrics = newLyrics),
                        asyncState = StudioAsyncState.Success("Regenerated original lyrics.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _directorState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun regenerateDirectorMusicPrompt() {
        val state = _directorState.value
        val bp = state.blueprint ?: return
        if (!ensureOnline { _directorState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _directorState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val prompt = geminiService.generateMusicPrompt(
                    title = bp.songTitle,
                    description = state.idea,
                    genre = bp.genreDisplay(),
                    mood = bp.mood,
                    language = bp.suggestedLanguages.firstOrNull() ?: state.preferredLanguage,
                    voiceOrInstrumental = bp.recommendedVoice,
                    instruments = bp.suggestedInstruments,
                    tempoBpm = bp.tempoBpm,
                    isInstrumental = false
                )
                _directorState.update {
                    it.copy(
                        blueprint = it.blueprint?.copy(musicPrompt = prompt),
                        asyncState = StudioAsyncState.Success("Regenerated music prompt.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _directorState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun regenerateDirectorArtworkPrompt() {
        val state = _directorState.value
        val bp = state.blueprint ?: return
        if (!ensureOnline { _directorState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _directorState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val prompt = geminiService.generateArtworkPrompt(
                    title = bp.songTitle,
                    genre = bp.genreDisplay(),
                    mood = bp.mood,
                    lyricsSnippet = bp.lyrics.take(600)
                )
                _directorState.update {
                    it.copy(
                        blueprint = it.blueprint?.copy(artworkPrompt = prompt),
                        asyncState = StudioAsyncState.Success("Regenerated album artwork prompt.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _directorState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun exportDirectorPackage(destinationUri: Uri) {
        val state = _directorState.value
        val bp = state.blueprint ?: return
        viewModelScope.launch {
            val content = MusicPackageFormatter.buildFromBlueprint(bp, state.idea)
            FileStorageUtil.exportTextToUri(appContext, content, destinationUri)
                .onSuccess {
                    _directorState.update { it.copy(asyncState = StudioAsyncState.Success("Package exported to device.")) }
                }
                .onFailure { err ->
                    _directorState.update {
                        it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to export package."))
                    }
                }
        }
    }

    fun saveDirectorBlueprintToLibrary(onSaved: (Long) -> Unit = {}) {
        val state = _directorState.value
        val bp = state.blueprint ?: return
        viewModelScope.launch {
            val s = preferences.settings.first()
            val id = projectRepository.saveProject(
                MusicProjectEntity(
                    songTitle = bp.songTitle.ifBlank { "Untitled Song" },
                    artistName = s.artistName,
                    genre = bp.genre,
                    subgenre = bp.subgenre,
                    mood = bp.mood,
                    language = bp.suggestedLanguages.firstOrNull() ?: state.preferredLanguage,
                    voiceStyle = bp.recommendedVoice,
                    description = state.idea,
                    lyrics = bp.lyrics,
                    songStructure = bp.songStructure,
                    musicPrompt = bp.musicPrompt,
                    artworkPrompt = bp.artworkPrompt,
                    instruments = bp.suggestedInstruments.joinToString(", "),
                    tempoBpm = bp.tempoBpm,
                    generationType = GenerationType.VOCAL.name,
                    isDemoPlaceholder = false
                )
            )
            _directorState.update {
                it.copy(
                    lastSavedProjectId = id,
                    asyncState = StudioAsyncState.Success("Saved \"${bp.songTitle}\" to Library.")
                )
            }
            onSaved(id)
        }
    }

    fun sendBlueprintToCreateSong() {
        val bp = _directorState.value.blueprint ?: return
        val voice = VoicePreference.entries.firstOrNull {
            bp.recommendedVoice.contains(it.name, ignoreCase = true)
        } ?: VoicePreference.ANY
        _songState.update {
            it.copy(
                currentStep = VocalWizardStep.REVIEW,
                title = bp.songTitle,
                idea = _directorState.value.idea,
                genre = bp.genre,
                subgenre = bp.subgenre,
                mood = bp.mood,
                voice = voice,
                language = bp.suggestedLanguages.firstOrNull() ?: it.language,
                songStructure = bp.songStructure,
                lyrics = bp.lyrics,
                lyricsMode = LyricsMode.USER_PROVIDED,
                musicPrompt = bp.musicPrompt,
                artworkPrompt = bp.artworkPrompt,
                tempoBpm = bp.tempoBpm,
                asyncState = StudioAsyncState.Success("Loaded blueprint into the guided vocal workflow.")
            )
        }
    }

    // --- Vocal Song Guided Workflow ---
    fun setVocalStep(step: VocalWizardStep) = _songState.update { it.copy(currentStep = step) }
    fun nextVocalStep() = _songState.update {
        val next = VocalWizardStep.entries.getOrNull(it.currentStep.ordinal + 1) ?: it.currentStep
        it.copy(currentStep = next)
    }
    fun previousVocalStep() = _songState.update {
        val prev = VocalWizardStep.entries.getOrNull(it.currentStep.ordinal - 1) ?: it.currentStep
        it.copy(currentStep = prev)
    }
    fun updateSongTitle(v: String) = _songState.update { it.copy(title = v) }
    fun updateSongIdea(v: String) = _songState.update { it.copy(idea = v) }
    fun applyVocalSuggestion(suggestion: TitleSuggestion) = _songState.update {
        it.copy(
            title = suggestion.title,
            idea = suggestion.hookIdea.ifBlank { it.idea },
            asyncState = StudioAsyncState.Success("Applied \"${suggestion.title}\".")
        )
    }
    fun updateSongGenre(v: String) = _songState.update { it.copy(genre = v) }
    fun updateSongSubgenre(v: String) = _songState.update { it.copy(subgenre = v) }
    fun updateSongMood(v: String) = _songState.update { it.copy(mood = v) }
    fun updateSongVoice(v: VoicePreference) = _songState.update { it.copy(voice = v) }
    fun updateSongLanguage(v: String) = _songState.update { it.copy(language = v) }
    fun toggleSongMixedLanguage(v: Boolean) = _songState.update { it.copy(allowMixedLanguage = v) }
    fun updateSongLyricsMode(v: LyricsMode) = _songState.update { it.copy(lyricsMode = v) }
    fun updateSongLyrics(v: String) = _songState.update { it.copy(lyrics = v) }
    fun updateSongStructure(v: String) = _songState.update { it.copy(songStructure = v) }
    fun updateSongPrompt(v: String) = _songState.update { it.copy(musicPrompt = v) }
    fun updateSongArtworkPrompt(v: String) = _songState.update { it.copy(artworkPrompt = v) }
    fun updateSongTempo(v: Int) = _songState.update { it.copy(tempoBpm = v) }
    fun updateSongDuration(v: Int) = _songState.update { it.copy(durationSeconds = v) }
    fun dismissSongNotice() = _songState.update { it.copy(asyncState = StudioAsyncState.Idle) }
    fun notifyVocalCopied(label: String = "Complete vocal song package") = _songState.update {
        it.copy(asyncState = StudioAsyncState.Success("$label copied to clipboard."))
    }

    fun insertVocalSectionHeader(header: String) {
        _songState.update { state ->
            val prefix = if (state.lyrics.isBlank()) "" else "${state.lyrics.trimEnd()}\n\n"
            state.copy(lyrics = "$prefix$header\n")
        }
    }

    fun suggestVocalTitlesWithGemini() {
        val state = _songState.value
        if (!ensureOnline { _songState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _songState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val list = geminiService.generateSongIdeasAndTitles(
                    seedIdea = state.idea,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    language = state.language,
                    isInstrumental = false
                )
                _songState.update {
                    it.copy(
                        titleSuggestions = list,
                        asyncState = StudioAsyncState.Success("Generated ${list.size} original title ideas. Tap any card to use it.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _songState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun runVocalLyricsAction(action: LyricsAction) {
        val state = _songState.value
        if (action == LyricsAction.GENERATE && state.idea.isBlank() && state.title.isBlank()) {
            _songState.update { it.copy(asyncState = StudioAsyncState.Error("Add a song idea or title in Step 1 first.")) }
            return
        }
        if (action != LyricsAction.GENERATE && state.lyrics.isBlank()) {
            _songState.update { it.copy(asyncState = StudioAsyncState.Error("Generate or type lyrics first before using ${action.label}.")) }
            return
        }
        if (!ensureOnline { _songState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _songState.update { it.copy(asyncState = StudioAsyncState.Loading, streamingLyricsPreview = "") }
            try {
                val text = geminiService.streamLyricsEdit(
                    action = action,
                    currentLyrics = state.lyrics,
                    topic = state.idea.ifBlank { state.title },
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    language = if (state.allowMixedLanguage && !state.language.contains("Mixed", true)) {
                        "${state.language} (natural mixed-language phrases allowed)"
                    } else state.language,
                    onPartial = { partial ->
                        _songState.update { it.copy(streamingLyricsPreview = partial) }
                    }
                )
                _songState.update {
                    it.copy(
                        lyrics = text,
                        streamingLyricsPreview = null,
                        asyncState = StudioAsyncState.Success("${action.label} complete.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _songState.update {
                    it.copy(
                        streamingLyricsPreview = null,
                        asyncState = StudioAsyncState.Error(geminiService.readableError(e))
                    )
                }
            }
        }
    }

    fun draftSongPromptWithGemini() {
        val state = _songState.value
        if (!ensureOnline { _songState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _songState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val promptText = geminiService.generateMusicPrompt(
                    title = state.title,
                    description = state.idea,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    language = state.language,
                    voiceOrInstrumental = state.voice.label,
                    instruments = emptyList(),
                    tempoBpm = state.tempoBpm,
                    isInstrumental = false
                )
                _songState.update {
                    it.copy(
                        musicPrompt = promptText,
                        asyncState = StudioAsyncState.Success("AI music prompt ready.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _songState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun draftSongArtworkPromptWithGemini() {
        val state = _songState.value
        if (!ensureOnline { _songState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _songState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val artPrompt = geminiService.generateArtworkPrompt(
                    title = state.title,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    lyricsSnippet = state.lyrics.take(600)
                )
                _songState.update {
                    it.copy(
                        artworkPrompt = artPrompt,
                        asyncState = StudioAsyncState.Success("Album artwork prompt crafted.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _songState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun saveVocalPackageToLibrary(onSaved: (Long) -> Unit = {}) {
        val state = _songState.value
        val resolvedTitle = state.title.trim().ifBlank { "Untitled Vocal Song" }
        val resolvedPrompt = state.musicPrompt.trim().ifBlank {
            MusicPackageFormatter.defaultVocalMusicPrompt(
                state.genre, state.subgenre, state.mood, state.voice.label,
                state.language, state.tempoBpm, state.durationSeconds, state.idea
            )
        }
        val resolvedArt = state.artworkPrompt.trim().ifBlank {
            MusicPackageFormatter.defaultArtworkPrompt(
                resolvedTitle,
                if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre,
                state.mood,
                isInstrumental = false
            )
        }
        viewModelScope.launch {
            val s = preferences.settings.first()
            val id = projectRepository.saveProject(
                MusicProjectEntity(
                    songTitle = resolvedTitle,
                    artistName = s.artistName,
                    genre = state.genre,
                    subgenre = state.subgenre,
                    mood = state.mood,
                    language = state.language,
                    voiceStyle = state.voice.label,
                    description = state.idea,
                    lyrics = state.lyrics,
                    songStructure = state.songStructure,
                    musicPrompt = resolvedPrompt,
                    artworkPrompt = resolvedArt,
                    tempoBpm = state.tempoBpm,
                    generationType = GenerationType.VOCAL.name,
                    isDemoPlaceholder = false
                )
            )
            _songState.update {
                it.copy(
                    title = resolvedTitle,
                    musicPrompt = resolvedPrompt,
                    artworkPrompt = resolvedArt,
                    lastSavedProjectId = id,
                    asyncState = StudioAsyncState.Success("Saved \"$resolvedTitle\" package to Library!")
                )
            }
            onSaved(id)
        }
    }

    fun exportVocalPackage(destinationUri: Uri) {
        val text = _songState.value.buildPackage()
        viewModelScope.launch {
            FileStorageUtil.exportTextToUri(appContext, text, destinationUri)
                .onSuccess {
                    _songState.update { it.copy(asyncState = StudioAsyncState.Success("Vocal song package exported (.txt).")) }
                }
                .onFailure { err ->
                    _songState.update {
                        it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to export package."))
                    }
                }
        }
    }

    fun resetVocalWizard() {
        viewModelScope.launch {
            val s = preferences.settings.first()
            _songState.value = CreateSongUiState(
                language = s.defaultLanguage,
                voice = s.defaultVoice,
                durationSeconds = s.defaultDurationSeconds
            )
        }
    }

    // --- Instrumental Guided Workflow ---
    fun setInstStep(step: InstrumentalWizardStep) = _instrumentalState.update { it.copy(currentStep = step) }
    fun nextInstStep() = _instrumentalState.update {
        val next = InstrumentalWizardStep.entries.getOrNull(it.currentStep.ordinal + 1) ?: it.currentStep
        it.copy(currentStep = next)
    }
    fun previousInstStep() = _instrumentalState.update {
        val prev = InstrumentalWizardStep.entries.getOrNull(it.currentStep.ordinal - 1) ?: it.currentStep
        it.copy(currentStep = prev)
    }
    fun updateInstTitle(v: String) = _instrumentalState.update { it.copy(title = v) }
    fun updateInstDescription(v: String) = _instrumentalState.update { it.copy(description = v) }
    fun applyInstSuggestion(suggestion: TitleSuggestion) = _instrumentalState.update {
        it.copy(
            title = suggestion.title,
            description = suggestion.hookIdea.ifBlank { it.description },
            asyncState = StudioAsyncState.Success("Applied \"${suggestion.title}\".")
        )
    }
    fun updateInstGenre(v: String) = _instrumentalState.update { it.copy(genre = v) }
    fun updateInstSubgenre(v: String) = _instrumentalState.update { it.copy(subgenre = v) }
    fun updateInstMood(v: String) = _instrumentalState.update { it.copy(mood = v) }
    fun updateInstTempo(v: Int) = _instrumentalState.update { it.copy(tempoBpm = v) }
    fun updateInstDuration(v: Int) = _instrumentalState.update { it.copy(durationSeconds = v) }
    fun updateInstArrangementNotes(v: String) = _instrumentalState.update { it.copy(arrangementNotes = v) }
    fun updateInstPrompt(v: String) = _instrumentalState.update { it.copy(musicPrompt = v) }
    fun updateInstArtworkPrompt(v: String) = _instrumentalState.update { it.copy(artworkPrompt = v) }
    fun dismissInstNotice() = _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Idle) }
    fun notifyInstCopied(label: String = "Complete instrumental package") = _instrumentalState.update {
        it.copy(asyncState = StudioAsyncState.Success("$label copied to clipboard."))
    }

    fun toggleInstrument(name: String) {
        _instrumentalState.update { state ->
            val updated = if (name in state.selectedInstruments) {
                state.selectedInstruments - name
            } else {
                state.selectedInstruments + name
            }
            state.copy(selectedInstruments = updated)
        }
    }

    fun suggestInstrumentalTitlesWithGemini() {
        val state = _instrumentalState.value
        if (!ensureOnline { _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val list = geminiService.generateSongIdeasAndTitles(
                    seedIdea = state.description,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    language = "Instrumental",
                    isInstrumental = true
                )
                _instrumentalState.update {
                    it.copy(
                        titleSuggestions = list,
                        asyncState = StudioAsyncState.Success("Generated ${list.size} instrumental title ideas.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun draftInstrumentalPromptWithGemini() {
        val state = _instrumentalState.value
        if (!ensureOnline { _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val promptText = geminiService.generateMusicPrompt(
                    title = state.title,
                    description = state.description,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    language = "Instrumental",
                    voiceOrInstrumental = "No vocals",
                    instruments = state.selectedInstruments.toList(),
                    tempoBpm = state.tempoBpm,
                    isInstrumental = true
                )
                _instrumentalState.update {
                    it.copy(
                        musicPrompt = MusicPackageFormatter.ensureNoVocalClause(promptText),
                        asyncState = StudioAsyncState.Success("Vocal-free instrumental prompt drafted.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun draftInstrumentalArtworkPromptWithGemini() {
        val state = _instrumentalState.value
        if (!ensureOnline { _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error("No internet connection.")) } }) return
        viewModelScope.launch {
            _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val artPrompt = geminiService.generateArtworkPrompt(
                    title = state.title,
                    genre = if (state.subgenre.isNotBlank()) "${state.genre} (${state.subgenre})" else state.genre,
                    mood = state.mood,
                    lyricsSnippet = "Instrumental track featuring ${state.selectedInstruments.joinToString(", ")}. ${state.description}"
                )
                _instrumentalState.update {
                    it.copy(
                        artworkPrompt = artPrompt,
                        asyncState = StudioAsyncState.Success("Album artwork prompt crafted.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun saveInstrumentalPackageToLibrary(onSaved: (Long) -> Unit = {}) {
        val state = _instrumentalState.value
        val resolvedTitle = state.title.trim().ifBlank { "${state.mood} ${state.genre} Instrumental" }
        val resolvedPrompt = MusicPackageFormatter.ensureNoVocalClause(
            state.musicPrompt.trim().ifBlank {
                MusicPackageFormatter.defaultInstrumentalMusicPrompt(
                    state.genre, state.subgenre, state.mood,
                    state.selectedInstruments.toList(), state.tempoBpm,
                    state.durationSeconds, state.description, state.arrangementNotes
                )
            }
        )
        val resolvedArt = state.artworkPrompt.trim().ifBlank {
            MusicPackageFormatter.defaultArtworkPrompt(
                resolvedTitle,
                if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre,
                state.mood,
                isInstrumental = true
            )
        }
        viewModelScope.launch {
            val s = preferences.settings.first()
            val id = projectRepository.saveProject(
                MusicProjectEntity(
                    songTitle = resolvedTitle,
                    artistName = s.artistName,
                    genre = state.genre,
                    subgenre = state.subgenre,
                    mood = state.mood,
                    language = "Instrumental",
                    voiceStyle = "No Vocals",
                    description = state.description,
                    lyrics = "",
                    songStructure = state.arrangementNotes,
                    musicPrompt = resolvedPrompt,
                    artworkPrompt = resolvedArt,
                    instruments = state.selectedInstruments.joinToString(", "),
                    tempoBpm = state.tempoBpm,
                    generationType = GenerationType.INSTRUMENTAL.name,
                    isDemoPlaceholder = false
                )
            )
            _instrumentalState.update {
                it.copy(
                    title = resolvedTitle,
                    musicPrompt = resolvedPrompt,
                    artworkPrompt = resolvedArt,
                    lastSavedProjectId = id,
                    asyncState = StudioAsyncState.Success("Saved \"$resolvedTitle\" package to Library!")
                )
            }
            onSaved(id)
        }
    }

    fun exportInstrumentalPackage(destinationUri: Uri) {
        val text = _instrumentalState.value.buildPackage()
        viewModelScope.launch {
            FileStorageUtil.exportTextToUri(appContext, text, destinationUri)
                .onSuccess {
                    _instrumentalState.update { it.copy(asyncState = StudioAsyncState.Success("Instrumental package exported (.txt).")) }
                }
                .onFailure { err ->
                    _instrumentalState.update {
                        it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to export package."))
                    }
                }
        }
    }

    fun resetInstrumentalWizard() {
        viewModelScope.launch {
            val s = preferences.settings.first()
            _instrumentalState.value = InstrumentalUiState(durationSeconds = s.defaultDurationSeconds)
        }
    }

    fun loadProjectIntoCreateSong(project: MusicProjectEntity) {
        if (project.parsedGenerationType == GenerationType.INSTRUMENTAL) {
            _instrumentalState.update {
                it.copy(
                    currentStep = InstrumentalWizardStep.IDEA_TITLE,
                    title = project.songTitle,
                    description = project.description,
                    genre = project.genre,
                    subgenre = project.subgenre,
                    mood = project.mood,
                    tempoBpm = project.tempoBpm,
                    arrangementNotes = project.songStructure.ifBlank { it.arrangementNotes },
                    musicPrompt = project.musicPrompt,
                    artworkPrompt = project.artworkPrompt,
                    selectedInstruments = project.instruments.split(",")
                        .map(String::trim).filter(String::isNotBlank).toSet()
                        .ifEmpty { it.selectedInstruments }
                )
            }
        } else {
            val matchedVoice = VoicePreference.entries.firstOrNull {
                project.voiceStyle.contains(it.name, ignoreCase = true)
            } ?: VoicePreference.ANY
            _songState.update {
                it.copy(
                    currentStep = VocalWizardStep.IDEA_TITLE,
                    title = project.songTitle,
                    idea = project.description,
                    genre = project.genre,
                    subgenre = project.subgenre,
                    mood = project.mood,
                    voice = matchedVoice,
                    language = project.language,
                    songStructure = project.songStructure.ifBlank { it.songStructure },
                    lyrics = project.lyrics,
                    lyricsMode = if (project.lyrics.isNotBlank()) LyricsMode.USER_PROVIDED else LyricsMode.AI_GENERATED,
                    musicPrompt = project.musicPrompt,
                    artworkPrompt = project.artworkPrompt,
                    tempoBpm = project.tempoBpm
                )
            }
        }
    }

    private fun ensureOnline(onOffline: () -> Unit): Boolean {
        return if (FileStorageUtil.hasNetworkConnection(appContext)) true
        else {
            onOffline()
            false
        }
    }

    private fun SongBlueprint.genreDisplay(): String =
        if (subgenre.isNotBlank()) "$genre ($subgenre)" else genre

    companion object {
        fun provideFactory(
            context: Context,
            geminiService: GeminiMusicService,
            projectRepository: MusicProjectRepository,
            preferences: StudioPreferences
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GenerationViewModel(
                    context.applicationContext,
                    geminiService,
                    projectRepository,
                    preferences
                )
            }
        }
    }
}

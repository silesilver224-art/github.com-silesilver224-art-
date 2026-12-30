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
import com.example.data.model.AutoSongDraftCodec
import com.example.data.model.AutoSongWizardDraft
import com.example.data.model.GenerationType
import com.example.data.model.LyricsAction
import com.example.data.model.LyricsSectionHelper
import com.example.data.model.LyricsSectionTarget
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.SongIdeaOption
import com.example.data.model.WizardVocalChoice
import com.example.data.preferences.StudioPreferences
import com.example.util.FileStorageUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AutoSongWizardVM"

enum class AutoSongWizardStep(val label: String, val subtitle: String) {
    IDEAS("Ideas", "Generate 3 AI song ideas and pick one — or use Advanced Mode"),
    GENRE("Genre", "Confirm or customize genre and subgenre"),
    MOOD_TEMPO("Mood & BPM", "Fine-tune mood, tempo, and target duration"),
    VOCAL("Vocal Style", "Pick Male, Female, Duet, or Instrumental"),
    LANGUAGE("Language", "Choose primary language, other languages, or mixed"),
    LYRICS("Lyrics", "Write, generate, or regenerate individual song sections"),
    MUSIC_PROMPT("Music Prompt", "Shape the production prompt describing your sound"),
    ARTWORK_REVIEW("Artwork & Review", "Craft 1:1 album cover prompt, review, save & export")
}

data class AutoSongWizardUiState(
    val currentStep: AutoSongWizardStep = AutoSongWizardStep.IDEAS,
    val ideas: List<SongIdeaOption> = emptyList(),
    val selectedIdeaId: String? = null,
    val seenTitles: List<String> = emptyList(),
    val isAdvancedMode: Boolean = false,
    val customTitle: String = "",
    val customStory: String = "",
    val customDescription: String = "",
    val songTitle: String = "",
    val storyConcept: String = "",
    val shortDescription: String = "",
    val genre: String = "Afrobeats",
    val subgenre: String = "",
    val mood: String = "Emotional",
    val tempoBpm: Int = 96,
    val durationSeconds: Int = 180,
    val vocalChoice: WizardVocalChoice = WizardVocalChoice.MALE,
    val language: String = "English",
    val customLanguage: String = "",
    val allowMixedLanguage: Boolean = false,
    val lyrics: String = "",
    val streamingLyricsPreview: String? = null,
    val selectedInstruments: List<String> = listOf("Acoustic Guitar", "Warm Bass", "Soft Drums"),
    val arrangementNotes: String = "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro",
    val musicPrompt: String = "",
    val artworkPrompt: String = "",
    val asyncState: StudioAsyncState = StudioAsyncState.Idle,
    val isGeneratingIdeas: Boolean = false,
    val lastSavedProjectId: Long? = null,
    val draftRestored: Boolean = false
) {
    val selectedIdea: SongIdeaOption?
        get() = ideas.firstOrNull { it.id == selectedIdeaId }

    val effectiveLanguage: String
        get() = customLanguage.trim().ifBlank { language }

    val effectiveTitle: String
        get() = if (isAdvancedMode && songTitle.isBlank()) {
            customTitle.trim()
        } else {
            songTitle.trim()
        }

    val effectiveStory: String
        get() = if (isAdvancedMode && storyConcept.isBlank()) {
            customStory.trim()
        } else {
            storyConcept.trim()
        }

    val canContinue: Boolean
        get() = when (currentStep) {
            AutoSongWizardStep.IDEAS -> if (isAdvancedMode) {
                customStory.trim().isNotBlank()
            } else {
                selectedIdea != null
            }
            else -> true
        }

    fun toDraft(): AutoSongWizardDraft = AutoSongWizardDraft(
        stepIndex = currentStep.ordinal,
        ideas = ideas,
        selectedIdeaId = selectedIdeaId,
        isAdvancedMode = isAdvancedMode,
        customTitle = customTitle,
        customStory = customStory,
        customDescription = customDescription,
        songTitle = songTitle,
        storyConcept = storyConcept,
        shortDescription = shortDescription,
        genre = genre,
        subgenre = subgenre,
        mood = mood,
        tempoBpm = tempoBpm,
        durationSeconds = durationSeconds,
        vocalChoice = vocalChoice,
        language = language,
        customLanguage = customLanguage,
        allowMixedLanguage = allowMixedLanguage,
        lyrics = lyrics,
        selectedInstruments = selectedInstruments,
        arrangementNotes = arrangementNotes,
        musicPrompt = musicPrompt,
        artworkPrompt = artworkPrompt,
        lastSavedProjectId = lastSavedProjectId
    )

    fun buildFinalPackage(): String {
        val conceptBlock = buildString {
            if (effectiveStory.isNotBlank()) append(effectiveStory)
            if (shortDescription.isNotBlank() && shortDescription != effectiveStory) {
                if (isNotEmpty()) append("\n")
                append("Summary: $shortDescription")
            }
        }
        return if (vocalChoice.isInstrumental) {
            MusicPackageFormatter.buildInstrumentalPackage(
                title = effectiveTitle,
                description = conceptBlock,
                genre = genre,
                subgenre = subgenre,
                mood = mood,
                instruments = selectedInstruments,
                tempoBpm = tempoBpm,
                durationSeconds = durationSeconds,
                arrangementNotes = arrangementNotes,
                musicPrompt = musicPrompt,
                artworkPrompt = artworkPrompt
            )
        } else {
            MusicPackageFormatter.buildVocalPackage(
                title = effectiveTitle,
                idea = conceptBlock,
                genre = genre,
                subgenre = subgenre,
                mood = mood,
                voiceStyle = vocalChoice.label,
                language = effectiveLanguage,
                allowMixedLanguage = allowMixedLanguage,
                tempoBpm = tempoBpm,
                durationSeconds = durationSeconds,
                songStructure = arrangementNotes,
                lyrics = lyrics,
                musicPrompt = musicPrompt,
                artworkPrompt = artworkPrompt
            )
        }
    }
}

@OptIn(FlowPreview::class)
class AutoSongWizardViewModel(
    private val appContext: Context,
    private val geminiService: GeminiMusicService,
    private val projectRepository: MusicProjectRepository,
    private val preferences: StudioPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(AutoSongWizardUiState())
    val state: StateFlow<AutoSongWizardUiState> = _state.asStateFlow()

    @Volatile
    private var suppressNextEmptyPersist = false

    private fun hasPersistableProgress(draft: AutoSongWizardDraft): Boolean =
        draft.stepIndex > 0 ||
            draft.ideas.isNotEmpty() ||
            !draft.selectedIdeaId.isNullOrBlank() ||
            draft.customTitle.isNotBlank() ||
            draft.customStory.isNotBlank() ||
            draft.songTitle.isNotBlank() ||
            draft.storyConcept.isNotBlank() ||
            draft.lyrics.isNotBlank() ||
            draft.musicPrompt.isNotBlank() ||
            draft.artworkPrompt.isNotBlank()

    private fun persistDraftNow() {
        val draft = _state.value.toDraft()
        if (!hasPersistableProgress(draft)) return
        suppressNextEmptyPersist = false
        viewModelScope.launch {
            preferences.saveAutoWizardDraftJson(AutoSongDraftCodec.encode(draft))
        }
    }

    init {
        viewModelScope.launch {
            val savedJson = preferences.autoWizardDraftJson.first()
            val settings = preferences.settings.first()
            val decoded = AutoSongDraftCodec.decode(savedJson)
            if (decoded != null && hasPersistableProgress(decoded)) {
                _state.value = AutoSongWizardUiState(
                    currentStep = AutoSongWizardStep.entries.getOrElse(decoded.stepIndex) { AutoSongWizardStep.IDEAS },
                    ideas = decoded.ideas,
                    selectedIdeaId = decoded.selectedIdeaId,
                    seenTitles = decoded.ideas.map { it.title },
                    isAdvancedMode = decoded.isAdvancedMode,
                    customTitle = decoded.customTitle,
                    customStory = decoded.customStory,
                    customDescription = decoded.customDescription,
                    songTitle = decoded.songTitle,
                    storyConcept = decoded.storyConcept,
                    shortDescription = decoded.shortDescription,
                    genre = decoded.genre,
                    subgenre = decoded.subgenre,
                    mood = decoded.mood,
                    tempoBpm = decoded.tempoBpm,
                    durationSeconds = decoded.durationSeconds,
                    vocalChoice = decoded.vocalChoice,
                    language = decoded.language,
                    customLanguage = decoded.customLanguage,
                    allowMixedLanguage = decoded.allowMixedLanguage,
                    lyrics = decoded.lyrics,
                    selectedInstruments = decoded.selectedInstruments,
                    arrangementNotes = decoded.arrangementNotes,
                    musicPrompt = decoded.musicPrompt,
                    artworkPrompt = decoded.artworkPrompt,
                    lastSavedProjectId = decoded.lastSavedProjectId,
                    draftRestored = true
                )
            } else {
                _state.update {
                    it.copy(
                        language = settings.defaultLanguage,
                        durationSeconds = settings.defaultDurationSeconds
                    )
                }
            }

            // Automatically save every draft change to DataStore so progress is never lost
            _state
                .map { it.toDraft() }
                .distinctUntilChanged()
                .debounce(250L)
                .collect { draft ->
                    if (suppressNextEmptyPersist && !hasPersistableProgress(draft)) {
                        suppressNextEmptyPersist = false
                        return@collect
                    }
                    if (hasPersistableProgress(draft)) {
                        preferences.saveAutoWizardDraftJson(AutoSongDraftCodec.encode(draft))
                    }
                }
        }
    }

    // --- Step 1: Song Idea Generator (3 ideas, selection required, Generate Again, Advanced Mode) ---
    fun generateThreeIdeas(isRegenerate: Boolean = false) {
        viewModelScope.launch {
            val previousTitles = if (isRegenerate) _state.value.seenTitles.takeLast(12) else emptyList()
            _state.update {
                it.copy(
                    isGeneratingIdeas = true,
                    asyncState = StudioAsyncState.Loading
                )
            }
            try {
                val freshIdeas = geminiService.generateThreeSongIdeas(
                    previousTitles = previousTitles
                )
                if (freshIdeas.isEmpty()) {
                    _state.update {
                        it.copy(
                            isGeneratingIdeas = false,
                            asyncState = StudioAsyncState.Error("No song ideas were returned. Please tap Generate Again.")
                        )
                    }
                    return@launch
                }
                _state.update { s ->
                    s.copy(
                        ideas = freshIdeas,
                        selectedIdeaId = null,
                        isAdvancedMode = false,
                        seenTitles = (s.seenTitles + freshIdeas.map { it.title }).distinct().takeLast(24),
                        isGeneratingIdeas = false,
                        asyncState = StudioAsyncState.Success(
                            if (isRegenerate) "Generated 3 fresh song ideas. Select one to continue."
                            else "3 original song ideas ready. Pick your favorite to continue."
                        )
                    )
                }
                persistDraftNow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate 3 song ideas", e)
                _state.update {
                    it.copy(
                        isGeneratingIdeas = false,
                        asyncState = StudioAsyncState.Error(geminiService.readableError(e))
                    )
                }
            }
        }
    }

    fun selectIdea(idea: SongIdeaOption) {
        _state.update { s ->
            val ideaChanged = s.selectedIdeaId != idea.id
            s.copy(
                selectedIdeaId = idea.id,
                isAdvancedMode = false,
                songTitle = idea.title,
                storyConcept = idea.storyConcept,
                shortDescription = idea.shortDescription,
                genre = idea.suggestedGenre,
                subgenre = idea.suggestedSubgenre,
                mood = idea.suggestedMood,
                tempoBpm = idea.suggestedTempoBpm,
                // Keep existing lyrics/prompts if user re-tapped same idea; clear only when switching to a brand-new idea
                lyrics = if (ideaChanged) "" else s.lyrics,
                musicPrompt = if (ideaChanged) "" else s.musicPrompt,
                artworkPrompt = if (ideaChanged) "" else s.artworkPrompt,
                asyncState = StudioAsyncState.Idle
            )
        }
        persistDraftNow()
    }

    fun toggleAdvancedMode(enabled: Boolean) {
        _state.update { s ->
            s.copy(
                isAdvancedMode = enabled,
                songTitle = if (enabled) s.customTitle.ifBlank { s.songTitle } else (s.selectedIdea?.title ?: s.songTitle),
                storyConcept = if (enabled) s.customStory.ifBlank { s.storyConcept } else (s.selectedIdea?.storyConcept ?: s.storyConcept),
                shortDescription = if (enabled) s.customDescription.ifBlank { s.shortDescription } else (s.selectedIdea?.shortDescription ?: s.shortDescription),
                asyncState = StudioAsyncState.Idle
            )
        }
    }

    fun updateCustomTitle(v: String) = _state.update { it.copy(customTitle = v, songTitle = v) }
    fun updateCustomStory(v: String) = _state.update { it.copy(customStory = v, storyConcept = v) }
    fun updateCustomDescription(v: String) = _state.update { it.copy(customDescription = v, shortDescription = v) }

    // --- Navigation (never loses selected idea) ---
    fun goNext() {
        val current = _state.value
        if (!current.canContinue) return
        val nextIndex = (current.currentStep.ordinal + 1).coerceAtMost(AutoSongWizardStep.entries.lastIndex)
        val nextStep = AutoSongWizardStep.entries[nextIndex]
        _state.update { s ->
            val updatedTitle = if (s.isAdvancedMode && s.songTitle.isBlank()) {
                s.customTitle.trim().ifBlank { "Untitled Song" }
            } else s.songTitle
            val updatedStory = if (s.isAdvancedMode && s.storyConcept.isBlank()) {
                s.customStory.trim()
            } else s.storyConcept
            s.copy(
                currentStep = nextStep,
                songTitle = updatedTitle,
                storyConcept = updatedStory,
                asyncState = StudioAsyncState.Idle
            )
        }
        persistDraftNow()
    }

    fun goPrevious() {
        val prevIndex = (_state.value.currentStep.ordinal - 1).coerceAtLeast(0)
        _state.update {
            it.copy(
                currentStep = AutoSongWizardStep.entries[prevIndex],
                asyncState = StudioAsyncState.Idle
            )
        }
        persistDraftNow()
    }

    fun jumpToStep(step: AutoSongWizardStep) {
        if (step.ordinal > 0 && !_state.value.canContinue && _state.value.currentStep == AutoSongWizardStep.IDEAS) {
            return
        }
        _state.update { it.copy(currentStep = step, asyncState = StudioAsyncState.Idle) }
        persistDraftNow()
    }

    // --- Step 2: Genre & Subgenre ---
    fun updateGenre(v: String) = _state.update { it.copy(genre = v) }
    fun updateSubgenre(v: String) = _state.update { it.copy(subgenre = v) }

    // --- Step 3: Mood & Tempo ---
    fun updateMood(v: String) = _state.update { it.copy(mood = v) }
    fun updateTempoBpm(bpm: Int) = _state.update { it.copy(tempoBpm = bpm.coerceIn(55, 180)) }
    fun updateDurationSeconds(sec: Int) = _state.update { it.copy(durationSeconds = sec.coerceIn(30, 300)) }

    // --- Step 4: Vocal Choice ---
    fun updateVocalChoice(choice: WizardVocalChoice) = _state.update { it.copy(vocalChoice = choice) }

    // --- Step 5: Language ---
    fun updateLanguage(v: String) = _state.update { it.copy(language = v, customLanguage = "") }
    fun updateCustomLanguage(v: String) = _state.update { it.copy(customLanguage = v) }
    fun toggleMixedLanguage(enabled: Boolean) = _state.update { it.copy(allowMixedLanguage = enabled) }

    // --- Step 6: AI Lyrics Studio & Instrumental Arrangement ---
    fun updateLyrics(v: String) = _state.update { it.copy(lyrics = v) }
    fun updateArrangementNotes(v: String) = _state.update { it.copy(arrangementNotes = v) }
    fun toggleInstrument(name: String) {
        _state.update { s ->
            val next = if (name in s.selectedInstruments) {
                s.selectedInstruments - name
            } else {
                s.selectedInstruments + name
            }
            s.copy(selectedInstruments = next)
        }
    }

    fun insertSectionTag(tag: String) {
        _state.update { s ->
            val next = if (s.lyrics.isBlank()) "$tag\n" else "${s.lyrics.trimEnd()}\n\n$tag\n"
            s.copy(lyrics = next)
        }
    }

    fun generateFullLyrics(action: LyricsAction = LyricsAction.GENERATE) {
        val s = _state.value
        if (s.vocalChoice.isInstrumental) return
        viewModelScope.launch {
            _state.update { it.copy(asyncState = StudioAsyncState.Loading, streamingLyricsPreview = "") }
            try {
                val langNote = if (s.allowMixedLanguage && !s.effectiveLanguage.contains("Mixed", ignoreCase = true)) {
                    "${s.effectiveLanguage} (blend natural mixed-language hooks)"
                } else s.effectiveLanguage

                val finalLyrics = geminiService.streamLyricsEdit(
                    action = action,
                    currentLyrics = if (action == LyricsAction.GENERATE) "" else s.lyrics,
                    topic = "${s.effectiveTitle}: ${s.effectiveStory}",
                    genre = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / "),
                    mood = s.mood,
                    language = langNote,
                    onPartial = { partial ->
                        _state.update { it.copy(streamingLyricsPreview = partial) }
                    }
                )
                _state.update {
                    it.copy(
                        lyrics = finalLyrics,
                        streamingLyricsPreview = null,
                        asyncState = StudioAsyncState.Success("${action.label} complete. Selected idea preserved.")
                    )
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(streamingLyricsPreview = null) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate lyrics in wizard", e)
                _state.update {
                    it.copy(
                        streamingLyricsPreview = null,
                        asyncState = StudioAsyncState.Error(geminiService.readableError(e))
                    )
                }
            }
        }
    }

    fun regenerateSection(target: LyricsSectionTarget) {
        val s = _state.value
        if (s.vocalChoice.isInstrumental) return
        viewModelScope.launch {
            _state.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val newSection = geminiService.regenerateLyricsSection(
                    sectionTag = target.tag,
                    currentLyrics = s.lyrics,
                    songTitle = s.effectiveTitle,
                    storyConcept = s.effectiveStory,
                    genre = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / "),
                    mood = s.mood,
                    language = s.effectiveLanguage,
                    allowMixedLanguage = s.allowMixedLanguage,
                    vocalStyle = s.vocalChoice.label
                )
                val merged = LyricsSectionHelper.replaceSection(s.lyrics, target.tag, newSection)
                _state.update {
                    it.copy(
                        lyrics = merged,
                        asyncState = StudioAsyncState.Success("Regenerated ${target.label} only. Rest of song untouched.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to regenerate section ${target.label}", e)
                _state.update {
                    it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e)))
                }
            }
        }
    }

    // --- Step 7: Music-Generation Prompt ---
    fun updateMusicPrompt(v: String) = _state.update { it.copy(musicPrompt = v) }

    fun buildLocalMusicPrompt() {
        val s = _state.value
        val built = if (s.vocalChoice.isInstrumental) {
            MusicPackageFormatter.defaultInstrumentalMusicPrompt(
                genre = s.genre,
                subgenre = s.subgenre,
                mood = s.mood,
                instruments = s.selectedInstruments,
                tempoBpm = s.tempoBpm,
                durationSeconds = s.durationSeconds,
                description = s.effectiveStory,
                arrangementNotes = s.arrangementNotes
            )
        } else {
            MusicPackageFormatter.defaultVocalMusicPrompt(
                genre = s.genre,
                subgenre = s.subgenre,
                mood = s.mood,
                voiceStyle = s.vocalChoice.label,
                language = s.effectiveLanguage,
                tempoBpm = s.tempoBpm,
                durationSeconds = s.durationSeconds,
                idea = s.effectiveStory
            )
        }
        _state.update {
            it.copy(
                musicPrompt = built,
                asyncState = StudioAsyncState.Success("Music prompt built from your selections.")
            )
        }
    }

    fun polishMusicPromptWithAi() {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val raw = geminiService.generateMusicPrompt(
                    title = s.effectiveTitle,
                    description = s.effectiveStory,
                    genre = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / "),
                    mood = s.mood,
                    language = s.effectiveLanguage,
                    voiceOrInstrumental = s.vocalChoice.label,
                    instruments = s.selectedInstruments,
                    tempoBpm = s.tempoBpm,
                    isInstrumental = s.vocalChoice.isInstrumental
                )
                val finalPrompt = if (s.vocalChoice.isInstrumental) {
                    MusicPackageFormatter.ensureNoVocalClause(raw)
                } else raw
                _state.update {
                    it.copy(
                        musicPrompt = finalPrompt,
                        asyncState = StudioAsyncState.Success("Music-generation prompt polished by AI.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to polish music prompt", e)
                _state.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    // --- Step 8: Artwork Prompt & Final Review ---
    fun updateArtworkPrompt(v: String) = _state.update { it.copy(artworkPrompt = v) }

    fun buildLocalArtworkPrompt() {
        val s = _state.value
        val genreLabel = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / ")
        _state.update {
            it.copy(
                artworkPrompt = MusicPackageFormatter.defaultArtworkPrompt(
                    title = s.effectiveTitle,
                    genreLabel = genreLabel,
                    mood = s.mood,
                    isInstrumental = s.vocalChoice.isInstrumental
                ),
                asyncState = StudioAsyncState.Success("Artwork prompt drafted from your song details.")
            )
        }
    }

    fun generateArtworkPromptWithAi() {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(asyncState = StudioAsyncState.Loading) }
            try {
                val prompt = geminiService.generateArtworkPrompt(
                    title = s.effectiveTitle,
                    genre = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / "),
                    mood = s.mood,
                    lyricsSnippet = if (s.vocalChoice.isInstrumental) s.effectiveStory else s.lyrics.ifBlank { s.effectiveStory }
                )
                _state.update {
                    it.copy(
                        artworkPrompt = prompt,
                        asyncState = StudioAsyncState.Success("Album artwork prompt generated.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate artwork prompt", e)
                _state.update { it.copy(asyncState = StudioAsyncState.Error(geminiService.readableError(e))) }
            }
        }
    }

    fun saveToLibrary(onSaved: (Long) -> Unit = {}) {
        val s = _state.value
        viewModelScope.launch {
            val settings = preferences.settings.first()
            val title = s.effectiveTitle.ifBlank { "Untitled Song Package" }
            val finalMusicPrompt = s.musicPrompt.trim().ifBlank {
                if (s.vocalChoice.isInstrumental) {
                    MusicPackageFormatter.defaultInstrumentalMusicPrompt(
                        s.genre, s.subgenre, s.mood, s.selectedInstruments,
                        s.tempoBpm, s.durationSeconds, s.effectiveStory, s.arrangementNotes
                    )
                } else {
                    MusicPackageFormatter.defaultVocalMusicPrompt(
                        s.genre, s.subgenre, s.mood, s.vocalChoice.label,
                        s.effectiveLanguage, s.tempoBpm, s.durationSeconds, s.effectiveStory
                    )
                }
            }
            val finalArtPrompt = s.artworkPrompt.trim().ifBlank {
                val genreLabel = listOf(s.genre, s.subgenre).filter(String::isNotBlank).joinToString(" / ")
                MusicPackageFormatter.defaultArtworkPrompt(title, genreLabel, s.mood, s.vocalChoice.isInstrumental)
            }
            val id = projectRepository.saveProject(
                MusicProjectEntity(
                    songTitle = title,
                    artistName = settings.artistName,
                    genre = s.genre,
                    subgenre = s.subgenre,
                    mood = s.mood,
                    language = if (s.vocalChoice.isInstrumental) "Instrumental" else s.effectiveLanguage,
                    voiceStyle = s.vocalChoice.label,
                    description = s.effectiveStory,
                    lyrics = if (s.vocalChoice.isInstrumental) "" else s.lyrics,
                    songStructure = s.arrangementNotes,
                    musicPrompt = finalMusicPrompt,
                    artworkPrompt = finalArtPrompt,
                    instruments = if (s.vocalChoice.isInstrumental) s.selectedInstruments.joinToString(", ") else "",
                    tempoBpm = s.tempoBpm,
                    generationType = if (s.vocalChoice.isInstrumental) {
                        GenerationType.INSTRUMENTAL.name
                    } else {
                        GenerationType.VOCAL.name
                    },
                    isDemoPlaceholder = false
                )
            )
            _state.update {
                it.copy(
                    lastSavedProjectId = id,
                    asyncState = StudioAsyncState.Success("Saved \"$title\" to your offline Library.")
                )
            }
            persistDraftNow()
            onSaved(id)
        }
    }

    fun exportPackage(destinationUri: Uri) {
        val text = _state.value.buildFinalPackage()
        viewModelScope.launch {
            FileStorageUtil.exportTextToUri(appContext, text, destinationUri)
                .onSuccess {
                    _state.update { it.copy(asyncState = StudioAsyncState.Success("Song package exported (.txt).")) }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(asyncState = StudioAsyncState.Error(err.localizedMessage ?: "Failed to export package."))
                    }
                }
        }
    }

    fun notifyMessage(message: String) {
        _state.update { it.copy(asyncState = StudioAsyncState.Success(message)) }
    }

    fun clearStatus() {
        _state.update { it.copy(asyncState = StudioAsyncState.Idle) }
    }

    fun resetWizard() {
        suppressNextEmptyPersist = true
        viewModelScope.launch {
            val settings = preferences.settings.first()
            preferences.clearAutoWizardDraft()
            _state.value = AutoSongWizardUiState(
                language = settings.defaultLanguage,
                durationSeconds = settings.defaultDurationSeconds
            )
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
                AutoSongWizardViewModel(
                    appContext = context.applicationContext,
                    geminiService = geminiService,
                    projectRepository = projectRepository,
                    preferences = preferences
                )
            }
        }
    }
}

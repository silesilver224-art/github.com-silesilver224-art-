package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LyricsAction
import com.example.data.model.LyricsSectionTarget
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.SongIdeaOption
import com.example.data.model.StudioOptions
import com.example.data.model.WizardVocalChoice
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioStatusBadge
import com.example.ui.theme.StudioEmerald
import com.example.viewmodel.AutoSongWizardStep
import com.example.viewmodel.AutoSongWizardUiState

// --- STEP 1: Song Idea Generator (3 ideas, selection control, Generate Again, Advanced Mode) ---
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WizardStep1Ideas(
    state: AutoSongWizardUiState,
    onGenerateIdeas: () -> Unit,
    onGenerateAgain: () -> Unit,
    onSelectIdea: (SongIdeaOption) -> Unit,
    onToggleAdvanced: (Boolean) -> Unit,
    onCustomTitleChange: (String) -> Unit,
    onCustomStoryChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI Song Idea Generator", style = MaterialTheme.typography.titleMedium)
                StudioStatusBadge(if (state.ideas.isEmpty()) "STEP 1" else "${state.ideas.size} IDEAS")
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap Generate Song to get 3 unique original concepts from Gemini. Select your favorite before continuing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (state.ideas.isEmpty()) {
                StudioGradientButton(
                    text = "Generate Song",
                    icon = Icons.Rounded.AutoAwesome,
                    isLoading = state.isGeneratingIdeas,
                    onClick = onGenerateIdeas,
                    modifier = Modifier.testTag("wizard_generate_song_button")
                )
            } else {
                OutlinedButton(
                    onClick = onGenerateAgain,
                    enabled = !state.isGeneratingIdeas,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wizard_generate_again_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isGeneratingIdeas) "Generating 3 Fresh Ideas…" else "Generate Again (3 Fresh Ideas)")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Advanced Mode", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Enter your own song idea instead of picking an AI suggestion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.isAdvancedMode,
                    onCheckedChange = onToggleAdvanced,
                    modifier = Modifier.testTag("wizard_advanced_mode_switch")
                )
            }
        }

        if (state.isAdvancedMode) {
            StudioCard {
                Text("Your Custom Song Idea", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.customTitle,
                    onValueChange = onCustomTitleChange,
                    label = { Text("Song Title (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_custom_title_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.customStory,
                    onValueChange = onCustomStoryChange,
                    label = { Text("Story or Concept *") },
                    placeholder = { Text("Describe the story, emotion, or message of your song…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_custom_story_input")
                )
            }
        } else if (state.ideas.isNotEmpty()) {
            state.ideas.forEachIndexed { index, idea ->
                val isSelected = idea.id == state.selectedIdeaId
                Surface(
                    onClick = { onSelectIdea(idea) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_idea_card_$index")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = idea.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected idea" else "Select idea",
                                tint = if (isSelected) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = idea.storyConcept,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (idea.shortDescription.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = idea.shortDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StudioStatusBadge(
                                if (idea.suggestedSubgenre.isNotBlank()) "${idea.suggestedGenre} · ${idea.suggestedSubgenre}"
                                else idea.suggestedGenre
                            )
                            StudioStatusBadge(idea.suggestedMood)
                            StudioStatusBadge("${idea.suggestedTempoBpm} BPM")
                        }
                    }
                }
            }
        }
    }
}

// --- STEP 2: Genre & Subgenre ---
@Composable
fun WizardStep2Genre(
    state: AutoSongWizardUiState,
    onGenreSelected: (String) -> Unit,
    onSubgenreChanged: (String) -> Unit
) {
    StudioCard {
        Text("Primary Genre", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalChipSelector(StudioOptions.genres, state.genre, onGenreSelected)
        Spacer(modifier = Modifier.height(14.dp))
        Text("Subgenre or Fusion Style", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = state.subgenre,
            onValueChange = onSubgenreChanged,
            label = { Text("Subgenre (optional)") },
            placeholder = { Text("e.g. Roots Reggae, Alté Afrobeats, Neo-Soul") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text("Quick picks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioOptions.subgenreSuggestions.forEach { sg ->
                AssistChip(
                    onClick = { onSubgenreChanged(sg) },
                    label = { Text(sg, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

// --- STEP 3: Mood & Tempo ---
@Composable
fun WizardStep3MoodTempo(
    state: AutoSongWizardUiState,
    onMoodSelected: (String) -> Unit,
    onTempoChanged: (Int) -> Unit,
    onDurationSelected: (Int) -> Unit
) {
    StudioCard {
        Text("Mood & Atmosphere", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalChipSelector(StudioOptions.moods, state.mood, onMoodSelected)
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tempo", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${state.tempoBpm} BPM",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = state.tempoBpm.toFloat(),
            onValueChange = { onTempoChanged(it.toInt()) },
            valueRange = 55f..180f,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text("Target Duration", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalChipSelector(
            options = StudioOptions.durationSecondsOptions.map { MusicPackageFormatter.formatDurationLabel(it) },
            selected = MusicPackageFormatter.formatDurationLabel(state.durationSeconds),
            onSelected = { label ->
                StudioOptions.durationSecondsOptions
                    .firstOrNull { MusicPackageFormatter.formatDurationLabel(it) == label }
                    ?.let(onDurationSelected)
            }
        )
    }
}

// --- STEP 4: Vocal Selection (Male / Female / Duet / Instrumental) ---
@Composable
fun WizardStep4Vocal(
    state: AutoSongWizardUiState,
    onSelectVocal: (WizardVocalChoice) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WizardVocalChoice.entries.forEach { choice ->
            val selected = state.vocalChoice == choice
            Surface(
                onClick = { onSelectVocal(choice) },
                shape = RoundedCornerShape(18.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_vocal_${choice.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(choice.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = choice.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (selected) "Selected" else "Choose ${choice.shortLabel}",
                        tint = if (selected) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// --- STEP 5: Language Selection ---
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WizardStep5Language(
    state: AutoSongWizardUiState,
    onSelectLanguage: (String) -> Unit,
    onCustomLanguageChanged: (String) -> Unit,
    onToggleMixed: (Boolean) -> Unit,
    onToggleInstrument: (String) -> Unit
) {
    StudioCard {
        if (state.vocalChoice.isInstrumental) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Instrumental Mode", style = MaterialTheme.typography.titleMedium)
                StudioStatusBadge("NO VOCALS")
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "You selected Instrumental, so singing language is skipped. Pick your featured instruments below or tap Continue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioOptions.instruments.forEach { inst ->
                    FilterChip(
                        selected = inst in state.selectedInstruments,
                        onClick = { onToggleInstrument(inst) },
                        label = { Text(inst, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        } else {
            Text("Primary Language", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioOptions.languages.forEach { lang ->
                    FilterChip(
                        selected = state.customLanguage.isBlank() && state.language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.customLanguage,
                onValueChange = onCustomLanguageChanged,
                label = { Text("Other Language or Custom Blend (optional)") },
                placeholder = { Text("e.g. Arabic, Hindi, English + Swahili") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mixed languages", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Blend English with Pidgin, Patois, or another language in hooks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.allowMixedLanguage, onCheckedChange = onToggleMixed)
            }
        }
    }
}

// --- STEP 6: AI Lyrics Studio (or Instrumental Arrangement) ---
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WizardStep6Lyrics(
    state: AutoSongWizardUiState,
    isLoading: Boolean,
    onLyricsChanged: (String) -> Unit,
    onInsertTag: (String) -> Unit,
    onGenerateLyrics: (LyricsAction) -> Unit,
    onRegenerateSection: (LyricsSectionTarget) -> Unit,
    onToggleInstrument: (String) -> Unit,
    onArrangementChanged: (String) -> Unit,
    onCopyLyrics: () -> Unit
) {
    StudioCard {
        if (state.vocalChoice.isInstrumental) {
            Text("Instruments & Arrangement", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Strictly no vocals, singing, or humming.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioOptions.instruments.forEach { inst ->
                    FilterChip(
                        selected = inst in state.selectedInstruments,
                        onClick = { onToggleInstrument(inst) },
                        label = { Text(inst, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.arrangementNotes,
                onValueChange = onArrangementChanged,
                label = { Text("Arrangement / Structure Notes") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text("AI Lyrics Studio", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            StudioGradientButton(
                text = if (state.lyrics.isBlank()) "Generate Complete Lyrics" else "Regenerate Complete Lyrics",
                icon = Icons.Rounded.AutoAwesome,
                isLoading = isLoading,
                onClick = { onGenerateLyrics(LyricsAction.GENERATE) },
                modifier = Modifier.testTag("wizard_generate_lyrics_button")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Insert Section Tag", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioOptions.songSections.forEach { tag ->
                    AssistChip(
                        onClick = { onInsertTag(tag) },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.streamingLyricsPreview ?: state.lyrics,
                onValueChange = onLyricsChanged,
                label = { Text(if (state.streamingLyricsPreview != null) "Writing lyrics…" else "Lyrics Editor") },
                placeholder = { Text("Tap Generate Complete Lyrics above or type your own verses, chorus, and bridge…") },
                minLines = 10,
                maxLines = 22,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_lyrics_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Regenerate One Section", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Replaces only that section — your selected idea and other lines stay untouched.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LyricsSectionTarget.entries.forEach { target ->
                    OutlinedButton(
                        onClick = { onRegenerateSection(target) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(target.label, maxLines = 1)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onGenerateLyrics(LyricsAction.IMPROVE_RHYMES) },
                    enabled = !isLoading && state.lyrics.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) { Text("Improve Rhymes", maxLines = 1) }
                OutlinedButton(
                    onClick = onCopyLyrics,
                    enabled = state.lyrics.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy lyrics")
                }
            }
        }
    }
}

// --- STEP 7: Music-Generation Prompt ---
@Composable
fun WizardStep7MusicPrompt(
    state: AutoSongWizardUiState,
    isLoading: Boolean,
    onPromptChanged: (String) -> Unit,
    onBuildLocal: () -> Unit,
    onPolishWithAi: () -> Unit,
    onCopyPrompt: () -> Unit
) {
    StudioCard {
        Text("Music-Generation Prompt", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (state.vocalChoice.isInstrumental) {
                "Auto-includes a strict no-vocals instruction for instrumental generation tools."
            } else {
                "Combines your genre, subgenre, mood, vocal style, language, and tempo into one studio-ready prompt."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onBuildLocal,
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) { Text("Auto-Build", maxLines = 1) }
            StudioGradientButton(
                text = "Polish with AI",
                icon = Icons.Rounded.AutoAwesome,
                isLoading = isLoading,
                onClick = onPolishWithAi,
                modifier = Modifier.weight(1.3f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = state.musicPrompt,
            onValueChange = onPromptChanged,
            label = { Text("Music Prompt") },
            placeholder = { Text("Tap Auto-Build or Polish with AI, or type your own prompt…") },
            minLines = 5,
            maxLines = 10,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wizard_music_prompt_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onCopyPrompt,
            enabled = state.musicPrompt.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy Music Prompt")
        }
    }
}

// --- STEP 8: Album Artwork Prompt & Final Review ---
@Composable
fun WizardStep8ArtworkReview(
    state: AutoSongWizardUiState,
    packageText: String,
    isLoading: Boolean,
    onArtworkPromptChanged: (String) -> Unit,
    onBuildLocalArtPrompt: () -> Unit,
    onGenerateAiArtPrompt: () -> Unit,
    onJumpToStep: (AutoSongWizardStep) -> Unit,
    onSave: () -> Unit,
    onCopyAll: () -> Unit,
    onExportTxt: () -> Unit,
    onStartNew: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            Text("Album Artwork Prompt (1:1)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onBuildLocalArtPrompt,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) { Text("Auto-Draft", maxLines = 1) }
                StudioGradientButton(
                    text = "AI Prompt",
                    icon = Icons.Rounded.AutoAwesome,
                    isLoading = isLoading,
                    onClick = onGenerateAiArtPrompt,
                    modifier = Modifier.weight(1.3f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.artworkPrompt,
                onValueChange = onArtworkPromptChanged,
                label = { Text("1:1 Cover Artwork Prompt") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_artwork_prompt_input")
            )
        }

        StudioCard {
            Text("Review & Edit Selections", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            ReviewSummaryRow("Title & Concept", state.effectiveTitle) { onJumpToStep(AutoSongWizardStep.IDEAS) }
            ReviewSummaryRow(
                "Genre",
                if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre
            ) { onJumpToStep(AutoSongWizardStep.GENRE) }
            ReviewSummaryRow(
                "Mood & Tempo",
                "${state.mood} · ${state.tempoBpm} BPM · ${MusicPackageFormatter.formatDurationLabel(state.durationSeconds)}"
            ) { onJumpToStep(AutoSongWizardStep.MOOD_TEMPO) }
            ReviewSummaryRow("Vocal Style", state.vocalChoice.label) { onJumpToStep(AutoSongWizardStep.VOCAL) }
            if (!state.vocalChoice.isInstrumental) {
                ReviewSummaryRow(
                    "Language",
                    if (state.allowMixedLanguage) "${state.effectiveLanguage} (mixed)" else state.effectiveLanguage
                ) { onJumpToStep(AutoSongWizardStep.LANGUAGE) }
                ReviewSummaryRow(
                    "Lyrics",
                    if (state.lyrics.isBlank()) "No lyrics yet" else "${state.lyrics.lines().size} lines ready"
                ) { onJumpToStep(AutoSongWizardStep.LYRICS) }
            } else {
                ReviewSummaryRow(
                    "Instruments",
                    state.selectedInstruments.joinToString(", ")
                ) { onJumpToStep(AutoSongWizardStep.LYRICS) }
            }
            ReviewSummaryRow(
                "Music Prompt",
                state.musicPrompt.ifBlank { "Auto-filled on export" }
            ) { onJumpToStep(AutoSongWizardStep.MUSIC_PROMPT) }
        }

        PackagePreviewCard(
            title = "Complete Song Package",
            packageText = packageText,
            onCopyAll = onCopyAll,
            onExportTxt = onExportTxt
        )

        StudioGradientButton(
            text = "Save Project to Library",
            icon = Icons.Rounded.Save,
            onClick = onSave,
            modifier = Modifier.testTag("wizard_save_project_button")
        )

        OutlinedButton(
            onClick = onStartNew,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Start a New Song")
        }
    }
}

package com.example.ui.screens

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.LyricsAction
import com.example.data.model.LyricsMode
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.StudioOptions
import com.example.data.model.VoicePreference
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.viewmodel.CreateSongUiState
import com.example.viewmodel.GenerationViewModel
import com.example.viewmodel.StudioAsyncState
import com.example.viewmodel.VocalWizardStep
import kotlinx.coroutines.launch

@Composable
fun VocalWizardScreen(
    state: CreateSongUiState,
    viewModel: GenerationViewModel,
    onOpenProject: (Long) -> Unit
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportVocalPackage(uri)
    }

    val stepLabels = remember { VocalWizardStep.entries.map { it.label } }
    val packageText = remember(state) { state.buildPackage() }
    val isLoading = state.asyncState is StudioAsyncState.Loading

    fun copyText(text: String, label: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            viewModel.notifyVocalCopied(label)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WizardProgressHeader(
            workflowTitle = "VOCAL SONG",
            stepLabels = stepLabels,
            currentIndex = state.currentStep.ordinal,
            currentSubtitle = state.currentStep.subtitle,
            onJumpToStep = { idx -> VocalWizardStep.entries.getOrNull(idx)?.let(viewModel::setVocalStep) }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val async = state.asyncState) {
                is StudioAsyncState.Error -> item {
                    StatusBanner(async.message, isError = true, onDismiss = viewModel::dismissSongNotice)
                }
                is StudioAsyncState.Success -> item {
                    StatusBanner(async.message, isError = false, onDismiss = viewModel::dismissSongNotice)
                }
                else -> Unit
            }

            when (state.currentStep) {
                VocalWizardStep.IDEA_TITLE -> item {
                    StudioCard {
                        OutlinedTextField(
                            value = state.idea,
                            onValueChange = viewModel::updateSongIdea,
                            label = { Text("Song idea or story") },
                            placeholder = { Text("Two childhood friends drifting apart after chasing money…") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vocal_idea_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Quick inspiration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StudioOptions.exampleIdeas.take(3).forEach { sample ->
                                AssistChip(
                                    onClick = { viewModel.updateSongIdea(sample) },
                                    label = { Text(sample, style = MaterialTheme.typography.bodySmall, maxLines = 2) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::updateSongTitle,
                            label = { Text("Song Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_song_title_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StudioGradientButton(
                            text = "AI Suggest 5 Titles & Hooks",
                            icon = Icons.Rounded.AutoAwesome,
                            isLoading = isLoading,
                            onClick = viewModel::suggestVocalTitlesWithGemini,
                            modifier = Modifier.testTag("vocal_suggest_titles_button")
                        )
                        TitleSuggestionsSection(
                            suggestions = state.titleSuggestions,
                            onSelect = viewModel::applyVocalSuggestion
                        )
                    }
                }

                VocalWizardStep.STYLE_TEMPO -> item {
                    StudioCard {
                        Text("Genre", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(StudioOptions.genres, state.genre, viewModel::updateSongGenre)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.subgenre,
                            onValueChange = viewModel::updateSongSubgenre,
                            label = { Text("Subgenre (optional)") },
                            placeholder = { Text("e.g. Roots Reggae, Alté, Neo-Soul") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalChipSelector(StudioOptions.subgenreSuggestions, state.subgenre, viewModel::updateSongSubgenre)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Mood & Atmosphere", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(StudioOptions.moods, state.mood, viewModel::updateSongMood)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tempo", style = MaterialTheme.typography.titleSmall)
                            Text("${state.tempoBpm} BPM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = state.tempoBpm.toFloat(),
                            onValueChange = { viewModel.updateSongTempo(it.toInt()) },
                            valueRange = 55f..180f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Target Duration", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(
                            options = StudioOptions.durationSecondsOptions.map { MusicPackageFormatter.formatDurationLabel(it) },
                            selected = MusicPackageFormatter.formatDurationLabel(state.durationSeconds),
                            onSelected = { label ->
                                val match = StudioOptions.durationSecondsOptions.firstOrNull {
                                    MusicPackageFormatter.formatDurationLabel(it) == label
                                }
                                if (match != null) viewModel.updateSongDuration(match)
                            }
                        )
                    }
                }

                VocalWizardStep.VOICE_LANGUAGE -> item {
                    StudioCard {
                        Text("Singing Voice", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoicePreference.entries.forEach { option ->
                                val selected = state.voice == option
                                Surface(
                                    onClick = { viewModel.updateSongVoice(option) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                        Text(option.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            option.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Primary Language", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(StudioOptions.languages, state.language, viewModel::updateSongLanguage)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow mixed-language hooks", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Blend English with Pidgin, Patois, or native phrases",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.allowMixedLanguage,
                                onCheckedChange = viewModel::toggleSongMixedLanguage
                            )
                        }
                    }
                }

                VocalWizardStep.LYRICS -> item {
                    StudioCard {
                        Text("Lyrics Mode", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(
                            options = LyricsMode.entries.map { it.label },
                            selected = state.lyricsMode.label,
                            onSelected = { label ->
                                LyricsMode.entries.firstOrNull { it.label == label }?.let(viewModel::updateSongLyricsMode)
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Insert Section Tag", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioOptions.songSections.forEach { header ->
                                AssistChip(
                                    onClick = { viewModel.insertVocalSectionHeader(header) },
                                    label = { Text(header, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.streamingLyricsPreview ?: state.lyrics,
                            onValueChange = viewModel::updateSongLyrics,
                            label = {
                                Text(
                                    if (state.streamingLyricsPreview != null) "Writing original lyrics…"
                                    else if (state.lyricsMode == LyricsMode.USER_PROVIDED) "Your Lyrics (editable)"
                                    else "Lyrics Editor (AI or custom)"
                                )
                            },
                            minLines = 9,
                            maxLines = 20,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("AI Lyrics Tools", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LyricsAction.entries.forEach { action ->
                                OutlinedButton(
                                    onClick = { viewModel.runVocalLyricsAction(action) },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(action.label)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.songStructure,
                            onValueChange = viewModel::updateSongStructure,
                            label = { Text("Song Structure") },
                            singleLine = false,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                VocalWizardStep.MUSIC_PROMPT -> item {
                    StudioCard {
                        val autoPrompt = MusicPackageFormatter.defaultVocalMusicPrompt(
                            state.genre, state.subgenre, state.mood, state.voice.label,
                            state.language, state.tempoBpm, state.durationSeconds, state.idea
                        )
                        Text(
                            "Tailored production prompt ready to paste into any music tool.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.musicPrompt.ifBlank { autoPrompt },
                            onValueChange = viewModel::updateSongPrompt,
                            label = { Text("Music Prompt (editable)") },
                            minLines = 5,
                            maxLines = 10,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { copyText(state.musicPrompt.ifBlank { autoPrompt }, "Music prompt") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }
                            StudioGradientButton(
                                text = "Polish with AI",
                                icon = Icons.Rounded.AutoAwesome,
                                isLoading = isLoading,
                                onClick = viewModel::draftSongPromptWithGemini,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }

                VocalWizardStep.ARTWORK_PROMPT -> item {
                    StudioCard {
                        val defaultArt = MusicPackageFormatter.defaultArtworkPrompt(
                            state.title,
                            if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre,
                            state.mood,
                            isInstrumental = false
                        )
                        Text(
                            "1:1 square album cover concept prompt — clean visuals with no baked-in text or watermarks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.artworkPrompt.ifBlank { defaultArt },
                            onValueChange = viewModel::updateSongArtworkPrompt,
                            label = { Text("Album Artwork Prompt (editable)") },
                            minLines = 5,
                            maxLines = 10,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { copyText(state.artworkPrompt.ifBlank { defaultArt }, "Artwork prompt") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }
                            StudioGradientButton(
                                text = "Generate with AI",
                                icon = Icons.Rounded.AutoAwesome,
                                isLoading = isLoading,
                                onClick = viewModel::draftSongArtworkPromptWithGemini,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }

                VocalWizardStep.REVIEW -> {
                    item {
                        StudioCard {
                            Text("Review Your Selections", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            ReviewSummaryRow("Title", state.title.ifBlank { "Untitled Vocal Song" }) {
                                viewModel.setVocalStep(VocalWizardStep.IDEA_TITLE)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewSummaryRow(
                                "Style & Tempo",
                                "${if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre} · ${state.mood} · ${state.tempoBpm} BPM · ${MusicPackageFormatter.formatDurationLabel(state.durationSeconds)}"
                            ) { viewModel.setVocalStep(VocalWizardStep.STYLE_TEMPO) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewSummaryRow(
                                "Voice & Language",
                                "${state.voice.label} · ${state.language}${if (state.allowMixedLanguage) " (mixed ok)" else ""}"
                            ) { viewModel.setVocalStep(VocalWizardStep.VOICE_LANGUAGE) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewSummaryRow(
                                "Lyrics",
                                if (state.lyrics.isBlank()) "Not written yet" else "${state.lyrics.lines().size} lines ready"
                            ) { viewModel.setVocalStep(VocalWizardStep.LYRICS) }
                        }
                    }

                    item {
                        PackagePreviewCard(
                            title = "Complete Vocal Song Package",
                            packageText = packageText,
                            onCopyAll = { copyText(packageText, "Complete vocal song package") },
                            onExportTxt = { exportLauncher.launch(MusicPackageFormatter.safeFileName(state.title, "vocal")) }
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioGradientButton(
                                text = "Save Project to Library",
                                icon = Icons.Rounded.Save,
                                onClick = { viewModel.saveVocalPackageToLibrary(onOpenProject) },
                                modifier = Modifier.testTag("create_song_save_button")
                            )
                            OutlinedButton(
                                onClick = viewModel::resetVocalWizard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start New Vocal Song")
                            }
                        }
                    }
                }
            }
        }

        WizardNavigationBar(
            canGoBack = state.currentStep.ordinal > 0,
            isLastStep = state.currentStep == VocalWizardStep.REVIEW,
            continueLabel = if (state.currentStep == VocalWizardStep.ARTWORK_PROMPT) "Review Package" else "Continue",
            onPrevious = viewModel::previousVocalStep,
            onContinue = viewModel::nextVocalStep
        )
    }
}

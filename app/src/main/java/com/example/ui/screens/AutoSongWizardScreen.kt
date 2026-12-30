package com.example.ui.screens

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MusicPackageFormatter
import com.example.ui.components.StatusBanner
import com.example.ui.theme.StudioEmerald
import com.example.viewmodel.AutoSongWizardStep
import com.example.viewmodel.AutoSongWizardUiState
import com.example.viewmodel.AutoSongWizardViewModel
import com.example.viewmodel.StudioAsyncState
import kotlinx.coroutines.launch

@Composable
fun AutoSongWizardScreen(
    state: AutoSongWizardUiState,
    viewModel: AutoSongWizardViewModel,
    onOpenProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showResetDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportPackage(uri)
    }

    val stepLabels = remember { AutoSongWizardStep.entries.map { it.label } }
    val packageText = remember(state) { state.buildFinalPackage() }
    val isLoading = state.asyncState is StudioAsyncState.Loading

    fun copyToClipboard(text: String, label: String, confirmMsg: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            viewModel.notifyMessage(confirmMsg)
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Start a new song?") },
            text = { Text("This clears the current wizard draft and returns to Step 1 so you can generate 3 fresh ideas.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetWizard()
                    }
                ) { Text("Start New") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Keep Draft") }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            WizardProgressHeader(
                workflowTitle = "SONG WIZARD",
                stepLabels = stepLabels,
                currentIndex = state.currentStep.ordinal,
                currentSubtitle = state.currentStep.subtitle,
                onJumpToStep = { idx ->
                    AutoSongWizardStep.entries.getOrNull(idx)?.let(viewModel::jumpToStep)
                },
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { showResetDialog = true },
                modifier = Modifier
                    .padding(top = 8.dp, end = 6.dp)
                    .testTag("wizard_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Start new song draft",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Compact persistent pill showing the locked-in idea on Steps 2–7
        if (state.currentStep != AutoSongWizardStep.IDEAS && state.effectiveTitle.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StudioEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = state.effectiveTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AUTO-SAVED",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioEmerald
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val async = state.asyncState) {
                is StudioAsyncState.Error -> item {
                    StatusBanner(
                        message = async.message,
                        isError = true,
                        onDismiss = viewModel::clearStatus
                    )
                }
                is StudioAsyncState.Success -> item {
                    StatusBanner(
                        message = async.message,
                        isError = false,
                        onDismiss = viewModel::clearStatus
                    )
                }
                else -> Unit
            }

            item {
                AnimatedContent(
                    targetState = state.currentStep,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "wizard_step_transition"
                ) { step ->
                    when (step) {
                        AutoSongWizardStep.IDEAS -> WizardStep1Ideas(
                            state = state,
                            onGenerateIdeas = { viewModel.generateThreeIdeas(isRegenerate = false) },
                            onGenerateAgain = { viewModel.generateThreeIdeas(isRegenerate = true) },
                            onSelectIdea = viewModel::selectIdea,
                            onToggleAdvanced = viewModel::toggleAdvancedMode,
                            onCustomTitleChange = viewModel::updateCustomTitle,
                            onCustomStoryChange = viewModel::updateCustomStory
                        )
                        AutoSongWizardStep.GENRE -> WizardStep2Genre(
                            state = state,
                            onGenreSelected = viewModel::updateGenre,
                            onSubgenreChanged = viewModel::updateSubgenre
                        )
                        AutoSongWizardStep.MOOD_TEMPO -> WizardStep3MoodTempo(
                            state = state,
                            onMoodSelected = viewModel::updateMood,
                            onTempoChanged = viewModel::updateTempoBpm,
                            onDurationSelected = viewModel::updateDurationSeconds
                        )
                        AutoSongWizardStep.VOCAL -> WizardStep4Vocal(
                            state = state,
                            onSelectVocal = viewModel::updateVocalChoice
                        )
                        AutoSongWizardStep.LANGUAGE -> WizardStep5Language(
                            state = state,
                            onSelectLanguage = viewModel::updateLanguage,
                            onCustomLanguageChanged = viewModel::updateCustomLanguage,
                            onToggleMixed = viewModel::toggleMixedLanguage,
                            onToggleInstrument = viewModel::toggleInstrument
                        )
                        AutoSongWizardStep.LYRICS -> WizardStep6Lyrics(
                            state = state,
                            isLoading = isLoading,
                            onLyricsChanged = viewModel::updateLyrics,
                            onInsertTag = viewModel::insertSectionTag,
                            onGenerateLyrics = viewModel::generateFullLyrics,
                            onRegenerateSection = viewModel::regenerateSection,
                            onToggleInstrument = viewModel::toggleInstrument,
                            onArrangementChanged = viewModel::updateArrangementNotes,
                            onCopyLyrics = {
                                if (state.lyrics.isNotBlank()) {
                                    copyToClipboard(state.lyrics, "Lyrics", "Lyrics copied to clipboard.")
                                }
                            }
                        )
                        AutoSongWizardStep.MUSIC_PROMPT -> WizardStep7MusicPrompt(
                            state = state,
                            isLoading = isLoading,
                            onPromptChanged = viewModel::updateMusicPrompt,
                            onBuildLocal = viewModel::buildLocalMusicPrompt,
                            onPolishWithAi = viewModel::polishMusicPromptWithAi,
                            onCopyPrompt = {
                                if (state.musicPrompt.isNotBlank()) {
                                    copyToClipboard(state.musicPrompt, "Music Prompt", "Music prompt copied.")
                                }
                            }
                        )
                        AutoSongWizardStep.ARTWORK_REVIEW -> WizardStep8ArtworkReview(
                            state = state,
                            packageText = packageText,
                            isLoading = isLoading,
                            onArtworkPromptChanged = viewModel::updateArtworkPrompt,
                            onBuildLocalArtPrompt = viewModel::buildLocalArtworkPrompt,
                            onGenerateAiArtPrompt = viewModel::generateArtworkPromptWithAi,
                            onJumpToStep = viewModel::jumpToStep,
                            onSave = { viewModel.saveToLibrary(onOpenProject) },
                            onCopyAll = {
                                copyToClipboard(packageText, "Song Package", "Complete song package copied!")
                            },
                            onExportTxt = {
                                exportLauncher.launch(
                                    MusicPackageFormatter.safeFileName(state.effectiveTitle, "song_package")
                                )
                            },
                            onStartNew = { showResetDialog = true }
                        )
                    }
                }
            }
        }

        // Sticky navigation bar on EVERY step (Previous + Continue)
        WizardNavigationBar(
            canGoBack = state.currentStep.ordinal > 0,
            isLastStep = state.currentStep == AutoSongWizardStep.ARTWORK_REVIEW,
            canContinue = state.canContinue && !isLoading,
            continueLabel = when {
                state.currentStep == AutoSongWizardStep.IDEAS && !state.canContinue -> "Select an Idea"
                state.currentStep == AutoSongWizardStep.MUSIC_PROMPT -> "Review Package"
                else -> "Continue"
            },
            onPrevious = viewModel::goPrevious,
            onContinue = viewModel::goNext
        )
    }
}

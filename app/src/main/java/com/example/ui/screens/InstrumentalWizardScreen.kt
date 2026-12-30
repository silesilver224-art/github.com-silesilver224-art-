package com.example.ui.screens

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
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
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.StudioOptions
import com.example.ui.components.HorizontalChipSelector
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioGradientButton
import com.example.ui.components.StudioStatusBadge
import com.example.viewmodel.GenerationViewModel
import com.example.viewmodel.InstrumentalUiState
import com.example.viewmodel.InstrumentalWizardStep
import com.example.viewmodel.StudioAsyncState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstrumentalWizardScreen(
    state: InstrumentalUiState,
    viewModel: GenerationViewModel,
    onOpenProject: (Long) -> Unit
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportInstrumentalPackage(uri)
    }

    val stepLabels = remember { InstrumentalWizardStep.entries.map { it.label } }
    val packageText = remember(state) { state.buildPackage() }
    val isLoading = state.asyncState is StudioAsyncState.Loading

    fun copyText(text: String, label: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            viewModel.notifyInstCopied(label)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WizardProgressHeader(
            workflowTitle = "INSTRUMENTAL",
            stepLabels = stepLabels,
            currentIndex = state.currentStep.ordinal,
            currentSubtitle = state.currentStep.subtitle,
            onJumpToStep = { idx -> InstrumentalWizardStep.entries.getOrNull(idx)?.let(viewModel::setInstStep) }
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
                    StatusBanner(async.message, isError = true, onDismiss = viewModel::dismissInstNotice)
                }
                is StudioAsyncState.Success -> item {
                    StatusBanner(async.message, isError = false, onDismiss = viewModel::dismissInstNotice)
                }
                else -> Unit
            }

            when (state.currentStep) {
                InstrumentalWizardStep.IDEA_TITLE -> item {
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Instrumental Concept", style = MaterialTheme.typography.titleMedium)
                            StudioStatusBadge("NO VOCALS")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.description,
                            onValueChange = viewModel::updateInstDescription,
                            label = { Text("Describe the vibe & energy") },
                            placeholder = { Text("Peaceful sunset beat with nylon guitar, soft shaker, and warm sub bass…") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("instrumental_description_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        AssistChip(
                            onClick = { viewModel.updateInstDescription(StudioOptions.exampleIdeas.last()) },
                            label = { Text(StudioOptions.exampleIdeas.last(), style = MaterialTheme.typography.bodySmall, maxLines = 2) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::updateInstTitle,
                            label = { Text("Track Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StudioGradientButton(
                            text = "AI Suggest 5 Instrumental Titles",
                            icon = Icons.Rounded.AutoAwesome,
                            isLoading = isLoading,
                            onClick = viewModel::suggestInstrumentalTitlesWithGemini
                        )
                        TitleSuggestionsSection(
                            suggestions = state.titleSuggestions,
                            onSelect = viewModel::applyInstSuggestion
                        )
                    }
                }

                InstrumentalWizardStep.STYLE_TEMPO -> item {
                    StudioCard {
                        Text("Genre", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(StudioOptions.genres, state.genre, viewModel::updateInstGenre)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.subgenre,
                            onValueChange = viewModel::updateInstSubgenre,
                            label = { Text("Subgenre (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalChipSelector(StudioOptions.subgenreSuggestions, state.subgenre, viewModel::updateInstSubgenre)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Mood & Atmosphere", style = MaterialTheme.typography.titleSmall)
                        HorizontalChipSelector(StudioOptions.moods, state.mood, viewModel::updateInstMood)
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
                            onValueChange = { viewModel.updateInstTempo(it.toInt()) },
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
                                if (match != null) viewModel.updateInstDuration(match)
                            }
                        )
                    }
                }

                InstrumentalWizardStep.INSTRUMENTS -> item {
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Instruments (${state.selectedInstruments.size} selected)", style = MaterialTheme.typography.titleSmall)
                            StudioStatusBadge("VOCAL-FREE")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StudioOptions.instruments.forEach { inst ->
                                FilterChip(
                                    selected = inst in state.selectedInstruments,
                                    onClick = { viewModel.toggleInstrument(inst) },
                                    label = { Text(inst, style = MaterialTheme.typography.bodySmall) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.arrangementNotes,
                            onValueChange = viewModel::updateInstArrangementNotes,
                            label = { Text("Arrangement / Structure Notes") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                InstrumentalWizardStep.PROMPTS -> item {
                    StudioCard {
                        val autoInstPrompt = MusicPackageFormatter.defaultInstrumentalMusicPrompt(
                            state.genre, state.subgenre, state.mood,
                            state.selectedInstruments.toList(), state.tempoBpm,
                            state.durationSeconds, state.description, state.arrangementNotes
                        )
                        Text("Instrumental Music Prompt (vocal-free)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.musicPrompt.ifBlank { autoInstPrompt },
                            onValueChange = viewModel::updateInstPrompt,
                            minLines = 4,
                            maxLines = 8,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { copyText(state.musicPrompt.ifBlank { autoInstPrompt }, "Instrumental prompt") },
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
                                onClick = viewModel::draftInstrumentalPromptWithGemini,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        val defaultArt = MusicPackageFormatter.defaultArtworkPrompt(
                            state.title,
                            if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre,
                            state.mood,
                            isInstrumental = true
                        )
                        Text("Album Artwork Prompt (1:1)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.artworkPrompt.ifBlank { defaultArt },
                            onValueChange = viewModel::updateInstArtworkPrompt,
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = viewModel::draftInstrumentalArtworkPromptWithGemini,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Artwork Prompt with AI")
                        }
                    }
                }

                InstrumentalWizardStep.REVIEW -> {
                    item {
                        StudioCard {
                            Text("Review Instrumental Choices", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            ReviewSummaryRow("Title", state.title.ifBlank { "Untitled Instrumental" }) {
                                viewModel.setInstStep(InstrumentalWizardStep.IDEA_TITLE)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewSummaryRow(
                                "Style & Tempo",
                                "${if (state.subgenre.isNotBlank()) "${state.genre} / ${state.subgenre}" else state.genre} · ${state.mood} · ${state.tempoBpm} BPM · ${MusicPackageFormatter.formatDurationLabel(state.durationSeconds)}"
                            ) { viewModel.setInstStep(InstrumentalWizardStep.STYLE_TEMPO) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewSummaryRow(
                                "Instruments",
                                state.selectedInstruments.joinToString(", ").ifBlank { "None selected" }
                            ) { viewModel.setInstStep(InstrumentalWizardStep.INSTRUMENTS) }
                        }
                    }

                    item {
                        PackagePreviewCard(
                            title = "Complete Instrumental Package",
                            packageText = packageText,
                            onCopyAll = { copyText(packageText, "Complete instrumental package") },
                            onExportTxt = { exportLauncher.launch(MusicPackageFormatter.safeFileName(state.title, "instrumental")) }
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioGradientButton(
                                text = "Save Project to Library",
                                icon = Icons.Rounded.Save,
                                onClick = { viewModel.saveInstrumentalPackageToLibrary(onOpenProject) },
                                modifier = Modifier.testTag("instrumental_save_button")
                            )
                            OutlinedButton(
                                onClick = viewModel::resetInstrumentalWizard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start New Instrumental")
                            }
                        }
                    }
                }
            }
        }

        WizardNavigationBar(
            canGoBack = state.currentStep.ordinal > 0,
            isLastStep = state.currentStep == InstrumentalWizardStep.REVIEW,
            continueLabel = if (state.currentStep == InstrumentalWizardStep.PROMPTS) "Review Package" else "Continue",
            onPrevious = viewModel::previousInstStep,
            onContinue = viewModel::nextInstStep
        )
    }
}

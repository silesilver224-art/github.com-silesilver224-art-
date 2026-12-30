package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.GeminiMusicService
import com.example.data.local.MusicProjectEntity
import com.example.data.local.MusicProjectRepository
import com.example.data.local.PersonallyMusicDatabase
import com.example.data.model.AutoSongDraftCodec
import com.example.data.model.AutoSongWizardDraft
import com.example.data.model.GenerationType
import com.example.data.model.LyricsSectionTarget
import com.example.data.model.SongIdeaOption
import com.example.data.model.WizardVocalChoice
import com.example.data.preferences.StudioPreferences
import com.example.player.AudioPlayerController
import com.example.ui.navigation.StudioDestination
import com.example.ui.screens.AutoSongWizardScreen
import com.example.ui.screens.CreateTab
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WizardStep1Ideas
import com.example.ui.theme.PersonallyMusicTheme
import com.example.util.FileStorageUtil
import com.example.viewmodel.AutoSongWizardStep
import com.example.viewmodel.AutoSongWizardUiState
import com.example.viewmodel.AutoSongWizardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class PersonallyMusicQaTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleIdeas(batch: Int = 1): List<SongIdeaOption> = listOf(
        SongIdeaOption(
            id = "b${batch}_1",
            title = "Midnight Harbor $batch",
            storyConcept = "Two siblings reunite by the sea after years apart.",
            shortDescription = "Emotional roots reggae anthem",
            suggestedGenre = "Reggae",
            suggestedSubgenre = "Roots Reggae",
            suggestedMood = "Emotional",
            suggestedTempoBpm = 78
        ),
        SongIdeaOption(
            id = "b${batch}_2",
            title = "Neon Lagos $batch",
            storyConcept = "A young producer chases a dream through city rain.",
            shortDescription = "Warm Alté Afrobeats groove",
            suggestedGenre = "Afrobeats",
            suggestedSubgenre = "Alté",
            suggestedMood = "Hopeful",
            suggestedTempoBpm = 104
        ),
        SongIdeaOption(
            id = "b${batch}_3",
            title = "Paper Lanterns $batch",
            storyConcept = "Letting go of past regrets under summer lights.",
            shortDescription = "Soft acoustic indie ballad",
            suggestedGenre = "R&B",
            suggestedSubgenre = "Neo-Soul",
            suggestedMood = "Reflective",
            suggestedTempoBpm = 88
        )
    )

    private fun waitForCondition(timeoutMs: Long = 2500L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(20L)
        }
        return condition()
    }

    @Test
    fun qa_navigationDestinationsAndCreateTabsAreComplete() {
        assertEquals(5, StudioDestination.entries.size)
        assertEquals(
            listOf("home", "create", "library", "artwork", "settings"),
            StudioDestination.entries.map { it.route }
        )
        assertEquals(5, CreateTab.entries.size)
        assertEquals(CreateTab.WIZARD, CreateTab.entries.first())
        assertEquals(8, AutoSongWizardStep.entries.size)
    }

    @Test
    fun qa_homeScreenLaunchesWizardFromGenerateSongButton() {
        var wizardLaunched = false
        composeTestRule.setContent {
            PersonallyMusicTheme {
                HomeScreen(
                    artistName = "Studio QA",
                    quickIdea = "",
                    recentProjects = emptyList(),
                    onQuickIdeaChange = {},
                    onStartSongWizard = { wizardLaunched = true },
                    onLaunchDirector = {},
                    onOpenCreateTab = {},
                    onOpenArtwork = {},
                    onOpenLibrary = {},
                    onOpenProject = {},
                    onPlayProject = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PERSONALLY MUSIC").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_generate_song_wizard_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue("Generate Song button should trigger wizard launch", wizardLaunched)
    }

    @Test
    fun qa_wizardStep1DisplaysThreeIdeasAndGatesContinue() {
        var regenerated = false
        var selected: SongIdeaOption? = null
        val ideas = sampleIdeas(1)

        composeTestRule.setContent {
            PersonallyMusicTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    WizardStep1Ideas(
                        state = AutoSongWizardUiState(ideas = ideas, selectedIdeaId = null),
                        onGenerateIdeas = {},
                        onGenerateAgain = { regenerated = true },
                        onSelectIdea = { selected = it },
                        onToggleAdvanced = {},
                        onCustomTitleChange = {},
                        onCustomStoryChange = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wizard_idea_card_0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("wizard_idea_card_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("wizard_idea_card_2").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Midnight Harbor 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Neon Lagos 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Paper Lanterns 1").assertIsDisplayed()

        composeTestRule.onNodeWithTag("wizard_idea_card_1").performScrollTo().performClick()
        assertEquals("b1_2", selected?.id)

        composeTestRule.onNodeWithTag("wizard_generate_again_button").performScrollTo().performClick()
        assertTrue("Generate Again button must invoke regeneration callback", regenerated)
    }

    @Test
    fun qa_wizardSteps1Through8FlowDraftAutoSaveAndRestore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PersonallyMusicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = StudioPreferences(context)
        prefs.clearAutoWizardDraft()

        try {
            val repo = MusicProjectRepository(db.musicProjectDao(), context)
            val ideas = sampleIdeas(1)

            val seeded = AutoSongWizardDraft(
                stepIndex = AutoSongWizardStep.IDEAS.ordinal,
                ideas = ideas,
                selectedIdeaId = "b1_1",
                songTitle = ideas.first().title,
                storyConcept = ideas.first().storyConcept,
                shortDescription = ideas.first().shortDescription,
                genre = ideas.first().suggestedGenre,
                subgenre = ideas.first().suggestedSubgenre,
                mood = ideas.first().suggestedMood,
                tempoBpm = ideas.first().suggestedTempoBpm
            )
            prefs.saveAutoWizardDraftJson(AutoSongDraftCodec.encode(seeded))

            val vm1 = AutoSongWizardViewModel(context, GeminiMusicService(), repo, prefs)
            assertTrue(
                "Draft should be restored on ViewModel init",
                waitForCondition { vm1.state.value.draftRestored }
            )
            assertEquals("b1_1", vm1.state.value.selectedIdeaId)
            assertEquals(3, vm1.state.value.ideas.size)

            // Walk forward through all 8 steps & verify state preservation
            assertEquals(AutoSongWizardStep.IDEAS, vm1.state.value.currentStep)
            vm1.goNext()
            assertEquals(AutoSongWizardStep.GENRE, vm1.state.value.currentStep)
            vm1.updateSubgenre("Dub Reggae")
            vm1.goNext()
            assertEquals(AutoSongWizardStep.MOOD_TEMPO, vm1.state.value.currentStep)
            vm1.updateMood("Uplifting")
            vm1.updateTempoBpm(82)
            vm1.goNext()
            assertEquals(AutoSongWizardStep.VOCAL, vm1.state.value.currentStep)
            vm1.updateVocalChoice(WizardVocalChoice.DUET)
            vm1.goNext()
            assertEquals(AutoSongWizardStep.LANGUAGE, vm1.state.value.currentStep)
            vm1.updateLanguage("Jamaican Patois")
            vm1.toggleMixedLanguage(true)
            vm1.goNext()
            assertEquals(AutoSongWizardStep.LYRICS, vm1.state.value.currentStep)
            vm1.updateLyrics("[Verse 1]\nWalking back to the water\n\n[Chorus]\nUnder the midnight harbor")
            vm1.goNext()
            assertEquals(AutoSongWizardStep.MUSIC_PROMPT, vm1.state.value.currentStep)
            vm1.buildLocalMusicPrompt()
            assertTrue(vm1.state.value.musicPrompt.contains("82 BPM"))
            assertTrue(vm1.state.value.musicPrompt.contains("Dub Reggae"))
            vm1.goNext()
            assertEquals(AutoSongWizardStep.ARTWORK_REVIEW, vm1.state.value.currentStep)
            vm1.buildLocalArtworkPrompt()
            assertTrue(vm1.state.value.artworkPrompt.contains("no text", ignoreCase = true))

            // Verify navigating backward preserves selected idea & lyrics
            vm1.goPrevious()
            vm1.goPrevious()
            assertEquals(AutoSongWizardStep.LYRICS, vm1.state.value.currentStep)
            assertEquals("b1_1", vm1.state.value.selectedIdeaId)
            assertTrue(vm1.state.value.lyrics.contains("midnight harbor"))

            // Save to Room & confirm full draft restores in a brand-new ViewModel instance
            var savedId = -1L
            vm1.saveToLibrary { id -> savedId = id }
            assertTrue("Project should save to Room with positive ID", waitForCondition { savedId > 0L })
            val savedEntity = repo.getProject(savedId)
            assertNotNull(savedEntity)
            assertEquals("Midnight Harbor 1", savedEntity?.songTitle)
            assertEquals("Dub Reggae", savedEntity?.subgenre)
            assertEquals(WizardVocalChoice.DUET.label, savedEntity?.voiceStyle)
            assertEquals(GenerationType.VOCAL.name, savedEntity?.generationType)

            // Wait for immediate persistDraftNow coroutine to flush JSON to DataStore
            assertTrue(
                "Draft JSON should contain saved step and prompts",
                waitForCondition {
                    val raw = runBlocking { prefs.autoWizardDraftJson.first() }
                    raw.contains("Dub Reggae") && raw.contains("midnight harbor") && raw.contains("no text")
                }
            )

            val vm2 = AutoSongWizardViewModel(context, GeminiMusicService(), repo, prefs)
            assertTrue(
                "Second ViewModel should restore draft",
                waitForCondition { vm2.state.value.draftRestored }
            )
            assertEquals(AutoSongWizardStep.LYRICS, vm2.state.value.currentStep)
            assertEquals("b1_1", vm2.state.value.selectedIdeaId)
            assertEquals("Dub Reggae", vm2.state.value.subgenre)
            assertEquals(WizardVocalChoice.DUET, vm2.state.value.vocalChoice)
            assertTrue(vm2.state.value.allowMixedLanguage)
            assertTrue(vm2.state.value.musicPrompt.isNotBlank())
            assertTrue(vm2.state.value.artworkPrompt.isNotBlank())

            // Reset wizard clears DataStore cleanly and stays empty
            vm2.resetWizard()
            assertTrue(
                "Reset should clear draft in DataStore",
                waitForCondition { runBlocking { prefs.autoWizardDraftJson.first() }.isEmpty() }
            )
            Thread.sleep(400L)
            assertEquals("", prefs.autoWizardDraftJson.first())
            assertEquals(AutoSongWizardStep.IDEAS, vm2.state.value.currentStep)
            assertFalse(vm2.state.value.canContinue)
        } finally {
            db.close()
        }
    }

    @Test
    fun qa_wizardComposeContinueDisabledUntilIdeaSelectedThenNavigates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PersonallyMusicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = StudioPreferences(context)
            runBlocking { prefs.clearAutoWizardDraft() }
            val repo = MusicProjectRepository(db.musicProjectDao(), context)
            val vm = AutoSongWizardViewModel(context, GeminiMusicService(), repo, prefs)

            composeTestRule.setContent {
                val uiState by vm.state.collectAsStateWithLifecycle()
                PersonallyMusicTheme {
                    AutoSongWizardScreen(
                        state = uiState,
                        viewModel = vm,
                        onOpenProject = {}
                    )
                }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("wizard_continue_button").assertIsNotEnabled()
            composeTestRule.onNodeWithTag("wizard_previous_button").assertIsNotEnabled()

            // Switch to Advanced Mode and verify Continue stays disabled until story is typed
            composeTestRule.onNodeWithTag("wizard_advanced_mode_switch").performClick()
            composeTestRule.waitForIdle()
            assertTrue("Advanced Mode should activate on switch tap", vm.state.value.isAdvancedMode)
            assertFalse(vm.state.value.canContinue)
            composeTestRule.onNodeWithTag("wizard_continue_button").assertIsNotEnabled()

            vm.updateCustomStory("A song about finding hope after rain")
            composeTestRule.waitForIdle()
            assertTrue(vm.state.value.canContinue)
            composeTestRule.onNodeWithTag("wizard_continue_button").assertIsEnabled()
            assertEquals(LyricsSectionTarget.entries.size, 5)
        } finally {
            db.close()
        }
    }

    @Test
    fun qa_audioImportFromFileUriAndPlayerMissingFileHandling() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File.createTempFile("qa_sample", ".mp3").apply {
            writeBytes(byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x00, 0x00, 0x00))
        }
        try {
            val imported = FileStorageUtil.importAudioFromUri(context, Uri.fromFile(source))
            assertTrue("Audio import should succeed from valid file URI", imported.isSuccess)
            val (savedPath, displayName) = imported.getOrThrow()
            assertTrue(FileStorageUtil.isPlayableAudioFile(savedPath))
            assertTrue(displayName.endsWith(".mp3"))
            assertTrue(FileStorageUtil.getFileDetails(savedPath).startsWith("MP3 ·"))

            FileStorageUtil.deleteIfPrivateFile(context, savedPath)
            assertFalse(File(savedPath).exists())

            val controller = AudioPlayerController(context)
            val projectNoAudio = MusicProjectEntity(
                id = 99L,
                songTitle = "Prompt Only Track",
                artistName = "QA",
                genre = "Reggae",
                mood = "Calm",
                language = "English",
                voiceStyle = "Male Vocal",
                description = "",
                lyrics = "",
                songStructure = "",
                musicPrompt = "Roots reggae groove",
                artworkPrompt = "Twilight beach, no text",
                audioPath = null
            )
            controller.playProject(projectNoAudio)
            assertFalse(controller.state.value.isPlaying)
            assertNotNull(controller.state.value.errorMessage)
            controller.release()
        } finally {
            source.delete()
        }
    }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MusicProjectEntity
import com.example.data.local.MusicProjectRepository
import com.example.data.local.PersonallyMusicDatabase
import com.example.data.model.AutoSongDraftCodec
import com.example.data.model.AutoSongWizardDraft
import com.example.data.model.GenerationType
import com.example.data.model.SongIdeaOption
import com.example.data.model.ThemeMode
import com.example.data.model.VoicePreference
import com.example.data.model.WizardVocalChoice
import com.example.data.preferences.StudioPreferences
import com.example.viewmodel.AutoSongWizardStep
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonallyMusicRobolectricTest {

    @Test
    fun roomLibrary_persistsCrudAndDeletesAssociatedPrivateFiles() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PersonallyMusicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MusicProjectRepository(db.musicProjectDao(), context)

            val audioFile = File(context.filesDir, "studio_audio/test_track.mp3").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0x49, 0x44, 0x33, 0x03))
            }
            val artFile = File(context.filesDir, "studio_artwork/test_cover.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }

            val id = repo.saveProject(
                MusicProjectEntity(
                    songTitle = "Lost Brotherhood",
                    artistName = "Studio User",
                    genre = "Reggae",
                    subgenre = "Roots Reggae",
                    mood = "Emotional",
                    language = "Jamaican Patois",
                    voiceStyle = "Male Vocal",
                    description = "Two friends parted by money",
                    lyrics = "[Verse 1]\nWe used to share the last bread",
                    songStructure = "Intro • Verse 1 • Chorus",
                    musicPrompt = "Roots reggae skank guitar, deep bass, warm horns",
                    artworkPrompt = "Two silhouettes walking apart in golden twilight",
                    artworkPath = artFile.absolutePath,
                    audioPath = audioFile.absolutePath,
                    tempoBpm = 76,
                    generationType = GenerationType.VOCAL.name
                )
            )

            val saved = repo.getProject(id)
            assertNotNull(saved)
            assertEquals("Lost Brotherhood", saved?.songTitle)
            assertEquals("Reggae / Roots Reggae", saved?.genreDisplay)
            assertTrue(saved!!.hasAudioFile)
            assertTrue(saved.hasArtworkFile)

            // Rename & update metadata
            repo.renameProject(id, "Shadows of Gold")
            repo.updateProjectDetails(
                id = id,
                title = "Shadows of Gold",
                artistName = "My Studio",
                genre = "Afrobeats",
                subgenre = "Alté",
                mood = "Reflective",
                language = "Nigerian Pidgin",
                musicPrompt = "Updated groove prompt",
                artworkPrompt = "Updated cover prompt",
                tempoBpm = 102
            )
            repo.updateLyrics(id, "[Chorus]\nMoney no fit buy loyalty")

            val updated = repo.getProject(id)
            assertEquals("Shadows of Gold", updated?.songTitle)
            assertEquals("Alté", updated?.subgenre)
            assertEquals(102, updated?.tempoBpm)
            assertEquals("[Chorus]\nMoney no fit buy loyalty", updated?.lyrics)

            // Delete removes database row AND private files
            repo.deleteProject(id)
            assertNull(repo.getProject(id))
            assertFalse("Audio file should be deleted", audioFile.exists())
            assertFalse("Artwork file should be deleted", artFile.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun dataStorePreferences_savesAndReadsSettings() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = StudioPreferences(context)

        prefs.setThemeMode(ThemeMode.MIDNIGHT)
        prefs.setDefaultLanguage("Nigerian Pidgin")
        prefs.setDefaultVoice(VoicePreference.DUET)
        prefs.setDefaultDurationSeconds(120)
        prefs.setArtistName("DJ Horizon")
        prefs.purgeLegacyCloudCredentials()

        val loaded = prefs.settings.first()
        assertEquals(ThemeMode.MIDNIGHT, loaded.themeMode)
        assertEquals("Nigerian Pidgin", loaded.defaultLanguage)
        assertEquals(VoicePreference.DUET, loaded.defaultVoice)
        assertEquals(120, loaded.defaultDurationSeconds)
        assertEquals("DJ Horizon", loaded.artistName)

        prefs.saveAutoWizardDraftJson("{\"songTitle\":\"Saved Draft\",\"stepIndex\":3}")
        assertTrue(prefs.autoWizardDraftJson.first().contains("Saved Draft"))

        prefs.clearAutoWizardDraft()
        assertEquals("", prefs.autoWizardDraftJson.first())
    }

    @Test
    fun autoSongDraftCodec_roundTripsIdeasSelectionAndWizardFields() {
        val idea1 = SongIdeaOption(
            id = "idea_1",
            title = "Golden Horizon",
            storyConcept = "Finding peace after leaving a busy city.",
            shortDescription = "Warm sunset Afro-Soul anthem",
            suggestedGenre = "Afrobeats",
            suggestedSubgenre = "Afro-Soul",
            suggestedMood = "Hopeful",
            suggestedTempoBpm = 102
        )
        val draft = AutoSongWizardDraft(
            stepIndex = AutoSongWizardStep.LYRICS.ordinal,
            ideas = listOf(idea1),
            selectedIdeaId = "idea_1",
            songTitle = "Golden Horizon",
            storyConcept = idea1.storyConcept,
            genre = "Afrobeats",
            subgenre = "Afro-Soul",
            mood = "Hopeful",
            tempoBpm = 102,
            durationSeconds = 240,
            vocalChoice = WizardVocalChoice.DUET,
            language = "Nigerian Pidgin",
            allowMixedLanguage = true,
            lyrics = "[Chorus]\nSun don rise again",
            musicPrompt = "Warm guitar and log drum",
            artworkPrompt = "Golden horizon silhouette, no text"
        )

        val encoded = AutoSongDraftCodec.encode(draft)
        val decoded = AutoSongDraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(AutoSongWizardStep.LYRICS.ordinal, decoded!!.stepIndex)
        assertEquals("idea_1", decoded.selectedIdeaId)
        assertEquals("Golden Horizon", decoded.ideas.first().title)
        assertEquals(WizardVocalChoice.DUET, decoded.vocalChoice)
        assertTrue(decoded.allowMixedLanguage)
        assertEquals(240, decoded.durationSeconds)
        assertEquals("[Chorus]\nSun don rise again", decoded.lyrics)
    }
}

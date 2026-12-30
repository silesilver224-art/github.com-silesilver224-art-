package com.example

import com.example.data.local.MusicProjectEntity
import com.example.data.model.GenerationType
import com.example.data.model.LyricsSectionHelper
import com.example.data.model.MusicPackageFormatter
import com.example.data.model.SongBlueprint
import com.example.data.model.SongIdeaOption
import com.example.data.model.VoicePreference
import com.example.data.model.WizardVocalChoice
import com.example.data.sync.CloudProjectMapper
import com.example.data.sync.CloudSyncAvailability
import com.example.data.sync.LocalOnlyProjectSyncAdapter
import com.example.player.AudioPlayerController
import com.example.util.FileStorageUtil
import com.example.viewmodel.AutoSongWizardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MusicStudioUnitTest {

    @Test
    fun musicPackageFormatter_buildsCompleteVocalPackage() {
        val pkg = MusicPackageFormatter.buildVocalPackage(
            title = "Two Roads Home",
            idea = "Two friends drifting apart over money",
            genre = "Reggae",
            subgenre = "Roots Reggae",
            mood = "Emotional",
            voiceStyle = VoicePreference.DUET.label,
            language = "Jamaican Patois",
            allowMixedLanguage = true,
            tempoBpm = 78,
            durationSeconds = 180,
            songStructure = "Intro • Verse 1 • Chorus • Bridge • Outro",
            lyrics = "[Chorus]\nWe used to share the same sky",
            musicPrompt = "",
            artworkPrompt = ""
        )

        assertTrue(pkg.contains("VOCAL SONG PACKAGE"))
        assertTrue(pkg.contains("Title: Two Roads Home"))
        assertTrue(pkg.contains("Genre: Reggae / Roots Reggae"))
        assertTrue(pkg.contains("Voice: ${VoicePreference.DUET.label}"))
        assertTrue(pkg.contains("mixed-language hooks allowed"))
        assertTrue(pkg.contains("Tempo: 78 BPM"))
        assertTrue(pkg.contains("Target Duration: 3 min (180s)"))
        assertTrue(pkg.contains("[Chorus]"))
        assertTrue(pkg.contains("We used to share the same sky"))
        assertTrue(pkg.contains("no text, no watermark"))
    }

    @Test
    fun musicPackageFormatter_instrumentalPackageEnforcesNoVocalsClause() {
        val pkg = MusicPackageFormatter.buildInstrumentalPackage(
            title = "Midnight Rain",
            description = "Warm study beat for late night focus",
            genre = "Lo-Fi",
            subgenre = "Chillhop",
            mood = "Peaceful",
            instruments = listOf("Rhodes Piano", "Warm Sub Bass", "Brush Drums"),
            tempoBpm = 84,
            durationSeconds = 120,
            arrangementNotes = "Slow intro, gentle groove, soft fade out",
            musicPrompt = "Mellow Rhodes chords over vinyl crackle and soft boom bap drums",
            artworkPrompt = ""
        )

        assertTrue(pkg.contains("INSTRUMENTAL PACKAGE"))
        assertTrue(pkg.contains("Strictly No Vocals"))
        assertTrue(pkg.contains("Rhodes Piano, Warm Sub Bass, Brush Drums"))
        assertTrue(pkg.contains("no vocals", ignoreCase = true))
        assertTrue(pkg.contains("no singing", ignoreCase = true))
        assertTrue(pkg.contains("Target Duration: 2 min (120s)"))
    }

    @Test
    fun musicPackageFormatter_ensureNoVocalClauseAvoidsDuplication() {
        val alreadyClean = "Deep house groove, strictly no vocals, crisp hi-hats."
        assertEquals(alreadyClean, MusicPackageFormatter.ensureNoVocalClause(alreadyClean))

        val needsClause = "Warm ambient synth pad progression"
        assertTrue(
            MusicPackageFormatter.ensureNoVocalClause(needsClause)
                .contains("no vocals, no singing, no humming", ignoreCase = true)
        )
    }

    @Test
    fun lyricsSectionHelper_replacesOnlyTargetSectionAndAppendsWhenMissing() {
        val original = """
            [Verse 1]
            Old verse line one
            Old verse line two

            [Chorus]
            Old chorus hook

            [Outro]
            Fade softly home
        """.trimIndent()

        val replaced = LyricsSectionHelper.replaceSection(
            existingLyrics = original,
            sectionTag = "[Chorus]",
            newSectionText = "Fresh chorus line A\nFresh chorus line B"
        )
        assertTrue(replaced.contains("Old verse line one"))
        assertTrue(replaced.contains("Fresh chorus line A"))
        assertFalse(replaced.contains("Old chorus hook"))
        assertTrue(replaced.contains("Fade softly home"))

        val appended = LyricsSectionHelper.replaceSection(
            existingLyrics = replaced,
            sectionTag = "[Bridge]",
            newSectionText = "[Bridge]\nRising above the storm"
        )
        assertTrue(appended.contains("[Bridge]\nRising above the storm"))
        assertTrue(appended.contains("Old verse line one"))
    }

    @Test
    fun autoSongWizardUiState_gatesContinueOnIdeaSelectionAndBuildsPackages() {
        val idea = SongIdeaOption(
            id = "pick_1",
            title = "Broken Bridge",
            storyConcept = "Two friends divided by pride.",
            shortDescription = "Deep roots reggae ballad",
            suggestedGenre = "Reggae",
            suggestedMood = "Emotional",
            suggestedTempoBpm = 76
        )

        val emptyStep1 = AutoSongWizardUiState()
        assertFalse(emptyStep1.canContinue)

        val withIdeasNoSelection = emptyStep1.copy(ideas = listOf(idea))
        assertFalse(withIdeasNoSelection.canContinue)

        val withSelection = withIdeasNoSelection.copy(
            selectedIdeaId = "pick_1",
            songTitle = idea.title,
            storyConcept = idea.storyConcept
        )
        assertTrue(withSelection.canContinue)

        val advEmpty = emptyStep1.copy(isAdvancedMode = true, customStory = "   ")
        assertFalse(advEmpty.canContinue)

        val advReady = emptyStep1.copy(isAdvancedMode = true, customStory = "A hopeful song about home")
        assertTrue(advReady.canContinue)

        val instPkg = withSelection.copy(vocalChoice = WizardVocalChoice.INSTRUMENTAL).buildFinalPackage()
        assertTrue(instPkg.contains("INSTRUMENTAL PACKAGE"))
        assertTrue(instPkg.contains("no vocals", ignoreCase = true))

        val duetPkg = withSelection.copy(vocalChoice = WizardVocalChoice.DUET).buildFinalPackage()
        assertTrue(duetPkg.contains("Male & Female Duet"))
        assertTrue(duetPkg.contains("Two friends divided by pride."))
    }

    @Test
    fun cloudProjectMapper_excludesPrivateFilePathsAndValidatesUid() {
        val local = sampleEntity(42L, "Cloud Ready Track").copy(
            audioPath = "/data/user/0/com.aistudio.personallymusic.pmxkwq/files/studio_audio/secret.mp3",
            artworkPath = "/data/user/0/com.aistudio.personallymusic.pmxkwq/files/studio_artwork/cover.png",
            subgenre = "Roots Reggae",
            tempoBpm = 350
        )

        val payload = CloudProjectMapper.fromEntity(local, userId = "uid_abc_123")
        val map = payload.toFirestoreMap()

        assertEquals("uid_abc_123", payload.userId)
        assertEquals(42L, payload.localProjectId)
        assertEquals(220, payload.tempoBpm) // clamped to firestore.rules ceiling
        assertFalse(map.containsKey("audioPath"))
        assertFalse(map.containsKey("artworkPath"))
        assertFalse(map.containsKey("isDemoPlaceholder"))

        var threwOnBlankUid = false
        try {
            CloudProjectMapper.fromEntity(local, userId = "   ")
        } catch (_: IllegalArgumentException) {
            threwOnBlankUid = true
        }
        assertTrue(threwOnBlankUid)

        val adapter = LocalOnlyProjectSyncAdapter()
        assertEquals(CloudSyncAvailability.LOCAL_ONLY_ACTIVE, adapter.availability)
    }

    @Test
    fun musicPackageFormatter_buildsFromBlueprintAndEntities() {
        val blueprint = SongBlueprint(
            songTitle = "Paper Promises",
            genre = "Afrobeats",
            subgenre = "Alté",
            mood = "Reflective",
            recommendedVoice = "Female Vocal",
            suggestedLanguages = listOf("English", "Nigerian Pidgin"),
            tempoBpm = 104,
            musicPrompt = "Smooth Alté guitar and soft log drums",
            lyrics = "[Verse 1]\nPromises written on thin paper",
            songStructure = "Intro • Verse 1 • Chorus",
            artworkPrompt = "Neon reflections on rain-soaked Lagos streets, no text",
            suggestedInstruments = listOf("Guitar", "Log Drum")
        )
        val bpPkg = MusicPackageFormatter.buildFromBlueprint(blueprint, "Broken trust")
        assertTrue(bpPkg.contains("Paper Promises"))
        assertTrue(bpPkg.contains("English / Nigerian Pidgin"))
        assertTrue(bpPkg.contains("mixed-language hooks allowed"))

        val instEntity = sampleEntity(10L, "Sunset Strings", GenerationType.INSTRUMENTAL).copy(
            instruments = "Acoustic Guitar, Cello"
        )
        val instPkg = MusicPackageFormatter.buildFromEntity(instEntity)
        assertTrue(instPkg.contains("INSTRUMENTAL PACKAGE"))
        assertTrue(instPkg.contains("Acoustic Guitar, Cello"))
        assertTrue(instPkg.contains("no vocals", ignoreCase = true))
    }

    @Test
    fun musicPackageFormatter_formatsDurationAndSafeFileNames() {
        assertEquals("1 min (60s)", MusicPackageFormatter.formatDurationLabel(60))
        assertEquals("1:30 (90s)", MusicPackageFormatter.formatDurationLabel(90))
        assertEquals("3 min (180s)", MusicPackageFormatter.formatDurationLabel(180))

        assertEquals(
            "Two_Friends_Gone_package.txt",
            MusicPackageFormatter.safeFileName("Two Friends: Gone!")
        )
        assertEquals(
            "personally_music_inst.txt",
            MusicPackageFormatter.safeFileName("   ", "inst")
        )
    }

    @Test
    fun voicePreference_includesDuetOption() {
        assertTrue(VoicePreference.entries.contains(VoicePreference.DUET))
        assertTrue(VoicePreference.DUET.description.isNotBlank())
    }

    @Test
    fun audioQueue_computesPreviousAndNextWithWrapAround() {
        val tracks = listOf(
            sampleEntity(1L, "Track A"),
            sampleEntity(2L, "Track B"),
            sampleEntity(3L, "Track C")
        )
        assertEquals(2L, AudioPlayerController.computeAdjacentTrack(tracks, 1L, forward = true)?.id)
        assertEquals(3L, AudioPlayerController.computeAdjacentTrack(tracks, 1L, forward = false)?.id)
        assertEquals(1L, AudioPlayerController.computeAdjacentTrack(tracks, 3L, forward = true)?.id)
        assertNull(AudioPlayerController.computeAdjacentTrack(listOf(tracks.first()), 1L, forward = true))
    }

    @Test
    fun fileStorage_verifiesPlayableAudioAndFormatsBytes() {
        val tempEmpty = File.createTempFile("pm_empty", ".mp3")
        val tempValid = File.createTempFile("pm_valid", ".mp3").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        try {
            assertFalse(FileStorageUtil.isPlayableAudioFile(null))
            assertFalse(FileStorageUtil.isPlayableAudioFile("/does/not/exist.mp3"))
            assertFalse(FileStorageUtil.isPlayableAudioFile(tempEmpty.absolutePath))
            assertTrue(FileStorageUtil.isPlayableAudioFile(tempValid.absolutePath))

            assertEquals("512 B", FileStorageUtil.formatBytes(512L))
            assertEquals("1.0 KB", FileStorageUtil.formatBytes(1024L))
            assertEquals("1.0 MB", FileStorageUtil.formatBytes(1024L * 1024L))
        } finally {
            tempEmpty.delete()
            tempValid.delete()
        }
    }

    private fun sampleEntity(
        id: Long,
        title: String,
        type: GenerationType = GenerationType.VOCAL
    ) = MusicProjectEntity(
        id = id,
        songTitle = title,
        artistName = "Tester",
        genre = "Reggae",
        mood = "Emotional",
        language = "English",
        voiceStyle = "Male Vocal",
        description = "",
        lyrics = "",
        songStructure = "",
        musicPrompt = "",
        artworkPrompt = "",
        generationType = type.name
    )
}

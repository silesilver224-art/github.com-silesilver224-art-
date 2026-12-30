package com.example.data.model

enum class GenerationType(val label: String) {
    VOCAL("Vocal Song"),
    INSTRUMENTAL("Instrumental"),
    LYRICS_ONLY("Lyrics Draft"),
    ARTWORK_ONLY("Artwork Concept")
}

enum class VoicePreference(val label: String, val description: String) {
    MALE("Male Vocal", "Solo warm, soulful, or energetic male lead voice"),
    FEMALE("Female Vocal", "Solo expressive, bright, or intimate female lead voice"),
    DUET("Male & Female Duet", "Harmonic duet trading verses and soaring choruses"),
    ANY("Auto / Best Fit", "Let the arrangement guide the ideal vocal pairing")
}

enum class LyricsMode(val label: String) {
    AI_GENERATED("AI Generated"),
    USER_PROVIDED("My Own Lyrics")
}

enum class ThemeMode(val label: String) {
    DARK("Dark Studio"),
    MIDNIGHT("Midnight OLED"),
    LIGHT("Light Studio"),
    SYSTEM("System Default")
}

enum class LyricsAction(val label: String, val instruction: String) {
    GENERATE("Generate Lyrics", "Write complete original lyrics with [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Final Chorus], and [Outro]."),
    REWRITE("Rewrite Lyrics", "Rewrite the existing lyrics with fresher imagery and stronger emotional resonance while keeping the core theme."),
    EXTEND_LYRICS("Extend Lyrics", "Extend the song naturally with additional vivid lines and a richer emotional arc without losing flow."),
    GENERATE_VERSE("Generate Verse", "Write a brand-new original [Verse] that matches the style, rhythm, and theme of the song."),
    GENERATE_CHORUS("Generate Chorus", "Create a memorable, singable [Chorus] hook tailored to the song mood and genre."),
    CREATE_BRIDGE("Generate Bridge", "Write an emotionally lifting or contrasting [Bridge] section that builds into the Final Chorus."),
    IMPROVE_RHYMES("Improve Rhymes", "Refine the rhyme scheme, cadence, and internal rhymes so every line flows naturally when sung."),
    CHANGE_LANGUAGE("Change Language", "Adapt the lyrics naturally into the selected target language while preserving rhythm and rhyme where possible.")
}

data class TitleSuggestion(
    val title: String,
    val hookIdea: String
)

data class SongIdeaOption(
    val id: String,
    val title: String,
    val storyConcept: String,
    val shortDescription: String,
    val suggestedGenre: String,
    val suggestedSubgenre: String = "",
    val suggestedMood: String,
    val suggestedTempoBpm: Int = 96
)

enum class WizardVocalChoice(
    val shortLabel: String,
    val label: String,
    val description: String
) {
    MALE("Male", "Male Vocal", "Solo warm, soulful, or energetic male lead voice"),
    FEMALE("Female", "Female Vocal", "Solo expressive, bright, or intimate female lead voice"),
    DUET("Duet", "Male & Female Duet", "Harmonic duet trading verses and soaring choruses"),
    INSTRUMENTAL("Instrumental", "Instrumental (No Vocals)", "Strictly vocal-free track with expressive instruments");

    val isInstrumental: Boolean get() = this == INSTRUMENTAL
}

enum class LyricsSectionTarget(val label: String, val tag: String) {
    VERSE_1("Verse 1", "[Verse 1]"),
    CHORUS("Chorus", "[Chorus]"),
    VERSE_2("Verse 2", "[Verse 2]"),
    BRIDGE("Bridge", "[Bridge]"),
    OUTRO("Outro", "[Outro]")
}

data class SongBlueprint(
    val songTitle: String = "",
    val genre: String = "Afrobeats",
    val subgenre: String = "",
    val mood: String = "Soulful",
    val recommendedVoice: String = "Male Vocal",
    val musicPrompt: String = "",
    val lyrics: String = "",
    val songStructure: String = "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro",
    val artworkPrompt: String = "",
    val suggestedLanguages: List<String> = listOf("English"),
    val suggestedInstruments: List<String> = listOf("Acoustic Guitar", "Warm Bass", "Soft Percussion"),
    val tempoBpm: Int = 92
)

object StudioOptions {
    val genres = listOf(
        "Reggae", "Afrobeats", "R&B / Soul", "Hip-Hop", "Pop",
        "Gospel", "Amapiano", "Highlife", "Dancehall", "Lo-Fi",
        "Ambient", "Acoustic Folk", "Rock", "Jazz", "Electronic", "Cinematic"
    )

    val subgenreSuggestions = listOf(
        "Roots Reggae", "Dub Reggae", "Alté Afrobeats", "Afro-Soul",
        "Neo-Soul", "Trap Soul", "Lo-Fi Chillhop", "Orchestral Ambient",
        "Acoustic Ballad", "Modern Gospel", "Afro-Fusion", "Synthwave"
    )

    val moods = listOf(
        "Emotional", "Uplifting", "Melancholic", "Energetic", "Romantic",
        "Reflective", "Hopeful", "Dreamy", "Dark & Moody", "Celebratory", "Peaceful"
    )

    val languages = listOf(
        "English",
        "Nigerian Pidgin",
        "Jamaican Patois",
        "Mixed (English + Pidgin)",
        "Mixed (English + Patois)",
        "Yoruba",
        "Igbo",
        "Hausa",
        "Swahili",
        "French",
        "Spanish",
        "Portuguese"
    )

    val instruments = listOf(
        "Acoustic Guitar", "Electric Guitar", "Bass Guitar", "Grand Piano",
        "Electric Keys", "Synth Pads", "Strings", "Brass / Horns",
        "Saxophone", "Reggae Skank Guitar", "Talking Drum", "808 Sub Bass",
        "Afrobeats Percussion", "Soft Drums", "Violin", "Flute", "Log Drum", "Choir Pad"
    )

    val songSections = listOf(
        "[Intro]",
        "[Verse 1]",
        "[Chorus]",
        "[Verse 2]",
        "[Bridge]",
        "[Final Chorus]",
        "[Outro]"
    )

    val durationSecondsOptions = listOf(60, 90, 120, 180, 240)

    val exampleIdeas = listOf(
        "Create an emotional reggae song about two friends who lost their friendship because of money.",
        "Uplifting Afrobeats anthem in mixed English and Nigerian Pidgin about chasing dreams from Lagos to the world.",
        "Late-night lo-fi R&B ballad about missing someone after moving to a new city.",
        "Peaceful cinematic instrumental blending grand piano, warm strings, and gentle rain textures."
    )
}

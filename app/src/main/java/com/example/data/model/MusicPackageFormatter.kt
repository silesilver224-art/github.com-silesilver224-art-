package com.example.data.model

import com.example.data.local.MusicProjectEntity

/**
 * Combines all user choices from the guided Vocal / Instrumental workflows, AI Music Director,
 * or Library project into a clean, copy-ready and export-ready music-generation package.
 */
object MusicPackageFormatter {

    fun buildVocalPackage(
        title: String,
        idea: String,
        genre: String,
        subgenre: String,
        mood: String,
        voiceStyle: String,
        language: String,
        allowMixedLanguage: Boolean,
        tempoBpm: Int,
        durationSeconds: Int,
        songStructure: String,
        lyrics: String,
        musicPrompt: String,
        artworkPrompt: String
    ): String = buildString {
        val cleanTitle = title.trim().ifBlank { "Untitled Vocal Song" }
        val genreLabel = if (subgenre.isNotBlank()) "$genre / $subgenre" else genre
        val langLabel = if (allowMixedLanguage && !language.contains("Mixed", ignoreCase = true)) {
            "$language (mixed-language hooks allowed)"
        } else {
            language
        }

        appendLine("=== PERSONALLY MUSIC — VOCAL SONG PACKAGE ===")
        appendLine("Title: $cleanTitle")
        appendLine("Type: Vocal Song")
        appendLine("Genre: $genreLabel")
        appendLine("Mood: $mood")
        appendLine("Voice: $voiceStyle")
        appendLine("Language: $langLabel")
        appendLine("Tempo: $tempoBpm BPM")
        appendLine("Target Duration: ${formatDurationLabel(durationSeconds)}")
        if (songStructure.isNotBlank()) {
            appendLine("Structure: $songStructure")
        }
        if (idea.isNotBlank()) {
            appendLine()
            appendLine("Concept / Idea:")
            appendLine(idea.trim())
        }
        appendLine()
        appendLine("--- MUSIC PROMPT ---")
        appendLine(
            musicPrompt.trim().ifBlank {
                defaultVocalMusicPrompt(genre, subgenre, mood, voiceStyle, language, tempoBpm, durationSeconds, idea)
            }
        )
        appendLine()
        appendLine("--- ORIGINAL LYRICS ---")
        appendLine(lyrics.trim().ifBlank { "(No lyrics added yet — return to the Lyrics step to write or generate them.)" })
        appendLine()
        appendLine("--- ALBUM ARTWORK PROMPT (1:1) ---")
        appendLine(
            artworkPrompt.trim().ifBlank {
                defaultArtworkPrompt(cleanTitle, genreLabel, mood, isInstrumental = false)
            }
        )
    }.trim()

    fun buildInstrumentalPackage(
        title: String,
        description: String,
        genre: String,
        subgenre: String,
        mood: String,
        instruments: List<String>,
        tempoBpm: Int,
        durationSeconds: Int,
        arrangementNotes: String,
        musicPrompt: String,
        artworkPrompt: String
    ): String = buildString {
        val cleanTitle = title.trim().ifBlank { "Untitled Instrumental" }
        val genreLabel = if (subgenre.isNotBlank()) "$genre / $subgenre" else genre
        val instLabel = instruments.filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { "Studio selection" }

        appendLine("=== PERSONALLY MUSIC — INSTRUMENTAL PACKAGE ===")
        appendLine("Title: $cleanTitle")
        appendLine("Type: Instrumental (Strictly No Vocals)")
        appendLine("Genre: $genreLabel")
        appendLine("Mood: $mood")
        appendLine("Vocals: None (strictly no singing, rapping, or humming)")
        appendLine("Instruments: $instLabel")
        appendLine("Tempo: $tempoBpm BPM")
        appendLine("Target Duration: ${formatDurationLabel(durationSeconds)}")
        if (description.isNotBlank()) {
            appendLine()
            appendLine("Concept / Description:")
            appendLine(description.trim())
        }
        if (arrangementNotes.isNotBlank()) {
            appendLine()
            appendLine("Arrangement Notes:")
            appendLine(arrangementNotes.trim())
        }
        appendLine()
        appendLine("--- INSTRUMENTAL MUSIC PROMPT ---")
        val resolvedPrompt = musicPrompt.trim().ifBlank {
            defaultInstrumentalMusicPrompt(genre, subgenre, mood, instruments, tempoBpm, durationSeconds, description, arrangementNotes)
        }
        appendLine(ensureNoVocalClause(resolvedPrompt))
        appendLine()
        appendLine("--- ALBUM ARTWORK PROMPT (1:1) ---")
        appendLine(
            artworkPrompt.trim().ifBlank {
                defaultArtworkPrompt(cleanTitle, genreLabel, mood, isInstrumental = true)
            }
        )
    }.trim()

    fun buildFromBlueprint(blueprint: SongBlueprint, idea: String): String =
        buildVocalPackage(
            title = blueprint.songTitle,
            idea = idea,
            genre = blueprint.genre,
            subgenre = blueprint.subgenre,
            mood = blueprint.mood,
            voiceStyle = blueprint.recommendedVoice,
            language = blueprint.suggestedLanguages.joinToString(" / ").ifBlank { "English" },
            allowMixedLanguage = blueprint.suggestedLanguages.size > 1,
            tempoBpm = blueprint.tempoBpm,
            durationSeconds = 180,
            songStructure = blueprint.songStructure,
            lyrics = blueprint.lyrics,
            musicPrompt = blueprint.musicPrompt,
            artworkPrompt = blueprint.artworkPrompt
        )

    fun buildFromEntity(project: MusicProjectEntity): String {
        return if (project.parsedGenerationType == GenerationType.INSTRUMENTAL) {
            buildInstrumentalPackage(
                title = project.songTitle,
                description = project.description,
                genre = project.genre,
                subgenre = project.subgenre,
                mood = project.mood,
                instruments = project.instruments.split(",").map(String::trim).filter(String::isNotBlank),
                tempoBpm = project.tempoBpm,
                durationSeconds = 180,
                arrangementNotes = project.songStructure,
                musicPrompt = project.musicPrompt,
                artworkPrompt = project.artworkPrompt
            )
        } else {
            buildVocalPackage(
                title = project.songTitle,
                idea = project.description,
                genre = project.genre,
                subgenre = project.subgenre,
                mood = project.mood,
                voiceStyle = project.voiceStyle,
                language = project.language,
                allowMixedLanguage = false,
                tempoBpm = project.tempoBpm,
                durationSeconds = 180,
                songStructure = project.songStructure,
                lyrics = project.lyrics,
                musicPrompt = project.musicPrompt,
                artworkPrompt = project.artworkPrompt
            )
        }
    }

    fun defaultVocalMusicPrompt(
        genre: String,
        subgenre: String,
        mood: String,
        voiceStyle: String,
        language: String,
        tempoBpm: Int,
        durationSeconds: Int,
        idea: String
    ): String {
        val style = if (subgenre.isNotBlank()) "$genre ($subgenre)" else genre
        val ideaSuffix = if (idea.isNotBlank()) " Theme: ${idea.trim()}." else ""
        return "$mood $style song at $tempoBpm BPM (~${formatDurationLabel(durationSeconds)}) featuring expressive $voiceStyle in $language. Warm studio mix, dynamic verses, memorable chorus, clean separation.$ideaSuffix"
    }

    fun defaultInstrumentalMusicPrompt(
        genre: String,
        subgenre: String,
        mood: String,
        instruments: List<String>,
        tempoBpm: Int,
        durationSeconds: Int,
        description: String,
        arrangementNotes: String
    ): String {
        val style = if (subgenre.isNotBlank()) "$genre ($subgenre)" else genre
        val instText = instruments.filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { "warm studio keys, subtle bass, atmospheric pads" }
        val extra = buildString {
            if (description.isNotBlank()) append(" Concept: ${description.trim()}.")
            if (arrangementNotes.isNotBlank()) append(" Arrangement: ${arrangementNotes.trim()}.")
        }
        return ensureNoVocalClause(
            "$mood $style instrumental at $tempoBpm BPM (~${formatDurationLabel(durationSeconds)}) led by $instText. Crisp, spacious mix.$extra"
        )
    }

    fun defaultArtworkPrompt(title: String, genreLabel: String, mood: String, isInstrumental: Boolean): String {
        val subject = if (isInstrumental) "abstract glowing soundwaves and warm atmospheric light" else "evocative editorial silhouette bathed in twilight"
        return "Square 1:1 album cover art inspired by \"${title.ifBlank { "Untitled Track" }}\", $mood $genreLabel aesthetic, $subject, deep obsidian and electric violet palette, crisp lighting, no text, no watermark."
    }

    fun ensureNoVocalClause(prompt: String): String {
        val trimmed = prompt.trim()
        return if (trimmed.contains("no vocal", ignoreCase = true)) trimmed
        else "$trimmed Strictly instrumental, no vocals, no singing, no humming."
    }

    fun formatDurationLabel(seconds: Int): String {
        val safe = seconds.coerceAtLeast(15)
        val mins = safe / 60
        val rem = safe % 60
        return if (rem == 0) "$mins min (${safe}s)" else String.format("%d:%02d (%ds)", mins, rem, safe)
    }

    fun safeFileName(title: String, suffix: String = "package"): String {
        val clean = title.trim()
            .ifBlank { "personally_music" }
            .replace(Regex("[^A-Za-z0-9_-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "personally_music" }
        return "${clean}_${suffix}.txt"
    }
}

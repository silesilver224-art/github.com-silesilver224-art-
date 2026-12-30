package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure Kotlin helpers for section-level lyrics editing and JSON draft serialization.
 */
object LyricsSectionHelper {

    private val sectionHeaderRegex = Regex("(?m)^\\[[^\\]\\r\\n]+\\]\\s*$")

    /**
     * Replaces only the matching section tag block (e.g. `[Chorus]`) inside [existingLyrics],
     * leaving all other sections untouched. If the section is not present yet, appends it cleanly.
     */
    fun replaceSection(
        existingLyrics: String,
        sectionTag: String,
        newSectionText: String
    ): String {
        val normalizedTag = sectionTag.trim()
        val body = newSectionText.trim()
            .let { text ->
                if (text.startsWith(normalizedTag, ignoreCase = true)) {
                    text
                } else {
                    "$normalizedTag\n$text"
                }
            }

        if (existingLyrics.isBlank()) return body

        val matches = sectionHeaderRegex.findAll(existingLyrics).toList()
        val targetIndex = matches.indexOfFirst {
            it.value.trim().equals(normalizedTag, ignoreCase = true)
        }

        if (targetIndex == -1) {
            return existingLyrics.trimEnd() + "\n\n" + body
        }

        val start = matches[targetIndex].range.first
        val end = if (targetIndex + 1 < matches.size) {
            matches[targetIndex + 1].range.first
        } else {
            existingLyrics.length
        }

        val before = existingLyrics.substring(0, start).trimEnd()
        val after = existingLyrics.substring(end).trimStart()

        return buildString {
            if (before.isNotEmpty()) {
                append(before)
                append("\n\n")
            }
            append(body)
            if (after.isNotEmpty()) {
                append("\n\n")
                append(after)
            }
        }.trim()
    }
}

data class AutoSongWizardDraft(
    val stepIndex: Int = 0,
    val ideas: List<SongIdeaOption> = emptyList(),
    val selectedIdeaId: String? = null,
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
    val selectedInstruments: List<String> = listOf("Acoustic Guitar", "Warm Bass", "Soft Drums"),
    val arrangementNotes: String = "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro",
    val musicPrompt: String = "",
    val artworkPrompt: String = "",
    val lastSavedProjectId: Long? = null
)

object AutoSongDraftCodec {

    fun encode(draft: AutoSongWizardDraft): String {
        val ideasArray = JSONArray().apply {
            draft.ideas.forEach { idea ->
                put(
                    JSONObject().apply {
                        put("id", idea.id)
                        put("title", idea.title)
                        put("storyConcept", idea.storyConcept)
                        put("shortDescription", idea.shortDescription)
                        put("suggestedGenre", idea.suggestedGenre)
                        put("suggestedSubgenre", idea.suggestedSubgenre)
                        put("suggestedMood", idea.suggestedMood)
                        put("suggestedTempoBpm", idea.suggestedTempoBpm)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("stepIndex", draft.stepIndex)
            put("ideas", ideasArray)
            put("selectedIdeaId", draft.selectedIdeaId ?: "")
            put("isAdvancedMode", draft.isAdvancedMode)
            put("customTitle", draft.customTitle)
            put("customStory", draft.customStory)
            put("customDescription", draft.customDescription)
            put("songTitle", draft.songTitle)
            put("storyConcept", draft.storyConcept)
            put("shortDescription", draft.shortDescription)
            put("genre", draft.genre)
            put("subgenre", draft.subgenre)
            put("mood", draft.mood)
            put("tempoBpm", draft.tempoBpm)
            put("durationSeconds", draft.durationSeconds)
            put("vocalChoice", draft.vocalChoice.name)
            put("language", draft.language)
            put("customLanguage", draft.customLanguage)
            put("allowMixedLanguage", draft.allowMixedLanguage)
            put("lyrics", draft.lyrics)
            put("selectedInstruments", JSONArray(draft.selectedInstruments))
            put("arrangementNotes", draft.arrangementNotes)
            put("musicPrompt", draft.musicPrompt)
            put("artworkPrompt", draft.artworkPrompt)
            put("lastSavedProjectId", draft.lastSavedProjectId ?: -1L)
        }.toString()
    }

    fun decode(raw: String): AutoSongWizardDraft? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val ideasArr = obj.optJSONArray("ideas") ?: JSONArray()
            val ideas = (0 until ideasArr.length()).mapNotNull { i ->
                val item = ideasArr.optJSONObject(i) ?: return@mapNotNull null
                val title = item.optString("title").trim()
                if (title.isBlank()) null
                else SongIdeaOption(
                    id = item.optString("id").ifBlank { "idea_$i" },
                    title = title,
                    storyConcept = item.optString("storyConcept"),
                    shortDescription = item.optString("shortDescription"),
                    suggestedGenre = item.optString("suggestedGenre").ifBlank { "Afrobeats" },
                    suggestedSubgenre = item.optString("suggestedSubgenre"),
                    suggestedMood = item.optString("suggestedMood").ifBlank { "Emotional" },
                    suggestedTempoBpm = item.optInt("suggestedTempoBpm", 96).coerceIn(55, 180)
                )
            }

            val instArr = obj.optJSONArray("selectedInstruments") ?: JSONArray()
            val instruments = (0 until instArr.length()).mapNotNull { i ->
                instArr.optString(i).takeIf { it.isNotBlank() }
            }

            val vocalName = obj.optString("vocalChoice")
            val vocal = WizardVocalChoice.entries.firstOrNull { it.name == vocalName }
                ?: WizardVocalChoice.MALE

            val savedId = obj.optLong("lastSavedProjectId", -1L).takeIf { it > 0L }
            val selId = obj.optString("selectedIdeaId").takeIf { it.isNotBlank() }

            AutoSongWizardDraft(
                stepIndex = obj.optInt("stepIndex", 0).coerceIn(0, 7),
                ideas = ideas,
                selectedIdeaId = selId,
                isAdvancedMode = obj.optBoolean("isAdvancedMode", false),
                customTitle = obj.optString("customTitle"),
                customStory = obj.optString("customStory"),
                customDescription = obj.optString("customDescription"),
                songTitle = obj.optString("songTitle"),
                storyConcept = obj.optString("storyConcept"),
                shortDescription = obj.optString("shortDescription"),
                genre = obj.optString("genre").ifBlank { "Afrobeats" },
                subgenre = obj.optString("subgenre"),
                mood = obj.optString("mood").ifBlank { "Emotional" },
                tempoBpm = obj.optInt("tempoBpm", 96).coerceIn(55, 180),
                durationSeconds = obj.optInt("durationSeconds", 180).coerceIn(30, 300),
                vocalChoice = vocal,
                language = obj.optString("language").ifBlank { "English" },
                customLanguage = obj.optString("customLanguage"),
                allowMixedLanguage = obj.optBoolean("allowMixedLanguage", false),
                lyrics = obj.optString("lyrics"),
                selectedInstruments = instruments,
                arrangementNotes = obj.optString("arrangementNotes")
                    .ifBlank { "Intro • Verse 1 • Chorus • Verse 2 • Bridge • Final Chorus • Outro" },
                musicPrompt = obj.optString("musicPrompt"),
                artworkPrompt = obj.optString("artworkPrompt"),
                lastSavedProjectId = savedId
            )
        }.getOrNull()
    }
}

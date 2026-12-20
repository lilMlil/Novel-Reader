package novel.reader.speech

data class VoiceOptions(
    val language: String = "ru", val speed: Float = 1f, val pitch: Float = 1f,
    val split: Boolean = true, val gap: Long = 300, val speaker: Boolean = true,
    val clarity: Boolean = false, val engine: String = "", val online: Boolean = false,
    val choices: Map<String, String> = emptyMap(),
    val neural: String = "", val benchmark: Boolean = false,
    val dictionary: Map<String, String> = emptyMap()
) {
    val key get() = "$engine/$language/$online"
    val selected get() = choices[key]
    val clearRussian get() = clarity && language == "ru"
    val rate get() = if (clearRussian) speed * .85f else speed
}

private val wrappedWord = Regex("""(?<=\p{L})[\u00ad-]\h*\R\h*(?=\p{Ll})""")
val dictionaryWord = Regex("""[\p{L}\p{M}\p{N}]+(?:[-'][\p{L}\p{M}\p{N}]+)*""")

fun cleanDialogue(raw: String): String = raw
    .replace(wrappedWord, "")
    .replace(Regex("""[\u00ad\u200B-\u200F\uFEFF]"""), "")
    .replace('‑', '-').replace('−', '-').replace('–', '—').replace('’', '\'')
    .replace(Regex("""[^\p{L}\p{M}\p{N}.,!?:;…%'—\-]+"""), " ")
    .replace(Regex("""[.…]{2,}"""), "…")
    .replace(Regex("""([!?,:;])\1+"""), "$1")
    .replace(Regex("""\s+([.,!?…:;])"""), "$1")
    .replace(Regex("""\s+"""), " ").trim()
    .takeIf { line -> line.any { it.isLetterOrDigit() } }.orEmpty()

// A single pass avoids recursive substitutions and preserves words inside longer names.
fun pronounce(text: String, dictionary: Map<String, String>): String {
    if (dictionary.isEmpty()) return text
    val entries = dictionary.mapKeys { it.key.lowercase() }
    return dictionaryWord.replace(text) {
        entries[it.value.lowercase()] ?: it.value
    }
}

data class Chunk(val text: String, val pause: Long = 0)

fun chunks(text: String, clarity: Boolean): List<Chunk> {
    if (!clarity) return listOf(Chunk(text))
    val result = mutableListOf<Chunk>()
    var start = 0
    // Do not split decimal commas, numeric ranges or hyphenated words.
    for (match in Regex("""(?<!\d),|,(?!\d)|—|(?<=\s)-(?=\s)|…""").findAll(text)) {
        val phrase = text.substring(start, match.range.first).trim()
        val pause = when (match.value) {
            "," -> 140L
            "…" -> 360L
            else -> 220L
        }
        if (phrase.any(Char::isLetterOrDigit)) result.add(Chunk(phrase, pause))
        start = match.range.last + 1
    }
    val tail = text.substring(start).trim()
    if (tail.any(Char::isLetterOrDigit)) result.add(Chunk(tail))
    else if (result.isNotEmpty()) {
        val last = result.removeAt(result.lastIndex)
        result.add(Chunk(last.text + tail))
    }
    return result
}

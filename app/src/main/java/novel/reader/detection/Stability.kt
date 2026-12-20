package novel.reader.detection

class Stability {
    private var candidate = ""
    private var last = ""
    var changed = false
        private set

    fun accept(raw: String): String? {
        val text = raw.trim().replace(Regex("\\s+"), " ")
        changed = text != candidate
        candidate = text
        if (changed || text.isEmpty() || text == last) return null
        last = text
        return text
    }

    fun interrupt() { candidate = "" }
}

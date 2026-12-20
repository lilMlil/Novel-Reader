package novel.reader.speech

import java.text.BreakIterator
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

private val small = "ноль один два три четыре пять шесть семь восемь девять десять одиннадцать двенадцать тринадцать четырнадцать пятнадцать шестнадцать семнадцать восемнадцать девятнадцать".split(' ')
private val tens = "  двадцать тридцать сорок пятьдесят шестьдесят семьдесят восемьдесят девяносто".split(' ')
private val hundreds = " сто двести триста четыреста пятьсот шестьсот семьсот восемьсот девятьсот".split(' ')

private fun cardinal(n: Int, feminine: Boolean = false): String = when {
    feminine && n == 1 -> "одна"
    feminine && n == 2 -> "две"
    n < 20 -> small[n]
    n < 1000 -> {
        val unit = if (n < 100) 10 else 100
        val head = (if (unit == 10) tens else hundreds)[n / unit]
        if (n % unit == 0) head else "$head ${cardinal(n % unit, feminine)}"
    }
    else -> {
        val k = n / 1000
        val end = when {
            k % 100 in 11..14 -> "тысяч"
            k % 10 == 1 -> "тысяча"
            k % 10 in 2..4 -> "тысячи"
            else -> "тысяч"
        }
        cardinal(k, true) + " " + end + if (n % 1000 == 0) "" else " " + cardinal(n % 1000)
    }
}

fun russian(text: String): String = Regex("[0-9]+").replace(text.lowercase()) {
    val digits = it.value
    if (digits.length > 6 || digits.startsWith('0'))
        digits.map { digit -> small[digit.digitToInt()] }.joinToString(" ")
    else cardinal(digits.toInt())
}.replace("%", " процентов")

private const val symbols = "_~|!+,-.:;?абвгдежзийклмнопрстуфхцчшщъыьэюяё–… "
fun sileroTokens(text: String): LongArray {
    val normalized = text.replace('—', '–').replace(Regex("([аеёиоуыэюя])\u0301"), "+$1")
    val ids = normalized.map { symbols.indexOf(it) }.filter { it >= 3 }
    require(ids.any { it in 11..43 }) { "Russian text required" }
    return (listOf(2) + ids + 1).map(Int::toLong).toLongArray()
}

fun sentences(raw: String, options: VoiceOptions): List<String> {
    val text = cleanDialogue(raw).replace(Regex("""^[\p{L}][\p{L} .'-]{0,28}:\s+"""),
        if (options.speaker) "$0" else "")
    val iterator = BreakIterator.getSentenceInstance(Locale("ru"))
    iterator.setText(text)
    return buildList {
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            var rest = text.substring(start, end).trim()
            while (rest.isNotEmpty()) {
                val n = if (rest.length <= 160) rest.length else
                    rest.lastIndexOf(' ', 160).takeIf { it > 0 } ?: 160
                add(rest.take(n))
                rest = rest.drop(n).trimStart()
            }
            start = end
            end = iterator.next()
        }
    }.filter { line -> line.any(Char::isLetterOrDigit) }
}

// A rendezvous channel allows exactly one inference ahead of playback.
suspend fun <T> prefetch(lines: List<String>, synthesize: suspend (String) -> T,
                         play: suspend (Int, T) -> Unit) = coroutineScope {
    val ready = Channel<T>(Channel.RENDEZVOUS)
    launch(Dispatchers.Default) {
        try {
            for (line in lines) {
                ensureActive()
                ready.send(synthesize(line))
            }
        } finally { ready.close() }
    }
    var index = 0
    for (audio in ready) {
        ensureActive()
        play(index++, audio)
    }
}

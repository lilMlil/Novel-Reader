package novel.reader

import kotlinx.coroutines.*
import novel.reader.speech.*
import org.junit.Assert.*
import org.junit.Test

class QueueTest {
    @Test fun normalization() {
        assertEquals("две тысячи двадцать пять, одиннадцать тысяч, ноль пять", russian("2025, 11000, 05"))
        assertArrayEquals(longArrayOf(2,26,27,19,13,16,29,3,1), sileroTokens("привет!"))
        assertTrue(4L in sileroTokens("замо́к"))
        assertEquals(listOf("Да!", "Привет."), sentences("Анна: Да!!! Привет.", VoiceOptions(speaker=false)))
    }

    @Test fun overlapsAndOrders() = runBlocking {
        val second = CompletableDeferred<Unit>()
        val played = mutableListOf<String>()
        withTimeout(3000) {
            prefetch(listOf("a","b","c"), { if (it == "b") second.complete(Unit); it }) { i, audio ->
                if (i == 0) second.await()
                played.add(audio)
            }
        }
        assertEquals(listOf("a","b","c"), played)
    }

    @Test fun cancelsPendingAudio() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val played = mutableListOf<String>()
        val job = launch {
            prefetch(listOf("a","b"), { it }) { _, audio ->
                played.add(audio)
                started.complete(Unit)
                awaitCancellation()
            }
        }
        withTimeout(3000) { started.await() }
        job.cancelAndJoin()
        assertEquals(listOf("a"), played)
    }
}

package novel.reader

import novel.reader.detection.Stability
import org.junit.Assert.*
import org.junit.Test

class StabilityTest {
    private val reader = Stability()
    private fun feed(vararg frames: String) = frames.mapNotNull(reader::accept)

    @Test fun waitsForTyping() {
        assertEquals(listOf("Привет!"), feed("П", "Прив", "Привет", "Привет!", "Привет!"))
    }
    @Test fun ignoresLayoutAndTransientBlanks() {
        assertEquals(listOf("Hello world"), feed(" Hello\nworld", "Hello   world", "", "", "Hello world", "Hello world"))
    }
    @Test fun acceptsReturnAfterDifferentDialogue() {
        assertEquals(listOf("A", "B", "A"), feed("A","A","A","B","B","A","A"))
    }
    @Test fun rejectsNoise() {
        assertTrue(feed("X", "", "X", "Y", "X").isEmpty())
    }
    @Test fun pauseBreaksConsecutiveFrames() {
        reader.accept("X")
        reader.interrupt()
        assertNull(reader.accept("X"))
        assertEquals("X", reader.accept("X"))
    }
}

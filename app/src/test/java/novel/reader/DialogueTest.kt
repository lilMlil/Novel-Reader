package novel.reader

import novel.reader.speech.*
import org.junit.Assert.*
import org.junit.Test

class DialogueTest {
    @Test fun cleansOcr() {
        assertEquals("Ну… привет! Как дела?", cleanDialogue("| Ну.... ♦ «привет!!!»\nКак\nдела ??? ▓"))
        assertEquals("", cleanDialogue(" ✦ | !! "))
    }

    @Test fun repairsWrappedWordsAndTypography() {
        assertEquals("Смотри — здесь кто-то есть!", cleanDialogue("Смо-\nтри – здесь кто‑то есть!"))
        assertEquals("It's fine.", cleanDialogue("It’s\nfine."))
    }

    @Test fun dictionaryIsWholeWordAndNonRecursive() {
        assertEquals("за́мок замоковый дом", pronounce("Замок замоковый ключ",
            mapOf("замок" to "за́мок", "ключ" to "дом", "дом" to "сад")))
    }

    @Test fun pausesInsideRussianDialogue() {
        assertEquals(listOf(Chunk("Да", 140), Chunk("это", 220), Chunk("ты", 360), Chunk("точно?")),
            chunks("— Да, это — ты… точно?", true))
    }

    @Test fun preservesNumbersAndHyphens() {
        assertEquals(listOf(Chunk("Кто-то взял 3,14", 140), Chunk("да?")),
            chunks("Кто-то взял 3,14, да?", true))
        assertEquals(listOf(Chunk("Хм")), chunks("Хм…", true))
    }

    @Test fun clarityIsRussianOnlyAndOptional() {
        val settings = VoiceOptions(clarity = true)
        assertEquals(.85f, settings.rate, .001f)
        assertFalse(settings.copy(language = "en").clearRussian)
        assertEquals(listOf(Chunk("Hi, you…")), chunks("Hi, you…", false))
    }

    @Test fun normalizationPrecedesStability() {
        val stable = novel.reader.detection.Stability()
        assertNull(stable.accept(cleanDialogue("Смо-\nтри!!!")))
        assertEquals("Смотри!", stable.accept(cleanDialogue("Смотри!")))
    }

    @Test fun voiceChoicesAreScopedToEngineLanguageAndMode() {
        val base = VoiceOptions(engine = "example")
        val saved = base.copy(choices = mapOf(base.key to "Anna"))
        assertEquals("Anna", saved.selected)
        assertNull(saved.copy(online = true).selected)
        assertNull(saved.copy(language = "en").selected)
        assertNull(saved.copy(engine = "other").selected)
        assertFalse(VoiceOptions().online)
    }
}

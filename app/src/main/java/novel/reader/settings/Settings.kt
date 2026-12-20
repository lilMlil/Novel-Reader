package novel.reader.settings

import android.content.Context
import android.graphics.RectF
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import novel.reader.speech.VoiceOptions
import org.json.JSONObject

val Context.store by preferencesDataStore("reader")

data class Options(
    val voice: VoiceOptions = VoiceOptions(),
    val profile: String = "Default",
    val panel: Boolean = false,
    val font: Float = 24f,
    val scale: Float = 1f
) {
    fun key(orientation: Int) = stringPreferencesKey("area.$orientation.${profile.trim().ifEmpty { "Default" }}")

    suspend fun save(context: Context) {
        context.store.edit {
            it[stringPreferencesKey("language")] = voice.language
            it[booleanPreferencesKey("clarity")] = voice.clarity
            it[booleanPreferencesKey("online")] = voice.online
            it[stringPreferencesKey("engine")] = voice.engine
            it[stringPreferencesKey("neural")] = voice.neural
            it[stringPreferencesKey("voices")] = JSONObject(voice.choices).toString()
            it[stringPreferencesKey("dictionary")] = JSONObject(voice.dictionary).toString()
            it[floatPreferencesKey("speed")] = voice.speed
            it[floatPreferencesKey("pitch")] = voice.pitch
            it[booleanPreferencesKey("speaker")] = voice.speaker
            it[booleanPreferencesKey("split")] = voice.split
            it[longPreferencesKey("gap")] = voice.gap
            it[stringPreferencesKey("profile")] = profile
            it[booleanPreferencesKey("panel")] = panel
            it[floatPreferencesKey("font")] = font
            it[floatPreferencesKey("scale")] = scale
        }
    }
}

fun Preferences.options() = Options(
    VoiceOptions(
        get(stringPreferencesKey("language")) ?: "ru",
        get(floatPreferencesKey("speed")) ?: 1f,
        get(floatPreferencesKey("pitch")) ?: 1f,
        get(booleanPreferencesKey("split")) ?: true,
        get(longPreferencesKey("gap")) ?: 300L,
        get(booleanPreferencesKey("speaker")) ?: true,
        clarity = get(booleanPreferencesKey("clarity")) ?: false,
        online = get(booleanPreferencesKey("online")) ?: false,
        engine = get(stringPreferencesKey("engine")).orEmpty(),
        neural = get(stringPreferencesKey("neural")).orEmpty(),
        choices = entriesFor("voices"),
        dictionary = entriesFor("dictionary")
    ),
    get(stringPreferencesKey("profile")) ?: "Default",
    get(booleanPreferencesKey("panel")) ?: false,
    get(floatPreferencesKey("font")) ?: 24f,
    get(floatPreferencesKey("scale")) ?: 1f
)

fun Preferences.region(orientation: Int): RectF? {
    val values = get(options().key(orientation))?.split(',')?.map(String::toFloat) ?: return null
    return RectF(values[0], values[1], values[2], values[3])
}

private fun Preferences.entriesFor(key: String): Map<String, String> {
    val json = JSONObject(get(stringPreferencesKey(key)) ?: "{}")
    return json.keys().asSequence().associateWith { json.getString(it) }
}

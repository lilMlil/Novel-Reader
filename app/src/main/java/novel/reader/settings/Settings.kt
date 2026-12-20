package novel.reader.settings

import android.content.Context
import android.graphics.RectF
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import novel.reader.speech.VoiceOptions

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
        get(booleanPreferencesKey("speaker")) ?: true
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

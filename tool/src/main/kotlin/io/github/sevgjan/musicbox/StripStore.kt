package io.github.sevgjan.musicbox

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Strips live in the tool's DataStore as one JSON list. The bundled tunes are seeded on first run. */
class StripStore(private val dataStore: DataStore<Preferences>) {
    private val serializer = ListSerializer(Strip.serializer())

    val strips: Flow<List<Strip>> = dataStore.data.map { prefs -> decode(prefs[STRIPS]) ?: Tunes.all() }

    val currentId: Flow<Long> = dataStore.data.map { it[CURRENT] ?: 1L }

    fun strip(id: Long): Flow<Strip?> = strips.map { list -> list.firstOrNull { it.id == id } }

    suspend fun select(id: Long) = dataStore.edit { it[CURRENT] = id }

    suspend fun add(name: String, bar: Int = 6): Strip {
        val strip = Strip(id = System.currentTimeMillis(), name = name.trim().ifEmpty { "New strip" }, rows = bar * 8, bar = bar)
        update { it + strip }
        select(strip.id)
        return strip
    }

    suspend fun replace(strip: Strip) = update { list -> list.map { if (it.id == strip.id) strip else it } }

    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    private suspend fun update(transform: (List<Strip>) -> List<Strip>) {
        dataStore.edit { prefs ->
            val list = decode(prefs[STRIPS]) ?: Tunes.all()
            prefs[STRIPS] = Json.encodeToString(serializer, transform(list))
        }
    }

    private fun decode(raw: String?): List<Strip>? =
        raw?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() }

    private companion object {
        val STRIPS = stringPreferencesKey("strips")
        val CURRENT = longPreferencesKey("current")
    }
}

package app.switchback.core.data

import android.content.Context
import app.switchback.core.model.RecordedHike
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Stores hikes as one JSON file in app storage. Plenty for a personal hike history. */
class FileHikeRepository(private val file: File) : HikeRepository {
    constructor(context: Context) : this(File(context.filesDir, "hikes.json"))

    private val state = MutableStateFlow<List<RecordedHike>?>(null)
    private val mutex = Mutex()

    private suspend fun ensureLoaded(): List<RecordedHike> = mutex.withLock {
        state.value ?: withContext(Dispatchers.IO) {
            if (file.exists()) runCatching { json.decodeFromString<List<RecordedHike>>(file.readText()) }.getOrDefault(emptyList())
            else emptyList()
        }.also { state.value = it }
    }

    override val hikes: Flow<List<RecordedHike>> =
        state.onStart { ensureLoaded() }.map { list -> list.orEmpty().sortedByDescending { it.startedAtMillis } }

    override fun hike(id: String): Flow<RecordedHike?> = hikes.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun save(hike: RecordedHike) = update { list -> list.filterNot { it.id == hike.id } + hike }

    override suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    private suspend fun update(change: (List<RecordedHike>) -> List<RecordedHike>) {
        val updated = change(ensureLoaded())
        mutex.withLock {
            withContext(Dispatchers.IO) { file.writeText(json.encodeToString(updated)) }
            state.value = updated
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

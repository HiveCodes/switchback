package app.switchback.core.data

import android.content.Context
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailDataset
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Reads `trails.json` from assets once, then searches it in memory. */
class BundledTrailRepository(
    private val loadJson: suspend () -> String,
) : TrailRepository {
    constructor(context: Context) : this({
        withContext(Dispatchers.IO) { context.assets.open(ASSET).bufferedReader().use { it.readText() } }
    })

    private val mutex = Mutex()
    private var dataset: TrailDataset? = null

    private suspend fun load(): TrailDataset = mutex.withLock {
        dataset ?: withContext(Dispatchers.Default) { json.decodeFromString<TrailDataset>(loadJson()) }
            .also { dataset = it }
    }

    override suspend fun attribution() = load().attribution
    override suspend fun trails(): List<Trail> = load().trails
    override suspend fun trail(id: String): Trail? = load().trails.firstOrNull { it.id == id }
    override suspend fun search(filter: TrailFilter): List<TrailResult> =
        withContext(Dispatchers.Default) { TrailSearch.run(load().trails, filter) }

    companion object {
        const val ASSET = "trails.json"
        private val json = Json { ignoreUnknownKeys = true }
    }
}

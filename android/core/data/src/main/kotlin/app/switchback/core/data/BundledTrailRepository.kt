package app.switchback.core.data

import android.content.Context
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailDataset
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Reads `trails.json` from assets once, then searches it in memory. Radius searches go through a
 * [TrailSpatialIndex]; see `core/data/README.md`.
 */
class BundledTrailRepository(
    private val loadJson: suspend () -> String,
) : TrailRepository {
    constructor(context: Context) : this({
        withContext(Dispatchers.IO) { context.assets.open(ASSET).bufferedReader().use { it.readText() } }
    })

    private val mutex = Mutex()
    private var loaded: Loaded? = null

    private suspend fun load(): Loaded = mutex.withLock {
        loaded ?: withContext(Dispatchers.Default) {
            val dataset = json.decodeFromString<TrailDataset>(loadJson())
            Loaded(dataset, TrailSpatialIndex(dataset.trails), dataset.trails.map { it.boundingBox() })
        }.also { loaded = it }
    }

    override suspend fun attribution() = load().dataset.attribution
    override suspend fun trails(): List<Trail> = load().dataset.trails
    override suspend fun trail(id: String): Trail? = load().dataset.trails.firstOrNull { it.id == id }
    override suspend fun search(filter: TrailFilter): List<TrailResult> {
        val data = load()
        return withContext(Dispatchers.Default) { TrailSearch.run(data.dataset.trails, filter, data.index) }
    }

    override suspend fun trailsInBounds(sw: LatLng, ne: LatLng): List<Trail> {
        val data = load()
        return data.dataset.trails.filterIndexed { i, _ -> data.boxes[i].overlaps(sw, ne) }
    }

    /** The parsed dataset with the structures derived from it, built once. */
    private class Loaded(val dataset: TrailDataset, val index: TrailSpatialIndex, val boxes: List<BoundingBox>)

    companion object {
        const val ASSET = "trails.json"
        private val json = Json { ignoreUnknownKeys = true }
    }
}

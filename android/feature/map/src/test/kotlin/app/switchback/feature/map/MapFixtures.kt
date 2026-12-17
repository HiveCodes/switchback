package app.switchback.feature.map

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.preview.PreviewTrails

/**
 * Two regions far apart, like the bundled dataset's continents: the three preview trails gathered
 * into one region, and two copies moved to the Alps under new names.
 */
internal object MapFixtures {
    const val HILLS = "Preview Hills, California"
    const val PEAKS = "Preview Peaks, Switzerland"

    val hills: List<Trail> = PreviewTrails.all.map { it.copy(region = HILLS) }

    val peaksRidge = PreviewTrails.ridgeLoop.movedTo(PEAKS, "peaks-ridge", "Edelweiss Ridge", 46.60, 7.95)
    val peaksTarn = PreviewTrails.lakeWalk.movedTo(PEAKS, "peaks-tarn", "Blue Tarn Circuit", 46.63, 8.00)
    val peaks: List<Trail> = listOf(peaksRidge, peaksTarn)

    /** In dataset order: the hills come first, so they are the default region. */
    val all: List<Trail> = hills + peaks

    /** Near the Mirror Lake Shore trailhead, and closer to it than to any other trail. */
    val atLake = LatLng(37.831, -122.449)
    /** Near the Granite Notch Summit trailhead. */
    val atSummit = LatLng(37.759, -122.411)
    /** In the Alps, near Blue Tarn Circuit. */
    val inAlps = LatLng(46.631, 8.001)

    private fun Trail.movedTo(region: String, id: String, name: String, lat: Double, lng: Double): Trail {
        val dLat = lat - trailhead.lat
        val dLng = lng - trailhead.lng
        fun LatLng.moved() = LatLng(this.lat + dLat, this.lng + dLng)
        return copy(id = id, name = name, region = region, trailhead = trailhead.moved(), path = path.map { it.moved() })
    }
}

package app.switchback.core.data.s2

import app.switchback.core.model.LatLng
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The few S2 geometry operations the nearby index needs, written from the published S2 cell
 * layout (cube-face projection, quadratic ST/UV transform, Hilbert curve ordering).
 *
 * Cell ids are bit-compatible with the Apache-2.0 `s2-geometry` library: the unit tests use that
 * library as an oracle. It is not a dependency of the app because it pulls in Guava, which costs
 * several megabytes of dex for what amounts to a few hundred lines here.
 *
 * Layout of a cell id: 3 face bits, 2 bits per level (the position along the Hilbert curve), then a
 * single 1 bit marking the level. Ids sort along the curve, and every descendant of a cell lies in
 * one contiguous id range, which is what makes range scans over a sorted array work.
 */
object S2 {
    const val MAX_LEVEL = 30
    private const val MAX_SIZE = 1L shl MAX_LEVEL
    private const val SWAP = 1
    private const val INVERT = 2
    private val POS_TO_IJ = arrayOf(intArrayOf(0, 1, 3, 2), intArrayOf(0, 2, 3, 1), intArrayOf(3, 2, 0, 1), intArrayOf(3, 1, 0, 2))
    private val POS_TO_ORIENTATION = intArrayOf(SWAP, 0, 0, INVERT or SWAP)
    private val IJ_TO_POS = Array(4) { orientation ->
        IntArray(4).also { table -> for (pos in 0..3) table[POS_TO_IJ[orientation][pos]] = pos }
    }

    /** The leaf (level 30, about 1 cm) cell containing [p]. */
    fun cellId(p: LatLng): Long {
        val xyz = toXyz(p)
        val face = face(xyz)
        val (u, v) = faceXyzToUv(face, xyz)
        return fromFaceIj(face, stToIj(uvToSt(u)), stToIj(uvToSt(v)))
    }

    /** Level of [id], 0 (a whole cube face) to 30 (a leaf). */
    fun level(id: Long): Int = MAX_LEVEL - java.lang.Long.numberOfTrailingZeros(id) / 2

    /** The ancestor of [id] at [level] (which must not be finer than the id's own level). */
    fun parent(id: Long, level: Int): Long {
        val lsb = 1L shl (2 * (MAX_LEVEL - level))
        return (id and -lsb) or lsb
    }

    /** Smallest leaf-level id inside the cell [id]. */
    fun rangeMin(id: Long): Long = id - ((id and -id) - 1)

    /** Largest leaf-level id inside the cell [id]. */
    fun rangeMax(id: Long): Long = id + ((id and -id) - 1)

    /**
     * Maps an id to a key whose *signed* order equals the id's *unsigned* order (ids on the last two
     * faces have the top bit set), so plain `Long` comparison and binary search work.
     */
    fun sortKey(id: Long): Long = id xor Long.MIN_VALUE

    /**
     * Ranges of cell ids (as [sortKey]s, inclusive, sorted and merged) that together cover every
     * point within [radiusMeters] of [center]. Cells are only subdivided down to [maxLevel], so the
     * covering may include extra cells but never misses a point inside the cap.
     */
    fun coverCap(center: LatLng, radiusMeters: Double, maxLevel: Int): List<LongRange> {
        val capCenter = toXyz(center)
        val capAngle = (radiusMeters / EARTH_RADIUS_M).coerceAtMost(Math.PI)
        val ranges = ArrayList<LongRange>()
        fun visit(cell: Cell) {
            val angle = angle(capCenter, cell.center)
            if (angle > capAngle + cell.radius) return
            if (cell.level == maxLevel || angle + cell.radius <= capAngle) {
                ranges += sortKey(rangeMin(cell.id))..sortKey(rangeMax(cell.id))
            } else {
                cell.children().forEach(::visit)
            }
        }
        for (face in 0..5) visit(Cell(face, 0, 0, 0))
        return merge(ranges)
    }

    private fun merge(ranges: List<LongRange>): List<LongRange> {
        val sorted = ranges.sortedBy { it.first }
        val out = ArrayList<LongRange>()
        for (r in sorted) {
            val last = out.lastOrNull()
            if (last != null && r.first <= last.last + 1) out[out.size - 1] = last.first..max(last.last, r.last) else out += r
        }
        return out
    }

    /** A cell given by its face, level and the (i, j) of its lower corner on the level-30 grid. */
    private class Cell(val face: Int, val level: Int, val i: Long, val j: Long) {
        private val size = 1L shl (MAX_LEVEL - level)
        val id: Long by lazy { parent(fromFaceIj(face, i.toInt(), j.toInt()), level) }
        val center: DoubleArray by lazy { corner(i + size / 2.0, j + size / 2.0) }

        /** Angle from the centre to the farthest corner; edges are great-circle arcs, so that bounds the cell. */
        val radius: Double by lazy {
            val corners = listOf(corner(i.toDouble(), j.toDouble()), corner(i + size.toDouble(), j.toDouble()),
                corner(i.toDouble(), j + size.toDouble()), corner(i + size.toDouble(), j + size.toDouble()))
            corners.maxOf { angle(center, it) } * (1 + 1e-9) + 1e-12
        }

        fun children(): List<Cell> {
            val half = size / 2
            return listOf(Cell(face, level + 1, i, j), Cell(face, level + 1, i + half, j),
                Cell(face, level + 1, i, j + half), Cell(face, level + 1, i + half, j + half))
        }

        private fun corner(ci: Double, cj: Double): DoubleArray =
            normalize(faceUvToXyz(face, stToUv(ci / MAX_SIZE), stToUv(cj / MAX_SIZE)))
    }

    private fun fromFaceIj(face: Int, i: Int, j: Int): Long {
        var orientation = face and SWAP
        var bits = 0L
        for (k in MAX_LEVEL - 1 downTo 0) {
            val ij = (((i shr k) and 1) shl 1) or ((j shr k) and 1)
            val pos = IJ_TO_POS[orientation][ij]
            bits = (bits shl 2) or pos.toLong()
            orientation = orientation xor POS_TO_ORIENTATION[pos]
        }
        return (face.toLong() shl 61) or (bits shl 1) or 1L
    }

    private fun stToIj(s: Double): Int = floor(s * MAX_SIZE).toLong().coerceIn(0, MAX_SIZE - 1).toInt()

    private fun stToUv(s: Double): Double =
        if (s >= 0.5) (4 * s * s - 1) / 3 else (1 - 4 * (1 - s) * (1 - s)) / 3

    private fun uvToSt(u: Double): Double = if (u >= 0) 0.5 * sqrt(1 + 3 * u) else 1 - 0.5 * sqrt(1 - 3 * u)

    private fun toXyz(p: LatLng): DoubleArray {
        val lat = Math.toRadians(p.lat)
        val lng = Math.toRadians(p.lng)
        val c = cos(lat)
        return doubleArrayOf(c * cos(lng), c * sin(lng), sin(lat))
    }

    private fun face(xyz: DoubleArray): Int {
        val axis = if (abs(xyz[0]) >= abs(xyz[1]) && abs(xyz[0]) >= abs(xyz[2])) 0 else if (abs(xyz[1]) >= abs(xyz[2])) 1 else 2
        return if (xyz[axis] < 0) axis + 3 else axis
    }

    private fun faceXyzToUv(face: Int, p: DoubleArray): Pair<Double, Double> = when (face) {
        0 -> p[1] / p[0] to p[2] / p[0]
        1 -> -p[0] / p[1] to p[2] / p[1]
        2 -> -p[0] / p[2] to -p[1] / p[2]
        3 -> p[2] / p[0] to p[1] / p[0]
        4 -> p[2] / p[1] to -p[0] / p[1]
        else -> -p[1] / p[2] to -p[0] / p[2]
    }

    private fun faceUvToXyz(face: Int, u: Double, v: Double): DoubleArray = when (face) {
        0 -> doubleArrayOf(1.0, u, v)
        1 -> doubleArrayOf(-u, 1.0, v)
        2 -> doubleArrayOf(-u, -v, 1.0)
        3 -> doubleArrayOf(-1.0, -v, -u)
        4 -> doubleArrayOf(v, -1.0, -u)
        else -> doubleArrayOf(v, u, -1.0)
    }

    private fun normalize(p: DoubleArray): DoubleArray {
        val n = sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2])
        return doubleArrayOf(p[0] / n, p[1] / n, p[2] / n)
    }

    /** Angle between two unit vectors, stable for tiny angles. */
    private fun angle(a: DoubleArray, b: DoubleArray): Double {
        val cx = a[1] * b[2] - a[2] * b[1]
        val cy = a[2] * b[0] - a[0] * b[2]
        val cz = a[0] * b[1] - a[1] * b[0]
        return atan2(sqrt(cx * cx + cy * cy + cz * cz), a[0] * b[0] + a[1] * b[1] + a[2] * b[2])
    }

    internal const val EARTH_RADIUS_M = 6_371_008.8
}

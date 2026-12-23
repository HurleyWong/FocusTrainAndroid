package cn.focustrain.journey

import java.io.DataInputStream
import java.io.InputStream
import java.util.PriorityQueue
import kotlin.math.*

/**
 * A continuous WGS84 polyline with a distance index. Fractions always mean distance, not point
 * count.
 */
class Track(val points: List<Place>) {
    val cumulative = DoubleArray(points.size)
    val minLat = points.minOf { it.lat }
    val maxLat = points.maxOf { it.lat }
    val minLon = points.minOf { it.lon }
    val maxLon = points.maxOf { it.lon }
    val center = Place("", (minLat + maxLat) / 2, (minLon + maxLon) / 2)

    init {
        require(points.size >= 2)
        for (i in 1..points.lastIndex) {
            cumulative[i] = cumulative[i - 1] + points[i - 1].distance(points[i])
            require(cumulative[i] > cumulative[i - 1])
        }
    }

    val km
        get() = cumulative.last()

    fun segment(f: Double): Int {
        val index = cumulative.binarySearch(km * f.coerceIn(0.0, 1.0))
        return (if (index < 0) -index - 2 else index).coerceIn(0, points.lastIndex - 1)
    }

    fun position(f: Double): Place {
        if (f <= 0) return points.first()
        if (f >= 1) return points.last()
        val i = segment(f)
        return points[i].between(
            points[i + 1],
            (km * f - cumulative[i]) / (cumulative[i + 1] - cumulative[i]),
        )
    }

    // Project each nearby station onto the nearest *segment*, ordered by distance along the track.
    fun along(stations: List<Place>, from: String, to: String): List<Pair<Place, Double>> {
        val radius = min(1.2, km * .08)
        val pad = radius / 58
        val buckets = HashMap<Int, MutableList<Int>>()
        fun cell(x: Double) = floor(x * 10).toInt()
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            for (x in cell(min(a.lon, b.lon) - pad)..cell(max(a.lon, b.lon) + pad)) for (y in
                cell(min(a.lat, b.lat) - pad)..cell(max(a.lat, b.lat) + pad)) buckets
                .getOrPut(x * 1000 + y) { ArrayList() }
                .add(i)
        }
        val matches =
            stations.mapNotNull { p ->
                if (p.name == from || p.name == to) return@mapNotNull null
                val indices = buckets[cell(p.lon) * 1000 + cell(p.lat)] ?: return@mapNotNull null
                val scale = cos(Math.toRadians(p.lat))
                var best = radius
                var offset = 0.0
                for (i in indices) {
                    val a = points[i]
                    val b = points[i + 1]
                    val dx = (b.lon - a.lon) * scale
                    val dy = b.lat - a.lat
                    val t =
                        (((p.lon - a.lon) * scale * dx + (p.lat - a.lat) * dy) /
                                (dx * dx + dy * dy))
                            .coerceIn(0.0, 1.0)
                    val d = p.distance(a.between(b, t))
                    if (d < best) {
                        best = d
                        offset = cumulative[i] + (cumulative[i + 1] - cumulative[i]) * t
                    }
                }
                if (best < radius && offset > 0.3 && offset < km - 0.3) Triple(p, offset / km, best)
                else null
            }
        return matches
            .sortedBy { it.third }
            .distinctBy { (it.second * 30).toInt() }
            .sortedBy { it.second }
            .map { it.first to it.second }
    }
}

/** Index only edge headers. Delta-coded shapes are decoded for the selected route. */
internal class Network(input: InputStream) {
    private val head: IntArray
    private val next: IntArray
    private val targets: IntArray
    private val costs: IntArray
    private val offsets: IntArray
    private val terminal: IntArray
    private val bytes = input.use { it.readBytes() }

    init {
        val stream = bytes.inputStream()
        val data = DataInputStream(stream)
        require(data.readInt() == 0x46545232)
        head = IntArray(data.readInt()) { -1 }
        val n = data.readInt()
        terminal = IntArray(data.readInt()) { data.readInt() }
        next = IntArray(n * 2)
        targets = IntArray(n * 2)
        costs = IntArray(n)
        offsets = IntArray(n + 1)
        fun add(id: Int, u: Int, v: Int) {
            targets[id] = v
            next[id] = head[u]
            head[u] = id
        }
        repeat(n) { e ->
            val u = data.readInt()
            val v = data.readInt()
            val w = data.readInt()
            costs[e] = abs(w)
            add(e * 2, u, v)
            // Preserve both endpoints, even for a one-way edge.
            targets[e * 2 + 1] = u
            if (w < 0) add(e * 2 + 1, v, u)
            val len = data.readInt()
            offsets[e] = bytes.size - stream.available()
            require(data.skipBytes(len) == len)
        }
        offsets[n] = bytes.size + 16
        require(stream.available() == 0)
    }

    private fun append(id: Int, path: MutableList<Place>) {
        val e = id / 2
        var offset = offsets[e]
        val end = offsets[e + 1] - 16
        fun delta(): Int {
            var n = 0
            var shift = 0
            do {
                val b = bytes[offset++].toInt() and 255
                n = n or ((b and 127) shl shift)
                shift += 7
            } while (b >= 128)
            return (n ushr 1) xor -(n and 1)
        }
        var y = 0
        var x = 0
        val line = ArrayList<Place>()
        while (offset < end) {
            y += delta()
            x += delta()
            val p = Place("", y / 100000.0, x / 100000.0)
            if (line.lastOrNull() != p) line.add(p)
        }
        if (id % 2 == 1) line.reverse()
        if (path.isNotEmpty()) {
            check(path.last() == line.first()) { "Disconnected edges" }
            line.removeAt(0)
        }
        path.addAll(line)
    }

    private data class Entry(val vertex: Int, val score: Int) : Comparable<Entry> {
        override fun compareTo(other: Entry) = score.compareTo(other.score)
    }

    fun find(from: Int, to: Int): Track? {
        val a = terminal[from]
        val b = terminal[to]
        if (a < 0 || b < 0 || a == b) return null
        val queue = PriorityQueue<Entry>()
        val parent = IntArray(head.size) { -1 }
        val scores = IntArray(head.size) { Int.MAX_VALUE }
        queue.add(Entry(a, 0))
        scores[a] = 0
        while (queue.isNotEmpty()) {
            val (u, d) = queue.remove()
            if (u == b) break
            if (d != scores[u]) continue
            var edge = head[u]
            while (edge >= 0) {
                val v = targets[edge]
                val cost = d + costs[edge / 2]
                if (cost < scores[v]) {
                    scores[v] = cost
                    parent[v] = edge
                    queue.add(Entry(v, cost))
                }
                edge = next[edge]
            }
        }
        if (parent[b] < 0) return null
        val edges = ArrayList<Int>()
        var node = b
        while (node != a) {
            val id = parent[node]
            edges.add(id)
            node = targets[id xor 1]
        }
        val line = ArrayList<Place>()
        for (e in edges.asReversed()) append(e, line)
        return if (line.size < 2) null else Track(line)
    }
}

class Planner(stations: List<Station>, open: () -> InputStream) {
    private val network by lazy { Network(open()) }
    private val indices = stations.mapIndexed { i, s -> s.name to i }.toMap()
    private val cache = LinkedHashMap<Pair<Int, Int>, Track?>(8, .75f, true)

    @Synchronized
    fun find(a: Station, b: Station): Track? {
        val key = indices.getValue(a.name) to indices.getValue(b.name)
        if (key in cache) return cache[key]
        val result = network.find(key.first, key.second)
        if (cache.size >= 8) cache.remove(cache.keys.first())
        cache[key] = result
        return result
    }

    fun via(stations: List<Station>): Track? {
        if (stations.size == 2) return find(stations.first(), stations.last())
        val points = ArrayList<Place>()
        for ((a, b) in stations.zipWithNext()) {
            val leg = find(a, b) ?: return null
            if (points.isEmpty()) points.add(leg.points.first())
            if (points.last() != leg.points.first()) return null
            points.addAll(leg.points.subList(1, leg.points.size))
        }
        return Track(points)
    }
}

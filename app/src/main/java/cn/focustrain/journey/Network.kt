package cn.focustrain.journey

import java.io.DataInputStream
import java.io.InputStream
import java.util.BitSet
import kotlin.math.*

/**
 * A continuous WGS84 polyline with a distance index. Fractions always mean distance, not point
 * count.
 */
class Track(val points: List<Place>) {
    val cumulative = DoubleArray(points.size)
    val minLat: Double
    val maxLat: Double
    val minLon: Double
    val maxLon: Double
    val center: Place

    init {
        require(points.size >= 2)
        val first = points[0]
        var loLat = first.lat
        var hiLat = first.lat
        var loLon = first.lon
        var hiLon = first.lon
        for (i in 1..points.lastIndex) {
            val prev = points[i - 1]
            val cur = points[i]
            if (cur.lat < loLat) loLat = cur.lat
            if (cur.lat > hiLat) hiLat = cur.lat
            if (cur.lon < loLon) loLon = cur.lon
            if (cur.lon > hiLon) hiLon = cur.lon
            cumulative[i] = cumulative[i - 1] + prev.distance(cur)
            require(cumulative[i] > cumulative[i - 1])
        }
        minLat = loLat
        maxLat = hiLat
        minLon = loLon
        maxLon = hiLon
        center = Place("", (minLat + maxLat) / 2, (minLon + maxLon) / 2)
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
            val x0 = cell(min(a.lon, b.lon) - pad)
            val x1 = cell(max(a.lon, b.lon) + pad)
            val y0 = cell(min(a.lat, b.lat) - pad)
            val y1 = cell(max(a.lat, b.lat) + pad)
            for (x in x0..x1) {
                val xb = x * 1000
                for (y in y0..y1) {
                    buckets.getOrPut(xb + y) { ArrayList() }.add(i)
                }
            }
        }
        val matches = ArrayList<Triple<Place, Double, Double>>()
        val totalKm = km
        for (p in stations) {
            if (p.name == from || p.name == to) continue
            val indices = buckets[cell(p.lon) * 1000 + cell(p.lat)] ?: continue
            val scale = cos(Math.toRadians(p.lat))
            var best = radius
            var offset = 0.0
            for (i in indices) {
                val a = points[i]
                val b = points[i + 1]
                val dx = (b.lon - a.lon) * scale
                val dy = b.lat - a.lat
                val denom = dx * dx + dy * dy
                val t =
                    if (denom > 0.0)
                        (((p.lon - a.lon) * scale * dx + (p.lat - a.lat) * dy) / denom)
                            .coerceIn(0.0, 1.0)
                    else 0.0
                val projLat = a.lat + (b.lat - a.lat) * t
                val projLon = a.lon + (b.lon - a.lon) * t
                val d = haversineKm(p.lat, p.lon, projLat, projLon)
                if (d < best) {
                    best = d
                    offset = cumulative[i] + (cumulative[i + 1] - cumulative[i]) * t
                }
            }
            if (best < radius && offset > 0.3 && offset < totalKm - 0.3) {
                matches.add(Triple(p, offset / totalKm, best))
            }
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

    // Reusable primitive scratch buffers for zero-allocation Dijkstra / BFS (guarded by @Synchronized).
    private val seen: IntArray
    private val scores: IntArray
    private val parent: IntArray
    private var generation = 0
    private var heapV = IntArray(256)
    private var heapD = IntArray(256)
    private val reachCache = LinkedHashMap<Int, BitSet>(8, .75f, true)

    init {
        val stream = bytes.inputStream()
        val data = DataInputStream(stream)
        require(data.readInt() == 0x46545232)
        val vertices = data.readInt()
        head = IntArray(vertices) { -1 }
        val n = data.readInt()
        terminal = IntArray(data.readInt()) { data.readInt() }
        next = IntArray(n * 2)
        targets = IntArray(n * 2)
        costs = IntArray(n)
        offsets = IntArray(n + 1)
        seen = IntArray(vertices)
        scores = IntArray(vertices)
        parent = IntArray(vertices)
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

    private fun nextGeneration(): Int {
        val nextGen = ++generation
        if (nextGen == 0) {
            seen.fill(0)
            generation = 1
            return 1
        }
        return nextGen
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

    /** Fast directed reachability check without decoding any edge geometry. */
    @Synchronized
    fun canReach(from: Int, to: Int): Boolean {
        val a = terminal[from]
        val b = terminal[to]
        if (a < 0 || b < 0 || a == b) return false
        val cached = reachCache[a]
        if (cached != null) return cached.get(b)

        val bits = BitSet(head.size)
        val gen = nextGeneration()
        var qHead = 0
        var qTail = 0
        if (heapV.size < head.size) heapV = IntArray(head.size)
        val queue = heapV
        seen[a] = gen
        bits.set(a)
        queue[qTail++] = a
        while (qHead < qTail) {
            val u = queue[qHead++]
            var edge = head[u]
            while (edge >= 0) {
                val v = targets[edge]
                if (seen[v] != gen) {
                    seen[v] = gen
                    bits.set(v)
                    queue[qTail++] = v
                }
                edge = next[edge]
            }
        }
        if (reachCache.size >= 8) reachCache.remove(reachCache.keys.first())
        reachCache[a] = bits
        return bits.get(b)
    }

    @Synchronized
    fun find(from: Int, to: Int): Track? {
        val a = terminal[from]
        val b = terminal[to]
        if (a < 0 || b < 0 || a == b) return null
        // Quick reject if cached reachability already knows b is unreachable from a.
        reachCache[a]?.let { if (!it.get(b)) return null }

        val gen = nextGeneration()
        var heapSize = 0

        fun push(vertex: Int, dist: Int) {
            if (heapSize == heapV.size) {
                val newCap = heapV.size * 2
                heapV = heapV.copyOf(newCap)
                heapD = heapD.copyOf(newCap)
            }
            var i = heapSize++
            while (i > 0) {
                val p = (i - 1) ushr 1
                if (heapD[p] <= dist) break
                heapV[i] = heapV[p]
                heapD[i] = heapD[p]
                i = p
            }
            heapV[i] = vertex
            heapD[i] = dist
        }

        seen[a] = gen
        scores[a] = 0
        parent[a] = -1
        push(a, 0)

        while (heapSize > 0) {
            val u = heapV[0]
            val d = heapD[0]
            val lastIdx = --heapSize
            if (lastIdx > 0) {
                val lv = heapV[lastIdx]
                val ld = heapD[lastIdx]
                var i = 0
                val half = lastIdx ushr 1
                while (i < half) {
                    var child = (i shl 1) + 1
                    val right = child + 1
                    if (right < lastIdx && heapD[right] < heapD[child]) child = right
                    if (ld <= heapD[child]) break
                    heapV[i] = heapV[child]
                    heapD[i] = heapD[child]
                    i = child
                }
                heapV[i] = lv
                heapD[i] = ld
            }
            if (u == b) break
            if (d != scores[u]) continue
            var edge = head[u]
            while (edge >= 0) {
                val v = targets[edge]
                val cost = d + costs[edge ushr 1]
                if (seen[v] != gen || cost < scores[v]) {
                    seen[v] = gen
                    scores[v] = cost
                    parent[v] = edge
                    push(v, cost)
                }
                edge = next[edge]
            }
        }
        if (seen[b] != gen || parent[b] < 0) return null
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
    private val cache = LinkedHashMap<Long, Track?>(64, .75f, true)

    private fun pairKey(a: Int, b: Int): Long = (a.toLong() shl 32) or (b.toLong() and 0xFFFFFFFFL)

    fun canReach(a: Station, b: Station): Boolean {
        val ai = indices.getValue(a.name)
        val bi = indices.getValue(b.name)
        return network.canReach(ai, bi)
    }

    @Synchronized
    fun find(a: Station, b: Station): Track? {
        val ai = indices.getValue(a.name)
        val bi = indices.getValue(b.name)
        val key = pairKey(ai, bi)
        if (key in cache) return cache[key]
        val result = network.find(ai, bi)
        if (cache.size >= 64) cache.remove(cache.keys.first())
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

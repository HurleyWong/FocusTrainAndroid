package cn.focustrain.journey

import java.io.InputStream
import java.util.Locale

data class Train(val number: String, val depart: Int, val arrive: Int, val stops: List<String>) {
    val duration
        get() = (arrive - depart) * 60000L

    private fun time(t: Int) = String.format(Locale.ROOT, "%02d:%02d", t / 60 % 24, t % 60)

    val times
        get() =
            time(depart) +
                " → " +
                time(arrive) +
                when (val days = arrive / 1440 - depart / 1440) {
                    0 -> ""
                    else -> " +${days}天"
                }
}

/**
 * Each row is a verified service, followed by stops in timetable order. Keeps an inverted
 * station-to-rows index so queries only touch services actually serving the station(s).
 */
class Timetable(stream: InputStream) {
    private val serviceRows: Array<String>
    val day: String
    private val byStation: HashMap<String, IntArray>

    init {
        val lines = stream.bufferedReader().use { it.readLines() }
        day = lines.first()
        val count = (lines.size - 1).coerceAtLeast(0)
        serviceRows = Array(count) { lines[it + 1] }

        // Build compact inverted index: station name -> ascending row indices.
        val lists = HashMap<String, IntBuf>(1024)
        for (rowIdx in 0 until count) {
            val row = serviceRows[rowIdx]
            val firstTab = row.indexOf('\t')
            if (firstTab < 0) continue
            var pos = row.indexOf('\t', firstTab + 1)
            while (pos >= 0 && pos + 1 < row.length) {
                val comma = row.indexOf(',', pos + 1)
                if (comma < 0) break
                val name = row.substring(pos + 1, comma)
                var buf = lists[name]
                if (buf == null) {
                    buf = IntBuf()
                    lists[name] = buf
                }
                buf.add(rowIdx)
                pos = row.indexOf('\t', comma + 1)
            }
        }
        val index = HashMap<String, IntArray>(lists.size * 2)
        for ((k, v) in lists) index[k] = v.toIntArray()
        byStation = index
    }

    private class IntBuf {
        var data = IntArray(8)
        var size = 0

        fun add(v: Int) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = v
        }

        fun toIntArray(): IntArray = if (size == data.size) data else data.copyOf(size)
    }

    private fun parseInt(s: String, start: Int, end: Int): Int {
        var v = 0
        for (k in start until end) {
            v = v * 10 + (s[k] - '0')
        }
        return v
    }

    fun direct(from: String, to: String): List<Train> {
        if (from == to) return emptyList()
        val aRows = byStation[from] ?: return emptyList()
        val bRows = byStation[to] ?: return emptyList()
        val startKey = "\t$from,"
        val endKey = "\t$to,"
        val out = ArrayList<Train>()

        // Two-pointer sorted intersection over ascending row indices (zero allocations).
        var ia = 0
        var ib = 0
        while (ia < aRows.size && ib < bRows.size) {
            val ra = aRows[ia]
            val rb = bRows[ib]
            when {
                ra < rb -> ia++
                rb < ra -> ib++
                else -> {
                    ia++
                    ib++
                    val row = serviceRows[ra]
                    val i = row.indexOf(startKey)
                    if (i < 0) continue
                    val j = row.indexOf(endKey, i + startKey.length)
                    if (j < 0) continue

                    // from stop format: \t<from>,<arr>,<dep>\t
                    val aComma1 = i + startKey.length - 1
                    val aComma2 = row.indexOf(',', aComma1 + 1)
                    val aTab = row.indexOf('\t', aComma2 + 1)
                    val depart = parseInt(row, aComma2 + 1, aTab)

                    // to stop format: \t<to>,<arr>,<dep>
                    val bArrStart = j + endKey.length
                    val bComma2 = row.indexOf(',', bArrStart)
                    val arrive = parseInt(row, bArrStart, bComma2)

                    val stops = ArrayList<String>()
                    var p = aTab
                    while (p in 0 until j) {
                        val c = row.indexOf(',', p + 1)
                        if (c < 0 || c >= j) break
                        stops.add(row.substring(p + 1, c))
                        p = row.indexOf('\t', c + 1)
                    }

                    val numEnd = row.indexOf('\t')
                    out.add(Train(row.substring(0, numEnd), depart, arrive, stops))
                }
            }
        }
        out.sortBy { it.depart % 1440 }
        return out
    }

    // Scan only services calling at `from`. Retain the closest run per destination
    // that fits the budget. A longer alternative is offered only if none fit.
    fun suggestions(from: String, budget: Int, eligible: Set<String>): List<Suggestion> {
        require(budget > 0)
        val rowsForOrigin = byStation[from] ?: return emptyList()
        val key = "\t$from,"
        val options = HashMap<String, Suggestion>()

        for (rowIdx in rowsForOrigin) {
            val row = serviceRows[rowIdx]
            val at = row.indexOf(key)
            if (at < 0) continue
            val firstComma = at + key.length - 1
            val secondComma = row.indexOf(',', firstComma + 1)
            var nextTab = row.indexOf('\t', secondComma + 1)
            if (nextTab < 0) continue
            val depart = parseInt(row, secondComma + 1, nextTab)
            var number: String? = null

            while (nextTab >= 0 && nextTab + 1 < row.length) {
                val c1 = row.indexOf(',', nextTab + 1)
                if (c1 < 0) break
                val c2 = row.indexOf(',', c1 + 1)
                val endTab = row.indexOf('\t', c2 + 1)
                val station = row.substring(nextTab + 1, c1)
                if (station != from && station in eligible) {
                    val minutes = parseInt(row, c1 + 1, c2) - depart
                    if (minutes > 0) {
                        val prev = options[station]?.minutes
                        if (
                            prev == null ||
                                !(if (prev <= budget) minutes > budget || minutes <= prev
                                else minutes >= prev)
                        ) {
                            val trainNo = number ?: row.substring(0, row.indexOf('\t')).also { number = it }
                            options[station] = Suggestion(station, trainNo, minutes, depart)
                        }
                    }
                }
                nextTab = endTab
            }
        }
        val within = options.values.filter { it.minutes <= budget }
        return if (within.isEmpty()) options.values.sortedBy { it.minutes }.take(5)
        else within.sortedWith(compareByDescending<Suggestion> { it.minutes }.thenBy { it.station })
    }

    fun connections(name: String, outbound: Boolean): Set<String> {
        val rowsForStation = byStation[name] ?: return emptySet()
        val key = "\t$name,"
        val result = HashSet<String>(128)
        for (rowIdx in rowsForStation) {
            val row = serviceRows[rowIdx]
            val at = row.indexOf(key)
            if (at < 0) continue
            if (outbound) {
                var p = row.indexOf('\t', at + key.length)
                while (p >= 0 && p + 1 < row.length) {
                    val c = row.indexOf(',', p + 1)
                    if (c < 0) break
                    result.add(row.substring(p + 1, c))
                    p = row.indexOf('\t', c + 1)
                }
            } else {
                val firstTab = row.indexOf('\t')
                if (firstTab < 0) continue
                var p = row.indexOf('\t', firstTab + 1)
                while (p in 0 until at) {
                    val c = row.indexOf(',', p + 1)
                    if (c < 0 || c >= at) break
                    result.add(row.substring(p + 1, c))
                    p = row.indexOf('\t', c + 1)
                }
            }
        }
        return result
    }
}

data class Suggestion(val station: String, val number: String, val minutes: Int, val depart: Int)

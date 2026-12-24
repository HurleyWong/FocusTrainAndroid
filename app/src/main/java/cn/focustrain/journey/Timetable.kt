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
 * Each row is a verified service, followed by stops in timetable order. Keep the full day's data
 * compact. Only parse times for matching trains.
 */
class Timetable(stream: InputStream) {
    private val rows = stream.bufferedReader().use { it.readLines() }
    val day = rows.first()

    fun direct(from: String, to: String): List<Train> {
        val start = "\t$from,"
        val end = "\t$to,"
        return rows
            .mapNotNull { row ->
                val i = row.indexOf(start)
                if (i < 0 || from == to) return@mapNotNull null
                val j = row.indexOf(end, i + 1)
                if (j < 0) return@mapNotNull null
                val depart =
                    row.substring(i + start.length, row.indexOf('\t', i + 1))
                        .substringAfter(',')
                        .toInt()
                val arrive = row.substring(j + end.length, row.indexOf(',', j + end.length)).toInt()
                val stops =
                    row.substring(i + 1, j).split('\t').drop(1).map { it.substringBefore(',') }
                Train(row.substringBefore('\t'), depart, arrive, stops)
            }
            .sortedBy { it.depart % 1440 }
    }

    // Scan each service only once. Retain the closest run per destination
    // that fits the budget. A longer alternative is offered only if none fit.
    fun suggestions(from: String, budget: Int, eligible: Set<String>): List<Suggestion> {
        require(budget > 0)
        val key = "\t$from,"
        val options = mutableMapOf<String, Suggestion>()
        for (row in rows) {
            val at = row.indexOf(key)
            if (at < 0) continue
            val calls = row.substring(at + 1).split('\t')
            val depart = calls[0].substringAfterLast(',').toInt()
            for (i in 1 until calls.size) {
                val (station, arrival) = calls[i].split(',')
                if (station == from || station !in eligible) continue
                val minutes = arrival.toInt() - depart
                if (minutes <= 0) continue
                val prev = options[station]?.minutes
                if (
                    prev != null &&
                        (if (prev <= budget) minutes > budget || minutes <= prev
                        else minutes >= prev)
                )
                    continue
                options[station] = Suggestion(station, row.substringBefore('\t'), minutes, depart)
            }
        }
        val within = options.values.filter { it.minutes <= budget }
        return if (within.isEmpty()) options.values.sortedBy { it.minutes }.take(5)
        else within.sortedWith(compareByDescending<Suggestion> { it.minutes }.thenBy { it.station })
    }

    fun connections(name: String, outbound: Boolean): Set<String> = buildSet {
        val key = "\t$name,"
        for (row in rows) {
            val at = row.indexOf(key)
            if (at < 0) continue
            val section =
                if (outbound) row.substring(at + 1).split('\t').drop(1)
                else row.substring(0, at).split('\t').drop(2)
            section.forEach { add(it.substringBefore(',')) }
        }
    }
}

data class Suggestion(val station: String, val number: String, val minutes: Int, val depart: Int)

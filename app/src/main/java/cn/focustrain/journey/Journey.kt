package cn.focustrain.journey

import java.util.Locale
import kotlin.math.*

data class Place(val name: String, val lat: Double, val lon: Double) {
    fun distance(other: Place): Double {
        val dy = Math.toRadians(other.lat - lat)
        val dx = Math.toRadians(other.lon - lon)
        val h =
            sin(dy / 2).pow(2) +
                cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sin(dx / 2).pow(2)
        return 12742 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun between(other: Place, f: Double) =
        Place("", lat + (other.lat - lat) * f, lon + (other.lon - lon) * f)
}

data class Station(
    val point: Place,
    val code: String,
    val city: String,
    val province: String,
    val spelling: String,
    val estimate: Boolean,
) {
    val name
        get() = point.name

    fun matches(query: String) =
        listOf(name, code, city, province, spelling).any { it.contains(query.trim(), true) }

    companion object {
        fun parse(line: String): Station {
            val a = line.split('\t')
            return Station(
                Place(a[0], a[6].toDouble(), a[7].toDouble()),
                a[1],
                a[2],
                a[3],
                a[4] + " " + a[5],
                a[8] == "1",
            )
        }
    }
}

enum class Vehicle(val title: String) {
    FAST("高铁"),
    EMU("动车"),
    CITY("城际"),
    LOCAL("市郊"),
    ORDINARY("普速"),
    TRAIN("列车"),
    LEGACY("历史旅程");

    companion object {
        fun forNumber(number: String) =
            when (number.firstOrNull()) {
                'G' -> FAST
                'C' -> CITY
                'D' -> EMU
                'S' -> LOCAL
                'Z',
                'T',
                'K',
                'Y' -> ORDINARY
                null -> LEGACY
                else -> TRAIN
            }
    }
}

enum class Sound(val title: String) {
    RAIL("铁轨声"),
    RAIN("细雨声"),
    SURF("海浪声"),
    MUTE("静音"),
}

data class Route(
    val a: Station,
    val b: Station,
    val number: String = "",
    val track: Track? = null,
    val recordedKm: Double? = null,
    val train: Train? = null,
    val scheduledDuration: Long = 0L,
) {
    val km = recordedKm ?: track?.km ?: 0.0
    val vehicle = Vehicle.forNumber(number)
    val trainDuration = train?.duration ?: scheduledDuration
    val label
        get() = a.name + " → " + b.name

    val length
        get() = if (km > 0.0) String.format(Locale.US, "%.1f km", km) else "暂无连通轨迹"

    val description
        get() =
            when {
                train == null -> "当前时刻表暂无直达车次，请更换车站。"
                track == null -> "铁路轨迹未连通，请更换车站或车次。"
                else -> {
                    val from = a.point.distance(track.points.first())
                    val to = b.point.distance(track.points.last())
                    val gap =
                        if (max(from, to) >= .25) " 起终点距站点约 %.1f / %.1f km。".format(from, to)
                        else ""
                    "$number · ${train.times}。按铁路网估算路线，附近车站不一定停靠。" + gap + " 点城市或地图标注，查看当地旅行笔记。"
                }
            }
}

data class Journey(
    val route: Route,
    val duration: Long,
    val start: Long,
    val pausedAt: Long = 0,
    val pausedTotal: Long = 0,
    val purpose: Purpose = Purpose.FREE,
    val stoppedAt: Long? = null,
    val creditDate: java.time.LocalDate? = null,
    val note: String = "",
) {
    val cancelled
        get() = stoppedAt != null

    val elapsed
        get() = if (stoppedAt == null) duration else duration - remaining(stoppedAt)

    val delay
        get() = pausedTotal + if (stoppedAt != null && paused) max(0L, stoppedAt - pausedAt) else 0L

    val paused
        get() = pausedAt != 0L

    val end
        get() = start + duration + pausedTotal

    fun remaining(now: Long) = (end - (if (paused) pausedAt else now)).coerceIn(0, duration)

    fun progress(now: Long) = 1.0 - remaining(now).toDouble() / duration

    fun toggle(now: Long) =
        if (paused) copy(pausedAt = 0, pausedTotal = pausedTotal + max(0, now - pausedAt))
        else if (remaining(now) > 0) copy(pausedAt = now) else this
}

fun clock(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    else String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

fun span(ms: Long): String {
    val m = ms / 60000
    return if (m == 0L) "${(ms+999)/1000} 秒"
    else if (m < 60) "$m 分钟" else "${m/60} 小时" + if (m % 60 != 0L) " ${m%60} 分" else ""
}

package cn.focustrain.journey

import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

internal val FMT_STAMP_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yy.MM.dd")
internal val FMT_TICKET_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd   HH:mm")
internal val FMT_ATLAS_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")

internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dy = Math.toRadians(lat2 - lat1)
    val dx = Math.toRadians(lon2 - lon1)
    val sDy = sin(dy * 0.5)
    val sDx = sin(dx * 0.5)
    val h = sDy * sDy + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sDx * sDx
    return 12742.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

data class Place(val name: String, val lat: Double, val lon: Double) {
    fun distance(other: Place): Double = haversineKm(lat, lon, other.lat, other.lon)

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

    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return name.contains(q, true) ||
            code.contains(q, true) ||
            city.contains(q, true) ||
            province.contains(q, true) ||
            spelling.contains(q, true)
    }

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

enum class Sound(val title: String, val subtitle: String, val category: String) {
    RAIL("铁轨声", "双转向架节律与温暖车厢低鸣", "旅途场景"),
    NIGHT_TRAIN("夜雨列车", "卧铺柔和铁轨与窗畔细雨", "旅途场景"),
    RAIN("细雨声", "立体声檐下雨幕与清脆水滴", "自然白噪"),
    SURF("海浪声", "潮汐涌动与沙滩退浪沙沙", "自然白噪"),
    FIRE("壁炉炭火", "暖木火焰低鸣与细碎火星", "自然白噪"),
    FOREST("山林微风", "松涛穿林与树叶轻摇", "自然白噪"),
    STREAM("山间溪流", "潺潺流水与石间清泉水泡", "自然白噪"),
    NIGHT("夏夜虫鸣", "晚风轻拂与远野静谧虫鸣", "自然白噪"),
    BROWN("深海棕噪", "温暖低频包裹 · 抗疲劳专注", "纯白噪音"),
    MUTE("静音", "关闭旅途环境音", "静音"),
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

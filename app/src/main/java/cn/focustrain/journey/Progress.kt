package cn.focustrain.journey

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ThemeMode(val title: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class Purpose(val title: String) {
    FREE("自由"),
    STUDY("学习"),
    READ("阅读"),
    WORK("工作"),
    CREATE("创作"),
    REST("休息"),
}

data class Milestone(val distance: Int, val name: String)

val milestones =
    listOf(
        Milestone(100, "初次远行"),
        Milestone(500, "跨城旅人"),
        Milestone(1000, "千里车窗"),
        Milestone(3000, "山河漫游"),
        Milestone(5000, "纵横南北"),
        Milestone(10000, "万里长途"),
        Milestone(40000, "环行地球"),
    )
const val DEFAULT_GOAL = 30

fun localDay(time: Long) = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

data class GoalBook(val changes: Map<LocalDate, Int> = emptyMap()) {
    fun on(day: LocalDate) =
        changes.filterKeys { it <= day }.maxByOrNull { it.key }?.value ?: DEFAULT_GOAL

    fun set(day: LocalDate, minutes: Int): GoalBook {
        require(minutes in 1..720)
        return GoalBook(changes + (day to minutes))
    }
}

class Progress(history: List<Journey>, val today: LocalDate, val goals: GoalBook) {
    val arrived = history.filterNot { it.cancelled }
    val duration = arrived.sumOf { it.duration }
    val km = arrived.sumOf { it.route.km }
    val cities = arrived.groupBy { it.route.b.city }
    val purposes =
        arrived
            .groupBy { it.purpose }
            .mapValues { (_, entries) -> entries.sumOf { it.duration } }
            .entries
            .sortedByDescending { it.value }
    val shortest = arrived.minByOrNull { it.duration }
    val longest = arrived.maxByOrNull { it.duration }
    val next = milestones.firstOrNull { it.distance > km }
    private val byDay =
        arrived
            .groupBy { it.creditDate ?: localDay(it.end) }
            .mapValues { (_, entries) -> entries.sumOf { it.duration } }

    fun minutes(day: LocalDate) = ((byDay[day] ?: 0L) / 60000).toInt()

    fun met(day: LocalDate) = minutes(day) >= goals.on(day)

    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val goal = goals.on(today)
    val done = minutes(today)
    val streak: Int

    init {
        var date = if (met(today)) today else today.minusDays(1)
        var count = 0
        while (met(date)) {
            count++
            date = date.minusDays(1)
        }
        streak = count
    }
}

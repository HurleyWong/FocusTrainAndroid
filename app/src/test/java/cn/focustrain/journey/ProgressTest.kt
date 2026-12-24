package cn.focustrain.journey

import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    private val stations =
        File("src/main/assets/stations.tsv").readLines().map(Station::parse).associateBy { it.name }
    private val day = LocalDate.of(2026, 12, 25)

    private fun ride(daysAgo: Long, mins: Int = 30, to: String = "杭州东") =
        Journey(
            Route(stations.getValue("上海虹桥"), stations.getValue(to), "G7541", recordedKm = 158.8),
            mins * 60000L,
            1000L,
            creditDate = day.minusDays(daysAgo),
        )

    @Test
    fun goalsApplyFromEffectiveDay() {
        val goals = GoalBook().set(day.minusDays(2), 15).set(day, 60)
        val log =
            Progress(listOf(ride(3), ride(2, 15), ride(1, 10), ride(1, 5), ride(0, 30)), day, goals)
        assertEquals(3, log.streak)
        assertEquals(30, log.done)
        assertFalse(log.met(day))
        assertEquals(4, Progress(log.arrived + ride(0), day, goals).streak)
        assertEquals(7, log.week.size)
        assertEquals(day, log.week.last())
        assertEquals(day.minusDays(6), log.week.first())
    }

    @Test
    fun missedDayBreaksStreakAndCancellationsAreSeparate() {
        val journey = ride(1).toggle(21000).copy(stoppedAt = 60000)
        val log = Progress(listOf(ride(2), journey, ride(0, 10)), day, GoalBook())
        assertEquals(0, log.streak)
        assertEquals(20000L, journey.elapsed)
        assertEquals(39000L, journey.delay)
        assertEquals(40 * 60000L, log.duration)
        assertEquals(317.6, log.km, .001)
        assertEquals(1, log.cities.size)
        assertEquals(500, log.next!!.distance)
    }

    @Test
    fun groupedByArrivalCityAndActivity() {
        val a = ride(1, 15, "杭州").copy(purpose = Purpose.READ)
        val b = ride(0, 60).copy(purpose = Purpose.WORK, pausedTotal = 90000L)
        val log = Progress(listOf(a, b), day, GoalBook())
        assertEquals(1, log.cities.size)
        assertEquals(Purpose.WORK, log.purposes.first().key)
        assertEquals(b, log.longest)
        assertEquals(a, log.shortest)
        assertEquals(60, log.done)
        assertEquals(1, log.streak)
    }

    @Test
    fun noTripsNoProgress() {
        val log = Progress(emptyList(), day, GoalBook())
        assertEquals(0, log.streak)
        assertNull(log.longest)
        assertEquals(100, log.next!!.distance)
    }

    @Test
    fun recommendationsMatchTimetableAndDuration() {
        val schedule = Timetable(File("src/main/assets/services.tsv").inputStream())
        val choices = schedule.suggestions("上海虹桥", 25, stations.keys)
        assertTrue(choices.size >= 3)
        assertEquals(25, choices.first().minutes)
        assertEquals(choices.size, choices.distinctBy { it.station }.size)
        assertTrue(choices.all { it.minutes in 1..25 })
        for (c in choices) assertEquals(
            c.minutes * 60000L,
            schedule.direct("上海虹桥", c.station).single { it.number == c.number }.duration,
        )
        assertTrue(schedule.suggestions("渭南南", 35, stations.keys).isEmpty())
    }

    @Test
    fun recommendationsNeverInventFastTrains() {
        val table =
            Timetable(
                "day\nG1\tid\t甲,1361,1361\t乙,1475,1479\t丙,1490,1490\nG2\tid\t甲,50,50\t乙,65,65"
                    .byteInputStream()
            )
        val valid = setOf("乙", "丙")
        assertEquals("G2", table.suggestions("甲", 10, valid).first().number)
        assertEquals("G2", table.suggestions("甲", 100, valid).single().number)
        assertEquals("G1", table.suggestions("甲", 115, valid).single().number)
        assertTrue(table.suggestions("丙", 120, valid).isEmpty())
    }
}

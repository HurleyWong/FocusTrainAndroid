package cn.focustrain.journey

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyTest {
    private val stations =
        File("src/main/assets/stations.tsv").readLines().map { Station.parse(it) }
    private val a = stations.single { it.name == "上海虹桥" }
    private val b = stations.single { it.name == "杭州东" }
    private val bend = Place("拐点", 30.9, 121.3)
    private val track = Track(listOf(a.point, bend, b.point))
    private val r = Route(a, b, "G7541", track)

    @Test
    fun namesAreUniqueAndLocationsInBounds() {
        assertEquals(682, stations.size)
        assertEquals(stations.size, stations.distinctBy { it.name }.size)
        assertEquals(682, stations.distinctBy { it.point.lat to it.point.lon }.size)
        assertEquals(2, stations.count { it.estimate })
        assertTrue(stations.all { it.point.lat in 17.0..55.0 && it.point.lon in 73.0..135.0 })
        assertEquals("苏州市", stations.single { it.name == "昆山南" }.city)
    }

    @Test
    fun searchFields() {
        for (q in listOf("上海", "AOH", "shhq", "HongQiao", "aoh")) assertTrue(a.matches(q))
        assertTrue(b.matches("浙江"))
        assertFalse(b.matches("aoh"))
    }

    @Test
    fun distanceAndCategory() {
        assertEquals(145.9, a.point.distance(b.point), .1)
        assertTrue(r.km > a.point.distance(b.point))
        assertEquals(r.km, Track(track.points.reversed()).km, .0001)
        assertEquals(Vehicle.FAST, r.vehicle)
        assertEquals(Vehicle.ORDINARY, Vehicle.forNumber("Z204"))
        assertEquals(Vehicle.CITY, Vehicle.forNumber("C949"))
        assertEquals(Vehicle.LEGACY, Vehicle.forNumber(""))
    }

    @Test
    fun pauseResumeAndCompletion() {
        val t = Journey(r, 60000, 1000)
        assertEquals(60000L, t.remaining(0))
        val paused = t.toggle(26000)
        assertEquals(35000L, paused.remaining(9200000))
        val again = paused.toggle(36000).toggle(37000).toggle(38000)
        assertEquals(34000L, again.remaining(38000))
        assertEquals(0L, again.remaining(72000))
        assertEquals(1.0, again.progress(90000), 0.0)
        assertFalse(again.toggle(90000).paused)
    }

    @Test
    fun clockRounding() {
        assertEquals("00:01", clock(1))
        assertEquals("00:00", clock(0))
        assertEquals("1:00:00", clock(3600000))
        assertEquals("100:00:00", clock(360000000))
    }

    @Test
    fun alongRouteIsOrdered() {
        val p =
            track.along(
                listOf(
                    track.position(.85).copy(name = "后"),
                    bend,
                    a.point,
                    b.point,
                    Place("远方", 44.0, 110.0),
                ),
                a.name,
                b.name,
            )
        assertEquals(listOf("拐点", "后"), p.map { it.first.name })
        assertEquals(.85, p.last().second, .001)
    }

    @Test
    fun markerUsesArcLengthAndClamps() {
        val position = track.position(a.point.distance(bend) / track.km)
        assertTrue(position.distance(bend) < .0001)
        assertEquals(a.point, track.position(-1.0))
        assertEquals(b.point, track.position(1.5))
        assertTrue(track.position(.5).distance(a.point.between(b.point, .5)) > 5)
    }

    @Test
    fun missingTrackHasNoSyntheticMileage() {
        assertEquals(0.0, Route(a, b, "G7541").km, 0.0)
        assertEquals(0L, Route(a, b, "G7541").trainDuration)
        assertEquals(145.9, Route(a, b, "G7541", recordedKm = 145.9).km, .01)
    }
}

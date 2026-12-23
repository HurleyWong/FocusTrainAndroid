package cn.focustrain.journey

import java.io.*
import org.junit.Assert.*
import org.junit.Test

class NetworkTest {
    private val folder = File("src/main/assets")
    private val stations = File(folder, "stations.tsv").readLines().map(Station::parse)
    private val planner = Planner(stations) { File(folder, "graph0.bin").inputStream() }

    private fun station(name: String) = stations.single { it.name == name }

    @Test
    fun directedJunctionAndReversedEdge() {
        // 0 <-> 1 -> 2. First edge stored in the reverse order.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            listOf(0x46545232, 3, 2, 4, 0, 1, 2, -1).forEach(out::writeInt)
            listOf(1, 0, -10, 4).forEach(out::writeInt)
            out.write(byteArrayOf(2, 2, 1, 1))
            listOf(1, 2, 15, 4).forEach(out::writeInt)
            out.write(byteArrayOf(2, 2, 0, 2))
        }
        val graph = Network(bytes.toByteArray().inputStream())
        val path = graph.find(0, 2)!!
        assertEquals(3, path.points.size)
        assertEquals(.00002, path.points.last().lon, .000001)
        assertNull(graph.find(2, 0))
        assertNull(graph.find(3, 0))
        assertNull(graph.find(0, 0))
    }

    @Test
    fun connectedRailRoutes() {
        for ((from, to) in
            listOf(
                "上海虹桥" to "杭州东",
                "北京南" to "上海虹桥",
                "广州南" to "深圳北",
                "成都东" to "重庆北",
                "广州南" to "珠海",
            )) {
            val a = station(from)
            val b = station(to)
            val track = checkNotNull(planner.find(a, b)) { "$from - $to" }
            val back = checkNotNull(planner.find(b, a))
            val direct = a.point.distance(b.point)
            println("$from → $to: ${track.km} km, ${track.points.size} samples, chord $direct")
            assertTrue(track.points.size > 20)
            assertTrue(track.km > direct && track.km < direct * 1.7)
            assertEquals(track.km, back.km, .5)
            assertTrue(track.points.first().distance(a.point) < 1.5)
            assertTrue(track.points.last().distance(b.point) < 1.5)
            assertTrue(
                (1..99).any {
                    track.position(it * .01).distance(a.point.between(b.point, it * .01)) > 1.0
                }
            )
        }
    }

    @Test
    fun railAndUnmatchedStations() {
        val a = station("上海虹桥")
        val b = station("杭州东")
        val track = checkNotNull(planner.find(a, b))
        assertTrue(track.km in 145.0..255.0)
        assertNull(planner.find(station("渭南南"), a))
        val via = planner.via(listOf(a, station("嘉兴南"), b))!!
        assertEquals(track.points.first(), via.points.first())
        assertEquals(track.points.last(), via.points.last())
        val places =
            File(folder, "points.tsv").readLines().map {
                val t = it.split('\t')
                Place(t[0], t[1].toDouble(), t[2].toDouble())
            }
        val stops = track.along(places, a.name, b.name)
        println(stops.map { it.first.name })
        assertTrue(stops.zipWithNext().all { it.first.second < it.second.second })
        assertTrue(stops.any { it.first.name == "嘉兴南" })
    }
}

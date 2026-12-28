package cn.focustrain.journey

import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TravelAtlasTest {
    private val assets = File("src/main/assets")
    private val stations = File(assets, "stations.tsv").readLines().map { Station.parse(it) }
    private val byName = stations.associateBy { it.name }
    private val planner = Planner(stations) { File(assets, "graph0.bin").inputStream() }

    private fun trip(
        from: String,
        to: String,
        number: String,
        km: Double,
        minutes: Long,
        day: LocalDate,
        cancelled: Boolean = false,
    ): Journey {
        val start = day.toEpochDay() * 86_400_000L + 36_000_000L
        return Journey(
            route = Route(byName.getValue(from), byName.getValue(to), number, recordedKm = km),
            duration = minutes * 60_000L,
            start = start,
            stoppedAt = if (cancelled) start + 10_000L else null,
            creditDate = day,
        )
    }

    @Test
    fun emptyHistoryProducesChinaDefaultAtlas() {
        val atlas = buildTravelAtlas(emptyList())
        assertTrue(atlas.isEmpty)
        assertEquals(0, atlas.totalTrips)
        assertEquals(0, atlas.cityCount)
        assertEquals(0, atlas.provinceCount)
        assertNull(atlas.firstDate)
        assertTrue(atlas.maxLat > atlas.minLat)
        assertTrue(atlas.maxLon > atlas.minLon)
    }

    @Test
    fun aggregatesCorridorsExcludesCancelledAndResolvesRealTracks() {
        val d1 = LocalDate.of(2026, 12, 20)
        val d2 = LocalDate.of(2026, 12, 24)
        val d3 = LocalDate.of(2026, 12, 28)
        val history =
            listOf(
                trip("上海虹桥", "杭州东", "G7541", 158.8, 25, d1),
                trip("杭州东", "上海虹桥", "G7541", 158.8, 25, d2),
                trip("天津南", "北京南", "G102", 122.0, 30, d3),
                trip("上海虹桥", "南京南", "G10", 295.0, 45, d3, cancelled = true),
            )

        val atlas =
            buildTravelAtlas(history) { a, b, _ ->
                planner.find(a, b)?.points ?: listOf(a.point, b.point)
            }

        assertFalse(atlas.isEmpty)
        assertEquals(3, atlas.totalTrips)
        assertEquals(158.8 + 158.8 + 122.0, atlas.totalKm, 0.01)
        assertEquals(80 * 60_000L, atlas.totalDurationMs)
        assertEquals(d1, atlas.firstDate)
        assertEquals(d3, atlas.lastDate)
        // Shanghai-Hangzhou round trips share a corridor leg with trips = 2
        assertEquals(2, atlas.legs.size)
        val shHz = atlas.legs.single { it.km == 158.8 }
        assertEquals(2, shHz.trips)
        assertTrue("Expected real OSM rail polyline points", shHz.points.size > 10)
        // Arrived cities: Hangzhou, Shanghai, Beijing (Tianjin is origin-only, Nanjing was cancelled)
        assertEquals(3, atlas.cityCount)
        assertEquals(4, atlas.provinceCount)
        assertEquals(3, atlas.featuredStamps.size)
        assertFalse(atlas.nodes.any { it.displayName == "南京" })
    }

    @Test
    fun simplifyTrackPreservesEndpointsAndReducesDenseVertices() {
        val raw = (0..100).map { i -> Place("", 30.0 + i * 0.001, 120.0 + i * 0.001) }
        val simple = simplifyTrackPoints(raw, minStepDeg = 0.01)
        assertEquals(raw.first(), simple.first())
        assertEquals(raw.last(), simple.last())
        assertTrue(simple.size < raw.size / 4)
    }

    @Test
    fun allAtlasStylesHaveValidPalettes() {
        for (style in AtlasStyle.entries) {
            val p = atlasPalette(style)
            assertNotEquals(p.matteBg, p.ink)
            assertNotEquals(p.mapWater, p.mapLand)
        }
    }
}

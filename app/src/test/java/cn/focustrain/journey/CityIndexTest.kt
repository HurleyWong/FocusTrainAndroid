package cn.focustrain.journey

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CityIndexTest {
    private val assets = File("src/main/assets")
    private val cities = CityIndex(File(assets, "cities.tsv").inputStream())

    @Test
    fun everyStationAndStopHasALocalCity() {
        val names = mutableSetOf<String>()
        for (file in listOf("stations.tsv", "points.tsv")) File(assets, file).forEachLine {
            names.add(it.substringBefore('\t'))
        }
        File(assets, "services.tsv").forEachLine { row ->
            row.split('\t').drop(2).forEach { names.add(it.substringBefore(',')) }
        }
        assertTrue(names.size > 3000)
        assertEquals(emptyList<String>(), names.filter { cities[it]?.name.isNullOrBlank() })
        assertNull(cities["不存在的车站"])
    }

    @Test
    fun queryIsAlwaysBasedOnCity() {
        for ((stop, city) in
            mapOf(
                "上海虹桥" to "上海",
                "嘉善南" to "嘉兴",
                "香港西九龙" to "香港",
                "深圳北" to "深圳",
                "昆山南" to "苏州",
                "泰山" to "泰安",
                "临平南" to "杭州",
            )) {
            assertEquals("$city 旅行", cities[stop]?.keyword)
        }
    }

    @Test
    fun groupScheduledStopsByCityInTravelOrder() {
        val train =
            Timetable(File(assets, "services.tsv").inputStream()).direct("上海虹桥", "杭州东").single {
                it.number == "G7541"
            }
        val groups = cities.groups(listOf("上海虹桥") + train.stops + "杭州东")
        assertEquals(listOf("上海", "嘉兴", "杭州"), groups.keys.map { it.name })
        assertEquals(listOf("临平南", "杭州东"), groups[City("杭州")])
    }
}

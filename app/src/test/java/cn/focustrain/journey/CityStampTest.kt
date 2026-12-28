package cn.focustrain.journey

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CityStampTest {
    private val stations =
        File("src/main/assets/stations.tsv").readLines().map { Station.parse(it) }

    @Test
    fun everyStationCityHasDistinctiveValidStampSpec() {
        val byCity = stations.groupBy { it.city }
        assertTrue(byCity.size >= 300)

        val shapes = mutableSetOf<StampShape>()
        val inks = mutableSetOf<StampInk>()
        val emblems = mutableSetOf<StampEmblem>()

        for ((city, list) in byCity) {
            val province = list.first().province
            val spec = cityStampSpec(city, province)
            assertEquals(spec, cityStampSpec(city, province))
            assertTrue("Empty displayName for $city", spec.displayName.isNotBlank())
            assertTrue("Empty epithet for $city", spec.epithet.isNotBlank())
            assertTrue("Empty landmarkTitle for $city", spec.landmarkTitle.isNotBlank())
            assertTrue(spec.tiltDegrees in -7f..7f)
            shapes += spec.shape
            inks += spec.ink
            emblems += spec.emblem
        }

        assertEquals(StampShape.entries.size, shapes.size)
        assertEquals(StampInk.entries.size, inks.size)
        assertTrue("Expected rich emblem variety, got ${emblems.size}", emblems.size >= 30)
    }

    @Test
    fun flagshipCitiesHaveUniqueCuratedLandmarks() {
        val beijing = cityStampSpec("北京", "北京市")
        val shanghai = cityStampSpec("上海", "上海市")
        val hangzhou = cityStampSpec("杭州市", "浙江省")
        val chengdu = cityStampSpec("成都市", "四川省")
        val xian = cityStampSpec("西安市", "陕西省")
        val guilin = cityStampSpec("桂林市", "广西壮族自治区")
        val harbin = cityStampSpec("哈尔滨市", "黑龙江省")
        val lhasa = cityStampSpec("拉萨市", "西藏自治区")
        val sanya = cityStampSpec("三亚市", "海南省")

        assertEquals(StampEmblem.TEMPLE_OF_HEAVEN, beijing.emblem)
        assertEquals("京华", beijing.epithet)
        assertEquals(StampEmblem.ORIENTAL_PEARL, shanghai.emblem)
        assertEquals("申城", shanghai.epithet)
        assertEquals(StampEmblem.THREE_POOLS_MOON, hangzhou.emblem)
        assertEquals("钱塘", hangzhou.epithet)
        assertEquals(StampEmblem.PANDA_BAMBOO, chengdu.emblem)
        assertEquals(StampEmblem.WILD_GOOSE_PAGODA, xian.emblem)
        assertEquals(StampEmblem.KARST_PEAKS_BOAT, guilin.emblem)
        assertEquals(StampEmblem.SOPHIA_SNOWFLAKE, harbin.emblem)
        assertEquals(StampEmblem.POTALA_PALACE, lhasa.emblem)
        assertEquals(StampEmblem.PALM_SUNSET, sanya.emblem)

        val flagshipSpecs = listOf(beijing, shanghai, hangzhou, chengdu, xian, guilin, harbin, lhasa, sanya)
        assertEquals(flagshipSpecs.size, flagshipSpecs.map { it.emblem }.distinct().size)
        assertTrue(flagshipSpecs.map { it.shape }.distinct().size >= 5)
        assertTrue(flagshipSpecs.map { it.ink }.distinct().size >= 6)
    }

    @Test
    fun cleanCityNameHandlesPrefecturesAndSuffixes() {
        assertEquals("杭州", cleanCityName("杭州市"))
        assertEquals("大理", cleanCityName("大理白族自治州"))
        assertEquals("呼伦贝尔", cleanCityName("呼伦贝尔市"))
        assertEquals("延边", cleanCityName("延边州"))
        assertEquals("喀什", cleanCityName("喀什地区"))
        assertEquals("乐东", cleanCityName("乐东黎族自治县"))
        assertEquals("上海", cleanCityName("上海"))
    }
}

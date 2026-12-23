package cn.focustrain.journey

import androidx.compose.ui.geometry.Offset
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class MapTrainTest {
    val table = Timetable(File("src/main/assets/services.tsv").inputStream())

    @Test
    fun directionAndTimes() {
        val train = table.direct("上海虹桥", "杭州东").single { it.number == "G7541" }
        assertEquals("05:52 → 06:51", train.times)
        assertEquals(listOf("桐乡", "临平南"), train.stops)
        assertEquals(59 * 60000L, train.duration)
        assertFalse(table.direct("杭州东", "上海虹桥").any { it.number == "G7541" })
        assertFalse(table.direct("上海", "杭州").any { it.number == "G7541" })
        assertTrue(table.direct("上海虹桥", "上海虹桥").isEmpty())
        assertTrue(table.direct("上海虹桥", "渭南南").isEmpty())
        assertTrue("杭州东" in table.connections("上海虹桥", true))
        assertTrue("上海虹桥" in table.connections("杭州东", false))
    }

    @Test
    fun intercityAndMultipleDepartures() {
        assertTrue(table.direct("广州南", "珠海").any { it.number.startsWith('C') })
        val rows = File("src/main/assets/services.tsv").readLines().drop(1)
        val numbers = mutableSetOf<String>()
        for (row in rows) {
            val fields = row.split('\t')
            assertTrue(numbers.add(fields[0]))
            assertTrue(fields[1].isNotBlank())
            var previous = -1
            for (field in fields.drop(2)) {
                val (name, arr, dep) = field.split(',')
                assertTrue(name.isNotEmpty())
                assertTrue(arr.toInt() > previous)
                assertTrue(dep.toInt() >= arr.toInt())
                previous = dep.toInt()
            }
        }
    }

    @Test
    fun overnight() {
        val t = table.direct("哈尔滨", "北京").single { it.number == "Z204" }
        assertEquals("19:40 → 06:04 +1天", t.times)
        assertEquals(624 * 60000L, t.duration)
    }

    @Test
    fun pinchAtMovingAnchorAndClamp() {
        val camera = Camera(2f, Offset(10f, -20f))
        val anchor = Offset(120f, 80f)
        val drag = Offset(-30f, 11f)
        val next = camera.transform(anchor, drag, 5f, 4f, Offset(1000f, 1000f))
        assertEquals(4f, next.zoom, 0f)
        assertEquals((anchor - camera.pan) / camera.zoom, (anchor + drag - next.pan) / next.zoom)
        val back = next.transform(anchor + drag, -drag, .5f, 4f, Offset(1000f, 1000f))
        assertEquals(camera, back)
    }

    @Test
    fun cachedAndLivePixelsMatch() {
        val old = Projection(128.0, Offset(350f, 610f))
        val new = Projection(320.0, Offset(-110f, 120f))
        val point = Offset(1.25f, -1.5f)
        val pixel = old.center + point * old.unit.toFloat()
        val actual = pixel * (new.unit / old.unit).toFloat() + new.translationFrom(old)
        assertEquals(new.center + point * new.unit.toFloat(), actual)
    }
}

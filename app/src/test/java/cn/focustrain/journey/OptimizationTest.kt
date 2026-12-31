package cn.focustrain.journey

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.Inflater
import org.junit.Assert.*
import org.junit.Test

class OptimizationTest {
    private val assets = File("src/main/assets")

    @Test
    fun contextAtlasV2IndexAndAllTilesDecodeCleanly() {
        val file = File(assets, "context.atlas")
        val t0 = System.nanoTime()
        val index = ContextAtlasCodec.readIndex(file.inputStream())
        val indexMs = (System.nanoTime() - t0) / 1_000_000.0

        assertEquals(5000, index.scale)
        assertEquals(3206, index.keys.size)
        for (i in 1 until index.keys.size) {
            assertTrue("Keys must be strictly sorted", index.keys[i] > index.keys[i - 1])
        }
        val last = index.keys.lastIndex
        assertEquals(file.length().toInt(), index.offsets[last] + index.compLens[last])

        val inflater = Inflater(true)
        var roadLines = 0
        var railLines = 0
        var vertices = 0
        val t1 = System.nanoTime()
        RandomAccessFile(file, "r").use { raf ->
            for (i in index.keys.indices) {
                val comp = ByteArray(index.compLens[i])
                raf.seek(index.offsets[i].toLong())
                raf.readFully(comp)
                ContextAtlasCodec.decodeTile(
                    key = index.keys[i],
                    scale = index.scale,
                    compressed = comp,
                    rawLen = index.rawLens[i],
                    inflater = inflater,
                ) { kind, isMove, lon, lat ->
                    if (isMove) {
                        if (kind == 0) roadLines++ else railLines++
                    }
                    vertices++
                    assertTrue("lon out of range: $lon", lon in 72f..136f)
                    assertTrue("lat out of range: $lat", lat in 16f..55f)
                }
            }
        }
        inflater.end()
        val decodeAllMs = (System.nanoTime() - t1) / 1_000_000.0
        println(
            "FTA2 context.atlas: index=%.2f ms, decodeAll3206=%.1f ms, roads=%d, rails=%d, vertices=%d"
                .format(indexMs, decodeAllMs, roadLines, railLines, vertices)
        )
        assertTrue(roadLines > 100_000)
        assertTrue(railLines > 10_000)
        assertEquals(1_816_187, vertices)
    }

    @Test
    fun terrainBinDecodesExactPolygonAndVertexCounts() {
        val file = File(assets, "terrain.bin")
        var vertices = 0
        val kindCounts = IntArray(3)
        val t0 = System.nanoTime()
        val polygons =
            TerrainCodec.decode(file.inputStream()) { kind, isMove, _, lon, lat ->
                if (isMove) kindCounts[kind]++
                vertices++
                assertTrue("lon=$lon", lon in -180f..180f)
                assertTrue("lat=$lat", lat in -90f..90f)
            }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        println(
            "terrain.bin: decode=%.2f ms, polygons=%d, vertices=%d, kinds=%s"
                .format(elapsedMs, polygons, vertices, kindCounts.toList())
        )
        assertEquals(964, polygons)
        assertEquals(37_689, vertices)
        assertEquals(695, kindCounts[0])
        assertEquals(72, kindCounts[1])
        assertEquals(197, kindCounts[2])
    }

    @Test
    fun networkCanReachMatchesDirectedAndRealGraph() {
        // Directed test graph: 0 <-> 1 -> 2, isolated 3 (-1)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            listOf(0x46545232, 3, 2, 4, 0, 1, 2, -1).forEach(out::writeInt)
            listOf(1, 0, -10, 4).forEach(out::writeInt)
            out.write(byteArrayOf(2, 2, 1, 1))
            listOf(1, 2, 15, 4).forEach(out::writeInt)
            out.write(byteArrayOf(2, 2, 0, 2))
        }
        val g = Network(bytes.toByteArray().inputStream())
        assertTrue(g.canReach(0, 2))
        assertTrue(g.canReach(1, 0))
        assertFalse(g.canReach(2, 0))
        assertFalse(g.canReach(3, 0))
        assertFalse(g.canReach(0, 0))

        // Real rail network reachability & speed benchmark
        val stations = File(assets, "stations.tsv").readLines().map(Station::parse)
        val byName = stations.associateBy { it.name }
        val planner = Planner(stations) { File(assets, "graph0.bin").inputStream() }
        val sh = byName.getValue("上海虹桥")
        val hz = byName.getValue("杭州东")
        val bj = byName.getValue("北京南")
        val wn = byName.getValue("渭南南")

        val t0 = System.nanoTime()
        assertTrue(planner.canReach(sh, hz))
        assertTrue(planner.canReach(sh, bj))
        assertFalse(planner.canReach(wn, sh))
        assertFalse(planner.canReach(sh, wn))
        // Check 50 destinations against cached reachability
        var reachable = 0
        for (st in stations.take(50)) {
            if (planner.canReach(sh, st)) reachable++
        }
        val reachMs = (System.nanoTime() - t0) / 1_000_000.0
        println("Planner canReach (54 checks incl. graph load): %.2f ms, reachable=%d".format(reachMs, reachable))
        assertTrue(reachable >= 40)
    }

    @Test
    fun timetableInvertedIndexQueriesAndSpeed() {
        val stations = File(assets, "stations.tsv").readLines().map(Station::parse)
        val eligible = stations.mapTo(HashSet()) { it.name }
        val t0 = System.nanoTime()
        val table = Timetable(File(assets, "services.tsv").inputStream())
        val loadMs = (System.nanoTime() - t0) / 1_000_000.0

        val t1 = System.nanoTime()
        val direct = table.direct("上海虹桥", "杭州东")
        val sugg = table.suggestions("上海虹桥", 60, eligible)
        val outConn = table.connections("上海虹桥", true)
        val inConn = table.connections("杭州东", false)
        val queryMs = (System.nanoTime() - t1) / 1_000_000.0

        println(
            "Timetable: load=%.1f ms, 4 queries=%.2f ms, direct=%d, suggestions=%d, out=%d, in=%d"
                .format(loadMs, queryMs, direct.size, sugg.size, outConn.size, inConn.size)
        )
        assertTrue(direct.any { it.number == "G7541" })
        assertTrue(sugg.isNotEmpty() && sugg.all { it.minutes <= 60 })
        assertTrue("杭州东" in outConn)
        assertTrue("上海虹桥" in inConn)
        assertTrue(table.direct("不存在站", "杭州东").isEmpty())
        assertTrue(table.suggestions("不存在站", 60, eligible).isEmpty())
        assertTrue(table.connections("不存在站", true).isEmpty())
    }
}

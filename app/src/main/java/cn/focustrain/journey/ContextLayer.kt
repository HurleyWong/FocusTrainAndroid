package cn.focustrain.journey

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Arrays
import java.util.zip.Inflater
import kotlin.math.floor

internal const val CONTEXT_ATLAS_MAGIC_V2 = 0x46544132 // "FTA2"

internal class ContextAtlasIndex(
    val scale: Int,
    val keys: IntArray,
    val offsets: IntArray,
    val compLens: IntArray,
    val rawLens: IntArray,
) {
    fun find(tileKey: Int): Int = Arrays.binarySearch(keys, tileKey)
}

internal object ContextAtlasCodec {
    fun readIndex(stream: InputStream): ContextAtlasIndex {
        DataInputStream(stream).use { data ->
            require(data.readInt() == CONTEXT_ATLAS_MAGIC_V2) { "Unsupported context.atlas format" }
            val scale = data.readInt()
            val count = data.readInt()
            require(scale > 0 && count >= 0)
            val headerBytes = ByteArray(count * 12)
            data.readFully(headerBytes)
            val buf = ByteBuffer.wrap(headerBytes)
            val keys = IntArray(count)
            val offsets = IntArray(count)
            val compLens = IntArray(count)
            val rawLens = IntArray(count)
            var offset = 12 + count * 12
            for (i in 0 until count) {
                keys[i] = buf.int
                val compLen = buf.int
                val rawLen = buf.int
                offsets[i] = offset
                compLens[i] = compLen
                rawLens[i] = rawLen
                offset += compLen
            }
            return ContextAtlasIndex(scale, keys, offsets, compLens, rawLens)
        }
    }

    inline fun decodeTile(
        key: Int,
        scale: Int,
        compressed: ByteArray,
        rawLen: Int,
        inflater: Inflater,
        onVertex: (kind: Int, isMove: Boolean, lon: Float, lat: Float) -> Unit,
    ) {
        inflater.reset()
        inflater.setInput(compressed)
        val raw = ByteArray(rawLen)
        var filled = 0
        while (filled < rawLen && !inflater.finished()) {
            val n = inflater.inflate(raw, filled, rawLen - filled)
            if (n == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) break
            }
            filled += n
        }
        require(filled == rawLen) { "Corrupt context tile $key ($filled != $rawLen)" }

        val baseX = (key % 1000) * 0.5f
        val baseY = (key / 1000) * 0.5f
        val invScale = 1f / scale
        var pos = 0

        for (kind in 0..1) {
            var lineCount = 0
            var shift = 0
            while (true) {
                val b = raw[pos++].toInt() and 0xFF
                lineCount = lineCount or ((b and 0x7F) shl shift)
                if (b < 0x80) break
                shift += 7
            }
            var px = 0
            var py = 0
            for (l in 0 until lineCount) {
                var ptCount = 0
                shift = 0
                while (true) {
                    val b = raw[pos++].toInt() and 0xFF
                    ptCount = ptCount or ((b and 0x7F) shl shift)
                    if (b < 0x80) break
                    shift += 7
                }
                ptCount += 2
                for (i in 0 until ptCount) {
                    var ux = 0
                    shift = 0
                    while (true) {
                        val b = raw[pos++].toInt() and 0xFF
                        ux = ux or ((b and 0x7F) shl shift)
                        if (b < 0x80) break
                        shift += 7
                    }
                    px += (ux ushr 1) xor -(ux and 1)

                    var uy = 0
                    shift = 0
                    while (true) {
                        val b = raw[pos++].toInt() and 0xFF
                        uy = uy or ((b and 0x7F) shl shift)
                        if (b < 0x80) break
                        shift += 7
                    }
                    py += (uy ushr 1) xor -(uy and 1)

                    onVertex(kind, i == 0, baseX + px * invScale, baseY + py * invScale)
                }
            }
        }
    }
}

/** A read-only index of mapped main roads and rail lines. Only decode the visible tiles. */
internal class ContextLayer(private val assets: AssetManager) {
    private val index = ContextAtlasCodec.readIndex(assets.open("context.atlas"))
    private val cache = LruCache<Int, Array<Path>>(64)
    private val inflater = Inflater(true)

    @Synchronized
    fun tiles(range: Bounds): List<Array<Path>> {
        val result = ArrayList<Array<Path>>()
        var missing: IntArray? = null
        var missingCount = 0

        for (y in range.bottom..range.top) {
            val rowBase = y * 1000
            for (x in range.left..range.right) {
                val id = rowBase + x
                val slot = index.find(id)
                if (slot < 0) continue
                val cached = cache[id]
                if (cached != null) {
                    result.add(cached)
                } else {
                    val arr = missing ?: IntArray(16).also { missing = it }
                    if (missingCount == arr.size) {
                        missing = arr.copyOf(arr.size * 2)
                    }
                    missing!![missingCount++] = slot
                }
            }
        }

        // Fast path: every visible tile is already cached -> zero asset I/O!
        if (missingCount == 0) return result

        val toLoad = missing!!
        // Iteration order (y ascending, x ascending) matches ascending tile keys & file offsets.
        DataInputStream(assets.open("context.atlas", AssetManager.ACCESS_RANDOM)).use { stream ->
            var position = 0
            for (i in 0 until missingCount) {
                val slot = toLoad[i]
                val key = index.keys[slot]
                val start = index.offsets[slot]
                val compLen = index.compLens[slot]
                val rawLen = index.rawLens[slot]
                val skip = start - position
                var skipped = 0
                while (skipped < skip) {
                    val n = stream.skipBytes(skip - skipped)
                    require(n > 0) { "Unexpected EOF skipping to tile $key" }
                    skipped += n
                }
                val comp = ByteArray(compLen)
                stream.readFully(comp)
                position = start + compLen

                val paths = arrayOf(Path(), Path())
                ContextAtlasCodec.decodeTile(key, index.scale, comp, rawLen, inflater) {
                    kind,
                    isMove,
                    lon,
                    lat ->
                    val path = paths[kind]
                    if (isMove) path.moveTo(lon, lat) else path.lineTo(lon, lat)
                }
                cache.put(key, paths)
                result.add(paths)
            }
        }
        return result
    }

    data class Bounds(val left: Int, val right: Int, val bottom: Int, val top: Int)

    companion object {
        fun bounds(
            mid: Place,
            unit: Double,
            cosLat: Double,
            x: Float,
            y: Float,
            w: Int,
            h: Int,
        ): Bounds? {
            if (unit < 1 || w / unit > 4.5 || h / unit > 4.5) return null
            return Bounds(
                floor(2 * (mid.lon - x / unit / cosLat)).toInt() - 1,
                floor(2 * (mid.lon + (w - x) / unit / cosLat)).toInt() + 1,
                floor(2 * (mid.lat - (h - y) / unit)).toInt() - 1,
                floor(2 * (mid.lat + y / unit)).toInt() + 1,
            )
        }

        fun draw(
            canvas: Canvas,
            tiles: List<Array<Path>>,
            night: Boolean,
            width: Float,
            paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG),
        ) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
            paint.strokeCap = Paint.Cap.ROUND
            for (i in 0..1) {
                paint.color =
                    if (night) {
                        if (i == 0) 0x70486B64 else 0x757AA49C
                    } else if (i == 0) 0xaffffcf3.toInt() else 0x77afc3aa
                for (tile in tiles) canvas.drawPath(tile[i], paint)
            }
        }
    }
}

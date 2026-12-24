package cn.focustrain.journey

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import java.io.DataInputStream
import java.nio.ByteBuffer
import kotlin.math.*

/** A read-only index of mapped main roads and rail lines. Only decode the visible tiles. */
internal class ContextLayer(private val assets: AssetManager) {
    private val index = HashMap<Int, Pair<Int, Int>>()
    private val cache = LruCache<Int, List<Path>>(64)

    init {
        DataInputStream(assets.open("context.atlas")).use { stream ->
            val count = stream.readInt()
            var position = 4
            repeat(count) {
                val key = stream.readInt()
                val length = stream.readInt() * 2
                position += 8
                index[key] = position to length
                require(stream.skipBytes(length) == length)
                position += length
            }
        }
    }

    private fun decode(key: Int, buf: ByteBuffer): List<Path> {
        val x = key % 1000 * .5f
        val y = key / 1000 * .5f
        val paths = listOf(Path(), Path())
        while (buf.hasRemaining()) {
            val count = buf.short.toInt()
            val path = paths[if (count < 0) 1 else 0]
            repeat(abs(count)) { i ->
                val lon = x + buf.short / 40000f
                val lat = y + buf.short / 40000f
                if (i == 0) path.moveTo(lon, lat) else path.lineTo(lon, lat)
            }
        }
        cache.put(key, paths)
        return paths
    }

    @Synchronized
    fun tiles(range: Bounds): List<List<Path>> {
        val result = ArrayList<List<Path>>()
        DataInputStream(assets.open("context.atlas", AssetManager.ACCESS_RANDOM)).use { stream ->
            var position = 0
            // The atlas is sorted by tile ID, so uncached reads can always seek forward.
            for (y in range.bottom..range.top) for (x in range.left..range.right) {
                val id = y * 1000 + x
                val (start, size) = index[id] ?: continue
                val paths =
                    cache[id]
                        ?: run {
                            require(stream.skipBytes(start - position) == start - position)
                            val bytes = ByteArray(size)
                            stream.readFully(bytes)
                            position = start + size
                            decode(id, ByteBuffer.wrap(bytes))
                        }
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

        fun draw(canvas: Canvas, tiles: List<List<Path>>, night: Boolean, width: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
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

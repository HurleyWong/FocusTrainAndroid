package cn.focustrain.journey

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as NativePath
import android.graphics.RectF
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal const val TERRAIN_MAGIC = 0x46545431 // "FTT1"

internal object TerrainCodec {
    inline fun decode(
        stream: InputStream,
        onVertex: (kind: Int, isMove: Boolean, isClose: Boolean, lon: Float, lat: Float) -> Unit,
    ): Int {
        val bytes = stream.use { it.readBytes() }
        val data = DataInputStream(bytes.inputStream())
        require(data.readInt() == TERRAIN_MAGIC) { "Unsupported terrain.bin format" }
        val polyCount = data.readInt()
        var pos = 8
        for (p in 0 until polyCount) {
            val kind = bytes[pos++].toInt() and 0xFF
            var ptCount = 0
            var shift = 0
            while (true) {
                val b = bytes[pos++].toInt() and 0xFF
                ptCount = ptCount or ((b and 0x7F) shl shift)
                if (b < 0x80) break
                shift += 7
            }
            var px = 0
            var py = 0
            for (i in 0 until ptCount) {
                var ux = 0
                shift = 0
                while (true) {
                    val b = bytes[pos++].toInt() and 0xFF
                    ux = ux or ((b and 0x7F) shl shift)
                    if (b < 0x80) break
                    shift += 7
                }
                px += (ux ushr 1) xor -(ux and 1)

                var uy = 0
                shift = 0
                while (true) {
                    val b = bytes[pos++].toInt() and 0xFF
                    uy = uy or ((b and 0x7F) shl shift)
                    if (b < 0x80) break
                    shift += 7
                }
                py += (uy ushr 1) xor -(uy and 1)

                onVertex(
                    kind,
                    i == 0,
                    i == ptCount - 1 && kind != 2,
                    px * 0.0001f,
                    py * 0.0001f,
                )
            }
        }
        require(pos == bytes.size) { "Trailing terrain bytes: ${bytes.size - pos}" }
        return polyCount
    }
}

internal object Terrain {
    val shapes = Array(3) { NativePath() }

    @Synchronized
    fun load(s: Store): Array<NativePath> {
        if (!shapes[0].isEmpty) return shapes
        TerrainCodec.decode(s.app.assets.open("terrain.bin")) { kind, isMove, isClose, lon, lat ->
            val path = shapes[kind]
            if (isMove) path.moveTo(lon, lat) else path.lineTo(lon, lat)
            if (isClose) path.close()
        }
        return shapes
    }
}

@Composable
fun routePlaces(s: Store, r: Route): List<Pair<Place, Double>> {
    val places by
        produceState<List<Pair<Place, Double>>>(emptyList(), r) {
            value = emptyList()
            value =
                withContext(Dispatchers.Default) {
                    r.track?.along(s.points, r.a.name, r.b.name).orEmpty()
                }
        }
    return places
}

private data class Basemap(val image: Bitmap, val projection: Projection)

private data class PlacedLabel(
    val name: String,
    val primary: Boolean,
    val box: RectF,
    val textX: Float,
    val textY: Float,
    val dot: Offset?,
    val hitTouch: RectF?,
    val city: City?,
)

@Composable
fun RouteMap(s: Store, progress: Double, full: Boolean, explore: (City) -> Unit = {}) {
    val night = LocalNight.current
    val accent = BrandBlue
    val alertRed = AlertRed
    val ink = Ink
    val muted = Muted
    val labelColor = Tile
    val labelStroke = BorderStrong
    val r = s.route
    val track = r.track
    if (track == null) {
        Box(Modifier.fillMaxSize().background(Open.surface), contentAlignment = Alignment.Center) {
            Text(
                if (s.planning) "正在规划路线…"
                else if (r.train == null) "暂无直达车次，请换站" else "铁路未连通，请换站或车次",
                color = Muted,
                fontSize = 14.sp,
            )
        }
        return
    }
    val a = track.points.first()
    val b = track.points.last()
    val paths by
        produceState<Array<NativePath>?>(null) {
            value = withContext(Dispatchers.Default) { Terrain.load(s) }
        }
    val nearby = routePlaces(s, r)
    val cities = s.cities
    // Pre-filter city labels by distance from endpoints once per route instead of inside onDraw.
    val labels =
        remember(cities, r, nearby) {
            val minDist = r.km * .1
            val present = nearby.mapNotNullTo(mutableSetOf()) { cities[it.first.name] }
            cities[r.a.name]?.let { present += it }
            cities[r.b.name]?.let { present += it }
            s.stations.mapNotNull { st ->
                val city = cities[st.name] ?: return@mapNotNull null
                if (
                    present.add(city) &&
                        st.point.distance(a) > minDist &&
                        st.point.distance(b) > minDist
                )
                    st.point to city
                else null
            }
        }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    var camera by remember(r, sizePx) { mutableStateOf(Camera()) }
    var follow by remember(r, sizePx) { mutableStateOf(false) }
    val vehicle = track.position(progress)
    val mid = track.center
    val cosLat = cos(Math.toRadians(mid.lat))
    val fit =
        min(
            sizePx.width * (if (full) .63 else .58) /
                max(.018, (track.maxLon - track.minLon) * cosLat),
            sizePx.height * (if (full) .61 else .40) / max(.018, track.maxLat - track.minLat),
        )
    val origin = Offset(sizePx.width / 2f, sizePx.height * if (full) .51f else .46f)
    val maxZoom = (65000.0 / fit.coerceAtLeast(1.0)).toFloat().coerceIn(2f, 128f)
    val unit = fit * camera.zoom
    val followPan =
        Offset(
            ((mid.lon - vehicle.lon) * unit * cosLat).toFloat(),
            ((vehicle.lat - mid.lat) * unit).toFloat(),
        )
    val latestFollow by rememberUpdatedState(followPan)
    val center = origin + if (follow) followPan else camera.pan
    val view = Projection(unit, center)
    fun changeCamera(anchor: Offset, drag: Offset, factor: Float, gesture: Boolean) {
        if (follow && gesture) {
            camera = camera.copy(pan = latestFollow)
            follow = false
        }
        val nextUnit = fit * (camera.zoom * factor).coerceIn(.5f, maxZoom)
        val limit =
            Offset(
                (sizePx.width * .43 + nextUnit * cosLat * (track.maxLon - track.minLon) * .5)
                    .toFloat(),
                (sizePx.height * .43 + nextUnit * (track.maxLat - track.minLat) * .5).toFloat(),
            )
        camera = camera.transform(anchor - origin, drag, factor, maxZoom, limit)
    }
    val bounds =
        ContextLayer.bounds(mid, unit, cosLat, center.x, center.y, sizePx.width, sizePx.height)
    val tiles by
        produceState<List<Array<NativePath>>>(emptyList(), bounds) {
            value =
                if (bounds == null) emptyList()
                else withContext(Dispatchers.IO) { s.contextLayer.tiles(bounds) }
        }
    fun pos(p: Place) =
        center +
            Offset(
                ((p.lon - mid.lon) * unit * cosLat).toFloat(),
                ((mid.lat - p.lat) * unit).toFloat(),
            )
    val line = remember(track, mid, unit, center) { track.points.map { pos(it) } }
    val shape =
        remember(line) {
            Path().apply {
                moveTo(line.first().x, line.first().y)
                for (i in 1..line.lastIndex) lineTo(line[i].x, line[i].y)
            }
        }
    val densityPx = LocalDensity.current.density
    val terrain = paths
    val details = tiles
    val viewport = sizePx

    // Pre-compute collision-free label placements ONLY when camera/route/viewport changes,
    // never on 400ms timer ticks!
    val placedLabels =
        remember(r, line, nearby, labels, viewport, full, densityPx, cities) {
            if (viewport.width <= 0 || viewport.height <= 0 || line.isEmpty()) emptyList()
            else
                layoutRouteLabels(
                    width = viewport.width.toFloat(),
                    height = viewport.height.toFloat(),
                    density = densityPx,
                    full = full,
                    r = r,
                    line = line,
                    nearby = nearby,
                    labels = labels,
                    cities = cities,
                    pos = ::pos,
                )
        }

    // A low-resolution, wide terrain layer covers newly exposed edges during
    // pinches and fast pans while the detailed bitmap is still rendering.
    val overview by
        key(track, viewport, night) {
            produceState<Basemap?>(null, terrain, full) {
                if (full && terrain != null && fit > 0) {
                    val wide =
                        Projection(fit * .125, Offset(viewport.width / 4f, viewport.height / 4f))
                    value =
                        withContext(Dispatchers.Default) {
                            rasterize(
                                night,
                                terrain,
                                emptyList(),
                                wide,
                                mid,
                                cosLat,
                                densityPx / 4,
                                viewport.width / 2,
                                viewport.height / 2,
                            )
                        }
                }
            }
        }
    val background by
        key(track, viewport, night) {
            produceState<Basemap?>(null, terrain, details, view, densityPx) {
                if (viewport.width > 0 && viewport.height > 0 && terrain != null && unit > 0) {
                    // Keep the visible snapshot registered while coalescing fast gestures.
                    if (value != null) delay(48)
                    val marginX = viewport.width / 8
                    val marginY = viewport.height / 8
                    value =
                        withContext(Dispatchers.Default) {
                            val buffered =
                                Projection(
                                    unit,
                                    center + Offset(marginX.toFloat(), marginY.toFloat()),
                                )
                            rasterize(
                                night,
                                terrain,
                                details,
                                buffered,
                                mid,
                                cosLat,
                                densityPx,
                                viewport.width + 2 * marginX,
                                viewport.height + 2 * marginY,
                            )
                        }
                }
            }
        }

    val latestLabels by rememberUpdatedState(placedLabels)
    val onCity by rememberUpdatedState(explore)
    val gestures =
        if (full)
            Modifier.pointerInput(r, viewport) {
                    detectTransformGestures { centroid, delta, z, _ ->
                        changeCamera(centroid, delta, z, true)
                    }
                }
                .pointerInput(r) {
                    detectTapGestures { point ->
                        latestLabels
                            .firstOrNull {
                                it.city != null &&
                                    (it.box.contains(point.x, point.y) ||
                                        it.hitTouch?.contains(point.x, point.y) == true)
                            }
                            ?.city
                            ?.let(onCity)
                    }
                }
        else Modifier

    val marker = pos(vehicle)
    val water = if (night) Color(0xFF101318) else Color(0xFFDCEBF7)
    val drawPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bitmapPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val drawMatrix = remember { Matrix() }
    val completedPath = remember { Path() }

    Box(
        Modifier.fillMaxSize()
            .background(water)
            .clipToBounds()
            .onSizeChanged { sizePx = it }
            .then(gestures)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            fun drawLayer(cached: Basemap) {
                val scale = (view.unit / cached.projection.unit).toFloat()
                val translation = view.translationFrom(cached.projection)
                drawMatrix.reset()
                drawMatrix.setScale(scale, scale)
                drawMatrix.postTranslate(translation.x, translation.y)
                drawIntoCanvas {
                    it.nativeCanvas.drawBitmap(cached.image, drawMatrix, bitmapPaint)
                }
            }
            val base = background
            if (
                base == null ||
                    base.projection.unit != view.unit ||
                    (base.projection.center - view.center) !=
                        Offset((viewport.width / 8).toFloat(), (viewport.height / 8).toFloat())
            ) {
                overview?.let { drawLayer(it) }
            }
            base?.let { drawLayer(it) }
            val start = line.first()
            val end = line.last()
            completedPath.rewind()
            completedPath.moveTo(start.x, start.y)
            val seg = track.segment(progress)
            for (i in 1..seg) completedPath.lineTo(line[i].x, line[i].y)
            completedPath.lineTo(marker.x, marker.y)

            val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(
                shape,
                if (night) Color(0xFF0E1014) else Color.White,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(shape, if (night) Color(0xFF4F6680) else Color(0xFF9AC5F0), style = stroke)
            drawPath(completedPath, accent, style = stroke)

            val primaryTextSize = 14.dp.toPx()
            val secondaryTextSize = 11.dp.toPx()
            val cornerR = 9.dp.toPx()
            val strokeW = 1.dp.toPx()
            val dotR = 2.dp.toPx()
            val labelBgArgb = labelColor.toArgb()
            val labelStrokeArgb = labelStroke.toArgb()
            val inkArgb = ink.toArgb()
            val mutedArgb = muted.toArgb()

            drawPaint.textAlign = Paint.Align.CENTER
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                for (lbl in placedLabels) {
                    drawPaint.textSize = if (lbl.primary) primaryTextSize else secondaryTextSize
                    drawPaint.isFakeBoldText = lbl.primary
                    if (lbl.primary) {
                        drawPaint.style = Paint.Style.FILL
                        drawPaint.color = labelBgArgb
                        nc.drawRoundRect(lbl.box, cornerR, cornerR, drawPaint)
                        drawPaint.style = Paint.Style.STROKE
                        drawPaint.strokeWidth = strokeW
                        drawPaint.color = labelStrokeArgb
                        nc.drawRoundRect(lbl.box, cornerR, cornerR, drawPaint)
                    }
                    drawPaint.style = Paint.Style.FILL
                    drawPaint.color = if (lbl.primary) inkArgb else mutedArgb
                    nc.drawText(lbl.name, lbl.textX, lbl.textY, drawPaint)
                }
            }
            for (lbl in placedLabels) {
                lbl.dot?.let { drawCircle(muted, dotR, it) }
            }

            val outerDot = 9.dp.toPx()
            val innerDot = 6.dp.toPx()
            drawCircle(Color.White, outerDot, start)
            drawCircle(accent, innerDot, start)
            drawCircle(Color.White, outerDot, end)
            drawCircle(alertRed, innerDot, end)
        }
        if (s.active != null) {
            val d = with(LocalDensity.current) { 17.dp.toPx() }
            Box(
                Modifier.offset {
                        IntOffset((marker.x - d).roundToInt(), (marker.y - d).roundToInt())
                    }
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Ink)
                    .border(2.dp, Tile, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    I.Train,
                    "当前位置",
                    Modifier.size(18.dp),
                    tint = OnInk,
                )
            }
        }
        if (full)
            Column(
                Modifier.align(Alignment.CenterEnd)
                    .padding(10.dp)
                    .clip(RadiusXl)
                    .background(Open.glass, RadiusXl)
                    .border(1.dp, BorderStrong, RadiusXl)
            ) {
                IconButton({ changeCamera(origin, Offset.Zero, 1.5f, false) }) { Icon(I.Add, "放大", tint = Ink) }
                IconButton({ changeCamera(origin, Offset.Zero, 1f / 1.5f, false) }) {
                    Icon(I.Remove, "缩小", tint = Ink)
                }
                IconButton({
                    camera = Camera()
                    follow = false
                }) {
                    Icon(I.ZoomOutMap, "全程", tint = Ink)
                }
                IconButton({
                    camera = Camera(min(3f, maxZoom))
                    follow = true
                }) {
                    Icon(I.MyLocation, "跟随列车", tint = Ink)
                }
            }
    }
}

private fun layoutRouteLabels(
    width: Float,
    height: Float,
    density: Float,
    full: Boolean,
    r: Route,
    line: List<Offset>,
    nearby: List<Pair<Place, Double>>,
    labels: List<Pair<Place, City>>,
    cities: CityIndex,
    pos: (Place) -> Offset,
): List<PlacedLabel> {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val used = ArrayList<RectF>(32)
    val placed = ArrayList<PlacedLabel>(32)
    val paddingTop = if (full) 0f else 1f * density
    val paddingBottom = if (full) 0f else 14f * density

    // Downsample very long screen polylines for O(1)-ish label collision avoidance.
    val step = max(1, line.size / 180)
    fun nearLine(x: Float, y: Float, margin: Float): Boolean {
        val marginSq = margin * margin
        var i = step
        val last = line.lastIndex
        while (true) {
            val prevIdx = (i - step).coerceAtLeast(0)
            val curIdx = i.coerceAtMost(last)
            val pA = line[prevIdx]
            val pB = line[curIdx]
            val minX = min(pA.x, pB.x) - margin
            val maxX = max(pA.x, pB.x) + margin
            val minY = min(pA.y, pB.y) - margin
            val maxY = max(pA.y, pB.y) + margin
            if (x in minX..maxX && y in minY..maxY) {
                val dx = pB.x - pA.x
                val dy = pB.y - pA.y
                val lenSq = (dx * dx + dy * dy).coerceAtLeast(1f)
                val f = (((x - pA.x) * dx + (y - pA.y) * dy) / lenSq).coerceIn(0f, 1f)
                val qx = pA.x + dx * f - x
                val qy = pA.y + dy * f - y
                if (qx * qx + qy * qy < marginSq) return true
            }
            if (curIdx == last) break
            i += step
        }
        return false
    }

    val halfH = 13f * density
    val textYOffset = 4f * density
    val touchR = 12f * density
    val dotNearMargin = 6f * density
    val primaryPad = 14f * density
    val primaryGap = 21f * density
    val secondaryGap = 7f * density
    val secondaryVert = 20f * density

    fun place(
        p: Offset,
        name: String,
        primary: Boolean,
        below: Boolean = false,
        city: City? = cities[name],
    ) {
        if (p.x !in 0f..width || p.y !in 0f..height) return
        paint.textSize = (if (primary) 14f else 11f) * density
        paint.isFakeBoldText = primary
        val w = paint.measureText(name) / 2f + 7f * density
        if (width < 2 * w) return
        var x = p.x.coerceIn(w, width - w)
        var y = p.y + (if (below) 32f else -31f) * density
        if (primary && height > paddingTop + paddingBottom + 28f * density) {
            val top = paddingTop + primaryPad
            val bottom = height - paddingBottom - primaryPad
            if (y !in top..bottom) {
                val right = p.x + w + primaryGap
                val left = p.x - w - primaryGap
                val firstSide = if (p.x > width / 2f) right else left
                val secondSide = if (p.x > width / 2f) left else right
                val candidate =
                    when {
                        firstSide in w..width - w && !nearLine(firstSide, p.y, w) -> firstSide
                        secondSide in w..width - w && !nearLine(secondSide, p.y, w) -> secondSide
                        else -> null
                    }
                if (candidate != null) {
                    x = candidate
                    y = p.y
                } else y = 2f * p.y - y
            }
            y = y.coerceIn(top, bottom)
        }
        if (!primary) {
            val minY = paddingTop + halfH
            val maxY = height - paddingBottom - halfH
            val maxX = width - w
            val cx0 = p.x - w - secondaryGap
            val cx1 = p.x + w + secondaryGap
            val cy2 = p.y - secondaryVert
            val cy3 = p.y + secondaryVert
            var chosenX = Float.NaN
            var chosenY = Float.NaN
            for (slot in 0..3) {
                val qx = when (slot) {
                    0 -> cx0
                    1 -> cx1
                    else -> p.x
                }
                val qy = when (slot) {
                    2 -> cy2
                    3 -> cy3
                    else -> p.y
                }
                if (qx !in w..maxX || qy !in minY..maxY) continue
                if (nearLine(qx, qy, w * .8f)) continue
                var overlaps = false
                for (u in used) {
                    if (u.intersects(qx - w, qy - halfH, qx + w, qy + halfH)) {
                        overlaps = true
                        break
                    }
                }
                if (!overlaps) {
                    chosenX = qx
                    chosenY = qy
                    break
                }
            }
            if (chosenX.isNaN()) return
            x = chosenX
            y = chosenY
        }
        val box = RectF(x - w, y - halfH, x + w, y + halfH)
        if (!primary) {
            for (u in used) if (RectF.intersects(box, u)) return
        }
        used.add(box)
        val hitTouch =
            if (full && city != null)
                RectF(p.x - touchR, p.y - touchR, p.x + touchR, p.y + touchR)
            else null
        val dot = if (!primary && !nearLine(p.x, p.y, dotNearMargin)) p else null
        placed.add(PlacedLabel(name, primary, box, x, y + textYOffset, dot, hitTouch, city))
    }

    val start = line.first()
    val end = line.last()
    place(start, r.a.name, true, start.y > end.y)
    place(end, r.b.name, true, start.y <= end.y)
    for ((p, _) in nearby) place(pos(p), p.name, false)
    for ((point, city) in labels) place(pos(point), city.name, false, city = city)
    return placed
}

private fun rasterize(
    night: Boolean,
    terrain: Array<NativePath>,
    details: List<Array<NativePath>>,
    view: Projection,
    mid: Place,
    cosLat: Double,
    densityPx: Float,
    width: Int,
    height: Int,
): Basemap {
    val unit = view.unit
    val center = view.center
    // Basemap is 100% opaque -> RGB_565 cuts native bitmap memory & GPU upload bandwidth in HALF!
    val bitmap =
        Bitmap.createBitmap(
            width.coerceAtLeast(1),
            height.coerceAtLeast(1),
            Bitmap.Config.RGB_565,
        )
    val nc = android.graphics.Canvas(bitmap)
    val water = if (night) 0xFF101318.toInt() else 0xFFDCEBF7.toInt()
    nc.drawColor(water)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val m = Matrix()
    m.setScale((unit * cosLat).toFloat(), -unit.toFloat())
    m.postTranslate(
        center.x - (mid.lon * unit * cosLat).toFloat(),
        center.y + (mid.lat * unit).toFloat(),
    )
    nc.concat(m)
    terrain.forEachIndexed { i, path ->
        paint.style = if (i == 2) Paint.Style.STROKE else Paint.Style.FILL
        paint.color = if (i != 0) water else if (night) 0xFF1E2228.toInt() else 0xFFEDF1EA.toInt()
        paint.strokeWidth = ((1.6f * densityPx) / unit.coerceAtLeast(.001)).toFloat()
        nc.drawPath(path, paint)
    }
    if (unit > 0 && details.isNotEmpty())
        ContextLayer.draw(nc, details, night, ((1.05f * densityPx) / unit).toFloat(), paint)

    return Basemap(bitmap, view)
}

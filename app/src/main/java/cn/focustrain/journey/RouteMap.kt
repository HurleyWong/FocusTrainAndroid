package cn.focustrain.journey

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as NativePath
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
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal object Terrain {
    val shapes = Array(3) { NativePath() }

    @Synchronized
    fun load(s: Store): Array<NativePath> {
        if (!shapes[0].isEmpty) return shapes
        s.app.assets.open("terrain.tsv").bufferedReader().forEachLine { line ->
            val a = line.split('\t')
            val k = a.first().toInt()
            val path = shapes[k]
            path.moveTo(a[1].toFloat(), a[2].toFloat())
            for (i in 3 until a.size step 2) path.lineTo(a[i].toFloat(), a[i + 1].toFloat())
            if (k != 2) path.close()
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

private data class Basemap(val image: android.graphics.Bitmap, val projection: Projection)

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
    val labels =
        remember(cities, r.a, r.b, nearby) {
            val present = nearby.mapNotNullTo(mutableSetOf()) { cities[it.first.name] }
            cities[r.a.name]?.let { present += it }
            cities[r.b.name]?.let { present += it }
            s.stations.mapNotNull { st ->
                val city = cities[st.name] ?: return@mapNotNull null
                if (present.add(city)) st.point to city else null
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
        produceState<List<List<NativePath>>>(emptyList(), bounds) {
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
    // The base map is static between camera changes. Rasterize it off the UI and
    // RenderThread so a timer tick only needs the bitmap and route overlay.
    val densityPx = LocalDensity.current.density
    val terrain = paths
    val details = tiles
    val viewport = sizePx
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
    val hitBoxes = remember(r) { mutableListOf<Pair<android.graphics.RectF, City>>() }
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
                        hitBoxes
                            .firstOrNull { it.first.contains(point.x, point.y) }
                            ?.let { onCity(it.second) }
                    }
                }
        else Modifier
    val marker = pos(vehicle)
    val water = if (night) Color(0xFF101318) else Color(0xFFDCEBF7)
    Box(
        Modifier.fillMaxSize()
            .background(water)
            .clipToBounds()
            .onSizeChanged { sizePx = it }
            .then(gestures)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            hitBoxes.clear()
            fun drawLayer(cached: Basemap) {
                val scale = (view.unit / cached.projection.unit).toFloat()
                val translation = view.translationFrom(cached.projection)
                val matrix =
                    Matrix().apply {
                        setScale(scale, scale)
                        postTranslate(translation.x, translation.y)
                    }
                drawIntoCanvas {
                    it.nativeCanvas.drawBitmap(
                        cached.image,
                        matrix,
                        Paint(Paint.FILTER_BITMAP_FLAG),
                    )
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
            val start = pos(a)
            val end = pos(b)
            val completed =
                Path().apply {
                    moveTo(start.x, start.y)
                    for (i in 1..track.segment(progress)) lineTo(line[i].x, line[i].y)
                    lineTo(marker.x, marker.y)
                }
            val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(
                shape,
                if (night) Color(0xFF0E1014) else Color.White,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(shape, if (night) Color(0xFF4F6680) else Color(0xFF9AC5F0), style = stroke)
            drawPath(completed, accent, style = stroke)
            val used = mutableListOf<android.graphics.RectF>()
            val paddingTop = if (full) 0f else 1.dp.toPx()
            val paddingBottom = if (full) 0f else 14.dp.toPx()
            fun nearLine(x: Float, y: Float, margin: Float): Boolean {
                for (i in 1..line.lastIndex) {
                    val a = line[i - 1]
                    val b = line[i]
                    if (
                        x < min(a.x, b.x) - margin ||
                            x > max(a.x, b.x) + margin ||
                            y < min(a.y, b.y) - margin ||
                            y > max(a.y, b.y) + margin
                    )
                        continue
                    val d = b - a
                    val f =
                        (((x - a.x) * d.x + (y - a.y) * d.y) /
                                d.getDistanceSquared().coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                    if ((Offset(x, y) - (a + d * f)).getDistance() < margin) return true
                }
                return false
            }
            fun drawName(
                p: Offset,
                name: String,
                primary: Boolean,
                below: Boolean = false,
                city: City? = cities[name],
            ) {
                if (p.x !in 0f..width || p.y !in 0f..height) return
                paint.textSize = if (primary) 14.dp.toPx() else 11.dp.toPx()
                paint.isFakeBoldText = primary
                paint.textAlign = Paint.Align.CENTER
                val w = paint.measureText(name) / 2 + 7.dp.toPx()
                if (width < 2 * w) return
                var x = p.x.coerceIn(w, width - w)
                var y = p.y + (if (below) 32.dp else (-31).dp).toPx()
                if (primary && height > paddingTop + paddingBottom + 28.dp.toPx()) {
                    val top = paddingTop + 14.dp.toPx()
                    val bottom = height - paddingBottom - 14.dp.toPx()
                    if (y !in top..bottom) {
                        // On short maps use the open side of the point rather than covering the
                        // line.
                        val gap = 21.dp.toPx()
                        val right = p.x + w + gap
                        val left = p.x - w - gap
                        val side = if (p.x > width / 2) listOf(right, left) else listOf(left, right)
                        val candidate =
                            side.firstOrNull { it in w..width - w && !nearLine(it, p.y, w) }
                        if (candidate != null) {
                            x = candidate
                            y = p.y
                        } else y = 2 * p.y - y
                    }
                    y = y.coerceIn(top, bottom)
                }
                if (!primary) {
                    val gap = 7.dp.toPx()
                    val candidates =
                        listOf(
                            Offset(p.x - w - gap, p.y),
                            Offset(p.x + w + gap, p.y),
                            Offset(p.x, p.y - 20.dp.toPx()),
                            Offset(p.x, p.y + 20.dp.toPx()),
                        )
                    val label =
                        candidates.firstOrNull { q ->
                            q.x in w..width - w &&
                                q.y in
                                    paddingTop + 13.dp.toPx()..height -
                                            paddingBottom -
                                            13.dp.toPx() &&
                                !nearLine(q.x, q.y, w * .8f) &&
                                used.none {
                                    it.intersects(
                                        q.x - w,
                                        q.y - 13.dp.toPx(),
                                        q.x + w,
                                        q.y + 13.dp.toPx(),
                                    )
                                }
                        } ?: return
                    x = label.x
                    y = label.y
                }
                val box = android.graphics.RectF(x - w, y - 13.dp.toPx(), x + w, y + 13.dp.toPx())
                if (!primary && used.any { android.graphics.RectF.intersects(box, it) }) return
                used += box
                if (full && city != null) {
                    hitBoxes.add(box to city)
                    val touch = 12.dp.toPx()
                    hitBoxes.add(
                        android.graphics.RectF(
                            p.x - touch,
                            p.y - touch,
                            p.x + touch,
                            p.y + touch,
                        ) to city
                    )
                }
                drawIntoCanvas {
                    if (primary) {
                        paint.style = Paint.Style.FILL
                        paint.color = labelColor.toArgb()
                        it.nativeCanvas.drawRoundRect(box, 9.dp.toPx(), 9.dp.toPx(), paint)
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 1.dp.toPx()
                        paint.color = labelStroke.toArgb()
                        it.nativeCanvas.drawRoundRect(box, 9.dp.toPx(), 9.dp.toPx(), paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = if (primary) ink.toArgb() else muted.toArgb()
                    it.nativeCanvas.drawText(name, x, y + 4.dp.toPx(), paint)
                }
                if (!primary && !nearLine(p.x, p.y, 6.dp.toPx())) drawCircle(muted, 2.dp.toPx(), p)
            }
            drawName(start, r.a.name, true, start.y > end.y)
            drawName(end, r.b.name, true, start.y <= end.y)
            nearby.forEach { (p, _) -> drawName(pos(p), p.name, false) }
            labels.forEach { (point, city) ->
                if (point.distance(a) > r.km * .1 && point.distance(b) > r.km * .1)
                    drawName(pos(point), city.name, false, city = city)
            }
            listOf(start, end).forEach {
                drawCircle(Color.White, 9.dp.toPx(), it)
                drawCircle(if (it == start) accent else alertRed, 6.dp.toPx(), it)
            }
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

private fun rasterize(
    night: Boolean,
    terrain: Array<NativePath>,
    details: List<List<NativePath>>,
    view: Projection,
    mid: Place,
    cosLat: Double,
    densityPx: Float,
    width: Int,
    height: Int,
): Basemap {
    val unit = view.unit
    val center = view.center
    val bitmap =
        android.graphics.Bitmap.createBitmap(
            width.coerceAtLeast(1),
            height.coerceAtLeast(1),
            android.graphics.Bitmap.Config.ARGB_8888,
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
        ContextLayer.draw(nc, details, night, ((1.05f * densityPx) / unit).toFloat())

    return Basemap(bitmap, view)
}

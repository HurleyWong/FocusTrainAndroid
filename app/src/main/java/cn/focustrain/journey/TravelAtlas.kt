package cn.focustrain.journey

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as NativeCanvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as NativePath
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val ATLAS_SANS_BOLD: Typeface by lazy { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
private val ATLAS_MONO_BOLD: Typeface by lazy { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

enum class AtlasStyle(val title: String) {
    PAPER("极简纸墨"),
    OBSIDIAN("星夜轨迹"),
    VINTAGE("复古舆图"),
}

internal data class AtlasPalette(
    val matteBg: Int,
    val cardBg: Int,
    val cardBorder: Int,
    val mapWater: Int,
    val mapLand: Int,
    val mapCoast: Int,
    val gridLine: Int,
    val routeHalo: Int,
    val routePrimary: Int,
    val routeFrequent: Int,
    val routeCore: Int,
    val ink: Int,
    val muted: Int,
    val faint: Int,
    val pillBg: Int,
    val pillBorder: Int,
    val labelBg: Int,
    val labelBorder: Int,
    val darkStamps: Boolean,
)

internal fun atlasPalette(style: AtlasStyle): AtlasPalette =
    when (style) {
        AtlasStyle.PAPER ->
            AtlasPalette(
                matteBg = 0xFFF5F5F5.toInt(),
                cardBg = 0xFFFDFDFD.toInt(),
                cardBorder = 0x1A0D0D0D,
                mapWater = 0xFFDCEBF7.toInt(),
                mapLand = 0xFFEDF1EA.toInt(),
                mapCoast = 0xFFB8CCE0.toInt(),
                gridLine = 0x140D0D0D,
                routeHalo = 0xF0FFFFFF.toInt(),
                routePrimary = 0xFF0285FF.toInt(),
                routeFrequent = 0xFF0056CC.toInt(),
                routeCore = 0xCC9AD2FF.toInt(),
                ink = 0xFF0D0D0D.toInt(),
                muted = 0x990D0D0D.toInt(),
                faint = 0x5C0D0D0D,
                pillBg = 0x0A0D0D0D,
                pillBorder = 0x160D0D0D,
                labelBg = 0xF2FDFDFD.toInt(),
                labelBorder = 0x240D0D0D,
                darkStamps = false,
            )
        AtlasStyle.OBSIDIAN ->
            AtlasPalette(
                matteBg = 0xFF09090B.toInt(),
                cardBg = 0xFF141417.toInt(),
                cardBorder = 0x22FAFAFA,
                mapWater = 0xFF0D1016.toInt(),
                mapLand = 0xFF1A1F28.toInt(),
                mapCoast = 0xFF283140.toInt(),
                gridLine = 0x14FAFAFA,
                routeHalo = 0x454DA3FF,
                routePrimary = 0xFF4DA3FF.toInt(),
                routeFrequent = 0xFF7EC8FF.toInt(),
                routeCore = 0xE6FFFFFF.toInt(),
                ink = 0xFFFAFAFA.toInt(),
                muted = 0x99FAFAFA.toInt(),
                faint = 0x5CFAFAFA,
                pillBg = 0x12FAFAFA,
                pillBorder = 0x22FAFAFA,
                labelBg = 0xEB181B22.toInt(),
                labelBorder = 0x2EFAFAFA,
                darkStamps = true,
            )
        AtlasStyle.VINTAGE ->
            AtlasPalette(
                matteBg = 0xFFEDE6D9.toInt(),
                cardBg = 0xFFF9F5EC.toInt(),
                cardBorder = 0x243B2E1E,
                mapWater = 0xFFD9E3E0.toInt(),
                mapLand = 0xFFEFE8D8.toInt(),
                mapCoast = 0xFFBAC8C4.toInt(),
                gridLine = 0x183B2E1E,
                routeHalo = 0xECFAF5EB.toInt(),
                routePrimary = 0xFFC0392B.toInt(),
                routeFrequent = 0xFF8F2217.toInt(),
                routeCore = 0xCCF5B7B1.toInt(),
                ink = 0xFF241C14.toInt(),
                muted = 0x99241C14.toInt(),
                faint = 0x5C241C14,
                pillBg = 0x0F241C14,
                pillBorder = 0x1C241C14,
                labelBg = 0xF2FAF5EB.toInt(),
                labelBorder = 0x28241C14,
                darkStamps = false,
            )
    }

data class AtlasLeg(
    val from: Station,
    val to: Station,
    val number: String,
    val points: List<Place>,
    val trips: Int,
    val km: Double,
)

data class AtlasNode(
    val city: String,
    val displayName: String,
    val province: String,
    val stationCode: String,
    val point: Place,
    val visits: Int,
    val arrived: Boolean,
    val firstDateLabel: String,
    val spec: CityStampSpec,
)

data class TravelAtlas(
    val legs: List<AtlasLeg>,
    val nodes: List<AtlasNode>,
    val totalTrips: Int,
    val totalKm: Double,
    val totalDurationMs: Long,
    val cityCount: Int,
    val provinceCount: Int,
    val firstDate: LocalDate?,
    val lastDate: LocalDate?,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
) {
    val isEmpty
        get() = legs.isEmpty()

    val center: Place
        get() = Place("", (minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)

    val topMilestone: Milestone?
        get() = milestones.lastOrNull { totalKm >= it.distance }

    /** Featured arrived city nodes (highest visits, then most recent) for poster stamp showcase. */
    val featuredStamps: List<AtlasNode>
        get() = nodes.filter { it.arrived }.sortedByDescending { it.visits }
}

/** China mainland + rail coverage bounding box for "全国全图" view. */
private const val CHINA_MIN_LAT = 18.0
private const val CHINA_MAX_LAT = 53.5
private const val CHINA_MIN_LON = 73.5
private const val CHINA_MAX_LON = 134.8

/** Decimate very dense OSM rail polylines for crisp, fast multi-route atlas rendering. */
internal fun simplifyTrackPoints(points: List<Place>, minStepDeg: Double = 0.006): List<Place> {
    if (points.size <= 3) return points
    val out = ArrayList<Place>(points.size / 2 + 2)
    var last = points.first()
    out.add(last)
    val minSq = minStepDeg * minStepDeg
    for (i in 1 until points.lastIndex) {
        val p = points[i]
        val dx = p.lon - last.lon
        val dy = p.lat - last.lat
        if (dx * dx + dy * dy >= minSq) {
            out.add(p)
            last = p
        }
    }
    if (out.last() != points.last()) out.add(points.last())
    return out
}

/**
 * Pure aggregation builder combining all completed train journeys into a single [TravelAtlas].
 * [resolvePoints] can return real OSM rail coordinates via [Planner], falling back to endpoints.
 */
fun buildTravelAtlas(
    history: List<Journey>,
    resolvePoints: (Station, Station, String) -> List<Place> = { a, b, _ -> listOf(a.point, b.point) },
): TravelAtlas {
    val arrived = history.filterNot { it.cancelled }
    if (arrived.isEmpty()) {
        return TravelAtlas(
            legs = emptyList(),
            nodes = emptyList(),
            totalTrips = 0,
            totalKm = 0.0,
            totalDurationMs = 0L,
            cityCount = 0,
            provinceCount = 0,
            firstDate = null,
            lastDate = null,
            minLat = CHINA_MIN_LAT,
            maxLat = CHINA_MAX_LAT,
            minLon = CHINA_MIN_LON,
            maxLon = CHINA_MAX_LON,
        )
    }

    // Group repeated journeys along the same corridor so frequent lines glow richer
    val grouped =
        arrived.groupBy { trip ->
            val a = trip.route.a.name
            val b = trip.route.b.name
            if (a <= b) Triple(a, b, trip.route.number) else Triple(b, a, trip.route.number)
        }

    val legs =
        grouped.values
            .map { trips ->
                val sample = trips.first()
                val raw = resolvePoints(sample.route.a, sample.route.b, sample.route.number)
                val pts =
                    if (raw.size >= 2) simplifyTrackPoints(raw)
                    else listOf(sample.route.a.point, sample.route.b.point)
                AtlasLeg(
                    from = sample.route.a,
                    to = sample.route.b,
                    number = sample.route.number,
                    points = pts,
                    trips = trips.size,
                    km = sample.route.km,
                )
            }
            .sortedBy { it.trips }

    // Aggregate touched cities (origins & destinations) without cluttering multi-station cities
    val cityStats = LinkedHashMap<String, MutableList<Pair<Station, Journey?>>>()
    for (j in arrived) {
        cityStats.getOrPut(j.route.b.city) { ArrayList() }.add(j.route.b to j)
        cityStats.getOrPut(j.route.a.city) { ArrayList() }.add(j.route.a to null)
    }

    val fmt = FMT_STAMP_DATE
    val nodes =
        cityStats.entries
            .map { (city, entries) ->
                val arrivals = entries.mapNotNull { it.second }
                val primaryStation =
                    entries
                        .groupingBy { it.first }
                        .eachCount()
                        .maxBy { it.value }
                        .key
                val firstArrival = arrivals.minByOrNull { it.start }
                val firstDay =
                    firstArrival?.let { (it.creditDate ?: localDay(it.end)).format(fmt) }.orEmpty()
                val spec = cityStampSpec(city, primaryStation.province)
                AtlasNode(
                    city = city,
                    displayName = spec.displayName,
                    province = primaryStation.province,
                    stationCode = primaryStation.code,
                    point = primaryStation.point,
                    visits = arrivals.size.coerceAtLeast(1),
                    arrived = arrivals.isNotEmpty(),
                    firstDateLabel = firstDay,
                    spec = spec,
                )
            }
            .sortedWith(compareByDescending<AtlasNode> { it.arrived }.thenByDescending { it.visits })

    var minLat = Double.POSITIVE_INFINITY
    var maxLat = Double.NEGATIVE_INFINITY
    var minLon = Double.POSITIVE_INFINITY
    var maxLon = Double.NEGATIVE_INFINITY
    for (leg in legs) {
        for (p in leg.points) {
            if (p.lat < minLat) minLat = p.lat
            if (p.lat > maxLat) maxLat = p.lat
            if (p.lon < minLon) minLon = p.lon
            if (p.lon > maxLon) maxLon = p.lon
        }
    }
    // Guarantee comfortable minimum geographic span (~2.4° lat / 3.2° lon) for short trips
    val latSpan = max(2.4, (maxLat - minLat) * 1.25)
    val lonSpan = max(3.2, (maxLon - minLon) * 1.25)
    val cLat = (minLat + maxLat) / 2.0
    val cLon = (minLon + maxLon) / 2.0
    minLat = (cLat - latSpan / 2.0).coerceAtLeast(15.0)
    maxLat = (cLat + latSpan / 2.0).coerceAtMost(56.0)
    minLon = (cLon - lonSpan / 2.0).coerceAtLeast(71.0)
    maxLon = (cLon + lonSpan / 2.0).coerceAtMost(137.0)

    val days = arrived.map { it.creditDate ?: localDay(it.end) }
    val provinces = nodes.mapNotNull { it.province.takeIf(String::isNotBlank) }.toSet()

    return TravelAtlas(
        legs = legs,
        nodes = nodes,
        totalTrips = arrived.size,
        totalKm = arrived.sumOf { it.route.km },
        totalDurationMs = arrived.sumOf { it.duration },
        cityCount = nodes.count { it.arrived },
        provinceCount = provinces.size,
        firstDate = days.minOrNull(),
        lastDate = days.maxOrNull(),
        minLat = minLat,
        maxLat = maxLat,
        minLon = minLon,
        maxLon = maxLon,
    )
}

/** Resolves all completed journeys' real OSM railway polylines off the main thread. */
internal fun Store.buildResolvedAtlas(history: List<Journey>): TravelAtlas {
    val trackCache = HashMap<Triple<String, String, String>, List<Place>>()
    return buildTravelAtlas(history) { a, b, number ->
        val key = Triple(a.name, b.name, number)
        trackCache.getOrPut(key) {
            val train =
                if (number.isNotBlank())
                    timetable.direct(a.name, b.name).firstOrNull { it.number == number }
                else null
            val track =
                if (train != null && train.stops.isNotEmpty()) {
                    val via = train.stops.mapNotNull(byName::get)
                    planner.via(listOf(a) + via + b) ?: planner.find(a, b)
                } else {
                    planner.find(a, b)
                }
            track?.points ?: listOf(a.point, b.point)
        }
    }
}

@Composable
fun rememberTravelAtlas(s: Store): TravelAtlas? {
    val history = s.history
    val cached = s.cachedTravelAtlas(history)
    val atlas by
        produceState<TravelAtlas?>(cached, history) {
            value = cached ?: withContext(Dispatchers.Default) { s.resolveTravelAtlas(history) }
        }
    return cached ?: atlas
}

internal data class AtlasBasemap(val image: Bitmap, val unit: Double, val cx: Float, val cy: Float)

private fun drawAtlasTerrain(
    canvas: NativeCanvas,
    bounds: RectF,
    terrain: Array<NativePath>?,
    palette: AtlasPalette,
    mid: Place,
    cosLat: Double,
    unit: Double,
    cx: Float,
    cy: Float,
    densityPx: Float,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.style = Paint.Style.FILL
    paint.color = palette.mapWater
    canvas.drawRect(bounds, paint)

    if (terrain != null && unit > 0) {
        canvas.save()
        val m = Matrix()
        m.setScale((unit * cosLat).toFloat(), -unit.toFloat())
        m.postTranslate(
            cx - (mid.lon * unit * cosLat).toFloat(),
            cy + (mid.lat * unit).toFloat(),
        )
        canvas.concat(m)
        val riverStroke = ((1.35f * densityPx) / unit.coerceAtLeast(0.001)).toFloat()
        val coastStroke = ((0.9f * densityPx) / unit.coerceAtLeast(0.001)).toFloat()
        terrain.forEachIndexed { i, path ->
            when (i) {
                0 -> {
                    paint.style = Paint.Style.FILL
                    paint.color = palette.mapLand
                    canvas.drawPath(path, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = coastStroke
                    paint.color = palette.mapCoast
                    canvas.drawPath(path, paint)
                }
                1 -> {
                    paint.style = Paint.Style.FILL
                    paint.color = palette.mapWater
                    canvas.drawPath(path, paint)
                }
                2 -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = riverStroke
                    paint.color = palette.mapWater
                    canvas.drawPath(path, paint)
                }
            }
        }
        canvas.restore()
    }
}

private fun rasterizeAtlasTerrain(
    width: Int,
    height: Int,
    terrain: Array<NativePath>,
    palette: AtlasPalette,
    mid: Place,
    cosLat: Double,
    unit: Double,
    cx: Float,
    cy: Float,
    densityPx: Float,
): AtlasBasemap {
    val bitmap =
        Bitmap.createBitmap(
            width.coerceAtLeast(1),
            height.coerceAtLeast(1),
            Bitmap.Config.RGB_565,
        )
    val canvas = NativeCanvas(bitmap)
    drawAtlasTerrain(
        canvas = canvas,
        bounds = RectF(0f, 0f, width.toFloat(), height.toFloat()),
        terrain = terrain,
        palette = palette,
        mid = mid,
        cosLat = cosLat,
        unit = unit,
        cx = cx,
        cy = cy,
        densityPx = densityPx,
    )
    return AtlasBasemap(bitmap, unit, cx, cy)
}

/**
 * Draws the China basemap, graticule, all traveled railway corridors, city nodes, and collision-free
 * city labels inside [bounds] on any [NativeCanvas] (used for both live Compose view & exported PNG).
 */
internal fun drawTravelAtlasMap(
    canvas: NativeCanvas,
    bounds: RectF,
    atlas: TravelAtlas,
    terrain: Array<NativePath>?,
    palette: AtlasPalette,
    chinaWide: Boolean,
    densityPx: Float,
    camera: Camera = Camera(),
    showScaleAndCompass: Boolean = false,
    cachedBasemap: AtlasBasemap? = null,
) {
    val w = bounds.width()
    val h = bounds.height()
    if (w <= 1f || h <= 1f) return

    val minLat = if (chinaWide || atlas.isEmpty) CHINA_MIN_LAT else atlas.minLat
    val maxLat = if (chinaWide || atlas.isEmpty) CHINA_MAX_LAT else atlas.maxLat
    val minLon = if (chinaWide || atlas.isEmpty) CHINA_MIN_LON else atlas.minLon
    val maxLon = if (chinaWide || atlas.isEmpty) CHINA_MAX_LON else atlas.maxLon
    val mid = Place("", (minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)
    val cosLat = cos(Math.toRadians(mid.lat))

    val fit =
        min(
            w * 0.84 / max(0.2, (maxLon - minLon) * cosLat),
            h * 0.82 / max(0.2, maxLat - minLat),
        )
    val unit = fit * camera.zoom
    val cx = bounds.centerX() + camera.pan.x
    val cy = bounds.centerY() + camera.pan.y

    fun px(lon: Double): Float = cx + ((lon - mid.lon) * unit * cosLat).toFloat()
    fun py(lat: Double): Float = cy + ((mid.lat - lat) * unit).toFloat()

    canvas.save()
    canvas.clipRect(bounds)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 1-2. Water + China Terrain (use cached RGB_565 bitmap for interactive 60fps gestures)
    if (cachedBasemap != null) {
        paint.style = Paint.Style.FILL
        paint.color = palette.mapWater
        canvas.drawRect(bounds, paint)
        val scale = (unit / cachedBasemap.unit).toFloat()
        val tx = cx - cachedBasemap.cx * scale
        val ty = cy - cachedBasemap.cy * scale
        val bmMatrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(tx, ty)
        }
        canvas.drawBitmap(cachedBasemap.image, bmMatrix, Paint(Paint.FILTER_BITMAP_FLAG))
    } else {
        drawAtlasTerrain(canvas, bounds, terrain, palette, mid, cosLat, unit, cx, cy, densityPx)
    }

    // 3. Subtle cartographic graticule lines (lat/lon grid)
    val stepDeg = if (unit * cosLat > 45.0 * densityPx) 2 else if (unit * cosLat > 18.0 * densityPx) 5 else 10
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 0.8f * densityPx
    paint.color = palette.gridLine
    paint.pathEffect = DashPathEffect(floatArrayOf(4f * densityPx, 4f * densityPx), 0f)
    for (lon in 70..140 step stepDeg) {
        val x = px(lon.toDouble())
        if (x in bounds.left..bounds.right) canvas.drawLine(x, bounds.top, x, bounds.bottom, paint)
    }
    for (lat in 15..55 step stepDeg) {
        val y = py(lat.toDouble())
        if (y in bounds.top..bounds.bottom) canvas.drawLine(bounds.left, y, bounds.right, y, paint)
    }
    paint.pathEffect = null

    // 4. All Traveled Railway Corridors (3-layer crisp halo + frequency-weighted track + highlight core)
    if (atlas.legs.isNotEmpty()) {
        val paths =
            atlas.legs.map { leg ->
                val p = NativePath()
                leg.points.forEachIndexed { idx, pt ->
                    val x = px(pt.lon)
                    val y = py(pt.lat)
                    if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                leg to p
            }

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        // Layer A: Outer halo / glow
        for ((leg, path) in paths) {
            val weightBoost = min(2.2f, 1f + (leg.trips - 1) * 0.28f)
            paint.color = palette.routeHalo
            paint.strokeWidth = (5.4f * weightBoost) * densityPx
            canvas.drawPath(path, paint)
        }
        // Layer B: Primary track line
        for ((leg, path) in paths) {
            val weightBoost = min(1.8f, 1f + (leg.trips - 1) * 0.24f)
            paint.color = if (leg.trips >= 2) palette.routeFrequent else palette.routePrimary
            paint.strokeWidth = (2.75f * weightBoost) * densityPx
            canvas.drawPath(path, paint)
        }
        // Layer C: Luminous inner rail core for multi-trip corridors or Obsidian night mode
        for ((leg, path) in paths) {
            if (leg.trips >= 2 || palette.darkStamps) {
                paint.color = palette.routeCore
                paint.strokeWidth = 0.95f * densityPx
                canvas.drawPath(path, paint)
            }
        }
    }

    // 5. City Station Nodes & Collision-Avoided Labels
    val usedBoxes = ArrayList<RectF>()
    val padEdge = 10f * densityPx
    val textPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ATLAS_SANS_BOLD
            textAlign = Paint.Align.CENTER
            textSize = 11.2f * densityPx
        }
    val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = palette.labelBg }
    val boxStrokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * densityPx
            color = palette.labelBorder
        }

    // First draw all node dots so labels always sit cleanly above markers
    for (node in atlas.nodes) {
        val x = px(node.point.lon)
        val y = py(node.point.lat)
        if (x < bounds.left - 8f || x > bounds.right + 8f || y < bounds.top - 8f || y > bounds.bottom + 8f)
            continue
        val outerR = (if (node.arrived) 5.2f else 3.8f) * densityPx
        val innerR = (if (node.arrived) 3.3f else 2.2f) * densityPx
        paint.style = Paint.Style.FILL
        paint.color = palette.cardBg
        canvas.drawCircle(x, y, outerR, paint)
        paint.color =
            if (node.arrived) node.spec.ink.argb(palette.darkStamps)
            else palette.routePrimary
        canvas.drawCircle(x, y, innerR, paint)
    }

    // Then place collision-free pill labels for visible cities (most visited first)
    for (node in atlas.nodes) {
        val x = px(node.point.lon)
        val y = py(node.point.lat)
        if (x < bounds.left + padEdge || x > bounds.right - padEdge || y < bounds.top + padEdge || y > bounds.bottom - padEdge)
            continue
        val label = node.displayName
        val tw = textPaint.measureText(label)
        val hw = tw / 2f + 6.5f * densityPx
        val hh = 9.2f * densityPx
        val gapY = 14.5f * densityPx
        val gapX = hw + 8f * densityPx

        val candidates =
            listOf(
                x to (y - gapY),
                x to (y + gapY),
                (x + gapX) to y,
                (x - gapX) to y,
            )
        var chosen: RectF? = null
        var textCenterX = x
        var textCenterY = y - gapY
        for ((cxLab, cyLab) in candidates) {
            val bx = cxLab.coerceIn(bounds.left + padEdge + hw, bounds.right - padEdge - hw)
            val by = cyLab.coerceIn(bounds.top + padEdge + hh, bounds.bottom - padEdge - hh)
            val rect = RectF(bx - hw, by - hh, bx + hw, by + hh)
            if (usedBoxes.none { RectF.intersects(it, rect) }) {
                chosen = rect
                textCenterX = bx
                textCenterY = by
                break
            }
        }
        val rect = chosen ?: continue
        usedBoxes.add(rect)
        val radius = 6.5f * densityPx
        canvas.drawRoundRect(rect, radius, radius, boxBgPaint)
        canvas.drawRoundRect(rect, radius, radius, boxStrokePaint)
        textPaint.color = palette.ink
        val fm = textPaint.fontMetrics
        val baseline = textCenterY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, textCenterX, baseline, textPaint)
    }

    // 6. Optional Cartographic Scale Bar & North Compass (for exported poster / full screen)
    if (showScaleAndCompass) {
        val kmPerPx = 111.32 / max(0.001, unit)
        val targetKm = kmPerPx * (92f * densityPx)
        val niceKm =
            listOf(10, 20, 50, 100, 200, 300, 500, 1000, 1500)
                .minBy { abs(it - targetKm) }
        val barPx = (niceKm / kmPerPx).toFloat().coerceIn(36f * densityPx, 130f * densityPx)

        val scaleText = "$niceKm km"
        val scaleLabel =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.muted
                typeface = ATLAS_MONO_BOLD
                textSize = 9.5f * densityPx
            }
        val labelW = scaleLabel.measureText(scaleText)

        // Bottom-left scale bar chip (dynamically measured so label never clips)
        val pad = 16f * densityPx
        val scaleY = bounds.bottom - pad
        val scaleX = bounds.left + pad
        val pillH = 24f * densityPx
        val padL = 12f * densityPx
        val gap = 8f * densityPx
        val padR = 12f * densityPx
        val scaleRect = RectF(scaleX, scaleY - pillH, scaleX + padL + barPx + gap + labelW + padR, scaleY)
        canvas.drawRoundRect(scaleRect, pillH / 2f, pillH / 2f, boxBgPaint)
        canvas.drawRoundRect(scaleRect, pillH / 2f, pillH / 2f, boxStrokePaint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f * densityPx
        paint.color = palette.ink
        val lineY = scaleRect.centerY() + 2f * densityPx
        val lx0 = scaleRect.left + padL
        val lx1 = lx0 + barPx
        canvas.drawLine(lx0, lineY, lx1, lineY, paint)
        canvas.drawLine(lx0, lineY - 3.5f * densityPx, lx0, lineY + 1f, paint)
        canvas.drawLine(lx1, lineY - 3.5f * densityPx, lx1, lineY + 1f, paint)

        canvas.drawText(scaleText, lx1 + gap, scaleRect.centerY() + 3.5f * densityPx, scaleLabel)

        // Top-right subtle North Compass badge
        val compassR = 14f * densityPx
        val nCx = bounds.right - pad - compassR
        val nCy = bounds.top + pad + compassR
        canvas.drawCircle(nCx, nCy, compassR, boxBgPaint)
        canvas.drawCircle(nCx, nCy, compassR, boxStrokePaint)
        val nPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.ink
                typeface = ATLAS_MONO_BOLD
                textAlign = Paint.Align.CENTER
                textSize = 10f * densityPx
            }
        canvas.drawText("N", nCx, nCy + 3.5f * densityPx, nPaint)
    }

    canvas.restore()
}

/**
 * Renders a high-resolution `1440 x 1920` (3:4 editorial poster) PNG Bitmap combining:
 * - OpenUI gallery matte frame & header with date range
 * - All completed railway routes on China terrain with scale bar & compass
 * - 4-column tabular journey metrics
 * - Up to 5 bespoke destination vector city stamps
 */
fun renderTravelAtlasPoster(
    atlas: TravelAtlas,
    terrain: Array<NativePath>?,
    atlasStyle: AtlasStyle,
    chinaWide: Boolean,
): Bitmap {
    val w = 1440
    val h = 1920
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = NativeCanvas(bitmap)
    val p = atlasPalette(atlasStyle)

    // 1. Matte background + crisp rounded card
    canvas.drawColor(p.matteBg)
    val cardRect = RectF(54f, 54f, w - 54f, h - 54f)
    val cardRadius = 44f
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = p.cardBg }
    val borderPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = p.cardBorder
        }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, fillPaint)
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, borderPaint)

    val sansBold = ATLAS_SANS_BOLD
    val sansNorm = Typeface.DEFAULT
    val monoBold = ATLAS_MONO_BOLD

    // 2. Editorial Masthead Header
    val leftX = 112f
    val rightX = w - 112f

    // Solid train monogram icon matching Toolbar
    val logoRect = RectF(leftX, 108f, leftX + 68f, 176f)
    val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.ink }
    canvas.drawRoundRect(logoRect, 18f, 18f, logoBg)
    val logoFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.cardBg; style = Paint.Style.FILL }
    val logoCut = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.ink; style = Paint.Style.FILL }
    val lcx = logoRect.centerX()
    val lcy = logoRect.centerY()
    canvas.drawRoundRect(RectF(lcx - 14f, lcy - 17f, lcx + 14f, lcy + 11f), 7f, 7f, logoFg)
    canvas.drawRoundRect(RectF(lcx - 10f, lcy - 12f, lcx + 10f, lcy - 2f), 3f, 3f, logoCut)
    canvas.drawCircle(lcx - 6.5f, lcy + 5f, 2.6f, logoCut)
    canvas.drawCircle(lcx + 6.5f, lcy + 5f, 2.6f, logoCut)
    val railStroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.cardBg
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
        }
    canvas.drawLine(lcx - 9f, lcy + 13f, lcx - 13f, lcy + 19f, railStroke)
    canvas.drawLine(lcx + 9f, lcy + 13f, lcx + 13f, lcy + 19f, railStroke)

    val eyebrow =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.muted
            typeface = monoBold
            textSize = 22f
            letterSpacing = 0.12f
        }
    canvas.drawText("FOCUS TRAIN  ·  RAILWAY ATLAS", leftX + 90f, 134f, eyebrow)

    val titlePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink
            typeface = sansBold
            textSize = 44f
        }
    canvas.drawText("我的火车旅行路线图", leftX + 88f, 182f, titlePaint)

    // Date range pill on top right
    val fmt = FMT_ATLAS_DATE
    val dateRange =
        when {
            atlas.firstDate != null && atlas.lastDate != null && atlas.firstDate != atlas.lastDate ->
                "${atlas.firstDate.format(fmt)} — ${atlas.lastDate.format(fmt)}"
            atlas.lastDate != null -> atlas.lastDate.format(fmt)
            else -> "中国铁路足迹"
        }
    val pillTextPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink
            typeface = monoBold
            textSize = 23f
        }
    val pillW = pillTextPaint.measureText(dateRange) + 48f
    val datePill = RectF(rightX - pillW, 118f, rightX, 172f)
    canvas.drawRoundRect(datePill, 27f, 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.pillBg })
    canvas.drawRoundRect(
        datePill,
        27f,
        27f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = p.pillBorder
        },
    )
    canvas.drawText(dateRange, datePill.left + 24f, datePill.centerY() + 8f, pillTextPaint)

    // 3. Hero Route Map Frame (1010px tall!)
    val mapRect = RectF(leftX, 224f, rightX, 1236f)
    val mapPath = NativePath().apply { addRoundRect(mapRect, 30f, 30f, NativePath.Direction.CW) }
    canvas.save()
    canvas.clipPath(mapPath)
    drawTravelAtlasMap(
        canvas = canvas,
        bounds = mapRect,
        atlas = atlas,
        terrain = terrain,
        palette = p,
        chinaWide = chinaWide,
        densityPx = 2.4f,
        camera = Camera(),
        showScaleAndCompass = true,
    )
    canvas.restore()
    canvas.drawRoundRect(mapRect, 30f, 30f, borderPaint)

    // 4. 4-Column Tabular Stats Strip
    val statsTop = 1280f
    val statsBot = 1432f
    val statsRect = RectF(leftX, statsTop, rightX, statsBot)
    canvas.drawRoundRect(statsRect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.pillBg })
    canvas.drawRoundRect(statsRect, 26f, 26f, borderPaint)

    val hours = atlas.totalDurationMs / 3600000.0
    val durationLabel =
        if (hours >= 10.0) String.format(Locale.US, "%.1f h", hours)
        else "${atlas.totalDurationMs / 60000} 分"
    val metrics =
        listOf(
            String.format(Locale.US, "%.1f", atlas.totalKm) to "累计公里 (km)",
            "${atlas.totalTrips}" to "完成旅程 (趟)",
            "${atlas.cityCount}" to "点亮城市 (座)",
            durationLabel to "累计专注时长",
        )
    val colW = statsRect.width() / metrics.size
    val valPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink
            typeface = sansBold
            textAlign = Paint.Align.CENTER
            textSize = 46f
        }
    val subPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.muted
            typeface = sansNorm
            textAlign = Paint.Align.CENTER
            textSize = 23f
        }
    metrics.forEachIndexed { idx, (v, label) ->
        val mx = statsRect.left + colW * idx + colW / 2f
        if (idx > 0) {
            val dx = statsRect.left + colW * idx
            canvas.drawLine(dx, statsTop + 32f, dx, statsBot - 32f, borderPaint)
        }
        canvas.drawText(v, mx, statsTop + 76f, valPaint)
        canvas.drawText(label, mx, statsTop + 118f, subPaint)
    }

    // 5. Bespoke Destination City Stamps Showcase Row
    val stamps = atlas.featuredStamps.take(5)
    val stampCenterY = 1608f
    if (stamps.isNotEmpty()) {
        val count = stamps.size
        val slot = (rightX - leftX) / max(count, 5)
        val totalSpan = slot * count
        val startX = (leftX + rightX - totalSpan) / 2f + slot / 2f
        stamps.forEachIndexed { idx, node ->
            drawCityStampCanvas(
                canvas = canvas,
                cx = startX + idx * slot,
                cy = stampCenterY,
                diameter = 208f,
                spec = node.spec,
                stationCode = node.stationCode,
                dateLabel = node.firstDateLabel,
                night = p.darkStamps,
                tilted = true,
                compact = false,
            )
        }
    } else {
        val emptyHint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.muted
                textAlign = Paint.Align.CENTER
                textSize = 28f
            }
        canvas.drawText("开启下一趟专注列车，点亮更多城市专属纪念章", w / 2f, stampCenterY + 10f, emptyHint)
    }

    // 6. Editorial Footer Signature
    val footerLineY = 1748f
    canvas.drawLine(leftX, footerLineY, rightX, footerLineY, borderPaint)
    val footLeft =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink
            typeface = sansBold
            textSize = 26f
        }
    val footSub =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.muted
            typeface = sansNorm
            textSize = 22f
        }
    canvas.drawText("专注列车 · FocusTrain", leftX, 1806f, footLeft)
    canvas.drawText("把每一次专注，走成山河远行", leftX + 296f, 1805f, footSub)

    val rightFootText =
        atlas.topMilestone?.let { "成就 · ${it.name}  ·  ${atlas.provinceCount} 省市" }
            ?: if (atlas.provinceCount > 0) "足迹遍及 ${atlas.provinceCount} 个省市" else "© OSM · Natural Earth"
    val footRight =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.muted
            typeface = monoBold
            textAlign = Paint.Align.RIGHT
            textSize = 22f
        }
    canvas.drawText(rightFootText, rightX, 1805f, footRight)

    return bitmap
}

private val atlasExporter = Executors.newSingleThreadExecutor()

/** Saves the full-resolution Travel Route Atlas poster PNG to the user's photo gallery. */
fun saveAtlasPoster(
    context: Context,
    s: Store,
    atlas: TravelAtlas,
    style: AtlasStyle,
    chinaWide: Boolean,
    onDone: () -> Unit = {},
) {
    val app = context.applicationContext
    atlasExporter.execute {
        val result = runCatching {
            val terrain = Terrain.load(s)
            val bitmap = renderTravelAtlasPoster(atlas, terrain, style, chinaWide)
            try {
                val resolver = app.contentResolver
                val stamp = System.currentTimeMillis()
                val v =
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "FocusTrain-RouteMap-$stamp.png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FocusTrain")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                val uri =
                    checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v))
                try {
                    checkNotNull(resolver.openOutputStream(uri)).use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    v.clear()
                    v.put(MediaStore.Images.Media.IS_PENDING, 0)
                    check(resolver.update(uri, v, null, null) > 0)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } finally {
                bitmap.recycle()
            }
        }
        Handler(Looper.getMainLooper()).post {
            onDone()
            Toast.makeText(
                    app,
                    if (result.isSuccess) "火车旅行路线图已保存到相册" else "保存失败，请检查存储空间",
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }
}

/** Renders the Travel Route Atlas poster PNG to cache and launches Android's native share sheet. */
fun shareAtlasPoster(
    context: Context,
    s: Store,
    atlas: TravelAtlas,
    style: AtlasStyle,
    chinaWide: Boolean,
    onDone: () -> Unit = {},
) {
    val app = context.applicationContext
    atlasExporter.execute {
        val result = runCatching {
            val terrain = Terrain.load(s)
            val bitmap = renderTravelAtlasPoster(atlas, terrain, style, chinaWide)
            val dir = File(app.cacheDir, "shares").apply { mkdirs() }
            // Keep share cache tidy
            dir.listFiles()?.forEach { old -> if (System.currentTimeMillis() - old.lastModified() > 3600_000L) old.delete() }
            val file = File(dir, "FocusTrain-RouteMap-${System.currentTimeMillis()}.png")
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
            FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
        }
        Handler(Looper.getMainLooper()).post {
            onDone()
            result
                .onSuccess { uri ->
                    val share =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "我在专注列车累计行进 %.1f km，完成了 %d 趟火车旅程，点亮 %d 座城市！".format(
                                    Locale.US,
                                    atlas.totalKm,
                                    atlas.totalTrips,
                                    atlas.cityCount,
                                ),
                            )
                            clipData = ClipData.newRawUri("火车旅行路线图", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    val chooser =
                        Intent.createChooser(share, "分享火车旅行路线图").apply {
                            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    runCatching { context.startActivity(chooser) }.onFailure {
                        Toast.makeText(app, "未找到可用的分享应用", Toast.LENGTH_SHORT).show()
                    }
                }
                .onFailure {
                    Toast.makeText(app, "生成分享图片失败，请重试", Toast.LENGTH_SHORT).show()
                }
        }
    }
}

/** Interactive Compose canvas for the aggregated multi-journey travel route atlas. */
@Composable
fun TravelAtlasCanvas(
    s: Store,
    atlas: TravelAtlas,
    style: AtlasStyle,
    chinaWide: Boolean,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val terrain by
        produceState<Array<NativePath>?>(null) {
            value = withContext(Dispatchers.Default) { Terrain.load(s) }
        }
    val palette = remember(style) { atlasPalette(style) }
    val densityPx = LocalDensity.current.density
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    var camera by remember(atlas, chinaWide, sizePx) { mutableStateOf(Camera()) }

    val origin = Offset(sizePx.width / 2f, sizePx.height / 2f)
    fun transform(anchor: Offset, drag: Offset, factor: Float) {
        val limit = Offset(sizePx.width * 1.2f * camera.zoom, sizePx.height * 1.2f * camera.zoom)
        camera = camera.transform(anchor - origin, drag, factor, 18f, limit)
    }

    // Offscreen RGB_565 cache of the 37k-vertex China terrain so pinch/pan stays 60fps.
    val basemap by
        key(atlas, chinaWide, palette, sizePx) {
            produceState<AtlasBasemap?>(null, terrain, camera, densityPx) {
                if (sizePx.width <= 0 || sizePx.height <= 0 || terrain == null) return@produceState
                if (value != null) delay(48)
                val minLat = if (chinaWide || atlas.isEmpty) CHINA_MIN_LAT else atlas.minLat
                val maxLat = if (chinaWide || atlas.isEmpty) CHINA_MAX_LAT else atlas.maxLat
                val minLon = if (chinaWide || atlas.isEmpty) CHINA_MIN_LON else atlas.minLon
                val maxLon = if (chinaWide || atlas.isEmpty) CHINA_MAX_LON else atlas.maxLon
                val mid = Place("", (minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)
                val cosLat = cos(Math.toRadians(mid.lat))
                val fit =
                    min(
                        sizePx.width * 0.84 / max(0.2, (maxLon - minLon) * cosLat),
                        sizePx.height * 0.82 / max(0.2, maxLat - minLat),
                    )
                val unit = fit * camera.zoom
                val marginX = if (interactive) sizePx.width / 8 else 0
                val marginY = if (interactive) sizePx.height / 8 else 0
                val cx = sizePx.width / 2f + camera.pan.x + marginX
                val cy = sizePx.height / 2f + camera.pan.y + marginY
                value =
                    withContext(Dispatchers.Default) {
                        rasterizeAtlasTerrain(
                            width = sizePx.width + marginX * 2,
                            height = sizePx.height + marginY * 2,
                            terrain = terrain!!,
                            palette = palette,
                            mid = mid,
                            cosLat = cosLat,
                            unit = unit,
                            cx = cx,
                            cy = cy,
                            densityPx = densityPx,
                        )
                    }
            }
        }

    val gestures =
        if (interactive)
            Modifier.pointerInput(atlas, chinaWide, sizePx) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    transform(centroid, pan, zoom)
                }
            }
        else Modifier

    val boundsRect = remember { RectF() }
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged { sizePx = it }
            .then(gestures)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            boundsRect.set(0f, 0f, size.width, size.height)
            drawIntoCanvas { c ->
                drawTravelAtlasMap(
                    canvas = c.nativeCanvas,
                    bounds = boundsRect,
                    atlas = atlas,
                    terrain = terrain,
                    palette = palette,
                    chinaWide = chinaWide,
                    densityPx = densityPx,
                    camera = camera,
                    showScaleAndCompass = interactive,
                    cachedBasemap = basemap,
                )
            }
        }
        if (interactive) {
            Column(
                Modifier.align(Alignment.CenterEnd)
                    .padding(10.dp)
                    .clip(RadiusXl)
                    .background(Open.glass, RadiusXl)
                    .border(1.dp, BorderStrong, RadiusXl)
            ) {
                IconButton({ transform(origin, Offset.Zero, 1.5f) }) {
                    Icon(I.Add, "放大", tint = Ink)
                }
                IconButton({ transform(origin, Offset.Zero, 1f / 1.5f) }) {
                    Icon(I.Remove, "缩小", tint = Ink)
                }
                IconButton({ camera = Camera() }) {
                    Icon(I.ZoomOutMap, "重置视角", tint = Ink)
                }
            }
        }
    }
}

/** Full-screen Travel Route Atlas view with style switcher, zoom/pan, save to gallery, and share. */
@Composable
fun TravelAtlasPanel(s: Store) {
    val context = LocalContext.current
    val night = LocalNight.current
    val atlas = rememberTravelAtlas(s)
    var styleName by rememberSaveable {
        mutableStateOf(if (night) AtlasStyle.OBSIDIAN.name else AtlasStyle.PAPER.name)
    }
    val style = remember(styleName) { AtlasStyle.valueOf(styleName) }
    var chinaWide by rememberSaveable { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    if (atlas == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp, color = Ink)
                Spacer(Modifier.height(12.dp))
                Text("正在绘制铁路旅行路线图…", fontSize = 13.sp, color = Muted)
            }
        }
        return
    }

    Column(
        Modifier.widthIn(max = 640.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Interactive Map Hero
        Box(
            Modifier.fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(Round)
                .border(1.dp, Rule, Round)
        ) {
            TravelAtlasCanvas(
                s = s,
                atlas = atlas,
                style = style,
                chinaWide = chinaWide,
                interactive = true,
                modifier = Modifier.fillMaxSize(),
            )
            // Top-left view mode capsule (足迹聚焦 / 全国全图)
            Row(
                Modifier.align(Alignment.TopStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Capsule(
                    label = if (chinaWide) "足迹聚焦" else "全国全图",
                    icon = if (chinaWide) I.FilterCenterFocus else I.Public,
                ) {
                    chinaWide = !chinaWide
                }
            }
            if (atlas.isEmpty) {
                Box(
                    Modifier.align(Alignment.Center)
                        .padding(24.dp)
                        .clip(RadiusXl)
                        .background(Open.glass, RadiusXl)
                        .border(1.dp, BorderStrong, RadiusXl)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Text(
                        "完成第一趟火车旅程后，这里会自动连接你的所有铁路足迹",
                        fontSize = 13.sp,
                        color = Ink,
                        fontWeight = OpenMedium,
                    )
                }
            }
        }

        // Controls & Summary Section
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Poster Style Switcher
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("海报风格", fontSize = 13.sp, fontWeight = OpenMedium, color = Muted)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AtlasStyle.entries.forEach { st ->
                        SelectPill(st.title, style == st) { styleName = st.name }
                    }
                }
            }

            // 4-Metric OpenUI Summary Card
            Row(
                Modifier.fillMaxWidth()
                    .openCard(RadiusXl)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                AtlasStat("%.1f".format(Locale.US, atlas.totalKm), "累计公里")
                AtlasStat("${atlas.totalTrips}", "完成旅程")
                AtlasStat("${atlas.cityCount}", "点亮城市")
                AtlasStat("${atlas.provinceCount}", "覆盖省市")
            }

            // Traveled Corridors Pills
            if (atlas.legs.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    atlas.legs.asReversed().forEach { leg ->
                        Row(
                            Modifier.clip(CircleShape)
                                .background(Tile, CircleShape)
                                .border(1.dp, Rule, CircleShape)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                "${leg.from.name} → ${leg.to.name}",
                                fontSize = 12.sp,
                                fontWeight = OpenMedium,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (leg.trips > 1) {
                                Text(
                                    "×${leg.trips}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = OpenSemiBold,
                                    color = BrandBlue,
                                )
                            }
                        }
                    }
                }
            }

            // Export / Download & Share Actions
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (!exporting) {
                            exporting = true
                            saveAtlasPoster(context, s, atlas, style, chinaWide) { exporting = false }
                        }
                    },
                    enabled = !exporting && !atlas.isEmpty,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, BorderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Tile, contentColor = Ink),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(I.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (exporting) "生成中…" else "保存图片", fontSize = 14.sp, fontWeight = OpenMedium)
                }
                Primary(
                    label = if (exporting) "生成中…" else "分享路线图",
                    icon = I.Share,
                    modifier = Modifier.weight(1.15f),
                    enabled = !exporting && !atlas.isEmpty,
                ) {
                    exporting = true
                    shareAtlasPoster(context, s, atlas, style, chinaWide) { exporting = false }
                }
            }
        }
    }
}

@Composable
private fun AtlasStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontSize = 16.sp,
            fontWeight = OpenSemiBold,
            color = Ink,
            letterSpacing = (-0.2).sp,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            label,
            fontSize = 11.sp,
            color = Muted,
            fontWeight = OpenMedium,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

package cn.focustrain.journey

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
private fun PaperCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().openCard(Round).padding(18.dp), content = content)
}

@Composable
private fun Headline(title: String, tail: String = "", badge: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = OpenSemiBold,
            letterSpacing = (-0.25).sp,
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        if (tail.isNotEmpty()) {
            if (badge) OpenBadge(tail, OpenBadgeTone.NEUTRAL)
            else
                Text(
                    tail,
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = OpenMedium,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
        }
    }
}

@Composable
private fun Metric(value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = Color(0xFFFAFAFA),
            fontWeight = OpenSemiBold,
            fontSize = 18.sp,
            letterSpacing = (-0.3).sp,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            unit,
            color = Color(0x99FAFAFA),
            fontSize = 11.sp,
            fontWeight = OpenMedium,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun Daily(stats: Progress, edit: () -> Unit) {
    val t = Open
    val met = stats.met(stats.today)
    val ringColor = if (met) Color(0xFF4ADE80) else Color(0xFFFAFAFA)
    Box(
        Modifier.fillMaxWidth()
            .clip(Round)
            .background(t.heroBg, Round)
            .border(1.dp, t.heroBorder, Round)
            .clickable(onClick = edit)
    ) {
        Image(
            painterResource(R.drawable.lake),
            null,
            Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.14f,
        )
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD6111113), Color(0xC2111113), Color(0xEC0D0D10))
                    )
                )
        )
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "今日专注",
                            color = Color(0xB8FAFAFA),
                            fontSize = 13.sp,
                            fontWeight = OpenMedium,
                        )
                        Icon(
                            I.Edit,
                            "调整目标",
                            Modifier.padding(start = 5.dp).size(13.dp),
                            tint = Color(0x99FAFAFA),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            "${stats.done}",
                            color = Color(0xFFFAFAFA),
                            fontWeight = OpenSemiBold,
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            letterSpacing = (-1.4).sp,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            " / ${stats.goal} 分钟",
                            color = Color(0x99FAFAFA),
                            fontSize = 14.sp,
                            fontWeight = OpenMedium,
                            modifier = Modifier.padding(bottom = 7.dp),
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.background(
                                if (met) Color(0x2E4ADE80) else Color(0x1FFAFAFA),
                                CircleShape,
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            if (met) "今日已打卡" else "还差 ${stats.goal - stats.done} 分钟打卡",
                            color = if (met) Color(0xFF86EFAC) else Color(0xCCFAFAFA),
                            fontSize = 12.sp,
                            fontWeight = OpenMedium,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { (stats.done.toFloat() / stats.goal).coerceAtMost(1f) },
                        modifier = Modifier.fillMaxSize(),
                        color = ringColor,
                        trackColor = Color(0x1FFAFAFA),
                        strokeWidth = 5.5.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.streak} 天",
                            fontWeight = OpenSemiBold,
                            color = Color(0xFFFAFAFA),
                            fontSize = 17.sp,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            "连续打卡",
                            fontSize = 10.sp,
                            fontWeight = OpenMedium,
                            color = Color(0x99FAFAFA),
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp), thickness = 1.dp, color = Color(0x1FFAFAFA))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Metric("%.1f".format(stats.km), "累计公里")
                Metric("${stats.duration / 60000}", "专注分钟")
                Metric("${stats.cities.size}", "抵达城市")
            }
        }
    }
}

@Composable
private fun Trend(stats: Progress) {
    var selected by rememberSaveable { mutableIntStateOf(6) }
    val peak = stats.week.maxOf { stats.minutes(it) }.coerceAtLeast(1)
    val d = stats.week[selected]
    val t = Open
    PaperCard {
        Headline("近七天", "共 ${stats.week.sumOf { stats.minutes(it) }} 分钟", badge = true)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            stats.week.forEachIndexed { i, date ->
                val mins = stats.minutes(date)
                val active = i == selected
                val met = stats.met(date)
                Column(
                    Modifier.weight(1f)
                        .clip(RadiusMd)
                        .clickable { selected = i }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "$mins",
                        fontSize = 11.sp,
                        fontWeight = if (active) OpenSemiBold else OpenNormal,
                        color = if (active) Ink else Muted,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                    Box(
                        Modifier.padding(vertical = 6.dp)
                            .width(14.dp)
                            .height(64.dp)
                            .clip(CircleShape)
                            .background(t.surface),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .fillMaxHeight((mins.toFloat() / peak).coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(
                                    when {
                                        met -> t.ink
                                        mins > 0 -> t.brand
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                    Box(
                        Modifier.size(26.dp)
                            .background(if (active) t.ink else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (i == 6) "今" else "一二三四五六日"[date.dayOfWeek.value - 1].toString(),
                            color = if (active) t.onInk else Muted,
                            fontSize = 11.sp,
                            fontWeight = if (active) OpenSemiBold else OpenMedium,
                        )
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 1.dp, color = Rule)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${d.monthValue} 月 ${d.dayOfMonth} 日   ·   ${stats.minutes(d)} / ${stats.goals.on(d)} 分钟",
                fontSize = 13.sp,
                color = Muted,
                fontWeight = OpenMedium,
                modifier = Modifier.weight(1f),
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
            OpenBadge(
                if (stats.met(d)) "已达标" else "未达标",
                if (stats.met(d)) OpenBadgeTone.SUCCESS else OpenBadgeTone.NEUTRAL,
            )
        }
    }
}

@Composable
private fun StampDetailSheet(city: String, rides: List<Journey>, close: () -> Unit) {
    val first = rides.minBy { it.start }
    val station = first.route.b
    val spec = cityStampSpec(city, station.province)
    val stampDate =
        (first.creditDate ?: localDay(first.end)).format(DateTimeFormatter.ofPattern("yy.MM.dd"))
    val night = LocalNight.current
    val stampColor = spec.ink.color(night)

    SlideSheet("${spec.displayName} · 城市纪念章", close) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .clip(Round)
                    .background(Open.surface, Round)
                    .border(1.dp, Rule, Round)
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                CityStampView(
                    city = city,
                    province = station.province,
                    stationCode = station.code,
                    dateLabel = stampDate,
                    size = 186.dp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                spec.landmarkTitle,
                fontSize = 15.sp,
                fontWeight = OpenSemiBold,
                color = Ink,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${spec.epithet} · ${spec.ink.label}",
                    fontSize = 12.sp,
                    fontWeight = OpenMedium,
                    color = stampColor,
                    modifier =
                        Modifier.background(
                                stampColor.copy(alpha = if (night) 0.20f else 0.11f),
                                CircleShape,
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                OpenBadge("抵达 ${rides.size} 次", OpenBadgeTone.NEUTRAL)
                if (station.province.isNotBlank())
                    OpenBadge(station.province.removeSuffix("省").removeSuffix("自治区"), OpenBadgeTone.NEUTRAL)
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().openCard(RadiusXl)) {
                rides.forEachIndexed { idx, ride ->
                    if (idx > 0) HorizontalDivider(thickness = 1.dp, color = Rule)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                ride.route.label,
                                fontWeight = OpenSemiBold,
                                fontSize = 14.sp,
                                color = Ink,
                            )
                            Text(
                                date(ride) + "  ·  " + span(ride.duration),
                                fontSize = 12.sp,
                                color = Muted,
                                modifier = Modifier.padding(top = 2.dp),
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        if (ride.route.number.isNotBlank()) {
                            OpenBadge(ride.route.number, OpenBadgeTone.NEUTRAL)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TravelAtlasCard(s: Store, stats: Progress, openAtlas: () -> Unit) {
    val context = LocalContext.current
    val night = LocalNight.current
    val atlas = rememberTravelAtlas(s)
    val style = if (night) AtlasStyle.OBSIDIAN else AtlasStyle.PAPER
    var busy by remember { mutableStateOf(false) }

    PaperCard {
        Headline(
            "旅行路线图",
            if (stats.arrived.isEmpty()) "" else "${stats.arrived.size} 趟 · %.0f km".format(stats.km),
            badge = stats.arrived.isNotEmpty(),
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth()
                .height(214.dp)
                .clip(RadiusXl)
                .border(1.dp, Rule, RadiusXl)
                .clickable(onClick = openAtlas)
        ) {
            if (atlas != null) {
                TravelAtlasCanvas(
                    s = s,
                    atlas = atlas,
                    style = style,
                    chinaWide = atlas.isEmpty,
                    interactive = false,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(Open.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Ink)
                }
            }
            if (stats.arrived.isEmpty()) {
                Box(
                    Modifier.align(Alignment.Center)
                        .padding(16.dp)
                        .clip(RadiusLg)
                        .background(Open.glass, RadiusLg)
                        .border(1.dp, BorderStrong, RadiusLg)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        "完成第一趟旅程后，将自动绘制你的铁路旅行路线图",
                        fontSize = 12.sp,
                        fontWeight = OpenMedium,
                        color = Ink,
                    )
                }
            } else {
                Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
                    Capsule("全屏与风格", I.OpenInFull, openAtlas)
                }
            }
        }
        if (stats.arrived.isNotEmpty() && atlas != null) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (!busy) {
                            busy = true
                            saveAtlasPoster(context, s, atlas, style, chinaWide = false) {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, BorderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Tile, contentColor = Ink),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Icon(I.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (busy) "生成中…" else "导出下载", fontSize = 13.sp, fontWeight = OpenMedium)
                }
                Button(
                    onClick = {
                        if (!busy) {
                            busy = true
                            shareAtlasPoster(context, s, atlas, style, chinaWide = false) {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = OnInk),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Icon(I.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("分享路线图", fontSize = 13.sp, fontWeight = OpenMedium)
                }
            }
        }
    }
}

@Composable
fun Insights(s: Store, stats: Progress, openAtlas: () -> Unit = {}) {
    var edit by rememberSaveable { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    if (edit) GoalDialog(s) { edit = false }
    detail?.let { key ->
        stats.cities[key]?.let { rides ->
            StampDetailSheet(key, rides) { detail = null }
        }
    }
    Box(Modifier.fillMaxSize().background(Paper), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 630.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Daily(stats) { edit = true } }
            item { TravelAtlasCard(s, stats, openAtlas) }
            item { Trend(stats) }
            item {
                PaperCard {
                    Headline("城市印章", "已收集 ${stats.cities.size} 枚", badge = true)
                    Spacer(Modifier.height(14.dp))
                    if (stats.cities.isEmpty()) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RadiusLg)
                                .background(Open.surface, RadiusLg)
                                .border(1.dp, Rule, RadiusLg)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.size(48.dp)
                                    .border(1.5.dp, BorderStrong, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(I.Explore, null, Modifier.size(22.dp), tint = Faint)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "每座城市都有专属地标纪念章",
                                    fontSize = 14.sp,
                                    fontWeight = OpenSemiBold,
                                    color = Ink,
                                )
                                Text(
                                    "完成第一趟旅程，即可在护照页盖上目的地的专属印章。",
                                    color = Muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    } else {
                        val night = LocalNight.current
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(stats.cities.keys.toList(), key = { it }) { city ->
                                val rides = stats.cities.getValue(city)
                                val first = rides.minBy { it.start }
                                val station = first.route.b
                                val spec = cityStampSpec(city, station.province)
                                val stampDate =
                                    (first.creditDate ?: localDay(first.end)).format(
                                        DateTimeFormatter.ofPattern("yy.MM.dd")
                                    )
                                val stampColor = spec.ink.color(night)
                                Column(
                                    Modifier.width(136.dp)
                                        .clip(RadiusXl)
                                        .background(Open.surface, RadiusXl)
                                        .border(1.dp, Rule, RadiusXl)
                                        .clickable { detail = city }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        CityStampView(
                                            city = city,
                                            province = station.province,
                                            stationCode = station.code,
                                            dateLabel = stampDate,
                                            size = 104.dp,
                                        )
                                        if (rides.size > 1) {
                                            Text(
                                                "×${rides.size}",
                                                fontSize = 10.sp,
                                                fontWeight = OpenSemiBold,
                                                color = stampColor,
                                                modifier =
                                                    Modifier.align(Alignment.TopEnd)
                                                        .background(
                                                            Tile,
                                                            CircleShape,
                                                        )
                                                        .border(
                                                            1.dp,
                                                            stampColor.copy(alpha = 0.35f),
                                                            CircleShape,
                                                        )
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        spec.displayName,
                                        fontSize = 13.sp,
                                        fontWeight = OpenSemiBold,
                                        color = Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        spec.landmarkTitle,
                                        fontSize = 11.sp,
                                        color = Muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                PaperCard {
                    Headline(
                        "里程成就",
                        "${milestones.count { stats.km >= it.distance }} / ${milestones.size}",
                        badge = true,
                    )
                    val next = stats.next
                    Spacer(Modifier.height(12.dp))
                    if (next != null) {
                        Text(
                            "距「${next.name}」还差 %.1f km".format(next.distance - stats.km),
                            fontSize = 13.sp,
                            color = Muted,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                        LinearProgressIndicator(
                            progress = { (stats.km / next.distance).toFloat() },
                            modifier =
                                Modifier.padding(vertical = 10.dp)
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                            color = Ink,
                            trackColor = SurfaceStrong,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    } else {
                        OpenBadge("已点亮全部里程成就", OpenBadgeTone.SUCCESS, icon = I.EmojiEvents)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        milestones.forEach { m ->
                            val earned = stats.km >= m.distance
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 6.dp),
                            ) {
                                Box(
                                    Modifier.size(46.dp)
                                        .background(
                                            if (earned) Ink else Open.surface,
                                            CircleShape,
                                        )
                                        .border(
                                            1.dp,
                                            if (earned) Ink else Rule,
                                            CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (earned) I.EmojiEvents else I.Lock,
                                        null,
                                        tint = if (earned) OnInk else Faint,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    m.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (earned) OpenSemiBold else OpenNormal,
                                    color = if (earned) Ink else Muted,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                Text(
                                    "${m.distance} km",
                                    color = Faint,
                                    fontSize = 11.sp,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                }
            }
            if (stats.arrived.isNotEmpty())
                item {
                    PaperCard {
                        Headline("专注分布", "${stats.arrived.size} 趟旅程", badge = true)
                        for ((kind, duration) in stats.purposes) {
                            Row(
                                Modifier.padding(top = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(28.dp).background(Open.surface, RadiusSm),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        purposeIcon(kind),
                                        null,
                                        tint = Ink,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    "  " + kind.title,
                                    fontSize = 13.sp,
                                    fontWeight = OpenMedium,
                                    color = Ink,
                                )
                                LinearProgressIndicator(
                                    progress = { duration.toFloat() / stats.duration },
                                    modifier =
                                        Modifier.weight(1f)
                                            .padding(horizontal = 12.dp)
                                            .height(5.dp)
                                            .clip(CircleShape),
                                    color = Ink,
                                    trackColor = SurfaceStrong,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                )
                                Text(
                                    span(duration),
                                    fontSize = 12.sp,
                                    color = Muted,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 14.dp), thickness = 1.dp, color = Rule)
                        (if (stats.longest == stats.shortest) listOf("单程" to stats.longest)
                            else listOf("最长" to stats.longest, "最短" to stats.shortest))
                            .forEach { (title, trip) ->
                                trip?.let {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OpenBadge(title, OpenBadgeTone.NEUTRAL)
                                        Text(
                                            "  " + it.route.label,
                                            fontSize = 13.sp,
                                            fontWeight = OpenMedium,
                                            color = Ink,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            span(it.duration),
                                            fontSize = 12.sp,
                                            color = Muted,
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                }
                            }
                    }
                }
        }
    }
}

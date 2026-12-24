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
import kotlin.math.*
import kotlinx.coroutines.*

@Composable
internal fun Header(title: String, sub: String, go: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 28.sp, letterSpacing = 1.sp)
            Text(
                sub,
                color = Pine,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
        }
        RoundButton("偏好设置", I.Tune) { go("settings") }
    }
}

@Composable
private fun PaperCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(Round).background(Tile).padding(18.dp), content = content)
}

@Composable
private fun Headline(title: String, tail: String = "") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (tail.isNotEmpty()) Text(tail, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Metric(value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(unit, color = Color(0xffc1e4d8), fontSize = 12.sp)
    }
}

@Composable
private fun Daily(stats: Progress, edit: () -> Unit) {
    val green = Color(0xFF0D594D)
    Box(Modifier.fillMaxWidth().clip(Round).background(green).clickable(onClick = edit)) {
        Image(
            painterResource(R.drawable.lake),
            null,
            Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alpha = .35f,
        )
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xee0b5147), Color(0xaa074337), Color(0xe40b423c))
                    )
                )
        )
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("今日专注", color = Color(0xffd3eee5), fontSize = 14.sp)
                        Icon(
                            I.Edit,
                            "调整目标",
                            Modifier.padding(start = 6.dp).size(14.dp),
                            tint = Color(0xffd3eee5),
                        )
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${stats.done}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 42.sp,
                        )
                        Text(
                            "  /  ${stats.goal} 分钟",
                            color = Color(0xffe1f6e8),
                            fontSize = 15.sp,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        if (stats.met(stats.today)) "今日已打卡" else "还差 ${stats.goal-stats.done} 分钟打卡",
                        color = Color(0xffffdf9b),
                        fontSize = 13.sp,
                    )
                }
                Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { (stats.done.toFloat() / stats.goal).coerceAtMost(1f) },
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xffffdf9b),
                        trackColor = Color.White.copy(.19f),
                        strokeWidth = 7.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.streak} 天",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 18.sp,
                        )
                        Text("连续打卡", fontSize = 11.sp, color = Color(0xffd3eee5))
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 17.dp), color = Color.White.copy(.18f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Metric("%.1f".format(stats.km), "累计公里")
                Metric("${stats.duration/60000}", "专注分钟")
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
    PaperCard {
        Headline("近七天", "共 ${stats.week.sumOf{stats.minutes(it)}} 分钟")
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            stats.week.forEachIndexed { i, date ->
                val mins = stats.minutes(date)
                val active = i == selected
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selected = i }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("$mins", fontSize = 12.sp, color = if (active) Pine else Muted)
                    Box(
                        Modifier.padding(vertical = 6.dp)
                            .width(16.dp)
                            .height(65.dp)
                            .clip(CircleShape)
                            .background(Paper),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .fillMaxHeight(mins.toFloat() / peak)
                                .clip(CircleShape)
                                .background(if (stats.met(date)) Pine else Color(0xFF75B6A3))
                        )
                    }
                    Text(
                        if (i == 6) "今" else "一二三四五六日"[date.dayOfWeek.value - 1].toString(),
                        color = if (active) MaterialTheme.colorScheme.onPrimary else Muted,
                        modifier =
                            Modifier.background(
                                    if (active) Pine else Color.Transparent,
                                    CircleShape,
                                )
                                .padding(5.dp),
                        fontSize = 12.sp,
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 9.dp), color = Rule)
        Text(
            "${d.monthValue} 月 ${d.dayOfMonth} 日    ${stats.minutes(d)} / ${stats.goals.on(d)} 分钟    " +
                if (stats.met(d)) "已达标" else "未达标",
            fontSize = 13.sp,
            color = Muted,
        )
    }
}

@Composable
fun Insights(s: Store, stats: Progress, go: (String) -> Unit) {
    var edit by rememberSaveable { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    if (edit) GoalDialog(s) { edit = false }
    detail?.let { key ->
        stats.cities[key]?.let { rides ->
            AlertDialog(
                { detail = null },
                title = { Text(key + " · 抵达 ${rides.size} 次") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        rides.forEach {
                            Text(it.route.label, fontWeight = FontWeight.Bold)
                            Text(
                                date(it) + "  ·  " + span(it.duration),
                                fontSize = 13.sp,
                                color = Muted,
                                modifier = Modifier.padding(bottom = 15.dp),
                            )
                        }
                    }
                },
                confirmButton = { TextButton({ detail = null }) { Text("关闭") } },
            )
        }
    }
    Box(
        Modifier.fillMaxSize().background(Paper).statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            Modifier.widthIn(max = 630.dp).fillMaxSize(),
            contentPadding = PaddingValues(18.dp, 10.dp, 18.dp, 30.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            item { Header("旅行足迹", "TRAVEL LOG", go) }
            item { Daily(stats) { edit = true } }
            item { Trend(stats) }
            item {
                PaperCard {
                    Headline("城市印章", "已收集 ${stats.cities.size} 枚")
                    Spacer(Modifier.height(16.dp))
                    if (stats.cities.isEmpty())
                        Text("完成第一趟旅程，就能在这里盖上目的地的印章。", color = Muted, fontSize = 14.sp)
                    else
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                            items(stats.cities.keys.toList()) { city ->
                                val first = stats.cities.getValue(city).minBy { it.start }
                                val color = if (city.hashCode() % 2 == 0) Rust else Pine
                                Box(
                                    Modifier.size(94.dp)
                                        .clip(CircleShape)
                                        .clickable { detail = city }
                                        .padding(4.dp)
                                        .rotate(if (city.hashCode() % 2 == 0) 5f else -6f)
                                        .border(2.dp, color, CircleShape)
                                        .padding(4.dp)
                                        .border(1.dp, color, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            first.route.b.code,
                                            color = color,
                                            fontSize = 11.sp,
                                            letterSpacing = 2.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            city.removeSuffix("市"),
                                            color = color,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (city.length > 4) 12.sp else 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 68.dp),
                                        )
                                        Text(
                                            (first.creditDate ?: localDay(first.end)).format(
                                                DateTimeFormatter.ofPattern("yy.MM.dd")
                                            ),
                                            fontSize = 10.sp,
                                            color = color,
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
                        "${milestones.count{stats.km>=it.distance}} / ${milestones.size}",
                    )
                    val next = stats.next
                    Spacer(Modifier.height(14.dp))
                    if (next != null) {
                        Text(
                            "距「${next.name}」还差 %.1f km".format(next.distance - stats.km),
                            fontSize = 14.sp,
                            color = Muted,
                        )
                        LinearProgressIndicator(
                            progress = { (stats.km / next.distance).toFloat() },
                            modifier =
                                Modifier.padding(vertical = 12.dp)
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                            trackColor = Mint,
                        )
                    } else Text("已点亮全部里程成就", color = Pine)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(15.dp),
                    ) {
                        milestones.forEach { m ->
                            val earned = stats.km >= m.distance
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 6.dp),
                            ) {
                                Box(
                                    Modifier.size(48.dp)
                                        .background(if (earned) Mint else Paper, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (earned) I.EmojiEvents else I.Lock,
                                        null,
                                        tint = if (earned) Pine else Muted,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                                Text(
                                    m.name,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                Text("${m.distance} km", color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            if (stats.arrived.isNotEmpty())
                item {
                    PaperCard {
                        Headline("专注分布", "${stats.arrived.size} 趟旅程")
                        for ((kind, duration) in stats.purposes) {
                            Row(
                                Modifier.padding(top = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    purposeIcon(kind),
                                    null,
                                    tint = Pine,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text("  " + kind.title, fontSize = 14.sp)
                                LinearProgressIndicator(
                                    progress = { duration.toFloat() / stats.duration },
                                    modifier =
                                        Modifier.weight(1f)
                                            .padding(horizontal = 12.dp)
                                            .height(6.dp)
                                            .clip(CircleShape),
                                    trackColor = Mint,
                                )
                                Text(span(duration), fontSize = 13.sp, color = Muted)
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Rule)
                        (if (stats.longest == stats.shortest) listOf("单程" to stats.longest)
                            else listOf("最长" to stats.longest, "最短" to stats.shortest))
                            .forEach { (title, trip) ->
                                trip?.let {
                                    Text(
                                        "$title   " +
                                            it.route.label +
                                            "   ·   " +
                                            span(it.duration),
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    )
                                }
                            }
                    }
                }
        }
    }
}

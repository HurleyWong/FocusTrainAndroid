package cn.focustrain.journey

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun date(t: Journey): String =
    Instant.ofEpochMilli(t.end)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy.MM.dd   HH:mm"))

@Composable
fun Panels(page: String, s: Store, progress: Double, go: (String) -> Unit) {
    val context = LocalContext.current
    val r = s.route
    val close = { go("") }
    BackHandler(onBack = close)
    if (page == "stop") {
        AlertDialog(
            close,
            title = { Text("提前结束旅程？") },
            text = { Text("本次专注将停止，不会加入旅行票夹。") },
            confirmButton = {
                TextButton({
                    s.reset()
                    close()
                }) {
                    Text("确认结束", color = Rust)
                }
            },
            dismissButton = { TextButton(close) { Text("返回旅程") } },
        )
        return
    }
    val title =
        when (page) {
            "a" -> "选择出发站"
            "b" -> "选择到达站"
            "history" -> "旅行票夹"
            "time" -> "专注时长"
            "map" -> "沿途探索"
            "vehicle" -> "选择列车"
            else -> "环境音"
        }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(close) { Icon(I.ArrowBackIosNew, "返回", Modifier.size(21.dp)) }
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            when (page) {
                "a",
                "b" -> {
                    var query by rememberSaveable { mutableStateOf("") }
                    val connections by
                        produceState<Set<String>>(emptySet(), page, r.a, r.b) {
                            value =
                                withContext(Dispatchers.Default) {
                                    if (page == "a") s.timetable.connections(r.b.name, false)
                                    else s.timetable.connections(r.a.name, true)
                                }
                        }
                    val matches =
                        remember(query, connections) {
                            s.stations
                                .filter { it.matches(query) }
                                .sortedByDescending {
                                    when {
                                        query.isNotBlank() &&
                                            (it.name == query || it.code.equals(query, true)) -> 2
                                        it.name in connections -> 1
                                        else -> 0
                                    }
                                }
                        }
                    OutlinedTextField(
                        query,
                        { query = it },
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        singleLine = true,
                        shape = Round,
                        placeholder = { Text("城市、省份、站名、拼音或车站代码") },
                        leadingIcon = { Icon(I.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty())
                                IconButton({ query = "" }) { Icon(I.Close, "清空") }
                        },
                    )
                    val list = rememberLazyListState()
                    LaunchedEffect(query) { list.scrollToItem(0) }
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        state = list,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        if (matches.isEmpty()) item { Text("没有匹配的车站，请试试其他关键词。") }
                        matches
                            .groupBy { it.city }
                            .forEach { (city, stations) ->
                                item {
                                    Text(
                                        city + "   ·   " + stations.first().province,
                                        color = Muted,
                                        modifier = Modifier.padding(vertical = 13.dp),
                                        fontSize = 13.sp,
                                    )
                                }
                                items(stations, key = { it.name }) { st ->
                                    val other = if (page == "a") r.b else r.a
                                    val same =
                                        other.name == st.name ||
                                            other.point.distance(st.point) == 0.0
                                    Line(
                                        st.name,
                                        if (same) "与另一站重合"
                                        else
                                            st.code +
                                                "   " +
                                                st.spelling.substringBefore(" ") +
                                                (if (st.name in connections) "  ·  直达" else ""),
                                        I.Place,
                                        false,
                                    ) {
                                        if (same)
                                            Toast.makeText(context, "请选不同位置的车站", Toast.LENGTH_SHORT)
                                                .show()
                                        else {
                                            s.configure(
                                                if (page == "a") r.copy(a = st) else r.copy(b = st)
                                            )
                                            close()
                                        }
                                    }
                                }
                            }
                    }
                }
                "vehicle" -> {
                    var query by rememberSaveable { mutableStateOf("") }
                    val trains =
                        remember(query, s.services) {
                            s.services.filter {
                                it.number.contains(query.trim(), true) ||
                                    Vehicle.forNumber(it.number).title.contains(query.trim())
                            }
                        }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                        Text(r.label, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (s.planning) "查询中…"
                                else "${s.timetableDate} 离线时刻表 · ${s.services.size} 趟",
                                Modifier.weight(1f),
                                fontSize = 12.sp,
                                color = Muted,
                            )
                            TextButton({ context.checkTrain(r) }) { Text("查 12306 ↗") }
                        }
                        OutlinedTextField(
                            query,
                            { query = it },
                            Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = Round,
                            placeholder = { Text("输入车次或类型，如 G7541、城际") },
                            leadingIcon = { Icon(I.Search, null) },
                            trailingIcon = {
                                if (query.isNotEmpty())
                                    IconButton({ query = "" }) { Icon(I.Close, "清空") }
                            },
                        )
                        Text(
                            "实际开行以 12306 为准。固定专注时长不受班次影响。",
                            fontSize = 12.sp,
                            color = Muted,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                    val list = rememberLazyListState()
                    LaunchedEffect(query) { list.scrollToItem(0) }
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        state = list,
                        contentPadding = PaddingValues(18.dp, 4.dp),
                    ) {
                        if (trains.isEmpty() && !s.planning)
                            item {
                                Text(
                                    if (s.services.isEmpty()) "时刻表暂无直达车次，请更换车站。"
                                    else "没有匹配的车次，请更换关键词。"
                                )
                            }
                        items(trains, key = { it.number }) { train ->
                            Line(
                                train.number + "   " + train.times,
                                Vehicle.forNumber(train.number).title +
                                    "  ·  " +
                                    span(train.duration) +
                                    "  ·  经停 " +
                                    train.stops.size +
                                    " 站",
                                I.Train,
                                r.number == train.number,
                            ) {
                                s.configure(Route(r.a, r.b, train.number))
                                close()
                            }
                        }
                    }
                }
                "map" -> {
                    var station by rememberSaveable { mutableStateOf<String?>(null) }
                    val explore: (String) -> Unit = { name ->
                        if (!context.openStation(name)) station = name
                    }
                    station?.let { StationLinks(it) { station = null } }
                    val nearby = routePlaces(s, r)
                    Box(Modifier.fillMaxWidth().weight(1.25f)) {
                        RouteMap(s, progress, true, explore)
                    }
                    Text(
                        "铁路轨迹  ·  © OpenStreetMap contributors  ·  Natural Earth",
                        color = Muted,
                        fontSize = 10.sp,
                        modifier =
                            Modifier.clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://www.openstreetmap.org/copyright"),
                                            )
                                        )
                                    }
                                }
                                .padding(vertical = 5.dp),
                    )
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    ) {
                        item {
                            Text(
                                "${r.label}   ·   ${r.length}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (s.planning) "正在规划路线…" else r.description,
                                fontSize = 13.sp,
                                color = Muted,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                        if (r.train?.stops?.isNotEmpty() == true) {
                            item {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("经停", color = Muted, fontSize = 13.sp)
                                    r.train.stops.forEach { name ->
                                        SuggestionChip(
                                            onClick = { explore(name) },
                                            label = { Text(name) },
                                        )
                                    }
                                }
                            }
                        }
                        if (r.track != null)
                            items(listOf(r.a.point to 0.0) + nearby + (r.b.point to 1.0)) { (p, f)
                                ->
                                val status =
                                    when {
                                        f == 0.0 -> "出发"
                                        progress >= f -> "已途经"
                                        f == 1.0 -> "终点"
                                        p.name in r.train?.stops.orEmpty() -> "经停"
                                        else -> "沿线附近"
                                    }
                                Line(
                                    p.name,
                                    "$status  ·  %.1f km".format(f * r.km),
                                    if (f <= progress) I.CheckCircle else I.Place,
                                    false,
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                ) {
                                    explore(p.name)
                                }
                            }
                    }
                }
                "history" -> {
                    val history = s.history
                    LazyColumn(
                        Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().clip(Round).background(Pine).padding(20.dp)
                            ) {
                                Text("累计完成  ${history.size}  次旅程", color = Color.White)
                                Text(
                                    span(history.sumOf { it.duration }) +
                                        "   ·   %.1f km".format(history.sumOf { it.route.km }),
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                        if (history.isEmpty()) item { Text("完成第一趟旅程后，纪念票会保存在这里。", color = Muted) }
                        items(history) { t ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(Round)
                                    .background(Color.White)
                                    .padding(18.dp)
                            ) {
                                Text(
                                    date(t) +
                                        t.route.number
                                            .takeIf { it.isNotBlank() }
                                            ?.let { "  ·  " + it }
                                            .orEmpty(),
                                    color = Muted,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    t.route.label,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                                Text(
                                    span(t.duration) +
                                        "  ·  " +
                                        t.route.length +
                                        "  ·  " +
                                        t.route.vehicle.title,
                                    color = Muted,
                                )
                                Row {
                                    TextButton({ saveTicket(context, t) }) { Text("保存纪念票") }
                                    if (s.active == null)
                                        TextButton({
                                            s.configure(
                                                t.route,
                                                if (t.duration == t.route.trainDuration) 0
                                                else (t.duration / 60000).toInt().coerceIn(1, 720),
                                            )
                                            close()
                                        }) {
                                            Text("再走一次")
                                        }
                                }
                            }
                        }
                    }
                }
                else ->
                    Column(
                        Modifier.widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (page == "sound") {
                            Text("出发时自动播放，暂停或到站时停止。", color = Muted)
                            Sound.entries.forEach { a ->
                                Line(a.title, "", soundIcon(a), s.sound == a) {
                                    s.choose(a)
                                    close()
                                }
                            }
                        } else {
                            var text by rememberSaveable {
                                mutableStateOf(if (s.minutes == 0) "" else s.minutes.toString())
                            }
                            val value = text.toIntOrNull() ?: 0
                            OutlinedTextField(
                                text,
                                { if (it.length <= 3 && it.all(Char::isDigit)) text = it },
                                Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions =
                                    KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text("自定义时长（1–720 分钟）") },
                                shape = Round,
                            )
                            Primary("使用此时长", I.Schedule, enabled = value in 1..720) {
                                s.configure(m = value)
                                close()
                            }
                            HorizontalDivider(Modifier.padding(vertical = 16.dp))
                            Line(
                                "按车次用时",
                                if (r.train == null) "暂无直达车次"
                                else
                                    r.number +
                                        "  ·  " +
                                        r.train.times +
                                        "  ·  " +
                                        span(r.trainDuration),
                                I.Speed,
                                s.minutes == 0,
                            ) {
                                s.configure(m = 0)
                                close()
                            }
                            Text("从现在开始倒计时，时长取所选区间的计划运行时间。", fontSize = 14.sp, color = Muted)
                        }
                    }
            }
        }
    }
}

@Composable
fun Line(
    label: String,
    desc: String,
    icon: ImageVector,
    chosen: Boolean,
    arrow: ImageVector = I.ChevronRight,
    tap: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (chosen) Mint else Color.White)
            .clickable(onClick = tap)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Pine)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (desc.isNotEmpty()) Text(desc, fontSize = 13.sp, color = Muted)
        }
        Icon(if (chosen) I.Check else arrow, null, Modifier.size(20.dp), tint = Pine)
    }
}

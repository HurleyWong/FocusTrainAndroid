package cn.focustrain.journey

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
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
import androidx.compose.ui.unit.*
import androidx.core.net.toUri
import java.time.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun date(t: Journey): String =
    Instant.ofEpochMilli(t.stoppedAt ?: t.end)
        .atZone(ZoneId.systemDefault())
        .format(FMT_TICKET_DATE)

@Composable
fun Panels(page: String, s: Store, progress: Double, stats: Progress, go: (String) -> Unit) {
    val context = LocalContext.current
    val r = s.route
    val close = { go("") }
    BackHandler(onBack = close)
    if (page == "stop") {
        AlertDialog(
            onDismissRequest = close,
            containerColor = Tile,
            shape = Round,
            title = {
                Text(
                    "提前结束旅程？",
                    fontSize = 18.sp,
                    fontWeight = OpenSemiBold,
                    letterSpacing = (-0.3).sp,
                )
            },
            text = {
                Text(
                    "本次旅程将标记为退票，保留在票夹中，不计入打卡和累计里程。",
                    color = Muted,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton({
                    s.cancelTrip()
                    close()
                }) {
                    Text("确认结束", color = AlertRed, fontWeight = OpenSemiBold)
                }
            },
            dismissButton = { TextButton(close) { Text("返回旅程", color = Ink, fontWeight = OpenMedium) } },
        )
        return
    }
    val title =
        when (page) {
            "a" -> "选择出发站"
            "b" -> "选择到达站"
            "history" -> "旅行票夹"
            "updates" -> "版本更新"
            "discover" -> "按时长找站"
            "purpose" -> "专注类型"
            "time" -> "专注时长"
            "map" -> "沿途探索"
            "atlas" -> "火车旅行路线图"
            "vehicle" -> "选择列车"
            else -> "环境音"
        }
    if (page == "sound") {
        SoundSheet(s, close)
        return
    }
    if (page == "purpose") {
        SlideSheet(title, close) {
            Text(
                "完成旅程后，可在足迹中查看各类专注用时。",
                color = Muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            )
            Purpose.entries.forEach { p ->
                val tint =
                    when (p) {
                        Purpose.FREE -> Open.warning
                        Purpose.STUDY -> Open.brand
                        Purpose.READ -> Open.teal
                        Purpose.WORK -> Open.purple
                        Purpose.CREATE -> Open.pink
                        Purpose.REST -> Open.success
                    }
                ActionCell(p.title, purposeIcon(p), tint, chosen = s.purpose == p) {
                    s.choosePurpose(p)
                    close()
                }
            }
        }
        return
    }
    Surface(Modifier.fillMaxSize(), color = Paper) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Toolbar(title, back = close)
            when (page) {
                "updates" -> UpdatePanel(s.updates)
                "atlas" -> TravelAtlasPanel(s)
                "discover" -> Discover(s, close)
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
                    val groupedMatches = remember(matches) { matches.groupBy { it.city } }
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        SearchBox(query, "城市、省份、站名、拼音或车站代码") { query = it }
                    }
                    val list = rememberLazyListState()
                    LaunchedEffect(query) { list.scrollToItem(0) }
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        state = list,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        if (matches.isEmpty())
                            item {
                                Text(
                                    "没有匹配的车站，请试试其他关键词。",
                                    color = Muted,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            }
                        groupedMatches.forEach { (city, stations) ->
                                item {
                                    Text(
                                        city + "  ·  " + stations.first().province,
                                        color = Muted,
                                        fontWeight = OpenMedium,
                                        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
                                        fontSize = 12.sp,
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
                                                "  ·  " +
                                                st.spelling.substringBefore(" ") +
                                                (if (st.name in connections) "  ·  直达" else ""),
                                        I.Place,
                                        st.name == (if (page == "a") r.a.name else r.b.name),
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
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            r.label,
                            modifier = Modifier.padding(top = 14.dp),
                            fontWeight = OpenSemiBold,
                            letterSpacing = (-0.3).sp,
                            fontSize = 18.sp,
                            color = Ink,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (s.planning) "查询中…"
                                else "${s.timetableDate} 离线时刻表 · ${s.services.size} 趟",
                                Modifier.weight(1f),
                                fontSize = 12.sp,
                                color = Muted,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                            TextButton({ context.checkTrain(r) }) {
                                Text("查 12306 ↗", color = Ink, fontSize = 13.sp, fontWeight = OpenMedium)
                            }
                        }
                        SearchBox(query, "输入车次或类型，如 G7541、城际") { query = it }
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
                        contentPadding = PaddingValues(16.dp, 4.dp),
                    ) {
                        if (trains.isEmpty() && !s.planning)
                            item {
                                Text(
                                    if (s.services.isEmpty()) "时刻表暂无直达车次，请更换车站。"
                                    else "没有匹配的车次，请更换关键词。",
                                    color = Muted,
                                    fontSize = 14.sp,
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
                    var selectedCity by rememberSaveable { mutableStateOf<String?>(null) }
                    val explore: (City) -> Unit = { city ->
                        if (!context.openCity(city)) selectedCity = city.name
                    }
                    selectedCity?.let { CityLinks(City(it)) { selectedCity = null } }
                    val nearby = routePlaces(s, r)
                    Box(Modifier.fillMaxWidth().weight(1.03f)) {
                        RouteMap(s, progress, true, explore)
                    }
                    Text(
                        "铁路轨迹  ·  © OpenStreetMap contributors  ·  Natural Earth",
                        color = Faint,
                        fontSize = 10.sp,
                        modifier =
                            Modifier.clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                "https://www.openstreetmap.org/copyright".toUri(),
                                            )
                                        )
                                    }
                                }
                                .padding(vertical = 5.dp),
                    )
                    val calls =
                        remember(r) {
                            if (r.track == null) emptyMap()
                            else
                                s.cities.groups(
                                    listOf(r.a.name) + r.train?.stops.orEmpty() + r.b.name
                                )
                        }
                    val passing =
                        remember(r, nearby, calls) {
                            if (r.track == null) emptyMap()
                            else
                                s.cities.groups(nearby.map { it.first.name }).filterKeys {
                                    it !in calls
                                }
                        }
                    val callEntries = remember(calls) { calls.entries.toList() }
                    val passingEntries = remember(passing) { passing.entries.toList() }
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        item {
                            Text(
                                "${r.label}   ·   ${r.length}",
                                fontSize = 16.sp,
                                fontWeight = OpenSemiBold,
                                letterSpacing = (-0.25).sp,
                                color = Ink,
                            )
                            Text(
                                if (s.planning) "正在规划路线…" else r.description,
                                fontSize = 13.sp,
                                color = Muted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                        if (r.track != null) {
                            item { SectionTitle("沿途城市 · 小红书") }
                            itemsIndexed(
                                callEntries,
                                key = { _, entry -> entry.key.name },
                            ) { index, (city, names) ->
                                val role =
                                    when {
                                        r.a.name in names && r.b.name in names -> "起终点"
                                        r.a.name in names -> "出发"
                                        r.b.name in names -> "到达"
                                        else -> "经停"
                                    }
                                CityCell(city, role, names, index == 0, index == callEntries.size - 1) {
                                    explore(city)
                                }
                            }
                            if (passingEntries.isNotEmpty()) {
                                item { SectionTitle("线路附近") }
                                itemsIndexed(
                                    passingEntries,
                                    key = { _, entry -> entry.key.name },
                                ) { index, (city, names) ->
                                    CityCell(
                                        city,
                                        "附近",
                                        names,
                                        index == 0,
                                        index == passingEntries.size - 1,
                                    ) {
                                        explore(city)
                                    }
                                }
                            }
                        }
                    }
                }
                "history" -> Wallet(s, stats, close)
                "time" ->
                    Column(
                        Modifier.widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        var text by rememberSaveable {
                            mutableStateOf(if (s.minutes == 0) "" else s.minutes.toString())
                        }
                        val value = text.toIntOrNull() ?: 0
                        OutlinedTextField(
                            text,
                            { if (it.length <= 3 && it.all(Char::isDigit)) text = it },
                            Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = { Text("自定义时长（1–720 分钟）") },
                            shape = RadiusLg,
                        )
                        Primary("使用此时长", I.Schedule, enabled = value in 1..720) {
                            s.configure(m = value)
                            close()
                        }
                        HorizontalDivider(Modifier.padding(vertical = 12.dp), thickness = 1.dp, color = Rule)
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
                        Text(
                            "从现在开始倒计时，时长取所选区间的计划运行时间。",
                            fontSize = 13.sp,
                            color = Muted,
                        )
                    }
            }
        }
    }
}

@Composable
private fun soundTint(a: Sound): Color =
    when (a) {
        Sound.RAIL -> Open.brand
        Sound.NIGHT_TRAIN -> Open.purple
        Sound.RAIN -> Open.brand
        Sound.SURF -> Open.teal
        Sound.FIRE -> Open.danger
        Sound.FOREST -> Open.success
        Sound.STREAM -> Open.teal
        Sound.NIGHT -> Open.purple
        Sound.BROWN -> Open.warning
        Sound.MUTE -> Muted
    }

@Composable
private fun SoundSheet(s: Store, close: () -> Unit) {
    val activeJourney = s.active != null && !s.active!!.paused
    var previewing by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<AmbientPlayer?>(null) }

    fun stopPreview() {
        previewPlayer?.close()
        previewPlayer = null
        previewing = false
    }

    fun startOrSwitchPreview(target: Sound) {
        if (activeJourney || target == Sound.MUTE) {
            stopPreview()
            return
        }
        val current = previewPlayer
        if (current == null) {
            previewPlayer = AmbientPlayer(target, s.soundVolume)
        } else {
            current.selected = target
            current.volume = s.soundVolume
        }
        previewing = true
    }

    DisposableEffect(Unit) { onDispose { stopPreview() } }

    SlideSheet("旅途环境音", {
        stopPreview()
        close()
    }) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "48 kHz 立体声实时合成 · 切换平滑过渡，点选可即时试听。",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 2.dp),
            )

            // Studio preview & volume control card
            Column(
                Modifier.fillMaxWidth()
                    .openCard(RadiusXl, soft = true)
                    .border(1.dp, Rule, RadiusXl)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(soundIcon(s.sound), null, Modifier.size(18.dp), tint = soundTint(s.sound))
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.sound.title,
                            fontSize = 14.sp,
                            fontWeight = OpenSemiBold,
                            color = Ink,
                        )
                        Text(s.sound.subtitle, fontSize = 11.sp, color = Muted)
                    }
                    when {
                        activeJourney && s.sound != Sound.MUTE ->
                            OpenBadge("播放中", OpenBadgeTone.SUCCESS, icon = I.GraphicEq)
                        s.sound != Sound.MUTE ->
                            Row(
                                Modifier.clip(CircleShape)
                                    .background(if (previewing) Ink else Tile, CircleShape)
                                    .border(1.dp, if (previewing) Ink else BorderStrong, CircleShape)
                                    .clickable {
                                        if (previewing) stopPreview() else startOrSwitchPreview(s.sound)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    if (previewing) I.Stop else I.PlayArrow,
                                    null,
                                    Modifier.size(14.dp),
                                    tint = if (previewing) OnInk else Ink,
                                )
                                Text(
                                    if (previewing) "停止试听" else "试听",
                                    fontSize = 12.sp,
                                    fontWeight = OpenMedium,
                                    color = if (previewing) OnInk else Ink,
                                )
                            }
                    }
                }
                if (s.sound != Sound.MUTE) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, Modifier.size(17.dp), tint = Muted)
                        Slider(
                            value = s.soundVolume,
                            onValueChange = { v ->
                                s.adjustVolume(v)
                                previewPlayer?.volume = s.soundVolume
                            },
                            valueRange = 0.1f..1f,
                            modifier = Modifier.weight(1f).height(28.dp),
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = Ink,
                                    activeTrackColor = Ink,
                                    inactiveTrackColor = SurfaceStrong,
                                ),
                        )
                        Text(
                            "${(s.soundVolume * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = OpenMedium,
                            color = Muted,
                            modifier = Modifier.width(36.dp),
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }

            // Grouped OpenUI sound cards
            val groups =
                remember {
                    listOf(
                        "旅途场景" to Sound.entries.filter { it.category == "旅途场景" },
                        "自然白噪" to Sound.entries.filter { it.category == "自然白噪" },
                        "专注与静音" to Sound.entries.filter { it.category == "纯白噪音" || it.category == "静音" },
                    )
                }
            groups.forEach { (heading, items) ->
                Text(
                    heading,
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = OpenMedium,
                    letterSpacing = 0.35.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )
                Group {
                    items.forEachIndexed { idx, a ->
                        if (idx > 0) Separator()
                        val selected = s.sound == a
                        ActionCell(
                            title = a.title,
                            icon = soundIcon(a),
                            tint = soundTint(a),
                            value = if (selected && previewing) "试听中" else "",
                            chosen = selected,
                            badgeTone = if (selected && previewing) OpenBadgeTone.INFO else null,
                            subtitle = a.subtitle,
                        ) {
                            s.choose(a)
                            if (a == Sound.MUTE) {
                                stopPreview()
                                close()
                            } else if (!activeJourney) {
                                startOrSwitchPreview(a)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Primary("完成", I.Check) {
                stopPreview()
                close()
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
            .padding(bottom = 6.dp)
            .clip(RadiusXl)
            .background(Tile, RadiusXl)
            .border(1.dp, if (chosen) Ink else Rule, RadiusXl)
            .clickable(onClick = tap)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp)
                .background(if (chosen) Ink else Open.surface, RadiusMd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(19.dp),
                tint = if (chosen) OnInk else Ink,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                label,
                fontSize = 15.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-0.2).sp,
                color = Ink,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
            if (desc.isNotEmpty())
                Text(
                    desc,
                    fontSize = 12.sp,
                    color = Muted,
                    modifier = Modifier.padding(top = 2.dp),
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
        }
        if (chosen) Icon(I.CheckCircle, "已选择", Modifier.size(20.dp), tint = Ink)
        else Icon(arrow, null, Modifier.size(18.dp), tint = Faint)
    }
}

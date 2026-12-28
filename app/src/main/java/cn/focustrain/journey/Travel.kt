package cn.focustrain.journey

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.*

fun purposeIcon(p: Purpose) =
    when (p) {
        Purpose.FREE -> I.LocalCafe
        Purpose.STUDY -> I.School
        Purpose.READ -> Icons.AutoMirrored.Rounded.MenuBook
        Purpose.WORK -> I.WorkOutline
        Purpose.CREATE -> I.Palette
        Purpose.REST -> I.Spa
    }

@Composable
fun Lake() {
    Image(
        painterResource(R.drawable.lake),
        "湖畔列车",
        Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        alignment = BiasAlignment(.3f, 0f),
    )
    if (LocalNight.current)
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC0A0A0B), Color(0x6E0A0A0B), Color(0xB50A0A0B))
                    )
                )
        )
}

@Composable
fun Quiet(t: Journey, left: Long, progress: Double, exit: () -> Unit, pause: () -> Unit) {
    val fg = Color(0xFFFAFAFA)
    val sub = Color(0x99FAFAFA)
    val track = Color(0x1FFAFAFA)
    Box(
        Modifier.fillMaxSize()
            .background(Color(0xFF0A0A0B))
            .safeDrawingPadding()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { exit() }) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(44.dp)
                    .background(Color(0x14FAFAFA), CircleShape)
                    .border(1.dp, Color(0x24FAFAFA), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(I.Train, null, Modifier.size(22.dp), tint = fg)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (t.paused) "计时已暂停" else t.purpose.title + "  ·  " + t.route.number,
                fontSize = 14.sp,
                fontWeight = OpenMedium,
                color = sub,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                clock(left),
                fontSize = if (left >= 3600000) 54.sp else 80.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-2.2).sp,
                color = fg,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                autoSize =
                    androidx.compose.foundation.text.TextAutoSize.StepBased(
                        26.sp,
                        if (left >= 3600000) 54.sp else 80.sp,
                    ),
            )
            Spacer(Modifier.height(26.dp))
            LinearProgressIndicator(
                progress = { progress.toFloat() },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = fg,
                trackColor = track,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t.route.a.name, color = sub, fontSize = 13.sp, fontWeight = OpenMedium)
                Text(t.route.b.name, color = sub, fontSize = 13.sp, fontWeight = OpenMedium)
            }
            Spacer(Modifier.height(54.dp))
            IconButton(
                pause,
                Modifier.size(58.dp)
                    .background(Color(0x12FAFAFA), CircleShape)
                    .border(1.dp, Color(0x33FAFAFA), CircleShape),
            ) {
                Icon(
                    if (t.paused) I.PlayArrow else I.Pause,
                    if (t.paused) "恢复专注" else "暂停专注",
                    tint = fg,
                )
            }
            Spacer(Modifier.height(14.dp))
            TextButton(exit) {
                Text("退出纯净模式", color = sub, fontSize = 13.sp, fontWeight = OpenMedium)
            }
        }
    }
}

@Composable
fun SelectPill(text: String, active: Boolean, tap: () -> Unit) {
    Text(
        text,
        modifier =
            Modifier.clip(CircleShape)
                .background(if (active) Ink else Tile, CircleShape)
                .border(1.dp, if (active) Ink else BorderStrong, CircleShape)
                .clickable(onClick = tap)
                .padding(horizontal = 15.dp, vertical = 8.dp),
        color = if (active) OnInk else Ink,
        fontWeight = OpenMedium,
        fontSize = 13.sp,
        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
    )
}

@Composable
fun Discover(s: Store, close: () -> Unit) {
    val from = s.route.a
    val initial =
        if (s.minutes > 0) s.minutes
        else (s.route.trainDuration / 60000).toInt().takeIf { it > 0 } ?: 25
    var minutes by rememberSaveable { mutableIntStateOf(initial) }
    val results by
        key(from, minutes) {
            produceState<List<Suggestion>?>(null) {
                value = null
                value = s.suggest(from, minutes)
            }
        }
    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            "从 ${from.name} 出发",
            modifier = Modifier.padding(top = 14.dp),
            fontSize = 19.sp,
            fontWeight = OpenSemiBold,
            letterSpacing = (-0.3).sp,
            color = Ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf(initial, 25, 45, 60, 90, 120).distinct()).forEach { m ->
                SelectPill("$m 分", minutes == m) { minutes = m }
            }
        }
        val data = results
        val overflow = data?.firstOrNull()?.minutes?.let { it > minutes } == true
        Text(
            when {
                data == null -> "正在匹配直达列车…"
                data.isEmpty() -> "这个出发站暂无可用的直达线路，请返回更换出发站。"
                overflow -> "没有能在 $minutes 分钟内抵达的直达车。以下是用时最短的班次，选择后仍专注 $minutes 分钟。"
                else -> "以下车站可在 $minutes 分钟内直达。选站后，专注时长设为 $minutes 分钟。"
            },
            fontSize = 13.sp,
            color = Muted,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        if (data == null)
            LinearProgressIndicator(
                Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = Ink,
                trackColor = SurfaceStrong,
            )
        if (data != null)
            key(minutes) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(data, key = { it.station }) { v ->
                        val dest = s.byName.getValue(v.station)
                        val diff = minutes - v.minutes
                        Row(
                            Modifier.fillMaxWidth()
                                .openCard(Round)
                                .clickable {
                                    s.configure(Route(from, dest, v.number), minutes)
                                    close()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    v.station,
                                    fontSize = 18.sp,
                                    fontWeight = OpenSemiBold,
                                    letterSpacing = (-0.3).sp,
                                    color = Ink,
                                )
                                Text(
                                    v.number +
                                        "  ·  " +
                                        Train(v.number, v.depart, v.depart + v.minutes, emptyList())
                                            .times,
                                    fontSize = 12.sp,
                                    color = Muted,
                                    modifier = Modifier.padding(top = 4.dp),
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${v.minutes} 分钟",
                                    fontSize = 16.sp,
                                    fontWeight = OpenSemiBold,
                                    color = Ink,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                )
                                Spacer(Modifier.height(4.dp))
                                OpenBadge(
                                    text =
                                        when {
                                            diff == 0 -> "刚好抵达"
                                            diff > 0 -> "余 $diff 分钟"
                                            else -> "超出 ${-diff} 分钟"
                                        },
                                    tone =
                                        when {
                                            diff == 0 -> OpenBadgeTone.SUCCESS
                                            diff > 0 -> OpenBadgeTone.NEUTRAL
                                            else -> OpenBadgeTone.DANGER
                                        },
                                )
                            }
                            Icon(
                                I.ChevronRight,
                                null,
                                tint = Faint,
                                modifier = Modifier.padding(start = 8.dp).size(18.dp),
                            )
                        }
                    }
                }
            }
    }
}

@Composable
fun GoalDialog(s: Store, close: () -> Unit) {
    var goal by rememberSaveable { mutableStateOf(s.goals.on(LocalDate.now()).toString()) }
    val n = goal.toIntOrNull() ?: 0
    AlertDialog(
        onDismissRequest = close,
        containerColor = Tile,
        shape = Round,
        title = {
            Text(
                "每日专注目标",
                fontSize = 18.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-0.3).sp,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("完成的旅程按到站日计入。调整从今天生效，之前的打卡记录不变。", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    goal,
                    { if (it.length <= 3 && it.all(Char::isDigit)) goal = it },
                    label = { Text("每天 1–720 分钟") },
                    singleLine = true,
                    shape = RadiusLg,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(25, 30, 60, 90, 120).forEach {
                        SelectPill("$it", n == it) { goal = it.toString() }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                {
                    s.setDailyGoal(n)
                    close()
                },
                enabled = n in 1..720,
            ) {
                Text("保存", color = if (n in 1..720) Ink else Faint, fontWeight = OpenSemiBold)
            }
        },
        dismissButton = { TextButton(close) { Text("取消", color = Muted) } },
    )
}

@Composable
fun Preferences(s: Store, openUpdates: () -> Unit) {
    var edit by rememberSaveable { mutableStateOf(false) }
    if (edit) GoalDialog(s) { edit = false }
    Column(
        Modifier.widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SectionTitle("专注计划")
        Group {
            ActionCell("每日目标", I.Flag, Open.danger, "${s.goals.on(LocalDate.now())} 分钟") {
                edit = true
            }
        }
        SectionTitle("外观")
        Group {
            ThemeMode.entries.forEachIndexed { index, mode ->
                if (index > 0) Separator()
                val (icon, tint) =
                    when (mode) {
                        ThemeMode.SYSTEM -> I.Contrast to Open.brand
                        ThemeMode.LIGHT -> I.LightMode to Open.warning
                        ThemeMode.DARK -> I.DarkMode to Open.purple
                    }
                ActionCell(mode.title, icon, tint, chosen = s.theme == mode) { s.applyTheme(mode) }
            }
        }
        SectionTitle("应用")
        Group {
            val uState = s.updates.state
            val updateTone =
                when (uState) {
                    UpdateState.READY -> OpenBadgeTone.SUCCESS
                    UpdateState.AVAILABLE,
                    UpdateState.DOWNLOADING,
                    UpdateState.WAITING -> OpenBadgeTone.INFO
                    UpdateState.PAUSED -> OpenBadgeTone.WARNING
                    else -> null
                }
            ActionCell(
                "检查更新",
                I.SystemUpdate,
                Open.teal,
                s.updates.label,
                badgeTone = updateTone,
            ) {
                openUpdates()
                if (uState == UpdateState.IDLE || uState == UpdateState.CURRENT) s.updates.check()
            }
        }
        SectionTitle("乘车指南")
        Column(
            Modifier.fillMaxWidth().openCard(Round).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("先选出发站和时长，点「按时长找站」查看可达目的地。点车票上的车次可以换车。", fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
            Text("专注时双击倒计时进入纯净模式，再双击即可返回。暂停期间停止计时，车票会记录晚点时间。", fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
            Text("在沿途探索中，点城市或地图站名可以在小红书搜当地旅行攻略。", fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
            Text("只有完成的行程能积累时长、里程和专属城市印章。提前结束的行程可在票夹的「退票」中查看。", fontSize = 13.sp, color = Muted, lineHeight = 20.sp)
        }
        Text(
            "专注列车  ·  v" + s.updates.current,
            fontSize = 12.sp,
            color = Faint,
            modifier = Modifier.padding(start = 6.dp, top = 20.dp, bottom = 12.dp),
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
    }
}

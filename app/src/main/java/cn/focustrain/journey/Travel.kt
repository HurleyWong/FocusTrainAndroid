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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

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
                        listOf(Color(0xDA071526), Color(0x79091D33), Color(0xA40E322E))
                    )
                )
        )
}

@Composable
fun RoundButton(title: String, icon: ImageVector, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(43.dp).background(Tile.copy(.9f), CircleShape)) {
        Icon(icon, title, tint = Pine, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun Deck(index: Int, go: (Int) -> Unit) {
    HorizontalDivider(color = Rule.copy(.7f))
    Row(Modifier.fillMaxWidth().height(if (smallScreen) 55.dp else 64.dp).background(Tile)) {
        listOf("出发" to I.Train, "足迹" to I.Insights, "票夹" to I.ConfirmationNumber).forEachIndexed {
            i,
            (name, icon) ->
            val active = index == i
            val color = if (active) Pine else Muted
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { go(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(52.dp, 28.dp)
                        .background(if (active) Mint else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, Modifier.size(21.dp), tint = color)
                }
                Text(
                    name,
                    color = color,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
fun DailyChip(stats: Progress, tap: () -> Unit) {
    Row(
        Modifier.clip(CircleShape)
            .background(Tile.copy(.95f))
            .clickable(onClick = tap)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (stats.done >= stats.goal) Icon(I.CheckCircle, null, Modifier.size(17.dp), tint = Pine)
        else
            CircularProgressIndicator(
                progress = { stats.done.toFloat() / stats.goal },
                modifier = Modifier.size(16.dp),
                color = Pine,
                trackColor = if (LocalNight.current) Mint else Color(0xffbbd6cd),
                strokeWidth = 3.dp,
            )
        Text(
            "今日 ${stats.done} / ${stats.goal} 分钟",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = Ink,
        )
    }
}

@Composable
fun Quiet(t: Journey, left: Long, progress: Double, exit: () -> Unit, pause: () -> Unit) {
    val fg = Color(0xffe4f4ec)
    val accent = Color(0xff9edbc4)
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xff152f30), Color(0xff071817))))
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
            Icon(I.Train, null, Modifier.size(31.dp), tint = accent)
            Spacer(Modifier.height(12.dp))
            Text(
                if (t.paused) "计时已暂停" else t.purpose.title + "  ·  " + t.route.number,
                fontSize = 15.sp,
                color = accent,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                clock(left),
                fontSize = if (left >= 3600000) 55.sp else 82.sp,
                fontWeight = FontWeight.Light,
                color = fg,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                autoSize =
                    androidx.compose.foundation.text.TextAutoSize.StepBased(
                        26.sp,
                        if (left >= 3600000) 55.sp else 82.sp,
                    ),
            )
            Spacer(Modifier.height(24.dp))
            LinearProgressIndicator(
                progress = { progress.toFloat() },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = Color(0xff30504c),
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t.route.a.name, color = fg, fontSize = 14.sp)
                Text(t.route.b.name, color = fg, fontSize = 14.sp)
            }
            Spacer(Modifier.height(54.dp))
            IconButton(pause, Modifier.size(60.dp).border(1.dp, accent.copy(.6f), CircleShape)) {
                Icon(
                    if (t.paused) I.PlayArrow else I.Pause,
                    if (t.paused) "恢复专注" else "暂停专注",
                    tint = fg,
                )
            }
            Spacer(Modifier.height(16.dp))
            TextButton(exit) { Text("退出纯净模式", color = accent, fontSize = 13.sp) }
        }
    }
}

@Composable
fun SelectPill(text: String, active: Boolean, tap: () -> Unit) {
    Text(
        text,
        modifier =
            Modifier.clip(CircleShape)
                .background(if (active) Pine else Tile)
                .border(1.dp, if (active) Pine else Rule, CircleShape)
                .clickable(onClick = tap)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        color = if (active) MaterialTheme.colorScheme.onPrimary else Ink,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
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
    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
        Text("从 ${from.name} 出发", fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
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
            modifier = Modifier.padding(vertical = 14.dp),
        )
        if (data == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (data != null)
            key(minutes) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(data, key = { it.station }) { v ->
                        val dest = s.byName.getValue(v.station)
                        val diff = minutes - v.minutes
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(Round)
                                .background(Tile)
                                .clickable {
                                    s.configure(Route(from, dest, v.number), minutes)
                                    close()
                                }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(v.station, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    v.number +
                                        "   ·   " +
                                        Train(v.number, v.depart, v.depart + v.minutes, emptyList())
                                            .times,
                                    fontSize = 13.sp,
                                    color = Muted,
                                    modifier = Modifier.padding(top = 5.dp),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${v.minutes} 分钟",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Pine,
                                )
                                Text(
                                    when {
                                        diff == 0 -> "刚好抵达"
                                        diff > 0 -> "余 $diff 分钟"
                                        else -> "超出 ${-diff} 分钟"
                                    },
                                    color = if (diff < 0) Rust else Muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 5.dp),
                                )
                            }
                            Icon(
                                I.ChevronRight,
                                null,
                                tint = Muted,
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
        title = { Text("每日专注目标") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("完成的旅程按到站日计入。调整从今天生效，之前的打卡记录不变。", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    goal,
                    { if (it.length <= 3 && it.all(Char::isDigit)) goal = it },
                    label = { Text("每天 1–720 分钟") },
                    singleLine = true,
                    shape = Round,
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
                Text("保存")
            }
        },
        dismissButton = { TextButton(close) { Text("取消") } },
    )
}

@Composable
fun Preferences(s: Store) {
    var edit by rememberSaveable { mutableStateOf(false) }
    if (edit) GoalDialog(s) { edit = false }
    Column(
        Modifier.widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Text(
            "专注计划",
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Line("每日目标", "每天 ${s.goals.on(LocalDate.now())} 分钟", I.Flag, false) { edit = true }
        Text(
            "外观",
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            modifier = Modifier.padding(vertical = 14.dp),
        )
        ThemeMode.entries.forEach { mode ->
            Line(
                mode.title,
                "",
                when (mode) {
                    ThemeMode.SYSTEM -> I.Contrast
                    ThemeMode.DARK -> I.DarkMode
                    ThemeMode.LIGHT -> I.LightMode
                },
                s.theme == mode,
            ) {
                s.applyTheme(mode)
            }
        }
        Text(
            "乘车指南",
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            modifier = Modifier.padding(vertical = 14.dp),
        )
        Column(
            Modifier.fillMaxWidth().clip(Round).background(Tile).padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("先选出发站和时长，点「按时长找站」查看可达目的地。点车票上的车次可以换车。", fontSize = 14.sp)
            Text("专注时双击倒计时进入纯净模式，再双击即可返回。暂停期间停止计时，车票会记录晚点时间。", fontSize = 14.sp)
            Text("只有完成的行程能积累时长、里程和城市印章。提前结束的行程可在票夹的「退票」中查看。", fontSize = 14.sp)
        }
        Text(
            "专注列车  ·  v" + s.app.packageManager.getPackageInfo(s.app.packageName, 0).versionName,
            fontSize = 12.sp,
            color = Muted,
            modifier = Modifier.padding(vertical = 22.dp),
        )
    }
}

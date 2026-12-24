package cn.focustrain.journey

import android.os.*
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlinx.coroutines.delay

val smallScreen
    @Composable get() = LocalConfiguration.current.screenHeightDp < 720
val I = Icons.Rounded
val Round = RoundedCornerShape(20.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store.get(this)
        setContent { TrainTheme(store.theme) { Surface(Modifier.fillMaxSize()) { Home(store) } } }
    }

    override fun onResume() {
        super.onResume()
        Store.get(this).sync()
    }
}

@Composable
fun Home(s: Store) {
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val t = s.active
    var page by rememberSaveable { mutableStateOf("") }
    var now by remember(t) { mutableLongStateOf(System.currentTimeMillis()) }
    var showMap by rememberSaveable(t?.start) { mutableStateOf(t != null) }
    val left = t?.remaining(now) ?: 0L
    val done = t != null && left == 0L
    val progress = t?.progress(now) ?: 0.0
    LaunchedEffect(t) {
        if (t != null && !t.paused) {
            while (true) {
                now = System.currentTimeMillis()
                if (s.finish(now)) {
                    page = ""
                    break
                }
                delay(400)
            }
        }
    }
    DisposableEffect(t, done) {
        val win = activity.window
        if (t != null && !done && !t.paused)
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val go: (String) -> Unit = { page = it }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pure by rememberSaveable(t?.start) { mutableStateOf(false) }
    SystemBars(LocalNight.current || (pure && t != null && !done))
    var day by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(t, tab, page) {
        while (true) {
            day = LocalDate.now()
            delay(30000)
        }
    }
    val stats = remember(s.history, day, s.goals) { Progress(s.history, day, s.goals) }
    BackHandler(page.isEmpty() && (pure || (t == null && tab != 0))) {
        pure = false
        tab = 0
    }
    val depart = {
        s.start()
        if (Build.VERSION.SDK_INT >= 33 && !s.notifications.areNotificationsEnabled())
            permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    if (t == null && tab != 0) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                if (tab == 1) Insights(s, stats, go) else Wallet(s, stats, { tab = 0 }, go)
            }
            Deck(tab) { tab = it }
        }
    } else if (pure && t != null && !done) {
        Quiet(t, left, progress, { pure = false }, s::toggle)
    } else {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val compact = maxHeight < 585.dp || smallScreen
                val hero =
                    if (t == null)
                        (maxHeight - 357.dp).coerceIn(
                            if (compact) 187.dp else 222.dp,
                            minOf(380.dp, maxWidth * .85f).coerceAtLeast(222.dp),
                        )
                    else (maxHeight - 350.dp).coerceIn(214.dp, 400.dp)
                val area = maxHeight - hero + 24.dp
                val scroll = rememberScrollState()
                LaunchedEffect(t?.start, done) { scroll.scrollTo(0) }
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((-24).dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(hero)) {
                        if (showMap)
                            Box(Modifier.fillMaxSize().background(Mint).statusBarsPadding()) {
                                RouteMap(s, progress, false)
                            }
                        else Lake()
                        Row(
                            Modifier.statusBarsPadding()
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 18.dp, top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showMap) Capsule("全屏地图", I.OpenInFull) { go("map") }
                            else
                                Column {
                                    Text(
                                        "专注列车",
                                        color = Ink,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp,
                                    )
                                    Text(
                                        "FOCUS TRAIN",
                                        color = Pine,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 3.sp,
                                        fontSize = 10.sp,
                                    )
                                }
                            if (t == null) RoundButton("偏好设置", I.Tune) { go("settings") }
                            else if (!done) Capsule("纯净模式", I.CenterFocusStrong) { pure = true }
                            else RoundButton("旅行票夹", I.ConfirmationNumber) { go("history") }
                        }
                        Row(
                            Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 38.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (t == null && !showMap) DailyChip(stats) { tab = 1 }
                            else Spacer(Modifier.weight(1f))
                            Capsule(
                                if (showMap) "看风景" else "路线图",
                                if (showMap) I.Landscape else I.Map,
                            ) {
                                showMap = !showMap
                            }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                            .background(Paper),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier.widthIn(max = 570.dp)
                                .fillMaxWidth()
                                .heightIn(min = area)
                                .padding(
                                    horizontal =
                                        if (this@BoxWithConstraints.maxWidth < 361.dp) 13.dp
                                        else 18.dp
                                )
                                .padding(top = if (compact) 10.dp else 16.dp, bottom = 7.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (t == null) {
                                Ticket(s, go)
                                Spacer(Modifier.height(if (compact) 6.dp else 13.dp))
                                TimeChoice(s, go)
                                Spacer(Modifier.height(if (compact) 7.dp else 14.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Option(
                                        "专注类型",
                                        s.purpose.title,
                                        purposeIcon(s.purpose),
                                        Modifier.weight(1f),
                                    ) {
                                        go("purpose")
                                    }
                                    Option(
                                        "环境音",
                                        s.sound.title,
                                        soundIcon(s.sound),
                                        Modifier.weight(1f),
                                    ) {
                                        go("sound")
                                    }
                                }
                            } else Session(s, t, left, progress, go, { pure = true }, stats)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(Paper), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.widthIn(max = 570.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(
                            top = if (smallScreen) 5.dp else 9.dp,
                            bottom = if (smallScreen) 8.dp else 14.dp,
                        )
                ) {
                    if (t == null)
                        Primary(
                            when {
                                s.planning -> "规划路线中"
                                s.route.train == null -> "暂无直达车次，请换站"
                                s.route.track == null -> "铁路未连通，请换站或车次"
                                else -> "开始专注"
                            },
                            I.PlayArrow,
                            enabled = !s.planning && s.route.track != null,
                        ) {
                            depart()
                        }
                    else Controls(s, t, done, go)
                }
            }
            if (t == null) Deck(tab) { tab = it }
        }
    }
    if (page.isNotEmpty()) Panels(page, s, progress, go)
}

@Composable
fun Capsule(label: String, icon: ImageVector, tap: () -> Unit) {
    Row(
        Modifier.clip(CircleShape)
            .background(Paper.copy(.94f))
            .clickable(onClick = tap)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = Pine)
        Text(label, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Primary(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tap: () -> Unit,
) {
    Button(
        onClick = tap,
        modifier = modifier.fillMaxWidth().height(if (smallScreen) 50.dp else 58.dp),
        shape = RoundedCornerShape(18.dp),
        enabled = enabled,
    ) {
        Icon(icon, null, Modifier.size(25.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

fun soundIcon(a: Sound) =
    when (a) {
        Sound.RAIL -> I.GraphicEq
        Sound.MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
        Sound.RAIN -> I.WaterDrop
        Sound.SURF -> I.Waves
    }

@Composable
fun Option(title: String, value: String, icon: ImageVector, modifier: Modifier, tap: () -> Unit) {
    Row(
        modifier
            .height(if (smallScreen) 54.dp else 65.dp)
            .clip(Round)
            .background(Tile)
            .clickable(onClick = tap)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(25.dp), tint = Pine)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, fontSize = 12.sp, color = Muted)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Icon(I.ChevronRight, null, Modifier.size(18.dp), tint = Muted)
    }
}

@Composable
fun Ticket(s: Store, go: (String) -> Unit) {
    val route = s.route
    val paper = Paper
    val rule = Rule
    Box(
        Modifier.fillMaxWidth()
            .shadow(2.dp, Round, ambientColor = Pine, spotColor = Pine)
            .clip(Round)
            .background(Tile)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = if (smallScreen) 14.dp else 19.dp,
                        vertical = if (smallScreen) 9.dp else 13.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StationLabel(route.a, true, Modifier.weight(1f)) { go("a") }
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Mint).clickable {
                        s.configure(route.copy(a = route.b, b = route.a))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(I.SwapHoriz, "交换车站", tint = Pine, modifier = Modifier.size(27.dp))
                }
                StationLabel(route.b, false, Modifier.weight(1f)) { go("b") }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth().height(1.dp)) {
                    drawLine(
                        rule,
                        androidx.compose.ui.geometry.Offset.Zero,
                        androidx.compose.ui.geometry.Offset(size.width, 0f),
                        1.dp.toPx(),
                        pathEffect =
                            PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                    )
                    for (x in listOf(0f, size.width)) drawCircle(
                        paper,
                        9.dp.toPx(),
                        androidx.compose.ui.geometry.Offset(x, 0f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).clickable { go("vehicle") }.padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(I.Train, null, Modifier.size(18.dp), tint = Pine)
                    Text(
                        if (s.planning) "  查询中…"
                        else if (route.number.isEmpty()) "  暂无直达" else "  " + route.number,
                        fontWeight = FontWeight.Bold,
                        color = Pine,
                        fontSize = 15.sp,
                    )
                    Icon(I.ExpandMore, "选择列车班次", Modifier.size(17.dp), tint = Pine)
                    Text(
                        if (route.track != null) "  ·  " + route.length else "",
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    Modifier.clickable { go("map") }.padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("沿途探索", fontSize = 13.sp, color = Pine, fontWeight = FontWeight.SemiBold)
                    Icon(I.ChevronRight, null, Modifier.size(16.dp), tint = Pine)
                }
            }
        }
    }
}

@Composable
fun StationLabel(st: Station, first: Boolean, modifier: Modifier, tap: () -> Unit) {
    Column(
        modifier.clickable(onClick = tap),
        horizontalAlignment = if (first) Alignment.Start else Alignment.End,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(if (first) Pine else Rust, CircleShape))
            Text(if (first) "  出发站" else "  到达站", fontSize = 13.sp, color = Muted)
        }
        Text(
            st.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(13.sp, 23.sp),
            fontSize =
                when {
                    st.name.length > 5 -> 16.sp
                    st.name.length > 4 -> 19.sp
                    else -> 23.sp
                },
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 3.dp),
            textAlign = if (first) TextAlign.Start else TextAlign.End,
        )
        if (!smallScreen)
            Text(
                st.code,
                fontSize = 12.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Medium,
                color = Muted,
            )
    }
}

@Composable
fun TimeChoice(s: Store, go: (String) -> Unit) {
    val m = s.minutes
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(I.Schedule, null, tint = Pine, modifier = Modifier.size(20.dp))
            Text(
                "  专注时长",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(12.sp, 17.sp),
            )
            Row(
                Modifier.clip(CircleShape)
                    .background(Mint)
                    .clickable { go("discover") }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(I.Explore, null, Modifier.size(15.dp), tint = Pine)
                Text(" 按时长找站", color = Pine, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(9.dp))
            Text(
                if (m == 0 && s.route.track == null) "按车次"
                else if (m == 0) "${s.route.trainDuration/60000} 分钟"
                else if (m in listOf(5, 25, 45, 60)) "自定义" else "$m 分钟",
                color = Pine,
                fontSize = 14.sp,
                modifier = Modifier.clickable { go("time") }.padding(vertical = 6.dp),
            )
            Icon(I.ExpandMore, "设置时长", Modifier.size(19.dp).clickable { go("time") }, tint = Pine)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(5, 25, 45, 60).forEach {
                val selected = m == it
                val fill by animateColorAsState(if (selected) Pine else Tile, label = "duration")
                Row(
                    Modifier.weight(1f)
                        .height(if (smallScreen) 45.dp else 50.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(fill)
                        .border(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) Pine else Rule,
                            RoundedCornerShape(15.dp),
                        )
                        .clickable { s.configure(m = it) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$it",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Ink,
                    )
                    Text(
                        " 分",
                        fontSize = 12.sp,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Muted,
                    )
                }
            }
        }
    }
}

@Composable
fun Session(
    s: Store,
    t: Journey,
    left: Long,
    progress: Double,
    go: (String) -> Unit,
    quiet: () -> Unit,
    stats: Progress,
) {
    val done = left == 0L
    val r = t.route
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (done) "已到站" else if (t.paused) "已暂停" else t.purpose.title + "专注中",
            fontWeight = FontWeight.Bold,
            color = Pine,
            fontSize = 17.sp,
        )
        Text(
            if (done) "抵达 " + r.b.name else clock(left),
            fontSize = if (done) 32.sp else if (left >= 3600000) 44.sp else 62.sp,
            fontWeight = FontWeight.Bold,
            modifier =
                Modifier.pointerInput(done) {
                        detectTapGestures(onDoubleTap = { if (!done) quiet() })
                    }
                    .padding(vertical = 10.dp),
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            "${r.vehicle.title} ${r.number}   ·   ${span(t.duration)}   ·   ${(progress*100).toInt()}%",
            color = Muted,
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(r.a.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                r.b.name,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
        }
        LinearProgressIndicator(
            progress = { progress.toFloat() },
            modifier =
                Modifier.fillMaxWidth().padding(vertical = 12.dp).height(7.dp).clip(CircleShape),
            trackColor = Mint,
        )
        Text(
            if (done)
                "今日已专注 ${stats.done} 分钟  ·  " +
                    if (stats.done >= stats.goal) "打卡成功" else "距目标还差 ${stats.goal-stats.done} 分钟"
            else "已行进 %.1f / %.1f km".format(progress * r.km, r.km),
            color = Muted,
            fontSize = 14.sp,
        )
        if (done) TextButton({ go("history") }) { Text("查看车票和写下随记  ›") }
        else if (t.pausedTotal > 0 || t.paused) Text("暂停时间不计入专注", color = Rust, fontSize = 12.sp)
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Option("路线图", "沿途探索", I.Map, Modifier.weight(1f)) { go("map") }
        if (done) Option("纪念车票", "保存图片", I.Download, Modifier.weight(1f)) { saveTicket(s.app, t) }
        else Option("环境音", s.sound.title, soundIcon(s.sound), Modifier.weight(1f)) { go("sound") }
    }
}

@Composable
private fun Controls(s: Store, t: Journey, done: Boolean, go: (String) -> Unit) {
    if (done) Primary("新的旅程", I.Add) { s.reset() }
    else
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                { go("stop") },
                shape = Round,
                modifier = Modifier.height(if (smallScreen) 50.dp else 58.dp),
            ) {
                Text("结束", color = Rust, fontSize = 16.sp)
            }
            Primary(
                if (t.paused) "继续" else "暂停",
                if (t.paused) I.PlayArrow else I.Pause,
                Modifier.weight(1f),
            ) {
                s.toggle()
            }
        }
}

package cn.focustrain.journey

import android.content.Intent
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
    @Composable
    get() =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() < 720.dp }
val I = Icons.Rounded
val Round = RoundedCornerShape(17.dp)

class MainActivity : ComponentActivity() {
    private var showUpdates by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_UPDATES) showUpdates = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store.get(this)
        showUpdates = savedInstanceState == null && intent.action == OPEN_UPDATES
        setContent {
            TrainTheme(store.theme) {
                Surface(Modifier.fillMaxSize()) { Home(store, showUpdates) { showUpdates = false } }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Store.get(this).sync()
    }
}

@Composable
fun Home(s: Store, showUpdates: Boolean, handled: () -> Unit) {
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
                    if (page != "updates") page = ""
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
    LaunchedEffect(showUpdates) {
        if (showUpdates) {
            if (t == null) tab = 3
            page = "updates"
            handled()
        }
    }
    SystemBars(LocalNight.current || (pure && t != null && !done && page.isEmpty()))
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
    if (pure && t != null && !done) {
        Quiet(t, left, progress, { pure = false }, s::toggle)
    } else {
        val night = LocalNight.current
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            if (t == null && tab != 0) {
                Toolbar(
                    when (tab) {
                        1 -> "旅行足迹"
                        2 -> "旅行票夹"
                        else -> "设置"
                    }
                ) {
                    if (tab != 3) IconButton({ tab = 3 }) { Icon(I.Settings, "设置", tint = Muted) }
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    when (tab) {
                        1 -> Insights(s, stats)
                        2 -> Wallet(s, stats, { tab = 0 })
                        else -> Preferences(s) { go("updates") }
                    }
                }
            } else {
                if (t == null) {
                    Toolbar(
                        "专注列车",
                        "今日已专注 ${stats.done} / ${stats.goal} 分钟",
                        onTitle = { tab = 1 },
                    ) {
                        IconButton({ go("b") }) { Icon(I.Search, "搜索到达站", tint = Muted) }
                        IconButton({
                            s.applyTheme(if (night) ThemeMode.LIGHT else ThemeMode.DARK)
                        }) {
                            Icon(
                                if (night) I.LightMode else I.DarkMode,
                                if (night) "日间模式" else "夜间模式",
                                tint = Muted,
                            )
                        }
                    }
                } else {
                    Toolbar(t.route.number, t.route.label) {
                        if (done)
                            IconButton({ go("history") }) { Icon(I.ConfirmationNumber, "旅行票夹") }
                        else
                            TextButton({ pure = true }) {
                                Icon(I.CenterFocusStrong, null)
                                Text(" 纯净模式")
                            }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val compact = maxHeight < 470.dp
                    val rest =
                        when {
                            t != null -> if (compact) 324.dp else 368.dp
                            compact -> 298.dp
                            else -> 381.dp
                        }
                    val hero =
                        (maxHeight - rest).coerceIn(
                            if (compact && t == null && !showMap) 100.dp
                            else if (compact) 138.dp else 155.dp,
                            minOf(maxWidth * .82f, 410.dp).coerceAtLeast(180.dp),
                        )
                    val scroll = rememberScrollState()
                    LaunchedEffect(t?.start, done) { scroll.scrollTo(0) }
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.fillMaxWidth().height(hero)) {
                            if (showMap) RouteMap(s, progress, false) else Lake()
                            Row(
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(horizontal = 14.dp, vertical = 22.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (showMap)
                                    Capsule(if (compact) "全屏" else "全屏地图", I.OpenInFull) {
                                        go("map")
                                    }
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
                            Modifier.offset(y = (-12).dp)
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(if (smallScreen) 8.dp else 10.dp),
                        ) {
                            if (t == null) {
                                Ticket(s, go)
                                TimeChoice(s, go)
                                if (compact) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Option(
                                            "专注类型",
                                            s.purpose.title,
                                            purposeIcon(s.purpose),
                                            Modifier.weight(1f),
                                            Tile,
                                        ) {
                                            go("purpose")
                                        }
                                        Option(
                                            "环境音",
                                            s.sound.title,
                                            soundIcon(s.sound),
                                            Modifier.weight(1f),
                                            Tile,
                                        ) {
                                            go("sound")
                                        }
                                    }
                                } else
                                    Group {
                                        ActionCell(
                                            "专注类型",
                                            purposeIcon(s.purpose),
                                            Violet,
                                            s.purpose.title,
                                        ) {
                                            go("purpose")
                                        }
                                        Separator()
                                        ActionCell("环境音", soundIcon(s.sound), Teal, s.sound.title) {
                                            go("sound")
                                        }
                                    }
                            } else {
                                Column(
                                    Modifier.fillMaxWidth()
                                        .clip(Round)
                                        .background(Tile)
                                        .padding(horizontal = 15.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Session(s, t, left, progress, go, { pure = true }, stats)
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 5.dp)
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
            .background(Tile.copy(.94f))
            .clickable(onClick = tap)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = Accent)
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
        modifier = modifier.fillMaxWidth().height(if (smallScreen) 48.dp else 52.dp),
        shape = CircleShape,
        enabled = enabled,
    ) {
        Icon(icon, null, Modifier.size(25.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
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
fun Option(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier,
    background: Color = Paper,
    tap: () -> Unit,
) {
    Row(
        modifier
            .height(if (smallScreen) 54.dp else 65.dp)
            .clip(Round)
            .background(background)
            .clickable(onClick = tap)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(25.dp), tint = Accent)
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

    Box(Modifier.fillMaxWidth().clip(Round).background(Tile)) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = if (smallScreen) 14.dp else 19.dp,
                        vertical = if (smallScreen) 9.dp else 12.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StationLabel(route.a, true, Modifier.weight(1f)) { go("a") }
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(SoftBlue).clickable {
                        s.configure(route.copy(a = route.b, b = route.a))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(I.SwapHoriz, "交换车站", tint = Accent, modifier = Modifier.size(27.dp))
                }
                StationLabel(route.b, false, Modifier.weight(1f)) { go("b") }
            }
            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp),
                thickness = Dp.Hairline,
                color = Rule,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).clickable { go("vehicle") }.padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(I.Train, null, Modifier.size(18.dp), tint = Accent)
                    Text(
                        if (s.planning) "  查询中…"
                        else if (route.number.isEmpty()) "  暂无直达" else "  " + route.number,
                        fontWeight = FontWeight.Bold,
                        color = Accent,
                        fontSize = 15.sp,
                    )
                    Icon(I.ExpandMore, "选择列车班次", Modifier.size(17.dp), tint = Accent)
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
                    Text("沿途探索", fontSize = 13.sp, color = Accent, fontWeight = FontWeight.SemiBold)
                    Icon(I.ChevronRight, null, Modifier.size(16.dp), tint = Accent)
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
            Box(Modifier.size(8.dp).background(if (first) Accent else AlertRed, CircleShape))
            Text(
                (if (first) "  出发站" else "  到达站") + "  " + st.code,
                fontSize = 13.sp,
                color = Muted,
            )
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
    }
}

@Composable
fun TimeChoice(s: Store, go: (String) -> Unit) {
    val m = s.minutes
    Column(
        Modifier.fillMaxWidth()
            .clip(Round)
            .background(Tile)
            .padding(horizontal = 14.dp, vertical = if (smallScreen) 7.dp else 11.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "专注时长",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(12.sp, 17.sp),
            )
            Row(
                Modifier.clip(CircleShape)
                    .clickable { go("discover") }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(I.Explore, null, Modifier.size(15.dp), tint = Accent)
                Text(" 按时长找站", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(3.dp))
            Text(
                if (m == 0 && s.route.track == null) "按车次"
                else if (m == 0) "${s.route.trainDuration/60000} 分钟"
                else if (m in listOf(5, 25, 45, 60)) "自定义" else "$m 分钟",
                color = Accent,
                fontSize = 14.sp,
                modifier = Modifier.clickable { go("time") }.padding(vertical = 6.dp),
            )
            Icon(I.ExpandMore, "设置时长", Modifier.size(19.dp).clickable { go("time") }, tint = Accent)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(Paper).padding(3.dp)) {
            listOf(5, 25, 45, 60).forEach { minutes ->
                val selected = m == minutes
                val fill by
                    animateColorAsState(
                        if (selected) Accent else Color.Transparent,
                        label = "duration",
                    )
                Box(
                    Modifier.weight(1f)
                        .height(if (smallScreen) 35.dp else 39.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .clickable { s.configure(m = minutes) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$minutes 分",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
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
            color = Accent,
            fontSize = 17.sp,
        )
        Text(
            if (done) "抵达 " + r.b.name else clock(left),
            fontSize =
                if (done) 32.sp
                else if (left >= 3600000) 44.sp else if (smallScreen) 48.sp else 62.sp,
            fontWeight = FontWeight.Bold,
            modifier =
                Modifier.pointerInput(done) {
                        detectTapGestures(onDoubleTap = { if (!done) quiet() })
                    }
                    .padding(vertical = if (smallScreen) 4.dp else 10.dp),
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            "${r.vehicle.title} ${r.number}   ·   ${span(t.duration)}   ·   ${(progress*100).toInt()}%",
            color = Muted,
        )
        Spacer(Modifier.height(if (smallScreen) 10.dp else 24.dp))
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
                Modifier.fillMaxWidth()
                    .padding(vertical = if (smallScreen) 6.dp else 12.dp)
                    .height(7.dp)
                    .clip(CircleShape),
            trackColor = SoftBlue,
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
        else if (t.pausedTotal > 0 || t.paused)
            Text("暂停时间不计入专注", color = AlertRed, fontSize = 12.sp)
    }
    Spacer(Modifier.height(if (smallScreen) 8.dp else 16.dp))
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
                shape = CircleShape,
                modifier = Modifier.height(if (smallScreen) 48.dp else 52.dp),
            ) {
                Text("结束", color = AlertRed, fontSize = 16.sp)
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

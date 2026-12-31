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

private val DURATION_PRESETS = listOf(5, 25, 45, 60)

val smallScreen
    @Composable
    get() =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() < 720.dp }
val I = Icons.Rounded
val Round = RadiusCard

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
                Surface(Modifier.fillMaxSize(), color = Paper) {
                    Home(store, showUpdates) { showUpdates = false }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val store = Store.get(this)
        if (store.active != null) store.sync()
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
    LaunchedEffect(Unit) {
        if (s.active == null) s.updates.checkQuietly()
    }
    SystemBars(LocalNight.current || (pure && t != null && !done && page.isEmpty()))
    var day by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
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
        Column(Modifier.fillMaxSize().background(Paper).navigationBarsPadding()) {
            if (t == null && tab != 0) {
                Toolbar(
                    when (tab) {
                        1 -> "旅行足迹"
                        2 -> "旅行票夹"
                        else -> "设置"
                    }
                ) {
                    if (tab == 1 || tab == 2)
                        IconButton({ go("atlas") }) {
                            Icon(I.Map, "旅行路线图", Modifier.size(21.dp), tint = Muted)
                        }
                    if (tab != 3) IconButton({ tab = 3 }) { Icon(I.Settings, "设置", tint = Muted) }
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    when (tab) {
                        1 -> Insights(s, stats) { go("atlas") }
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
                        IconButton({ go("b") }) {
                            Icon(I.Search, "搜索到达站", Modifier.size(21.dp), tint = Muted)
                        }
                        IconButton({
                            s.applyTheme(if (night) ThemeMode.LIGHT else ThemeMode.DARK)
                        }) {
                            Icon(
                                if (night) I.LightMode else I.DarkMode,
                                if (night) "日间模式" else "夜间模式",
                                Modifier.size(21.dp),
                                tint = Muted,
                            )
                        }
                    }
                } else {
                    Toolbar(t.route.number, t.route.label) {
                        if (done)
                            IconButton({ go("history") }) {
                                Icon(I.ConfirmationNumber, "旅行票夹", tint = Ink)
                            }
                        else
                            Row(
                                Modifier.padding(end = 6.dp)
                                    .clip(CircleShape)
                                    .background(SoftBlue, CircleShape)
                                    .border(1.dp, Rule, CircleShape)
                                    .clickable { pure = true }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(I.CenterFocusStrong, null, Modifier.size(15.dp), tint = Ink)
                                Text(
                                    "纯净模式",
                                    fontSize = 12.sp,
                                    fontWeight = OpenMedium,
                                    color = Ink,
                                )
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
                                if (s.updates.showBanner) {
                                    val rel = s.updates.release
                                    val ready = s.updates.state == UpdateState.READY
                                    if (rel != null) {
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .openCard(RadiusXl)
                                                .clickable { go("updates") }
                                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OpenBadge(
                                                if (ready) "待安装" else "新版本",
                                                if (ready) OpenBadgeTone.SUCCESS else OpenBadgeTone.INFO,
                                                icon = if (ready) I.InstallMobile else I.SystemUpdate,
                                            )
                                            Text(
                                                if (ready) "v${rel.version} 已就绪，点此安装"
                                                else "发现 v${rel.version}，点击更新",
                                                fontSize = 13.sp,
                                                fontWeight = OpenMedium,
                                                color = Ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                            )
                                            IconButton(
                                                onClick = { s.updates.dismissBanner() },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(I.Close, "忽略提示", Modifier.size(16.dp), tint = Faint)
                                            }
                                        }
                                    }
                                }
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
                                            Open.purple,
                                            s.purpose.title,
                                        ) {
                                            go("purpose")
                                        }
                                        Separator()
                                        ActionCell("环境音", soundIcon(s.sound), Open.teal, s.sound.title) {
                                            go("sound")
                                        }
                                    }
                            } else {
                                Column(
                                    Modifier.fillMaxWidth()
                                        .openCard(Round)
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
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
                            .padding(horizontal = 14.dp, vertical = 6.dp)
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
            if (t == null) Deck(tab, updateBadge = s.updates.hasUpdate) { tab = it }
        }
    }
    if (page.isNotEmpty()) Panels(page, s, progress, stats, go)
}

@Composable
fun Capsule(label: String, icon: ImageVector, tap: () -> Unit) {
    val t = Open
    Row(
        Modifier.clip(CircleShape)
            .background(t.glass, CircleShape)
            .border(1.dp, t.borderStrong, CircleShape)
            .clickable(onClick = tap)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = t.ink)
        Text(
            label,
            fontSize = 12.sp,
            color = t.ink,
            fontWeight = OpenMedium,
            letterSpacing = (-0.1).sp,
        )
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
    val t = Open
    Button(
        onClick = tap,
        modifier = modifier.fillMaxWidth().height(if (smallScreen) 46.dp else 50.dp),
        shape = CircleShape,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = t.ink,
                contentColor = t.onInk,
                disabledContainerColor = t.ink.copy(alpha = 0.28f),
                disabledContentColor = t.onInk.copy(alpha = 0.72f),
            ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, fontSize = 15.sp, fontWeight = OpenMedium, letterSpacing = (-0.15).sp)
    }
}

fun soundIcon(a: Sound) =
    when (a) {
        Sound.RAIL -> I.GraphicEq
        Sound.NIGHT_TRAIN -> I.NightsStay
        Sound.RAIN -> I.WaterDrop
        Sound.SURF -> I.Waves
        Sound.FIRE -> I.LocalFireDepartment
        Sound.FOREST -> I.Forest
        Sound.STREAM -> I.BubbleChart
        Sound.NIGHT -> I.Bedtime
        Sound.BROWN -> I.Air
        Sound.MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
    }

@Composable
fun Option(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier,
    background: Color = SoftBlue,
    tap: () -> Unit,
) {
    Row(
        modifier
            .height(if (smallScreen) 54.dp else 62.dp)
            .clip(RadiusLg)
            .background(background, RadiusLg)
            .border(1.dp, Rule, RadiusLg)
            .clickable(onClick = tap)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).background(Open.surfaceStrong, RadiusMd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = Ink)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, fontSize = 11.sp, color = Muted, fontWeight = OpenMedium)
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-0.15).sp,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(I.ChevronRight, null, Modifier.size(17.dp), tint = Faint)
    }
}

@Composable
fun Ticket(s: Store, go: (String) -> Unit) {
    val route = s.route

    Box(Modifier.fillMaxWidth().openCard(Round)) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = if (smallScreen) 14.dp else 18.dp,
                        vertical = if (smallScreen) 10.dp else 14.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StationLabel(route.a, true, Modifier.weight(1f)) { go("a") }
                Box(
                    Modifier.size(40.dp)
                        .clip(CircleShape)
                        .background(Tile, CircleShape)
                        .border(1.dp, BorderStrong, CircleShape)
                        .clickable { s.configure(route.copy(a = route.b, b = route.a)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(I.SwapHoriz, "交换车站", tint = Ink, modifier = Modifier.size(20.dp))
                }
                StationLabel(route.b, false, Modifier.weight(1f)) { go("b") }
            }
            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp),
                thickness = 1.dp,
                color = Rule,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).clickable { go("vehicle") }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.background(SoftBlue, CircleShape)
                            .border(1.dp, Rule, CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(I.Train, null, Modifier.size(14.dp), tint = Ink)
                        Text(
                            if (s.planning) "查询中…"
                            else if (route.number.isEmpty()) "暂无直达" else route.number,
                            fontWeight = OpenSemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = Ink,
                            fontSize = 13.sp,
                        )
                        Icon(I.ExpandMore, "选择列车班次", Modifier.size(15.dp), tint = Muted)
                    }
                    if (route.track != null)
                        Text(
                            "  ·  " + route.length,
                            color = Muted,
                            fontSize = 12.sp,
                            fontWeight = OpenMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                }
                Row(
                    Modifier.clip(CircleShape)
                        .clickable { go("map") }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("沿途探索", fontSize = 13.sp, color = Ink, fontWeight = OpenMedium)
                    Icon(I.ChevronRight, null, Modifier.size(16.dp), tint = Muted)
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(6.dp).background(if (first) BrandBlue else AlertRed, CircleShape))
            Text(
                if (first) "出发" else "到达",
                fontSize = 12.sp,
                fontWeight = OpenMedium,
                color = Muted,
            )
            Text(
                st.code,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = OpenMedium,
                color = Faint,
            )
        }
        Text(
            st.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(13.sp, 22.sp),
            fontSize =
                when {
                    st.name.length > 5 -> 16.sp
                    st.name.length > 4 -> 19.sp
                    else -> 22.sp
                },
            fontWeight = OpenSemiBold,
            letterSpacing = (-0.4).sp,
            color = Ink,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            textAlign = if (first) TextAlign.Start else TextAlign.End,
        )
    }
}

@Composable
fun TimeChoice(s: Store, go: (String) -> Unit) {
    val m = s.minutes
    Column(
        Modifier.fillMaxWidth()
            .openCard(Round)
            .padding(horizontal = 14.dp, vertical = if (smallScreen) 9.dp else 13.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "专注时长",
                fontWeight = OpenSemiBold,
                fontSize = 15.sp,
                letterSpacing = (-0.2).sp,
                color = Ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(12.sp, 15.sp),
            )
            Row(
                Modifier.clip(CircleShape)
                    .background(SoftBlue, CircleShape)
                    .border(1.dp, Rule, CircleShape)
                    .clickable { go("discover") }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(I.Explore, null, Modifier.size(13.dp), tint = Ink)
                Text("按时长找站", color = Ink, fontSize = 12.sp, fontWeight = OpenMedium)
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.clip(CircleShape)
                    .clickable { go("time") }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (m == 0 && s.route.track == null) "按车次"
                    else if (m == 0) "${s.route.trainDuration/60000} 分钟"
                    else if (m in DURATION_PRESETS) "自定义" else "$m 分钟",
                    color = Muted,
                    fontSize = 13.sp,
                    fontWeight = OpenMedium,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
                Icon(I.ExpandMore, "设置时长", Modifier.size(16.dp), tint = Muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth()
                .clip(CircleShape)
                .background(SoftBlue, CircleShape)
                .border(1.dp, Rule, CircleShape)
                .padding(3.dp)
        ) {
            DURATION_PRESETS.forEach { minutes ->
                val selected = m == minutes
                val fill by
                    animateColorAsState(
                        if (selected) Ink else Color.Transparent,
                        label = "duration",
                    )
                Box(
                    Modifier.weight(1f)
                        .height(if (smallScreen) 34.dp else 38.dp)
                        .clip(CircleShape)
                        .background(fill, CircleShape)
                        .clickable { s.configure(m = minutes) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$minutes 分",
                        fontSize = 14.sp,
                        fontWeight = OpenMedium,
                        color = if (selected) OnInk else Muted,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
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
        OpenBadge(
            text = if (done) "已到站 · 获盖城市印章" else if (t.paused) "计时已暂停" else t.purpose.title + "专注中",
            tone =
                when {
                    done -> OpenBadgeTone.SUCCESS
                    t.paused -> OpenBadgeTone.WARNING
                    else -> OpenBadgeTone.NEUTRAL
                },
            icon =
                when {
                    done -> I.CheckCircle
                    t.paused -> I.PauseCircleOutline
                    else -> purposeIcon(t.purpose)
                },
        )
        if (done) {
            val stampDate =
                (t.creditDate ?: localDay(t.end)).format(FMT_STAMP_DATE)
            val spec = cityStampSpec(r.b.city, r.b.province)
            Spacer(Modifier.height(12.dp))
            CityStampView(
                city = r.b.city,
                province = r.b.province,
                stationCode = r.b.code,
                dateLabel = stampDate,
                size = if (smallScreen) 96.dp else 112.dp,
            )
            Text(
                "抵达 " + r.b.name,
                fontSize = 26.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-0.6).sp,
                color = Ink,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                spec.landmarkTitle,
                fontSize = 12.sp,
                color = Muted,
                fontWeight = OpenMedium,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
        } else {
            Text(
                clock(left),
                fontSize =
                    if (left >= 3600000) 44.sp else if (smallScreen) 48.sp else 58.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-1.6).sp,
                color = Ink,
                modifier =
                    Modifier.pointerInput(done) {
                            detectTapGestures(onDoubleTap = { if (!done) quiet() })
                        }
                        .padding(vertical = if (smallScreen) 6.dp else 10.dp),
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
        }
        Text(
            "${r.vehicle.title} ${r.number}  ·  ${span(t.duration)}  ·  ${(progress*100).toInt()}%",
            color = Muted,
            fontSize = 13.sp,
            fontWeight = OpenMedium,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.height(if (smallScreen) 10.dp else 20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                r.a.name,
                fontWeight = OpenSemiBold,
                fontSize = 14.sp,
                color = Ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                r.b.name,
                fontWeight = OpenSemiBold,
                fontSize = 14.sp,
                color = Ink,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
        }
        LinearProgressIndicator(
            progress = { progress.toFloat() },
            modifier =
                Modifier.fillMaxWidth()
                    .padding(vertical = if (smallScreen) 6.dp else 10.dp)
                    .height(5.dp)
                    .clip(CircleShape),
            color = if (done) Open.success else Ink,
            trackColor = SurfaceStrong,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(
            if (done)
                "今日已专注 ${stats.done} 分钟  ·  " +
                    if (stats.done >= stats.goal) "打卡成功" else "距目标还差 ${stats.goal-stats.done} 分钟"
            else "已行进 %.1f / %.1f km".format(progress * r.km, r.km),
            color = Muted,
            fontSize = 13.sp,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        if (done)
            TextButton({ go("history") }) {
                Text("查看车票与写随记  ›", color = Ink, fontWeight = OpenMedium, fontSize = 13.sp)
            }
        else if (t.pausedTotal > 0 || t.paused)
            Text(
                "暂停时间不计入专注",
                color = AlertRed,
                fontSize = 12.sp,
                fontWeight = OpenMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
    }
    Spacer(Modifier.height(if (smallScreen) 8.dp else 14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                { go("stop") },
                shape = CircleShape,
                border = BorderStroke(1.dp, BorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Tile, contentColor = AlertRed),
                modifier = Modifier.height(if (smallScreen) 46.dp else 50.dp),
            ) {
                Text("结束", color = AlertRed, fontSize = 15.sp, fontWeight = OpenMedium)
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

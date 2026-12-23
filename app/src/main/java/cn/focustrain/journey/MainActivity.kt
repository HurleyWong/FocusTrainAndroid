package cn.focustrain.journey

import android.os.*
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

val Pine = Color(0xFF116656)
val Ink = Color(0xFF183E35)
val Muted = Color(0xFF62786F)
val Paper = Color(0xFFF8F8F1)
val Mint = Color(0xFFE0EFE7)
val Rust = Color(0xFFB74926)
val Rule = Color(0xFFE3E8DF)
val I = Icons.Rounded
val Round = RoundedCornerShape(20.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0),
        )
        val store = Store.get(this)
        setContent {
            MaterialTheme(
                colorScheme =
                    lightColorScheme(
                        primary = Pine,
                        onSurface = Ink,
                        surface = Paper,
                        onBackground = Ink,
                        background = Paper,
                    )
            ) {
                Surface(Modifier.fillMaxSize()) { Home(store) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Store.get(this).sync()
    }
}

@Composable
fun Home(s: Store) {
    val context = LocalContext.current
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
        val win = (context as MainActivity).window
        if (t != null && !done && !t.paused)
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val go: (String) -> Unit = { page = it }
    val scroll = rememberScrollState()
    LaunchedEffect(t?.start, done) { scroll.scrollTo(0) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper).navigationBarsPadding()) {
        val hero =
            (maxHeight - 481.dp).coerceIn(
                260.dp,
                minOf(400.dp, maxWidth * .95f).coerceAtLeast(260.dp),
            )
        val area = maxHeight - hero + 24.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(hero)) {
                if (showMap)
                    Box(Modifier.fillMaxSize().background(Color(0xFFE4EDDA)).statusBarsPadding()) {
                        RouteMap(s, progress, false)
                    }
                else
                    Image(
                        painterResource(R.drawable.lake),
                        "湖畔列车",
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(.34f, 0f),
                    )
                Row(
                    Modifier.statusBarsPadding()
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 18.dp, top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (!showMap)
                        Column {
                            Text(
                                "专注列车",
                                color = Ink,
                                fontSize = 27.sp,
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
                    else Capsule("全屏地图", I.OpenInFull) { go("map") }
                    Box(
                        Modifier.size(44.dp)
                            .clip(CircleShape)
                            .background(Paper.copy(.92f))
                            .clickable { go("history") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            I.ConfirmationNumber,
                            "旅行票夹",
                            tint = Pine,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
                Box(Modifier.align(Alignment.BottomEnd).padding(bottom = 40.dp, end = 18.dp)) {
                    Capsule(if (showMap) "看风景" else "路线图", if (showMap) I.Landscape else I.Map) {
                        showMap = !showMap
                    }
                }
            }
            Column(
                Modifier.offset(y = (-24).dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Paper),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 570.dp)
                        .fillMaxWidth()
                        .heightIn(min = area - 10.dp)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (t == null) {
                        Ticket(s, go)
                        Spacer(Modifier.height(18.dp))
                        TimeChoice(s, go)
                        Spacer(Modifier.height(18.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Option(
                                "列车班次",
                                if (s.planning) "查询中…" else s.route.number.ifEmpty { "无直达" },
                                I.Train,
                                Modifier.weight(1f),
                            ) {
                                go("vehicle")
                            }
                            Option("环境音", s.sound.title, soundIcon(s.sound), Modifier.weight(1f)) {
                                go("sound")
                            }
                        }
                        Spacer(Modifier.height(22.dp))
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
                            s.start()
                            if (
                                Build.VERSION.SDK_INT >= 33 &&
                                    !s.notifications.areNotificationsEnabled()
                            )
                                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        Session(s, t, left, progress, go)
                    }
                }
            }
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
        modifier = modifier.fillMaxWidth().height(58.dp),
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
            .height(76.dp)
            .clip(Round)
            .background(Color.White)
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
    Box(
        Modifier.fillMaxWidth()
            .shadow(3.dp, Round, ambientColor = Pine, spotColor = Pine)
            .clip(Round)
            .background(Color.White)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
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
                        Color(0xFFD3DDD4),
                        androidx.compose.ui.geometry.Offset.Zero,
                        androidx.compose.ui.geometry.Offset(size.width, 0f),
                        1.dp.toPx(),
                        pathEffect =
                            PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                    )
                    for (x in listOf(0f, size.width)) drawCircle(
                        Paper,
                        9.dp.toPx(),
                        androidx.compose.ui.geometry.Offset(x, 0f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .clickable { go("map") }
                    .padding(horizontal = 20.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(I.Route, null, Modifier.size(18.dp), tint = Pine)
                Text(
                    when {
                        s.planning -> "  规划路线中…"
                        route.train == null -> "  暂无直达车次"
                        route.track == null -> "  暂无连通轨迹"
                        else -> "  ${route.vehicle.title}   ·   ${route.length}"
                    },
                    fontSize = 14.sp,
                    color = Muted,
                    modifier = Modifier.weight(1f),
                )
                Text("沿途探索", fontSize = 13.sp, color = Pine, fontWeight = FontWeight.SemiBold)
                Icon(I.ChevronRight, null, Modifier.size(17.dp), tint = Pine)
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
            )
            Text(
                if (m == 0 && s.route.track == null) "按车次"
                else if (m == 0) "按车次 · " + span(s.route.trainDuration)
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
                Row(
                    Modifier.weight(1f)
                        .height(55.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (selected) Mint else Color.White)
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
                        color = if (selected) Pine else Ink,
                    )
                    Text(" 分", fontSize = 12.sp, color = if (selected) Pine else Muted)
                }
            }
        }
    }
}

@Composable
fun Session(s: Store, t: Journey, left: Long, progress: Double, go: (String) -> Unit) {
    val done = left == 0L
    val r = t.route
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (done) "已到站" else if (t.paused) "已暂停" else "专注中",
            fontWeight = FontWeight.Bold,
            color = Pine,
            fontSize = 17.sp,
        )
        Text(
            if (done) "抵达 " + r.b.name else clock(left),
            fontSize = if (done) 32.sp else if (left >= 3600000) 44.sp else 62.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 10.dp),
            textAlign = TextAlign.Center,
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
        Text("已行进 %.1f / %.1f km".format(progress * r.km, r.km), color = Muted, fontSize = 14.sp)
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Option("路线图", "沿途探索", I.Map, Modifier.weight(1f)) { go("map") }
        if (done)
            Option("纪念车票", "保存图片", I.PhotoCamera, Modifier.weight(1f)) { saveTicket(s.app, t) }
        else Option("环境音", s.sound.title, soundIcon(s.sound), Modifier.weight(1f)) { go("sound") }
    }
    Spacer(Modifier.height(20.dp))
    if (done) Primary("新的旅程", I.Add) { s.reset() }
    else
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton({ go("stop") }, shape = Round, modifier = Modifier.height(58.dp)) {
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

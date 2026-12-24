package cn.focustrain.journey

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Wallet(
    s: Store,
    stats: Progress,
    depart: () -> Unit,
    go: (String) -> Unit,
    root: Boolean = true,
) {
    var returned by rememberSaveable { mutableStateOf(false) }
    var noteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val rows = if (returned) s.history.filter { it.cancelled } else stats.arrived
    val context = LocalContext.current
    val paper = Paper
    val rule = Rule
    val entry = rows.find { it.start == noteId }
    if (entry != null) {
        var note by rememberSaveable(entry.start) { mutableStateOf(entry.note) }
        AlertDialog(
            { noteId = null },
            title = { Text("旅途随记") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        entry.route.label + "  ·  " + entry.purpose.title,
                        fontSize = 14.sp,
                        color = Muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        note,
                        { if (it.length <= 200) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = Round,
                        placeholder = { Text("这趟旅程里，你做了什么？") },
                        supportingText = { Text("${note.length} / 200") },
                    )
                }
            },
            confirmButton = {
                TextButton({
                    s.annotate(entry.start, note)
                    noteId = null
                }) {
                    Text("保存")
                }
            },
            dismissButton = { TextButton({ noteId = null }) { Text("取消") } },
        )
    }
    Box(
        Modifier.fillMaxSize()
            .background(Paper)
            .then(if (root) Modifier.statusBarsPadding() else Modifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize().padding(horizontal = 18.dp)) {
            if (root) {
                Spacer(Modifier.height(10.dp))
                Header("旅行票夹", "MY TICKETS", go)
            }
            Row(
                Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectPill("到站  ${stats.arrived.size}", !returned) { returned = false }
                SelectPill("退票  ${s.history.size-stats.arrived.size}", returned) { returned = true }
            }
            if (rows.isEmpty())
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                    ) {
                        Box(
                            Modifier.size(90.dp).background(Mint, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                I.ConfirmationNumber,
                                null,
                                Modifier.size(42.dp).rotate(-12f),
                                tint = Pine,
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            if (returned) "暂时没有退票" else "第一张车票，等你到站",
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (returned) "提前结束的行程会保存在这里，不计入专注统计。" else "每完成一次专注，都会得到一张可以保存的纪念票。",
                            color = Muted,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(depart) { Text(if (s.active == null) "去规划旅程" else "返回旅程") }
                    }
                }
            else
                key(returned) {
                    LazyColumn(
                        Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(rows, key = { it.start }) { t ->
                            val r = t.route
                            val status =
                                when {
                                    t.cancelled -> "已退票"
                                    t.delay > 0 -> "晚点抵达"
                                    else -> "准时到站"
                                }
                            Column(Modifier.fillMaxWidth().clip(Round).background(Tile)) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(if (returned) Rule.copy(.6f) else Mint)
                                        .padding(16.dp, 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(I.Train, null, Modifier.size(19.dp), tint = Pine)
                                    Text(
                                        "  " +
                                            r.number.ifBlank { "历史旅程" } +
                                            "   ·   " +
                                            t.purpose.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Pine,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        status,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (t.cancelled || t.delay > 0) Rust else Pine,
                                    )
                                }
                                Row(
                                    Modifier.padding(17.dp, 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        r.a.name,
                                        Modifier.weight(1f),
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(Icons.AutoMirrored.Rounded.TrendingFlat, null, tint = Pine)
                                    Text(
                                        r.b.name,
                                        Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(Modifier.padding(horizontal = 17.dp)) {
                                    Text(
                                        if (returned)
                                            "已专注 " +
                                                clock(t.elapsed) +
                                                "  /  计划 " +
                                                span(t.duration)
                                        else span(t.duration) + "  ·  " + r.length,
                                        color = Ink,
                                        fontSize = 14.sp,
                                    )
                                    Text(
                                        date(t) +
                                            (if (t.delay > 0) "   ·   暂停 " + clock(t.delay)
                                            else ""),
                                        color = Muted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 3.dp, bottom = 12.dp),
                                    )
                                    if (t.note.isNotBlank())
                                        Text(
                                            t.note,
                                            fontSize = 14.sp,
                                            color = Ink,
                                            modifier =
                                                Modifier.fillMaxWidth()
                                                    .padding(bottom = 12.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Paper)
                                                    .padding(12.dp),
                                        )
                                }
                                Canvas(Modifier.fillMaxWidth().height(9.dp)) {
                                    drawLine(
                                        rule,
                                        androidx.compose.ui.geometry.Offset(0f, center.y),
                                        androidx.compose.ui.geometry.Offset(size.width, center.y),
                                        1.dp.toPx(),
                                        pathEffect =
                                            PathEffect.dashPathEffect(
                                                floatArrayOf(5.dp.toPx(), 4.dp.toPx())
                                            ),
                                    )
                                    for (x in listOf(0f, size.width)) drawCircle(
                                        paper,
                                        8.dp.toPx(),
                                        androidx.compose.ui.geometry.Offset(x, center.y),
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                ) {
                                    TextButton({ noteId = t.start }) {
                                        Text(if (t.note.isBlank()) "写随记" else "编辑随记")
                                    }
                                    if (!returned)
                                        TextButton({ saveTicket(context, t) }) { Text("保存车票") }
                                    if (s.active == null)
                                        TextButton({
                                            s.choosePurpose(t.purpose)
                                            s.configure(
                                                r,
                                                if (t.duration == r.trainDuration) 0
                                                else (t.duration / 60000).toInt().coerceIn(1, 720),
                                            )
                                            depart()
                                        }) {
                                            Text("再走一次")
                                        }
                                }
                            }
                        }
                    }
                }
        }
    }
}

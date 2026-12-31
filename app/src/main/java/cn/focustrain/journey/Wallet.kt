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

@Composable
fun Wallet(s: Store, stats: Progress, depart: () -> Unit) {
    var returned by rememberSaveable { mutableStateOf(false) }
    var noteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val rows =
        remember(returned, s.history, stats) {
            if (returned) s.history.filter { it.cancelled } else stats.arrived
        }
    val context = LocalContext.current
    val paper = Paper
    val rule = Rule
    val entry = rows.find { it.start == noteId }
    if (entry != null) {
        var note by rememberSaveable(entry.start) { mutableStateOf(entry.note) }
        AlertDialog(
            onDismissRequest = { noteId = null },
            containerColor = Tile,
            shape = Round,
            title = {
                Text(
                    "旅途随记",
                    fontSize = 18.sp,
                    fontWeight = OpenSemiBold,
                    letterSpacing = (-0.3).sp,
                )
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        entry.route.label + "  ·  " + entry.purpose.title,
                        fontSize = 13.sp,
                        color = Muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        note,
                        { if (it.length <= 200) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RadiusLg,
                        placeholder = { Text("这趟旅程里，你做了什么？", color = Faint) },
                        supportingText = { Text("${note.length} / 200", color = Muted) },
                    )
                }
            },
            confirmButton = {
                TextButton({
                    s.annotate(entry.start, note)
                    noteId = null
                }) {
                    Text("保存", color = Ink, fontWeight = OpenSemiBold)
                }
            },
            dismissButton = {
                TextButton({ noteId = null }) { Text("取消", color = Muted) }
            },
        )
    }
    Box(Modifier.fillMaxSize().background(Paper), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            Row(
                Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectPill("到站  ${stats.arrived.size}", !returned) { returned = false }
                SelectPill("退票  ${s.history.size - stats.arrived.size}", returned) { returned = true }
            }
            if (rows.isEmpty())
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                    ) {
                        Box(
                            Modifier.size(84.dp)
                                .background(Open.surface, CircleShape)
                                .border(1.dp, Rule, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                I.ConfirmationNumber,
                                null,
                                Modifier.size(36.dp).rotate(-10f),
                                tint = Ink,
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            if (returned) "暂时没有退票" else "第一张车票，等你到站",
                            fontWeight = OpenSemiBold,
                            letterSpacing = (-0.3).sp,
                            fontSize = 19.sp,
                            color = Ink,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (returned) "提前结束的行程会保存在这里，不计入专注统计。"
                            else "每完成一次专注，都会得到一张盖有专属城市印章的纪念票。",
                            color = Muted,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = depart,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = OnInk),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        ) {
                            Text(
                                if (s.active == null) "去规划旅程" else "返回旅程",
                                fontWeight = OpenMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            else
                key(returned) {
                    LazyColumn(
                        Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(rows, key = { it.start }) { t ->
                            val r = t.route
                            val status =
                                when {
                                    t.cancelled -> "已退票"
                                    t.delay > 0 -> "晚点抵达"
                                    else -> "准时到站"
                                }
                            val tone =
                                when {
                                    t.cancelled -> OpenBadgeTone.DANGER
                                    t.delay > 0 -> OpenBadgeTone.WARNING
                                    else -> OpenBadgeTone.SUCCESS
                                }
                            val stampDate =
                                (t.creditDate ?: localDay(t.end)).format(FMT_STAMP_DATE)
                            Column(Modifier.fillMaxWidth().openCard(Round)) {
                                // Clean OpenUI ticket header strip
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(Open.surface)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(I.Train, null, Modifier.size(16.dp), tint = Ink)
                                    Text(
                                        "  " + r.number.ifBlank { "历史旅程" },
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = OpenSemiBold,
                                        color = Ink,
                                    )
                                    Text(
                                        "  ·  " + t.purpose.title,
                                        fontSize = 13.sp,
                                        fontWeight = OpenMedium,
                                        color = Muted,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OpenBadge(status, tone)
                                }
                                HorizontalDivider(thickness = 1.dp, color = Rule)
                                // Route stations row
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            r.a.code,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Faint,
                                            fontWeight = OpenMedium,
                                        )
                                        Text(
                                            r.a.name,
                                            fontSize = 20.sp,
                                            fontWeight = OpenSemiBold,
                                            letterSpacing = (-0.4).sp,
                                            color = Ink,
                                        )
                                    }
                                    Box(
                                        Modifier.padding(horizontal = 8.dp)
                                            .size(30.dp)
                                            .background(Open.surface, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.TrendingFlat,
                                            null,
                                            Modifier.size(18.dp),
                                            tint = Muted,
                                        )
                                    }
                                    Column(
                                        Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End,
                                    ) {
                                        Text(
                                            r.b.code,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Faint,
                                            fontWeight = OpenMedium,
                                        )
                                        Text(
                                            r.b.name,
                                            textAlign = TextAlign.End,
                                            fontSize = 20.sp,
                                            fontWeight = OpenSemiBold,
                                            letterSpacing = (-0.4).sp,
                                            color = Ink,
                                        )
                                    }
                                }
                                // Metadata + miniature bespoke city stamp for arrived tickets
                                Row(
                                    Modifier.fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (returned)
                                                "已专注 " +
                                                    clock(t.elapsed) +
                                                    "  /  计划 " +
                                                    span(t.duration)
                                            else span(t.duration) + "  ·  " + r.length,
                                            color = Ink,
                                            fontSize = 13.sp,
                                            fontWeight = OpenMedium,
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                        )
                                        Text(
                                            date(t) +
                                                (if (t.delay > 0) "  ·  暂停 " + clock(t.delay)
                                                else ""),
                                            color = Muted,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 3.dp),
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                    if (!returned) {
                                        CityStampView(
                                            city = r.b.city,
                                            province = r.b.province,
                                            stationCode = r.b.code,
                                            dateLabel = stampDate,
                                            size = 62.dp,
                                            compact = true,
                                        )
                                    }
                                }
                                if (t.note.isNotBlank())
                                    Text(
                                        t.note,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = Ink,
                                        modifier =
                                            Modifier.fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                                .clip(RadiusLg)
                                                .background(Open.surface, RadiusLg)
                                                .border(1.dp, Rule, RadiusLg)
                                                .padding(12.dp),
                                    )
                                // Ticket tear perforation line (cached dash PathEffect)
                                Spacer(
                                    Modifier.fillMaxWidth().height(12.dp).drawWithCache {
                                        val pad = 10.dp.toPx()
                                        val strokePx = 1.dp.toPx()
                                        val notchR = 7.dp.toPx()
                                        val dash =
                                            PathEffect.dashPathEffect(
                                                floatArrayOf(5.dp.toPx(), 4.dp.toPx())
                                            )
                                        val ringStroke =
                                            androidx.compose.ui.graphics.drawscope.Stroke(strokePx)
                                        onDrawBehind {
                                            val cy = size.height / 2f
                                            drawLine(
                                                rule,
                                                androidx.compose.ui.geometry.Offset(pad, cy),
                                                androidx.compose.ui.geometry.Offset(size.width - pad, cy),
                                                strokePx,
                                                pathEffect = dash,
                                            )
                                            val leftCenter = androidx.compose.ui.geometry.Offset(0f, cy)
                                            val rightCenter = androidx.compose.ui.geometry.Offset(size.width, cy)
                                            drawCircle(paper, notchR, leftCenter)
                                            drawCircle(rule, notchR, leftCenter, style = ringStroke)
                                            drawCircle(paper, notchR, rightCenter)
                                            drawCircle(rule, notchR, rightCenter, style = ringStroke)
                                        }
                                    }
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                ) {
                                    TextButton({ noteId = t.start }) {
                                        Text(
                                            if (t.note.isBlank()) "写随记" else "编辑随记",
                                            color = Ink,
                                            fontSize = 13.sp,
                                            fontWeight = OpenMedium,
                                        )
                                    }
                                    if (!returned)
                                        TextButton({ saveTicket(context, t) }) {
                                            Text(
                                                "保存车票",
                                                color = Ink,
                                                fontSize = 13.sp,
                                                fontWeight = OpenMedium,
                                            )
                                        }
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
                                            Text(
                                                "再走一次",
                                                color = Ink,
                                                fontSize = 13.sp,
                                                fontWeight = OpenMedium,
                                            )
                                        }
                                }
                            }
                        }
                    }
                }
        }
    }
}

package cn.focustrain.journey

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

internal val Blue = Color(0xFF279BEA)
internal val Violet = Color(0xFF8665DF)
internal val Coral = Color(0xFFE95A68)
internal val Teal = Color(0xFF23B897)
internal val Gold = Color(0xFFF29B39)
private val colors = listOf(Blue, Teal, Violet, Gold, Coral)

@Composable
fun Toolbar(
    title: String,
    subtitle: String = "",
    back: (() -> Unit)? = null,
    onTitle: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .background(Tile)
            .statusBarsPadding()
            .heightIn(min = if (smallScreen) 54.dp else 62.dp)
            .padding(start = if (back == null) 16.dp else 4.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) IconButton(back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回") }
        Row(
            Modifier.weight(1f)
                .then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier)
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (subtitle.isNotEmpty()) {
                Box(
                    Modifier.size(40.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF56C1FA), Color(0xFF1483D2))),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(I.Train, null, tint = Color.White)
                }
            }
            Column(
                Modifier.padding(start = if (back != null || subtitle.isNotEmpty()) 12.dp else 0.dp)
            ) {
                Text(
                    title,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty())
                    Text(
                        subtitle,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
            }
        }
        actions()
    }
}

@Composable
fun Deck(index: Int, go: (Int) -> Unit) {
    val tabs = listOf("出发", "足迹", "票夹", "设置")
    val icons =
        listOf(
            Icons.Outlined.Train,
            Icons.Outlined.Insights,
            Icons.Outlined.ConfirmationNumber,
            Icons.Outlined.Settings,
        )
    val active = listOf(I.Train, I.Insights, I.ConfirmationNumber, I.Settings)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 510.dp)
                .fillMaxWidth()
                .shadow(5.dp, CircleShape)
                .background(Tile, CircleShape)
                .padding(4.dp)
                .height(if (smallScreen) 50.dp else 56.dp)
        ) {
            val slot = maxWidth / tabs.size
            val x by animateDpAsState(slot * index, label = "tab")
            Box(
                Modifier.offset { IntOffset(x.roundToPx(), 0) }
                    .width(slot)
                    .fillMaxHeight()
                    .background(SoftBlue, CircleShape)
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                tabs.forEachIndexed { i, title ->
                    val chosen = i == index
                    val tint by
                        animateColorAsState(if (chosen) Accent else Muted, label = "tab color")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(
                            chosen,
                            role = Role.Tab,
                        ) {
                            go(i)
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            if (chosen) active[i] else icons[i],
                            null,
                            Modifier.size(25.dp),
                            tint = tint,
                        )
                        Text(
                            title,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = tint,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(Round).background(Tile), content = content)
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        color = Accent,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 8.dp),
    )
}

@Composable
fun Separator() =
    HorizontalDivider(Modifier.padding(start = 60.dp), thickness = Dp.Hairline, color = Rule)

@Composable
fun ActionCell(
    title: String,
    icon: ImageVector,
    tint: Color,
    value: String = "",
    chosen: Boolean? = null,
    tap: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (chosen == null) Modifier.clickable(onClick = tap)
                else Modifier.selectable(chosen, role = Role.RadioButton, onClick = tap)
            )
            .heightIn(min = if (smallScreen) 48.dp else 54.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).background(tint, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(21.dp), tint = Color.White)
        }
        Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(horizontal = 13.dp))
        if (value.isNotEmpty()) Text(value, color = Muted, fontSize = 15.sp)
        if (chosen == null)
            Icon(I.ChevronRight, null, Modifier.size(21.dp), tint = Muted.copy(alpha = .65f))
        else RadioButton(chosen, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideSheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tile,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Rule) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)
        ) {
            Text(
                title,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
            )
            content()
        }
    }
}

@Composable
fun CityCell(
    city: City,
    role: String,
    stations: List<String>,
    first: Boolean,
    last: Boolean,
    tap: () -> Unit,
) {
    val top = if (first) 17.dp else 0.dp
    val bottom = if (last) 17.dp else 0.dp
    val tone = colors[city.name.hashCode().mod(colors.size)]
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(Tile)
            .clickable(onClick = tap)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp)
                .background(
                    Brush.verticalGradient(listOf(lerp(tone, Color.White, .3f), tone)),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                city.name.take(1),
                fontSize = 21.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(city.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(role + " · " + stations.joinToString("、"), fontSize = 14.sp, color = Muted)
        }
        Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            "小红书搜索" + city.keyword,
            Modifier.size(19.dp),
            tint = Accent,
        )
    }
}

@Composable
fun SearchBox(query: String, hint: String, change: (String) -> Unit) {
    BasicTextField(
        query,
        change,
        Modifier.fillMaxWidth().background(Tile, CircleShape),
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 16.sp),
        cursorBrush = SolidColor(Accent),
        decorationBox = { inner ->
            Row(
                Modifier.heightIn(min = 48.dp).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(I.Search, null, tint = Muted)
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (query.isEmpty())
                        Text(
                            hint,
                            fontSize = 14.sp,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    inner()
                }
                if (query.isNotEmpty())
                    IconButton({ change("") }) { Icon(I.Cancel, "清空", tint = Muted) }
            }
        },
    )
}

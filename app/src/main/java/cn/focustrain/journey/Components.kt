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

internal val Blue = Color(0xFF0285FF)
internal val Violet = Color(0xFF7C3AED)
internal val Coral = Color(0xFFDC2626)
internal val Teal = Color(0xFF0D9488)
internal val Gold = Color(0xFFD97706)

enum class OpenBadgeTone {
    NEUTRAL,
    INFO,
    SUCCESS,
    WARNING,
    DANGER,
    PURPLE,
    PINK,
}

/** OpenUI pill badge: crisp 12sp weight-560 ink on subtle soft semantic tint. */
@Composable
fun OpenBadge(
    text: String,
    tone: OpenBadgeTone = OpenBadgeTone.NEUTRAL,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val t = Open
    val (fg, bg) =
        when (tone) {
            OpenBadgeTone.NEUTRAL -> t.ink to t.surface
            OpenBadgeTone.INFO -> t.brand to t.brandSoft
            OpenBadgeTone.SUCCESS -> t.success to t.successSoft
            OpenBadgeTone.WARNING -> t.warning to t.warningSoft
            OpenBadgeTone.DANGER -> t.danger to t.dangerSoft
            OpenBadgeTone.PURPLE -> t.purple to t.purpleSoft
            OpenBadgeTone.PINK -> t.pink to t.pinkSoft
        }
    Row(
        modifier
            .background(bg, CircleShape)
            .defaultMinSize(minHeight = 24.dp)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(13.dp), tint = fg)
        Text(
            text,
            color = fg,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = OpenMedium,
            letterSpacing = (-0.12).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
fun Toolbar(
    title: String,
    subtitle: String = "",
    back: (() -> Unit)? = null,
    onTitle: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().background(Tile)) {
        Row(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = if (smallScreen) 52.dp else 58.dp)
                .padding(start = if (back == null) 16.dp else 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (back != null)
                IconButton(back) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = Ink)
                }
            Row(
                Modifier.weight(1f)
                    .then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (subtitle.isNotEmpty()) {
                    Box(
                        Modifier.size(36.dp).background(Ink, RadiusMd),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(I.Train, null, Modifier.size(20.dp), tint = OnInk)
                    }
                }
                Column(
                    Modifier.padding(start = if (back != null || subtitle.isNotEmpty()) 11.dp else 0.dp)
                ) {
                    Text(
                        title,
                        fontSize = 19.sp,
                        lineHeight = 23.sp,
                        fontWeight = OpenSemiBold,
                        letterSpacing = (-0.4).sp,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotEmpty())
                        Text(
                            subtitle,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = OpenMedium,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        )
                }
            }
            actions()
        }
        HorizontalDivider(thickness = 1.dp, color = Rule)
    }
}

@Composable
fun Deck(index: Int, updateBadge: Boolean = false, go: (Int) -> Unit) {
    val tabs = listOf("出发", "足迹", "票夹", "设置")
    val icons =
        listOf(
            Icons.Outlined.Train,
            Icons.Outlined.Insights,
            Icons.Outlined.ConfirmationNumber,
            Icons.Outlined.Settings,
        )
    val active = listOf(I.Train, I.Insights, I.ConfirmationNumber, I.Settings)
    val t = Open
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 510.dp)
                .fillMaxWidth()
                .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(0.08f), spotColor = Color.Black.copy(0.10f))
                .background(t.canvas, CircleShape)
                .border(1.dp, t.borderStrong, CircleShape)
                .padding(4.dp)
                .height(if (smallScreen) 48.dp else 54.dp)
        ) {
            val slot = maxWidth / tabs.size
            val x by animateDpAsState(slot * index, label = "tab")
            Box(
                Modifier.offset { IntOffset(x.roundToPx(), 0) }
                    .width(slot)
                    .fillMaxHeight()
                    .background(t.surfaceStrong, CircleShape)
                    .border(1.dp, t.border, CircleShape)
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                tabs.forEachIndexed { i, title ->
                    val chosen = i == index
                    val tint by
                        animateColorAsState(if (chosen) t.ink else t.muted, label = "tab color")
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
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                if (chosen) active[i] else icons[i],
                                null,
                                Modifier.size(21.dp),
                                tint = tint,
                            )
                            if (i == 3 && updateBadge) {
                                Box(
                                    Modifier.offset(x = 3.dp, y = (-1).dp)
                                        .size(7.dp)
                                        .background(t.brand, CircleShape)
                                        .border(1.dp, t.canvas, CircleShape)
                                )
                            }
                        }
                        Text(
                            title,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = tint,
                            fontWeight = if (chosen) OpenSemiBold else OpenMedium,
                            letterSpacing = (-0.1).sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().openCard(Round), content = content)
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        color = Muted,
        fontSize = 12.sp,
        fontWeight = OpenMedium,
        letterSpacing = 0.35.sp,
        modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun Separator() =
    HorizontalDivider(Modifier.padding(start = 58.dp), thickness = 1.dp, color = Rule)

@Composable
fun ActionCell(
    title: String,
    icon: ImageVector,
    tint: Color,
    value: String = "",
    chosen: Boolean? = null,
    badgeTone: OpenBadgeTone? = null,
    subtitle: String = "",
    tap: () -> Unit,
) {
    val night = LocalNight.current
    val softBg = tint.copy(alpha = if (night) 0.20f else 0.12f)
    val iconTint = if (night) lerp(tint, Color.White, 0.28f) else tint
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (chosen == null) Modifier.clickable(onClick = tap)
                else Modifier.selectable(chosen, role = Role.RadioButton, onClick = tap)
            )
            .heightIn(min = if (subtitle.isNotEmpty()) 58.dp else if (smallScreen) 48.dp else 54.dp)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).background(softBg, RadiusMd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = iconTint)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = OpenMedium,
                letterSpacing = (-0.15).sp,
                color = Ink,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (value.isNotEmpty()) {
            if (badgeTone != null) {
                OpenBadge(value, badgeTone, modifier = Modifier.padding(end = 4.dp))
            } else {
                Text(
                    value,
                    color = Muted,
                    fontSize = 14.sp,
                    fontWeight = OpenNormal,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
        if (chosen == null)
            Icon(I.ChevronRight, null, Modifier.size(19.dp), tint = Faint)
        else OpenRadioDot(chosen)
    }
}

@Composable
private fun OpenRadioDot(selected: Boolean) {
    Box(
        Modifier.size(20.dp)
            .border(
                width = if (selected) 6.dp else 1.5.dp,
                color = if (selected) Ink else BorderStrong,
                shape = CircleShape,
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideSheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tile,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderStrong, width = 36.dp) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 22.dp)
        ) {
            Text(
                title,
                fontSize = 19.sp,
                fontWeight = OpenSemiBold,
                letterSpacing = (-0.35).sp,
                color = Ink,
                modifier = Modifier.padding(horizontal = 18.dp).padding(bottom = 8.dp),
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
    val night = LocalNight.current
    val spec = cityStampSpec(city.name)
    val stampColor = spec.ink.color(night)
    val top = if (first) 16.dp else 0.dp
    val bottom = if (last) 16.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Tile, shape)
            .border(1.dp, Rule, shape)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClick = tap)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp)
                    .background(stampColor.copy(alpha = if (night) 0.20f else 0.10f), CircleShape)
                    .border(1.dp, stampColor.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    city.name.take(1),
                    fontSize = 17.sp,
                    color = stampColor,
                    fontWeight = OpenSemiBold,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        city.name,
                        fontSize = 15.sp,
                        fontWeight = OpenSemiBold,
                        letterSpacing = (-0.2).sp,
                        color = Ink,
                    )
                    Text(
                        spec.epithet,
                        fontSize = 11.sp,
                        fontWeight = OpenMedium,
                        color = stampColor,
                        modifier =
                            Modifier.background(
                                    stampColor.copy(alpha = if (night) 0.18f else 0.10f),
                                    CircleShape,
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                Text(
                    role + " · " + stations.joinToString("、"),
                    fontSize = 13.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                "小红书搜索" + city.keyword,
                Modifier.size(17.dp),
                tint = Muted,
            )
        }
    }
}

@Composable
fun SearchBox(query: String, hint: String, change: (String) -> Unit) {
    BasicTextField(
        query,
        change,
        Modifier.fillMaxWidth()
            .background(Tile, CircleShape)
            .border(1.dp, BorderStrong, CircleShape),
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 15.sp),
        cursorBrush = SolidColor(Ink),
        decorationBox = { inner ->
            Row(
                Modifier.heightIn(min = 44.dp).padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(I.Search, null, Modifier.size(19.dp), tint = Muted)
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
                    IconButton({ change("") }) {
                        Icon(I.Cancel, "清空", Modifier.size(18.dp), tint = Muted)
                    }
            }
        },
    )
}

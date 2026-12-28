package cn.focustrain.journey

import android.content.*
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import java.time.LocalDate
import java.time.ZoneId

private fun Context.launchLink(uri: Uri, pkg: String? = null): Boolean {
    return try {
        startActivity(
            Intent(Intent.ACTION_VIEW, uri).apply {
                if (pkg != null) setPackage(pkg)
                if (this@launchLink !is android.app.Activity)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private fun Context.copyLink(uri: Uri) {
    getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("链接", uri.toString()))
    Toast.makeText(this, "已复制链接", Toast.LENGTH_SHORT).show()
}

private fun Context.openWeb(uri: Uri) {
    if (!launchLink(uri)) copyLink(uri)
}

fun Context.checkTrain(r: Route) {
    val day = LocalDate.now(ZoneId.of("Asia/Shanghai"))
    openWeb(
        "https://kyfw.12306.cn/otn/leftTicket/init"
            .toUri()
            .buildUpon()
            .appendQueryParameter("linktypeid", "dc")
            .appendQueryParameter("fs", r.a.name + "," + r.a.code)
            .appendQueryParameter("ts", r.b.name + "," + r.b.code)
            .appendQueryParameter("date", day.toString())
            .appendQueryParameter("flag", "N,N,Y")
            .build()
    )
}

fun Context.openCity(city: City): Boolean {
    val deep =
        "xhsdiscover://search/result"
            .toUri()
            .buildUpon()
            .appendQueryParameter("keyword", city.keyword)
            .appendQueryParameter("target_search", "notes")
            .appendQueryParameter("source", "deeplink")
            .build()
    return launchLink(deep, "com.xingin.xhs")
}

@Composable
fun CityLinks(city: City, close: () -> Unit) {
    val context = LocalContext.current
    val web =
        "https://www.xiaohongshu.com/search_result"
            .toUri()
            .buildUpon()
            .appendQueryParameter("keyword", city.keyword)
            .appendQueryParameter("source", "web_search_result_notes")
            .build()
    val search =
        "https://www.baidu.com/s"
            .toUri()
            .buildUpon()
            .appendQueryParameter("wd", city.keyword)
            .build()
    SlideSheet(city.name + " · 城市探索", close) {
        Text(
            "搜索「${city.keyword}」，小红书网页版可能需要登录。",
            color = Muted,
            fontSize = 13.sp,
            modifier = androidx.compose.ui.Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
        ActionCell("打开小红书网页版", I.OpenInBrowser, Open.danger) { context.openWeb(web) }
        ActionCell("搜索城市攻略", I.TravelExplore, Open.brand) { context.openWeb(search) }
        ActionCell("复制小红书链接", I.ContentCopy, Open.purple) {
            context.copyLink(web)
            close()
        }
    }
}

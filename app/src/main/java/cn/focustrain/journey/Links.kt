package cn.focustrain.journey

import android.content.*
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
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

private fun keyword(name: String) = name.removeSuffix("站") + "站 旅行"

fun Context.openStation(name: String): Boolean {
    val deep =
        "xhsdiscover://search/result"
            .toUri()
            .buildUpon()
            .appendQueryParameter("keyword", keyword(name))
            .appendQueryParameter("target_search", "notes")
            .appendQueryParameter("source", "deeplink")
            .build()
    return launchLink(deep, "com.xingin.xhs")
}

@Composable
fun StationLinks(name: String, close: () -> Unit) {
    val context = LocalContext.current
    val web =
        "https://www.xiaohongshu.com/search_result"
            .toUri()
            .buildUpon()
            .appendQueryParameter("keyword", keyword(name))
            .appendQueryParameter("source", "web_search_result_notes")
            .build()
    val search =
        "https://www.baidu.com/s"
            .toUri()
            .buildUpon()
            .appendQueryParameter("wd", keyword(name))
            .build()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(name.removeSuffix("站") + "站") },
        text = {
            Column {
                Text("选择探索方式。小红书网页可能需要登录。", color = Muted)
                TextButton({ context.openWeb(web) }) { Text("打开小红书网页版") }
                TextButton({ context.openWeb(search) }) { Text("搜索车站和周边") }
                TextButton({ context.copyLink(web) }) { Text("复制小红书链接") }
            }
        },
        confirmButton = { TextButton(close) { Text("关闭") } },
    )
}

package cn.focustrain.journey

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.net.toUri
import kotlinx.coroutines.launch

private fun sizeLabel(value: Long) =
    if (value in 1..1048575) "${(value+1023)/1024} KB" else "%.1f MB".format(value / 1048576.0)

private fun rateLabel(value: Long) =
    if (value >= 1048576) sizeLabel(value) + "/s" else "${value/1024} KB/s"

@Composable
internal fun UpdatePanel(updates: AppUpdates) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val r = updates.release
    val state = updates.state
    val ready = state == UpdateState.READY
    val busy = state == UpdateState.VERIFYING
    val checking = state == UpdateState.CHECKING
    val active = updates.active
    val manager = context.packageManager
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val installer =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (manager.canRequestPackageInstalls()) scope.launch { updates.install(context) }
            else Toast.makeText(context, "尚未允许安装，可稍后重试。", Toast.LENGTH_SHORT).show()
        }
    val status =
        when (state) {
            UpdateState.IDLE -> "专注列车"
            UpdateState.CHECKING -> "正在检查更新"
            UpdateState.AVAILABLE -> "发现新版本"
            UpdateState.WAITING -> "正在准备下载"
            UpdateState.DOWNLOADING ->
                if (updates.percent == 100) "正在校验安装包" else "正在下载  ${updates.percent}%"
            UpdateState.ERROR -> if (r != null) "下载未完成" else "检查更新失败"
            UpdateState.PAUSED -> "下载已暂停"
            UpdateState.READY -> "新版本已就绪"
            UpdateState.VERIFYING -> "正在校验安装包"
            UpdateState.CURRENT -> "已是最新版本"
        }
    Column(
        Modifier.widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Group {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(64.dp).background(SoftBlue, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        checking || busy ->
                            CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp)
                        else ->
                            Icon(
                                when {
                                    ready || state == UpdateState.CURRENT -> I.CheckCircle
                                    state == UpdateState.ERROR -> I.CloudOff
                                    active -> I.Downloading
                                    else -> I.SystemUpdate
                                },
                                null,
                                tint = Accent,
                                modifier = Modifier.size(35.dp),
                            )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(status, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (r == null) "当前版本  v${updates.current}"
                    else "v${updates.current}  →  v${r.version}    ·    ${sizeLabel(r.bytes)}",
                    fontSize = 14.sp,
                    color = Muted,
                    modifier = Modifier.padding(top = 5.dp),
                )
                if (
                    r != null &&
                        (active ||
                            state == UpdateState.PAUSED ||
                            (state == UpdateState.ERROR && updates.downloaded > 0))
                ) {
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { updates.downloaded.toFloat() / r.bytes },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        trackColor = SoftBlue,
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            sizeLabel(updates.downloaded) + " / " + sizeLabel(r.bytes),
                            color = Muted,
                            fontSize = 13.sp,
                        )
                        if (state == UpdateState.DOWNLOADING && updates.speed > 0)
                            Text(rateLabel(updates.speed), color = Accent, fontSize = 13.sp)
                    }
                }
                if (updates.message.isNotEmpty())
                    Text(
                        updates.message,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        color = if (state == UpdateState.ERROR) AlertRed else Muted,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                if (!checking && !busy) {
                    Spacer(Modifier.height(16.dp))
                    when {
                        active ->
                            OutlinedButton(updates::pause, Modifier.fillMaxWidth().height(48.dp)) {
                                Text("暂停下载")
                            }
                        ready ->
                            Primary("安装更新", I.InstallMobile) {
                                if (manager.canRequestPackageInstalls())
                                    scope.launch { updates.install(context) }
                                else
                                    runCatching {
                                            installer.launch(
                                                Intent(
                                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    "package:${context.packageName}".toUri(),
                                                )
                                            )
                                        }
                                        .onFailure {
                                            Toast.makeText(
                                                    context,
                                                    "请在系统设置中允许本应用安装未知应用。",
                                                    Toast.LENGTH_LONG,
                                                )
                                                .show()
                                        }
                            }
                        r != null ->
                            Primary(
                                when {
                                    updates.downloaded > 0 -> "继续下载"
                                    state == UpdateState.ERROR -> "重试下载"
                                    else -> "后台下载"
                                },
                                I.Download,
                            ) {
                                if (
                                    Build.VERSION.SDK_INT >= 33 &&
                                        context.checkSelfPermission(
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                )
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                updates.download()
                            }
                        else ->
                            Primary(if (state == UpdateState.IDLE) "检查更新" else "重新检查", I.Refresh) {
                                updates.check()
                            }
                    }
                }
            }
        }
        if (!ready && !busy) {
            SectionTitle(if (active) "切换下载线路" else "更新线路")
            Group {
                ActionCell("GitHub 直连", I.Public, Blue, chosen = !updates.mirror) {
                    updates.select(false)
                }
                Separator()
                ActionCell("镜像加速", I.Bolt, Violet, "gh-proxy.com", chosen = updates.mirror) {
                    updates.select(true)
                }
            }
        }
        val help =
            when {
                ready -> "已核对文件、版本和签名。点安装后，请按照系统提示确认更新。"
                busy -> "正在核对文件、版本和签名，请稍候。"
                active -> "离开此页后会在后台继续下载。切换线路将尝试续传，服务器不支持时会重新下载。"
                updates.mirror -> "已选择第三方镜像 gh-proxy.com。版本信息可能有缓存，安装前将校验文件和应用签名。"
                else -> "直连较慢时可切换到第三方镜像。下载可能使用移动数据，完成后由你确认安装。"
            }
        Text(
            help,
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = Muted,
        )
        if (r != null && r.notes.isNotBlank()) {
            SectionTitle("更新内容")
            Group { Text(r.notes, Modifier.padding(16.dp), fontSize = 15.sp, lineHeight = 24.sp) }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TextButton({
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, RELEASES.toUri())) }
                    .onFailure {
                        Toast.makeText(context, "请安装浏览器查看发布记录。", Toast.LENGTH_SHORT).show()
                    }
            }) {
                Text("GitHub 发布记录")
            }
            if (r != null && !busy && !active && !checking) {
                if (
                    ready ||
                        updates.downloaded > 0 ||
                        state == UpdateState.PAUSED ||
                        state == UpdateState.ERROR
                )
                    TextButton({ updates.clear() }) { Text("清除下载", color = AlertRed) }
                else TextButton({ updates.check() }) { Text("重新检查") }
            }
        }
    }
}

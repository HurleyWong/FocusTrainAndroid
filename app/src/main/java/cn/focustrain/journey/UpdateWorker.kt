package cn.focustrain.journey

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class UpdateFiles : FileProvider()

internal const val OPEN_UPDATES = "cn.focustrain.journey.CHECK_UPDATE"
internal const val UPDATE_RESULT = 113
private const val PROGRESS_ID = 112
private const val CHANNEL = "app_updates"
internal val updateLock = Mutex()

internal fun Context.updateDir() = File(filesDir, "updates")

internal fun Context.packageFile(release: Release) = File(updateDir(), release.sha256 + ".apk")

internal fun Context.partialFile(release: Release) = File(updateDir(), release.sha256 + ".part")

@Suppress("DEPRECATION")
internal fun Context.verifyUpdate(release: Release, file: File) {
    if (!file.matchesRelease(release)) throw UpdateProblem("文件校验失败，已移除安装包。请更换线路重试。")
    val flags = PackageManager.GET_SIGNING_CERTIFICATES
    val current = packageManager.getPackageInfo(packageName, flags)
    val apk = packageManager.getPackageArchiveInfo(file.absolutePath, flags)
    if (
        apk == null ||
            apk.packageName != packageName ||
            apk.versionName != release.version ||
            apk.longVersionCode <= current.longVersionCode
    )
        throw UpdateProblem("安装包的应用或版本不匹配，已移除。")
    val local = current.signingInfo?.apkContentsSigners?.toSet()
    if (local.isNullOrEmpty() || local != apk.signingInfo?.apkContentsSigners?.toSet())
        throw UpdateProblem("安装包与本机应用签名不一致，无法覆盖安装。")
}

@androidx.annotation.Keep
internal class UpdateWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    private val app = applicationContext
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val mirror = inputData.getBoolean("mirror", false)
    private val release =
        Release(
            inputData.getString("version")!!,
            inputData.getString("filename")!!,
            inputData.getLong("size", 0),
            inputData.getString("sha256")!!,
        )
    private val source = if (mirror) "镜像" else "GitHub"
    private val destination = app.packageFile(release)
    private val partial = app.partialFile(release)

    private fun notification(text: String, percent: Int? = null): Notification {
        val intent =
            Intent(app, MainActivity::class.java)
                .setAction(OPEN_UPDATES)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open =
            PendingIntent.getActivity(
                app,
                UPDATE_RESULT,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.status)
            .setContentTitle("专注列车  ·  v${release.version}")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(percent != null)
            .setAutoCancel(percent == null)
            .setOnlyAlertOnce(true)
            .apply { if (percent != null) setProgress(100, percent, false) }
            .build()
    }

    private fun announce(message: String) {
        if (!isStopped && notifications.areNotificationsEnabled())
            runCatching { notifications.notify(UPDATE_RESULT, notification(message)) }
    }

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            // A replacement worker must not append while the previous connection winds down.
            updateLock.withLock {
                ensureActive()
                val installed =
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
                if (!newer(release.version, installed)) return@withLock Result.success()
                notifications.createNotificationChannel(
                    NotificationChannel(CHANNEL, "版本更新", NotificationManager.IMPORTANCE_LOW)
                )
                notifications.cancel(UPDATE_RESULT)
                try {
                    transfer()
                    ensureActive()
                    announce("下载完成，点此查看并安装")
                    Result.success()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    val message =
                        when {
                            e is UpdateProblem -> e.message!!
                            e is IOException && runAttemptCount < 4 ->
                                return@withLock Result.retry()
                            e is IOException -> "下载中断，请检查网络或切换线路后继续。"
                            else -> "无法完成下载，请重试。"
                        }
                    announce(message)
                    Result.failure(workDataOf("error" to message))
                }
            }
        }

    private suspend fun transfer() {
        app.updateDir().mkdirs()
        if (!destination.exists()) {
            if (app.updateDir().usableSpace < release.bytes - partial.length() + 1024 * 1024)
                throw UpdateProblem("可用空间不足，请清理存储后重试。")
            val initial = notification("正在连接$source", 0)
            // On a scheduled retry Android may disallow a foreground service. Regular
            // WorkManager execution still has the partial file if it gets rescheduled.
            var foreground = true
            try {
                setForeground(
                    ForegroundInfo(
                        PROGRESS_ID,
                        initial,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                )
            } catch (e: IllegalStateException) {
                foreground = false
            }
            var lastTime = 0L
            var lastBytes = partial.length()
            ReleaseNetwork.download(release, mirror, partial) { bytes ->
                currentCoroutineContext().ensureActive()
                val now = SystemClock.elapsedRealtime()
                if (lastTime == 0L || now - lastTime >= 850 || bytes == release.bytes) {
                    val speed =
                        if (lastTime == 0L) 0L
                        else
                            (bytes - lastBytes).coerceAtLeast(0) * 1000 /
                                (now - lastTime).coerceAtLeast(1)
                    lastTime = now
                    lastBytes = bytes
                    setProgress(workDataOf("downloaded" to bytes, "speed" to speed))
                    val percent = (bytes * 100 / release.bytes).toInt()
                    val line = if (percent == 100) "正在校验安装包" else "$source · 已下载 $percent%"
                    if (foreground && notifications.areNotificationsEnabled())
                        runCatching {
                            notifications.notify(PROGRESS_ID, notification(line, percent))
                        }
                }
            }
            currentCoroutineContext().ensureActive()
            if (!partial.renameTo(destination)) throw IOException("Move failed")
        }
        try {
            app.verifyUpdate(release, destination)
        } catch (e: Exception) {
            destination.delete()
            throw e
        }
    }
}

package cn.focustrain.journey

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock

internal enum class UpdateState {
    IDLE,
    CHECKING,
    CURRENT,
    AVAILABLE,
    WAITING,
    DOWNLOADING,
    PAUSED,
    READY,
    VERIFYING,
    ERROR,
}

internal class AppUpdates(private val app: Application) {
    private val prefs = app.getSharedPreferences("app-update", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val work by lazy { WorkManager.getInstance(app) }
    private var observer: Job? = null
    private var checkJob: Job? = null
    private var task: UUID? = null
    val current = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    var mirror by mutableStateOf(prefs.getBoolean("mirror", false))
        private set

    var state by mutableStateOf(UpdateState.IDLE)
        private set

    var release by mutableStateOf<Release?>(null)
        private set

    var message by mutableStateOf("")
        private set

    var downloaded by mutableLongStateOf(0)
        private set

    var speed by mutableLongStateOf(0)
        private set

    private var dismissedVersion by mutableStateOf(prefs.getString("dismissed", "").orEmpty())

    val active
        get() = state == UpdateState.DOWNLOADING || state == UpdateState.WAITING

    val hasUpdate
        get() = release != null && (state == UpdateState.AVAILABLE || state == UpdateState.READY)

    val showBanner
        get() = hasUpdate && release?.version != dismissedVersion

    val percent
        get() = release?.let { (downloaded * 100 / it.bytes).coerceIn(0, 100).toInt() } ?: 0

    val label
        get() =
            when (state) {
                UpdateState.CHECKING -> "检查中"
                UpdateState.WAITING -> "等待下载"
                UpdateState.DOWNLOADING -> "$percent%"
                UpdateState.PAUSED -> "已暂停"
                UpdateState.VERIFYING -> "正在校验"
                UpdateState.READY -> "待安装"
                UpdateState.AVAILABLE -> "新版本 v" + release?.version
                else -> "v$current"
            }

    fun dismissBanner() {
        val v = release?.version ?: return
        dismissedVersion = v
        prefs.edit().putString("dismissed", v).apply()
    }

    init {
        val saved =
            if (!prefs.contains("version")) null
            else
                runCatching {
                        Release(
                            prefs.getString("version", "")!!,
                            prefs.getString("filename", "")!!,
                            prefs.getLong("size", 0),
                            prefs.getString("sha256", "")!!,
                            prefs.getString("notes", "")!!,
                        )
                    }
                    .getOrNull()
        if (saved != null && newer(saved.version, current)) {
            release = saved
            val id = runCatching { UUID.fromString(prefs.getString("task", null)) }.getOrNull()
            // Perform update file existence/size checks off the main thread to keep cold start snappy.
            scope.launch {
                val (partialSize, hasPkg) =
                    withContext(Dispatchers.IO) {
                        app.partialFile(saved).length() to app.packageFile(saved).exists()
                    }
                if (release != saved) return@launch
                downloaded = partialSize
                if (hasPkg) {
                    state = UpdateState.VERIFYING
                    val ready =
                        withContext(Dispatchers.IO) {
                            updateLock.withLock {
                                runCatching { app.verifyUpdate(saved, app.packageFile(saved)) }
                                    .isSuccess
                            }
                        }
                    if (release != saved) return@launch
                    if (ready) state = UpdateState.READY
                    else {
                        withContext(Dispatchers.IO) { app.packageFile(saved).delete() }
                        state = UpdateState.AVAILABLE
                    }
                } else if (id != null) observe(id) else state = UpdateState.AVAILABLE
            }
        } else if (prefs.contains("version")) {
            clear()
        }
    }

    /** Silent, throttled startup update check: never interrupts or shows error banners when offline. */
    fun checkQuietly(minIntervalMs: Long = 4L * 60 * 60 * 1000) {
        if (state != UpdateState.IDLE) return
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_check", 0L)
        if (now - last < minIntervalMs) return
        prefs.edit().putLong("last_check", now).apply()
        val useMirror = mirror
        checkJob?.cancel()
        checkJob =
            scope.launch {
                val found =
                    withContext(Dispatchers.IO) {
                        runCatching { ReleaseNetwork.check(useMirror) }.getOrNull()
                            ?: if (!useMirror)
                                runCatching { ReleaseNetwork.check(true) }.getOrNull()
                            else null
                    }
                if (state != UpdateState.IDLE || found == null) return@launch
                if (newer(found.version, current)) {
                    if (release != null && release?.sha256 != found.sha256) clear()
                    release = found
                    state = UpdateState.AVAILABLE
                }
            }
    }

    fun check() {
        if (active || state == UpdateState.VERIFYING) return
        checkJob?.cancel()
        val useMirror = mirror
        message = ""
        state = UpdateState.CHECKING
        prefs.edit().putLong("last_check", System.currentTimeMillis()).apply()
        checkJob =
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { ReleaseNetwork.check(useMirror) }
                    if (newer(result.version, current)) {
                        if (release != null && release?.sha256 != result.sha256) clear()
                        release = result
                        state = UpdateState.AVAILABLE
                    } else {
                        state = UpdateState.CURRENT
                        release = null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message =
                        when (e) {
                            is UpdateProblem -> e.message!!
                            is IOException -> "连接超时或网络不可用，请检查网络或切换线路重试。"
                            else -> "没有收到有效的版本信息，请稍后重试。"
                        }
                    state = UpdateState.ERROR
                }
            }
    }

    fun select(useMirror: Boolean) {
        if (mirror == useMirror || state == UpdateState.VERIFYING) return
        mirror = useMirror
        prefs.edit().putBoolean("mirror", mirror).apply()
        when {
            active -> download()
            state == UpdateState.CHECKING || state == UpdateState.ERROR || release == null -> check()
        }
    }

    fun retryOtherRoute() {
        if (state == UpdateState.VERIFYING) return
        mirror = !mirror
        prefs.edit().putBoolean("mirror", mirror).apply()
        if (release != null) download() else check()
    }

    fun download() {
        val r = release ?: return
        if (state == UpdateState.VERIFYING || state == UpdateState.READY) return
        val request =
            OneTimeWorkRequestBuilder<UpdateWorker>()
                .setInputData(
                    workDataOf(
                        "version" to r.version,
                        "filename" to r.filename,
                        "sha256" to r.sha256,
                        "size" to r.bytes,
                        "mirror" to mirror,
                    )
                )
                // Some usable networks fail Android's system connectivity probe.
                // Attempt the actual host, then let WorkManager back off on I/O failure.
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.LINEAR,
                    15,
                    java.util.concurrent.TimeUnit.SECONDS,
                )
                .build()
        prefs
            .edit()
            .putString("version", r.version)
            .putString("filename", r.filename)
            .putString("sha256", r.sha256)
            .putLong("size", r.bytes)
            .putString("notes", r.notes)
            .putString("task", request.id.toString())
            .apply()
        downloaded = app.partialFile(r).length()
        speed = 0
        work.enqueueUniqueWork("app-update", ExistingWorkPolicy.REPLACE, request)
        observe(request.id)
    }

    private fun observe(id: UUID) {
        observer?.cancel()
        task = id
        state = UpdateState.WAITING
        message = ""
        observer =
            scope.launch {
                work.getWorkInfoByIdFlow(id).collect { info ->
                    if (info == null) {
                        // A request can be pruned after WorkManager has finished it.
                        state = UpdateState.PAUSED
                        return@collect
                    }
                    message = ""
                    when (info.state) {
                        WorkInfo.State.SUCCEEDED -> {
                            val r = release
                            state =
                                if (r != null && app.packageFile(r).isFile) UpdateState.READY
                                else UpdateState.AVAILABLE
                        }
                        WorkInfo.State.FAILED -> {
                            message = info.outputData.getString("error") ?: "下载失败，请重试。"
                            downloaded = release?.let { app.partialFile(it).length() } ?: 0
                            state = UpdateState.ERROR
                        }
                        WorkInfo.State.CANCELLED -> {
                            downloaded = release?.let { app.partialFile(it).length() } ?: 0
                            state = UpdateState.PAUSED
                        }
                        WorkInfo.State.RUNNING -> {
                            downloaded = info.progress.getLong("downloaded", downloaded)
                            speed = info.progress.getLong("speed", 0)
                            state = UpdateState.DOWNLOADING
                        }
                        else -> {
                            state = UpdateState.WAITING
                            if (info.runAttemptCount > 0) message = "网络中断，将自动重试。"
                        }
                    }
                    if (info.state.isFinished) cancel()
                }
            }
    }

    fun pause() {
        task?.let { work.cancelWorkById(it) }
    }

    fun clear() {
        observer?.cancel()
        task?.let { work.cancelWorkById(it) }
        task = null
        message = ""
        downloaded = 0
        release = null
        prefs.edit().clear().putBoolean("mirror", mirror).apply()
        state = UpdateState.IDLE
        app.getSystemService(NotificationManager::class.java).cancel(UPDATE_RESULT)
        scope.launch(Dispatchers.IO) {
            updateLock.withLock {
                val keep = prefs.getString("sha256", null)
                app.updateDir()
                    .listFiles()
                    ?.filter { it.nameWithoutExtension != keep }
                    ?.forEach { it.delete() }
            }
        }
    }

    suspend fun install(context: Context) {
        val r = release ?: return
        if (state != UpdateState.READY) return
        state = UpdateState.VERIFYING
        message = ""
        try {
            val file = app.packageFile(r)
            withContext(Dispatchers.IO) { app.verifyUpdate(r, file) }
            val uri = FileProvider.getUriForFile(app, app.packageName + ".updates", file)
            val intent =
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // Only grant the one-time read permission to a system installer.
            val installer =
                app.packageManager
                    .queryIntentActivities(
                        intent,
                        PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY,
                    )
                    .firstOrNull()
                    ?: app.packageManager
                        .queryIntentActivities(intent, PackageManager.MATCH_SYSTEM_ONLY)
                        .firstOrNull()
                    ?: throw android.content.ActivityNotFoundException()
            context.startActivity(intent.setPackage(installer.activityInfo.packageName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is UpdateProblem || e is IOException) {
                app.packageFile(r).delete()
                app.getSystemService(NotificationManager::class.java).cancel(UPDATE_RESULT)
                downloaded = 0
                speed = 0
                message = "无法验证安装包，请重新下载。"
                state = UpdateState.ERROR
            } else message = "无法打开系统安装器，请检查安装权限。"
        } finally {
            if (state == UpdateState.VERIFYING) state = UpdateState.READY
        }
    }
}

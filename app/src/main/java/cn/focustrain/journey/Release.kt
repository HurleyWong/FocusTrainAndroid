package cn.focustrain.journey

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

private const val REPO = "HurleyWong/FocusTrainAndroid"
internal const val RELEASES = "https://github.com/$REPO/releases"
private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
private const val MIRROR = "https://gh-proxy.com/"
private val versionPattern =
    Regex("""(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})""")
private val checksum = Regex("[a-f0-9]{64}")
private const val MAX_METADATA = 512 * 1024

internal fun newer(version: String, current: String): Boolean {
    require(versionPattern.matches(version) && versionPattern.matches(current))
    val a = version.split('.')
    val b = current.split('.')
    for (i in a.indices) {
        val diff = a[i].toInt().compareTo(b[i].toInt())
        if (diff != 0) return diff > 0
    }
    return false
}

internal class UpdateProblem(message: String) : Exception(message)

internal data class Release(
    val version: String,
    val filename: String,
    val bytes: Long,
    val sha256: String,
    val notes: String = "",
) {
    init {
        require(versionPattern.matches(version))
        require(filename in listOf("FocusTrain-$version-preview.apk", "FocusTrain-$version.apk"))
        require(bytes in 1..256L * 1024 * 1024 && checksum.matches(sha256))
    }

    val url
        get() = "$RELEASES/download/v$version/$filename"

    companion object {
        fun parse(body: String): Release {
            val json = JSONObject(body)
            val tag = json.getString("tag_name")
            require(
                tag.startsWith("v") &&
                    json.get("draft") === java.lang.Boolean.FALSE &&
                    json.get("prerelease") === java.lang.Boolean.FALSE
            )
            val version = tag.drop(1)
            require(versionPattern.matches(version))
            val assetsArray = json.getJSONArray("assets")
            val validNames = listOf("FocusTrain-$version-preview.apk", "FocusTrain-$version.apk")
            var asset: JSONObject? = null
            for (i in 0 until assetsArray.length()) {
                val candidate = assetsArray.getJSONObject(i)
                if (
                    candidate.optString("state") == "uploaded" &&
                        candidate.optString("name") in validNames
                ) {
                    asset = candidate
                    break
                }
            }
            val chosen =
                asset ?: throw UpdateProblem("该版本还没有可下载的 Android 安装包，请稍后检查。")
            val digest =
                if (chosen.isNull("digest")) "" else chosen.optString("digest", "")
            if (!digest.startsWith("sha256:")) throw UpdateProblem("缺少安装包校验信息，请稍后再试。")
            val bodyText = if (json.isNull("body")) "" else json.optString("body", "")
            val release =
                Release(
                    version,
                    chosen.getString("name"),
                    chosen.getLong("size"),
                    digest.removePrefix("sha256:"),
                    bodyText
                        .lineSequence()
                        .map { it.trim() }
                        .filter { it.startsWith("- ") || it.startsWith("* ") }
                        .take(6)
                        .joinToString("\n") { "• " + it.drop(2).replace("**", "").replace("`", "") }
                        .take(800),
                )
            require(chosen.getString("browser_download_url") == release.url)
            return release
        }
    }
}

// Return the precise byte interval accepted for writing. A server may ignore Range.
internal fun responseOffset(
    status: Int,
    range: String?,
    requested: Long,
    total: Long,
    contentLength: Long,
): Long {
    val offset =
        when (status) {
            200 -> 0L
            206 -> {
                if (range != "bytes $requested-${total-1}/$total")
                    throw UpdateProblem("续传位置不匹配，请切换下载线路。")
                requested
            }
            else -> throw IOException("HTTP $status")
        }
    if (contentLength >= 0 && contentLength != total - offset)
        throw UpdateProblem("下载内容大小不符，请换一条线路。")
    return offset
}

internal object ReleaseNetwork {
    private fun connection(url: String, mirror: Boolean): HttpsURLConnection {
        return (URL((if (mirror) MIRROR else "") + url).openConnection() as HttpsURLConnection)
            .apply {
                connectTimeout = 8000
                readTimeout = 15000
                useCaches = false
                setRequestProperty("User-Agent", "FocusTrainAndroid")
                setRequestProperty("Accept-Encoding", "identity")
            }
    }

    fun check(mirror: Boolean): Release {
        val conn = connection(LATEST, mirror)
        try {
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            when (val code = conn.responseCode) {
                200 -> Unit
                403,
                429 -> throw UpdateProblem("检查次数受限，请稍后再试或换一条线路。")
                404 -> throw UpdateProblem("未找到公开版本，请稍后重试。")
                else -> throw IOException("HTTP $code")
            }
            val response =
                conn.inputStream.bufferedReader().use { reader ->
                    val text = StringBuilder()
                    val chars = CharArray(8192)
                    while (true) {
                        val n = reader.read(chars)
                        if (n < 0) break
                        require(text.length + n <= MAX_METADATA)
                        text.append(chars, 0, n)
                    }
                    text.toString()
                }
            return Release.parse(response)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(
        release: Release,
        mirror: Boolean,
        file: File,
        progress: suspend (Long) -> Unit,
    ) {
        if (file.length() > release.bytes) file.delete()
        val existing = file.length()
        if (existing == release.bytes) return
        val conn = connection(release.url, mirror)
        try {
            if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
            val status = conn.responseCode
            if (status == 416 && existing > 0) {
                file.delete()
                throw IOException("Range refused")
            }
            val start =
                responseOffset(
                    status,
                    conn.getHeaderField("Content-Range"),
                    existing,
                    release.bytes,
                    conn.contentLengthLong,
                )
            if (conn.contentType.orEmpty().startsWith("text/", true))
                throw UpdateProblem("下载返回了网页，请更换线路。")
            conn.inputStream.use { input -> copyApk(input, file, start, release.bytes, progress) }
        } finally {
            conn.disconnect()
        }
    }
}

internal suspend fun copyApk(
    input: InputStream,
    file: File,
    start: Long,
    total: Long,
    progress: suspend (Long) -> Unit,
) {
    require(start == 0L || start == file.length())
    var written = start
    java.io.FileOutputStream(file, start > 0).use { out ->
        val buffer = ByteArray(65536)
        while (written < total) {
            progress(written)
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), total - written).toInt())
            if (count < 0) throw IOException("Short download")
            out.write(buffer, 0, count)
            written += count
        }
    }
    progress(written)
}

internal fun File.matchesRelease(release: Release): Boolean {
    if (!isFile || length() != release.bytes) return false
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buf = ByteArray(65536)
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            digest.update(buf, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) } == release.sha256
}

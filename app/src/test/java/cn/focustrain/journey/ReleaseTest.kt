package cn.focustrain.journey

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReleaseTest {
    @get:Rule val files = TemporaryFolder()
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val filename = "FocusTrain-0.0.10-preview.apk"
    private val assetUrl =
        "https://github.com/HurleyWong/FocusTrainAndroid/releases/download/v0.0.10/$filename"
    private val sample =
        """{"tag_name":"v0.0.10","prerelease":false,"draft":false,
        "body":"## 说明\n- **更新功能**\n- 优化下载",
        "assets":[{"state":"uploaded","name":"source.zip"},
        {"name":"$filename","state":"uploaded","size":3,"digest":"sha256:$sha",
        "browser_download_url":"$assetUrl"}]}"""

    @Test
    fun compareNumbersNotText() {
        assertTrue(newer("0.0.10", "0.0.9"))
        assertTrue(newer("1.0.0", "0.11.9"))
        assertFalse(newer("0.0.5", "0.0.6"))
        assertFalse(newer("0.0.6", "0.0.6"))
        assertFalse(newer("0.9.99", "0.10.0"))
        for (bad in
            listOf("v1.0.0", "1.0.0-beta", "1", "1.-1.0", "1.0.0/../x", "1.0.00")) assertThrows(
            IllegalArgumentException::class.java
        ) {
            newer(bad, "0.0.1")
        }
    }

    @Test
    fun parseOnlyIntendedRelease() {
        val v = Release.parse(sample)
        assertEquals("0.0.10", v.version)
        assertEquals(assetUrl, v.url)
        assertEquals("• 更新功能\n• 优化下载", v.notes)
        assertEquals(3L, v.bytes)
        assertEquals(sha, v.sha256)
    }

    @Test
    fun rejectOtherAssetsOrUntrustedUrls() {
        for (bad in
            listOf(
                sample.replace("false", "true"),
                sample.replace("preview.apk", "source.zip"),
                sample.replace("uploaded", "new"),
                sample.replace("github.com", "invalid.example"),
                sample.replace(sha, "1234"),
                sample.replace("\"size\":3", "\"size\":0"),
                sample.replace("\"sha256:$sha\"", "null"),
                sample.replace("v0.0.10", "v0.0.11"),
            )) assertThrows(Exception::class.java) { Release.parse(bad) }
    }

    @Test
    fun acceptResumableOrFullBody() {
        assertEquals(1L, responseOffset(206, "bytes 1-2/3", 1, 3, 2))
        assertEquals(0L, responseOffset(200, null, 1, 3, -1))
        assertThrows(IOException::class.java) { responseOffset(503, null, 1, 3, -1) }
        assertThrows(UpdateProblem::class.java) { responseOffset(200, null, 1, 3, 10) }
        assertThrows(UpdateProblem::class.java) { responseOffset(206, "bytes 2-2/3", 1, 3, 2) }
        assertThrows(UpdateProblem::class.java) { responseOffset(206, "bytes 1-2/4", 1, 3, 2) }
    }

    @Test
    fun keepPartialAndResumeAfterNetworkLoss() {
        val target = files.newFile()
        val r = Release.parse(sample)
        assertThrows(IOException::class.java) {
            runBlocking { copyApk("a".byteInputStream(), target, 0, 3) {} }
        }
        assertEquals(1L, target.length())
        assertFalse(target.matchesRelease(r))
        runBlocking { copyApk("bc".byteInputStream(), target, 1, 3) {} }
        assertTrue(target.matchesRelease(r))
        target.writeText("abd")
        assertFalse(target.matchesRelease(r))
    }

    @Test
    fun fullResponseReplacesPartialFile() = runBlocking {
        val target = files.newFile()
        target.writeText("bad")
        val bytes = mutableListOf<Long>()
        copyApk("abc".byteInputStream(), target, 0, 3) { bytes.add(it) }
        assertEquals(listOf(0L, 3L), bytes)
        assertTrue(target.matchesRelease(Release.parse(sample)))
    }
}

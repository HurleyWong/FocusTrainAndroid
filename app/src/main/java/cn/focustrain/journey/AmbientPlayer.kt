package cn.focustrain.journey

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import kotlin.concurrent.thread

/** One continuous output stream per service. Changing sounds only changes the mix. */
internal class AmbientPlayer(initial: Sound) : AutoCloseable {
    @Volatile var selected = initial
    @Volatile private var running = true
    private val synth = Soundscape(System.nanoTime().toInt())
    private val block = ShortArray(Soundscape.RATE / 50)

    init {
        thread(name = "FocusTrain ambience") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            while (running) {
                try {
                    stream()
                } catch (e: IllegalStateException) {
                    Log.w("FocusTrain", "Reopening audio output", e)
                } catch (e: IllegalArgumentException) {
                    Log.e("FocusTrain", "Unsupported audio configuration", e)
                    break
                }
                if (running) Thread.sleep(150)
            }
        }
    }

    private fun stream() {
        val rate = Soundscape.RATE
        val minBytes =
            AudioTrack.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        require(minBytes > 0)
        val track =
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBytes * 3, rate * 2 / 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        try {
            var frames = 0
            var playing = false
            while (running) {
                synth.render(selected, block)
                var offset = 0
                while (running && offset < block.size) {
                    val written =
                        track.write(block, offset, block.size - offset, AudioTrack.WRITE_BLOCKING)
                    check(written > 0) { "AudioTrack write failed: $written" }
                    offset += written
                    frames += written
                    // Leave one block of headroom to avoid blocking before play().
                    if (!playing && running && frames >= track.bufferSizeInFrames - block.size) {
                        track.play()
                        playing = true
                    }
                }
            }
        } finally {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
            track.flush()
            track.release()
        }
    }

    override fun close() {
        running = false
    }
}

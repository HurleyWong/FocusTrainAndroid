package cn.focustrain.journey

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import kotlin.concurrent.thread

/**
 * Continuous 48 kHz stereo output stream. Changing sounds or volume smoothly crossfades in-place,
 * and closing fades out to zero cleanly so stopping never pops or clicks.
 */
internal class AmbientPlayer(initial: Sound, initialVolume: Float = 0.85f) : AutoCloseable {
    @Volatile var selected = initial
    @Volatile var volume = initialVolume.coerceIn(0.05f, 1f)
    @Volatile private var running = true
    private val synth = Soundscape(System.nanoTime().toInt())
    // 20 ms stereo block (960 frames * 2 channels = 1920 shorts)
    private val block = ShortArray((Soundscape.RATE / 50) * Soundscape.CHANNELS)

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
                AudioFormat.CHANNEL_OUT_STEREO,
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBytes * 3, rate * Soundscape.CHANNELS * 2 / 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        try {
            var frames = 0
            var playing = false
            while (running) {
                synth.render(selected, block, volume)
                var offset = 0
                while (running && offset < block.size) {
                    val written =
                        track.write(block, offset, block.size - offset, AudioTrack.WRITE_BLOCKING)
                    check(written > 0) { "AudioTrack write failed: $written" }
                    offset += written
                    frames += written / Soundscape.CHANNELS
                    // Leave one block of headroom to avoid blocking before play().
                    if (!playing && running && frames >= track.bufferSizeInFrames - (block.size / Soundscape.CHANNELS)) {
                        track.play()
                        playing = true
                    }
                }
            }
            // Smooth ~40ms fade-out ramp before halting so pausing/closing never clicks.
            if (playing) {
                repeat(2) {
                    synth.render(selected, block, 0f)
                    track.write(block, 0, block.size, AudioTrack.WRITE_NON_BLOCKING)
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

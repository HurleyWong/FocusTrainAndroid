package cn.focustrain.journey

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class SoundscapeTest {
    private val audible = Sound.entries.filter { it != Sound.MUTE }
    private val blockSize = (Soundscape.RATE / 50) * Soundscape.CHANNELS // 20 ms stereo

    private fun rms(pcm: ShortArray): Double =
        sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size)

    private fun checkLevel(pcm: ShortArray, where: String) {
        val level = rms(pcm)
        assertTrue("Dropout $where (rms=$level)", level > 140.0)
        assertTrue("Overload $where (rms=$level)", level < 11500.0)
    }

    @Test
    fun allNineSoundscapesAreBalancedStereoAndFast() {
        assertEquals(9, audible.size)
        val t0 = System.nanoTime()
        for (sound in audible) {
            val engine = Soundscape(1337)
            val frame = ShortArray(blockSize)
            var sumL = 0.0
            var sumR = 0.0
            var sumL2 = 0.0
            var sumR2 = 0.0
            var sumLR = 0.0
            var peak = 0
            var samples = 0L
            var first: ShortArray? = null
            var later: ShortArray? = null

            // 8 seconds per soundscape (400 blocks of 20 ms)
            repeat(400) { i ->
                engine.render(sound, frame, 0.85f)
                if (i >= 40) { // after 0.8s fade-in
                    checkLevel(frame, "$sound at ${i * 20}ms")
                    var k = 0
                    while (k < frame.size) {
                        val l = frame[k].toDouble()
                        val r = frame[k + 1].toDouble()
                        sumL += l
                        sumR += r
                        sumL2 += l * l
                        sumR2 += r * r
                        sumLR += l * r
                        peak = maxOf(peak, abs(frame[k].toInt()), abs(frame[k + 1].toInt()))
                        samples++
                        k += 2
                    }
                }
                if (i == 60) first = frame.copyOf()
                if (i == 350) later = frame.copyOf()
            }

            assertFalse("$sound repeated identically", first!!.contentEquals(later!!))
            val meanL = sumL / samples
            val meanR = sumR / samples
            val rmsL = sqrt(sumL2 / samples)
            val rmsR = sqrt(sumR2 / samples)
            val rmsDb = 20.0 * log10(((rmsL + rmsR) * 0.5) / 32767.0)
            val cov = (sumLR / samples) - meanL * meanR
            val corr = cov / (sqrt(sumL2 / samples - meanL * meanL) * sqrt(sumR2 / samples - meanR * meanR))

            println(
                "DSP %-11s rms=%5.1f dBFS  peak=%5d  dc=(%5.1f,%5.1f)  stereoCorr=%+.3f"
                    .format(sound.name, rmsDb, peak, meanL, meanR, corr)
            )

            assertTrue("$sound too quiet ($rmsDb dBFS)", rmsDb > -21.0)
            assertTrue("$sound too loud ($rmsDb dBFS)", rmsDb < -17.5)
            assertTrue("$sound hard clipped (peak=$peak)", peak < 32600)
            assertTrue("$sound DC offset too high ($meanL, $meanR)", abs(meanL) < 80.0 && abs(meanR) < 80.0)
            assertTrue("$sound not truly stereo (corr=$corr)", corr in -0.25..0.85)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        val audioSec = audible.size * 8.0
        println("DSP benchmark: %.0f s of 48kHz stereo rendered in %.1f ms (%.0fx real-time)".format(audioSec, elapsedMs, audioSec * 1000.0 / elapsedMs))
    }

    @Test
    fun boundariesDoNotAffectAnySample() {
        val stream = Soundscape(0)
        val single = Soundscape(0)
        for (sound in audible + Sound.MUTE) {
            val whole = ShortArray(Soundscape.RATE * Soundscape.CHANNELS) // 1s stereo
            single.render(sound, whole, 0.9f)
            var offset = 0
            while (offset < whole.size) {
                val frames = minOf(1 + (offset * 11 % 453), (whole.size - offset) / Soundscape.CHANNELS)
                val chunk = ShortArray(frames * Soundscape.CHANNELS)
                stream.render(sound, chunk, 0.9f)
                assertArrayEquals(
                    "Boundary mismatch for $sound at $offset",
                    whole.copyOfRange(offset, offset + chunk.size),
                    chunk,
                )
                offset += chunk.size
            }
        }
    }

    @Test
    fun crossfadeVolumeAndMuteSilence() {
        val synth = Soundscape(100)
        val frame = ShortArray(blockSize)
        for (sound in audible + audible.reversed()) {
            repeat(42) { i ->
                synth.render(sound, frame, 0.85f)
                if (sound != audible.first() || i >= 38) checkLevel(frame, "switch to $sound")
            }
        }

        // Volume scaling check
        val loud = ShortArray(blockSize * 10)
        val quiet = ShortArray(blockSize * 10)
        synth.render(Sound.BROWN, loud, 1.0f)
        repeat(10) { synth.render(Sound.BROWN, frame, 0.25f) } // let 25ms volume smoother settle
        synth.render(Sound.BROWN, quiet, 0.25f)
        assertTrue("Volume scaling failed", rms(loud) > rms(quiet) * 2.5)

        // Smooth fade to exact digital silence on MUTE
        repeat(40) { synth.render(Sound.MUTE, frame, 0.85f) }
        assertTrue("MUTE must reach exact zero", frame.all { it == 0.toShort() })
    }
}

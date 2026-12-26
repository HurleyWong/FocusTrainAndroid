package cn.focustrain.journey

import org.junit.Assert.*
import org.junit.Test

class SoundscapeTest {
    private val audible = listOf(Sound.RAIL, Sound.RAIN, Sound.SURF)

    private fun checkLevel(pcm: ShortArray, where: String) {
        val power = pcm.sumOf { it.toDouble() * it } / pcm.size
        assertTrue("Dropout $where", power > 100 * 100)
        assertTrue("Overload $where", power < 12000 * 12000)
    }

    @Test
    fun continuousThroughFourFormerLoopPoints() {
        for (sound in audible) {
            val engine = Soundscape(1337)
            val frame = ShortArray(Soundscape.RATE / 50)
            var first: ShortArray? = null
            repeat(65 * 50) { i ->
                engine.render(sound, frame)
                if (i >= 33) checkLevel(frame, "$sound at ${i*20}ms")
                if (i == 50) first = frame.copyOf()
                if (i == 17 * 50) assertFalse(frame.contentEquals(first))
            }
        }
    }

    @Test
    fun boundariesDoNotAffectAnySample() {
        val stream = Soundscape(0)
        val single = Soundscape(0)
        for (sound in audible + Sound.MUTE) {
            val whole = ShortArray(2 * Soundscape.RATE)
            single.render(sound, whole)
            var offset = 0
            while (offset < whole.size) {
                val chunk = ShortArray(minOf(1 + (offset * 11 % 907), whole.size - offset))
                stream.render(sound, chunk)
                assertArrayEquals(whole.copyOfRange(offset, offset + chunk.size), chunk)
                offset += chunk.size
            }
        }
    }

    @Test
    fun crossfadeAndMute() {
        val synth = Soundscape(100)
        val frame = ShortArray(Soundscape.RATE / 50)
        for (sound in audible + audible.reversed()) {
            repeat(51) { i ->
                synth.render(sound, frame)
                if (sound != Sound.RAIL || i >= 33) checkLevel(frame, "switch to $sound")
            }
        }
        repeat(36) { synth.render(Sound.MUTE, frame) }
        assertTrue(frame.all { it == 0.toShort() })
    }
}

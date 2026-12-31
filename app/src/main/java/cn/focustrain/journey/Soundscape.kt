package cn.focustrain.journey

import kotlin.math.*

/**
 * Mono 24 kHz PCM. All oscillators, envelopes, filters and noise sources live for the whole
 * session. A render boundary has no effect on the next sample.
 */
internal class Soundscape(seed: Int) {
    companion object {
        const val RATE = 24000
    }

    private var state = seed.takeIf { it != 0 } ?: 1

    private fun noise(): Float {
        var n = state
        n = n xor (n shl 13)
        n = n xor (n ushr 17)
        n = n xor (n shl 5)
        state = n
        return n * (1f / 2147483648f)
    }

    private class Filter(private val amount: Float) {
        private var value = 0f

        fun apply(x: Float): Float {
            value += (x - value) * amount
            return value
        }
    }

    private class Wave(hz: Double) {
        private val step = hz / RATE
        private var phase = 0.0

        fun next(): Float {
            phase += step
            if (phase >= 1) phase -= 1
            val t = phase.toFloat() * 2 - 1
            val x = 4 * t * (1 - abs(t))
            return x * (.775f + .225f * abs(x))
        }
    }

    private val rumble = Filter(.032f)
    private val carriage = Filter(.18f)
    private val jointBody = Filter(.078f)
    private val hum = Wave(61.5)
    private val drone = Wave(112.25)
    private val wheels = Wave(.073)
    private val resonance = Wave(89.0)
    private var railPhase = 0.0
    private var joint = 0f
    private var thump = 0f

    private fun train(): Float {
        val old = railPhase
        railPhase += (1.235 + .034 * wheels.next()) / RATE
        if (railPhase >= 1) {
            railPhase -= 1
            joint = 1f
        } else if (old < .176 && railPhase >= .176) joint = .74f
        joint *= .99905f
        thump += (joint - thump) * .032f
        val bed = rumble.apply(noise()) * 1.45f + carriage.apply(noise()) * .36f
        return bed +
            hum.next() * .037f +
            drone.next() * .016f +
            thump * (jointBody.apply(noise()) * 2.2f + resonance.next() * .22f)
    }

    private val drizzle = Filter(.52f)
    private val distant = Filter(.115f)
    private val wind = Wave(.058)
    private var drop = 0f
    private var prev = 0f
    private var pitch = 1.8f

    private fun rain(): Float {
        val bed =
            (drizzle.apply(noise()) * .39f + distant.apply(noise()) * .44f) *
                (.96f + wind.next() * .06f)
        // Small resonant droplets over an uninterrupted diffuse rain bed.
        if (noise() > .995f) {
            pitch = 1.62f + .29f * noise()
            drop += .024f + .02f * noise()
        }
        val next = pitch * drop - .983f * prev
        prev = drop
        drop = next
        return bed + next
    }

    private val tide = Wave(.131)
    private val drift = Wave(.079)
    private val breakers = Wave(.196)
    private val swell = Filter(.034f)
    private val wash = Filter(.14f)
    private val foam = Filter(.59f)

    private fun sea(): Float {
        val wave = .50f + .30f * tide.next() + .14f * drift.next() + .06f * breakers.next()
        return swell.apply(noise()) * 1.1f +
            wash.apply(noise()) * (.32f + .75f * wave) +
            foam.apply(noise()) * (.065f + .43f * wave * wave)
    }

    private val gains = FloatArray(3)
    private val step = 1f / (RATE * .65f)

    fun render(sound: Sound, dst: ShortArray) {
        val target =
            when (sound) {
                Sound.RAIL -> 0
                Sound.RAIN -> 1
                Sound.SURF -> 2
                Sound.MUTE -> -1
            }
        for (i in dst.indices) {
            var sum = 0f
            for (k in gains.indices) {
                val gain =
                    if (k == target) (gains[k] + step).coerceAtMost(1f)
                    else (gains[k] - step).coerceAtLeast(0f)
                gains[k] = gain
                if (gain > 0f) {
                    val sample =
                        when (k) {
                            0 -> train()
                            1 -> rain()
                            else -> sea()
                        }
                    // Smooth equal-power crossfade; skip sqrt in steady state (99.9% of samples).
                    sum += if (gain >= 1f) sample else sample * sqrt(gain)
                }
            }
            val level = sum * .37f
            dst[i] = (level / (1 + abs(level)) * 32767f).toInt().toShort()
        }
    }
}

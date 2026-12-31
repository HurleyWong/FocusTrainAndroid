package cn.focustrain.journey

import kotlin.math.*

/**
 * Stereo 48 kHz procedural ambient synthesizer (interleaved L, R 16-bit PCM).
 * All oscillators, biquads, pink-noise states, droplet pools, and envelopes live for the whole
 * session so render chunk boundaries have zero effect on output samples.
 */
internal class Soundscape(seed: Int) {
    companion object {
        const val RATE = 48000
        const val CHANNELS = 2
        private const val TWO_PI = (2.0 * PI)
        private const val CTRL_SHIFT = 5
        private const val CTRL_MASK = (1 shl CTRL_SHIFT) - 1 // update biquad coeffs every 32 frames
        private const val SOUND_COUNT = 9
    }

    // Independent left/right xorshift PRNGs for authentic decorrelated binaural stereo beds.
    private class Rng(seed: Int) {
        private var s = if (seed != 0) seed else 0x6D2B79F5

        fun nextFloat(): Float {
            var n = s
            n = n xor (n shl 13)
            n = n xor (n ushr 17)
            n = n xor (n shl 5)
            s = n
            return n * (1f / 2147483648f)
        }

        fun nextUnit(): Float = (nextFloat() + 1f) * 0.5f
    }

    // Paul Kellet 7-pole pink noise filter (-3 dB/oct across audible spectrum).
    private class PinkNoise(private val rng: Rng) {
        private var b0 = 0f
        private var b1 = 0f
        private var b2 = 0f
        private var b3 = 0f
        private var b4 = 0f
        private var b5 = 0f
        private var b6 = 0f

        fun next(): Float {
            val w = rng.nextFloat()
            b0 = 0.99886f * b0 + w * 0.0555179f
            b1 = 0.99332f * b1 + w * 0.0750759f
            b2 = 0.96900f * b2 + w * 0.1538520f
            b3 = 0.86650f * b3 + w * 0.3104856f
            b4 = 0.55000f * b4 + w * 0.5329522f
            b5 = -0.7616f * b5 - w * 0.0168980f
            val out = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362f) * 0.11f
            b6 = w * 0.115926f
            return out
        }
    }

    // Smooth 1-pole filter (exact coefficient from cutoff Hz at 48 kHz).
    private class OnePole(cutoffHz: Float) {
        private val a = (1.0 - exp(-TWO_PI * cutoffHz / RATE)).toFloat()
        private var y = 0f

        fun lowpass(x: Float): Float {
            y += (x - y) * a
            return y
        }

        fun highpass(x: Float): Float {
            y += (x - y) * a
            return x - y
        }
    }

    // Direct Form II Transposed 2nd-order Biquad filter for musical spectral sculpting.
    private class Biquad {
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private var z1 = 0f
        private var z2 = 0f

        fun setLowpass(freqHz: Float, q: Float = 0.7071f) {
            val w0 = TWO_PI * freqHz.coerceIn(20f, RATE * 0.45f) / RATE
            val c = cos(w0)
            val s = sin(w0)
            val alpha = s / (2.0 * q)
            val invA0 = 1.0 / (1.0 + alpha)
            val oneMinusC = 1.0 - c
            b0 = (oneMinusC * 0.5 * invA0).toFloat()
            b1 = (oneMinusC * invA0).toFloat()
            b2 = b0
            a1 = (-2.0 * c * invA0).toFloat()
            a2 = ((1.0 - alpha) * invA0).toFloat()
        }

        fun setBandpass(freqHz: Float, q: Float = 1.2f) {
            val w0 = TWO_PI * freqHz.coerceIn(40f, RATE * 0.45f) / RATE
            val c = cos(w0)
            val s = sin(w0)
            val alpha = s / (2.0 * q)
            val invA0 = 1.0 / (1.0 + alpha)
            b0 = (alpha * invA0).toFloat()
            b1 = 0f
            b2 = -b0
            a1 = (-2.0 * c * invA0).toFloat()
            a2 = ((1.0 - alpha) * invA0).toFloat()
        }

        fun setHighpass(freqHz: Float, q: Float = 0.7071f) {
            val w0 = TWO_PI * freqHz.coerceIn(20f, RATE * 0.45f) / RATE
            val c = cos(w0)
            val s = sin(w0)
            val alpha = s / (2.0 * q)
            val invA0 = 1.0 / (1.0 + alpha)
            val onePlusC = 1.0 + c
            b0 = (onePlusC * 0.5 * invA0).toFloat()
            b1 = (-onePlusC * invA0).toFloat()
            b2 = b0
            a1 = (-2.0 * c * invA0).toFloat()
            a2 = ((1.0 - alpha) * invA0).toFloat()
        }

        fun process(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    // DC blocking filter (~18 Hz HPF) guaranteeing zero DC offset & zero start/stop pops.
    private class DcBlocker {
        private var x1 = 0f
        private var y1 = 0f

        fun process(x: Float): Float {
            val y = x - x1 + 0.9976f * y1
            x1 = x
            y1 = y
            return y
        }

        fun reset() {
            x1 = 0f
            y1 = 0f
        }
    }

    // Smooth oscillator (parabolic sine approximation for LFOs, zero alloc).
    private class Lfo(hz: Double, initialPhase: Double = 0.0) {
        private val step = hz / RATE
        private var phase = initialPhase

        fun next(): Float {
            phase += step
            if (phase >= 1.0) phase -= 1.0
            val t = phase.toFloat() * 2f - 1f
            val x = 4f * t * (1f - abs(t))
            return x * (0.775f + 0.225f * abs(x))
        }
    }

    // Polyphonic stereo Minnaert water-droplet / bubble resonator bank (zero voice stealing clicks).
    private class DropletBank(private val voices: Int) {
        private val phase = FloatArray(voices)
        private val freq = FloatArray(voices)
        private val chirp = FloatArray(voices)
        private val env = FloatArray(voices)
        private val decay = FloatArray(voices)
        private val panL = FloatArray(voices)
        private val panR = FloatArray(voices)
        private var cursor = 0

        fun trigger(
            startHz: Float,
            chirpRate: Float,
            amp: Float,
            decayPerSample: Float,
            pan: Float, // -1 (left) .. +1 (right)
        ) {
            // Prefer silent slot first, else round-robin
            var slot = -1
            for (i in 0 until voices) {
                if (env[i] < 0.0005f) {
                    slot = i
                    break
                }
            }
            if (slot < 0) {
                slot = cursor
                cursor = (cursor + 1) % voices
            }
            phase[slot] = 0f
            freq[slot] = startHz / RATE
            chirp[slot] = chirpRate
            env[slot] = amp
            decay[slot] = decayPerSample
            val angle = ((pan.coerceIn(-1f, 1f) + 1f) * 0.25 * PI)
            panL[slot] = cos(angle).toFloat()
            panR[slot] = sin(angle).toFloat()
        }

        var outL = 0f
        var outR = 0f

        fun step() {
            var sl = 0f
            var sr = 0f
            for (i in 0 until voices) {
                val e = env[i]
                if (e > 0.0003f) {
                    val p = phase[i] + freq[i]
                    phase[i] = if (p >= 1f) p - 1f else p
                    val nextFreq = freq[i] * chirp[i]
                    freq[i] = if (nextFreq > 0.35f) 0.35f else nextFreq
                    val t = phase[i] * 2f - 1f
                    val s = 4f * t * (1f - abs(t))
                    val v = s * (0.775f + 0.225f * abs(s)) * e
                    sl += v * panL[i]
                    sr += v * panR[i]
                    env[i] = e * decay[i]
                }
            }
            outL = sl
            outR = sr
        }
    }

    private val baseSeed = if (seed != 0) seed else 0x51A7F00D
    private val rngL = Rng(baseSeed xor 0x13579BDF)
    private val rngR = Rng(baseSeed xor 0x2468ACE1)
    private val rngEvt = Rng(baseSeed xor 0x7F4A7C15)

    // Reusable stereo scratch output from each active generator
    private var genL = 0f
    private var genR = 0f

    // =========================================================================
    // 0. RAIL — Authentic stereo dual-bogie train journey
    // =========================================================================
    private val railPinkL = PinkNoise(rngL)
    private val railPinkR = PinkNoise(rngR)
    private val railSubL = OnePole(125f)
    private val railSubR = OnePole(125f)
    private val railCabinL = Biquad().apply { setLowpass(460f, 0.72f) }
    private val railCabinR = Biquad().apply { setLowpass(460f, 0.72f) }
    private val railAirL = Biquad().apply { setBandpass(1450f, 0.85f) }
    private val railAirR = Biquad().apply { setBandpass(1520f, 0.85f) }
    private val railThumpFilter = Biquad().apply { setLowpass(145f, 1.35f) }
    private val railClickFilter = Biquad().apply { setBandpass(980f, 2.2f) }
    private val railSpeedLfo = Lfo(0.051)
    private val railSwayLfo = Lfo(0.21, 0.3)
    private val railHum1 = Lfo(58.5)
    private val railHum2 = Lfo(117.0, 0.25)
    private var railPhase = 0.0
    private var railJointThump = 0f
    private var railJointClick = 0f
    private var railJointPan = 0f

    private fun renderRail() {
        val old = railPhase
        val cadence = 0.78 + 0.028 * railSpeedLfo.next()
        railPhase += cadence / RATE
        if (railPhase >= 1.0) {
            railPhase -= 1.0
            railJointThump = 1.0f
            railJointClick = 0.85f
            railJointPan = -0.22f
        } else if (old < 0.145 && railPhase >= 0.145) {
            railJointThump = 0.76f
            railJointClick = 0.65f
            railJointPan = 0.20f
        } else if (old < 0.48 && railPhase >= 0.48) {
            railJointThump = 0.86f
            railJointClick = 0.72f
            railJointPan = 0.18f
        } else if (old < 0.625 && railPhase >= 0.625) {
            railJointThump = 0.66f
            railJointClick = 0.52f
            railJointPan = -0.16f
        }
        railJointThump *= 0.99915f
        railJointClick *= 0.9972f

        val pL = railPinkL.next()
        val pR = railPinkR.next()
        val sway = railSwayLfo.next() * 0.07f
        val bedL =
            railSubL.lowpass(pL) * 2.05f +
                railCabinL.process(pL) * (0.68f + sway) +
                railAirL.process(pL) * 0.16f
        val bedR =
            railSubR.lowpass(pR) * 2.05f +
                railCabinR.process(pR) * (0.68f - sway) +
                railAirR.process(pR) * 0.16f

        val hum = railHum1.next() * 0.022f + railHum2.next() * 0.009f
        val wn = rngEvt.nextFloat()
        val thump = railThumpFilter.process(wn) * railJointThump * 2.25f
        val click = railClickFilter.process(wn) * railJointClick * 0.65f
        val panL = 0.5f - railJointPan
        val panR = 0.5f + railJointPan

        genL = (bedL + hum + thump + click * panL) * 0.98f
        genR = (bedR + hum + thump + click * panR) * 0.98f
    }

    // =========================================================================
    // 1. NIGHT_TRAIN — Cozy sleeper-cabin rail + gentle rain on window glass
    // =========================================================================
    private val ntPinkL = PinkNoise(rngL)
    private val ntPinkR = PinkNoise(rngR)
    private val ntCabinL = Biquad().apply { setLowpass(290f, 0.75f) }
    private val ntCabinR = Biquad().apply { setLowpass(290f, 0.75f) }
    private val ntGlassRainL = Biquad().apply { setBandpass(1850f, 0.62f) }
    private val ntGlassRainR = Biquad().apply { setBandpass(2050f, 0.62f) }
    private val ntThumpFilter = Biquad().apply { setLowpass(118f, 1.25f) }
    private val ntDrops = DropletBank(5)
    private val ntSpeedLfo = Lfo(0.043, 0.4)
    private val ntWindLfo = Lfo(0.067, 0.7)
    private var ntPhase = 0.0
    private var ntJoint = 0f

    private fun renderNightTrain() {
        val old = ntPhase
        ntPhase += (0.66 + 0.02 * ntSpeedLfo.next()) / RATE
        if (ntPhase >= 1.0) {
            ntPhase -= 1.0
            ntJoint = 0.85f
        } else if (old < 0.16 && ntPhase >= 0.16) {
            ntJoint = 0.62f
        } else if (old < 0.52 && ntPhase >= 0.52) {
            ntJoint = 0.72f
        } else if (old < 0.68 && ntPhase >= 0.68) {
            ntJoint = 0.50f
        }
        ntJoint *= 0.99925f

        val pL = ntPinkL.next()
        val pR = ntPinkR.next()
        val wind = 0.90f + 0.14f * ntWindLfo.next()
        val cabinL = ntCabinL.process(pL) * 1.48f
        val cabinR = ntCabinR.process(pR) * 1.48f
        val thump = ntThumpFilter.process(rngEvt.nextFloat()) * ntJoint * 1.55f

        val rainL = ntGlassRainL.process(pL) * 0.66f * wind
        val rainR = ntGlassRainR.process(pR) * 0.66f * wind

        // Soft glass-pane raindrop taps
        if (rngEvt.nextUnit() > 0.99935f) {
            val hz = 900f + rngEvt.nextUnit() * 1400f
            val amp = 0.032f + rngEvt.nextUnit() * 0.042f
            val pan = rngEvt.nextFloat() * 0.85f
            ntDrops.trigger(hz, 1.00018f, amp, 0.9968f, pan)
        }
        ntDrops.step()

        genL = (cabinL + thump + rainL + ntDrops.outL) * 1.50f
        genR = (cabinR + thump + rainR + ntDrops.outR) * 1.50f
    }

    // =========================================================================
    // 2. RAIN — Velvety stereo rainfall + 6-voice Minnaert droplet pool
    // =========================================================================
    private val rainPinkL = PinkNoise(rngL)
    private val rainPinkR = PinkNoise(rngR)
    private val rainWarmL = Biquad().apply { setLowpass(540f, 0.707f) }
    private val rainWarmR = Biquad().apply { setLowpass(540f, 0.707f) }
    private val rainCurtainL = Biquad().apply { setLowpass(4600f, 0.65f) }
    private val rainCurtainR = Biquad().apply { setLowpass(4800f, 0.65f) }
    private val rainMistL = Biquad().apply { setBandpass(2600f, 0.75f) }
    private val rainMistR = Biquad().apply { setBandpass(2850f, 0.75f) }
    private val rainSwellLfo = Lfo(0.058, 0.15)
    private val rainPanLfo = Lfo(0.037, 0.6)
    private val rainDrops = DropletBank(6)

    private fun renderRain() {
        val pL = rainPinkL.next()
        val pR = rainPinkR.next()
        val swell = 0.93f + 0.09f * rainSwellLfo.next()
        val breezeTilt = rainPanLfo.next() * 0.06f

        val bedL =
            (rainWarmL.process(pL) * 0.72f +
                rainCurtainL.process(pL) * (0.64f + breezeTilt) +
                rainMistL.process(pL) * 0.24f) * swell
        val bedR =
            (rainWarmR.process(pR) * 0.72f +
                rainCurtainR.process(pR) * (0.64f - breezeTilt) +
                rainMistR.process(pR) * 0.24f) * swell

        // Polyphonic stereo raindrops with subtle natural Minnaert chirp
        if (rngEvt.nextUnit() > 0.99895f) {
            val hz = 750f + rngEvt.nextUnit() * 1950f
            val amp = 0.038f + rngEvt.nextUnit() * 0.055f
            val decay = 0.9955f + rngEvt.nextUnit() * 0.0028f
            val pan = rngEvt.nextFloat() * 0.92f
            rainDrops.trigger(hz, 1.00024f, amp, decay, pan)
        }
        rainDrops.step()

        genL = (bedL + rainDrops.outL) * 1.65f
        genR = (bedR + rainDrops.outR) * 1.65f
    }

    // =========================================================================
    // 3. SURF — Stereo rolling coastal waves + receding foam shingle hiss
    // =========================================================================
    private val surfPinkL = PinkNoise(rngL)
    private val surfPinkR = PinkNoise(rngR)
    private val surfSwellL = OnePole(145f)
    private val surfSwellR = OnePole(145f)
    private val surfBodyL = Biquad().apply { setLowpass(520f, 0.75f) }
    private val surfBodyR = Biquad().apply { setLowpass(520f, 0.75f) }
    private val surfFoamL = Biquad().apply { setBandpass(2800f, 0.68f) }
    private val surfFoamR = Biquad().apply { setBandpass(3050f, 0.68f) }
    private val surfLfo1 = Lfo(0.089)
    private val surfLfo2 = Lfo(0.137, 0.37)
    private val surfLfo3 = Lfo(0.053, 0.71)
    private val surfStereoRoll = Lfo(0.071, 0.2)
    private var surfLagFoam = 0.25f
    private var surfCtrlCount = 0

    private fun renderSurf() {
        val rawWave =
            (0.50f + 0.29f * surfLfo1.next() + 0.14f * surfLfo2.next() + 0.07f * surfLfo3.next())
                .coerceIn(0.05f, 1.0f)
        // Foam lags slightly behind the breaking crest as water recedes over sand/pebbles.
        surfLagFoam += (rawWave * rawWave - surfLagFoam) * 0.000045f
        val roll = surfStereoRoll.next() * 0.18f

        if ((surfCtrlCount++ and CTRL_MASK) == 0) {
            val bodyFreqL = 240f + 980f * (rawWave + roll * 0.4f).coerceIn(0.05f, 1.05f)
            val bodyFreqR = 240f + 980f * (rawWave - roll * 0.4f).coerceIn(0.05f, 1.05f)
            surfBodyL.setLowpass(bodyFreqL, 0.78f)
            surfBodyR.setLowpass(bodyFreqR, 0.78f)
        }

        val pL = surfPinkL.next()
        val pR = surfPinkR.next()
        val wL = (rawWave + roll * 0.35f).coerceIn(0.08f, 1.1f)
        val wR = (rawWave - roll * 0.35f).coerceIn(0.08f, 1.1f)

        val lowL = surfSwellL.lowpass(pL) * (1.35f + 0.65f * wL)
        val lowR = surfSwellR.lowpass(pR) * (1.35f + 0.65f * wR)
        val midL = surfBodyL.process(pL) * (0.38f + 0.85f * wL)
        val midR = surfBodyR.process(pR) * (0.38f + 0.85f * wR)
        val hiL = surfFoamL.process(pL) * (0.08f + 0.62f * surfLagFoam)
        val hiR = surfFoamR.process(pR) * (0.08f + 0.62f * surfLagFoam)

        genL = (lowL + midL + hiL) * 1.08f
        genR = (lowR + midR + hiR) * 1.08f
    }

    // =========================================================================
    // 4. FIRE — Warm hearth rumble + flickering flames + stereo wood crackles
    // =========================================================================
    private val firePinkL = PinkNoise(rngL)
    private val firePinkR = PinkNoise(rngR)
    private val fireSubL = OnePole(115f)
    private val fireSubR = OnePole(115f)
    private val fireFlameL = Biquad().apply { setBandpass(380f, 0.65f) }
    private val fireFlameR = Biquad().apply { setBandpass(420f, 0.65f) }
    private val firePopBp = Biquad().apply { setBandpass(1750f, 2.4f) }
    private val fireSparkHp = Biquad().apply { setBandpass(4600f, 1.6f) }
    private val fireBreathLfo = Lfo(0.19, 0.1)
    private val fireFlickerLfo = Lfo(1.37, 0.4)
    private val fireFlicker2Lfo = Lfo(2.83, 0.7)
    private var firePopEnv = 0f
    private var firePopPan = 0f
    private var fireSparkEnv = 0f
    private var fireSparkPan = 0f

    private fun renderFire() {
        val pL = firePinkL.next()
        val pR = firePinkR.next()

        val breath = 0.88f + 0.16f * fireBreathLfo.next()
        val flicker =
            (0.82f + 0.18f * fireFlickerLfo.next() + 0.11f * fireFlicker2Lfo.next())
                .coerceIn(0.45f, 1.25f)

        val baseL = fireSubL.lowpass(pL) * 2.35f * breath + fireFlameL.process(pL) * 0.92f * flicker
        val baseR = fireSubR.lowpass(pR) * 2.35f * breath + fireFlameR.process(pR) * 0.92f * flicker

        // Organic wood pops (warm timber snap) & bright resin sparks (short bursts)
        val roll = rngEvt.nextUnit()
        if (roll > 0.99968f) {
            firePopEnv = 0.65f + rngEvt.nextUnit() * 0.75f
            firePopPan = rngEvt.nextFloat() * 0.78f
        } else if (roll < 0.00055f) {
            fireSparkEnv = 0.55f + rngEvt.nextUnit() * 0.85f
            fireSparkPan = rngEvt.nextFloat() * 0.88f
        }
        firePopEnv *= 0.9945f
        fireSparkEnv *= 0.986f

        val wn = rngEvt.nextFloat()
        val pop = firePopBp.process(wn) * firePopEnv * 1.45f
        val spark = fireSparkHp.process(wn) * fireSparkEnv * 1.15f
        val popL = pop * (0.5f - firePopPan * 0.45f)
        val popR = pop * (0.5f + firePopPan * 0.45f)
        val spL = spark * (0.5f - fireSparkPan * 0.45f)
        val spR = spark * (0.5f + fireSparkPan * 0.45f)

        genL = (baseL + popL + spL) * 1.32f
        genR = (baseR + popR + spR) * 1.32f
    }

    // =========================================================================
    // 5. FOREST — Sweeping stereo pine canopy wind + delicate sunlit leaf rustle
    // =========================================================================
    private val forestPinkL = PinkNoise(rngL)
    private val forestPinkR = PinkNoise(rngR)
    private val forestDeepL = OnePole(240f)
    private val forestDeepR = OnePole(240f)
    private val forestWindL = Biquad().apply { setBandpass(520f, 1.55f) }
    private val forestWindR = Biquad().apply { setBandpass(540f, 1.55f) }
    private val forestLeafL = Biquad().apply { setBandpass(3300f, 0.72f) }
    private val forestLeafR = Biquad().apply { setBandpass(3600f, 0.72f) }
    private val forestGustL = Lfo(0.064, 0.05)
    private val forestGustR = Lfo(0.064, 0.22) // phase-offset so wind sweeps across stereo!
    private val forestSlowLfo = Lfo(0.031, 0.55)
    private var forestCtrlCount = 0

    private fun renderForest() {
        val gL = (0.50f + 0.34f * forestGustL.next() + 0.16f * forestSlowLfo.next()).coerceIn(0.08f, 1f)
        val gR = (0.50f + 0.34f * forestGustR.next() + 0.16f * forestSlowLfo.next()).coerceIn(0.08f, 1f)

        if ((forestCtrlCount++ and CTRL_MASK) == 0) {
            forestWindL.setBandpass(310f + 620f * gL, 1.45f)
            forestWindR.setBandpass(310f + 620f * gR, 1.45f)
        }

        val pL = forestPinkL.next()
        val pR = forestPinkR.next()
        val deepL = forestDeepL.lowpass(pL) * (0.95f + 0.55f * gL)
        val deepR = forestDeepR.lowpass(pR) * (0.95f + 0.55f * gR)
        val canopyL = forestWindL.process(pL) * (0.52f + 1.05f * gL)
        val canopyR = forestWindR.process(pR) * (0.52f + 1.05f * gR)
        val leafL = forestLeafL.process(pL) * (0.09f + 0.44f * gL * gL)
        val leafR = forestLeafR.process(pR) * (0.09f + 0.44f * gR * gR)

        genL = (deepL + canopyL + leafL) * 1.78f
        genR = (deepR + canopyR + leafR) * 1.78f
    }

    // =========================================================================
    // 6. STREAM — Babbling mountain brook + 6-voice Minnaert bubble chorus
    // =========================================================================
    private val streamPinkL = PinkNoise(rngL)
    private val streamPinkR = PinkNoise(rngR)
    private val streamBedL = Biquad().apply { setBandpass(680f, 0.58f) }
    private val streamBedR = Biquad().apply { setBandpass(730f, 0.58f) }
    private val streamSparkleL = Biquad().apply { setBandpass(2350f, 0.72f) }
    private val streamSparkleR = Biquad().apply { setBandpass(2550f, 0.72f) }
    private val streamEddyL = Lfo(0.41, 0.1)
    private val streamEddyR = Lfo(0.53, 0.6)
    private val streamBubbles = DropletBank(6)

    private fun renderStream() {
        val pL = streamPinkL.next()
        val pR = streamPinkR.next()
        val eL = 0.88f + 0.16f * streamEddyL.next()
        val eR = 0.88f + 0.16f * streamEddyR.next()

        val flowL = (streamBedL.process(pL) * 1.18f + streamSparkleL.process(pL) * 0.44f) * eL
        val flowR = (streamBedR.process(pR) * 1.18f + streamSparkleR.process(pR) * 0.44f) * eR

        // Sparkling pebble-stream bubbles with fast rising Minnaert chirp
        if (rngEvt.nextUnit() > 0.9981f) {
            val hz = 480f + rngEvt.nextUnit() * 1450f
            val amp = 0.042f + rngEvt.nextUnit() * 0.052f
            val decay = 0.9962f + rngEvt.nextUnit() * 0.0020f
            val pan = rngEvt.nextFloat() * 0.90f
            streamBubbles.trigger(hz, 1.00042f, amp, decay, pan)
        }
        streamBubbles.step()

        genL = (flowL + streamBubbles.outL) * 2.32f
        genR = (flowR + streamBubbles.outR) * 2.32f
    }

    // =========================================================================
    // 7. NIGHT — Warm twilight meadow breeze + soft stereo distant crickets
    // =========================================================================
    private val nightPinkL = PinkNoise(rngL)
    private val nightPinkR = PinkNoise(rngR)
    private val nightAirL = Biquad().apply { setLowpass(640f, 0.68f) }
    private val nightAirR = Biquad().apply { setLowpass(670f, 0.68f) }
    private val nightShimmerL = Biquad().apply { setBandpass(1800f, 0.8f) }
    private val nightShimmerR = Biquad().apply { setBandpass(1950f, 0.8f) }
    private val nightBreezeLfo = Lfo(0.052, 0.25)
    private val cricket1Carrier = Lfo(3920.0)
    private val cricket1Pulse = Lfo(19.5)
    private val cricket1Phrase = Lfo(0.68, 0.1)
    private val cricket2Carrier = Lfo(4260.0, 0.4)
    private val cricket2Pulse = Lfo(17.2, 0.3)
    private val cricket2Phrase = Lfo(0.51, 0.65)
    private val cricketSoftLpfL = OnePole(4600f)
    private val cricketSoftLpfR = OnePole(4600f)

    private fun renderNight() {
        val pL = nightPinkL.next()
        val pR = nightPinkR.next()
        val breeze = 0.88f + 0.16f * nightBreezeLfo.next()
        val bedL = (nightAirL.process(pL) * 1.15f + nightShimmerL.process(pL) * 0.12f) * breeze
        val bedR = (nightAirR.process(pR) * 1.15f + nightShimmerR.process(pR) * 0.12f) * breeze

        // Distant, smooth, non-piercing cricket trills with organic phrasing rests
        val ph1 = cricket1Phrase.next()
        val gate1 = ((ph1 - 0.12f) * 1.6f).coerceIn(0f, 1f)
        val env1 = gate1 * ((cricket1Pulse.next() + 1f) * 0.5f)
        val c1 = cricket1Carrier.next() * env1 * 0.038f

        val ph2 = cricket2Phrase.next()
        val gate2 = ((ph2 - 0.20f) * 1.7f).coerceIn(0f, 1f)
        val env2 = gate2 * ((cricket2Pulse.next() + 1f) * 0.5f)
        val c2 = cricket2Carrier.next() * env2 * 0.032f

        val crL = cricketSoftLpfL.lowpass(c1 * 0.82f + c2 * 0.28f)
        val crR = cricketSoftLpfR.lowpass(c1 * 0.28f + c2 * 0.82f)

        genL = (bedL + crL) * 2.08f
        genR = (bedR + crR) * 2.08f
    }

    // =========================================================================
    // 8. BROWN — Studio-grade stereo warm brown/pink focus cocoon
    // =========================================================================
    private val brownPinkL = PinkNoise(rngL)
    private val brownPinkR = PinkNoise(rngR)
    private var brownIntL = 0f
    private var brownIntR = 0f
    private val brownHpL = Biquad().apply { setHighpass(38f, 0.707f) }
    private val brownHpR = Biquad().apply { setHighpass(38f, 0.707f) }
    private val brownLpL = Biquad().apply { setLowpass(2400f, 0.65f) }
    private val brownLpR = Biquad().apply { setLowpass(2400f, 0.65f) }
    private val brownBreathLfo = Lfo(0.038, 0.2)

    private fun renderBrown() {
        val wL = rngL.nextFloat()
        val wR = rngR.nextFloat()
        brownIntL = brownIntL * 0.986f + wL * 0.078f
        brownIntR = brownIntR * 0.986f + wR * 0.078f
        val breath = 0.96f + 0.04f * brownBreathLfo.next()
        val mixL = brownLpL.process(brownHpL.process(brownIntL * 1.45f + brownPinkL.next() * 0.32f))
        val mixR = brownLpR.process(brownHpR.process(brownIntR * 1.45f + brownPinkR.next() * 0.32f))
        genL = mixL * 0.84f * breath
        genR = mixR * 0.84f * breath
    }

    // =========================================================================
    // Master Mixer: equal-power crossfade, smooth volume, DC block, soft clip
    // =========================================================================
    private val gains = FloatArray(SOUND_COUNT)
    private val fadeStep = 1f / (RATE * 0.72f)
    private var currentVolume = 1f
    private val volumeSmooth = 1f / (RATE * 0.025f) // ~25 ms zipper-free volume ramp
    private val dcL = DcBlocker()
    private val dcR = DcBlocker()

    private fun soundIndex(sound: Sound): Int =
        when (sound) {
            Sound.RAIL -> 0
            Sound.NIGHT_TRAIN -> 1
            Sound.RAIN -> 2
            Sound.SURF -> 3
            Sound.FIRE -> 4
            Sound.FOREST -> 5
            Sound.STREAM -> 6
            Sound.NIGHT -> 7
            Sound.BROWN -> 8
            Sound.MUTE -> -1
        }

    private fun softClip(x: Float): Float {
        // Rational Padé tanh approximation: ultra-transparent below 0.6, smooth saturation at peaks.
        val c = x.coerceIn(-2.8f, 2.8f)
        val c2 = c * c
        return c * (27f + c2) / (27f + 9f * c2)
    }

    fun render(sound: Sound, dst: ShortArray, volume: Float = 1f) {
        val target = soundIndex(sound)
        val targetVol = volume.coerceIn(0f, 1f)
        val frames = dst.size / CHANNELS
        var outIdx = 0
        for (f in 0 until frames) {
            // Smooth zipper-free master volume tracking
            val dv = targetVol - currentVolume
            if (abs(dv) > 0.0001f) currentVolume += dv * volumeSmooth else currentVolume = targetVol

            var sumL = 0f
            var sumR = 0f
            var anyActive = false
            for (k in 0 until SOUND_COUNT) {
                val g =
                    if (k == target) (gains[k] + fadeStep).coerceAtMost(1f)
                    else (gains[k] - fadeStep).coerceAtLeast(0f)
                gains[k] = g
                if (g > 0f) {
                    anyActive = true
                    when (k) {
                        0 -> renderRail()
                        1 -> renderNightTrain()
                        2 -> renderRain()
                        3 -> renderSurf()
                        4 -> renderFire()
                        5 -> renderForest()
                        6 -> renderStream()
                        7 -> renderNight()
                        else -> renderBrown()
                    }
                    // Equal-power crossfade; skip sqrt in steady state (99.9% of frames).
                    if (g >= 1f) {
                        sumL += genL
                        sumR += genR
                    } else {
                        val w = sqrt(g)
                        sumL += genL * w
                        sumR += genR * w
                    }
                }
            }
            if (!anyActive) {
                dcL.reset()
                dcR.reset()
                dst[outIdx++] = 0
                dst[outIdx++] = 0
            } else {
                val vol = currentVolume * 0.56f
                val dL = dcL.process(sumL)
                val dR = dcR.process(sumR)
                // Gentle binaural crossfeed (~18%) for natural spacious headphone comfort without L/R split.
                val l = softClip((dL * 0.90f + dR * 0.18f) * vol)
                val r = softClip((dR * 0.90f + dL * 0.18f) * vol)
                dst[outIdx++] = (l * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                dst[outIdx++] = (r * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            }
        }
    }
}

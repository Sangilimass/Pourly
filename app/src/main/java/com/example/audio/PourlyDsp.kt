package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure Kotlin procedural DSP synthesizer for Pourly's crystal-glass & bubbly-water soundscape.
 *
 * Key center: Bright C major 9 / pentatonic (G major 9 in calm mode).
 * Zero Android SDK dependencies so every waveform can be unit-tested on the JVM.
 */
object PourlyDsp {
    const val SAMPLE_RATE: Int = 44100

    private val brightChainScale = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.00, 1046.50) // C5..C6
    private val calmChainScale = doubleArrayOf(392.00, 440.00, 493.88, 587.33, 659.25, 783.99)   // G4..G5

    /** Crystal bottle tap & lift: resonant glass partials + sympathetic water shimmer. */
    fun renderSelect(fillRatio: Float, calm: Boolean, seed: Long = 17L): FloatArray {
        val fill = fillRatio.coerceIn(0f, 1f)
        val baseFreq = if (calm) 840.0 - fill * 310.0 else 1020.0 - fill * 380.0
        val durSec = 0.22
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bp = BiquadBandPass(centerHz = if (calm) 2200.0 else 3100.0, q = 2.4)

        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            // Crisp fingertip transient through bandpass
            val tapNoise = bp.process(rng.nextDouble(-1.0, 1.0)) * exp(-t * 165.0) * 0.42
            // Borosilicate glass modal partials (1.0, 2.756, 5.404) with slight liquid damping
            val damp = 20.0 + fill * 11.0
            val p1 = sin(2.0 * PI * baseFreq * t) * exp(-t * damp) * 0.50
            val p2 = sin(2.0 * PI * baseFreq * 2.756 * t) * exp(-t * (damp * 1.9)) * (if (calm) 0.11 else 0.17)
            val p3 = sin(2.0 * PI * baseFreq * 5.404 * t) * exp(-t * (damp * 3.4)) * (if (calm) 0.03 else 0.065)
            // Subtle liquid body shimmer (more audible when bottle holds more water)
            val shimmer = sin(2.0 * PI * (baseFreq * 1.498) * t) * exp(-t * 26.0) * (0.04 + fill * 0.06)
            buf[i] = (p1 + p2 + p3 + shimmer + tapNoise).toFloat()
        }
        // Tiny upward water-blink inside the lifted neck
        addBubble(buf, startSec = 0.018, durSec = 0.055, startHz = 620.0 + fill * 220.0, ratio = 1.48, gain = 0.13)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.025)
    }

    /** Soft grounded glass set-down with a delicate double-bounce settle. */
    fun renderDeselect(fillRatio: Float, calm: Boolean): FloatArray {
        val fill = fillRatio.coerceIn(0f, 1f)
        val durSec = 0.14
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val f0 = (if (calm) 340.0 else 410.0) - fill * 95.0
        addChirpTone(buf, startSec = 0.0, durSec = 0.075, startHz = f0, endHz = f0 * 0.58, decay = 42.0, gain = 0.42)
        // Tiny secondary surface bounce 28ms later
        addChirpTone(buf, startSec = 0.028, durSec = 0.055, startHz = f0 * 0.86, endHz = f0 * 0.52, decay = 56.0, gain = 0.18)
        // Gentle downward water wobble
        addBubble(buf, startSec = 0.012, durSec = 0.048, startHz = 440.0 - fill * 70.0, ratio = 0.82, gain = 0.08)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.018)
    }

    /** Realistic bubbly pour: rising bandpass stream + Minnaert bubble train + settling droplets. */
    fun renderPour(amount: Int, destFillStart: Float, durationMs: Long, calm: Boolean, seed: Long = 29L): FloatArray {
        val fill = destFillStart.coerceIn(0f, 1f)
        val durSec = (durationMs / 1000.0).coerceIn(0.30, 1.25)
        val tailSec = 0.16
        val n = (SAMPLE_RATE * (durSec + tailSec)).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bpStream = BiquadBandPass(centerHz = 650.0, q = 1.8)
        val bpFizz = BiquadBandPass(centerHz = 2800.0, q = 1.3)

        val streamGain = if (calm) 0.28 else 0.36
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            if (t > durSec) break
            val p = (t / durSec).coerceIn(0.0, 1.0)
            val attack = (t / 0.045).coerceIn(0.0, 1.0)
            val release = ((durSec - t) / 0.085).coerceIn(0.0, 1.0)
            val env = attack * release

            // Cavity resonance rises organically as bottle fills
            val cavityHz = 540.0 + fill * 420.0 + p * (amount.coerceIn(1, 5) * 165.0)
            bpStream.update(centerHz = cavityHz, q = 2.0)
            val white = rng.nextDouble(-1.0, 1.0)
            val stream = bpStream.process(white) * streamGain * env

            // Crisp micro-fizz aeration layer
            val fizzHz = 2400.0 + fill * 900.0 + p * 850.0
            bpFizz.update(centerHz = fizzHz, q = 1.4)
            val fizz = bpFizz.process(rng.nextDouble(-1.0, 1.0)) * (if (calm) 0.06 else 0.11) * env

            buf[i] = (stream + fizz).toFloat()
        }

        // Randomized Minnaert bubble train (sounds unmistakably wet and lively)
        val bubbleCount = (amount * 2 + 4).coerceIn(5, 13)
        val startWindow = 0.03
        val span = (durSec - 0.10).coerceAtLeast(0.12)
        for (b in 0 until bubbleCount) {
            val p = (b + rng.nextDouble(0.1, 0.9)) / bubbleCount
            val bStart = startWindow + p * span
            val baseHz = 270.0 + fill * 185.0 + p * 280.0 + rng.nextDouble(-45.0, 65.0)
            val bDur = rng.nextDouble(0.038, 0.072)
            val ratio = rng.nextDouble(1.42, 1.85)
            val gain = rng.nextDouble(0.10, 0.20) * (if (calm) 0.80 else 1.0)
            addBubble(buf, startSec = bStart, durSec = bDur, startHz = baseHz, ratio = ratio, gain = gain)
        }

        // Settling double droplet "plink-plop" right as stream pinches off
        val dropBase = 760.0 + fill * 360.0 + amount * 55.0
        addBubble(buf, startSec = (durSec - 0.05).coerceAtLeast(0.05), durSec = 0.085, startHz = dropBase, ratio = 1.95, gain = 0.22)
        addBubble(buf, startSec = (durSec + 0.035).coerceAtLeast(0.10), durSec = 0.070, startHz = dropBase * 1.24, ratio = 1.75, gain = 0.13)

        applyShimmerEcho(buf, delayMs = 46, feedback = 0.18, mix = 0.14)
        return finalize(buf, fadeInSec = 0.004, fadeOutSec = 0.03)
    }

    /** Signature vacuum cork seal pop + ascending marimba/celesta chime chain. */
    fun renderBottleComplete(chainStep: Int, calm: Boolean, seed: Long = 41L): FloatArray {
        val scale = if (calm) calmChainScale else brightChainScale
        val root = scale[chainStep.coerceAtLeast(0) % scale.size]
        val durSec = 0.85
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bpCork = BiquadBandPass(centerHz = 1250.0, q = 3.2)

        // 1. Hollow-neck vacuum cork pop (thump + crisp squeak + tiny seal rebound)
        var corkPhase = 0.0
        for (i in 0 until (SAMPLE_RATE * 0.09).toInt().coerceAtMost(n)) {
            val t = i.toDouble() / SAMPLE_RATE
            val popFreq = 185.0 + 490.0 * (1.0 - exp(-t * 42.0))
            corkPhase += 2.0 * PI * popFreq / SAMPLE_RATE
            val thump = sin(corkPhase) * exp(-t * 52.0) * 0.48
            val squeak = bpCork.process(rng.nextDouble(-1.0, 1.0)) * exp(-t * 95.0) * 0.34
            buf[i] += (thump + squeak).toFloat()
        }
        addBubble(buf, startSec = 0.025, durSec = 0.06, startHz = 360.0, ratio = 1.7, gain = 0.15)

        // 2. Warm marimba root + crystalline fifth + sparkling octave halo
        val sparkleGain = if (calm) 0.10 else 0.18
        addBellTone(buf, startSec = 0.038, durSec = 0.65, freq = root, decay = 5.4, gain = 0.40, overtoneMix = 0.22)
        addBellTone(buf, startSec = 0.088, durSec = 0.58, freq = root * 1.498, decay = 6.2, gain = 0.24, overtoneMix = 0.28)
        addBellTone(buf, startSec = 0.138, durSec = 0.62, freq = root * 2.0, decay = 5.0, gain = sparkleGain, overtoneMix = 0.36)

        applyShimmerEcho(buf, delayMs = 68, feedback = 0.28, mix = 0.24)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.04)
    }

    /** Sunny glass-harp & celesta fanfare with celebratory droplet sparkles. */
    fun renderWin(calm: Boolean, seed: Long = 53L): FloatArray {
        val notes = if (calm) {
            doubleArrayOf(392.00, 493.88, 587.33, 739.99, 880.00, 1174.66) // Gmaj9
        } else {
            doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66, 1567.98) // Cmaj9
        }
        val stepSec = if (calm) 0.095 else 0.080
        val durSec = notes.size * stepSec + 1.05
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)

        notes.forEachIndexed { idx, freq ->
            val start = idx * stepSec
            val isTop = idx == notes.lastIndex
            addBellTone(
                buf = buf,
                startSec = start,
                durSec = if (isTop) 0.95 else 0.68,
                freq = freq,
                decay = if (isTop) 3.1 else 4.2,
                gain = if (isTop) 0.28 else 0.24,
                overtoneMix = if (calm) 0.20 else 0.34
            )
        }

        // Warm resonant tonic pad under final bell
        val padStart = (notes.size - 1) * stepSec
        addBellTone(buf, padStart, 0.92, notes[0], decay = 2.8, gain = 0.16, overtoneMix = 0.08)
        addBellTone(buf, padStart + 0.02, 0.92, notes[2], decay = 3.0, gain = 0.13, overtoneMix = 0.12)

        // Playful celebratory water-sparkle bubbles after peak note
        for (k in 0 until 4) {
            val s = padStart + 0.06 + k * 0.085
            addBubble(buf, s, 0.075, startHz = rng.nextDouble(820.0, 1280.0), ratio = 1.68, gain = if (calm) 0.06 else 0.10)
        }

        applyShimmerEcho(buf, delayMs = 84, feedback = 0.34, mix = 0.28)
        return finalize(buf, fadeInSec = 0.004, fadeOutSec = 0.06)
    }

    /** Friendly double muted glass-and-rubber knock (clear error feedback without harshness). */
    fun renderInvalid(): FloatArray {
        val durSec = 0.22
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        addChirpTone(buf, startSec = 0.0, durSec = 0.085, startHz = 165.0, endHz = 96.0, decay = 38.0, gain = 0.48)
        addChirpTone(buf, startSec = 0.072, durSec = 0.095, startHz = 138.0, endHz = 82.0, decay = 34.0, gain = 0.38)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.02)
    }

    /** Smooth liquid rewind swirl paired with a soft descending glass interval. */
    fun renderUndo(calm: Boolean, seed: Long = 61L): FloatArray {
        val durSec = 0.26
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bp = BiquadBandPass(centerHz = 1900.0, q = 2.4)

        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = (t / durSec).coerceIn(0.0, 1.0)
            // Reverse suction sweep (high -> mid -> up flicker)
            val hz = 1800.0 - p * 1150.0
            bp.update(centerHz = hz, q = 2.2)
            val swoosh = bp.process(rng.nextDouble(-1.0, 1.0)) * sin(PI * p) * 0.26
            buf[i] += swoosh.toFloat()
        }
        val f1 = if (calm) 587.33 else 659.25
        val f2 = if (calm) 440.00 else 523.25
        addBellTone(buf, startSec = 0.0, durSec = 0.16, freq = f1, decay = 11.0, gain = 0.22, overtoneMix = 0.16)
        addBellTone(buf, startSec = 0.06, durSec = 0.18, freq = f2, decay = 10.0, gain = 0.24, overtoneMix = 0.14)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.025)
    }

    /** Twinkling 3-note fairy-droplet celesta shimmer matching the amber-to-emerald hint arc. */
    fun renderHint(calm: Boolean): FloatArray {
        val notes = if (calm) doubleArrayOf(587.33, 739.99, 880.00) else doubleArrayOf(783.99, 987.77, 1174.66)
        val durSec = 0.62
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        notes.forEachIndexed { idx, freq ->
            addBellTone(
                buf = buf,
                startSec = idx * 0.072,
                durSec = 0.44,
                freq = freq,
                decay = 6.8,
                gain = 0.24 - idx * 0.015,
                overtoneMix = 0.34
            )
        }
        addBubble(buf, startSec = 0.02, durSec = 0.06, startHz = 960.0, ratio = 1.62, gain = 0.09)
        applyShimmerEcho(buf, delayMs = 62, feedback = 0.26, mix = 0.24)
        return finalize(buf, fadeInSec = 0.003, fadeOutSec = 0.03)
    }

    /** Magical upward harp glissando + glistening sparkle burst for Auto-Fill power-up. */
    fun renderAutoFill(calm: Boolean): FloatArray {
        val notes = if (calm) {
            doubleArrayOf(493.88, 587.33, 739.99, 987.77, 1174.66)
        } else {
            doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
        }
        val durSec = 0.68
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        notes.forEachIndexed { idx, freq ->
            addBellTone(buf, idx * 0.048, 0.42, freq, decay = 6.0, gain = 0.22, overtoneMix = 0.35)
        }
        addBubble(buf, startSec = 0.16, durSec = 0.065, startHz = 1040.0, ratio = 1.72, gain = 0.11)
        applyShimmerEcho(buf, delayMs = 54, feedback = 0.28, mix = 0.25)
        return finalize(buf, fadeInSec = 0.003, fadeOutSec = 0.03)
    }

    /** Airy glass bottle conjure: soft upward swell + crisp crystalline triad. */
    fun renderAddTube(calm: Boolean, seed: Long = 73L): FloatArray {
        val durSec = 0.56
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bp = BiquadBandPass(centerHz = 420.0, q = 2.0)
        for (i in 0 until (SAMPLE_RATE * 0.22).toInt()) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.22
            bp.update(centerHz = 360.0 + p * 1450.0, q = 2.2)
            buf[i] += (bp.process(rng.nextDouble(-1.0, 1.0)) * sin(PI * p) * 0.28).toFloat()
        }
        val notes = if (calm) doubleArrayOf(392.00, 587.33, 783.99) else doubleArrayOf(523.25, 783.99, 1046.50)
        notes.forEachIndexed { idx, freq ->
            addBellTone(buf, 0.06 + idx * 0.055, 0.40, freq, decay = 6.4, gain = 0.23, overtoneMix = 0.30)
        }
        addBubble(buf, startSec = 0.05, durSec = 0.075, startHz = 340.0, ratio = 2.05, gain = 0.16)
        applyShimmerEcho(buf, delayMs = 60, feedback = 0.24, mix = 0.20)
        return finalize(buf, fadeInSec = 0.003, fadeOutSec = 0.03)
    }

    /** Breezy forward swoosh + optimistic rising interval for skipping to the next level. */
    fun renderSkip(calm: Boolean, seed: Long = 83L): FloatArray {
        val durSec = 0.48
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bp = BiquadBandPass(centerHz = 500.0, q = 1.6)
        for (i in 0 until (SAMPLE_RATE * 0.26).toInt()) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.26
            bp.update(centerHz = 480.0 + p * 2300.0, q = 1.8)
            buf[i] += (bp.process(rng.nextDouble(-1.0, 1.0)) * sin(PI * p) * 0.26).toFloat()
        }
        val f1 = if (calm) 587.33 else 659.25
        val f2 = if (calm) 783.99 else 987.77
        addBellTone(buf, 0.06, 0.30, f1, decay = 7.5, gain = 0.22, overtoneMix = 0.24)
        addBellTone(buf, 0.13, 0.34, f2, decay = 6.8, gain = 0.24, overtoneMix = 0.30)
        applyShimmerEcho(buf, delayMs = 52, feedback = 0.22, mix = 0.18)
        return finalize(buf, fadeInSec = 0.003, fadeOutSec = 0.025)
    }

    /** Refreshing cool descending water-ripple cascade for restarting a level. */
    fun renderRestart(calm: Boolean, seed: Long = 97L): FloatArray {
        val notes = if (calm) doubleArrayOf(587.33, 493.88, 392.00) else doubleArrayOf(783.99, 659.25, 523.25)
        val durSec = 0.52
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val rng = Random(seed)
        val bp = BiquadBandPass(centerHz = 2200.0, q = 1.9)
        for (i in 0 until (SAMPLE_RATE * 0.24).toInt()) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.24
            bp.update(centerHz = 2200.0 - p * 1450.0, q = 1.9)
            buf[i] += (bp.process(rng.nextDouble(-1.0, 1.0)) * sin(PI * p) * 0.22).toFloat()
        }
        notes.forEachIndexed { idx, freq ->
            addBellTone(buf, idx * 0.068, 0.34, freq, decay = 7.8, gain = 0.24, overtoneMix = 0.20)
        }
        applyShimmerEcho(buf, delayMs = 58, feedback = 0.22, mix = 0.18)
        return finalize(buf, fadeInSec = 0.003, fadeOutSec = 0.028)
    }

    /** Buoyant glossy bubble tap for buttons, switches, and dialog toggles. */
    fun renderToggle(calm: Boolean): FloatArray {
        val durSec = 0.075
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        val f0 = if (calm) 560.0 else 720.0
        addBubble(buf, startSec = 0.0, durSec = 0.062, startHz = f0, ratio = 1.38, gain = 0.34)
        addBellTone(buf, startSec = 0.0, durSec = 0.065, freq = f0 * 1.5, decay = 48.0, gain = 0.14, overtoneMix = 0.18)
        return finalize(buf, fadeInSec = 0.0015, fadeOutSec = 0.012)
    }

    /** Welcoming splash pop + sunny major shimmer when tapping Play. */
    fun renderGameStart(calm: Boolean): FloatArray {
        val durSec = 0.62
        val n = (SAMPLE_RATE * durSec).toInt()
        val buf = FloatArray(n)
        addBubble(buf, startSec = 0.0, durSec = 0.085, startHz = 420.0, ratio = 1.92, gain = 0.26)
        val notes = if (calm) doubleArrayOf(392.00, 493.88, 587.33, 783.99) else doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        notes.forEachIndexed { idx, freq ->
            addBellTone(buf, 0.03 + idx * 0.052, 0.44, freq, decay = 5.4, gain = 0.21, overtoneMix = 0.28)
        }
        applyShimmerEcho(buf, delayMs = 66, feedback = 0.26, mix = 0.22)
        return finalize(buf, fadeInSec = 0.002, fadeOutSec = 0.035)
    }

    /** Converts float samples into soft-limited 16-bit signed PCM ready for AudioTrack. */
    fun toPcm16(samples: FloatArray, drive: Double = 0.92): ShortArray {
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val limited = tanh(samples[i] * drive)
            out[i] = (limited * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    // ---- Pure DSP building blocks ----

    private fun addBubble(
        buf: FloatArray,
        startSec: Double,
        durSec: Double,
        startHz: Double,
        ratio: Double,
        gain: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val count = (durSec * SAMPLE_RATE).toInt()
        val endIdx = (startIdx + count).coerceAtMost(buf.size)
        var phase = 0.0
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val p = (t / durSec).coerceIn(0.0, 1.0)
            // Classic Minnaert rising bubble pitch glide
            val freq = startHz * (1.0 + (ratio - 1.0) * (1.0 - exp(-p * 3.8)))
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * p.coerceAtMost(0.18) / 0.36) * exp(-p * 4.2)
            buf[i] += (sin(phase) * env * gain).toFloat()
        }
    }

    private fun addChirpTone(
        buf: FloatArray,
        startSec: Double,
        durSec: Double,
        startHz: Double,
        endHz: Double,
        decay: Double,
        gain: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val endIdx = ((startSec + durSec) * SAMPLE_RATE).toInt().coerceAtMost(buf.size)
        var phase = 0.0
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val p = (t / durSec).coerceIn(0.0, 1.0)
            val freq = startHz + (endHz - startHz) * p
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * decay)
            buf[i] += (sin(phase) * env * gain).toFloat()
        }
    }

    private fun addBellTone(
        buf: FloatArray,
        startSec: Double,
        durSec: Double,
        freq: Double,
        decay: Double,
        gain: Double,
        overtoneMix: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val endIdx = ((startSec + durSec) * SAMPLE_RATE).toInt().coerceAtMost(buf.size)
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val attack = (t / 0.006).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * decay)
            val fundamental = sin(2.0 * PI * freq * t)
            val harmonic2 = sin(2.0 * PI * freq * 2.0 * t) * exp(-t * decay * 1.45) * 0.45
            val crystalline = sin(2.0 * PI * freq * 3.0 * t) * exp(-t * decay * 2.3) * overtoneMix
            val shimmer = sin(2.0 * PI * freq * 1.003 * t) * 0.22 // subtle lush chorusing
            buf[i] += ((fundamental + shimmer + harmonic2 + crystalline) * 0.72 * env * gain).toFloat()
        }
    }

    /** Lightweight damped comb-delay shimmer echo for sunlit glass ambience. */
    private fun applyShimmerEcho(buf: FloatArray, delayMs: Int, feedback: Double, mix: Double) {
        val delaySamples = ((delayMs / 1000.0) * SAMPLE_RATE).toInt().coerceIn(1, buf.size)
        val wet = FloatArray(buf.size)
        val fb = feedback.toFloat()
        val m = mix.toFloat()
        var lp = 0f
        for (i in delaySamples until buf.size) {
            val prev = buf[i - delaySamples] + wet[i - delaySamples] * fb
            lp += 0.45f * (prev - lp) // gentle high-frequency air absorption
            wet[i] = lp
        }
        for (i in buf.indices) {
            buf[i] = buf[i] + wet[i] * m
        }
    }

    /** Smooth micro fades at start & end so speakers never emit clicks or pops. */
    private fun finalize(buf: FloatArray, fadeInSec: Double, fadeOutSec: Double): FloatArray {
        val fi = (fadeInSec * SAMPLE_RATE).toInt().coerceIn(1, buf.size)
        val fo = (fadeOutSec * SAMPLE_RATE).toInt().coerceIn(1, buf.size)
        for (i in 0 until fi) {
            buf[i] *= (i.toFloat() / fi)
        }
        for (i in 0 until fo) {
            val idx = buf.lastIndex - i
            buf[idx] *= (i.toFloat() / fo)
        }
        return buf
    }

    /** Constant-skirt RBJ Biquad Bandpass filter for clean water stream & breeze synthesis. */
    private class BiquadBandPass(centerHz: Double, q: Double) {
        private var b0 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        init {
            update(centerHz, q)
        }

        fun update(centerHz: Double, q: Double) {
            val clamped = centerHz.coerceIn(120.0, SAMPLE_RATE * 0.42)
            val w0 = 2.0 * PI * clamped / SAMPLE_RATE
            val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.4))
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b2 = -alpha / a0
            a1 = (-2.0 * cos(w0)) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun process(x: Double): Double {
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }
}

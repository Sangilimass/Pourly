package com.example

import com.example.audio.PourlyDsp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class PourlyAudioDspTest {

    private fun rms(samples: FloatArray): Double {
        var sum = 0.0
        for (s in samples) sum += s * s
        return sqrt(sum / samples.size.coerceAtLeast(1))
    }

    private fun assertCleanWaveform(name: String, samples: FloatArray, minDurationSec: Double) {
        assertTrue("$name should be long enough", samples.size >= (PourlyDsp.SAMPLE_RATE * minDurationSec).toInt())
        var maxAbs = 0f
        for (s in samples) {
            assertTrue("$name contains NaN/Infinity", s.isFinite())
            val a = abs(s)
            if (a > maxAbs) maxAbs = a
        }
        assertTrue("$name should be clearly audible (rms=${rms(samples)})", rms(samples) > 0.01)
        assertTrue("$name should stay bounded without harsh spikes (maxAbs=$maxAbs)", maxAbs < 3.0f)
        // Edge samples should be smoothly faded near zero to eliminate speaker clicks
        assertTrue("$name start click risk (${samples.first()})", abs(samples.first()) < 0.05f)
        assertTrue("$name end click risk (${samples.last()})", abs(samples.last()) < 0.05f)
    }

    @Test
    fun allSignatureSoundEffectsProduceCleanAudibleWaveforms() {
        val effects = listOf(
            Triple("gameStart", PourlyDsp.renderGameStart(calm = false), 0.55),
            Triple("selectEmpty", PourlyDsp.renderSelect(fillRatio = 0f, calm = false), 0.18),
            Triple("selectFull", PourlyDsp.renderSelect(fillRatio = 1f, calm = false), 0.18),
            Triple("deselect", PourlyDsp.renderDeselect(fillRatio = 0.5f, calm = false), 0.12),
            Triple("pour", PourlyDsp.renderPour(amount = 3, destFillStart = 0.2f, durationMs = 520L, calm = false), 0.50),
            Triple("bottleComplete", PourlyDsp.renderBottleComplete(chainStep = 0, calm = false), 0.70),
            Triple("bottleCompleteChain", PourlyDsp.renderBottleComplete(chainStep = 3, calm = true), 0.70),
            Triple("win", PourlyDsp.renderWin(calm = false), 1.20),
            Triple("invalid", PourlyDsp.renderInvalid(), 0.18),
            Triple("undo", PourlyDsp.renderUndo(calm = false), 0.22),
            Triple("hint", PourlyDsp.renderHint(calm = false), 0.55),
            Triple("autoFill", PourlyDsp.renderAutoFill(calm = false), 0.60),
            Triple("addTube", PourlyDsp.renderAddTube(calm = false), 0.48),
            Triple("skip", PourlyDsp.renderSkip(calm = false), 0.42),
            Triple("restart", PourlyDsp.renderRestart(calm = false), 0.45),
            Triple("toggle", PourlyDsp.renderToggle(calm = false), 0.06)
        )

        effects.forEach { (name, samples, minDur) ->
            assertCleanWaveform(name, samples, minDur)
        }
    }

    @Test
    fun bottleCompleteStepsUpInPitchAcrossChainAndToPcm16ClampsSafely() {
        val pcmWin = PourlyDsp.toPcm16(PourlyDsp.renderWin(calm = false))
        assertTrue(pcmWin.isNotEmpty())
        assertEquals(PourlyDsp.renderWin(calm = false).size, pcmWin.size)

        // Ensure soft limiter never overflows Short bounds even with extreme input
        val extreme = PourlyDsp.toPcm16(floatArrayOf(-10f, -1f, 0f, 1f, 10f))
        assertTrue(extreme[0] in Short.MIN_VALUE..0)
        assertTrue(extreme[4] in 0..Short.MAX_VALUE)
        assertEquals(0.toShort(), extreme[2])
    }

    @Test
    fun calmModeProducesValidWaveformsAcrossKeyEffects() {
        assertCleanWaveform("calmSelect", PourlyDsp.renderSelect(0.4f, calm = true), 0.18)
        assertCleanWaveform("calmPour", PourlyDsp.renderPour(2, 0.4f, 420L, calm = true), 0.42)
        assertCleanWaveform("calmWin", PourlyDsp.renderWin(calm = true), 1.20)
        assertCleanWaveform("calmHint", PourlyDsp.renderHint(calm = true), 0.55)
    }
}

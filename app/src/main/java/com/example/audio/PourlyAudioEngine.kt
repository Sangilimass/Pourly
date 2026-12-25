package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Low-latency procedural PCM 16-bit 44.1 kHz audio engine for Pourly.
 * All waveforms are synthesized by [PourlyDsp] with zero external audio assets.
 */
class PourlyAudioEngine(context: Context) {
    private val sampleRate = PourlyDsp.SAMPLE_RATE
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeTracks = CopyOnWriteArraySet<AudioTrack>()
    private val completedChainStep = AtomicInteger(0)

    @Volatile var soundEnabled: Boolean = true
    @Volatile var calmMode: Boolean = false

    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusRequest: AudioFocusRequest? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttrs)
            .setWillPauseWhenDucked(false)
            .build()
    } else null

    fun resetChainStep() {
        completedChainStep.set(0)
    }

    fun playGameStart() {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderGameStart(calm), volume = if (calm) 0.58f else 0.72f)
        }
    }

    fun playSelect(fillRatio: Float) {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderSelect(fillRatio, calm, seed), volume = if (calm) 0.60f else 0.76f)
        }
    }

    fun playDeselect(fillRatio: Float) {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderDeselect(fillRatio, calm), volume = if (calm) 0.48f else 0.60f)
        }
    }

    fun playPour(amount: Int, destFillStart: Float, durationMs: Long) {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(
                PourlyDsp.renderPour(amount, destFillStart, durationMs, calm, seed),
                volume = if (calm) 0.58f else 0.72f
            )
        }
    }

    fun playInvalid() {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderInvalid(), volume = if (calm) 0.50f else 0.66f)
        }
    }

    fun playUndo() {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderUndo(calm, seed), volume = if (calm) 0.52f else 0.64f)
        }
    }

    fun playRestart() {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderRestart(calm, seed), volume = if (calm) 0.50f else 0.62f)
        }
    }

    fun playHint() {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderHint(calm), volume = if (calm) 0.54f else 0.68f)
        }
    }

    fun playAutoFill() {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderAutoFill(calm), volume = if (calm) 0.56f else 0.70f)
        }
    }

    fun playAddTube() {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderAddTube(calm, seed), volume = if (calm) 0.58f else 0.72f)
        }
    }

    fun playSkip() {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderSkip(calm, seed), volume = if (calm) 0.54f else 0.68f)
        }
    }

    fun playBottleComplete() {
        if (!soundEnabled) return
        val step = completedChainStep.getAndIncrement()
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(
                PourlyDsp.renderBottleComplete(step, calm, seed),
                volume = if (calm) 0.66f else 0.82f
            )
        }
    }

    fun playWin() {
        if (!soundEnabled) return
        val calm = calmMode
        val seed = System.nanoTime()
        scope.launch {
            playSamples(PourlyDsp.renderWin(calm, seed), volume = if (calm) 0.64f else 0.78f)
        }
    }

    fun playToggle() {
        if (!soundEnabled) return
        val calm = calmMode
        scope.launch {
            playSamples(PourlyDsp.renderToggle(calm), volume = if (calm) 0.38f else 0.48f)
        }
    }

    fun release() {
        activeTracks.forEach { track ->
            safeRelease(track)
        }
        activeTracks.clear()
        scope.cancel()
    }

    private fun playSamples(samples: FloatArray, volume: Float) {
        try {
            if (audioManager?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.requestAudioFocus(focusRequest)
            }
            val pcm = PourlyDsp.toPcm16(samples)
            val byteSize = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttrs)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            val released = AtomicBoolean(false)
            fun releaseOnce() {
                if (released.compareAndSet(false, true)) {
                    activeTracks.remove(track)
                    safeRelease(track)
                }
            }

            activeTracks.add(track)
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume.coerceIn(0f, 1f))
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    releaseOnce()
                }
                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
            track.play()

            // Fallback cleanup in case onMarkerReached is skipped on virtualized audio backends
            val durMs = (pcm.size.toLong() * 1000L / sampleRate) + 280L
            scope.launch {
                delay(durMs)
                releaseOnce()
            }
        } catch (_: Exception) {
            // Audio device unavailable or muted cleanly
        }
    }

    private fun safeRelease(track: AudioTrack) {
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.release()
        } catch (_: Exception) {
            // Track already released
        }
    }
}

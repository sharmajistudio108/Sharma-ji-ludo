package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original synthesized PCM sound effects & celebratory victory tunes + crowd cheers.
 * Zero external copyrighted audio files.
 */
class SoundEffectsManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    private val sampleRate = 22050

    fun playDiceRoll() {
        vibrateTap(25L)
        if (!soundEnabled) return
        scope.launch {
            val samples = generateDiceRattle()
            playSamples(samples)
        }
    }

    fun playTokenStep() {
        vibrateTap(15L)
        if (!soundEnabled) return
        scope.launch {
            val samples = generateToneBurst(freqHz = 620.0, durationMs = 75, decay = 18.0, volume = 0.45)
            playSamples(samples)
        }
    }

    fun playSafeStar() {
        vibrateTap(22L)
        if (!soundEnabled) return
        scope.launch {
            val notes = listOf(784.0 to 90, 1046.5 to 140)
            playSamples(generateMelody(notes, volume = 0.42))
        }
    }

    fun playCapture() {
        vibratePattern(longArrayOf(0, 45, 35, 65))
        if (!soundEnabled) return
        scope.launch {
            val count = (sampleRate * 0.28).toInt()
            val out = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val freq = 720.0 * exp(-5.0 * t) + 140.0
                val env = exp(-8.0 * t)
                val wave = sin(2.0 * PI * freq * t) + 0.35 * sin(4.0 * PI * freq * t)
                out[i] = (wave * env * 0.65 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            playSamples(out)
        }
    }

    fun playTokenHome() {
        vibratePattern(longArrayOf(0, 35, 30, 50))
        if (!soundEnabled) return
        scope.launch {
            val notes = listOf(523.25 to 95, 659.25 to 95, 783.99 to 110, 1046.5 to 220)
            playSamples(generateMelody(notes, volume = 0.5))
        }
    }

    /**
     * Celebratory royal brass fanfare + stadium crowd cheer bursts when a player wins!
     */
    fun playCheerAndVictoryTune() {
        vibratePattern(longArrayOf(0, 80, 50, 90, 50, 160))
        if (!soundEnabled) return
        scope.launch {
            val melodyNotes = listOf(
                523.25 to 140, // C5
                659.25 to 140, // E5
                783.99 to 140, // G5
                1046.50 to 260, // C6
                783.99 to 130, // G5
                1046.50 to 480, // C6 hold
                1318.51 to 550, // E6 triumphant finish
            )
            val fanfare = generateRichFanfare(melodyNotes)
            val cheer = generateCrowdCheer(durationMs = 2100)
            val totalLen = maxOf(fanfare.size, cheer.size)
            val mixed = ShortArray(totalLen)
            for (i in 0 until totalLen) {
                val f = if (i < fanfare.size) fanfare[i].toInt() else 0
                val c = if (i < cheer.size) cheer[i].toInt() else 0
                mixed[i] = (f + c).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            playSamples(mixed)
        }
    }

    private fun generateDiceRattle(): ShortArray {
        val total = (sampleRate * 0.26).toInt()
        val out = ShortArray(total)
        val clicks = listOf(0.0, 0.055, 0.115, 0.175)
        for (startSec in clicks) {
            val startIdx = (startSec * sampleRate).toInt()
            val clickLen = (sampleRate * 0.045).toInt()
            val baseFreq = 260.0 + Random.nextDouble(0.0, 160.0)
            for (j in 0 until clickLen) {
                val idx = startIdx + j
                if (idx >= total) break
                val t = j.toDouble() / sampleRate
                val env = exp(-55.0 * t)
                val tone = 0.65 * sin(2.0 * PI * baseFreq * t) + 0.35 * (Random.nextDouble(-1.0, 1.0))
                val sample = (tone * env * 0.55 * Short.MAX_VALUE).toInt()
                out[idx] = (out[idx] + sample).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun generateToneBurst(freqHz: Double, durationMs: Int, decay: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationMs / 1000.0).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-decay * t)
            val wave = sin(2.0 * PI * freqHz * t) + 0.25 * sin(4.0 * PI * freqHz * t)
            out[i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun generateMelody(notes: List<Pair<Double, Int>>, volume: Double): ShortArray {
        val buffers = notes.map { (freq, ms) -> generateToneBurst(freq, ms, decay = 9.0, volume = volume) }
        val total = buffers.sumOf { it.size }
        val out = ShortArray(total)
        var offset = 0
        for (buf in buffers) {
            buf.copyInto(out, destinationOffset = offset)
            offset += buf.size
        }
        return out
    }

    private fun generateRichFanfare(notes: List<Pair<Double, Int>>): ShortArray {
        val total = notes.sumOf { (sampleRate * it.second / 1000.0).toInt() }
        val out = ShortArray(total)
        var offset = 0
        for ((freq, ms) in notes) {
            val len = (sampleRate * ms / 1000.0).toInt()
            for (i in 0 until len) {
                val t = i.toDouble() / sampleRate
                val attack = minOf(1.0, t / 0.015)
                val release = exp(-3.8 * t)
                val brass = 0.55 * sin(2.0 * PI * freq * t) +
                    0.28 * sin(4.0 * PI * freq * t) +
                    0.15 * sin(6.0 * PI * freq * t) +
                    0.22 * sin(2.0 * PI * (freq * 0.5) * t)
                out[offset + i] = (brass * attack * release * 0.48 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            offset += len
        }
        return out
    }

    private fun generateCrowdCheer(durationMs: Int): ShortArray {
        val total = (sampleRate * durationMs / 1000.0).toInt()
        val out = ShortArray(total)
        var lowPass = 0.0
        var prevSample = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            // Swell up quickly then sustain applause with subtle rhythmic claps
            val swell = minOf(1.0, t / 0.25) * exp(-0.85 * maxOf(0.0, t - 0.5))
            val clapMod = 0.72 + 0.28 * sin(2.0 * PI * 7.5 * t)
            val white = Random.nextDouble(-1.0, 1.0)
            lowPass = 0.78 * lowPass + 0.22 * white
            val band = lowPass - 0.4 * prevSample
            prevSample = lowPass
            out[i] = (band * swell * clapMod * 0.42 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun playSamples(samples: ShortArray) {
        if (samples.isEmpty()) return
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(samples.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / sampleRate) + 80L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Audio hardware unavailable on headless/restricted test runner
        }
    }

    private fun vibrateTap(durationMs: Long) {
        if (!hapticsEnabled) return
        try {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibratePattern(timings: LongArray) {
        if (!hapticsEnabled) return
        try {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        } catch (_: Throwable) {
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

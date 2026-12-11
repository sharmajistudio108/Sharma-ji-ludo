package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Compact 8kHz mono IMA-ADPCM voice chat engine for real-time online friend rooms.
 */
class VoiceChatEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var playbackTrack: AudioTrack? = null
    private val lastPlayedSeqBySpeaker = mutableMapOf<String, Long>()

    @Volatile
    var isSpeakerMuted: Boolean = false

    fun startCapturing(
        onFrameReady: suspend (audioB64: String, rms: Int, speaking: Boolean) -> Unit,
    ) {
        if (captureJob?.isActive == true) return
        captureJob = scope.launch {
            var recorder: AudioRecord? = null
            try {
                val sampleRate = 8000
                val chunkSamples = 2000 // 250ms per voice frame
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(chunkSamples * 2)

                @SuppressLint("MissingPermission")
                val rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    return@launch
                }
                recorder = rec
                rec.startRecording()

                val pcm = ShortArray(chunkSamples)
                var wasSpeaking = false

                while (isActive) {
                    val read = rec.read(pcm, 0, chunkSamples)
                    if (read <= 0) continue

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = pcm[i].toDouble()
                        sumSq += s * s
                    }
                    val rmsRaw = sqrt(sumSq / read)
                    val normalizedRms = ((rmsRaw / 2400.0) * 100.0).toInt().coerceIn(0, 100)
                    val speakingNow = normalizedRms >= 6

                    if (speakingNow) {
                        val encoded = ImaAdpcmCodec.encode(pcm, read)
                        val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
                        onFrameReady(b64, normalizedRms, true)
                        wasSpeaking = true
                    } else if (wasSpeaking) {
                        onFrameReady("", 0, false)
                        wasSpeaking = false
                    }
                }
            } catch (_: Throwable) {
                // Gracefully degrade when microphone hardware/permission is unavailable
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopCapturing(onStopped: (suspend () -> Unit)? = null) {
        captureJob?.cancel()
        captureJob = null
        if (onStopped != null) {
            scope.launch { onStopped() }
        }
    }

    fun playRemoteFrame(
        speakerUid: String,
        seq: Long,
        audioB64: String,
        speaking: Boolean,
    ) {
        if (isSpeakerMuted || !speaking || audioB64.isBlank()) return
        val prevSeq = lastPlayedSeqBySpeaker[speakerUid] ?: -1L
        if (seq <= prevSeq) return
        lastPlayedSeqBySpeaker[speakerUid] = seq

        scope.launch {
            try {
                val bytes = Base64.decode(audioB64, Base64.NO_WRAP)
                val pcm = ImaAdpcmCodec.decode(bytes)
                if (pcm.isEmpty()) return@launch
                val track = ensurePlaybackTrack() ?: return@launch
                track.write(pcm, 0, pcm.size)
            } catch (_: Throwable) {
            }
        }
    }

    @Synchronized
    private fun ensurePlaybackTrack(): AudioTrack? {
        playbackTrack?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        return try {
            val sampleRate = 8000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()
            playbackTrack = track
            track
        } catch (_: Throwable) {
            null
        }
    }

    fun release() {
        stopCapturing()
        lastPlayedSeqBySpeaker.clear()
        try {
            playbackTrack?.stop()
            playbackTrack?.release()
        } catch (_: Throwable) {
        }
        playbackTrack = null
        scope.cancel()
    }
}

/**
 * Lightweight 4-bit IMA-ADPCM codec (~4:1 compression ratio for 8kHz PCM voice frames).
 */
internal object ImaAdpcmCodec {
    private val indexTable = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8,
    )

    private val stepTable = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
        19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
        130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
        337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
        876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
        5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
    )

    fun encode(pcm: ShortArray, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        var predictor = pcm[0].toInt()
        var index = 0
        val out = ByteArray(4 + (count + 1) / 2)
        val header = ByteBuffer.wrap(out, 0, 4).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(predictor.toShort())
        header.put(index.toByte())
        header.put((count % 2).toByte())

        var outIdx = 4
        var highNibble = false
        var currentByte = 0

        for (i in 1 until count) {
            val sample = pcm[i].toInt()
            var diff = sample - predictor
            var code = 0
            if (diff < 0) {
                code = 8
                diff = -diff
            }
            var step = stepTable[index]
            var delta = step shr 3
            if (diff >= step) {
                code = code or 4
                diff -= step
                delta += step
            }
            step = step shr 1
            if (diff >= step) {
                code = code or 2
                diff -= step
                delta += step
            }
            step = step shr 1
            if (diff >= step) {
                code = code or 1
                delta += step
            }
            if ((code and 8) != 0) predictor -= delta else predictor += delta
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            index = (index + indexTable[code]).coerceIn(0, stepTable.lastIndex)

            if (!highNibble) {
                currentByte = code and 0x0F
                highNibble = true
            } else {
                out[outIdx++] = (currentByte or ((code and 0x0F) shl 4)).toByte()
                highNibble = false
            }
        }
        if (highNibble && outIdx < out.size) {
            out[outIdx] = currentByte.toByte()
        }
        return out
    }

    fun decode(bytes: ByteArray): ShortArray {
        if (bytes.size < 4) return ShortArray(0)
        val header = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN)
        var predictor = header.short.toInt()
        var index = header.get().toInt().coerceIn(0, stepTable.lastIndex)
        val oddFlag = header.get().toInt()

        val payloadLen = bytes.size - 4
        val totalSamples = 1 + payloadLen * 2 - (if (oddFlag == 1) 0 else 1).coerceAtLeast(0)
        val out = ShortArray(totalSamples.coerceAtLeast(1))
        out[0] = predictor.toShort()

        var outIdx = 1
        for (i in 4 until bytes.size) {
            val b = bytes[i].toInt() and 0xFF
            val nibbles = intArrayOf(b and 0x0F, (b ushr 4) and 0x0F)
            for (code in nibbles) {
                if (outIdx >= out.size) break
                val step = stepTable[index]
                var delta = step shr 3
                if ((code and 4) != 0) delta += step
                if ((code and 2) != 0) delta += step shr 1
                if ((code and 1) != 0) delta += step shr 2
                if ((code and 8) != 0) predictor -= delta else predictor += delta
                predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                index = (index + indexTable[code]).coerceIn(0, stepTable.lastIndex)
                out[outIdx++] = predictor.toShort()
            }
        }
        return out
    }
}

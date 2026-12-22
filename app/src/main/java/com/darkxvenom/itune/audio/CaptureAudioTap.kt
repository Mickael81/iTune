/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.media3.common.C
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Captures decoded stereo PCM playback audio straight from ExoPlayer's audio chain (and optional
 * mic input for headphone karaoke) into sample-accurate 48 kHz stereo PCM files during Capture Mode.
 */
object CaptureAudioTap {

    const val OUTPUT_SAMPLE_RATE = 48_000
    const val OUTPUT_CHANNELS = 2

    private const val BYTES_PER_SAMPLE = 2
    private const val BYTES_PER_FRAME = OUTPUT_CHANNELS * BYTES_PER_SAMPLE
    private const val GAP_PAD_THRESHOLD_FRAMES = 3_200L // ~66 ms pause triggers clean silence pad
    private const val SILENCE_CHUNK_FRAMES = 1_024

    private val musicLock = Any()
    private var musicOut: BufferedOutputStream? = null
    private var musicWrittenFrames = 0L
    private var sessionStartMs = 0L
    private var pcmScratch = ByteArray(16_384)
    private val silenceChunk = ByteArray(SILENCE_CHUNK_FRAMES * BYTES_PER_FRAME)

    @Volatile
    var isRecording: Boolean = false
        private set

    // Optional mono 48 kHz mic stream when user enables mic mixing (e.g. singing with earphones)
    private val micLock = Any()
    private var micThread: Thread? = null
    private var micOut: BufferedOutputStream? = null

    @Volatile
    private var micRunning = false

    fun startSession(musicFile: File) {
        synchronized(musicLock) {
            runCatching { musicOut?.close() }
            musicFile.parentFile?.mkdirs()
            musicOut = BufferedOutputStream(FileOutputStream(musicFile, false), 32_768)
            musicWrittenFrames = 0L
            sessionStartMs = SystemClock.elapsedRealtime()
            isRecording = true
        }
    }

    fun writePlayback(source: ByteBuffer, encoding: Int, channels: Int, srcSampleRate: Int) {
        if (!isRecording || channels <= 0 || srcSampleRate <= 0) return
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) return

        val data = source.duplicate().order(ByteOrder.nativeOrder())
        val isFloat = encoding == C.ENCODING_PCM_FLOAT
        val inBytesPerFrame = (if (isFloat) 4 else 2) * channels
        val inFrames = data.remaining() / inBytesPerFrame
        if (inFrames <= 0) return

        val outFrames = ((inFrames.toLong() * OUTPUT_SAMPLE_RATE) / srcSampleRate)
            .toInt()
            .coerceAtLeast(1)

        synchronized(musicLock) {
            if (!isRecording) return
            val out = musicOut ?: return

            // Keep alignment with wall-clock pause/silence gaps during recording
            val elapsedMs = (SystemClock.elapsedRealtime() - sessionStartMs).coerceAtLeast(0L)
            val targetFramesNow = (elapsedMs * OUTPUT_SAMPLE_RATE) / 1000L
            val gapFrames = targetFramesNow - musicWrittenFrames
            if (gapFrames > GAP_PAD_THRESHOLD_FRAMES) {
                padSilenceLocked(out, gapFrames)
                musicWrittenFrames += gapFrames
            }

            val neededBytes = outFrames * BYTES_PER_FRAME
            if (pcmScratch.size < neededBytes) {
                pcmScratch = ByteArray(neededBytes)
            }

            if (srcSampleRate == OUTPUT_SAMPLE_RATE) {
                for (i in 0 until inFrames) {
                    var l = 0f
                    var r = 0f
                    for (c in 0 until channels) {
                        val s = if (isFloat) data.getFloat() else data.getShort() / 32768f
                        when {
                            channels == 1 -> {
                                l = s
                                r = s
                            }
                            c == 0 -> l = s
                            c == 1 -> r = s
                        }
                    }
                    writeStereoSample(pcmScratch, i * BYTES_PER_FRAME, l, r)
                }
            } else {
                // Fast linear resample from srcSampleRate -> 48000 Hz stereo
                val leftIn = FloatArray(inFrames)
                val rightIn = FloatArray(inFrames)
                for (i in 0 until inFrames) {
                    for (c in 0 until channels) {
                        val s = if (isFloat) data.getFloat() else data.getShort() / 32768f
                        when {
                            channels == 1 -> {
                                leftIn[i] = s
                                rightIn[i] = s
                            }
                            c == 0 -> leftIn[i] = s
                            c == 1 -> rightIn[i] = s
                        }
                    }
                }
                val ratio = srcSampleRate.toDouble() / OUTPUT_SAMPLE_RATE.toDouble()
                for (i in 0 until outFrames) {
                    val srcPos = i * ratio
                    val idx0 = srcPos.toInt().coerceIn(0, inFrames - 1)
                    val idx1 = (idx0 + 1).coerceAtMost(inFrames - 1)
                    val frac = (srcPos - idx0).toFloat()
                    val l = leftIn[idx0] + (leftIn[idx1] - leftIn[idx0]) * frac
                    val r = rightIn[idx0] + (rightIn[idx1] - rightIn[idx0]) * frac
                    writeStereoSample(pcmScratch, i * BYTES_PER_FRAME, l, r)
                }
            }

            runCatching {
                out.write(pcmScratch, 0, outFrames * BYTES_PER_FRAME)
                musicWrittenFrames += outFrames
            }
        }
    }

    fun stopSession(): Long {
        synchronized(musicLock) {
            isRecording = false
            val out = musicOut
            musicOut = null
            if (out != null) {
                val totalElapsedMs = (SystemClock.elapsedRealtime() - sessionStartMs).coerceAtLeast(0L)
                val targetTotalFrames = (totalElapsedMs * OUTPUT_SAMPLE_RATE) / 1000L
                val trailingGap = targetTotalFrames - musicWrittenFrames
                if (trailingGap > 0L) {
                    padSilenceLocked(out, trailingGap)
                    musicWrittenFrames += trailingGap
                }
                runCatching {
                    out.flush()
                    out.close()
                }
            }
            return musicWrittenFrames
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicCapture(micFile: File) {
        stopMicCapture()
        val minBuf = AudioRecord.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        }.getOrNull() ?: return

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            return
        }

        micFile.parentFile?.mkdirs()
        val out = runCatching { BufferedOutputStream(FileOutputStream(micFile, false), 16_384) }
            .getOrNull() ?: run {
            runCatching { record.release() }
            return
        }

        synchronized(micLock) {
            micOut = out
            micRunning = true
            micThread = Thread(
                {
                    val buf = ByteArray(2048)
                    runCatching { record.startRecording() }
                    try {
                        while (micRunning) {
                            val read = record.read(buf, 0, buf.size)
                            if (read > 0) {
                                out.write(buf, 0, read)
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        runCatching { record.stop() }
                        runCatching { record.release() }
                        runCatching {
                            out.flush()
                            out.close()
                        }
                    }
                },
                "iTuneCaptureMic",
            ).apply { start() }
        }
    }

    fun stopMicCapture() {
        val threadToJoin: Thread?
        synchronized(micLock) {
            micRunning = false
            threadToJoin = micThread
            micThread = null
            micOut = null
        }
        runCatching { threadToJoin?.join(500L) }
    }

    private fun padSilenceLocked(out: BufferedOutputStream, frameCount: Long) {
        var remaining = frameCount
        while (remaining > 0L) {
            val chunk = remaining.coerceAtMost(SILENCE_CHUNK_FRAMES.toLong()).toInt()
            runCatching { out.write(silenceChunk, 0, chunk * BYTES_PER_FRAME) }
            remaining -= chunk
        }
    }

    private fun writeStereoSample(dst: ByteArray, offset: Int, left: Float, right: Float) {
        val li = (left.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767)
        val ri = (right.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767)
        dst[offset] = (li and 0xFF).toByte()
        dst[offset + 1] = ((li ushr 8) and 0xFF).toByte()
        dst[offset + 2] = (ri and 0xFF).toByte()
        dst[offset + 3] = ((ri ushr 8) and 0xFF).toByte()
    }
}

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

package com.darkxvenom.itune.ui.player.capture

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.view.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.CaptureAudioTap
import com.darkxvenom.itune.backend.LyricsLine
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.flagship.DuetSide
import com.darkxvenom.itune.ui.player.flagship.FlagshipLyricRow
import com.darkxvenom.itune.ui.player.flagship.buildFlagshipLyricRows
import com.darkxvenom.itune.ui.player.flagship.buildFlagshipWordTimings
import com.darkxvenom.itune.ui.player.flagship.findFlagshipActiveLyricIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class CaptureTimeSample(
    val videoElapsedMs: Long,
    val lyricPositionMs: Long,
)

internal data class CaptureOverlaySpec(
    val trackTitle: String,
    val trackArtists: String,
    val artUrl: String?,
    val deepTone: Color,
    val seamTone: Color,
    val accentTone: Color,
    val lyrics: List<LyricsLine>,
    val alignedTranslations: List<String?>,
    val replaceOriginal: Boolean,
    val lyricsOffsetMs: Long,
    val isUnsynced: Boolean,
    val motionSpec: SettingsStore.LyricsMotionSpec,
)

/**
 * Composites recorded CameraX footage with bottom atmospheric blur, album ambient wash,
 * song thumbnail + title/artist header, and synchronized Apple Sing karaoke lyrics, then mixes
 * direct studio music PCM (and optional mic mix) into a share-ready H.264 + AAC MP4 in Gallery.
 */
internal object CaptureVideoCompositor {

    private const val OVERLAY_TOP_FRAC = 0.455f
    private const val BLUR_DOWNSAMPLE = 4
    private const val AUDIO_BIT_RATE = 192_000
    private const val VIDEO_FPS = 30

    suspend fun composeAndSave(
        context: Context,
        rawVideoFile: File,
        musicPcmFile: File,
        micPcmFile: File?,
        spec: CaptureOverlaySpec,
        timeline: List<CaptureTimeSample>,
        onProgress: (Float) -> Unit,
    ): Uri? = withContext(Dispatchers.Default) {
        val workDir = File(context.cacheDir, "capture_work").apply { mkdirs() }
        val encodedVideoFile = File(workDir, "v_${System.currentTimeMillis()}.mp4")
        val encodedAudioFile = File(workDir, "a_${System.currentTimeMillis()}.m4a")
        val muxedTempFile = File(workDir, "f_${System.currentTimeMillis()}.mp4")

        try {
            val coverBitmap = loadCoverBitmap(context, spec.artUrl)
            onProgress(0.06f)

            val hasAudio = if (musicPcmFile.exists() && musicPcmFile.length() >= 4L) {
                encodePcmToAac(
                    musicPcmFile = musicPcmFile,
                    micPcmFile = micPcmFile?.takeIf { it.exists() && it.length() >= 2L },
                    outputM4a = encodedAudioFile,
                )
            } else {
                false
            }
            onProgress(0.18f)

            renderCompositedVideo(
                context = context,
                rawVideoFile = rawVideoFile,
                outputVideoFile = encodedVideoFile,
                spec = spec,
                coverBitmap = coverBitmap,
                timeline = timeline,
                onVideoProgress = { frac -> onProgress(0.18f + frac * 0.74f) },
            )
            coverBitmap?.recycle()
            onProgress(0.92f)

            val readyFile = if (hasAudio && encodedAudioFile.exists() && encodedAudioFile.length() > 0L) {
                if (muxVideoAndAudio(encodedVideoFile, encodedAudioFile, muxedTempFile)) {
                    muxedTempFile
                } else {
                    encodedVideoFile
                }
            } else {
                encodedVideoFile
            }

            val savedUri = publishToGallery(context, readyFile)
            onProgress(1f)
            savedUri
        } finally {
            runCatching { rawVideoFile.delete() }
            runCatching { musicPcmFile.delete() }
            runCatching { micPcmFile?.delete() }
            runCatching { encodedVideoFile.delete() }
            runCatching { encodedAudioFile.delete() }
            runCatching { muxedTempFile.delete() }
        }
    }

    private suspend fun loadCoverBitmap(context: Context, artUrl: String?): Bitmap? {
        if (artUrl.isNullOrBlank()) return null
        return runCatching {
            val req = ImageRequest.Builder(context)
                .data(artUrl)
                .size(Size(256, 256))
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(req)
            val drawable = (result as? SuccessResult)?.drawable ?: return null
            val bmp = Bitmap.createBitmap(
                drawable.intrinsicWidth.coerceIn(96, 512),
                drawable.intrinsicHeight.coerceIn(96, 512),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun encodePcmToAac(
        musicPcmFile: File,
        micPcmFile: File?,
        outputM4a: File,
    ): Boolean {
        val sampleRate = CaptureAudioTap.OUTPUT_SAMPLE_RATE
        val channels = CaptureAudioTap.OUTPUT_CHANNELS
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BIT_RATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var musicStream: BufferedInputStream? = null
        var micStream: BufferedInputStream? = null

        return try {
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false

            musicStream = BufferedInputStream(FileInputStream(musicPcmFile), 32_768)
            micStream = micPcmFile?.let { BufferedInputStream(FileInputStream(it), 16_384) }

            val stereoChunk = ByteArray(4096) // 1024 stereo frames
            val monoMicChunk = ByteArray(2048) // 1024 mono frames
            val info = MediaCodec.BufferInfo()
            var totalFramesSent = 0L
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        val maxStereo = minOf(stereoChunk.size, inBuf.remaining())
                        val readBytes = readFullyUpTo(musicStream, stereoChunk, maxStereo)
                        if (readBytes <= 0) {
                            val eosPtsUs = (totalFramesSent * 1_000_000L) / sampleRate
                            encoder.queueInputBuffer(inIdx, 0, 0, eosPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val frames = readBytes / 4
                            if (micStream != null && frames > 0) {
                                val micBytesWanted = frames * 2
                                val micRead = readFullyUpTo(micStream, monoMicChunk, micBytesWanted)
                                mixStereoWithMonoMic(stereoChunk, frames, monoMicChunk, micRead / 2)
                            }
                            inBuf.put(stereoChunk, 0, frames * 4)
                            val ptsUs = (totalFramesSent * 1_000_000L) / sampleRate
                            encoder.queueInputBuffer(inIdx, 0, frames * 4, ptsUs, 0)
                            totalFramesSent += frames
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            info.size > 0 && muxerStarted && outBuf != null
                        ) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, outBuf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            muxerStarted
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { musicStream?.close() }
            runCatching { micStream?.close() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun readFullyUpTo(stream: BufferedInputStream, dst: ByteArray, limit: Int): Int {
        var total = 0
        while (total < limit) {
            val n = stream.read(dst, total, limit - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun mixStereoWithMonoMic(
        stereo: ByteArray,
        stereoFrames: Int,
        mic: ByteArray,
        micFrames: Int,
    ) {
        for (i in 0 until stereoFrames) {
            val off = i * 4
            val ml = (stereo[off].toInt() and 0xFF) or (stereo[off + 1].toInt() shl 8)
            val mr = (stereo[off + 2].toInt() and 0xFF) or (stereo[off + 3].toInt() shl 8)
            val micSample = if (i < micFrames) {
                val mOff = i * 2
                ((mic[mOff].toInt() and 0xFF) or (mic[mOff + 1].toInt() shl 8)).toFloat()
            } else 0f

            val lMix = (ml * 0.85f + micSample * 0.72f).roundToInt().coerceIn(-32768, 32767)
            val rMix = (mr * 0.85f + micSample * 0.72f).roundToInt().coerceIn(-32768, 32767)
            stereo[off] = (lMix and 0xFF).toByte()
            stereo[off + 1] = ((lMix ushr 8) and 0xFF).toByte()
            stereo[off + 2] = (rMix and 0xFF).toByte()
            stereo[off + 3] = ((rMix ushr 8) and 0xFF).toByte()
        }
    }

    private fun renderCompositedVideo(
        context: Context,
        rawVideoFile: File,
        outputVideoFile: File,
        spec: CaptureOverlaySpec,
        coverBitmap: Bitmap?,
        timeline: List<CaptureTimeSample>,
        onVideoProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        extractor.setDataSource(rawVideoFile.absolutePath)
        var videoTrackIndex = -1
        var inputFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/")) {
                videoTrackIndex = i
                inputFormat = fmt
                break
            }
        }
        val inFmt = inputFormat ?: throw IllegalStateException("No video track in capture")
        extractor.selectTrack(videoTrackIndex)

        val rawW = inFmt.getInteger(MediaFormat.KEY_WIDTH)
        val rawH = inFmt.getInteger(MediaFormat.KEY_HEIGHT)
        val rotationDeg = readRotationDegrees(rawVideoFile, inFmt)
        val dispW = if (rotationDeg == 90 || rotationDeg == 270) rawH else rawW
        val dispH = if (rotationDeg == 90 || rotationDeg == 270) rawW else rawH
        val totalDurationUs = if (inFmt.containsKey(MediaFormat.KEY_DURATION)) {
            inFmt.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1_000L)
        } else {
            ((timeline.lastOrNull()?.videoElapsedMs ?: 1_000L) * 1_000L).coerceAtLeast(1_000L)
        }

        // Try crisp 1080x1920 portrait H.264 first, falling back cleanly to 720x1280 if hardware rejects 1080p
        val candidateSizes = listOf(
            Triple(1080, 1920, 8_000_000),
            Triple(720, 1280, 4_500_000),
        )
        var encoder: MediaCodec? = null
        var outW = 720
        var outH = 1280
        var encoderSurface: Surface? = null

        for ((cw, ch, bitrate) in candidateSizes) {
            val enc = runCatching {
                val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, cw, ch).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                    configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                }
            }.getOrNull()
            if (enc != null) {
                encoder = enc
                outW = cw
                outH = ch
                encoderSurface = enc.createInputSurface()
                break
            }
        }
        val activeEncoder = encoder ?: throw IllegalStateException("Unable to configure video encoder")
        val encInputSurface = encoderSurface ?: throw IllegalStateException("Unable to create encoder surface")
        activeEncoder.start()

        val muxer = MediaMuxer(outputVideoFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false

        val gl = CaptureGlRenderer(
            outW = outW,
            outH = outH,
            dispW = dispW,
            dispH = dispH,
            rotationDeg = rotationDeg,
            overlayTopFrac = OVERLAY_TOP_FRAC,
            deepTone = spec.deepTone,
            seamTone = spec.seamTone,
            accentTone = spec.accentTone,
            encoderSurface = encInputSurface,
        )

        val overlayH = ((outH * (1f - OVERLAY_TOP_FRAC)).roundToInt()).coerceAtLeast(128)
        val painter = CaptureOverlayPainter(
            context = context,
            width = outW,
            height = overlayH,
            spec = spec,
            coverBitmap = coverBitmap,
            timeline = timeline,
        )

        val decodeFormat = stripRotationFromFormat(inFmt)
        val inMime = decodeFormat.getString(MediaFormat.KEY_MIME) ?: MediaFormat.MIMETYPE_VIDEO_AVC
        val decoder = MediaCodec.createDecoderByType(inMime)
        decoder.configure(decodeFormat, gl.decoderInputSurface, null, 0)
        decoder.start()

        try {
            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var decInputDone = false
            var decOutputDone = false
            var encDone = false
            var firstPtsUs = -1L

            var eosLoops = 0
            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    activeEncoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = activeEncoder.dequeueOutputBuffer(encInfo, 5_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || ++eosLoops > 400) return
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                muxerTrack = muxer.addTrack(activeEncoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            eosLoops = 0
                            val outBuf = activeEncoder.getOutputBuffer(outIdx)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                encInfo.size > 0 && muxerStarted && outBuf != null
                            ) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer.writeSampleData(muxerTrack, outBuf, encInfo)
                            }
                            activeEncoder.releaseOutputBuffer(outIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encDone = true
                                return
                            }
                        }
                    }
                }
            }

            while (!decOutputDone && !encDone) {
                if (!decInputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decInputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val decOutIdx = decoder.dequeueOutputBuffer(decInfo, 10_000L)
                if (decOutIdx >= 0) {
                    val doRender = decInfo.size != 0 &&
                        (decInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    decoder.releaseOutputBuffer(decOutIdx, doRender)
                    if (doRender) {
                        if (firstPtsUs < 0L) firstPtsUs = decInfo.presentationTimeUs
                        val relPtsUs = (decInfo.presentationTimeUs - firstPtsUs).coerceAtLeast(0L)
                        val ptsMs = relPtsUs / 1_000L
                        if (gl.awaitNewCameraImage()) {
                            val bmp = painter.drawFrame(ptsMs)
                            gl.renderFrame(bmp, decInfo.presentationTimeUs * 1_000L)
                            drainEncoder(endOfStream = false)
                            onVideoProgress((relPtsUs.toFloat() / totalDurationUs.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        decOutputDone = true
                        drainEncoder(endOfStream = true)
                    }
                }
            }
        } finally {
            painter.release()
            gl.release()
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { activeEncoder.stop() }
            runCatching { activeEncoder.release() }
            runCatching { encInputSurface.release() }
            runCatching { extractor.release() }
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun readRotationDegrees(file: File, fmt: MediaFormat): Int {
        val metaRot = runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
            } finally {
                mmr.release()
            }
        }.getOrNull()
        val formatRot = if (fmt.containsKey(MediaFormat.KEY_ROTATION)) {
            fmt.getInteger(MediaFormat.KEY_ROTATION)
        } else 0
        return ((metaRot ?: formatRot) % 360 + 360) % 360
    }

    private fun stripRotationFromFormat(src: MediaFormat): MediaFormat {
        // Ensure SurfaceTexture.getTransformMatrix doesn't double-rotate on vendor HALs; we apply rotation in GL.
        src.setInteger(MediaFormat.KEY_ROTATION, 0)
        return src
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outFile: File): Boolean {
        val vExt = MediaExtractor()
        val aExt = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            vExt.setDataSource(videoFile.absolutePath)
            aExt.setDataSource(audioFile.absolutePath)
            val vTrackSrc = (0 until vExt.trackCount).firstOrNull {
                vExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return false
            val aTrackSrc = (0 until aExt.trackCount).firstOrNull {
                aExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false

            vExt.selectTrack(vTrackSrc)
            aExt.selectTrack(aTrackSrc)

            val vFmt = vExt.getTrackFormat(vTrackSrc)
            val maxVideoDurationUs = if (vFmt.containsKey(MediaFormat.KEY_DURATION)) {
                vFmt.getLong(MediaFormat.KEY_DURATION) + 50_000L
            } else Long.MAX_VALUE

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val vDst = muxer.addTrack(vFmt)
            val aDst = muxer.addTrack(aExt.getTrackFormat(aTrackSrc))
            muxer.start()

            val buffer = ByteBuffer.allocateDirect(512 * 1024)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val sz = vExt.readSampleData(buffer, 0)
                if (sz < 0) break
                info.set(0, sz, vExt.sampleTime, toBufferFlags(vExt.sampleFlags))
                muxer.writeSampleData(vDst, buffer, info)
                vExt.advance()
            }
            while (true) {
                val sz = aExt.readSampleData(buffer, 0)
                if (sz < 0) break
                val ts = aExt.sampleTime
                if (ts > maxVideoDurationUs) break
                info.set(0, sz, ts, toBufferFlags(aExt.sampleFlags))
                muxer.writeSampleData(aDst, buffer, info)
                aExt.advance()
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { vExt.release() }
            runCatching { aExt.release() }
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun toBufferFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        return flags
    }

    private fun publishToGallery(context: Context, file: File): Uri? {
        if (!file.exists() || file.length() <= 0L) return null
        val name = "iTune_Capture_${System.currentTimeMillis()}"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.mp4")
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/iTune Captures")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                } ?: error("Cannot open MediaStore output stream")
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            }.getOrElse {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } else {
            val outDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
                "Captures",
            ).apply { mkdirs() }
            val dst = File(outDir, "$name.mp4")
            FileInputStream(file).use { input -> dst.outputStream().use { output -> input.copyTo(output) } }
            Uri.fromFile(dst)
        }
    }
}

/**
 * Hardware-accelerated OpenGL ES 2.0 compositor:
 * 1) Decodes camera frame onto OES SurfaceTexture and renders right-side-up portrait video
 * 2) Runs two separable downsampled Gaussian blur passes for buttery bottom atmospheric frost
 * 3) Composites progressive EaseInOut blur, ambient album gradient wash, and dynamic overlay bitmap
 */
private class CaptureGlRenderer(
    private val outW: Int,
    private val outH: Int,
    dispW: Int,
    dispH: Int,
    private val rotationDeg: Int,
    private val overlayTopFrac: Float,
    private val deepTone: Color,
    private val seamTone: Color,
    private val accentTone: Color,
    encoderSurface: Surface,
) {
    private val blurW = (outW / 4).coerceAtLeast(90)
    private val blurH = (outH / 4).coerceAtLeast(160)

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private val frameSync = Object()
    private var frameAvailable = false

    private val oesTexId: Int
    private val camTexId: Int
    private val blurTexA: Int
    private val blurTexB: Int
    private val overlayTexId: Int
    private var overlayTexAllocated = false

    private val fboCam: Int
    private val fboBlurA: Int
    private val fboBlurB: Int

    private val surfaceTexture: SurfaceTexture
    val decoderInputSurface: Surface

    private val oesProgram: Int
    private val blurProgram: Int
    private val finalProgram: Int

    private val stMatrix = FloatArray(16)
    private val cropRotMatrix = FloatArray(16)
    private val camMatrix = FloatArray(16)

    private val quadPosBuf: FloatBuffer
    private val quadTexBuf: FloatBuffer

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
        if (configs[0] == null || numConfigs[0] <= 0) {
            val fallbackAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE,
            )
            EGL14.eglChooseConfig(eglDisplay, fallbackAttribs, 0, configs, 0, 1, numConfigs, 0)
        }

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        eglSurface = EGL14.eglCreateWindowSurface(
            eglDisplay,
            configs[0],
            encoderSurface,
            intArrayOf(EGL14.EGL_NONE),
            0,
        )
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)

        // Precompute FILL_CENTER crop + rotation transform matrix
        val srcAspect = dispW.toFloat() / dispH.toFloat().coerceAtLeast(1f)
        val dstAspect = outW.toFloat() / outH.toFloat()
        val cropScaleX = if (srcAspect > dstAspect) dstAspect / srcAspect else 1f
        val cropScaleY = if (srcAspect < dstAspect) srcAspect / dstAspect else 1f

        val mCrop = FloatArray(16)
        Matrix.setIdentityM(mCrop, 0)
        Matrix.translateM(mCrop, 0, 0.5f, 0.5f, 0f)
        Matrix.scaleM(mCrop, 0, cropScaleX, cropScaleY, 1f)
        Matrix.translateM(mCrop, 0, -0.5f, -0.5f, 0f)

        val mRot = FloatArray(16)
        Matrix.setIdentityM(mRot, 0)
        Matrix.translateM(mRot, 0, 0.5f, 0.5f, 0f)
        Matrix.rotateM(mRot, 0, rotationDeg.toFloat(), 0f, 0f, 1f)
        Matrix.translateM(mRot, 0, -0.5f, -0.5f, 0f)

        Matrix.multiplyMM(cropRotMatrix, 0, mRot, 0, mCrop, 0)

        val quadPos = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val quadTex = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
        quadPosBuf = ByteBuffer.allocateDirect(quadPos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(quadPos)
            position(0)
        }
        quadTexBuf = ByteBuffer.allocateDirect(quadTex.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(quadTex)
            position(0)
        }

        oesTexId = createExternalTexture()
        camTexId = createRgbaTexture(outW, outH)
        blurTexA = createRgbaTexture(blurW, blurH)
        blurTexB = createRgbaTexture(blurW, blurH)
        overlayTexId = createRgbaTexture(1, 1)

        fboCam = createFbo(camTexId)
        fboBlurA = createFbo(blurTexA)
        fboBlurB = createFbo(blurTexB)

        oesProgram = buildProgram(OES_VS, OES_FS)
        blurProgram = buildProgram(PLAIN_VS, BLUR_FS)
        finalProgram = buildProgram(PLAIN_VS, FINAL_FS)

        surfaceTexture = SurfaceTexture(oesTexId).apply {
            setOnFrameAvailableListener {
                synchronized(frameSync) {
                    frameAvailable = true
                    frameSync.notifyAll()
                }
            }
        }
        decoderInputSurface = Surface(surfaceTexture)
    }

    fun awaitNewCameraImage(): Boolean {
        synchronized(frameSync) {
            val deadline = System.currentTimeMillis() + 2_500L
            while (!frameAvailable) {
                val rem = deadline - System.currentTimeMillis()
                if (rem <= 0L) return false
                frameSync.wait(rem)
            }
            frameAvailable = false
        }
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(stMatrix)
        Matrix.multiplyMM(camMatrix, 0, stMatrix, 0, cropRotMatrix, 0)
        return true
    }

    fun renderFrame(overlayBitmap: Bitmap, presentationTimeNs: Long) {
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)

        // Pass 1: OES camera -> sharp portrait FBO (outW x outH)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboCam)
        GLES20.glViewport(0, 0, outW, outH)
        GLES20.glUseProgram(oesProgram)
        bindQuad(oesProgram)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(oesProgram, "uTexMatrix"), 1, false, camMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(oesProgram, "uTex"), 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        // Pass 2a & 2b: Separable Kawase/Gaussian downsampled blur (twice for velvety bokeh frost)
        runBlurPass(camTexId, fboBlurA, 1f / blurW, 0f)
        runBlurPass(blurTexA, fboBlurB, 0f, 1f / blurH)
        runBlurPass(blurTexB, fboBlurA, 2.2f / blurW, 0f)
        runBlurPass(blurTexA, fboBlurB, 0f, 2.2f / blurH)

        // Upload updated bottom overlay Bitmap
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
        if (!overlayTexAllocated) {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, overlayBitmap, 0)
            overlayTexAllocated = true
        } else {
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, overlayBitmap)
        }

        // Pass 3: Final screen composite to encoder Surface
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, outW, outH)
        GLES20.glUseProgram(finalProgram)
        bindQuad(finalProgram)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, camTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(finalProgram, "uSharpTex"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexB)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(finalProgram, "uBlurTex"), 1)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(finalProgram, "uOverlayTex"), 2)

        GLES20.glUniform1f(GLES20.glGetUniformLocation(finalProgram, "uOverlayTop"), overlayTopFrac)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(finalProgram, "uAccent"), accentTone.red, accentTone.green, accentTone.blue)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(finalProgram, "uSeam"), seamTone.red, seamTone.green, seamTone.blue)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(finalProgram, "uDeep"), deepTone.red, deepTone.green, deepTone.blue)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeNs)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun runBlurPass(srcTex: Int, targetFbo: Int, dirX: Float, dirY: Float) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, targetFbo)
        GLES20.glViewport(0, 0, blurW, blurH)
        GLES20.glUseProgram(blurProgram)
        bindQuad(blurProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, srcTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(blurProgram, "uTex"), 0)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(blurProgram, "uDir"), dirX, dirY)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun bindQuad(program: Int) {
        val posLoc = GLES20.glGetAttribLocation(program, "aPos")
        val texLoc = GLES20.glGetAttribLocation(program, "aTex")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadPosBuf)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, quadTexBuf)
    }

    fun release() {
        runCatching { decoderInputSurface.release() }
        runCatching { surfaceTexture.release() }
        if (eglDisplay !== EGL14.EGL_NO_DISPLAY) {
            runCatching {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
        }
    }

    private fun createExternalTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun createRgbaTexture(w: Int, h: Int): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        return ids[0]
    }

    private fun createFbo(texId: Int): Int {
        val fbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbos[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texId, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        return fbos[0]
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        return GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vShader)
            GLES20.glAttachShader(p, fShader)
            GLES20.glLinkProgram(p)
        }
    }

    private fun compileShader(type: Int, src: String): Int = GLES20.glCreateShader(type).also { s ->
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
    }

    companion object {
        private const val OES_VS = """
            attribute vec2 aPos;
            attribute vec2 aTex;
            uniform mat4 uTexMatrix;
            varying vec2 vTex;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vTex = (uTexMatrix * vec4(aTex, 0.0, 1.0)).xy;
            }
        """

        private const val OES_FS = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTex;
            uniform samplerExternalOES uTex;
            void main() {
                gl_FragColor = texture2D(uTex, vTex);
            }
        """

        private const val PLAIN_VS = """
            attribute vec2 aPos;
            attribute vec2 aTex;
            varying vec2 vTex;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vTex = aTex;
            }
        """

        private const val BLUR_FS = """
            precision mediump float;
            varying vec2 vTex;
            uniform sampler2D uTex;
            uniform vec2 uDir;
            void main() {
                vec4 sum = texture2D(uTex, vTex) * 0.227027;
                sum += texture2D(uTex, vTex + uDir * 1.384615) * 0.316216;
                sum += texture2D(uTex, vTex - uDir * 1.384615) * 0.316216;
                sum += texture2D(uTex, vTex + uDir * 3.230769) * 0.070270;
                sum += texture2D(uTex, vTex - uDir * 3.230769) * 0.070270;
                gl_FragColor = sum;
            }
        """

        private const val FINAL_FS = """
            precision mediump float;
            varying vec2 vTex;
            uniform sampler2D uSharpTex;
            uniform sampler2D uBlurTex;
            uniform sampler2D uOverlayTex;
            uniform float uOverlayTop;
            uniform vec3 uAccent;
            uniform vec3 uSeam;
            uniform vec3 uDeep;

            void main() {
                vec4 sharp = texture2D(uSharpTex, vTex);
                vec4 blurred = texture2D(uBlurTex, vTex);
                float yFromTop = 1.0 - vTex.y;

                // Bottom 60% progressiveEaseInOut frosted camera blur
                float blurT = clamp((yFromTop - 0.40) / 0.60, 0.0, 1.0);
                float blurEase = blurT * blurT * (3.0 - 2.0 * blurT);
                vec3 rgb = mix(sharp.rgb, blurred.rgb, blurEase);

                // Top subtle legibility scrim
                if (yFromTop < 0.14) {
                    float topA = (1.0 - smoothstep(0.0, 0.14, yFromTop)) * 0.34;
                    rgb = rgb * (1.0 - topA);
                }

                // Bottom ambient color wash matching CaptureModeOverlay stops (0.18 -> 0.40 -> 0.68 -> 1.0)
                if (yFromTop >= 0.40) {
                    float gt = blurT;
                    vec4 wash;
                    if (gt < 0.18) {
                        float f = gt / 0.18;
                        wash = mix(vec4(uAccent, 0.0), vec4(uAccent, 0.16), f);
                    } else if (gt < 0.40) {
                        float f = (gt - 0.18) / 0.22;
                        wash = mix(vec4(uAccent, 0.16), vec4(uSeam, 0.56), f);
                    } else if (gt < 0.68) {
                        float f = (gt - 0.40) / 0.28;
                        wash = mix(vec4(uSeam, 0.56), vec4(uDeep, 0.84), f);
                    } else {
                        float f = (gt - 0.68) / 0.32;
                        wash = mix(vec4(uDeep, 0.84), vec4(0.0, 0.0, 0.0, 0.86), f);
                    }
                    rgb = rgb * (1.0 - wash.a) + wash.rgb * wash.a;
                }

                // Bottom song metadata + synchronized lyrics overlay bitmap (premultiplied alpha)
                if (yFromTop >= uOverlayTop) {
                    float ovY = (yFromTop - uOverlayTop) / max(1.0 - uOverlayTop, 0.001);
                    vec4 ov = texture2D(uOverlayTex, vec2(vTex.x, clamp(ovY, 0.0, 1.0)));
                    rgb = rgb * (1.0 - ov.a) + ov.rgb;
                }

                gl_FragColor = vec4(rgb, 1.0);
            }
        """
    }
}

/**
 * Renders the mini cover row, song title/artist, and synchronized Apple Sing lyrics stage onto
 * a reusable lower-screen ARGB bitmap in lockstep with encoded frame timestamps.
 */
private class CaptureOverlayPainter(
    context: Context,
    private val width: Int,
    private val height: Int,
    private val spec: CaptureOverlaySpec,
    coverBitmap: Bitmap?,
    private val timeline: List<CaptureTimeSample>,
) {
    private val s = width / 390f
    private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)

    private val sfBold: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_display_bold) }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val sfSemi: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_display_semibold) }.getOrNull()
            ?: sfBold
    private val sfRegular: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_display_regular) }.getOrNull()
            ?: Typeface.DEFAULT

    private val sidePad = 24f * s
    private val artSize = 42f * s
    private val headerTopY = 22f * s
    private val lyricsStageTop = headerTopY + artSize + 14f * s
    private val lyricsStageBottom = height - 24f * s

    private val roundedArtBitmap: Bitmap? = coverBitmap?.let { createRoundedArtBitmap(it, artSize.roundToInt(), 8f * s) }
    private val artBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * s
        color = android.graphics.Color.argb(48, 255, 255, 255)
    }
    private val artShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        setShadowLayer(12f * s, 0f, 4f * s, android.graphics.Color.argb(140, 0, 0, 0))
    }
    private val artBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1C1C1E.toInt()
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sfBold
        textSize = 15.5f * s
        color = android.graphics.Color.WHITE
    }
    private val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sfRegular
        textSize = 13.5f * s
        color = android.graphics.Color.argb(204, 255, 255, 255)
    }

    private val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sfBold
        textSize = 27f * s
        letterSpacing = -0.02f
    }
    private val transPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sfSemi
        textSize = 15f * s
    }
    private val blurFilters = floatArrayOf(0f, 3.2f * s, 6.8f * s, 10.5f * s).map { r ->
        if (r <= 0.1f) null else BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL)
    }

    private val fadeOutPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        shader = LinearGradient(
            0f,
            lyricsStageTop,
            0f,
            lyricsStageBottom,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE,
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.04f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private val rows: List<FlagshipLyricRow> = buildFlagshipLyricRows(spec.lyrics)
    private val maxTextWidth = width - sidePad * 2f
    private val wordLineHeight = 33f * s
    private val transLineHeight = 20f * s

    private data class LaidOutRow(
        val row: FlagshipLyricRow,
        val heightPx: Float,
        val displayText: String,
        val translation: String?,
        val words: List<AirBeatsWordTimestamp>,
        val wrappedLines: List<List<WordSpan>>,
        val yOffset: Float,
    )

    private data class WordSpan(
        val text: String,
        val startMs: Long,
        val endMs: Long,
        val x: Float,
        val width: Float,
    )

    private val layoutRows: List<LaidOutRow> = buildLayout()
    private val rowOfLineIndex: IntArray = IntArray(spec.lyrics.size) { -1 }.also { arr ->
        layoutRows.forEachIndexed { rIdx, lr ->
            val r = lr.row
            if (r is FlagshipLyricRow.Line && r.index in arr.indices) arr[r.index] = rIdx
        }
    }

    private var smoothScrollY = initialScrollTarget()

    private fun initialScrollTarget(): Float {
        val pos = (timeline.firstOrNull()?.lyricPositionMs ?: 0L) + spec.lyricsOffsetMs
        return targetScrollFor(pos)
    }

    fun drawFrame(videoPtsMs: Long): Bitmap {
        bitmap.eraseColor(0)
        drawHeader()

        if (layoutRows.isNotEmpty()) {
            val lyricPosMs = (interpolateLyricPosition(videoPtsMs) + spec.lyricsOffsetMs).coerceAtLeast(0L)
            val targetScroll = targetScrollFor(lyricPosMs)
            // Exponential smoothing mirrors Apple's FlagshipLyricsRecenterMs (~320 ms curve)
            smoothScrollY += (targetScroll - smoothScrollY) * 0.20f

            val saveCount = canvas.saveLayer(0f, lyricsStageTop, width.toFloat(), lyricsStageBottom, null)
            drawLyricsStage(lyricPosMs)
            canvas.drawRect(0f, lyricsStageTop, width.toFloat(), lyricsStageBottom, fadeOutPaint)
            canvas.restoreToCount(saveCount)
        }
        return bitmap
    }

    private fun drawHeader() {
        val artX = sidePad
        val artY = headerTopY
        val artRect = RectF(artX, artY, artX + artSize, artY + artSize)
        val radius = 8f * s

        canvas.drawRoundRect(artRect, radius, radius, artShadowPaint)
        canvas.drawRoundRect(artRect, radius, radius, artBgPaint)
        roundedArtBitmap?.let { bmp ->
            canvas.drawBitmap(bmp, artX, artY, null)
        }
        canvas.drawRoundRect(artRect, radius, radius, artBorderPaint)

        val textStart = artX + artSize + 12f * s
        val textMaxW = (width - sidePad - textStart).coerceAtLeast(40f)
        val titleEllipsized = android.text.TextUtils.ellipsize(
            spec.trackTitle,
            titlePaint,
            textMaxW,
            android.text.TextUtils.TruncateAt.END,
        ).toString()

        val hasArtist = spec.trackArtists.isNotBlank()
        val titleFm = titlePaint.fontMetrics
        val artistFm = artistPaint.fontMetrics
        val centerY = artY + artSize * 0.5f

        if (hasArtist) {
            val titleBaseline = centerY - 3f * s - titleFm.descent * 0.5f
            canvas.drawText(titleEllipsized, textStart, titleBaseline, titlePaint)
            val artistEllipsized = android.text.TextUtils.ellipsize(
                spec.trackArtists,
                artistPaint,
                textMaxW,
                android.text.TextUtils.TruncateAt.END,
            ).toString()
            val artistBaseline = centerY + 3f * s - artistFm.ascent
            canvas.drawText(artistEllipsized, textStart, artistBaseline, artistPaint)
        } else {
            val titleBaseline = centerY - (titleFm.ascent + titleFm.descent) * 0.5f
            canvas.drawText(titleEllipsized, textStart, titleBaseline, titlePaint)
        }
    }

    private fun drawLyricsStage(lyricPosMs: Long) {
        val activeIdx = if (spec.isUnsynced || spec.lyrics.isEmpty()) {
            -1
        } else {
            findFlagshipActiveLyricIndex(spec.lyrics, lyricPosMs)
        }
        val activeInterludeAfter = if (spec.isUnsynced) {
            Int.MIN_VALUE
        } else {
            rows.firstOrNull {
                it is FlagshipLyricRow.Interlude && lyricPosMs in it.startMs..it.endMs
            }?.let { (it as FlagshipLyricRow.Interlude).afterIndex } ?: Int.MIN_VALUE
        }

        layoutRows.forEach { lr ->
            val topY = lyricsStageTop + 4f * s + lr.yOffset - smoothScrollY
            val botY = topY + lr.heightPx
            if (botY < lyricsStageTop || topY > lyricsStageBottom) return@forEach

            when (val row = lr.row) {
                is FlagshipLyricRow.Interlude -> {
                    val active = activeInterludeAfter == row.afterIndex
                    drawInterludeDots(
                        x = sidePad,
                        centerY = topY + lr.heightPx * 0.5f,
                        active = active,
                        startMs = row.startMs,
                        endMs = row.endMs,
                        posMs = lyricPosMs,
                    )
                }
                is FlagshipLyricRow.Line -> {
                    val isCurrent = row.index == activeIdx
                    val isPast = activeIdx >= 0 && row.index < activeIdx
                    val dist = if (activeIdx < 0) 0 else abs(row.index - activeIdx)
                    val blurIdx = if (spec.isUnsynced || dist == 0) 0 else dist.coerceIn(0, blurFilters.lastIndex)
                    val maskFilter = blurFilters[blurIdx]
                    val lineAlpha = when {
                        spec.isUnsynced || isCurrent -> 1f
                        isPast -> 0.22f
                        dist == 1 -> 0.60f
                        dist == 2 -> 0.34f
                        else -> 0.16f
                    }
                    val scale = if (!spec.isUnsynced && isCurrent) 1.025f else 0.985f
                    val isEnd = row.duetSide == DuetSide.END

                    canvas.save()
                    val pivotX = if (isEnd) width - sidePad else sidePad
                    canvas.scale(scale, scale, pivotX, topY + wordLineHeight * 0.5f)

                    if (isCurrent && !spec.isUnsynced && spec.motionSpec.isKaraokeSweep && lr.wrappedLines.isNotEmpty()) {
                        drawKaraokeWrappedLines(
                            lines = lr.wrappedLines,
                            startX = sidePad,
                            startY = topY + 6f * s,
                            endAlign = isEnd,
                            posMs = lyricPosMs,
                            alpha = lineAlpha,
                        )
                    } else {
                        lyricPaint.maskFilter = maskFilter
                        lyricPaint.shader = null
                        val baseA = if (isCurrent || spec.isUnsynced) 255 else (235 * lineAlpha).roundToInt().coerceIn(28, 255)
                        lyricPaint.color = android.graphics.Color.argb(baseA, 255, 255, 255)
                        val fm = lyricPaint.fontMetrics
                        var y = topY + 6f * s - fm.ascent
                        lr.wrappedLines.forEach { wLine ->
                            val lineStr = wLine.joinToString("") { it.text }.trimEnd()
                            val lineW = lyricPaint.measureText(lineStr)
                            val drawX = if (isEnd) width - sidePad - lineW else sidePad
                            canvas.drawText(lineStr, drawX, y, lyricPaint)
                            y += wordLineHeight
                        }
                        lyricPaint.maskFilter = null
                    }

                    if (!spec.replaceOriginal && !lr.translation.isNullOrBlank()) {
                        transPaint.maskFilter = maskFilter
                        val ta = ((if (isCurrent) 216 else (158 * lineAlpha)).roundToInt()).coerceIn(24, 230)
                        transPaint.color = android.graphics.Color.argb(ta, 255, 255, 255)
                        val tStr = android.text.TextUtils.ellipsize(
                            lr.translation,
                            transPaint,
                            maxTextWidth,
                            android.text.TextUtils.TruncateAt.END,
                        ).toString()
                        val ty = topY + 6f * s + lr.wrappedLines.size * wordLineHeight + 5f * s - transPaint.fontMetrics.ascent
                        val tw = transPaint.measureText(tStr)
                        val tx = if (isEnd) width - sidePad - tw else sidePad
                        canvas.drawText(tStr, tx, ty, transPaint)
                        transPaint.maskFilter = null
                    }
                    canvas.restore()
                }
            }
        }
    }

    private fun drawKaraokeWrappedLines(
        lines: List<List<WordSpan>>,
        startX: Float,
        startY: Float,
        endAlign: Boolean,
        posMs: Long,
        alpha: Float,
    ) {
        val fm = lyricPaint.fontMetrics
        var lineTop = startY
        val baseWhiteAlpha = (118 * alpha).roundToInt().coerceIn(24, 140)
        val fullWhiteAlpha = (255 * alpha).roundToInt().coerceIn(40, 255)
        val baseColor = android.graphics.Color.argb(baseWhiteAlpha, 255, 255, 255)
        val fullColor = android.graphics.Color.argb(fullWhiteAlpha, 255, 255, 255)

        lines.forEach { words ->
            val totalLineW = words.lastOrNull()?.let { it.x + it.width } ?: 0f
            val offsetX = if (endAlign) width - startX - totalLineW else startX
            val baseline = lineTop - fm.ascent

            words.forEach { w ->
                val dur = (w.endMs - w.startMs).coerceAtLeast(60L).toFloat()
                val rawProgress = ((posMs - w.startMs) / dur).coerceIn(0f, 1f)
                val riseY = if (spec.motionSpec.risesWords && rawProgress > 0f) {
                    val p = sin(rawProgress.coerceIn(0f, 1f) * PI).toFloat()
                    -1.8f * s * p
                } else 0f

                val wx = offsetX + w.x
                lyricPaint.maskFilter = null

                when {
                    rawProgress <= 0f -> {
                        lyricPaint.shader = null
                        lyricPaint.color = baseColor
                        canvas.drawText(w.text, wx, baseline + riseY, lyricPaint)
                    }
                    rawProgress >= 1f -> {
                        lyricPaint.shader = null
                        lyricPaint.color = fullColor
                        canvas.drawText(w.text, wx, baseline + riseY, lyricPaint)
                    }
                    else -> {
                        val feather = (14f * s).coerceAtMost(w.width * 0.45f)
                        val sweepX = wx + rawProgress * (w.width + feather)
                        lyricPaint.color = fullColor
                        lyricPaint.shader = LinearGradient(
                            sweepX - feather,
                            0f,
                            sweepX + 2f,
                            0f,
                            intArrayOf(fullColor, baseColor),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                        canvas.drawText(w.text, wx, baseline + riseY, lyricPaint)
                        lyricPaint.shader = null
                    }
                }
            }
            lineTop += wordLineHeight
        }
    }

    private fun drawInterludeDots(
        x: Float,
        centerY: Float,
        active: Boolean,
        startMs: Long,
        endMs: Long,
        posMs: Long,
    ) {
        val dur = (endMs - startMs).coerceAtLeast(300L).toFloat()
        val frac = ((posMs - startMs) / dur).coerceIn(0f, 1f)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 3) {
            val dotStart = i * 0.14f
            val local = ((frac - dotStart) / 0.7f).coerceIn(0f, 1f)
            val pulse = if (active) (0.45f + 0.55f * sin(local * PI * 3.0).toFloat().coerceAtLeast(0f)) else 0.35f
            val r = (4.2f + if (active) pulse * 1.4f else 0f) * s
            dotPaint.color = android.graphics.Color.argb((pulse * 220).roundToInt().coerceIn(45, 230), 255, 255, 255)
            canvas.drawCircle(x + r + i * 15f * s, centerY, r, dotPaint)
        }
    }

    private fun targetScrollFor(lyricPosMs: Long): Float {
        if (layoutRows.isEmpty()) return 0f
        val activeIdx = if (spec.isUnsynced || spec.lyrics.isEmpty()) {
            -1
        } else {
            findFlagshipActiveLyricIndex(spec.lyrics, lyricPosMs)
        }
        val activeInterlude = if (spec.isUnsynced) {
            Int.MIN_VALUE
        } else {
            rows.firstOrNull {
                it is FlagshipLyricRow.Interlude && lyricPosMs in it.startMs..it.endMs
            }?.let { (it as FlagshipLyricRow.Interlude).afterIndex } ?: Int.MIN_VALUE
        }
        val rowIdx = when {
            activeInterlude != Int.MIN_VALUE -> layoutRows.indexOfFirst {
                val r = it.row
                r is FlagshipLyricRow.Interlude && r.afterIndex == activeInterlude
            }
            activeIdx in rowOfLineIndex.indices -> rowOfLineIndex[activeIdx]
            else -> 0
        }.coerceIn(0, layoutRows.lastIndex)
        return (layoutRows[rowIdx].yOffset - 2f * s).coerceAtLeast(0f)
    }

    private fun interpolateLyricPosition(videoPtsMs: Long): Long {
        if (timeline.isEmpty()) return 0L
        if (timeline.size == 1) return timeline[0].lyricPositionMs
        if (videoPtsMs <= timeline.first().videoElapsedMs) return timeline.first().lyricPositionMs
        if (videoPtsMs >= timeline.last().videoElapsedMs) {
            val last = timeline.last()
            return last.lyricPositionMs + (videoPtsMs - last.videoElapsedMs)
        }
        var lo = 0
        var hi = timeline.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (timeline[mid].videoElapsedMs <= videoPtsMs) lo = mid + 1 else hi = mid - 1
        }
        val a = timeline[(lo - 1).coerceIn(0, timeline.lastIndex)]
        val b = timeline[lo.coerceIn(0, timeline.lastIndex)]
        val span = (b.videoElapsedMs - a.videoElapsedMs).coerceAtLeast(1L).toFloat()
        val f = ((videoPtsMs - a.videoElapsedMs) / span).coerceIn(0f, 1f)
        return a.lyricPositionMs + ((b.lyricPositionMs - a.lyricPositionMs) * f).toLong()
    }

    private fun buildLayout(): List<LaidOutRow> {
        val out = ArrayList<LaidOutRow>(rows.size)
        var y = 0f
        rows.forEach { row ->
            when (row) {
                is FlagshipLyricRow.Interlude -> {
                    val h = 34f * s
                    out += LaidOutRow(row, h, "", null, emptyList(), emptyList(), y)
                    y += h
                }
                is FlagshipLyricRow.Line -> {
                    val trans = spec.alignedTranslations.getOrNull(row.index)
                    val display = if (spec.replaceOriginal && !trans.isNullOrBlank()) trans else row.cleanText
                    val baseEntry = if (spec.replaceOriginal) row.entry.copy(words = emptyList()) else row.entry
                    val words = buildFlagshipWordTimings(baseEntry, display, row.endMs)
                    val wrapped = wrapWords(words, display, row.entry.timeMs, row.endMs)
                    val transH = if (!spec.replaceOriginal && !trans.isNullOrBlank()) (transLineHeight + 5f * s) else 0f
                    val h = 12f * s + wrapped.size.coerceAtLeast(1) * wordLineHeight + transH
                    out += LaidOutRow(row, h, display, trans, words, wrapped, y)
                    y += h
                }
            }
        }
        return out
    }

    private fun wrapWords(
        words: List<AirBeatsWordTimestamp>,
        displayText: String,
        lineStartMs: Long,
        lineEndMs: Long,
    ): List<List<WordSpan>> {
        val tokens = if (words.isNotEmpty()) {
            words.map { w ->
                WordSpan(
                    text = w.text,
                    startMs = (w.startTime * 1000.0).toLong(),
                    endMs = (w.endTime * 1000.0).toLong(),
                    x = 0f,
                    width = lyricPaint.measureText(w.text),
                )
            }
        } else {
            val rawParts = displayText.split(Regex("(?<=\\s)")).filter { it.isNotEmpty() }
            val step = ((lineEndMs - lineStartMs).coerceAtLeast(300L)) / rawParts.size.coerceAtLeast(1)
            rawParts.mapIndexed { idx, part ->
                WordSpan(
                    text = part,
                    startMs = lineStartMs + idx * step,
                    endMs = lineStartMs + (idx + 1) * step,
                    x = 0f,
                    width = lyricPaint.measureText(part),
                )
            }
        }

        val lines = ArrayList<List<WordSpan>>()
        var currentLine = ArrayList<WordSpan>()
        var curX = 0f
        tokens.forEachIndexed { idx, token ->
            val trimmedW = lyricPaint.measureText(token.text.trimEnd())
            if (currentLine.isNotEmpty() && curX + trimmedW > maxTextWidth) {
                lines += currentLine
                currentLine = ArrayList()
                curX = 0f
            }
            val spaceSuffix = if (idx < tokens.lastIndex && !token.text.endsWith(" ")) " " else ""
            val txt = token.text + spaceSuffix
            val w = lyricPaint.measureText(txt)
            currentLine += token.copy(text = txt, x = curX, width = w)
            curX += w
        }
        if (currentLine.isNotEmpty()) lines += currentLine
        return lines
    }

    private fun createRoundedArtBitmap(src: Bitmap, sizePx: Int, radiusPx: Float): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val scaled = Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radiusPx, radiusPx, paint)
        if (scaled !== src) scaled.recycle()
        return out
    }

    fun release() {
        runCatching { bitmap.recycle() }
        runCatching { roundedArtBitmap?.recycle() }
    }
}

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

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.CaptureAudioTap
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.formatMusicDuration
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.flagship.FlagshipBlurCache
import com.darkxvenom.itune.ui.player.flagship.FlagshipInterludeDots
import com.darkxvenom.itune.ui.player.flagship.FlagshipLyricLineItem
import com.darkxvenom.itune.ui.player.flagship.FlagshipLyricRow
import com.darkxvenom.itune.ui.player.flagship.FlagshipLyricsRecenterMs
import com.darkxvenom.itune.ui.player.flagship.FollowArtworkAmbient
import com.darkxvenom.itune.ui.player.flagship.SmoothRecenterEasing
import com.darkxvenom.itune.ui.player.flagship.ToneAccent
import com.darkxvenom.itune.ui.player.flagship.ToneDeep
import com.darkxvenom.itune.ui.player.flagship.ToneSeamLeft
import com.darkxvenom.itune.ui.player.flagship.buildFlagshipLyricRows
import com.darkxvenom.itune.ui.player.flagship.findFlagshipActiveLyricIndex
import com.darkxvenom.itune.ui.player.flagship.flagshipVerticalListFade
import com.darkxvenom.itune.ui.player.flagship.rememberFlagshipAmbientColors
import com.darkxvenom.itune.ui.player.styles.AppleLyricsStagger
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val CaptureLyricsBlurRadii = floatArrayOf(0f, 3.5f, 9f, 15f)
private val CaptureLyricsFontSize = 27.sp
private val CaptureLyricsLineHeight = 34.sp
private val CaptureRed = Color(0xFFFF3B30)

@Composable
fun AppleCaptureModeOverlay(
    modifier: Modifier = Modifier,
) {
    val active by CaptureModeManager.isActive.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = active,
        enter = fadeIn(tween(260, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(220, easing = FastOutSlowInEasing)),
        modifier = modifier,
    ) {
        val track = MusicPlayerState.currentTrack
        CaptureModeContent(
            track = track,
            onDismiss = { CaptureModeManager.dismiss() },
        )
    }
}

@OptIn(ExperimentalHazeApi::class)
@Composable
private fun CaptureModeContent(
    track: MusicTrack?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var includeMic by remember { mutableStateOf(false) }
    var pendingMicEnable by remember { mutableStateOf(false) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        if (pendingMicEnable) {
            pendingMicEnable = false
            if (hasAudioPermission) {
                includeMic = true
                Toast.makeText(context, context.getString(R.string.capture_toast_mic_on), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, context.getString(R.string.capture_toast_mic_perm), Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        hasCameraPermission = camGranted
        hasAudioPermission = micGranted
        if (!camGranted && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
        }
    }

    var useFrontCamera by remember { mutableStateOf(true) }
    var flipSpinTarget by remember { mutableFloatStateOf(0f) }
    val flipRotation by animateFloatAsState(
        targetValue = flipSpinTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "cameraFlipSpin",
    )

    var isRecording by remember { mutableStateOf(false) }
    var isFinalizing by remember { mutableStateOf(false) }
    var finalizeProgress by remember { mutableFloatStateOf(0f) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val motionSpec = remember(settingsState.lyricsAnimationStyle) {
        SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
    }
    val rawLines = MusicPlayerState.lyrics.toList()
    val lyricsOffsetMs = MusicPlayerState.lyricsOffsetMs
    val translationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
    val targetLang = settingsState.lyricsTranslateLanguage
    LaunchedEffect(track?.id, targetLang) {
        val tid = track?.id.orEmpty()
        if (tid.isNotBlank() && !translationMap.containsKey(tid)) {
            LyricsTranslationHelper.getTranslationsForSong(context, tid, targetLang)
        }
    }
    val translatedLines = track?.id?.let { translationMap[it] }
    val alignedTranslations = remember(rawLines, translatedLines) {
        LyricsTranslationHelper.alignTranslationsToLines(rawLines, translatedLines)
    }
    val isUnsyncedLyrics = remember(rawLines) {
        rawLines.size > 2 && rawLines.count { it.timeMs > 0L } <= 1
    }

    val rawArt = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val ambientColors = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambientColors, rawArt)
    val deepTone = ambientColors.tone(ToneDeep)
    val accentTone = ambientColors.tone(ToneAccent)
    val seamTone = ambientColors.tone(ToneSeamLeft)

    val timelineSamples = remember { mutableListOf<CaptureTimeSample>() }
    val liveLyricClockMs = remember { mutableLongStateOf(MusicPlayerState.positionMs) }
    val recStartElapsedMs = remember { mutableLongStateOf(0L) }
    val exportScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    LaunchedEffect(MusicPlayerState.isPlaying, track?.id) {
        liveLyricClockMs.longValue = MusicPlayerState.positionMs
        if (!MusicPlayerState.isPlaying) return@LaunchedEffect
        var lastFrame = withFrameMillis { it }
        var basePos = MusicPlayerState.positionMs
        while (isActive) {
            withFrameMillis { now ->
                val dt = (now - lastFrame).coerceIn(0L, 120L)
                lastFrame = now
                basePos += dt
                val playerPos = MusicPlayerState.positionMs
                if (abs(playerPos - basePos) > 450L) basePos = playerPos
                liveLyricClockMs.longValue = basePos
            }
        }
    }

    fun stopActiveRecording() {
        runCatching { activeRecording?.stop() }
        CaptureAudioTap.stopSession()
        CaptureAudioTap.stopMicCapture()
        activeRecording = null
        isRecording = false
    }

    BackHandler {
        if (isRecording) stopActiveRecording()
        onDismiss()
    }

    DisposableEffect(Unit) {
        val prevKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = prevKeepScreenOn
            runCatching { activeRecording?.stop() }
            CaptureAudioTap.stopSession()
            CaptureAudioTap.stopMicCapture()
            activeRecording = null
        }
    }

    // Live camera binding whenever permission or lens direction changes
    LaunchedEffect(hasCameraPermission, useFrontCamera, previewView, lifecycleOwner) {
        val pv = previewView
        if (!hasCameraPermission || pv == null) return@LaunchedEffect

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                runCatching {
                    val provider = future.get()
                    val preferred = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val fallback = if (useFrontCamera) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    val selector = when {
                        provider.hasCamera(preferred) -> preferred
                        provider.hasCamera(fallback) -> fallback
                        else -> null
                    }
                    if (selector == null) {
                        cameraError = "No camera available on this device"
                        return@runCatching
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = pv.surfaceProvider
                    }
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.fromOrderedList(
                                listOf(Quality.FHD, Quality.HD, Quality.SD),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                            ),
                        )
                        .build()
                    val vc = VideoCapture.withOutput(recorder)

                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                    videoCapture = vc
                    cameraError = null
                }.onFailure { err ->
                    cameraError = err.message ?: "Unable to start camera preview"
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    // Live timer + synchronized frame-by-frame lyric timeline capture while recording
    LaunchedEffect(isRecording) {
        if (!isRecording) {
            elapsedSec = 0L
            return@LaunchedEffect
        }
        val startedAt = SystemClock.elapsedRealtime()
        recStartElapsedMs.longValue = startedAt
        timelineSamples.clear()
        timelineSamples.add(CaptureTimeSample(0L, liveLyricClockMs.longValue))
        while (isActive && isRecording) {
            withFrameMillis {
                val nowElapsed = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                val sec = nowElapsed / 1000L
                if (sec > elapsedSec) elapsedSec = sec
                timelineSamples.add(CaptureTimeSample(nowElapsed, liveLyricClockMs.longValue))
            }
        }
    }

    // Auto-hide saved confirmation pill after 4 seconds
    LaunchedEffect(savedUri) {
        if (savedUri != null) {
            delay(4_000L)
            savedUri = null
        }
    }

    fun toggleRecording() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (isFinalizing) {
            Toast.makeText(context, context.getString(R.string.capture_toast_finalizing), Toast.LENGTH_SHORT).show()
            return
        }
        if (isRecording) {
            stopActiveRecording()
            return
        }
        val vc = videoCapture
        if (vc == null) {
            Toast.makeText(context, context.getString(R.string.capture_toast_initializing), Toast.LENGTH_SHORT).show()
            return
        }
        savedUri = null
        val ts = System.currentTimeMillis()
        val workDir = File(context.cacheDir, "capture_work").apply { mkdirs() }
        val rawFile = File(workDir, "raw_$ts.mp4")
        val musicPcmFile = File(workDir, "music_$ts.pcm")
        val micPcmFile = if (includeMic && hasAudioPermission) File(workDir, "mic_$ts.pcm") else null

        val overlaySpec = CaptureOverlaySpec(
            trackTitle = track?.title ?: context.getString(R.string.player_not_playing),
            trackArtists = track?.artists.orEmpty(),
            artUrl = rawArt,
            deepTone = deepTone,
            seamTone = seamTone,
            accentTone = accentTone,
            lyrics = rawLines.toList(),
            alignedTranslations = alignedTranslations.toMap(),
            replaceOriginal = settingsState.lyricsReplaceOriginal,
            lyricsOffsetMs = lyricsOffsetMs,
            isUnsynced = isUnsyncedLyrics,
            motionSpec = motionSpec,
        )

        CaptureAudioTap.startSession(musicPcmFile)
        if (micPcmFile != null) {
            CaptureAudioTap.startMicCapture(micPcmFile)
        }
        val pending = vc.output.prepareRecording(context, FileOutputOptions.Builder(rawFile).build())
        runCatching {
            activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        elapsedSec = 0L
                    }
                    is VideoRecordEvent.Status -> {
                        val statSec = (event.recordingStats.recordedDurationNanos / 1_000_000_000L).coerceAtLeast(0L)
                        if (statSec > elapsedSec) elapsedSec = statSec
                    }
                    is VideoRecordEvent.Finalize -> {
                        CaptureAudioTap.stopSession()
                        CaptureAudioTap.stopMicCapture()
                        isRecording = false
                        activeRecording = null
                        val timelineCopy = timelineSamples.toList()
                        if (!event.hasError() && rawFile.exists() && rawFile.length() > 0L) {
                            isFinalizing = true
                            finalizeProgress = 0.04f
                            exportScope.launch {
                                val outUri = runCatching {
                                    CaptureVideoCompositor.composeAndSave(
                                        context = context,
                                        rawVideoFile = rawFile,
                                        musicPcmFile = musicPcmFile,
                                        micPcmFile = micPcmFile,
                                        spec = overlaySpec,
                                        timeline = timelineCopy,
                                        onProgress = { p ->
                                            exportScope.launch { finalizeProgress = p }
                                        },
                                    )
                                }.getOrNull()
                                isFinalizing = false
                                if (outUri != null) {
                                    savedUri = outUri
                                    Toast.makeText(context, context.getString(R.string.capture_toast_saved), Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, context.getString(R.string.capture_toast_save_failed), Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            runCatching { rawFile.delete() }
                            runCatching { musicPcmFile.delete() }
                            runCatching { micPcmFile?.delete() }
                            Toast.makeText(context, context.getString(R.string.capture_toast_rec_ended, event.error.toString()), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }.onFailure { err ->
            CaptureAudioTap.stopSession()
            CaptureAudioTap.stopMicCapture()
            runCatching { rawFile.delete() }
            runCatching { musicPcmFile.delete() }
            runCatching { micPcmFile?.delete() }
            isRecording = false
            activeRecording = null
            cameraError = err.message ?: "Unable to start recording"
            Toast.makeText(context, cameraError, Toast.LENGTH_SHORT).show()
        }
    }

    val hazeState = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (!hasCameraPermission) {
            CapturePermissionScreen(
                statusTop = statusTop,
                onRequest = {
                    if (permissionRequestedOnce) {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.onFailure {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                                )
                            }
                        }
                    } else {
                        permissionRequestedOnce = true
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                        )
                    }
                },
                onDismiss = onDismiss,
            )
            return@Box
        }

        // Layer 1: Full-screen live CameraX PreviewView in COMPATIBLE (TextureView) mode for blur support
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }.also { previewView = it }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle dark top scrim so status bar & top chrome remain legible over bright sky
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusTop + 84.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent),
                    ),
                ),
        )

        // Layer 2: Soft atmospheric bottom frosted blur + album art ambient gradient behind lyrics
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.60f)
                .align(Alignment.BottomCenter)
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = Color.Black,
                        tints = emptyList(),
                        blurRadius = 22.dp,
                        noiseFactor = 0f,
                        fallbackTint = HazeTint(deepTone.copy(alpha = 0.72f)),
                    ),
                ) {
                    backgroundColor = Color.Black
                    tints = emptyList()
                    blurRadius = 22.dp
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.5f)
                    progressive = HazeProgressive.verticalGradient(
                        easing = EaseInOut,
                        startIntensity = 0f,
                        endIntensity = 1f,
                    )
                }
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.18f to accentTone.copy(alpha = 0.16f),
                        0.40f to seamTone.copy(alpha = 0.56f),
                        0.68f to deepTone.copy(alpha = 0.84f),
                        1.00f to Color.Black.copy(alpha = 0.86f),
                    ),
                ),
        )

        // Layer 3: Apple-style bottom content stage (Mini Album Row + Sing Lyrics + Record Shutter)
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val topSpacerHeight = maxHeight * 0.485f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = navBottom),
            ) {
                Spacer(modifier = Modifier.height(topSpacerHeight))

                if (track != null) {
                    // Mini Cover Art + Song Title & Artist Row (aligned cleanly with lyrics margin)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(10.dp, RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1C1C1E))
                                .border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(rawArt)
                                    .size(Size.ORIGINAL)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                lineHeight = 19.sp,
                                letterSpacing = (-0.25).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (track.artists.isNotBlank()) {
                                Text(
                                    text = track.artists,
                                    color = Color.White.copy(alpha = 0.80f),
                                    fontFamily = SFProDisplay,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 13.5.sp,
                                    lineHeight = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Live Synced Apple Lyrics following exact animation, font, word sweep & progressive blur
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        CaptureModeLyricsList(
                            track = track,
                            isPlaying = MusicPlayerState.isPlaying,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // Bottom-centered Apple Capture Shutter / Stop Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppleCaptureShutterButton(
                        isRecording = isRecording,
                        onClick = { toggleRecording() },
                    )
                }
            }
        }

        // Layer 4: Top Apple Chrome (Close X left, Dynamic ● 0:06 Timer center, Flip Camera right)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusTop + 12.dp, start = 18.dp, end = 18.dp)
                .align(Alignment.TopCenter),
        ) {
            // Top-Left Close Button
            CaptureFrostedIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.capture_close),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (isRecording) stopActiveRecording()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.CenterStart),
            )

            // Top-Center Recording Indicator Pill (● 0:06), Finalizing Pill, or Saved Toast Pill
            androidx.compose.animation.AnimatedVisibility(
                visible = isRecording,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.9f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                CaptureRecordingTimerPill(elapsedSec = elapsedSec)
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isRecording && isFinalizing,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(200)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.capture_adding_lyrics_music, (finalizeProgress * 100f).roundToInt().coerceIn(0, 99)),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isRecording && !isFinalizing && savedUri != null,
                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(240)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                savedUri?.let { uri ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.64f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(uri, "video/mp4")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                    )
                                }
                            }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.capture_saved_view),
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            // Top-Right Audio Source (Song vs Song + Mic) + Front / Back Camera Switch
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                CaptureFrostedIconButton(
                    icon = if (includeMic && hasAudioPermission) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    contentDescription = stringResource(if (includeMic && hasAudioPermission) R.string.capture_song_mic_desc else R.string.capture_song_only_desc),
                    alpha = if (isRecording || isFinalizing) 0.55f else 1f,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (isRecording || isFinalizing) {
                            Toast.makeText(context, context.getString(R.string.capture_stop_rec_mic), Toast.LENGTH_SHORT).show()
                        } else if (!includeMic) {
                            if (hasAudioPermission) {
                                includeMic = true
                                Toast.makeText(context, context.getString(R.string.capture_toast_mic_on), Toast.LENGTH_SHORT).show()
                            } else {
                                pendingMicEnable = true
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                        } else {
                            includeMic = false
                            Toast.makeText(context, context.getString(R.string.capture_toast_mic_off), Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                CaptureFrostedIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(if (useFrontCamera) R.string.capture_switch_back_cam else R.string.capture_switch_front_cam),
                    rotationZ = flipRotation,
                    alpha = if (isRecording || isFinalizing) 0.55f else 1f,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (isRecording || isFinalizing) {
                            Toast.makeText(context, context.getString(R.string.capture_stop_rec_cam), Toast.LENGTH_SHORT).show()
                        } else {
                            flipSpinTarget += 180f
                            useFrontCamera = !useFrontCamera
                        }
                    },
                )
            }
        }

        if (cameraError != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusTop + 62.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = cameraError.orEmpty(),
                    color = Color.White.copy(alpha = 0.88f),
                    fontFamily = SFProDisplay,
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

@Composable
private fun CaptureRecordingTimerPill(elapsedSec: Long) {
    val pulse = rememberInfiniteTransition(label = "recDotPulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "recDotAlpha",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.64f))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(CaptureRed.copy(alpha = dotAlpha)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formatMusicDuration(elapsedSec),
            color = Color.White,
            style = TextStyle(
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                letterSpacing = 0.2.sp,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun AppleCaptureShutterButton(
    isRecording: Boolean,
    onClick: () -> Unit,
) {
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 26.dp else 58.dp,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "captureShutterInnerSize",
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 7.dp else 29.dp,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "captureShutterCorner",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(74.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(3.5.dp, Color.White.copy(alpha = 0.92f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(CaptureRed),
        )
    }
}

@Composable
private fun CaptureFrostedIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rotationZ: Float = 0f,
    alpha: Float = 1f,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(38.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { this.rotationZ = rotationZ },
        )
    }
}

@Composable
private fun CapturePermissionScreen(
    statusTop: androidx.compose.ui.unit.Dp,
    onRequest: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 28.dp),
    ) {
        CaptureFrostedIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.close),
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = statusTop + 12.dp),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141416))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.capture_cam_perm_title),
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.capture_cam_perm_body),
                color = Color.White.copy(alpha = 0.68f),
                fontFamily = SFProDisplay,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onRequest)
                    .padding(horizontal = 26.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.capture_cam_perm_btn),
                    color = Color.Black,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun CaptureModeLyricsList(
    track: MusicTrack,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val motionSpec = remember(settingsState.lyricsAnimationStyle) {
        SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
    }
    val lines = MusicPlayerState.lyrics.toList()
    val offsetMs = MusicPlayerState.lyricsOffsetMs

    val translationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
    val targetLang = settingsState.lyricsTranslateLanguage
    LaunchedEffect(track.id, targetLang) {
        if (track.id.isNotBlank() && !translationMap.containsKey(track.id)) {
            LyricsTranslationHelper.getTranslationsForSong(view.context, track.id, targetLang)
        }
    }
    val translatedLines = translationMap[track.id]
    val alignedTranslations = remember(lines, translatedLines) {
        LyricsTranslationHelper.alignTranslationsToLines(lines, translatedLines)
    }
    val isUnsynced = remember(lines) {
        lines.size > 2 && lines.count { it.timeMs > 0L } <= 1
    }

    val clockMs = remember { mutableLongStateOf(MusicPlayerState.positionMs) }
    LaunchedEffect(isPlaying, track.id) {
        clockMs.longValue = MusicPlayerState.positionMs
        if (!isPlaying) return@LaunchedEffect
        var lastFrame = withFrameMillis { it }
        var basePos = MusicPlayerState.positionMs
        while (isActive) {
            withFrameMillis { now ->
                val dt = (now - lastFrame).coerceIn(0L, 120L)
                lastFrame = now
                basePos += dt
                val playerPos = MusicPlayerState.positionMs
                if (abs(playerPos - basePos) > 450L) basePos = playerPos
                clockMs.longValue = basePos
            }
        }
    }

    val effectivePos by remember(offsetMs) {
        derivedStateOf { (clockMs.longValue + offsetMs).coerceAtLeast(0L) }
    }
    val activeIndex by remember(lines, isUnsynced) {
        derivedStateOf {
            if (isUnsynced || lines.isEmpty()) -1 else findFlagshipActiveLyricIndex(lines, effectivePos)
        }
    }
    val rows = remember(lines) { buildFlagshipLyricRows(lines) }
    val rowOfLine = remember(rows, lines) {
        IntArray(lines.size).also { map ->
            rows.forEachIndexed { rowIdx, row -> if (row is FlagshipLyricRow.Line) map[row.index] = rowIdx }
        }
    }
    val activeInterlude by remember(rows, isUnsynced) {
        derivedStateOf {
            if (isUnsynced) Int.MIN_VALUE
            else rows.firstOrNull {
                it is FlagshipLyricRow.Interlude && effectivePos in it.startMs..it.endMs
            }?.let { (it as FlagshipLyricRow.Interlude).afterIndex } ?: Int.MIN_VALUE
        }
    }

    val initialRow = remember(track.id) {
        if (activeIndex in rowOfLine.indices) rowOfLine[activeIndex] else 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRow)
    val stagger = remember(rows) { AppleLyricsStagger(rows.size + 1) }
    LaunchedEffect(stagger, motionSpec.risesWords) {
        if (motionSpec.risesWords) stagger.run()
    }

    val topPad = 2.dp
    val topPadPx = with(LocalDensity.current) { topPad.toPx() }
    LaunchedEffect(activeIndex, activeInterlude, rows.size, motionSpec.risesWords) {
        if (rows.isEmpty()) return@LaunchedEffect
        val targetRow = when {
            activeInterlude != Int.MIN_VALUE ->
                rows.indexOfFirst { it is FlagshipLyricRow.Interlude && it.afterIndex == activeInterlude }
            activeIndex in rowOfLine.indices -> rowOfLine[activeIndex]
            else -> -1
        }
        if (targetRow !in rows.indices) return@LaunchedEffect
        val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetRow }
        if (visibleItem != null) {
            val delta = visibleItem.offset - topPadPx
            if (abs(delta) > 6f) {
                if (motionSpec.risesWords) {
                    stagger.anchorRow = targetRow
                    listState.scroll {
                        var prev = 0f
                        animate(
                            initialValue = 0f,
                            targetValue = delta,
                            animationSpec = tween(durationMillis = FlagshipLyricsRecenterMs, easing = SmoothRecenterEasing),
                        ) { value, _ ->
                            val consumed = scrollBy(value - prev)
                            prev += consumed
                            if (consumed != 0f) {
                                for (item in listState.layoutInfo.visibleItemsInfo) {
                                    if (item.index > targetRow) {
                                        stagger.holdBack(item.index, consumed * 0.35f)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(durationMillis = FlagshipLyricsRecenterMs, easing = SmoothRecenterEasing),
                    )
                }
            }
        } else {
            listState.animateScrollToItem(index = targetRow, scrollOffset = (-topPadPx).roundToInt())
        }
    }

    val listCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (rows.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.capture_lyrics_unavail),
                color = Color.White.copy(alpha = 0.56f),
                fontFamily = SFProDisplay,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = topPad, bottom = 72.dp),
        modifier = modifier.flagshipVerticalListFade(
            topFadeFraction = 0.03f,
            bottomFadeStart = 0.52f,
        ),
    ) {
        itemsIndexed(
            items = rows,
            key = { _, row -> row.key },
        ) { rowIndex, row ->
            when (row) {
                is FlagshipLyricRow.Interlude -> {
                    FlagshipInterludeDots(
                        active = activeInterlude == row.afterIndex,
                        startMs = row.startMs,
                        endMs = row.endMs,
                        positionProvider = { effectivePos },
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                }
                is FlagshipLyricRow.Line -> {
                    val isCurrent = row.index == activeIndex
                    val isPast = activeIndex >= 0 && row.index < activeIndex
                    val dist = if (activeIndex < 0) 0 else abs(row.index - activeIndex)
                    val blurRadiusPx = if (isUnsynced || dist == 0) {
                        0f
                    } else {
                        CaptureLyricsBlurRadii[dist.coerceIn(0, CaptureLyricsBlurRadii.lastIndex)]
                    }
                    val lineAlpha by animateFloatAsState(
                        targetValue = when {
                            isUnsynced || isCurrent -> 1f
                            isPast -> 0.22f
                            dist == 1 -> 0.60f
                            dist == 2 -> 0.34f
                            else -> 0.16f
                        },
                        animationSpec = tween(durationMillis = 360),
                        label = "captureLineAlpha",
                    )
                    val lineScale by animateFloatAsState(
                        targetValue = when {
                            isUnsynced -> 1f
                            isCurrent -> 1.03f
                            else -> 0.98f
                        },
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
                        label = "captureLineScale",
                    )
                    val blurEffect = FlagshipBlurCache.get(blurRadiusPx, TileMode.Decal)
                    val transText = alignedTranslations[row.index]

                    FlagshipLyricLineItem(
                        entry = row.entry,
                        cleanText = row.cleanText,
                        duetSide = row.duetSide,
                        endMs = row.endMs,
                        translation = transText,
                        replaceOriginal = settingsState.lyricsReplaceOriginal && !transText.isNullOrBlank(),
                        isCurrent = isCurrent,
                        isUnsynced = isUnsynced,
                        motionSpec = motionSpec,
                        staggerLagProvider = { if (motionSpec.risesWords) stagger.lagOf(rowIndex) else 0f },
                        positionProvider = { effectivePos },
                        softLight = false,
                        bottomFadeStart = 0.52f,
                        listCoords = listCoords,
                        alpha = lineAlpha,
                        scale = lineScale,
                        blurEffect = blurEffect,
                        fontSize = CaptureLyricsFontSize,
                        lineHeight = CaptureLyricsLineHeight,
                        horizontalPadding = 24.dp,
                        verticalPadding = 6.dp,
                        baseTextAlpha = 0.46f,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            MusicPlayerState.seekTo((row.entry.timeMs - offsetMs).coerceAtLeast(0L))
                        },
                    )
                }
            }
        }
    }
}

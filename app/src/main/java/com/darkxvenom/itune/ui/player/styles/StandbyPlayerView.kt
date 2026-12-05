package com.darkxvenom.itune.ui.player.styles

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---- Clock Time & Night Ink --------------------------------------------------------------

@Immutable
private class StandbyTime(
    val hours: String,
    val minutes: String,
    val period: String?,
    val date: String,
    val shortDate: String,
    val hour: Int,
    val minute: Int,
)

private fun buildStandbyTime(context: Context, millis: Long): StandbyTime {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val is24 = DateFormat.is24HourFormat(context)
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)
    val shownHour = if (is24) hour else (hour % 12).takeIf { it != 0 } ?: 12
    val datePattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd")
    return StandbyTime(
        hours = if (is24) shownHour.toString().padStart(2, '0') else shownHour.toString(),
        minutes = minute.toString().padStart(2, '0'),
        period = if (is24) null else DateFormat.format("a", calendar).toString(),
        date = DateFormat.format(datePattern, calendar).toString(),
        shortDate = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEd"), calendar).toString(),
        hour = hour,
        minute = minute,
    )
}

@Composable
private fun rememberStandbyTime(live: Boolean): StandbyTime {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (live) {
        DisposableEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    now = System.currentTimeMillis()
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            now = System.currentTimeMillis()
            onDispose { context.unregisterReceiver(receiver) }
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            now = System.currentTimeMillis()
        }
    }
    return remember(now) { buildStandbyTime(context, now) }
}

private val StandbyOrange = Color(0xFFF4A68C)

@Stable
private class StandbyInk(
    val accent: Color,
    val sleep: () -> Float,
    val nightTinted: Boolean,
) {
    fun mainInk(): Color {
        val s = sleep().coerceIn(0f, 1f)
        val dim = 1f - 0.5f * s
        return accent.copy(alpha = dim)
    }

    fun softInk(): Color = mainInk().let { it.copy(alpha = it.alpha * 0.56f) }

    val mainProducer = ColorProducer { mainInk() }
    val softProducer = ColorProducer { softInk() }
}

private fun coverInkTone(seed: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    hsl[1] = hsl[1].coerceAtMost(0.45f)
    hsl[2] = hsl[2].coerceIn(0.68f, 0.85f)
    return Color(ColorUtils.HSLToColor(hsl))
}

@Stable
private class StandbyRest(live: Boolean) {
    var fingerDown by mutableStateOf(false)
    var wakes by mutableIntStateOf(0)
    var chromeShown by mutableStateOf(live)
    var resting by mutableStateOf(false)
    val chrome = Animatable(if (live) 1f else 0f)
    val dots = Animatable(0f)
    val sleep = Animatable(0f)
    val drift = Animatable(Offset.Zero, Offset.VectorConverter)

    fun wake() {
        wakes++
    }
}

@Composable
private fun rememberStandbyRest(live: Boolean, saverEnabled: Boolean): StandbyRest {
    val rest = remember(live) { StandbyRest(live) }
    val driftPx = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(live, rest) {
        if (!live) return@LaunchedEffect
        snapshotFlow { rest.fingerDown to rest.wakes }.collectLatest {
            rest.chromeShown = true
            rest.resting = false
            launch { rest.chrome.animateTo(1f, tween(240)) }
            launch { rest.dots.animateTo(1f, tween(240)) }
            if (rest.fingerDown) return@collectLatest
            delay(1_400L)
            launch { rest.dots.animateTo(0f, tween(550)) }
            delay(2_600L)
            rest.chromeShown = false
            launch { rest.chrome.animateTo(0f, tween(600)) }
            delay(11_000L)
            rest.resting = true
        }
    }
    LaunchedEffect(live, saverEnabled, rest) {
        if (!live) return@LaunchedEffect
        snapshotFlow { rest.resting && saverEnabled }.distinctUntilChanged().collectLatest { asleep ->
            rest.sleep.animateTo(if (asleep) 1f else 0f, tween(if (asleep) 2200 else 300))
            if (!asleep) {
                rest.drift.animateTo(Offset.Zero, tween(300))
            } else {
                while (true) {
                    delay(60_000L)
                    rest.drift.animateTo(
                        Offset((Random.nextFloat() * 2f - 1f) * driftPx, (Random.nextFloat() * 2f - 1f) * driftPx),
                        tween(4_000),
                    )
                }
            }
        }
    }
    return rest
}

// ---- Clock Faces ---------------------------------------------------------------------------

private val ClockFacesOrder = listOf(
    SettingsStore.STANDBY_CLOCK_BIG,
    SettingsStore.STANDBY_CLOCK_STACKED,
    SettingsStore.STANDBY_CLOCK_ANALOG,
    SettingsStore.STANDBY_CLOCK_COVER,
)

@Composable
private fun standbyClockStyle(size: Dp, weight: FontWeight, lineHeight: Float = 1f): TextStyle {
    val sp = with(LocalDensity.current) { size.toSp() }
    return TextStyle(
        fontFamily = SFProDisplay,
        fontWeight = weight,
        fontSize = sp,
        lineHeight = sp * lineHeight,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
}

@Composable
private fun standbyLabelStyle(size: Dp, weight: FontWeight = FontWeight.Medium): TextStyle = TextStyle(
    fontFamily = SFProDisplay,
    fontWeight = weight,
    fontSize = with(LocalDensity.current) { size.toSp() },
    letterSpacing = (-0.02).em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
private fun StandbyFlipDigits(text: String, style: TextStyle, color: ColorProducer) {
    val digitSlide = spring<IntOffset>(dampingRatio = 0.85f, stiffness = 260f)
    Row {
        text.forEachIndexed { index, char ->
            key(text.length - index) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        (slideInVertically(digitSlide) { it / 3 } + fadeIn(tween(420))) togetherWith
                            (slideOutVertically(digitSlide) { -it / 3 } + fadeOut(tween(260))) using
                            SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.Center,
                    label = "standbyDigit",
                ) { shown ->
                    BasicText(shown.toString(), style = style, color = color)
                }
            }
        }
    }
}

@Composable
private fun StandbyClockFaceView(
    face: String,
    time: StandbyTime,
    ink: StandbyInk,
    coverBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    when (face) {
        SettingsStore.STANDBY_CLOCK_STACKED -> StackedClockFace(time, ink, modifier)
        SettingsStore.STANDBY_CLOCK_ANALOG -> AnalogClockFace(time, ink, modifier)
        SettingsStore.STANDBY_CLOCK_COVER -> CoverClockFace(time, ink, coverBitmap, modifier)
        else -> BigClockFace(time, ink, modifier)
    }
}

@Composable
private fun BigClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val digits = minOf(maxHeight * 0.46f, maxWidth / 3.0f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.date, style = standbyLabelStyle(digits * 0.13f), color = ink.softProducer)
            Spacer(Modifier.height(digits * 0.04f))
            Row(verticalAlignment = Alignment.Top) {
                StandbyFlipDigits("${time.hours}:${time.minutes}", standbyClockStyle(digits, FontWeight.SemiBold), ink.mainProducer)
                time.period?.let {
                    Spacer(Modifier.width(digits * 0.06f))
                    BasicText(it, style = standbyLabelStyle(digits * 0.14f), color = ink.softProducer)
                }
            }
        }
    }
}

@Composable
private fun StackedClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val landscape = maxWidth > maxHeight
        val line = if (landscape) maxHeight * 0.44f else minOf(maxWidth * 0.50f, maxHeight * 0.30f)
        val style = standbyClockStyle(line, FontWeight.Bold, lineHeight = 0.86f)
        val numbers: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StandbyFlipDigits(time.hours.padStart(2, '0'), style, ink.mainProducer)
                StandbyFlipDigits(time.minutes, style, ink.softProducer)
            }
        }
        val dateBlock: @Composable () -> Unit = {
            Column(horizontalAlignment = if (landscape) Alignment.Start else Alignment.CenterHorizontally) {
                BasicText(time.date, style = standbyLabelStyle(line * 0.15f), color = ink.softProducer)
                time.period?.let { BasicText(it, style = standbyLabelStyle(line * 0.15f), color = ink.softProducer) }
            }
        }
        if (landscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(line * 0.3f)) {
                numbers()
                dateBlock()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(line * 0.12f)) {
                numbers()
                dateBlock()
            }
        }
    }
}

@Composable
private fun AnalogClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val landscape = maxWidth > maxHeight
        val dial = if (landscape) maxHeight * 0.76f else minOf(maxWidth * 0.76f, maxHeight * 0.48f)
        val dateText: @Composable () -> Unit = {
            BasicText(time.date, style = standbyLabelStyle(dial * 0.07f), color = ink.softProducer)
        }
        if (landscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dial * 0.16f)) {
                StandbyAnalogDial(time, ink, Modifier.size(dial))
                dateText()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(dial * 0.10f)) {
                StandbyAnalogDial(time, ink, Modifier.size(dial))
                dateText()
            }
        }
    }
}

@Composable
private fun StandbyAnalogDial(
    time: StandbyTime,
    ink: StandbyInk,
    modifier: Modifier,
    ring: Boolean = false,
) {
    val handSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 140f)
    val minuteAngleTarget = time.minute * 6f
    val hourAngleTarget = (time.hour % 12) * 30f + time.minute * 0.5f
    fun turnBetween(from: Float, to: Float) = ((to - from) % 360f + 540f) % 360f - 180f

    val minuteTurn = remember { Animatable(minuteAngleTarget) }
    val hourTurn = remember { Animatable(hourAngleTarget) }
    LaunchedEffect(time.hour, time.minute) {
        launch { minuteTurn.animateTo(minuteTurn.value + turnBetween(minuteTurn.value, minuteAngleTarget), handSpring) }
        launch { hourTurn.animateTo(hourTurn.value + turnBetween(hourTurn.value, hourAngleTarget), handSpring) }
    }

    Spacer(
        modifier.drawWithCache {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val ticks = FloatArray(60 * 4)
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90.0)
                val inner = when {
                    ring -> r * 0.86f
                    i % 5 == 0 -> r * 0.84f
                    else -> r * 0.92f
                }
                ticks[i * 4] = c.x + cos(a).toFloat() * inner
                ticks[i * 4 + 1] = c.y + sin(a).toFloat() * inner
                ticks[i * 4 + 2] = c.x + cos(a).toFloat() * r * 0.98f
                ticks[i * 4 + 3] = c.y + sin(a).toFloat() * r * 0.98f
            }
            val major = r * if (ring) 0.03f else 0.022f
            val minor = r * if (ring) 0.03f else 0.01f
            onDrawBehind {
                val colour = ink.mainInk()
                val faint = colour.copy(alpha = colour.alpha * if (ring) 0.55f else 0.35f)
                for (i in 0 until 60) {
                    val bold = !ring && i % 5 == 0
                    drawLine(
                        color = if (bold) colour else faint,
                        start = Offset(ticks[i * 4], ticks[i * 4 + 1]),
                        end = Offset(ticks[i * 4 + 2], ticks[i * 4 + 3]),
                        strokeWidth = if (bold) major else minor,
                        cap = StrokeCap.Round,
                    )
                }
                rotate(hourTurn.value, c) {
                    drawLine(colour, c, Offset(c.x, c.y - r * 0.48f), strokeWidth = r * if (ring) 0.075f else 0.055f, cap = StrokeCap.Round)
                }
                rotate(minuteTurn.value, c) {
                    drawLine(colour, c, Offset(c.x, c.y - r * 0.74f), strokeWidth = r * if (ring) 0.06f else 0.032f, cap = StrokeCap.Round)
                }
                if (!ring) {
                    drawCircle(colour, r * 0.045f, c)
                    drawCircle(Color.Black, r * 0.018f, c)
                }
            }
        },
    )
}

@Composable
private fun CoverClockFace(
    time: StandbyTime,
    ink: StandbyInk,
    coverBitmap: Bitmap?,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val digits = minOf(maxHeight * 0.54f, maxWidth / 2.75f)
        val style = standbyClockStyle(digits, FontWeight.Black)
        val text = "${time.hours}:${time.minutes}"
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.date, style = standbyLabelStyle(digits * 0.12f), color = ink.softProducer)
            Spacer(Modifier.height(digits * 0.04f))
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(digits * 1.05f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val layout = measurer.measure(text, style)
                        val topLeft = Offset((size.width - layout.size.width) / 2f, (size.height - layout.size.height) / 2f)
                        val image = coverBitmap?.asImageBitmap()
                        onDrawBehind {
                            drawRect(ink.mainInk())
                            if (image != null) {
                                val srcRatio = image.width.toFloat() / image.height.coerceAtLeast(1)
                                val dstRatio = size.width / size.height.coerceAtLeast(1f)
                                val drawW: Int
                                val drawH: Int
                                if (srcRatio > dstRatio) {
                                    drawH = size.height.toInt().coerceAtLeast(1)
                                    drawW = (drawH * srcRatio).toInt().coerceAtLeast(1)
                                } else {
                                    drawW = size.width.toInt().coerceAtLeast(1)
                                    drawH = (drawW / srcRatio).toInt().coerceAtLeast(1)
                                }
                                drawImage(
                                    image = image,
                                    dstOffset = IntOffset(((size.width - drawW) / 2f).toInt(), ((size.height - drawH) / 2f).toInt()),
                                    dstSize = IntSize(drawW, drawH),
                                )
                            }
                            drawText(layout, color = Color.Black, topLeft = topLeft, blendMode = BlendMode.DstIn)
                        }
                    },
            )
        }
    }
}

@Composable
private fun rememberCoverBitmap(url: String?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val req = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .size(640)
            .build()
        val result = ImageLoader(context).execute(req)
        bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }
    return bitmap
}

// ---- Big Clock Standby Style ---------------------------------------------------------------

@Composable
fun StandbyBigClockStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val paletteSeed = rememberArtworkPalette(artworkUrl, dark = true, fallbackAccent = Color.White).accent
    val time = rememberStandbyTime(live = !previewMode)
    val rest = rememberStandbyRest(live = !previewMode, saverEnabled = settingsState.standbyScreenSaver)
    val coverBitmap = rememberCoverBitmap(artworkUrl)

    if (!previewMode && settingsState.standbyKeepAwake) {
        val view = LocalView.current
        DisposableEffect(view) {
            val prev = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = prev }
        }
    }

    val accent = remember(settingsState.standbyNightTint, paletteSeed) {
        when (settingsState.standbyNightTint) {
            SettingsStore.STANDBY_TINT_ORANGE -> StandbyOrange
            SettingsStore.STANDBY_TINT_COVER -> coverInkTone(paletteSeed)
            else -> Color.White
        }
    }
    val ink = remember(accent, rest, settingsState.standbyNightTint) {
        StandbyInk(accent, { rest.sleep.value }, settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF)
    }
    val tones = remember(accent) {
        StyleTones(Color.Black, Color.Black, accent, accent.copy(alpha = 0.6f), Color.White.copy(alpha = 0.16f))
    }

    val sections = rememberPagerState { 2 }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(rest) {
        snapshotFlow { rest.resting }.collect { if (it) menuOpen = false }
    }

    val initialFaceIdx = ClockFacesOrder.indexOf(settingsState.standbyClockFace).coerceAtLeast(0)
    val facePager = rememberPagerState(initialPage = initialFaceIdx) { ClockFacesOrder.size }

    LaunchedEffect(facePager.settledPage) {
        if (!previewMode) {
            val faceName = ClockFacesOrder.getOrNull(facePager.settledPage) ?: return@LaunchedEffect
            if (faceName != settingsState.standbyClockFace) {
                SettingsStore.setString(context, SettingsStore.KEY_STANDBY_CLOCK_FACE, faceName)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (previewMode) Modifier else Modifier.pointerInput(rest) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        rest.fingerDown = true
                        rest.wake()
                        try {
                            do {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                            } while (ev.changes.any { it.pressed })
                        } finally {
                            rest.fingerDown = false
                        }
                    }
                },
            ),
    ) {
        VerticalPager(
            state = sections,
            flingBehavior = PagerDefaults.flingBehavior(state = sections, snapPositionalThreshold = 0.2f),
            userScrollEnabled = !previewMode && !menuOpen,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = rest.drift.value.x
                    translationY = rest.drift.value.y
                },
        ) { page ->
            val pageMod = Modifier
                .fillMaxSize()
                .padding(top = statusTop, bottom = navBottom, start = 16.dp, end = 16.dp)
                .then(
                    if (previewMode) Modifier else Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { MusicPlayerState.togglePlayPause() })
                    },
                )
            if (page == 0) {
                Box(pageMod) {
                    if (previewMode) {
                        StandbyClockFaceView(settingsState.standbyClockFace, time, ink, coverBitmap, Modifier.fillMaxSize())
                    } else {
                        HorizontalPager(
                            state = facePager,
                            flingBehavior = PagerDefaults.flingBehavior(state = facePager, snapPositionalThreshold = 0.2f),
                            modifier = Modifier.fillMaxSize(),
                        ) { fIdx ->
                            StandbyClockFaceView(ClockFacesOrder[fIdx], time, ink, coverBitmap, Modifier.fillMaxSize())
                        }
                        StandbyPageDots(
                            count = ClockFacesOrder.size,
                            selected = facePager.currentPage,
                            vertical = false,
                            alpha = rest.dots.value,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                        )
                    }
                }
            } else {
                StandbyNowPlayingPage(
                    ink = ink,
                    tones = tones,
                    time = time,
                    rest = rest,
                    artworkUrl = artworkUrl,
                    previewMode = previewMode,
                    modifier = pageMod,
                )
            }
        }

        if (!previewMode) {
            StandbyPageDots(
                count = 2,
                selected = sections.currentPage,
                vertical = true,
                alpha = rest.dots.value,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 10.dp, end = 18.dp)
                    .graphicsLayer { alpha = rest.chrome.value },
            ) {
                StyleCircle(
                    icon = Icons.Rounded.ExpandMore,
                    tones = tones,
                    size = 34.dp,
                    onClick = { menuOpen = !menuOpen },
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            StyleMenu(
                open = menuOpen,
                onOpenChange = { menuOpen = it },
                tones = tones,
                actions = actions,
                atBottom = false,
                end = 18.dp,
                edge = statusTop + 10.dp,
                buttonSize = 34.dp,
                showButton = false,
                extras = listOf(
                    StyleMenuExtra(
                        label = "Tint: ${settingsState.standbyNightTint}",
                        icon = Icons.Rounded.NightsStay,
                        active = settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF,
                        keepsOpen = true,
                    ) {
                        val next = when (settingsState.standbyNightTint) {
                            SettingsStore.STANDBY_TINT_OFF -> SettingsStore.STANDBY_TINT_ORANGE
                            SettingsStore.STANDBY_TINT_ORANGE -> SettingsStore.STANDBY_TINT_COVER
                            else -> SettingsStore.STANDBY_TINT_OFF
                        }
                        SettingsStore.setString(context, SettingsStore.KEY_STANDBY_NIGHT_TINT, next)
                    },
                    StyleMenuExtra(
                        label = "Burn-in guard",
                        icon = Icons.Rounded.Bedtime,
                        active = settingsState.standbyScreenSaver,
                        keepsOpen = true,
                    ) {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_SCREEN_SAVER, !settingsState.standbyScreenSaver)
                    },
                ),
            )
        }
    }
}

@Composable
private fun StandbyNowPlayingPage(
    ink: StandbyInk,
    tones: StyleTones,
    time: StandbyTime,
    rest: StandbyRest,
    artworkUrl: String?,
    previewMode: Boolean,
    modifier: Modifier,
) {
    val track = MusicPlayerState.currentTrack
    val position = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val duration = rememberDurationMs()
    val playing = MusicPlayerState.isPlaying

    BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Text(
            text = "${time.hours}:${time.minutes}",
            color = ink.softInk(),
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
        )

        val artBox: @Composable (Dp) -> Unit = { size ->
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val infoColumn: @Composable (Modifier) -> Unit = { colMod ->
            Column(colMod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                    color = ink.mainInk(),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!track?.artists.isNullOrBlank()) {
                    Text(
                        text = track?.artists.orEmpty(),
                        color = ink.softInk(),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val fraction = (position.positionMs().toFloat() / duration).coerceIn(0f, 1f)
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    drawRoundRect(ink.softInk().copy(alpha = 0.25f), cornerRadius = CornerRadius(4f))
                    drawRoundRect(ink.mainInk(), size = Size(size.width * fraction, size.height), cornerRadius = CornerRadius(4f))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer { alpha = rest.chrome.value },
                ) {
                    StyleCircle(Icons.Rounded.SkipPrevious, tones, size = 38.dp, onClick = { MusicPlayerState.skipPrevious() })
                    StyleCircle(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, tones, size = 44.dp, onClick = { MusicPlayerState.togglePlayPause() })
                    StyleCircle(Icons.Rounded.SkipNext, tones, size = 38.dp, onClick = { MusicPlayerState.skipNext() })
                }
            }
        }

        if (landscape) {
            val cover = minOf(maxHeight * 0.65f, maxWidth * 0.36f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 36.dp),
            ) {
                artBox(cover)
                Spacer(Modifier.width(28.dp))
                infoColumn(Modifier.weight(1f))
            }
        } else {
            val cover = minOf(maxWidth * 0.72f, maxHeight * 0.42f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 24.dp),
            ) {
                artBox(cover)
                Spacer(Modifier.height(22.dp))
                infoColumn(Modifier.fillMaxWidth())
            }
        }
    }
}

// ---- Split-Tile Standby Mode (Music + Animated Lyrics / Clocks) ----------------------------

@Composable
fun StandbyTilesStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val paletteSeed = rememberArtworkPalette(artworkUrl, dark = true, fallbackAccent = Color.White).accent
    val time = rememberStandbyTime(live = !previewMode)
    val rest = rememberStandbyRest(live = !previewMode, saverEnabled = settingsState.standbyScreenSaver)

    if (!previewMode && settingsState.standbyKeepAwake) {
        val view = LocalView.current
        DisposableEffect(view) {
            val prev = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = prev }
        }
    }

    val accent = remember(settingsState.standbyNightTint, paletteSeed) {
        when (settingsState.standbyNightTint) {
            SettingsStore.STANDBY_TINT_ORANGE -> StandbyOrange
            SettingsStore.STANDBY_TINT_COVER -> coverInkTone(paletteSeed)
            else -> Color.White
        }
    }
    val ink = remember(accent, rest, settingsState.standbyNightTint) {
        StandbyInk(accent, { rest.sleep.value }, settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF)
    }
    val tones = remember(accent) {
        StyleTones(Color.Black, Color.Black, accent, accent.copy(alpha = 0.6f), Color.White.copy(alpha = 0.16f))
    }

    val musicPager = rememberPagerState { 2 }
    val infoPager = rememberPagerState(initialPage = if (previewMode) 1 else 0) { 5 }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(rest) {
        snapshotFlow { rest.resting }.collect { if (it) menuOpen = false }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (previewMode) Modifier else Modifier.pointerInput(rest) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        rest.fingerDown = true
                        rest.wake()
                        try {
                            do {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                            } while (ev.changes.any { it.pressed })
                        } finally {
                            rest.fingerDown = false
                        }
                    }
                },
            ),
    ) {
        val wide = maxWidth > maxHeight
        val driftMod = Modifier.graphicsLayer {
            translationX = rest.drift.value.x
            translationY = rest.drift.value.y
        }

        val musicTile: @Composable (Modifier) -> Unit = { mod ->
            StandbyMusicTile(
                pager = musicPager,
                ink = ink,
                artworkUrl = artworkUrl,
                wide = wide,
                topInset = statusTop,
                bottomInset = if (wide) navBottom else 0.dp,
                live = !previewMode,
                dotsAlpha = rest.dots.value,
                modifier = mod,
            )
        }

        val infoTile: @Composable (Modifier) -> Unit = { mod ->
            StandbyInfoTile(
                pager = infoPager,
                time = time,
                ink = ink,
                topInset = if (wide) statusTop else 0.dp,
                bottomInset = navBottom,
                live = !previewMode,
                dotsAlpha = rest.dots.value,
                modifier = mod,
            )
        }

        if (wide) {
            Row(Modifier.fillMaxSize().then(driftMod)) {
                musicTile(Modifier.weight(0.45f).fillMaxHeight())
                infoTile(Modifier.weight(0.55f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize().then(driftMod)) {
                musicTile(Modifier.weight(0.50f).fillMaxWidth())
                infoTile(Modifier.weight(0.50f).fillMaxWidth())
            }
        }

        if (!previewMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (wide) Modifier.fillMaxWidth(0.55f) else Modifier.fillMaxWidth())
                    .padding(top = statusTop + 10.dp, end = 18.dp)
                    .graphicsLayer { alpha = rest.chrome.value },
            ) {
                StyleCircle(
                    icon = Icons.Rounded.ExpandMore,
                    tones = tones,
                    size = 34.dp,
                    onClick = { menuOpen = !menuOpen },
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            StyleMenu(
                open = menuOpen,
                onOpenChange = { menuOpen = it },
                tones = tones,
                actions = actions,
                atBottom = false,
                end = 18.dp,
                edge = statusTop + 10.dp,
                buttonSize = 34.dp,
                showButton = false,
                extras = listOf(
                    StyleMenuExtra(
                        label = "Tint: ${settingsState.standbyNightTint}",
                        icon = Icons.Rounded.NightsStay,
                        active = settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF,
                        keepsOpen = true,
                    ) {
                        val next = when (settingsState.standbyNightTint) {
                            SettingsStore.STANDBY_TINT_OFF -> SettingsStore.STANDBY_TINT_ORANGE
                            SettingsStore.STANDBY_TINT_ORANGE -> SettingsStore.STANDBY_TINT_COVER
                            else -> SettingsStore.STANDBY_TINT_OFF
                        }
                        SettingsStore.setString(context, SettingsStore.KEY_STANDBY_NIGHT_TINT, next)
                    },
                    StyleMenuExtra(
                        label = "Burn-in guard",
                        icon = Icons.Rounded.Bedtime,
                        active = settingsState.standbyScreenSaver,
                        keepsOpen = true,
                    ) {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_SCREEN_SAVER, !settingsState.standbyScreenSaver)
                    },
                ),
            )
        }
    }
}

@Composable
private fun StandbyMusicTile(
    pager: PagerState,
    ink: StandbyInk,
    artworkUrl: String?,
    wide: Boolean,
    topInset: Dp,
    bottomInset: Dp,
    live: Boolean,
    dotsAlpha: Float,
    modifier: Modifier,
) {
    val track = MusicPlayerState.currentTrack
    val playing = MusicPlayerState.isPlaying
    val liked = track != null && MusicPlayerState.isFavorite(track.id)
    val position = rememberLivePosition(animated = live, active = live)
    val duration = rememberDurationMs()
    val tintMatrix = remember(ink.nightTinted) {
        if (ink.nightTinted) ColorMatrix().apply { setToSaturation(0.25f) } else null
    }

    Box(modifier.styleSongGestures(enabled = live, interactive = { live })) {
        VerticalPager(
            state = pager,
            flingBehavior = PagerDefaults.flingBehavior(state = pager, snapPositionalThreshold = 0.2f),
            userScrollEnabled = live,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == 0) {
                Box(Modifier.fillMaxSize()) {
                    if (!artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = tintMatrix?.let { ColorFilter.colorMatrix(it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0xFF141417)))
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.90f)))
                                if (wide) drawRect(Brush.horizontalGradient(0.55f to Color.Transparent, 1f to Color.Black))
                            },
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 20.dp, top = topInset + 8.dp, bottom = bottomInset + 16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f))) {
                                if (!artworkUrl.isNullOrBlank()) {
                                    AsyncImage(model = artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                BasicText(
                                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                                    style = standbyLabelStyle(18.dp, FontWeight.Bold),
                                    color = ink.mainProducer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                BasicText(
                                    text = track?.artists.orEmpty(),
                                    style = standbyLabelStyle(13.dp),
                                    color = ink.softProducer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = if (liked) Color(0xFFFF375F) else ink.softInk(),
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable(enabled = live) { track?.let { MusicPlayerState.toggleFavorite(it) } },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        val frac = (position.positionMs().toFloat() / duration).coerceIn(0f, 1f)
                        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                            drawRoundRect(Color.White.copy(alpha = 0.25f), cornerRadius = CornerRadius(4f))
                            drawRoundRect(ink.mainInk(), size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(4f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, null, tint = ink.mainInk(), modifier = Modifier.size(26.dp).clickable(enabled = live) { MusicPlayerState.skipPrevious() })
                            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = ink.mainInk(), modifier = Modifier.size(28.dp).clickable(enabled = live) { MusicPlayerState.togglePlayPause() })
                            Icon(Icons.Rounded.SkipNext, null, tint = ink.mainInk(), modifier = Modifier.size(26.dp).clickable(enabled = live) { MusicPlayerState.skipNext() })
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset),
                ) {
                    val coverSize = minOf(maxHeight - 130.dp, maxWidth - 150.dp).coerceAtLeast(64.dp)
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF1C1C1E))
                            .padding(16.dp),
                    ) {
                        BasicText("NOW PLAYING", style = standbyLabelStyle(10.dp, FontWeight.SemiBold), color = ink.softProducer)
                        BasicText(
                            text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                            style = standbyLabelStyle(17.dp, FontWeight.Bold),
                            color = ink.mainProducer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(coverSize + 52.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(coverSize).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f))) {
                                if (!artworkUrl.isNullOrBlank()) {
                                    AsyncImage(model = artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, null, tint = ink.mainInk(), modifier = Modifier.size(24.dp).clickable(enabled = live) { MusicPlayerState.skipPrevious() })
                                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = ink.mainInk(), modifier = Modifier.size(26.dp).clickable(enabled = live) { MusicPlayerState.togglePlayPause() })
                                Icon(Icons.Rounded.SkipNext, null, tint = ink.mainInk(), modifier = Modifier.size(24.dp).clickable(enabled = live) { MusicPlayerState.skipNext() })
                            }
                        }
                    }
                }
            }
        }
        if (live) {
            StandbyPageDots(
                count = 2,
                selected = pager.currentPage,
                vertical = true,
                alpha = dotsAlpha,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp),
            )
        }
    }
}

@Composable
private fun StandbyInfoTile(
    pager: PagerState,
    time: StandbyTime,
    ink: StandbyInk,
    topInset: Dp,
    bottomInset: Dp,
    live: Boolean,
    dotsAlpha: Float,
    modifier: Modifier,
) {
    Box(modifier.background(Color.Black)) {
        VerticalPager(
            state = pager,
            flingBehavior = PagerDefaults.flingBehavior(state = pager, snapPositionalThreshold = 0.2f),
            userScrollEnabled = live,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val pageMod = Modifier.fillMaxSize().padding(top = topInset + 10.dp, bottom = bottomInset + 10.dp, start = 14.dp, end = 14.dp)
            when (page) {
                0 -> StandbyLyricsTilePage(ink = ink, live = live, modifier = pageMod)
                1 -> StandbyStackedTilePage(time = time, ink = ink, modifier = pageMod)
                2 -> BoxWithConstraints(pageMod, contentAlignment = Alignment.Center) {
                    StandbyAnalogDial(time, ink, Modifier.size(minOf(maxHeight * 0.76f, maxWidth * 0.72f)), ring = true)
                }
                3 -> StandbyBarsTilePage(time = time, ink = ink, analog = false, live = live, modifier = pageMod)
                else -> StandbyBarsTilePage(time = time, ink = ink, analog = true, live = live, modifier = pageMod)
            }
        }
        if (live) {
            StandbyPageDots(
                count = 5,
                selected = pager.currentPage,
                vertical = true,
                alpha = dotsAlpha,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            )
        }
    }
}

@Composable
private fun StandbyLyricsTilePage(
    ink: StandbyInk,
    live: Boolean,
    modifier: Modifier,
) {
    val entries = remember(MusicPlayerState.lyrics, MusicPlayerState.currentTrack?.id) { buildStyleLyricsEntries() }
    val pos = rememberLyricsPosition(rememberLivePosition(animated = live, active = live))
    val activeIdx by remember(entries, pos) {
        derivedStateOf { findActiveStyleLyricIndex(entries, pos.positionMs()).coerceAtLeast(0) }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx, entries.size) {
        if (entries.isNotEmpty() && activeIdx in entries.indices) {
            listState.animateScrollToItem(activeIdx)
        }
    }

    if (entries.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = MusicPlayerState.currentTrack?.title ?: "StandBy Lyrics",
                color = ink.softInk(),
                fontFamily = SFProDisplay,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    CompositionLocalProvider(LocalContentColor provides ink.mainInk()) {
        LazyColumn(
            state = listState,
            userScrollEnabled = false,
            contentPadding = PaddingValues(top = 28.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = modifier,
        ) {
            itemsIndexed(entries) { idx, entry ->
                val state = when {
                    idx == activeIdx -> AppleLyricsLineState.ACTIVE
                    idx < activeIdx -> AppleLyricsLineState.PAST
                    else -> AppleLyricsLineState.UPCOMING
                }
                AppleLyricsGlowLine(
                    text = entry.text,
                    words = entry.words,
                    state = state,
                    blurStage = if (abs(idx - activeIdx) <= 1) abs(idx - activeIdx) else 2,
                    browsing = false,
                    isSelected = false,
                    positionProvider = { pos.positionMs() },
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    onClick = { if (live) MusicPlayerState.seekTo(entry.time) },
                    onLongClick = {},
                )
            }
        }
    }
}

@Composable
private fun StandbyStackedTilePage(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val line = minOf(maxHeight * 0.30f, maxWidth * 0.36f)
        val style = standbyClockStyle(line, FontWeight.ExtraBold, lineHeight = 0.86f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.shortDate.lowercase(Locale.getDefault()), style = standbyLabelStyle(line * 0.17f, FontWeight.Bold), color = ink.mainProducer)
            Spacer(Modifier.height(line * 0.10f))
            StandbyFlipDigits(time.hours.padStart(2, '0'), style, ink.mainProducer)
            StandbyFlipDigits(time.minutes, style, ink.mainProducer)
        }
    }
}

@Composable
private fun StandbyBarsTilePage(
    time: StandbyTime,
    ink: StandbyInk,
    analog: Boolean,
    live: Boolean,
    modifier: Modifier,
) {
    val playing = MusicPlayerState.isPlaying
    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(live, playing) {
        if (!live || !playing) return@LaunchedEffect
        val start = System.nanoTime()
        while (true) {
            withFrameNanos { now -> animTime = (now - start) / 1_000_000_000f }
        }
    }

    BoxWithConstraints(modifier) {
        val digits = minOf(maxHeight * 0.18f, maxWidth * 0.16f)
        if (analog) {
            StandbyAnalogDial(
                time = time,
                ink = ink,
                ring = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 18.dp)
                    .size(digits * 1.25f),
            )
        } else {
            Box(Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 18.dp)) {
                StandbyFlipDigits("${time.hours}:${time.minutes}", standbyClockStyle(digits, FontWeight.ExtraBold), ink.mainProducer)
            }
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight * 0.42f)
                .padding(horizontal = 8.dp),
        ) {
            val count = ((size.width + 16.dp.toPx()) / 28.dp.toPx()).toInt().coerceIn(5, 16)
            val gap = 14.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(6f)
            val restH = 12.dp.toPx()
            val col = ink.mainInk()
            for (i in 0 until count) {
                val lvl = if (live && playing) {
                    (0.2f + 0.72f * abs(sin(animTime * 3.4f + i * 0.72f)) * abs(cos(animTime * 2.1f + i * 0.35f))).coerceIn(0.08f, 1f)
                } else {
                    0.18f + 0.22f * abs(sin(i * 0.85f))
                }
                val h = restH + (size.height - restH) * lvl
                drawRoundRect(
                    color = col,
                    topLeft = Offset(i * (barW + gap), size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f),
                )
            }
        }
    }
}

@Composable
private fun StandbyPageDots(
    count: Int,
    selected: Int,
    vertical: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val dot = 6.dp
    val gap = 8.dp
    val length = dot * count + gap * (count - 1)
    Spacer(
        modifier
            .size(if (vertical) DpSize(dot, length) else DpSize(length, dot))
            .drawBehind {
                if (alpha <= 0.01f) return@drawBehind
                val dPx = dot.toPx()
                val step = (dot + gap).toPx()
                for (i in 0 until count) {
                    val on = i == selected
                    val cx = if (vertical) dPx / 2f else i * step + dPx / 2f
                    val cy = if (vertical) i * step + dPx / 2f else dPx / 2f
                    drawCircle(
                        color = Color.White.copy(alpha = (if (on) 0.85f else 0.28f) * alpha),
                        radius = dPx / 2f,
                        center = Offset(cx, cy),
                    )
                }
            },
    )
}

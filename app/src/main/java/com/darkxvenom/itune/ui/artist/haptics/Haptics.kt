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

package com.darkxvenom.itune.ui.artist.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.darkxvenom.itune.data.library.SettingsStore

enum class HapticStrength {
    GENTLE,
    STRONG;

    companion object {
        fun fromPref(raw: String?): HapticStrength =
            if (raw.equals("Strong", ignoreCase = true)) STRONG else GENTLE
    }
}

enum class Haptic {
    Tick,
    Tap,
    Select,
    ToggleOn,
    ToggleOff,
    SkipNext,
    SkipPrevious,
    Resume,
    Pause,
    Expand,
    Play,
    Skip,
    Like,
    Unlike,
    SheetOpen,
    SheetClose,
    LongPress,
    Confirm,
    Reject,
    EdgeBump,
}

@Stable
class Haptics internal constructor(
    context: Context,
    private val view: View? = null,
) : HapticFeedback {
    private val app = context.applicationContext

    fun play(haptic: Haptic) {
        if (!SettingsStore.isHapticsEnabled()) return
        val strength = HapticStrength.fromPref(SettingsStore.state.value.hapticStrength)
        HapticEngine.fire(app, view, haptic, strength, isPreview = false)
    }

    fun preview(haptic: Haptic, strength: HapticStrength) {
        HapticEngine.fire(app, view, haptic, strength, isPreview = true)
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val cue = when (hapticFeedbackType) {
            HapticFeedbackType.LongPress -> Haptic.LongPress
            HapticFeedbackType.TextHandleMove,
            HapticFeedbackType.SegmentTick,
            HapticFeedbackType.SegmentFrequentTick -> Haptic.Tick
            HapticFeedbackType.Confirm -> Haptic.Confirm
            HapticFeedbackType.Reject -> Haptic.Reject
            HapticFeedbackType.ToggleOn -> Haptic.ToggleOn
            HapticFeedbackType.ToggleOff -> Haptic.ToggleOff
            HapticFeedbackType.GestureThresholdActivate -> Haptic.Play
            HapticFeedbackType.GestureEnd -> Haptic.SheetClose
            else -> Haptic.Tap
        }
        play(cue)
    }

    companion object {
        fun playHoldRamp(context: Context, durationMs: Long = 110L) {
            if (!SettingsStore.isHapticsEnabled()) return
            val strength = HapticStrength.fromPref(SettingsStore.state.value.hapticStrength)
            HapticEngine.playHoldRamp(context.applicationContext, strength, durationMs)
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { Haptics(context, view) }
}

private class Beat(val kind: Kind, val scale: Float, val gapMs: Long) {
    enum class Kind(val pulseMs: Long, val amplitude: Int) {
        Tick(7, 92),
        LowTick(9, 80),
        Click(14, 195),
        Thud(18, 225),
    }
}

private fun rhythmOf(haptic: Haptic, strong: Boolean): List<Beat> {
    val s = if (strong) 1.0f else 0.48f
    return when (haptic) {
        Haptic.Tick -> listOf(Beat(Beat.Kind.LowTick, 0.55f * s, 0))
        Haptic.Tap -> listOf(Beat(Beat.Kind.Tick, 0.72f * s, 0))
        Haptic.Select -> listOf(
            Beat(Beat.Kind.Tick, 0.52f * s, 0),
            Beat(Beat.Kind.Click, 0.85f * s, 16),
        )
        Haptic.ToggleOn -> listOf(
            Beat(Beat.Kind.LowTick, 0.55f * s, 0),
            Beat(Beat.Kind.Click, 0.90f * s, 16),
        )
        Haptic.ToggleOff -> listOf(
            Beat(Beat.Kind.LowTick, 0.70f * s, 0),
        )
        Haptic.SkipNext, Haptic.Skip -> listOf(
            Beat(Beat.Kind.Click, 0.82f * s, 0),
            Beat(Beat.Kind.Tick, 0.56f * s, 22),
        )
        Haptic.SkipPrevious -> listOf(
            Beat(Beat.Kind.Tick, 0.56f * s, 0),
            Beat(Beat.Kind.Click, 0.82f * s, 22),
        )
        Haptic.Resume, Haptic.Play -> listOf(
            Beat(Beat.Kind.Tick, 0.52f * s, 0),
            Beat(Beat.Kind.Click, 0.96f * s, 18),
        )
        Haptic.Pause -> listOf(Beat(Beat.Kind.Click, 0.84f * s, 0))
        Haptic.Like -> listOf(
            Beat(Beat.Kind.Tick, 0.72f * s, 0),
            Beat(Beat.Kind.Thud, 1.0f * s, 54),
        )
        Haptic.Unlike -> listOf(Beat(Beat.Kind.LowTick, 0.58f * s, 0))
        Haptic.SheetOpen -> listOf(Beat(Beat.Kind.Thud, 0.78f * s, 0))
        Haptic.SheetClose -> listOf(Beat(Beat.Kind.LowTick, 0.56f * s, 0))
        Haptic.LongPress -> listOf(Beat(Beat.Kind.Thud, 0.95f * s, 0))
        Haptic.Confirm -> listOf(
            Beat(Beat.Kind.Tick, 0.68f * s, 0),
            Beat(Beat.Kind.Click, 0.96f * s, 40),
        )
        Haptic.Reject -> listOf(
            Beat(Beat.Kind.Thud, 0.88f * s, 0),
            Beat(Beat.Kind.Thud, 0.88f * s, 48),
        )
        Haptic.EdgeBump -> listOf(Beat(Beat.Kind.Thud, 0.66f * s, 0))
        Haptic.Expand -> listOf(
            Beat(Beat.Kind.Tick, 0.45f * s, 0),
            Beat(Beat.Kind.Tick, 0.62f * s, 12),
            Beat(Beat.Kind.Click, 0.80f * s, 12),
        )
    }
}

private object HapticEngine {
    @Volatile private var lastFiredMs: Long = 0L
    @Volatile private var lastCue: Haptic? = null
    @Volatile private var previewHoldUntilMs: Long = 0L

    @Volatile private var cachedDevice: VibratorDevice? = null
    @Volatile private var probed: Boolean = false

    private val legacyAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    fun fire(
        app: Context,
        view: View?,
        haptic: Haptic,
        strength: HapticStrength,
        isPreview: Boolean,
    ) {
        val now = SystemClock.uptimeMillis()
        if (isPreview) {
            previewHoldUntilMs = now + 120L
        } else {
            if (now < previewHoldUntilMs) return
            val minGap = if (haptic == Haptic.Tick) 8L else 18L
            if (now - lastFiredMs < minGap && (lastCue == haptic || haptic == Haptic.Tap || haptic == Haptic.Tick)) {
                return
            }
        }
        lastFiredMs = now
        lastCue = haptic

        val strong = strength == HapticStrength.STRONG
        val device = deviceOf(app)
        if (device != null) {
            val played = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    OreoEffects.play(device, haptic, strong, legacyAttributes)
                } else {
                    playLegacy(device.vibrator, haptic, strong)
                }
            }.getOrDefault(false)
            if (played) return
        }

        if (view != null) {
            playViewFallback(view, haptic, strong)
        }
    }

    fun playHoldRamp(app: Context, strength: HapticStrength, durationMs: Long) {
        val device = deviceOf(app) ?: return
        val strong = strength == HapticStrength.STRONG
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && device.canScaleAmplitude) {
                OreoEffects.playHoldRamp(device.vibrator, strong, durationMs, legacyAttributes)
            } else {
                @Suppress("DEPRECATION")
                device.vibrator.vibrate(if (strong) 28L else 16L, legacyAttributes)
            }
        }
    }

    private fun playLegacy(vibrator: Vibrator, haptic: Haptic, strong: Boolean): Boolean {
        val beats = rhythmOf(haptic, strong)
        @Suppress("DEPRECATION")
        if (beats.size <= 1) {
            val ms = legacyDurationMs(haptic, strong)
            vibrator.vibrate(ms, legacyAttributes)
        } else {
            val pattern = LongArray(beats.size * 2)
            beats.forEachIndexed { i, beat ->
                pattern[i * 2] = if (i == 0) 0L else beat.gapMs.coerceAtLeast(18L)
                pattern[i * 2 + 1] = ((beat.kind.pulseMs * if (strong) 2.2f else 1.5f)
                    .toLong()).coerceIn(10L, 38L)
            }
            vibrator.vibrate(pattern, -1, legacyAttributes)
        }
        return true
    }

    private fun legacyDurationMs(haptic: Haptic, strong: Boolean): Long = when (haptic) {
        Haptic.Tick -> if (strong) 12L else 8L
        Haptic.Tap, Haptic.ToggleOff, Haptic.Unlike, Haptic.SheetClose -> if (strong) 18L else 12L
        Haptic.Like, Haptic.LongPress, Haptic.Confirm, Haptic.Reject -> if (strong) 32L else 20L
        else -> if (strong) 24L else 16L
    }

    private fun playViewFallback(view: View, haptic: Haptic, strong: Boolean) {
        val constant = when (haptic) {
            Haptic.Tick -> HapticFeedbackConstants.CLOCK_TICK
            Haptic.LongPress -> HapticFeedbackConstants.LONG_PRESS
            Haptic.Confirm -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            Haptic.Reject -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            Haptic.Play, Haptic.Resume, Haptic.Pause, Haptic.Skip, Haptic.SkipNext, Haptic.SkipPrevious, Haptic.Like ->
                if (strong) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.KEYBOARD_TAP
            else -> if (strong) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.CLOCK_TICK
        }
        @Suppress("DEPRECATION")
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }

    private fun deviceOf(app: Context): VibratorDevice? {
        cachedDevice?.let { return it }
        synchronized(this) {
            if (probed) return cachedDevice
            probed = true
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Api31Vibrator.get(app)
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return null
            val canScaleAmplitude = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                OreoEffects.hasAmplitude(vibrator)
            val canComposeBasic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                Api30Primitives.supportsBasic(vibrator)
            val canComposeRich = canComposeBasic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                Api31Primitives.supportsRich(vibrator)
            cachedDevice = VibratorDevice(
                vibrator = vibrator,
                canScaleAmplitude = canScaleAmplitude,
                canComposeBasic = canComposeBasic,
                canComposeRich = canComposeRich,
            )
            return cachedDevice
        }
    }
}

private class VibratorDevice(
    val vibrator: Vibrator,
    val canScaleAmplitude: Boolean,
    val canComposeBasic: Boolean,
    val canComposeRich: Boolean,
)

@RequiresApi(Build.VERSION_CODES.O)
private object OreoEffects {
    private val cache = HashMap<Pair<Haptic, Boolean>, VibrationEffect>()

    fun hasAmplitude(vibrator: Vibrator): Boolean =
        runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)

    fun play(
        device: VibratorDevice,
        haptic: Haptic,
        strong: Boolean,
        legacyAttributes: AudioAttributes,
    ): Boolean {
        val effect = synchronized(cache) {
            cache.getOrPut(haptic to strong) { compile(device, haptic, strong) }
        }
        send(device.vibrator, effect, legacyAttributes)
        return true
    }

    fun playHoldRamp(
        vibrator: Vibrator,
        strong: Boolean,
        durationMs: Long,
        legacyAttributes: AudioAttributes,
    ) {
        val ceiling = if (strong) 243f else 125f
        val steps = 8
        val stepMs = (durationMs / steps).coerceAtLeast(8L)
        val timings = LongArray(steps) { stepMs }
        val amplitudes = IntArray(steps) { i ->
            val t = (i + 1f) / steps
            (10 + ceiling * t * t).toInt().coerceIn(1, 255)
        }
        send(vibrator, VibrationEffect.createWaveform(timings, amplitudes, -1), legacyAttributes)
    }

    private fun compile(device: VibratorDevice, haptic: Haptic, strong: Boolean): VibrationEffect {
        if (device.canComposeBasic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Api30Primitives.compose(rhythmOf(haptic, strong), device.canComposeRich)
        }
        if (device.canScaleAmplitude) {
            val beats = rhythmOf(haptic, strong)
            if (beats.size == 1) {
                val b = beats[0]
                val amp = (b.kind.amplitude * b.scale).toInt().coerceIn(1, 255)
                val dur = (b.kind.pulseMs * if (strong) 1.0f else 0.72f).toLong().coerceAtLeast(5L)
                return VibrationEffect.createOneShot(dur, amp)
            }
            val timings = LongArray(beats.size * 2)
            val amplitudes = IntArray(beats.size * 2)
            beats.forEachIndexed { i, beat ->
                timings[i * 2] = beat.gapMs
                timings[i * 2 + 1] = beat.kind.pulseMs
                amplitudes[i * 2] = 0
                amplitudes[i * 2 + 1] = (beat.kind.amplitude * beat.scale).toInt().coerceIn(1, 255)
            }
            return VibrationEffect.createWaveform(timings, amplitudes, -1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return Api29Predefined.effectFor(haptic, strong)
        }
        val duration = when (haptic) {
            Haptic.Tick -> if (strong) 10L else 6L
            Haptic.Tap, Haptic.ToggleOff, Haptic.Unlike, Haptic.SheetClose -> if (strong) 14L else 9L
            Haptic.Like, Haptic.LongPress, Haptic.Confirm, Haptic.Reject -> if (strong) 26L else 16L
            else -> if (strong) 20L else 12L
        }
        return VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE)
    }

    private fun send(
        vibrator: Vibrator,
        effect: VibrationEffect,
        legacyAttributes: AudioAttributes,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33TouchVibration.send(vibrator, effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, legacyAttributes)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private object Api29Predefined {
    fun effectFor(haptic: Haptic, strong: Boolean): VibrationEffect {
        val id = when (haptic) {
            Haptic.Tick -> VibrationEffect.EFFECT_TICK
            Haptic.Tap, Haptic.ToggleOff, Haptic.Unlike, Haptic.SheetClose ->
                if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
            Haptic.Like, Haptic.Confirm, Haptic.Reject -> VibrationEffect.EFFECT_DOUBLE_CLICK
            Haptic.LongPress -> VibrationEffect.EFFECT_HEAVY_CLICK
            else -> if (strong) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
        }
        return VibrationEffect.createPredefined(id)
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private object Api30Primitives {
    fun supportsBasic(vibrator: Vibrator): Boolean = runCatching {
        vibrator.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_CLICK,
        )
    }.getOrDefault(false)

    fun compose(beats: List<Beat>, rich: Boolean): VibrationEffect {
        var composition = VibrationEffect.startComposition()
        beats.forEach { beat ->
            val primitive = when (beat.kind) {
                Beat.Kind.Tick -> VibrationEffect.Composition.PRIMITIVE_TICK
                Beat.Kind.Click -> VibrationEffect.Composition.PRIMITIVE_CLICK
                Beat.Kind.LowTick -> if (rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                } else {
                    VibrationEffect.Composition.PRIMITIVE_TICK
                }
                Beat.Kind.Thud -> if (rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    VibrationEffect.Composition.PRIMITIVE_THUD
                } else {
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                }
            }
            composition = composition.addPrimitive(
                primitive,
                beat.scale.coerceIn(0.15f, 1.0f),
                beat.gapMs.toInt(),
            )
        }
        return composition.compose()
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31Vibrator {
    fun get(app: Context): Vibrator? =
        app.getSystemService(VibratorManager::class.java)?.defaultVibrator
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31Primitives {
    fun supportsRich(vibrator: Vibrator): Boolean = runCatching {
        vibrator.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
        )
    }.getOrDefault(false)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33TouchVibration {
    private val attributes: VibrationAttributes = VibrationAttributes.Builder()
        .setUsage(VibrationAttributes.USAGE_TOUCH)
        .build()

    fun send(vibrator: Vibrator, effect: VibrationEffect) {
        vibrator.vibrate(effect, attributes)
    }
}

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

package com.darkxvenom.itune.ui.wrap

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive 3D Wrap Orb that drops from the top on app launch, travels across the display
 * steered by the device's compass & tilt sensors, and expands into Slide 1 of Wrap when tapped.
 */
@Composable
fun WrapCompassOrbOverlay(
    year: Int,
    hasMiniPlayer: Boolean,
    onTapOrb: (centerOffset: Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    val orbSizeDp = 88.dp
    val orbSizePx = with(density) { orbSizeDp.toPx() }
    val topMarginPx = with(density) { 86.dp.toPx() }
    val bottomMarginPx = with(density) { if (hasMiniPlayer) 200.dp.toPx() else 136.dp.toPx() }
    val sideMarginPx = with(density) { 18.dp.toPx() }

    // Live sensor target accelerations & compass heading
    var compassAzimuthRad by remember { mutableFloatStateOf(0f) }
    var targetCompassX by remember { mutableFloatStateOf(0f) }
    var targetCompassY by remember { mutableFloatStateOf(0f) }
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sm == null) {
            onDispose { }
        } else {
            val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = if (rotSensor == null) sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
            val magSensor = if (rotSensor == null) sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) else null
            val rotMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            val accelValues = FloatArray(3)
            val magValues = FloatArray(3)
            var hasAccel = false
            var hasMag = false

            fun updateFromOrientation(azimuth: Float, pitch: Float, roll: Float) {
                compassAzimuthRad = azimuth
                // Compass heading vector on screen
                targetCompassX = sin(azimuth.toDouble()).toFloat()
                targetCompassY = -cos(azimuth.toDouble()).toFloat()
                // Comfortable viewing tilt baseline (~36 deg)
                val relPitch = (pitch + 0.62f).coerceIn(-0.6f, 0.6f)
                val relRoll = roll.coerceIn(-0.6f, 0.6f)
                targetTiltX = relRoll
                targetTiltY = -relPitch
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                            SensorManager.getOrientation(rotMatrix, orientation)
                            updateFromOrientation(orientation[0], orientation[1], orientation[2])
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, accelValues, 0, 3)
                            hasAccel = true
                            if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, accelValues, magValues)) {
                                SensorManager.getOrientation(rotMatrix, orientation)
                                updateFromOrientation(orientation[0], orientation[1], orientation[2])
                            }
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, magValues, 0, 3)
                            hasMag = true
                            if (hasAccel && SensorManager.getRotationMatrix(rotMatrix, null, accelValues, magValues)) {
                                SensorManager.getOrientation(rotMatrix, orientation)
                                updateFromOrientation(orientation[0], orientation[1], orientation[2])
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (rotSensor != null) {
                sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_GAME)
            } else {
                if (accelSensor != null) sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
                if (magSensor != null) sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
            }

            onDispose { sm.unregisterListener(listener) }
        }
    }

    val inf = rememberInfiniteTransition(label = "wrapOrbPulse")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbPulseVal",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(orbSizePx + sideMarginPx * 2f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(orbSizePx + topMarginPx + bottomMarginPx)

        val minX = sideMarginPx
        val maxX = (widthPx - orbSizePx - sideMarginPx).coerceAtLeast(minX + 1f)
        val minY = topMarginPx
        val maxY = (heightPx - orbSizePx - bottomMarginPx).coerceAtLeast(minY + 1f)

        var posX by remember { mutableFloatStateOf((widthPx - orbSizePx) * 0.5f) }
        var posY by remember { mutableFloatStateOf(-orbSizePx * 1.4f) }

        LaunchedEffect(widthPx, heightPx) {
            var vx = 0f
            var vy = 0f
            var dropping = true
            var bounceCount = 0
            val dropFloorY = (heightPx * 0.24f).coerceIn(minY + 20f, maxY)
            var lastNanos = 0L

            while (true) {
                withFrameNanos { nanos ->
                    val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                    lastNanos = nanos

                    if (dropping) {
                        vy += 2900f * dt
                        posY += vy * dt
                        if (posY >= dropFloorY) {
                            posY = dropFloorY
                            if (bounceCount < 2 && vy > 180f) {
                                vy = -vy * 0.44f
                                bounceCount++
                            } else {
                                vy = 0f
                                dropping = false
                            }
                        }
                    } else {
                        // Travel smoothly across display according to phone compass + tilt
                        val ax = targetCompassX * 380f + targetTiltX * 920f
                        val ay = targetCompassY * 380f + targetTiltY * 920f
                        vx += ax * dt
                        vy += ay * dt

                        val damp = 0.94f.pow(dt * 60f)
                        vx *= damp
                        vy *= damp

                        val maxSpeed = 760f
                        vx = vx.coerceIn(-maxSpeed, maxSpeed)
                        vy = vy.coerceIn(-maxSpeed, maxSpeed)

                        posX += vx * dt
                        posY += vy * dt

                        if (posX < minX) {
                            posX = minX
                            vx = kotlin.math.abs(vx) * 0.55f
                        } else if (posX > maxX) {
                            posX = maxX
                            vx = -kotlin.math.abs(vx) * 0.55f
                        }

                        if (posY < minY) {
                            posY = minY
                            vy = kotlin.math.abs(vy) * 0.55f
                        } else if (posY > maxY) {
                            posY = maxY
                            vy = -kotlin.math.abs(vy) * 0.55f
                        }
                    }
                }
            }
        }

        val azimuthDeg = compassAzimuthRad * (180f / PI.toFloat())
        val lightOffsetX = (targetCompassX * 0.16f + targetTiltX * 0.14f).coerceIn(-0.22f, 0.22f)
        val lightOffsetY = (targetCompassY * 0.14f + targetTiltY * 0.14f).coerceIn(-0.22f, 0.22f)

        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(orbSizeDp),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle breathing halo ring behind orb
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * (0.50f + 0.16f * pulse)
                drawCircle(
                    color = Color(0xFFFF2B38).copy(alpha = (1f - pulse) * 0.34f),
                    radius = r,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            // 3D Glossy Compass Sphere
            Box(
                modifier = Modifier
                    .size(orbSizeDp - 8.dp)
                    .graphicsLayer {
                        rotationY = (targetTiltX * 16f + targetCompassX * 8f).coerceIn(-16f, 16f)
                        rotationX = (-targetTiltY * 16f - targetCompassY * 8f).coerceIn(-16f, 16f)
                        cameraDistance = 12f * density.density
                    }
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = Color(0xFFFF2B38).copy(alpha = 0.5f),
                        spotColor = Color(0xFFFF7A00).copy(alpha = 0.6f),
                    )
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onTapOrb(Offset(posX + orbSizePx * 0.5f, posY + orbSizePx * 0.5f))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val lightCenter = Offset(
                        x = size.width * (0.34f + lightOffsetX),
                        y = size.height * (0.28f + lightOffsetY),
                    )

                    // 3D Spherical shading core
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF5E3A),
                                Color(0xFFD91438),
                                Color(0xFF470826),
                                Color(0xFF140511),
                            ),
                            center = lightCenter,
                            radius = radius * 1.45f,
                        ),
                        radius = radius,
                    )

                    // Rotating compass bezel & North pointer tick
                    rotate(degrees = -azimuthDeg) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.24f),
                            radius = radius - 3.dp.toPx(),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        // North compass needle dot at top of rotating bezel
                        drawCircle(
                            color = Color(0xFFE7FF46),
                            radius = 3.2.dp.toPx(),
                            center = Offset(size.width / 2f, 5.5.dp.toPx()),
                        )
                        // Cardinal ticks
                        for (i in 0 until 4) {
                            rotate(degrees = i * 90f) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.45f),
                                    start = Offset(size.width / 2f, 2.dp.toPx()),
                                    end = Offset(size.width / 2f, 6.5.dp.toPx()),
                                    strokeWidth = 1.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }

                    // Glossy 3D specular crescent highlight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.58f),
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * (0.32f + lightOffsetX * 0.5f), size.height * (0.25f + lightOffsetY * 0.5f)),
                            radius = radius * 0.58f,
                        ),
                        radius = radius * 0.58f,
                        center = Offset(size.width * (0.32f + lightOffsetX * 0.5f), size.height * (0.25f + lightOffsetY * 0.5f)),
                    )

                    // Metallic outer rim
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color(0xFFFF7A00).copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.15f),
                            ),
                        ),
                        radius = radius - 0.8.dp.toPx(),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_itune_waves),
                        contentDescription = "Open $year Wrap",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "$year",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = SFProDisplay,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }
    }
}

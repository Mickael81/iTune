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

package com.darkxvenom.itune.ui.player.flagship

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal object FlagshipBlurCache {
    private val composeCache = ConcurrentHashMap<Int, RenderEffect>()

    fun get(
        radius: Float,
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP,
        allowLargeRadius: Boolean = false,
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radius <= 0.5f) return null
        val capped = if (Build.VERSION.SDK_INT <= 34 && !allowLargeRadius) radius.coerceAtMost(54f) else radius
        val quant = when {
            capped <= 16f -> 0.5f
            capped <= 32f -> 1.0f
            capped <= 64f -> 2.0f
            else -> 4.0f
        }
        val step = (capped / quant).roundToInt().coerceAtLeast(1)
        val key = (step * 100) + (quant * 10).toInt() + tileMode.ordinal
        return composeCache.getOrPut(key) {
            val r = step * quant
            android.graphics.RenderEffect.createBlurEffect(r, r, tileMode).asComposeRenderEffect()
        }
    }
}

private const val LoopSeconds = 100f
private const val BackdropDownscale = 4
private const val StepsPerSecond = 30f
private const val ClockTickMs = 30L

@Composable
internal fun rememberFlagshipAmbientClock(running: Boolean): () -> Float {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var lastNs = 0L
        while (isActive) {
            withInfiniteAnimationFrameNanos { nanos ->
                if (lastNs != 0L) {
                    val dt = ((nanos - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    time.floatValue = (time.floatValue + dt) % LoopSeconds
                }
                lastNs = nanos
            }
            delay(ClockTickMs)
        }
    }
    return { time.floatValue }
}

private const val AmbientMeshShaderSource = """
uniform float2 resolution;
uniform float time;
uniform float4 grid[16];

const float TAU = 6.2831853;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float t = time * TAU / 100.0;

    float2 c = uv - 0.5;
    c.x *= resolution.x / max(resolution.y, 1.0);
    float a = 0.32 * sin(t) + 0.12 * sin(t * 3.0 + 1.1);
    float s = 1.0 + 0.07 * sin(t * 2.0 + 0.6);
    c = float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a)) / s;

    c += 0.06 * float2(sin(c.y * 4.5 + t * 2.0), cos(c.x * 4.0 - t * 3.0));
    c += 0.035 * float2(sin((c.x + c.y) * 7.0 - t * 4.0), cos((c.x - c.y) * 6.0 + t * 5.0));

    float2 g = (c + 0.5) * 4.0 - 0.5;
    float3 col = float3(0.0);
    float sum = 0.0001;
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float row = floor(fi / 4.0);
        float2 d = g - float2(fi - row * 4.0, row);
        float w = exp(-dot(d, d) * 1.25);
        col += grid[i].rgb * w;
        sum += w;
    }
    col /= sum;

    col *= 1.0 - 0.18 * smoothstep(0.58, 1.0, uv.y);
    float grain = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);
    col += (grain - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""

private val sharedAmbientShader: RuntimeShader? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(AmbientMeshShaderSource) }.getOrNull()
    } else null
}

@Composable
internal fun FlagshipAmbientBackdrop(
    colors: FlagshipAmbientColors,
    time: () -> Float,
    modifier: Modifier = Modifier,
) {
    val currentTime by rememberUpdatedState(time)
    val step by remember { derivedStateOf { floor(currentTime() * StepsPerSecond) } }
    val shader = sharedAmbientShader
    Spacer(
        modifier = modifier
            .downscaledBackdropLayer()
            .then(
                if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Modifier.drawWithCache {
                        val brush = ShaderBrush(shader)
                        val grid = FloatArray(GridSide * GridSide * 4)
                        onDrawBehind {
                            colors.gridInto(grid)
                            applyAmbientShaderUniforms(shader, size.width, size.height, step / StepsPerSecond, grid)
                            drawRect(brush)
                        }
                    }
                } else {
                    Modifier.drawWithCache {
                        val deep = colors.tone(ToneDeep)
                        val radius = size.maxDimension * 0.58f
                        val blobs = listOf(
                            colors.tone(ToneSeamLeft),
                            colors.tone(ToneSeamRight),
                            colors.tone(ToneAccent),
                        ).map { tone ->
                            Brush.radialGradient(
                                colors = listOf(tone, tone.copy(alpha = 0f)),
                                center = Offset.Zero,
                                radius = radius,
                            )
                        }
                        onDrawBehind {
                            drawRect(deep)
                            val t = step / StepsPerSecond * (2f * PI.toFloat() / LoopSeconds)
                            blobs.forEachIndexed { i, brush ->
                                val cx = size.width * (0.25f + 0.5f * (i % 2) + 0.14f * sin(t * (i + 1) + i * 1.7f))
                                val cy = size.height * (0.45f + 0.18f * i / 2f + 0.08f * cos(t * (i + 2) + i))
                                translate(cx, cy) {
                                    drawCircle(brush, radius = radius, center = Offset.Zero)
                                }
                            }
                        }
                    }
                },
            ),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun applyAmbientShaderUniforms(
    shader: RuntimeShader,
    width: Float,
    height: Float,
    timeSec: Float,
    grid: FloatArray,
) {
    shader.setFloatUniform("resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
    shader.setFloatUniform("time", timeSec)
    shader.setFloatUniform("grid", grid)
}

internal fun Modifier.downscaledBackdropLayer(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val small = measurable.measure(
        androidx.compose.ui.unit.Constraints.fixed(
            ((width + BackdropDownscale - 1) / BackdropDownscale).coerceAtLeast(1),
            ((height + BackdropDownscale - 1) / BackdropDownscale).coerceAtLeast(1),
        ),
    )
    layout(width, height) {
        small.placeWithLayer(0, 0) {
            scaleX = BackdropDownscale.toFloat()
            scaleY = BackdropDownscale.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}

private const val BlurredCoverSamplePx = 96
private const val BlurredCoverRadiusPx = 6
private val blurredCoverCache = LruCache<String, Bitmap>(24)

internal suspend fun loadBlurredCoverBitmap(
    context: Context,
    url: String,
    samplePx: Int = BlurredCoverSamplePx,
    blurRadius: Int = BlurredCoverRadiusPx,
): Bitmap? {
    val cacheKey = "$url#$samplePx#$blurRadius"
    blurredCoverCache.get(cacheKey)?.let { return it }
    val raw = withContext(Dispatchers.IO) {
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(Size(samplePx, samplePx))
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            val res = context.imageLoader.execute(req) as? SuccessResult ?: return@withContext null
            res.drawable.toBitmap(
                width = res.drawable.intrinsicWidth.coerceIn(16, samplePx),
                height = res.drawable.intrinsicHeight.coerceIn(16, samplePx),
                config = Bitmap.Config.ARGB_8888,
            )
        }.getOrNull()
    } ?: return null

    return withContext(Dispatchers.Default) {
        fastBoxBlurBitmap(raw, blurRadius)
    }?.also { blurredCoverCache.put(cacheKey, it) }
}

/**
 * Multi-pass separable integer blur that runs cleanly off the main thread on all Android API levels.
 */
internal fun fastBoxBlurBitmap(source: Bitmap, radius: Int): Bitmap? {
    if (radius < 1) return source
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return null
    val pix = IntArray(w * h)
    source.getPixels(pix, 0, w, 0, 0, w, h)
    val tmp = IntArray(w * h)
    repeat(3) {
        horizontalBoxBlur(pix, tmp, w, h, radius)
        verticalBoxBlur(tmp, pix, w, h, radius)
    }
    return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
}

private fun horizontalBoxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = 2 * r + 1
    for (y in 0 until h) {
        val row = y * w
        var aSum = 0
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -r..r) {
            val c = src[row + i.coerceIn(0, w - 1)]
            aSum += (c ushr 24) and 0xFF
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addC = src[row + (x + r + 1).coerceAtMost(w - 1)]
            val subC = src[row + (x - r).coerceAtLeast(0)]
            aSum += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }
}

private fun verticalBoxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = 2 * r + 1
    for (x in 0 until w) {
        var aSum = 0
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -r..r) {
            val c = src[i.coerceIn(0, h - 1) * w + x]
            aSum += (c ushr 24) and 0xFF
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addC = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
            val subC = src[(y - r).coerceAtLeast(0) * w + x]
            aSum += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }
}

/**
 * Blurred full-bleed artwork gradient backdrop when user chooses Gradient backdrop in Flagship Customize.
 */
@Composable
internal fun FlagshipCoverGradientBackdrop(
    url: String?,
    fallbackColors: FlagshipAmbientColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val blurred by produceState<Bitmap?>(null, url) {
        value = if (!url.isNullOrBlank()) loadBlurredCoverBitmap(context, url, samplePx = 112, blurRadius = 11) else null
    }
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val deep = fallbackColors.tone(ToneDeep)
                val accent = fallbackColors.tone(ToneAccent)
                val bgBrush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.85f), deep, Color(0xFF0A0A0D)),
                )
                val paint = android.graphics.Paint().apply {
                    isFilterBitmap = true
                    alpha = 215
                }
                val dstRect = android.graphics.RectF()
                onDrawBehind {
                    drawRect(bgBrush)
                    val bmp = blurred
                    if (bmp != null) {
                        val fit = max(size.width / bmp.width, size.height / bmp.height) * 1.15f
                        val dw = bmp.width * fit
                        val dh = bmp.height * fit
                        val dx = (size.width - dw) * 0.5f
                        val dy = (size.height - dh) * 0.5f
                        dstRect.set(dx, dy, dx + dw, dy + dh)
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawBitmap(bmp, null, dstRect, paint)
                        }
                        drawRect(Color.Black.copy(alpha = 0.28f))
                    }
                }
            },
    )
}

private const val MirrorStrength = 0.92f
private const val MirrorFadeEnd = 0.92f
private const val MirrorMeshRows = 32

/**
 * Mirrored blurred cover extending downward beneath edge-to-edge artwork so artwork spills naturally into controls.
 */
@Composable
internal fun FlagshipCoverReflection(
    url: String?,
    coverHeight: () -> Float,
    magnify: () -> Float,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrBlank()) return
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, url) {
        value = loadBlurredCoverBitmap(context, url, samplePx = BlurredCoverSamplePx, blurRadius = BlurredCoverRadiusPx)
    }
    val mesh = remember { FlagshipReflectionMesh() }
    Spacer(
        modifier = modifier.drawBehind {
            val bitmap = picture ?: return@drawBehind
            val a = alpha().coerceIn(0f, 1f)
            if (a <= 0.004f) return@drawBehind
            mesh.draw(this, bitmap, coverHeight(), magnify(), a)
        },
    )
}

private class FlagshipReflectionMesh {
    private val verts = FloatArray((MirrorMeshRows + 1) * 2 * 2)
    private val colors = IntArray((MirrorMeshRows + 1) * 2)
    private val paint = android.graphics.Paint().apply { isFilterBitmap = true }

    fun draw(scope: DrawScope, bitmap: Bitmap, coverHeight: Float, magnify: Float, alpha: Float): Unit = with(scope) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || coverHeight <= 0f) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()

        val xLeft = w * 0.5f * (1f - magnify)
        val xRight = w - xLeft
        var vi = 0
        var ci = 0
        // Row 0 samples top of bitmap -> mapped to bottom of reflection box (y = h, alpha = 0).
        // Row MirrorMeshRows samples bottom of bitmap -> mapped to seam at top of reflection box (y = 0, full strength).
        for (row in 0..MirrorMeshRows) {
            val texFrac = row.toFloat() / MirrorMeshRows
            val distFromSeam = 1f - texFrac
            val y = h * distFromSeam

            verts[vi++] = xLeft
            verts[vi++] = y
            verts[vi++] = xRight
            verts[vi++] = y

            val t = (distFromSeam / MirrorFadeEnd).coerceIn(0f, 1f)
            val smooth = 1f - t * t * (3f - 2f * t)
            val rowAlpha = (MirrorStrength * alpha * smooth * 255f).roundToInt().coerceIn(0, 255)
            val colorInt = (rowAlpha shl 24) or 0xFFFFFF
            colors[ci++] = colorInt
            colors[ci++] = colorInt
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawBitmapMesh(bitmap, 1, MirrorMeshRows, verts, 0, colors, 0, paint)
        }
    }
}

private const val VeilStart = 0.28f
private const val VeilStrength = 0.72f

@Composable
internal fun FlagshipCoverVeil(
    colors: FlagshipAmbientColors,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val seam = colors.seam()
            val veil = Brush.verticalGradient(
                0f to seam.copy(alpha = 0f),
                VeilStart to seam.copy(alpha = 0f),
                1f to seam.copy(alpha = VeilStrength),
            )
            onDrawBehind {
                val a = alpha().coerceIn(0f, 1f)
                if (a > 0.004f) drawRect(veil, alpha = a)
            }
        },
    )
}

private const val ShadeTopFraction = 0.538f
private const val GlareTopFraction = 0.475f
private const val GlareFullFraction = 0.55f
private const val GlareMaxBlack = 0.34f

@Composable
internal fun FlagshipControlsShade(
    progressProvider: () -> Float,
    maxHeight: Dp,
    fadeProvider: () -> Float = { 1f },
    glareProvider: () -> Float = { 0f },
) {
    val drawn by remember { derivedStateOf { progressProvider() > 0.45f && fadeProvider() > 0.005f } }
    if (!drawn) return
    val currentProgress by rememberUpdatedState(progressProvider)
    val currentFade by rememberUpdatedState(fadeProvider)
    val currentGlare by rememberUpdatedState(glareProvider)
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxHeight * (1f - GlareTopFraction))
            .offset { IntOffset(0, (maxHeight.toPx() * GlareTopFraction).roundToInt()) }
            .drawWithCache {
                val screen = size.height / (1f - GlareTopFraction)
                val shade = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.46f to Color.Black.copy(alpha = 0.28f),
                    1f to Color.Black.copy(alpha = 0.34f),
                    startY = screen * (ShadeTopFraction - GlareTopFraction),
                    endY = size.height,
                )
                val glareDark = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black.copy(alpha = GlareMaxBlack),
                    startY = 0f,
                    endY = screen * (GlareFullFraction - GlareTopFraction),
                )
                onDrawBehind {
                    val shown = ((currentProgress() - 0.45f) / 0.45f).coerceIn(0f, 1f) * currentFade().coerceIn(0f, 1f)
                    if (shown <= 0.004f) return@onDrawBehind
                    drawRect(shade, alpha = shown)
                    val glare = currentGlare().coerceIn(0f, 1f)
                    if (glare > 0.004f) drawRect(glareDark, alpha = shown * glare)
                }
            },
    )
}

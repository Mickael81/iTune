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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.timetravel.TopSongStat
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.WrapThemePreset
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class WrapSlidePalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBot: Color,
    val accent: Color,
    val secondary: Color,
)

internal fun slidePaletteFor(slide: WrapSlideId): WrapSlidePalette = when (slide) {
    WrapSlideId.INTRO_GATE -> WrapSlidePalette(Color(0xFF280512), Color(0xFF14061C), Color(0xFF060409), Color(0xFFFC3C44), Color(0xFFFF6B8B))
    WrapSlideId.SOUND_PULSE_INTRO -> WrapSlidePalette(Color(0xFF0A1F38), Color(0xFF0A1022), Color(0xFF04050B), Color(0xFF00DFD8), Color(0xFF5E5CE6))
    WrapSlideId.TOTAL_MINUTES -> WrapSlidePalette(Color(0xFF361504), Color(0xFF190A06), Color(0xFF070404), Color(0xFFFF9F0A), Color(0xFFFF375F))
    WrapSlideId.PLAYS_AND_PACE -> WrapSlidePalette(Color(0xFF082E1E), Color(0xFF061614), Color(0xFF030808), Color(0xFF1ED760), Color(0xFF32D74B))
    WrapSlideId.PEAK_MONTH_TEASER -> WrapSlidePalette(Color(0xFF2A0C3B), Color(0xFF150724), Color(0xFF06030D), Color(0xFFBF5AF2), Color(0xFFFF375F))
    WrapSlideId.PEAK_MONTH_REVEAL -> WrapSlidePalette(Color(0xFF3B091D), Color(0xFF1B0718), Color(0xFF08040B), Color(0xFFFF2D55), Color(0xFFFF9F0A))
    WrapSlideId.PEAK_DAY_MARATHON -> WrapSlidePalette(Color(0xFF0F2B3C), Color(0xFF091522), Color(0xFF04070D), Color(0xFF00C7BE), Color(0xFF0A84FF))
    WrapSlideId.CIRCADIAN_HOUR -> WrapSlidePalette(Color(0xFF150D3D), Color(0xFF0C0824), Color(0xFF04030D), Color(0xFF64D2FF), Color(0xFFBF5AF2))
    WrapSlideId.WEEKLY_RHYTHM -> WrapSlidePalette(Color(0xFF0A3324), Color(0xFF071A15), Color(0xFF030908), Color(0xFF30D158), Color(0xFF66D4CF))
    WrapSlideId.MONTH_BY_MONTH -> WrapSlidePalette(Color(0xFF261233), Color(0xFF120B1F), Color(0xFF05040A), Color(0xFFFF6B8B), Color(0xFF5E5CE6))
    WrapSlideId.TOP_SONG_TEASER -> WrapSlidePalette(Color(0xFF330816), Color(0xFF180510), Color(0xFF070307), Color(0xFFFC3C44), Color(0xFFFF9500))
    WrapSlideId.TOP_SONG_REVEAL -> WrapSlidePalette(Color(0xFF06291A), Color(0xFF071612), Color(0xFF030706), Color(0xFF1ED760), Color(0xFFFFD60A))
    WrapSlideId.TOP_5_SONGS -> WrapSlidePalette(Color(0xFF0B1F38), Color(0xFF081020), Color(0xFF03050B), Color(0xFF0A84FF), Color(0xFF00DFD8))
    WrapSlideId.DEEP_CUTS_LADDER -> WrapSlidePalette(Color(0xFF241438), Color(0xFF120B20), Color(0xFF05040B), Color(0xFFAC8EFF), Color(0xFF64D2FF))
    WrapSlideId.TOP_ARTIST_TEASER -> WrapSlidePalette(Color(0xFF361A05), Color(0xFF1A0D06), Color(0xFF070403), Color(0xFFFFD60A), Color(0xFFFF6961))
    WrapSlideId.TOP_ARTIST_REVEAL -> WrapSlidePalette(Color(0xFF2D0A3E), Color(0xFF170726), Color(0xFF06030D), Color(0xFFDA77FF), Color(0xFFFC3C44))
    WrapSlideId.TOP_5_ARTISTS -> WrapSlidePalette(Color(0xFF340A1E), Color(0xFF1A0614), Color(0xFF070308), Color(0xFFFF375F), Color(0xFFFF9F0A))
    WrapSlideId.TOP_ALBUM_REVEAL -> WrapSlidePalette(Color(0xFF0E2930), Color(0xFF07141A), Color(0xFF030709), Color(0xFF5AC8FA), Color(0xFF1ED760))
    WrapSlideId.TOP_5_ALBUMS -> WrapSlidePalette(Color(0xFF2E1B08), Color(0xFF180E06), Color(0xFF070503), Color(0xFFFFB340), Color(0xFFFF453A))
    WrapSlideId.BREADTH_DISCOVERY -> WrapSlidePalette(Color(0xFF072D30), Color(0xFF05181C), Color(0xFF02080A), Color(0xFF00DFD8), Color(0xFF30D158))
    WrapSlideId.LISTENING_AURA -> WrapSlidePalette(Color(0xFF200A38), Color(0xFF120722), Color(0xFF05030C), Color(0xFFFF4DA6), Color(0xFF00DFD8))
    WrapSlideId.MEMBERSHIP_PASS -> WrapSlidePalette(Color(0xFF1E1F26), Color(0xFF101116), Color(0xFF050508), Color(0xFFFFFFFF), Color(0xFFFC3C44))
    WrapSlideId.FINAL_POSTER -> WrapSlidePalette(Color(0xFF280612), Color(0xFF130616), Color(0xFF050408), Color(0xFFFC3C44), Color(0xFF1ED760))
}

@Composable
internal fun WrapSlideBody(
    slide: WrapSlideId,
    data: YearWrapData,
    displayName: String,
    isActive: Boolean,
    selectedTheme: WrapThemePreset,
    onSelectTheme: (WrapThemePreset) -> Unit,
    onPlaySong: (TopSongStat) -> Unit,
    onSharePoster: () -> Unit,
) {
    val palette = slidePaletteFor(slide)
    val enterAnim = remember(slide) { Animatable(0f) }

    LaunchedEffect(isActive, slide) {
        if (isActive) {
            enterAnim.snapTo(0f)
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }

    val p = enterAnim.value.coerceIn(0f, 1f)

    when (slide) {
        WrapSlideId.INTRO_GATE -> Slide01IntroGate(data, displayName, palette, p)
        WrapSlideId.SOUND_PULSE_INTRO -> Slide02SoundPulseIntro(data, palette, p)
        WrapSlideId.TOTAL_MINUTES -> Slide03TotalMinutes(data, palette, p)
        WrapSlideId.PLAYS_AND_PACE -> Slide04PlaysAndPace(data, palette, p)
        WrapSlideId.PEAK_MONTH_TEASER -> Slide05PeakMonthTeaser(data, palette, p)
        WrapSlideId.PEAK_MONTH_REVEAL -> Slide06PeakMonthReveal(data, palette, p)
        WrapSlideId.PEAK_DAY_MARATHON -> Slide07PeakDayMarathon(data, palette, p)
        WrapSlideId.CIRCADIAN_HOUR -> Slide08CircadianHour(data, palette, p)
        WrapSlideId.WEEKLY_RHYTHM -> Slide09WeeklyRhythm(data, palette, p)
        WrapSlideId.MONTH_BY_MONTH -> Slide10MonthByMonth(data, palette, p)
        WrapSlideId.TOP_SONG_TEASER -> Slide11TopSongTeaser(data, palette, p)
        WrapSlideId.TOP_SONG_REVEAL -> Slide12TopSongReveal(data, palette, p, onPlaySong)
        WrapSlideId.TOP_5_SONGS -> Slide13Top5Songs(data, palette, p, onPlaySong)
        WrapSlideId.DEEP_CUTS_LADDER -> Slide14DeepCuts(data, palette, p, onPlaySong)
        WrapSlideId.TOP_ARTIST_TEASER -> Slide15TopArtistTeaser(data, palette, p)
        WrapSlideId.TOP_ARTIST_REVEAL -> Slide16TopArtistReveal(data, palette, p)
        WrapSlideId.TOP_5_ARTISTS -> Slide17Top5Artists(data, palette, p)
        WrapSlideId.TOP_ALBUM_REVEAL -> Slide18TopAlbumReveal(data, palette, p)
        WrapSlideId.TOP_5_ALBUMS -> Slide19Top5Albums(data, palette, p)
        WrapSlideId.BREADTH_DISCOVERY -> Slide20BreadthDiscovery(data, palette, p)
        WrapSlideId.LISTENING_AURA -> Slide21ListeningAura(data, palette, p)
        WrapSlideId.MEMBERSHIP_PASS -> Slide22MembershipPass(data, displayName, palette, p)
        WrapSlideId.FINAL_POSTER -> Slide23FinalPoster(data, displayName, selectedTheme, onSelectTheme, onSharePoster, p)
    }
}

@Composable
private fun AnimatedAppWaveEmblem(
    accent: Color,
    secondary: Color,
    sizeDp: Int = 112,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "appWaveEmblem")
    val ring1 by inf.animateFloat(
        0.7f, 1.45f,
        infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "r1",
    )
    val ring2 by inf.animateFloat(
        0.7f, 1.45f,
        infiniteRepeatable(tween(2100, delayMillis = 700, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "r2",
    )
    val spin by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )

    Box(modifier = modifier.size((sizeDp * 1.65f).dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.28f
            val a1 = (1f - ((ring1 - 0.7f) / 0.75f)).coerceIn(0f, 1f) * 0.55f
            val a2 = (1f - ((ring2 - 0.7f) / 0.75f)).coerceIn(0f, 1f) * 0.45f
            drawCircle(accent.copy(alpha = a1), radius = baseR * ring1, center = c, style = Stroke(width = 3.dp.toPx()))
            drawCircle(secondary.copy(alpha = a2), radius = baseR * ring2, center = c, style = Stroke(width = 2.5.dp.toPx()))

            // Symmetric orbiting dots
            for (i in 0 until 6) {
                val ang = ((spin + i * 60f) * PI / 180.0)
                val r = baseR * 1.24f
                val dx = c.x + (cos(ang) * r).toFloat()
                val dy = c.y + (sin(ang) * r).toFloat()
                drawCircle(
                    color = (if (i % 2 == 0) accent else secondary).copy(alpha = 0.75f),
                    radius = if (i % 2 == 0) 4.dp.toPx() else 2.5.dp.toPx(),
                    center = Offset(dx, dy),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.35f), Color.White.copy(alpha = 0.09f)),
                    ),
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_itune_waves),
                contentDescription = "iTune",
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size((sizeDp * 0.54f).dp),
            )
        }
    }
}

@Composable
private fun SlideHeader(eyebrow: String, headline: String, accent: Color, progress: Float) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 26f
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = eyebrow.uppercase(),
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.8.sp,
            fontFamily = SFProDisplay,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = headline,
            color = Color.White,
            fontSize = 26.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            fontFamily = SFProDisplay,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun Slide01IntroGate(data: YearWrapData, displayName: String, p: WrapSlidePalette, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedAppWaveEmblem(
            accent = p.accent,
            secondary = p.secondary,
            sizeDp = 116,
            modifier = Modifier.scale(0.65f + 0.35f * anim).alpha(anim),
        )
        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(p.accent.copy(alpha = 0.22f))
                .border(1.dp, p.accent.copy(alpha = 0.7f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text(
                text = "iTUNE WRAP • ${data.year}",
                color = p.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Ready to rewind\nyour ${data.year}?",
            color = Color.White,
            fontSize = 36.sp,
            lineHeight = 41.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            fontFamily = SFProDisplay,
            modifier = Modifier.graphicsLayer {
                alpha = anim
                translationY = (1f - anim) * 32f
            },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Curated for ${displayName.ifBlank { "You" }} • ${data.totalPlays} plays captured",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Slide02SoundPulseIntro(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val inf = rememberInfiniteTransition(label = "eqBars")
    val wave by inf.animateFloat(
        0f, (2f * PI).toFloat(),
        infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "eqPhase",
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader(
            eyebrow = "THE SOUNDTRACK",
            headline = "Music wasn't just\nbackground noise in ${data.year}.",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(34.dp))
        Row(
            modifier = Modifier.height(140.dp).fillMaxWidth(0.85f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until 13) {
                val distCenter = kotlin.math.abs(i - 6)
                val baseWeight = 1f - (distCenter * 0.10f)
                val pulse = 0.45f + 0.55f * ((sin(wave + i * 0.65f) + 1f) * 0.5f)
                val frac = (baseWeight * pulse * anim).coerceIn(0.15f, 1f)
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(listOf(p.accent, p.secondary)),
                        ),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = "You pressed play across ${data.activeDaysCount.coerceAtLeast(1)} days\nwith ${data.uniqueSongsCount} distinct tracks.",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 16.sp,
            lineHeight = 23.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun Slide03TotalMinutes(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val animatedMinutes = (data.totalMinutes * anim).roundToInt()
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("TOTAL TIME", "You lived inside the sound.", p.accent, anim)
        Spacer(Modifier.height(28.dp))
        Text(
            text = "%,d".format(animatedMinutes),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 74.sp,
                fontWeight = FontWeight.Black,
                fontFamily = SFProDisplay,
                brush = Brush.linearGradient(listOf(Color.White, p.accent, p.secondary)),
            ),
        )
        Text(
            text = "MINUTES LISTENED",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.2.sp,
        )
        Spacer(Modifier.height(24.dp))
        val hours = data.totalListeningSec / 3600f
        val eqConcerts = (hours / 2f).coerceAtLeast(1f).roundToInt()
        GlassCard(accent = p.accent) {
            Text(
                text = "That's ${"%.1f".format(hours)} hours — roughly $eqConcerts full live concerts non-stop.",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 14.5.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Slide04PlaysAndPace(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("YOUR PACE", "Consistency was your superpower.", p.accent, anim)
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricTile(
                title = "TOTAL PLAYS",
                value = "${(data.totalPlays * anim).roundToInt()}",
                sub = "verified streams",
                accent = p.accent,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                title = "BEST STREAK",
                value = "${(data.longestStreakDays * anim).roundToInt()}d",
                sub = "days in a row",
                accent = p.secondary,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricTile(
                title = "ACTIVE DAYS",
                value = "${(data.activeDaysCount * anim).roundToInt()}",
                sub = "days with music",
                accent = p.secondary,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                title = "AVG SESSION",
                value = "${(data.averageTrackSec / 60).coerceAtLeast(1)}m ${(data.averageTrackSec % 60)}s",
                sub = "per track play",
                accent = p.accent,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Slide05PeakMonthTeaser(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val inf = rememberInfiniteTransition(label = "monthTease")
    val pulse by inf.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "mp")
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .scale(pulse * (0.7f + 0.3f * anim))
                .clip(RoundedCornerShape(34.dp))
                .background(Brush.linearGradient(listOf(p.accent.copy(alpha = 0.35f), p.secondary.copy(alpha = 0.25f))))
                .border(1.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(34.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(62.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        SlideHeader(
            eyebrow = "CALENDAR SPOTLIGHT",
            headline = "Every year has one\nunforgettable chapter...",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Let's see which month you turned the volume up the longest in ${data.year}.",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Slide06PeakMonthReveal(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val peak = data.peakMonth
    val maxMonthSec = (data.monthlyStats.maxOfOrNull { it.durationSec } ?: 1L).coerceAtLeast(1L)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader(
            eyebrow = "LONGEST LISTENED MONTH",
            headline = peak?.monthName ?: "This Year",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (peak != null) "${peak.minutes} minutes across ${peak.playCount} plays" else "Your peak listening window",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (!peak?.topArtistName.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Led by ${peak?.topArtistName} • \"${peak?.topSongTitle ?: ""}\"",
                color = p.secondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(26.dp))

        // 12-Month Symmetric Equalizer Chart
        GlassCard(accent = p.accent) {
            Row(
                modifier = Modifier.fillMaxWidth().height(160.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                data.monthlyStats.forEach { m ->
                    val isPeak = peak != null && m.monthIndex == peak.monthIndex
                    val ratio = (m.durationSec.toFloat() / maxMonthSec.toFloat()).coerceIn(0.06f, 1f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .fillMaxHeight((ratio * anim).coerceAtLeast(0.06f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        if (isPeak) Brush.verticalGradient(listOf(p.accent, p.secondary))
                                        else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.16f))),
                                    ),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = m.shortName.take(1),
                            color = if (isPeak) p.accent else Color.White.copy(alpha = 0.55f),
                            fontSize = 10.5.sp,
                            fontWeight = if (isPeak) FontWeight.Black else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide07PeakDayMarathon(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val day = data.peakDay
    val binge = data.bingeRecord
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader(
            eyebrow = "MARATHON DAY",
            headline = day?.displayDate ?: "Your Biggest Session",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(22.dp))
        GlassCard(accent = p.accent) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = p.accent, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${day?.minutes ?: data.busiestDayMinutes} MINUTES IN ONE DAY",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${day?.playCount ?: data.totalPlays} tracks spun • Soundtracked by ${day?.topSongTitle ?: data.topSongs.firstOrNull()?.title ?: "your favorites"}",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        if (binge != null && binge.playsInDay >= 2) {
            Spacer(Modifier.height(14.dp))
            GlassCard(accent = p.secondary) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = binge.artworkUrl,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BIGGEST SINGLE-DAY OBSESSION", color = p.secondary, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text(binge.songTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${binge.playsInDay} plays on ${binge.dayDisplay}", color = Color.White.copy(alpha = 0.7f), fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide08CircadianHour(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val peakHr = data.peakHour
    val maxHrVal = (data.hourlyActivity.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val amPm = if (peakHr < 12) "AM" else "PM"
    val hr12 = when {
        peakHr == 0 -> 12
        peakHr > 12 -> peakHr - 12
        else -> peakHr
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader(
            eyebrow = "24-HOUR RADIAL CLOCK",
            headline = "You come alive at $hr12 $amPm",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(24.dp))
        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val innerR = size.minDimension * 0.25f
                val maxBar = size.minDimension * 0.21f
                drawCircle(Color.White.copy(alpha = 0.14f), radius = innerR, center = center, style = Stroke(2.dp.toPx()))
                for (h in 0 until 24) {
                    val count = data.hourlyActivity[h] ?: 0
                    val ratio = (count.toFloat() / maxHrVal.toFloat()).coerceIn(0.10f, 1f)
                    val angle = ((h * 15f - 90f) * PI / 180.0)
                    val start = Offset(
                        center.x + (cos(angle) * (innerR + 6.dp.toPx())).toFloat(),
                        center.y + (sin(angle) * (innerR + 6.dp.toPx())).toFloat(),
                    )
                    val end = Offset(
                        center.x + (cos(angle) * (innerR + 6.dp.toPx() + maxBar * ratio * anim)).toFloat(),
                        center.y + (sin(angle) * (innerR + 6.dp.toPx() + maxBar * ratio * anim)).toFloat(),
                    )
                    drawLine(
                        color = if (h == peakHr) p.accent else p.secondary.copy(alpha = 0.55f),
                        start = start,
                        end = end,
                        strokeWidth = if (h == peakHr) 7.dp.toPx() else 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$hr12 $amPm", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text("PEAK HOUR", color = p.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = data.personality.description,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun Slide09WeeklyRhythm(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val maxDay = (data.dailyActivity.values.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader(
            eyebrow = "WEEKLY RHYTHM",
            headline = "${data.busiestDayName}s were your loudest.",
            accent = p.accent,
            progress = anim,
        )
        Spacer(Modifier.height(28.dp))
        GlassCard(accent = p.accent) {
            Row(
                modifier = Modifier.fillMaxWidth().height(175.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (dow in 0..6) {
                    val count = data.dailyActivity[dow] ?: 0
                    val ratio = (count.toFloat() / maxDay.toFloat()).coerceIn(0.08f, 1f)
                    val isTop = data.busiestDayName.startsWith(labels[dow], ignoreCase = true)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .fillMaxHeight((ratio * anim).coerceAtLeast(0.08f))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isTop) Brush.verticalGradient(listOf(p.accent, p.secondary))
                                        else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.14f))),
                                    ),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = labels[dow],
                            color = if (isTop) p.accent else Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = if (isTop) FontWeight.Black else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide10MonthByMonth(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val activeMonths = remember(data) {
        data.monthlyStats.filter { it.playCount > 0 }.sortedByDescending { it.durationSec }.take(6)
            .sortedBy { it.monthIndex }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("YEAR IN CHAPTERS", "How your sound evolved.", p.accent, anim)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            if (activeMonths.isEmpty()) {
                GlassCard(accent = p.accent) {
                    Text(
                        text = "Every active month of ${data.year} will appear here as you stream.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else activeMonths.forEachIndexed { idx, m ->
                val itemP = ((anim * 1.4f) - idx * 0.08f).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = itemP; translationX = (1f - itemP) * 40f }
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(m.shortName.uppercase(), color = p.accent, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = m.topSongTitle ?: m.topArtistName ?: "Listening Chapter",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${m.topArtistName ?: ""} · ${m.minutes} min · ${m.playCount} plays",
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide11TopSongTeaser(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val inf = rememberInfiniteTransition(label = "vinylSpin")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "vRot")
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(185.dp)
                .scale(0.75f + 0.25f * anim)
                .rotate(spin)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(Color(0xFF1F1F24), Color(0xFF0A0A0E), Color(0xFF1E1E24))),
                )
                .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(p.accent, p.secondary))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_itune_waves),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        SlideHeader("THE ANTHEM", "You played one track more than any other in ${data.year}...", p.accent, anim)
    }
}

@Composable
private fun Slide12TopSongReveal(data: YearWrapData, p: WrapSlidePalette, anim: Float, onPlaySong: (TopSongStat) -> Unit) {
    val song = data.topSongs.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("#1 SONG OF ${data.year}", song?.title ?: "Your Top Track", p.accent, anim)
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .size(216.dp)
                .scale(0.82f + 0.18f * anim)
                .shadow(24.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.1f))
                .clickable(enabled = song != null) { song?.let(onPlaySong) },
        ) {
            if (!song?.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = song?.artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(72.dp).align(Alignment.Center))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = song?.artist ?: "Top Artist",
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${song?.playCount ?: 0} plays  •  ${(song?.durationSec ?: 0L) / 60} minutes",
            color = p.accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        if (!song?.album.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "From ${song?.album}",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Slide13Top5Songs(data: YearWrapData, p: WrapSlidePalette, anim: Float, onPlaySong: (TopSongStat) -> Unit) {
    val songs = data.topSongs.take(5)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("YOUR TOP 5 SONGS", "On heavy rotation all year.", p.accent, anim)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            songs.forEachIndexed { idx, s ->
                val rowP = ((anim * 1.45f) - idx * 0.09f).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = rowP; translationY = (1f - rowP) * 28f }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (idx == 0) p.accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.09f))
                        .clickable { onPlaySong(s) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) p.accent else Color.White.copy(alpha = 0.6f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.width(26.dp),
                    )
                    AsyncImage(
                        model = s.artworkUrl,
                        contentDescription = null,
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${s.artist} · ${s.playCount} plays", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun Slide14DeepCuts(data: YearWrapData, p: WrapSlidePalette, anim: Float, onPlaySong: (TopSongStat) -> Unit) {
    val deepCuts = if (data.topSongs.size > 5) data.topSongs.drop(5).take(5) else data.topSongs.take(5)
    val heading = if (data.topSongs.size > 5) "Songs #6 to #10 kept the vibe alive." else "Your Most Replayed Highlights."
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("THE DEEP CUTS", heading, p.accent, anim)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            deepCuts.forEachIndexed { idx, s ->
                val rank = if (data.topSongs.size > 5) idx + 6 else idx + 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = anim }
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .clickable { onPlaySong(s) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("#$rank", color = p.accent, fontWeight = FontWeight.Black, fontSize = 14.sp, modifier = Modifier.width(34.dp))
                    AsyncImage(
                        model = s.artworkUrl,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(9.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${s.artist} · ${s.durationSec / 60}m", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide15TopArtistTeaser(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedAppWaveEmblem(accent = p.accent, secondary = p.secondary, sizeDp = 122, modifier = Modifier.scale(0.75f + 0.25f * anim))
        Spacer(Modifier.height(26.dp))
        SlideHeader(
            eyebrow = "ARTIST OF THE YEAR",
            headline = "Across ${data.uniqueArtistsCount.coerceAtLeast(1)} artists,\none voice defined ${data.year}.",
            accent = p.accent,
            progress = anim,
        )
    }
}

@Composable
private fun Slide16TopArtistReveal(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val artist = data.topArtists.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("#1 TOP ARTIST", artist?.artistName ?: "Your Top Artist", p.accent, anim)
        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .size(210.dp)
                .scale(0.8f + 0.2f * anim)
                .border(3.dp, Brush.linearGradient(listOf(p.accent, p.secondary)), CircleShape)
                .padding(7.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!artist?.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = artist?.artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_itune_waves),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(72.dp),
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        GlassCard(accent = p.accent) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                MiniStat("${artist?.minutes ?: 0}m", "LISTENED", p.accent)
                MiniStat("${artist?.playCount ?: 0}", "PLAYS", Color.White)
                MiniStat("${artist?.sharePercent ?: 0}%", "OF YEAR", p.secondary)
                MiniStat("${artist?.uniqueSongCount ?: 1}", "SONGS", Color.White)
            }
        }
    }
}

@Composable
private fun Slide17Top5Artists(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val artists = data.topArtists.take(5)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("TOP 5 ARTISTS", "Your 2026 Mount Rushmore.", p.accent, anim)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            artists.forEachIndexed { idx, a ->
                val rowP = ((anim * 1.45f) - idx * 0.09f).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = rowP; translationX = (1f - rowP) * -32f }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (idx == 0) p.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("#${idx + 1}", color = if (idx == 0) p.accent else Color.White.copy(alpha = 0.65f), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.width(34.dp))
                    AsyncImage(
                        model = a.artworkUrl,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.artistName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${a.minutes} min · ${a.playCount} plays · ${a.uniqueSongCount} songs", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide18TopAlbumReveal(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val album = data.topAlbums.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("ALBUM OF THE YEAR", album?.albumName ?: "Your Top Record", p.accent, anim)
        Spacer(Modifier.height(24.dp))
        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.CenterStart) {
            // Peeking spinning vinyl
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .offset(x = (54f * anim).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141418))
                    .border(2.dp, p.accent.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(p.accent))
            }
            // Main Album Cover
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .shadow(22.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!album?.artworkUrl.isNullOrBlank()) {
                    AsyncImage(model = album?.artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Rounded.Album, null, tint = Color.White, modifier = Modifier.size(64.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(album?.artistName ?: "Various Artists", color = Color.White.copy(alpha = 0.85f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${(album?.durationSec ?: 0L) / 60} minutes  •  ${album?.playCount ?: 0} plays",
            color = p.accent,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun Slide19Top5Albums(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val albums = data.topAlbums.take(5)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("TOP 5 ALBUMS", "Projects you played cover-to-cover.", p.accent, anim)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            albums.forEachIndexed { idx, al ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = anim }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (idx == 0) p.accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.09f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${idx + 1}", color = if (idx == 0) p.accent else Color.White.copy(alpha = 0.65f), fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.width(28.dp))
                    AsyncImage(
                        model = al.artworkUrl,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(al.albumName, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${al.artistName} · ${al.durationSec / 60}m · ${al.playCount} plays", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide20BreadthDiscovery(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("HOW DEEP YOU WENT", "Variety & Track Completion.", p.accent, anim)
        Spacer(Modifier.height(24.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("SONGS", "${(data.uniqueSongsCount * anim).roundToInt()}", "unique tracks", p.accent, Modifier.weight(1f))
            MetricTile("ARTISTS", "${(data.uniqueArtistsCount * anim).roundToInt()}", "voices heard", p.secondary, Modifier.weight(1f))
            MetricTile("ALBUMS", "${(data.uniqueAlbumsCount * anim).roundToInt()}", "records spun", p.accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(accent = p.secondary) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("FULL TRACK COMPLETION", color = Color.White.copy(alpha = 0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("${data.completionRatePercent}%", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(((data.completionRatePercent / 100f) * anim).coerceIn(0.08f, 1f))
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(p.accent, p.secondary))),
                    )
                }
            }
        }
    }
}

@Composable
private fun Slide21ListeningAura(data: YearWrapData, p: WrapSlidePalette, anim: Float) {
    val c1 = Color(data.aura.primaryHex)
    val c2 = Color(data.aura.secondaryHex)
    val c3 = Color(data.aura.accentHex)
    val inf = rememberInfiniteTransition(label = "auraOrb")
    val pulse by inf.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "ao")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("YOUR ${data.year} SOUND AURA", data.aura.title, c1, anim)
        Spacer(Modifier.height(22.dp))
        Box(modifier = Modifier.size(190.dp).scale(pulse), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(165.dp)
                    .blur(26.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(c1, c2, c3, c1))),
            )
            Box(
                modifier = Modifier
                    .size(134.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), c1.copy(alpha = 0.85f), c2.copy(alpha = 0.9f))))
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(46.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = data.aura.subtitle,
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.aura.traits.take(3).forEach { t ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(t, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Slide22MembershipPass(data: YearWrapData, displayName: String, p: WrapSlidePalette, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SlideHeader("OFFICIAL ${data.year} PASS", "Stored locally on your device.", p.secondary, anim)
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .scale(0.88f + 0.12f * anim)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF23252E), Color(0xFF12131A), Color(0xFF0A0A0F))),
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                .padding(20.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color(0xFFFC3C44)),
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("iTune WRAP", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 1.sp)
                    }
                    Text("${data.year}", color = Color(0xFFFC3C44), fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
                Spacer(Modifier.height(20.dp))
                Text(displayName.ifBlank { "iTune Listener" }, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("${data.personality.title} • ${data.personality.tagline}", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("${data.totalMinutes}m", "TOTAL TIME", Color.White)
                    MiniStat(data.peakMonth?.shortName?.uppercase() ?: "ALL", "PEAK MONTH", Color(0xFFFC3C44))
                    MiniStat("${data.longestStreakDays}d", "STREAK", Color(0xFF1ED760))
                }
            }
        }
    }
}

@Composable
private fun Slide23FinalPoster(
    data: YearWrapData,
    displayName: String,
    theme: WrapThemePreset,
    onSelectTheme: (WrapThemePreset) -> Unit,
    onSharePoster: () -> Unit,
    anim: Float,
) {
    val accent = Color(theme.accentHex)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .scale(0.9f + 0.1f * anim)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(theme.bgTopHex), Color(theme.bgMidHex), Color(theme.bgBotHex)),
                    ),
                )
                .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .clickable(onClick = onSharePoster)
                .padding(16.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(accent),
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${data.year} iTune Wrap", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                    Text("${data.totalMinutes} min", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }

                Spacer(Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TOP ARTISTS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.height(6.dp))
                        data.topArtists.take(5).forEachIndexed { i, a ->
                            Text("${i + 1}. ${a.artistName}", color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TOP SONGS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.height(6.dp))
                        data.topSongs.take(5).forEachIndexed { i, s ->
                            Text("${i + 1}. ${s.title}", color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TOP ALBUM", color = Color.White.copy(alpha = 0.6f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(data.topAlbums.firstOrNull()?.albumName ?: "—", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PEAK MONTH", color = Color.White.copy(alpha = 0.6f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(data.peakMonth?.monthName ?: "All Year", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${displayName.ifBlank { "Listener" }} • ${data.aura.title}",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("TAP COLOR THEME TO CUSTOMIZE POSTER", color = Color.White.copy(alpha = 0.65f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            WrapThemePreset.entries.forEach { preset ->
                val active = preset == theme
                Box(
                    modifier = Modifier
                        .size(if (active) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(Color(preset.accentHex))
                        .border(if (active) 2.5.dp else 1.dp, Color.White, CircleShape)
                        .clickable { onSelectTheme(preset) },
                )
            }
        }
    }
}

@Composable
private fun GlassCard(accent: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
private fun MetricTile(title: String, value: String, sub: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(title, color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = accent, fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(sub, color = Color.White.copy(alpha = 0.7f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MiniStat(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    }
}

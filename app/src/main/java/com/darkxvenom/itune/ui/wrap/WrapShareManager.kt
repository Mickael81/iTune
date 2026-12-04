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

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.WrapThemePreset
import com.darkxvenom.itune.data.wrap.YearWrapData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WrapShareManager {

    private const val TAG = "WrapShareManager"

    suspend fun renderWrapPoster(
        context: Context,
        data: YearWrapData,
        displayName: String,
        theme: WrapThemePreset,
        focusSlide: WrapSlideId = WrapSlideId.FINAL_POSTER,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgTop = theme.bgTopHex.toInt()
        val bgMid = theme.bgMidHex.toInt()
        val bgBot = theme.bgBotHex.toInt()
        val accent = theme.accentHex.toInt()
        val accent2 = theme.secondaryAccentHex.toInt()

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(bgTop, bgMid, bgBot),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // 2. Symmetric orbital ambient glows & geometric wave rings
        val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.85f, h * 0.14f, 560f,
                Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(w * 0.85f, h * 0.14f, 560f, glow1)

        val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.15f, h * 0.72f, 640f,
                Color.argb(80, Color.red(accent2), Color.green(accent2), Color.blue(accent2)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(w * 0.15f, h * 0.72f, 640f, glow2)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(26, 255, 255, 255)
        }
        canvas.drawCircle(w * 0.5f, h * 0.24f, 320f, ringPaint)
        canvas.drawCircle(w * 0.5f, h * 0.24f, 440f, ringPaint)

        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val med = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val norm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }

        // 3. Header with real ic_itune_waves app icon + 2026 Wrap badge
        val iconSize = 66
        ContextCompat.getDrawable(context, R.drawable.ic_itune_waves)?.mutate()?.let { d ->
            d.setTint(accent)
            val iconBmp = d.toBitmap(iconSize, iconSize)
            canvas.drawBitmap(iconBmp, 64f, 84f, null)
        }

        bold.textSize = 40f
        bold.color = Color.WHITE
        canvas.drawText("iTune Wrap", 148f, 128f, bold)

        val yearBadgeRect = RectF(w - 220f, 82f, w - 64f, 140f)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = accent
        }
        canvas.drawRoundRect(yearBadgeRect, 29f, 29f, badgePaint)
        canvas.drawRoundRect(yearBadgeRect, 29f, 29f, badgeStroke)

        bold.textSize = 30f
        bold.color = accent
        bold.textAlign = Paint.Align.CENTER
        canvas.drawText("${data.year}", yearBadgeRect.centerX(), yearBadgeRect.centerY() + 10f, bold)
        bold.textAlign = Paint.Align.LEFT

        norm.textSize = 27f
        norm.color = Color.argb(175, 255, 255, 255)
        val userClean = displayName.ifBlank { "iTune Listener" }
        val subtitleLabel = if (focusSlide == WrapSlideId.FINAL_POSTER || focusSlide == WrapSlideId.INTRO_GATE) {
            "$userClean  •  Your Year in Music"
        } else {
            "$userClean  •  ${focusSlide.chapterLabel}"
        }
        canvas.drawText(subtitleLabel, 64f, 196f, norm)

        // 4. Hero Top Song / Album Spotlight Card with artwork
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(46, 255, 255, 255)
        }

        val heroRect = RectF(64f, 232f, w - 64f, 540f)
        canvas.drawRoundRect(heroRect, 36f, 36f, cardFill)
        canvas.drawRoundRect(heroRect, 36f, 36f, cardStroke)

        val topSong = data.topSongs.firstOrNull()
        val topArtist = data.topArtists.firstOrNull()
        val topAlbum = data.topAlbums.firstOrNull()

        val heroArtUrl = when (focusSlide) {
            WrapSlideId.TOP_ARTIST_TEASER, WrapSlideId.TOP_ARTIST_REVEAL, WrapSlideId.TOP_5_ARTISTS ->
                topArtist?.artworkUrl ?: topSong?.artworkUrl
            WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS ->
                topAlbum?.artworkUrl ?: topSong?.artworkUrl
            else -> topSong?.artworkUrl ?: topArtist?.artworkUrl
        }
        val heroBitmap = loadBitmap(context, heroArtUrl)

        val artRect = RectF(heroRect.left + 28f, heroRect.top + 28f, heroRect.left + 280f, heroRect.top + 280f)
        if (heroBitmap != null) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(artRect, 26f, 26f, Path.Direction.CW) })
            canvas.drawBitmap(heroBitmap, null, artRect, null)
            canvas.restore()
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
            canvas.drawRoundRect(artRect, 26f, 26f, ph)
        }

        val tx = heroRect.left + 312f
        bold.textSize = 23f
        bold.color = accent
        canvas.drawText(
            when (focusSlide) {
                WrapSlideId.TOP_ARTIST_REVEAL, WrapSlideId.TOP_5_ARTISTS -> "#1 MOST PLAYED ARTIST"
                WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS -> "ALBUM OF THE YEAR"
                else -> "#1 MOST PLAYED SONG"
            },
            tx,
            heroRect.top + 72f,
            bold,
        )

        val heroHeading = when (focusSlide) {
            WrapSlideId.TOP_ARTIST_REVEAL, WrapSlideId.TOP_5_ARTISTS -> topArtist?.artistName ?: "Your Top Artist"
            WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS -> topAlbum?.albumName ?: "Your Top Album"
            else -> topSong?.title ?: "Your Anthem"
        }
        bold.color = Color.WHITE
        bold.textSize = 42f
        canvas.drawText(ellipsize(heroHeading, 20), tx, heroRect.top + 132f, bold)

        val heroSub = when (focusSlide) {
            WrapSlideId.TOP_ARTIST_REVEAL, WrapSlideId.TOP_5_ARTISTS ->
                "${topArtist?.playCount ?: 0} plays • ${topArtist?.minutes ?: 0} min"
            WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS ->
                "${topAlbum?.artistName.orEmpty()} • ${topAlbum?.playCount ?: 0} plays"
            else -> "${topSong?.artist ?: ""} • ${topSong?.playCount ?: 0} plays"
        }
        med.color = Color.argb(215, 255, 255, 255)
        med.textSize = 28f
        canvas.drawText(ellipsize(heroSub, 28), tx, heroRect.top + 178f, med)

        norm.color = accent2
        norm.textSize = 24f
        val peakMonthText = data.peakMonth?.let {
            "Longest Listened: ${it.monthName} (${it.minutes} min)"
        } ?: "${data.totalMinutes} min • ${data.totalPlays} plays"
        canvas.drawText(ellipsize(peakMonthText, 34), tx, heroRect.top + 234f, norm)

        // 5. Key Stat Bento Row (3 tiles: Minutes | Peak Month | Top Album)
        val gap = 18f
        val tileW = (w - 128f - gap * 2f) / 3f
        val rowY = 568f
        val rowH = 152f

        val kpiData = listOf(
            Triple("MINUTES LISTENED", "${data.totalMinutes}", "${data.totalPlays} plays • ${data.activeDaysCount} days"),
            Triple(
                "PEAK MONTH",
                data.peakMonth?.shortName?.uppercase() ?: "—",
                data.peakMonth?.let { "${it.minutes}m • ${it.playCount} plays" } ?: "All Year",
            ),
            Triple(
                "TOP ALBUM",
                ellipsize(topAlbum?.albumName ?: "Singles", 11),
                topAlbum?.let { "${it.playCount} plays" } ?: "${data.uniqueAlbumsCount} albums",
            ),
        )
        kpiData.forEachIndexed { idx, (label, bigVal, smallSub) ->
            val left = 64f + idx * (tileW + gap)
            val rect = RectF(left, rowY, left + tileW, rowY + rowH)
            canvas.drawRoundRect(rect, 26f, 26f, cardFill)
            canvas.drawRoundRect(rect, 26f, 26f, cardStroke)

            bold.textSize = 19f
            bold.color = Color.argb(165, 255, 255, 255)
            canvas.drawText(label, left + 22f, rowY + 42f, bold)

            bold.textSize = 38f
            bold.color = if (idx == 0) accent else Color.WHITE
            canvas.drawText(bigVal, left + 22f, rowY + 96f, bold)

            norm.textSize = 20f
            norm.color = Color.argb(175, 255, 255, 255)
            canvas.drawText(ellipsize(smallSub, 22), left + 22f, rowY + 132f, norm)
        }

        // 6. Top 5 Artists (Left Column) & Top 5 Songs (Right Column)
        val colTop = 754f
        val colBot = 1380f
        val colW = (w - 128f - 24f) / 2f

        val leftCard = RectF(64f, colTop, 64f + colW, colBot)
        val rightCard = RectF(64f + colW + 24f, colTop, w - 64f, colBot)
        canvas.drawRoundRect(leftCard, 30f, 30f, cardFill)
        canvas.drawRoundRect(leftCard, 30f, 30f, cardStroke)
        canvas.drawRoundRect(rightCard, 30f, 30f, cardFill)
        canvas.drawRoundRect(rightCard, 30f, 30f, cardStroke)

        bold.textSize = 24f
        bold.color = accent
        canvas.drawText("TOP 5 ARTISTS", leftCard.left + 28f, colTop + 52f, bold)
        canvas.drawText("TOP 5 SONGS", rightCard.left + 28f, colTop + 52f, bold)

        data.topArtists.take(5).forEachIndexed { idx, a ->
            val y = colTop + 120f + idx * 100f
            bold.textSize = 28f
            bold.color = if (idx == 0) accent else Color.argb(145, 255, 255, 255)
            canvas.drawText("${idx + 1}", leftCard.left + 28f, y, bold)

            med.textSize = 26f
            med.color = Color.WHITE
            canvas.drawText(ellipsize(a.artistName, 20), leftCard.left + 64f, y, med)

            norm.textSize = 20f
            norm.color = Color.argb(165, 255, 255, 255)
            canvas.drawText("${a.minutes}m · ${a.playCount} plays", leftCard.left + 64f, y + 32f, norm)
        }

        data.topSongs.take(5).forEachIndexed { idx, s ->
            val y = colTop + 120f + idx * 100f
            bold.textSize = 28f
            bold.color = if (idx == 0) accent else Color.argb(145, 255, 255, 255)
            canvas.drawText("${idx + 1}", rightCard.left + 28f, y, bold)

            med.textSize = 26f
            med.color = Color.WHITE
            canvas.drawText(ellipsize(s.title, 20), rightCard.left + 64f, y, med)

            norm.textSize = 20f
            norm.color = Color.argb(165, 255, 255, 255)
            canvas.drawText("${ellipsize(s.artist, 15)} · ${s.playCount}x", rightCard.left + 64f, y + 32f, norm)
        }

        // 7. Aura, Peak Day, Breadth & Streak Strip
        val auraCard = RectF(64f, 1408f, w - 64f, 1756f)
        canvas.drawRoundRect(auraCard, 32f, 32f, cardFill)
        canvas.drawRoundRect(auraCard, 32f, 32f, cardStroke)

        bold.textSize = 22f
        bold.color = accent2
        canvas.drawText("LISTENING IDENTITY & MILESTONES", auraCard.left + 32f, auraCard.top + 52f, bold)

        bold.textSize = 36f
        bold.color = Color.WHITE
        canvas.drawText(ellipsize(data.aura.title, 34), auraCard.left + 32f, auraCard.top + 104f, bold)

        val peakHourLabel = formatHour12(data.peakHour)
        val streakText = "${data.longestStreakDays}-day streak"
        val peakDayText = data.peakDay?.let { "${it.displayDate} (${it.minutes}m)" } ?: data.busiestDayName

        norm.textSize = 24f
        norm.color = Color.argb(210, 255, 255, 255)
        canvas.drawText(
            "Peak Hour: $peakHourLabel  •  Busiest Day: ${data.busiestDayName}",
            auraCard.left + 32f,
            auraCard.top + 162f,
            norm,
        )
        canvas.drawText(
            "Marathon Day: ${ellipsize(peakDayText, 30)}  •  $streakText",
            auraCard.left + 32f,
            auraCard.top + 206f,
            norm,
        )
        canvas.drawText(
            "Explored ${data.uniqueSongsCount} songs  •  ${data.uniqueArtistsCount} artists  •  ${data.uniqueAlbumsCount} albums",
            auraCard.left + 32f,
            auraCard.top + 250f,
            norm,
        )

        bold.textSize = 23f
        bold.color = accent
        canvas.drawText(
            "Archetype: ${data.personality.title}  •  ${data.aura.traits.joinToString(" · ")}",
            auraCard.left + 32f,
            auraCard.top + 306f,
            bold,
        )

        // 8. Footer watermark
        norm.textSize = 22f
        norm.color = Color.argb(145, 255, 255, 255)
        norm.textAlign = Paint.Align.CENTER
        canvas.drawText("iTune • ${data.year} Wrap • Stored on Device", w / 2f, h - 72f, norm)
        norm.textAlign = Paint.Align.LEFT

        bitmap
    }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap, year: Int) = withContext(Dispatchers.IO) {
        try {
            val cacheDir = File(context.cacheDir, "wrap_shares").apply { mkdirs() }
            val file = File(cacheDir, "itune_wrap_${year}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "My $year iTune Wrap!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "Share $year Wrap").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share Wrap poster", e)
        }
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, year: Int): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val filename = "iTune_Wrap_${year}_${System.currentTimeMillis()}.png"
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/iTune")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save Wrap poster", e)
                false
            }
        }

    private suspend fun loadBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val req = ImageRequest.Builder(context).data(url).allowHardware(false).build()
            val res = context.imageLoader.execute(req)
            (res as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }

    private fun ellipsize(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take((maxChars - 1).coerceAtLeast(1)) + "…"

    private fun formatHour12(hour24: Int): String {
        val h = ((hour24 % 24) + 24) % 24
        val amPm = if (h < 12) "AM" else "PM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$h12 $amPm"
    }
}

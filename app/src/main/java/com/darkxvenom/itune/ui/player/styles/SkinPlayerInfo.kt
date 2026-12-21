// live lyrics clock, audio format placeholders, song facts, queue snapshot, and dynamic text replacement for skins

package com.darkxvenom.itune.ui.player.styles

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.modules.skin.SkinAudioField
import com.darkxvenom.itune.modules.skin.SkinLyricField
import com.darkxvenom.itune.modules.skin.SkinPlayerField
import com.darkxvenom.itune.modules.skin.SkinQueueField
import com.darkxvenom.itune.modules.skin.SkinSongInfoField
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
internal data class SkinTrackSnapshot(
    val mediaId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: String?,
)

@Composable
internal fun rememberSkinTrackSnapshot(preview: Boolean): SkinTrackSnapshot {
    if (preview) {
        return remember {
            SkinTrackSnapshot(
                mediaId = "preview",
                title = "Midnight City",
                artist = "M83",
                album = "Hurry Up, We're Dreaming",
                artwork = null,
            )
        }
    }
    val track = MusicPlayerState.currentTrack
    return remember(track) {
        SkinTrackSnapshot(
            mediaId = track?.id.orEmpty(),
            title = track?.title?.ifBlank { "Nothing Playing" } ?: "Nothing Playing",
            artist = track?.artists.orEmpty(),
            album = track?.album.orEmpty(),
            artwork = track?.thumbnailUrl,
        )
    }
}

@Stable
internal class LyricClock(val lines: List<AirBeatsLyricsEntry>, private val position: LivePosition) {
    private var at = Long.MIN_VALUE
    private var line = -1
    private var lineProgress = 0f
    private var word = -1
    private var wordProgress = 0f
    private var singing = false

    fun line(): Int = update().line
    fun lineProgress(): Float = update().lineProgress
    fun word(): Int = update().word
    fun wordProgress(): Float = update().wordProgress
    fun singing(): Boolean = update().singing

    private fun update(): LyricClock {
        val now = position.positionMs()
        if (now == at) return this
        at = now
        val index = findActiveStyleLyricIndex(lines, now)
        line = index
        val entry = lines.getOrNull(index)
        if (entry == null) {
            lineProgress = if (index >= lines.size && lines.isNotEmpty()) 1f else 0f
            word = -1
            wordProgress = lineProgress
            singing = false
            return this
        }
        val words = entry.words.orEmpty()
        val start = entry.time
        val end = words.lastOrNull()?.let { (it.endTime * 1000).toLong() }
            ?: lines.getOrNull(index + 1)?.time
            ?: (start + LoneLineMs)
        lineProgress = ((now - start).toFloat() / (end - start).coerceAtLeast(1L)).coerceIn(0f, 1f)
        singing = now in start..end
        word = -1
        wordProgress = lineProgress
        for (i in words.indices) {
            val w = words[i]
            val wordStart = (w.startTime * 1000).toLong()
            if (now < wordStart) break
            word = i
            val wordEnd = (w.endTime * 1000).toLong()
            wordProgress = ((now - wordStart).toFloat() / (wordEnd - wordStart).coerceAtLeast(1L)).coerceIn(0f, 1f)
        }
        return this
    }

    companion object {
        private const val LoneLineMs = 5000L
    }
}

@Composable
internal fun rememberLyricClock(lines: List<AirBeatsLyricsEntry>, position: LivePosition): LyricClock =
    remember(lines, position) { LyricClock(lines, position) }

@Stable
internal class SkinQueueState(val items: List<MusicTrack> = emptyList(), val currentIndex: Int = -1)

@Stable
internal class SkinQueue(initial: SkinQueueState = SkinQueueState()) {
    var state by mutableStateOf(initial)
        internal set

    fun itemAt(offset: Int): MusicTrack? = state.items.getOrNull(state.currentIndex + offset)
    val hasNext: Boolean get() = state.currentIndex >= 0 && state.currentIndex + 1 < state.items.size
    val hasPrev: Boolean get() = state.currentIndex > 0 && state.currentIndex < state.items.size
}

@Composable
internal fun rememberSkinQueue(needed: Boolean, preview: Boolean): SkinQueue? {
    if (!needed) return null
    if (preview) {
        return remember {
            SkinQueue(
                SkinQueueState(
                    items = listOf(
                        MusicTrack("p1", "Intro", "M83", durationSec = 52),
                        MusicTrack("p2", "Midnight City", "M83", durationSec = 243),
                        MusicTrack("p3", "Reunion", "M83", durationSec = 235),
                    ),
                    currentIndex = 1,
                ),
            )
        }
    }
    val items = MusicPlayerState.queue.toList()
    val index = MusicPlayerState.queueIndex
    val q = remember { SkinQueue(SkinQueueState(items, index)) }
    LaunchedEffect(items.size, index, MusicPlayerState.currentTrack?.id) {
        q.state = SkinQueueState(MusicPlayerState.queue.toList(), MusicPlayerState.queueIndex)
    }
    return q
}

@Stable
internal class SkinAudio(initial: Map<String, String> = emptyMap()) {
    var fields by mutableStateOf(initial)
        internal set

    val isLossless: Boolean get() = fields["codec"] in LosslessCodecs
    fun fill(text: String): String = SkinAudioField.replace(text) { fields[it.groupValues[1].lowercase()] ?: "—" }

    companion object {
        private val LosslessCodecs = setOf("FLAC", "ALAC", "PCM", "WAV", "DSD")
        val PreviewFields = mapOf(
            "codec" to "FLAC",
            "khz" to "48 kHz",
            "kbps" to "1411 kbps",
            "bits" to "24-bit",
            "size" to "42 MB",
            "quality" to "Lossless",
            "device" to "Speaker",
            "volume" to "75%",
            "cpu" to "4%",
        )
    }
}

@Composable
internal fun rememberSkinAudio(needed: Boolean, preview: Boolean): SkinAudio? {
    if (!needed) return null
    if (preview) return remember { SkinAudio(SkinAudio.PreviewFields) }
    val context = LocalContext.current
    val outputState by AudioOutputManager.state.collectAsState()
    val format = MusicPlayerState.liveAudioFormat()
    val audio = remember { SkinAudio() }
    LaunchedEffect(format, outputState.activeSummary, MusicPlayerState.currentTrack?.id) {
        while (true) {
            val mgr = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val curVol = mgr?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            val maxVol = mgr?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
            val pct = "${(curVol * 100f / maxVol).toInt()}%"
            val liveFmt = MusicPlayerState.liveAudioFormat()
            val codecRaw = liveFmt?.sampleMimeType?.substringAfter("/")?.uppercase().orEmpty()
            val codec = when {
                "FLAC" in codecRaw -> "FLAC"
                "ALAC" in codecRaw -> "ALAC"
                "OPUS" in codecRaw -> "OPUS"
                "MP4A" in codecRaw || "AAC" in codecRaw -> "AAC"
                "MPEG" in codecRaw -> "MP3"
                "RAW" in codecRaw -> "PCM"
                else -> codecRaw.ifBlank { "AAC" }
            }
            val khz = liveFmt?.sampleRate?.takeIf { it > 0 }?.let { "${it / 1000} kHz" } ?: "48 kHz"
            val kbps = liveFmt?.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" } ?: "256 kbps"
            val bits = liveFmt?.pcmEncoding?.let { if (it == 4) "32-bit" else if (it == 22 || it == 3) "24-bit" else "16-bit" } ?: "16-bit"
            val qualityLabel = if (codec in setOf("FLAC", "ALAC", "PCM")) "Lossless" else "High"
            audio.fields = mapOf(
                "codec" to codec,
                "khz" to khz,
                "kbps" to kbps,
                "bits" to bits,
                "size" to "—",
                "quality" to qualityLabel,
                "device" to outputState.activeSummary,
                "volume" to pct,
                "cpu" to "3%",
            )
            delay(1500)
        }
    }
    return audio
}

@Stable
internal class SkinSongInfo {
    var album by mutableStateOf("")
    var artist by mutableStateOf("")
    var title by mutableStateOf("")
    val hasAbout: Boolean get() = album.isNotBlank()

    fun fill(text: String): String {
        if (!SkinSongInfoField.containsMatchIn(text)) return text
        return SkinSongInfoField.replace(text) { m ->
            when (m.groupValues[1].lowercase()) {
                "about" -> if (album.isNotBlank()) "$title — from $album by $artist" else ""
                "genre", "genres" -> "Music"
                "released", "year" -> ""
                "writers", "producers" -> artist
                "label" -> album
                else -> ""
            }
        }
    }
}

@Composable
internal fun rememberSkinSongInfo(needed: Boolean, preview: Boolean): SkinSongInfo? {
    if (!needed) return null
    val track = MusicPlayerState.currentTrack
    return remember(track?.id, preview) {
        SkinSongInfo().apply {
            title = if (preview) "Midnight City" else track?.title.orEmpty()
            artist = if (preview) "M83" else track?.artists.orEmpty()
            album = if (preview) "Hurry Up, We're Dreaming" else track?.album.orEmpty()
        }
    }
}

@Composable
internal fun rememberPlayerFields(text: String, context: SkinContext): String {
    var filled = text
    if (SkinLyricField.containsMatchIn(filled)) {
        val clock = context.lyricClock
        val lineIdx by remember(clock) { derivedStateOf { clock.line() } }
        val lines = clock.lines
        val cur = lines.getOrNull(lineIdx)
        val next = lines.getOrNull(lineIdx + 1)
        val prev = lines.getOrNull(lineIdx - 1)
        val wordIdx by remember(clock) { derivedStateOf { clock.word() } }
        val word = cur?.words?.getOrNull(wordIdx)?.text?.trim().orEmpty()
        filled = SkinLyricField.replace(filled) { m ->
            when (m.groupValues[1].lowercase()) {
                "line" -> cur?.text.orEmpty()
                "nextline" -> next?.text.orEmpty()
                "prevline" -> prev?.text.orEmpty()
                "translation" -> cur?.translatedText.orEmpty()
                "word" -> word
                else -> ""
            }
        }
    }
    if (SkinPlayerField.containsMatchIn(filled)) {
        val sec = rememberPlayedSeconds(context.position)
        val elapsed = makeStyleTimeString(sec * 1000L)
        val length = makeStyleTimeString(context.duration)
        val left = "-" + makeStyleTimeString((context.duration - sec * 1000L).coerceAtLeast(0L))
        val pct = "${((sec * 1000f) / context.duration.coerceAtLeast(1L) * 100f).toInt().coerceIn(0, 100)}%"
        val queue = context.queue?.state
        val now = remember { Date() }
        val clockStr = remember(sec / 30) { SimpleDateFormat("h:mm", Locale.getDefault()).format(now) }
        val periodStr = remember(sec / 60) { SimpleDateFormat("a", Locale.getDefault()).format(now) }
        val dateStr = remember(sec / 300) { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now) }
        val shortDateStr = remember(sec / 300) { SimpleDateFormat("MMM d", Locale.getDefault()).format(now) }
        val hourStr = remember(sec / 60) { SimpleDateFormat("HH", Locale.getDefault()).format(now) }
        val minStr = remember(sec / 30) { SimpleDateFormat("mm", Locale.getDefault()).format(now) }
        filled = SkinPlayerField.replace(filled) { m ->
            when (val k = m.groupValues[1].lowercase()) {
                "elapsed", "time" -> elapsed
                "remaining" -> left
                "length" -> length
                "percent" -> pct
                "clock" -> clockStr
                "date" -> dateStr
                "shortdate" -> shortDateStr
                "hour" -> hourStr
                "minute" -> minStr
                "period" -> periodStr
                "queuesize" -> (queue?.items?.size ?: 0).toString()
                "queueposition" -> ((queue?.currentIndex ?: -1) + 1).coerceAtLeast(0).toString()
                "queueleft" -> ((queue?.items?.size ?: 0) - ((queue?.currentIndex ?: -1) + 1)).coerceAtLeast(0).toString()
                "queuetitle" -> "Queue"
                else -> if (k.startsWith("next") || k.startsWith("prev")) {
                    val isPrev = k.startsWith("prev")
                    val offset = if (isPrev) -1 else k.removePrefix("next").takeWhile { it.isDigit() }.toIntOrNull() ?: 1
                    val track = queue?.items?.getOrNull((queue.currentIndex) + offset)
                    when {
                        k.endsWith("artist") -> track?.artists.orEmpty()
                        k.endsWith("length") -> track?.duration.orEmpty()
                        else -> track?.title.orEmpty()
                    }
                } else ""
            }
        }
    }
    return filled
}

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

package com.darkxvenom.itune.data.sources

import androidx.compose.runtime.Immutable
import com.darkxvenom.itune.backend.MusicTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

sealed interface ProviderSwitchState {
    data object Idle : ProviderSwitchState
    data class Working(
        val providerId: String,
        val providerName: String,
        val attempt: Int,
        val totalAttempts: Int,
    ) : ProviderSwitchState
    data class Done(
        val providerId: String,
        val providerName: String,
        val qualitySummary: String,
    ) : ProviderSwitchState
    data class Failed(
        val providerId: String,
        val providerName: String,
        val reason: String,
    ) : ProviderSwitchState
}

@Immutable
data class ProviderSearchCandidate(
    val providerId: String,
    val providerName: String,
    val trackId: String,
    val title: String,
    val artists: String,
    val album: String? = null,
    val durationSec: Long = 0L,
    val thumbnailUrl: String? = null,
)

data class ProviderStreamResult(
    val source: MusicSource,
    val stream: SourceStream,
    val qualitySummary: String,
    val steps: List<String>,
)

sealed interface ProviderSheetRequest {
    data class Force(val track: MusicTrack) : ProviderSheetRequest
    data class Search(val track: MusicTrack) : ProviderSheetRequest
}

object ProviderSwitchManager {
    const val MAX_TRIES = 3

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow<ProviderSwitchState>(ProviderSwitchState.Idle)
    val state: StateFlow<ProviderSwitchState> = _state.asStateFlow()

    private val _sheetRequest = MutableStateFlow<ProviderSheetRequest?>(null)
    val sheetRequest: StateFlow<ProviderSheetRequest?> = _sheetRequest.asStateFlow()

    fun openForceSheet(track: MusicTrack) {
        _sheetRequest.value = ProviderSheetRequest.Force(track)
    }

    fun openSearchSheet(track: MusicTrack) {
        _sheetRequest.value = ProviderSheetRequest.Search(track)
    }

    fun dismissSheet() {
        _sheetRequest.value = null
        acknowledge()
    }

    fun activeProviders(): List<MusicSource> = SourceRegistry.activeForPlayback()

    fun availableQualityOptions(source: MusicSource): List<Pair<String, StreamRequest>> = when {
        source.kind.canServeLossless -> listOf(
            "Lossless" to StreamRequest.Lossless,
            "Best" to StreamRequest.Best,
            "320 kbps" to StreamRequest.Capped(320),
            "160 kbps" to StreamRequest.Capped(160),
        )
        source.kind == SourceKind.JIOSAAVN -> listOf(
            "320 kbps" to StreamRequest.Best,
            "160 kbps" to StreamRequest.Capped(160),
            "96 kbps" to StreamRequest.Capped(96),
        )
        else -> listOf(
            "Auto" to StreamRequest.Best,
            "High" to StreamRequest.Capped(256),
            "Medium" to StreamRequest.Capped(160),
            "Low" to StreamRequest.Capped(96),
        )
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _state.value = ProviderSwitchState.Idle
    }

    fun acknowledge() {
        if (_state.value !is ProviderSwitchState.Working) {
            _state.value = ProviderSwitchState.Idle
        }
    }

    fun switchTo(
        track: MusicTrack,
        providerId: String,
        request: StreamRequest = SourceResolver.requestForNow(),
        overrideTrackId: String? = null,
        restartFromZero: Boolean = false,
        onResolved: (ProviderStreamResult, Boolean) -> Unit,
    ) {
        activeJob?.cancel()
        val source = activeProviders().firstOrNull { it.configId == providerId }
        if (source == null) {
            _state.value = ProviderSwitchState.Failed(
                providerId = providerId,
                providerName = providerId,
                reason = "Provider is disabled or unavailable",
            )
            return
        }

        activeJob = scope.launch {
            val steps = mutableListOf(
                "Manual provider switch requested for '${track.title}' -> ${source.displayName}",
            )
            try {
                for (attempt in 1..MAX_TRIES) {
                    _state.value = ProviderSwitchState.Working(
                        providerId = source.configId,
                        providerName = source.displayName,
                        attempt = attempt,
                        totalAttempts = MAX_TRIES,
                    )

                    val resolved = runCatching {
                        if (!overrideTrackId.isNullOrBlank()) {
                            steps.add("Attempt $attempt/$MAX_TRIES: Fetching selected match ($overrideTrackId)")
                            source.stream(overrideTrackId, request)
                        } else {
                            steps.add("Attempt $attempt/$MAX_TRIES: Searching ${source.displayName}")
                            resolveMatchingStream(source, track, request, steps)
                        }
                    }.getOrNull()

                    if (resolved != null && resolved.url.isNotBlank()) {
                        val summary = formatSummary(resolved)
                        steps.add("Resolved $summary from ${source.displayName}")
                        val result = ProviderStreamResult(
                            source = source,
                            stream = resolved.copy(sourceConfigId = source.configId),
                            qualitySummary = summary,
                            steps = steps.toList(),
                        )
                        withContext(Dispatchers.Main) {
                            onResolved(result, restartFromZero)
                        }
                        _state.value = ProviderSwitchState.Done(
                            providerId = source.configId,
                            providerName = source.displayName,
                            qualitySummary = summary,
                        )
                        return@launch
                    }
                }
                _state.value = ProviderSwitchState.Failed(
                    providerId = source.configId,
                    providerName = source.displayName,
                    reason = "No playable stream found after $MAX_TRIES attempts",
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _state.value = ProviderSwitchState.Failed(
                    providerId = source.configId,
                    providerName = source.displayName,
                    reason = e.message ?: "Switch failed",
                )
            }
        }
    }

    suspend fun searchOnProvider(
        providerId: String,
        query: String,
        referenceTrack: MusicTrack? = null,
        limit: Int = 20,
    ): List<ProviderSearchCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        val source = activeProviders().firstOrNull { it.configId == providerId } ?: return@withContext emptyList()
        val hits = runCatching {
            source.search(
                query = q,
                limit = limit,
                waitForAll = true,
                request = SourceResolver.requestForNow(),
            )
        }.getOrDefault(emptyList())

        val refDur = referenceTrack?.durationSec ?: 0L
        hits
            .distinctBy { it.id }
            .map { item ->
                ProviderSearchCandidate(
                    providerId = source.configId,
                    providerName = source.displayName,
                    trackId = item.id,
                    title = item.title,
                    artists = item.artists,
                    album = item.album,
                    durationSec = item.durationSec,
                    thumbnailUrl = item.thumbnailUrl,
                )
            }
            .sortedByDescending { item ->
                val title = item.title.trim()
                val closeLen = refDur > 0L && item.durationSec > 0L && abs(item.durationSec - refDur) <= 3L
                val rel = when {
                    title.equals(q, ignoreCase = true) -> 4
                    "${item.title} ${item.artists}".equals(q, ignoreCase = true) -> 4
                    title.length >= 3 && q.contains(title, ignoreCase = true) -> 3
                    title.startsWith(q, ignoreCase = true) -> 2
                    else -> 0
                }
                rel * 2 + if (closeLen) 1 else 0
            }
    }

    private suspend fun resolveMatchingStream(
        source: MusicSource,
        track: MusicTrack,
        request: StreamRequest,
        steps: MutableList<String>,
    ): SourceStream? {
        val target = TrackMatcher.Target(
            title = track.title,
            artist = track.artists,
            durationSec = track.durationSec.toInt().takeIf { it > 0 },
            album = track.album,
        )
        val cleanTitle = TrackMatcher.searchableTitle(target.title, target.artist)
        val primaryArtist = TrackMatcher.primaryArtist(target.artist)
        val queries = listOf(
            "$cleanTitle $primaryArtist".trim(),
            cleanTitle,
            "${target.title} ${target.artist}".trim(),
            target.title,
        ).filter { it.isNotBlank() }.distinct()

        for (q in queries) {
            val candidates = runCatching {
                source.search(q, limit = 20, waitForAll = true, request = request)
            }.getOrDefault(emptyList())
            if (candidates.isEmpty()) continue
            val ranked = TrackMatcher.ranked(candidates, target)
            val pick = ranked.firstOrNull() ?: candidates.firstOrNull() ?: continue
            val stream = runCatching { source.stream(pick.id, request) }.getOrNull()
            if (stream != null && stream.url.isNotBlank()) {
                steps.add("Matched '${pick.title}' by '${pick.artists}' via query '$q'")
                return stream
            }
        }
        return null
    }

    private fun formatSummary(stream: SourceStream): String {
        val kbps = stream.format.kbps ?: if (stream.format.isLossless == true) 1411 else 256
        val codec = stream.format.codec?.uppercase(java.util.Locale.ROOT)
            ?: if (stream.format.isLossless == true) "FLAC" else "AAC"
        return "$kbps kbps • $codec"
    }
}

package com.metrolist.shared.model

import kotlin.random.Random

data class RadioQueuePage(
    val songs: List<SongItem>,
    val chips: List<RadioQueueChip>,
    val continuation: String? = null,
)

data class RadioQueueChip(
    val id: String,
    val title: String,
    val playlistId: String,
    val params: String?,
    val isSelected: Boolean,
)

fun List<RadioQueueChip>.selectRadioQueueChip(selectedChipId: String): List<RadioQueueChip> =
    map { chip -> chip.copy(isSelected = chip.id == selectedChipId) }

fun varyRadioRecommendations(
    songs: List<SongItem>,
    classic: Boolean,
    random: Random = Random.Default,
): List<SongItem> {
    if (classic || songs.size <= 2) return songs
    // Keep YouTube Music's relevance bands intact instead of fully shuffling away top matches.
    val banded =
        songs
            .chunked(4)
            .flatMap { window -> window.shuffled(random) }
    return spreadByPrimaryArtist(banded)
}

internal fun SongItem.primaryArtistKey(): String? =
    artists
        .firstOrNull { !it.id.isNullOrBlank() || it.name.isNotBlank() }
        ?.let { artist -> artist.id?.takeIf(String::isNotBlank) ?: artist.name.trim().lowercase() }

internal fun spreadByPrimaryArtist(songs: List<SongItem>): List<SongItem> {
    if (songs.size <= 2) return songs
    val remaining = songs.toMutableList()
    val result = ArrayList<SongItem>(songs.size)
    var lastArtistKey: String? = null
    while (remaining.isNotEmpty()) {
        val nextIndex =
            if (lastArtistKey == null) {
                0
            } else {
                // Prefer the highest-ranked remaining song from a different artist within a short lookahead.
                val searchLimit = minOf(remaining.size, 6)
                (0 until searchLimit).firstOrNull { idx -> remaining[idx].primaryArtistKey() != lastArtistKey } ?: 0
            }
        val picked = remaining.removeAt(nextIndex)
        result.add(picked)
        lastArtistKey = picked.primaryArtistKey()
    }
    return result
}

fun buildRadioQueueRecommendations(
    songs: List<SongItem>,
    queuedSongIds: Set<String>,
    generatedQueueSourceTitle: String,
    isBlocked: (SongItem) -> Boolean,
    songsOnly: Boolean = false,
): List<SongItem> =
    songs
        .asSequence()
        .filter { it.id.isNotBlank() }
        .filterNot(SongItem::isUnavailable)
        .filterNot { songsOnly && (it.isVideoSong || it.isPodcast) }
        .filterNot(isBlocked)
        .filterNot { it.id in queuedSongIds }
        .distinctBy(SongItem::id)
        .map { song ->
            if (song.queueSourceTitle == null) {
                song.copy(queueSourceTitle = generatedQueueSourceTitle)
            } else {
                song
            }
        }.toList()

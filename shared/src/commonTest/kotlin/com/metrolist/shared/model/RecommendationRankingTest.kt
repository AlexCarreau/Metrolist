package com.metrolist.shared.model

import com.metrolist.shared.viewmodels.classicQuickPicks
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecommendationRankingTest {
    private fun song(
        id: String,
        artist: String = "Artist-$id",
        artistId: String? = "id-$artist",
        unavailable: Boolean = false,
    ) = SongItem(
        id = id,
        title = "Title-$id",
        thumbnail = null,
        artists = listOf(ArtistTiny(id = artistId, name = artist)),
        album = null,
        isUnavailable = unavailable,
    )

    @Test
    fun varyRadioRecommendationsClassicPreservesExactOrder() {
        val songs = (1..8).map { song("$it", artist = "A") }
        assertEquals(songs, varyRadioRecommendations(songs, classic = true, random = Random(42)))
    }

    @Test
    fun varyRadioRecommendationsKeepsRelevanceBandsAndSpreadsArtists() {
        val songs =
            listOf(
                song("1", "Same"),
                song("2", "Same"),
                song("3", "Same"),
                song("4", "Other1"),
                song("5", "Other2"),
                song("6", "Other3"),
                song("7", "Other4"),
                song("8", "Other5"),
            )
        val result = varyRadioRecommendations(songs, classic = false, random = Random(7))
        assertEquals(8, result.size)
        assertEquals(songs.map { it.id }.toSet(), result.map { it.id }.toSet())
        // First window items stay near the top instead of getting buried behind tail tracks.
        val firstFourIds = songs.take(4).map { it.id }.toSet()
        assertTrue(result.take(5).count { it.id in firstFourIds } >= 3)
        // Greedy lookahead prevents consecutive tracks from the same primary artist when alternatives exist.
        val consecutiveSame =
            result.zipWithNext().count { (a, b) -> a.primaryArtistKey() != null && a.primaryArtistKey() == b.primaryArtistKey() }
        assertEquals(0, consecutiveSame)
    }

    @Test
    fun homeSectionPolicyMatchesRussianShortsTitle() {
        val section =
            HomeSection(
                title = "Популярно в Шортс",
                items = listOf(song("s1")),
            )
        assertTrue(section.isHeardInShortsSection())
        assertFalse(section.isQuickPicksSection())
    }

    @Test
    fun classicQuickPicksExcludesUnavailableCapsArtistsAndBlendsForgotten() {
        val local =
            listOf(
                song("u1", "ArtA", unavailable = true),
                song("a1", "ArtA"),
                song("a2", "ArtA"),
                song("a3", "ArtA"),
                song("b1", "ArtB"),
                song("c1", "ArtC"),
                song("d1", "ArtD"),
                song("e1", "ArtE"),
                song("f1", "ArtF"),
            )
        val forgotten =
            listOf(
                song("fav1", "ArtFav1"),
                song("fav2", "ArtFav2"),
                song("fav3", "ArtFav3"),
                song("u2", "ArtFav4", unavailable = true),
            )
        val result = classicQuickPicks(local, forgotten)
        assertFalse(result.any { it.isUnavailable })
        assertEquals(11, result.size)
        // Artist diversity cap keeps at most 2 tracks from ArtA before overflow kicks in at slot 11.
        assertTrue(result.take(10).count { it.primaryArtistKey() == "id-ArtA" } <= 2)
        assertTrue(result.take(8).any { it.id.startsWith("fav") })
        assertEquals(result.size, result.distinctBy { it.id }.size)
    }

    @Test
    fun buildRadioQueueRecommendationsExcludesUnavailableAndBlocked() {
        val songs =
            listOf(
                song("ok1", "ArtA"),
                song("dead", "ArtB", unavailable = true),
                song("blocked", "ArtC"),
                song("queued", "ArtD"),
                song("ok2", "ArtE"),
            )
        val result =
            buildRadioQueueRecommendations(
                songs = songs,
                queuedSongIds = setOf("queued"),
                generatedQueueSourceTitle = "Auto-mix",
                isBlocked = { it.id == "blocked" },
            )
        assertEquals(listOf("ok1", "ok2"), result.map { it.id })
        assertTrue(result.all { it.queueSourceTitle == "Auto-mix" })
    }
}

package com.example.data.integration

import com.example.data.model.ForensicsReport
import com.example.data.model.PeriodStat
import com.example.data.model.RankedMetric
import com.example.data.model.SpotifyDataSource
import com.example.data.model.SpotifyItem
import com.example.data.model.SpotifyItemType

/**
 * Deterministic listening analytics calculator in Kotlin — zero AI tokens spent on arithmetic.
 */
object SonicForensicsEngine {

    fun compute(items: List<SpotifyItem>): ForensicsReport {
        if (items.isEmpty()) return ForensicsReport()

        val hasApi = items.any { it.dataSource == SpotifyDataSource.SPOTIFY_API.name }
        val hasExtended = items.any { it.dataSource == SpotifyDataSource.EXTENDED_HISTORY.name }
        val hasManual = items.any { it.dataSource == SpotifyDataSource.MANUAL.name }

        val artists = items.filter { it.itemType == SpotifyItemType.ARTIST.name }
        val tracks = items.filter { it.itemType == SpotifyItemType.TRACK.name }
        val albums = items.filter { it.itemType == SpotifyItemType.ALBUM.name }
        val streamStats = items.filter { it.itemType == SpotifyItemType.STREAM_STAT.name }

        // Avoid double-counting minutes across artist/track/album/period summaries:
        // Prefer period STREAM_STAT records when Extended History is present, else sum TRACK durations.
        val extendedPeriods = streamStats.filter { it.dataSource == SpotifyDataSource.EXTENDED_HISTORY.name }
        val totalMs = when {
            extendedPeriods.isNotEmpty() -> extendedPeriods.sumOf { it.totalMsPlayed }
            tracks.isNotEmpty() -> tracks.sumOf { it.totalMsPlayed }
            artists.isNotEmpty() -> artists.sumOf { it.totalMsPlayed }
            else -> streamStats.sumOf { it.totalMsPlayed }
        }
        val totalPlays = when {
            extendedPeriods.isNotEmpty() -> extendedPeriods.sumOf { it.playCount }
            tracks.isNotEmpty() -> tracks.sumOf { it.playCount }
            artists.isNotEmpty() -> artists.sumOf { it.playCount }
            else -> items.sumOf { it.playCount }
        }

        val topArtists = artists
            .groupBy { it.name.lowercase() }
            .values
            .map { group ->
                val primary = group.first()
                RankedMetric(
                    name = primary.name,
                    subtitle = primary.subtitle.ifBlank { primary.genres.take(2).joinToString(" • ") },
                    minutes = group.sumOf { it.totalMsPlayed } / 60_000.0,
                    playCount = group.sumOf { it.playCount },
                    sourceLabel = SpotifyDataSource.fromRaw(primary.dataSource).label
                )
            }
            .sortedByDescending { if (it.minutes > 0.0) it.minutes else it.playCount.toDouble() }
            .take(10)

        val topTracks = tracks
            .groupBy { "${it.name.lowercase()}::${it.subtitle.lowercase()}" }
            .values
            .map { group ->
                val primary = group.first()
                RankedMetric(
                    name = primary.name,
                    subtitle = primary.subtitle,
                    minutes = group.sumOf { it.totalMsPlayed } / 60_000.0,
                    playCount = group.sumOf { it.playCount },
                    sourceLabel = SpotifyDataSource.fromRaw(primary.dataSource).label
                )
            }
            .sortedByDescending { if (it.minutes > 0.0) it.minutes else it.playCount.toDouble() }
            .take(10)

        val topAlbums = albums
            .groupBy { "${it.name.lowercase()}::${it.subtitle.lowercase()}" }
            .values
            .map { group ->
                val primary = group.first()
                RankedMetric(
                    name = primary.name,
                    subtitle = primary.subtitle,
                    minutes = group.sumOf { it.totalMsPlayed } / 60_000.0,
                    playCount = group.sumOf { it.playCount },
                    sourceLabel = SpotifyDataSource.fromRaw(primary.dataSource).label
                )
            }
            .sortedByDescending { if (it.minutes > 0.0) it.minutes else it.playCount.toDouble() }
            .take(8)

        val genreCounts = mutableMapOf<String, Int>()
        items.forEach { item ->
            item.genres.forEach { g ->
                val clean = g.trim().lowercase()
                if (clean.isNotEmpty()) {
                    genreCounts[clean] = (genreCounts[clean] ?: 0) + 1
                }
            }
        }
        val genreDist = genreCounts.entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }

        val periodTrends = extendedPeriods
            .groupBy { it.periodLabel.ifBlank { it.name } }
            .entries
            .sortedBy { it.key }
            .map { (period, list) ->
                PeriodStat(
                    periodLabel = period,
                    minutes = list.sumOf { it.totalMsPlayed } / 60_000.0,
                    playCount = list.sumOf { it.playCount },
                    uniqueArtists = list.maxOfOrNull { it.popularity.toInt() } ?: 0
                )
            }

        // Repeat behavior score: ratio of top-5 track plays to total tracked track plays
        val trackPlaySum = topTracks.sumOf { it.playCount }.coerceAtLeast(1L)
        val top3TrackPlays = topTracks.take(3).sumOf { it.playCount }
        val repeatScore = (top3TrackPlays.toFloat() / trackPlaySum.toFloat()).coerceIn(0f, 1f)

        // Artist loyalty score: share of plays concentrated in top 3 artists
        val artistPlaySum = artists.sumOf { it.playCount }.coerceAtLeast(1L)
        val top3ArtistPlays = topArtists.take(3).sumOf { it.playCount }
        val loyaltyScore = (top3ArtistPlays.toFloat() / artistPlaySum.toFloat()).coerceIn(0f, 1f)

        // Discovery rate: unique artists relative to total artists + tracks catalog
        val uniqueArtistCount = artists.map { it.name.lowercase() }.distinct().size
            .coerceAtLeast(tracks.map { it.subtitle.lowercase() }.distinct().size)
        val uniqueTrackCount = tracks.map { "${it.name.lowercase()}::${it.subtitle.lowercase()}" }.distinct().size
        val discoveryScore = if (uniqueArtistCount == 0) 0f
        else (1f - loyaltyScore * 0.65f).coerceIn(0.1f, 0.95f)

        return ForensicsReport(
            totalListeningMinutes = totalMs / 60_000.0,
            totalTrackedPlays = totalPlays,
            uniqueArtistsCount = uniqueArtistCount,
            uniqueTracksCount = uniqueTrackCount,
            repeatBehaviorScore = repeatScore,
            artistLoyaltyScore = loyaltyScore,
            discoveryRateScore = discoveryScore,
            topArtists = topArtists,
            topTracks = topTracks,
            topAlbums = topAlbums,
            genreDistribution = genreDist,
            periodTrends = periodTrends,
            hasApiData = hasApi,
            hasExtendedHistory = hasExtended,
            hasManualData = hasManual
        )
    }
}

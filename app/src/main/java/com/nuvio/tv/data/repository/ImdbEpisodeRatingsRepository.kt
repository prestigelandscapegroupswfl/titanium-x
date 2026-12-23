package com.nuvio.tv.data.repository

import android.util.Log
import com.nuvio.tv.data.remote.api.SeriesGraphApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImdbEpisodeRatingsRepository @Inject constructor(
    private val seriesGraphApi: SeriesGraphApi,
    private val tmdbApi: com.nuvio.tv.data.remote.api.TmdbApi
) {
    private data class CacheEntry(
        val episodes: List<ExternalEpisodeRating>,
        val expiresAtMs: Long
    )

    private val tag = "ImdbEpisodeRatingsRepo"
    private val cacheTtlMs = 30L * 60L * 1000L
    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val inFlight = mutableMapOf<String, kotlinx.coroutines.Deferred<List<ExternalEpisodeRating>>>()
    private val inFlightMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal suspend fun getEpisodeRatings(
        imdbId: String?,
        tmdbId: Int?,
        addonEpisodes: List<AddonEpisodeAirDate>
    ): Map<Pair<Int, Int>, Double> {
        val seasons = addonEpisodes.mapNotNull { it.season }.distinct().sorted()
        return alignEpisodeRatings(addonEpisodes, getExternalEpisodes(imdbId, tmdbId, seasons))
    }

    private suspend fun getExternalEpisodes(
        imdbId: String?,
        tmdbId: Int?,
        seasons: List<Int>
    ): List<ExternalEpisodeRating> {
        val normalizedImdbId = imdbId
            ?.trim()
            ?.takeIf { it.startsWith("tt", ignoreCase = true) }
            ?.substringBefore(':')
        val normalizedTmdbId = tmdbId?.takeIf { it > 0 }
        if (normalizedImdbId == null && normalizedTmdbId == null) return emptyList()

        val cacheKey = when {
            !normalizedImdbId.isNullOrBlank() -> "imdb:$normalizedImdbId"
            else -> "tmdb:$normalizedTmdbId"
        }

        val now = System.currentTimeMillis()
        cache[cacheKey]?.let { cached ->
            if (cached.expiresAtMs > now) return cached.episodes
            cache.remove(cacheKey)
        }

        val deferred = inFlightMutex.withLock {
            inFlight[cacheKey] ?: scope.async {
                try {
                    fetchEpisodeRatings(tmdbId = normalizedTmdbId, seasons = seasons).also { result ->
                        cache[cacheKey] = CacheEntry(
                            episodes = result,
                            expiresAtMs = System.currentTimeMillis() + cacheTtlMs
                        )
                    }
                } finally {
                    inFlightMutex.withLock {
                        inFlight.remove(cacheKey)
                    }
                }
            }.also { created ->
                inFlight[cacheKey] = created
            }
        }

        return deferred.await()
    }

    private suspend fun fetchEpisodeRatings(tmdbId: Int?, seasons: List<Int>): List<ExternalEpisodeRating> {
        if (tmdbId == null || tmdbId <= 0) return emptyList()
        // SeriesGraph needs IMDB_RATINGS_API_BASE_URL; without it (or when it has nothing for the
        // show) the episodes' own TMDB scores are used.
        val fromSeriesGraph = if (com.nuvio.tv.BuildConfig.IMDB_RATINGS_API_BASE_URL.isNotBlank()) {
            fetchFromSeriesGraph(tmdbId)
        } else {
            emptyList()
        }
        if (fromSeriesGraph.any { it.rating != null }) return fromSeriesGraph
        return fetchFromTmdb(tmdbId, seasons)
    }

    private suspend fun fetchFromTmdb(tmdbId: Int, seasons: List<Int>): List<ExternalEpisodeRating> {
        val apiKey = com.nuvio.tv.core.tmdb.TmdbApiKey.current
        if (apiKey.isBlank() || seasons.isEmpty()) return emptyList()
        return kotlinx.coroutines.coroutineScope {
            seasons.map { season ->
                async {
                    try {
                        val response = tmdbApi.getTvSeasonDetails(tmdbId, season, apiKey)
                        if (!response.isSuccessful) return@async emptyList()
                        response.body()?.episodes.orEmpty().mapNotNull { episode ->
                            ExternalEpisodeRating(
                                season = season,
                                episode = episode.episodeNumber ?: return@mapNotNull null,
                                airDate = episode.airDate,
                                // TMDB reports 0 for an episode nobody has rated yet.
                                rating = episode.voteAverage?.takeIf { it > 0.0 }
                            )
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Log.w(tag, "Error fetching TMDB season $season ratings for tmdbId=$tmdbId", e)
                        emptyList()
                    }
                }
            }.flatMap { it.await() }
        }
    }

    private suspend fun fetchFromSeriesGraph(tmdbId: Int): List<ExternalEpisodeRating> {
        return try {
            val response = seriesGraphApi.getSeasonRatings(tmdbId)
            if (!response.isSuccessful) {
                Log.w(tag, "Failed fallback season ratings for tmdbId=$tmdbId (${response.code()})")
                return emptyList()
            }
            toEpisodeRatings(response.body().orEmpty())
        } catch (e: Exception) {
            Log.w(tag, "Error fetching fallback season ratings for tmdbId=$tmdbId", e)
            emptyList()
        }
    }

    private fun toEpisodeRatings(payload: List<com.nuvio.tv.data.remote.api.SeriesGraphSeasonRatingsDto>): List<ExternalEpisodeRating> {
        return payload.flatMap { season ->
            season.episodes.orEmpty().mapNotNull { episode ->
                ExternalEpisodeRating(
                    season = episode.seasonNumber ?: return@mapNotNull null,
                    episode = episode.episodeNumber ?: return@mapNotNull null,
                    airDate = episode.airDate,
                    rating = episode.voteAverage
                )
            }
        }
    }
}

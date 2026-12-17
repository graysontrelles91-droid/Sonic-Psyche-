package com.example.data.integration

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.SpotifyDataSource
import com.example.data.model.SpotifyItem
import com.example.data.model.SpotifyItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.oauthDataStore by preferencesDataStore(name = "sonic_psyche_oauth")

data class SpotifySyncResult(
    val displayName: String,
    val items: List<SpotifyItem>,
    val syncedAtLabel: String
)

data class ExtendedHistoryParseResult(
    val items: List<SpotifyItem>,
    val rawStreamsParsed: Int,
    val totalMinutes: Double
)

class SpotifyIntegration(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    private val keyVerifier = stringPreferencesKey("spotify_pkce_verifier")
    private val keyState = stringPreferencesKey("spotify_oauth_state")
    private val keyAccessToken = stringPreferencesKey("spotify_access_token")
    private val keyRefreshToken = stringPreferencesKey("spotify_refresh_token")

    companion object {
        const val REDIRECT_URI = "sonicpsyche://spotify-callback"
        private const val AUTH_URL = "https://accounts.spotify.com/authorize"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        private const val API_BASE = "https://api.spotify.com/v1"
        private const val SCOPES = "user-read-private user-top-read user-read-recently-played user-library-read playlist-read-private"
    }

    fun isClientConfigured(): Boolean {
        val id = BuildConfig.SPOTIFY_CLIENT_ID
        return id.isNotBlank() && !id.startsWith("YOUR_")
    }

    suspend fun launchOAuthFlow(): Result<Unit> {
        if (!isClientConfigured()) {
            return Result.failure(
                IllegalStateException(
                    "Spotify OAuth Client ID is not configured yet. Add SPOTIFY_CLIENT_ID in the AI Studio Secrets panel (redirect URI: $REDIRECT_URI), or import your Spotify Extended Streaming History JSON file below."
                )
            )
        }
        val verifier = generateRandomUrlSafeString(64)
        val state = generateRandomUrlSafeString(24)
        val challenge = sha256Base64Url(verifier)

        context.oauthDataStore.edit { prefs ->
            prefs[keyVerifier] = verifier
            prefs[keyState] = state
        }

        val authUri = Uri.parse(AUTH_URL).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.SPOTIFY_CLIENT_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()

        val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }
    }

    suspend fun completeOAuthAndSync(code: String, returnedState: String?): Result<SpotifySyncResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val prefs = context.oauthDataStore.data.first()
                val expectedState = prefs[keyState]
                val verifier = prefs[keyVerifier]
                    ?: throw IllegalStateException("PKCE verifier missing. Restart Spotify connection.")
                if (!expectedState.isNullOrBlank() && returnedState != expectedState) {
                    throw SecurityException("Spotify OAuth state mismatch.")
                }

                val form = FormBody.Builder()
                    .add("client_id", BuildConfig.SPOTIFY_CLIENT_ID)
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("code_verifier", verifier)
                    .build()

                val tokenReq = Request.Builder()
                    .url(TOKEN_URL)
                    .post(form)
                    .build()

                val tokenBody = httpClient.newCall(tokenReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Spotify token exchange failed (HTTP ${resp.code}): $body")
                    }
                    JSONObject(body)
                }

                val accessToken = tokenBody.getString("access_token")
                val refreshToken = tokenBody.optString("refresh_token", "")
                context.oauthDataStore.edit { editPrefs ->
                    editPrefs[keyAccessToken] = accessToken
                    if (refreshToken.isNotBlank()) editPrefs[keyRefreshToken] = refreshToken
                }

                fetchSpotifyAccountSnapshot(accessToken)
            }
        }

    suspend fun syncWithStoredToken(): Result<SpotifySyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.oauthDataStore.data.first()
            val token = prefs[keyAccessToken]
                ?: throw IllegalStateException("No active Spotify session. Connect your Spotify account first.")
            fetchSpotifyAccountSnapshot(token)
        }
    }

    suspend fun disconnect(): Unit {
        context.oauthDataStore.edit { prefs ->
            prefs.remove(keyAccessToken)
            prefs.remove(keyRefreshToken)
            prefs.remove(keyVerifier)
            prefs.remove(keyState)
        }
    }

    private fun fetchSpotifyAccountSnapshot(accessToken: String): SpotifySyncResult {
        val items = mutableListOf<SpotifyItem>()

        // 1. Profile (/v1/me)
        val meJson = apiGet("$API_BASE/me", accessToken)
        val displayName = meJson.optString("display_name").ifBlank { meJson.optString("id", "Spotify Listener") }

        // 2. Top Artists (medium_term)
        val topArtists = apiGet("$API_BASE/me/top/artists?limit=20&time_range=medium_term", accessToken)
            .optJSONArray("items") ?: JSONArray()
        for (i in 0 until topArtists.length()) {
            val a = topArtists.getJSONObject(i)
            val genresArr = a.optJSONArray("genres") ?: JSONArray()
            val genres = (0 until genresArr.length()).map { genresArr.getString(it) }
            val imgUrl = a.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
            items.add(
                SpotifyItem(
                    itemType = SpotifyItemType.ARTIST.name,
                    name = a.optString("name"),
                    subtitle = genres.take(3).joinToString(" • ").ifBlank { "Top Artist" },
                    dataSource = SpotifyDataSource.SPOTIFY_API.name,
                    playCount = (25 - i).coerceAtLeast(1).toLong(),
                    totalMsPlayed = 0L,
                    spotifyId = a.optString("id"),
                    genres = genres,
                    imageUrl = imgUrl,
                    periodLabel = "Spotify Medium Term",
                    popularity = a.optLong("popularity", 0L)
                )
            )
        }

        // 3. Top Tracks (medium_term)
        val topTracks = apiGet("$API_BASE/me/top/tracks?limit=20&time_range=medium_term", accessToken)
            .optJSONArray("items") ?: JSONArray()
        val seenAlbums = mutableSetOf<String>()
        for (i in 0 until topTracks.length()) {
            val t = topTracks.getJSONObject(i)
            val artistsArr = t.optJSONArray("artists") ?: JSONArray()
            val artistNames = (0 until artistsArr.length()).map { artistsArr.getJSONObject(it).optString("name") }
            val album = t.optJSONObject("album")
            val albumName = album?.optString("name").orEmpty()
            val imgUrl = album?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
            val durationMs = t.optLong("duration_ms", 0L)

            items.add(
                SpotifyItem(
                    itemType = SpotifyItemType.TRACK.name,
                    name = t.optString("name"),
                    subtitle = artistNames.joinToString(", "),
                    dataSource = SpotifyDataSource.SPOTIFY_API.name,
                    playCount = (25 - i).coerceAtLeast(1).toLong(),
                    totalMsPlayed = durationMs,
                    spotifyId = t.optString("id"),
                    albumName = albumName,
                    imageUrl = imgUrl,
                    periodLabel = "Spotify Medium Term",
                    popularity = t.optLong("popularity", 0L)
                )
            )
            if (albumName.isNotBlank() && seenAlbums.add(albumName)) {
                items.add(
                    SpotifyItem(
                        itemType = SpotifyItemType.ALBUM.name,
                        name = albumName,
                        subtitle = artistNames.joinToString(", "),
                        dataSource = SpotifyDataSource.SPOTIFY_API.name,
                        playCount = 1L,
                        totalMsPlayed = durationMs,
                        spotifyId = album?.optString("id").orEmpty(),
                        albumName = albumName,
                        imageUrl = imgUrl,
                        periodLabel = "Spotify Medium Term"
                    )
                )
            }
        }

        // 4. Recently Played (Spotify API caps at last 50 plays)
        runCatching {
            val recent = apiGet("$API_BASE/me/player/recently-played?limit=25", accessToken)
                .optJSONArray("items") ?: JSONArray()
            for (i in 0 until recent.length()) {
                val entry = recent.getJSONObject(i)
                val track = entry.optJSONObject("track") ?: continue
                val artistName = track.optJSONArray("artists")?.optJSONObject(0)?.optString("name").orEmpty()
                val album = track.optJSONObject("album")
                items.add(
                    SpotifyItem(
                        itemType = SpotifyItemType.STREAM_STAT.name,
                        name = track.optString("name"),
                        subtitle = artistName,
                        dataSource = SpotifyDataSource.SPOTIFY_API.name,
                        playCount = 1L,
                        totalMsPlayed = track.optLong("duration_ms", 0L),
                        spotifyId = track.optString("id"),
                        albumName = album?.optString("name").orEmpty(),
                        imageUrl = album?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty(),
                        periodLabel = "Recently Played (API)",
                        lastPlayedAtLabel = entry.optString("played_at").take(16)
                    )
                )
            }
        }

        // 5. Personal Playlists
        runCatching {
            val playlists = apiGet("$API_BASE/me/playlists?limit=15", accessToken)
                .optJSONArray("items") ?: JSONArray()
            for (i in 0 until playlists.length()) {
                val p = playlists.getJSONObject(i)
                val trackTotal = p.optJSONObject("tracks")?.optLong("total", 0L) ?: 0L
                val imgUrl = p.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                items.add(
                    SpotifyItem(
                        itemType = SpotifyItemType.PLAYLIST.name,
                        name = p.optString("name"),
                        subtitle = "$trackTotal tracks",
                        dataSource = SpotifyDataSource.SPOTIFY_API.name,
                        playCount = trackTotal,
                        totalMsPlayed = 0L,
                        spotifyId = p.optString("id"),
                        imageUrl = imgUrl,
                        periodLabel = "Personal Playlist"
                    )
                )
            }
        }

        val timestampLabel = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
        return SpotifySyncResult(displayName = displayName, items = items, syncedAtLabel = timestampLabel)
    }

    private fun apiGet(url: String, token: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Spotify API error (HTTP ${resp.code}): $body")
            }
            JSONObject(body)
        }
    }

    /**
     * Parses Spotify Extended Streaming History JSON (`Streaming_History_Audio_*.json`)
     * AND Spotify Account Data StreamingHistory JSON (`StreamingHistory_music_*.json`)
     * deterministically in Kotlin, aggregating into compact Firestore-ready records.
     */
    fun parseExtendedStreamingHistoryJson(rawJson: String): Result<ExtendedHistoryParseResult> = runCatching {
        val array = JSONArray(rawJson.trim())
        data class TrackAgg(val track: String, val artist: String, val album: String, var plays: Long = 0, var ms: Long = 0, var lastTs: String = "")
        data class ArtistAgg(val artist: String, var plays: Long = 0, var ms: Long = 0, val periods: MutableSet<String> = mutableSetOf())
        data class AlbumAgg(val album: String, val artist: String, var plays: Long = 0, var ms: Long = 0)
        data class PeriodAgg(val period: String, var plays: Long = 0, var ms: Long = 0, val artists: MutableSet<String> = mutableSetOf())

        val tracks = mutableMapOf<String, TrackAgg>()
        val artists = mutableMapOf<String, ArtistAgg>()
        val albums = mutableMapOf<String, AlbumAgg>()
        val periods = mutableMapOf<String, PeriodAgg>()
        var rawParsed = 0
        var totalMsAll = 0L

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val trackName = obj.optString("master_metadata_track_name")
                .ifBlank { obj.optString("trackName") }
                .trim()
            val artistName = obj.optString("master_metadata_album_artist_name")
                .ifBlank { obj.optString("artistName") }
                .trim()
            val albumName = obj.optString("master_metadata_album_album_name").trim()
            val msPlayed = if (obj.has("ms_played")) obj.optLong("ms_played", 0L) else obj.optLong("msPlayed", 0L)
            val ts = obj.optString("ts").ifBlank { obj.optString("endTime") }.trim()

            if (trackName.isBlank() || artistName.isBlank() || msPlayed < 10_000L) continue
            rawParsed++
            totalMsAll += msPlayed

            val period = if (ts.length >= 7) ts.substring(0, 7) else "Imported"
            val trackKey = "${artistName.lowercase()}::${trackName.lowercase()}"
            val tAgg = tracks.getOrPut(trackKey) { TrackAgg(trackName, artistName, albumName) }
            tAgg.plays += 1
            tAgg.ms += msPlayed
            if (ts > tAgg.lastTs) tAgg.lastTs = ts.take(16)

            val aKey = artistName.lowercase()
            val aAgg = artists.getOrPut(aKey) { ArtistAgg(artistName) }
            aAgg.plays += 1
            aAgg.ms += msPlayed
            aAgg.periods.add(period)

            if (albumName.isNotBlank()) {
                val albKey = "${artistName.lowercase()}::${albumName.lowercase()}"
                val albAgg = albums.getOrPut(albKey) { AlbumAgg(albumName, artistName) }
                albAgg.plays += 1
                albAgg.ms += msPlayed
            }

            val pAgg = periods.getOrPut(period) { PeriodAgg(period) }
            pAgg.plays += 1
            pAgg.ms += msPlayed
            pAgg.artists.add(aKey)
        }

        require(rawParsed > 0) {
            "No valid audio streams (>= 10 seconds) found in JSON. Expected Spotify Streaming_History_Audio_*.json or StreamingHistory_music_*.json."
        }

        val resultItems = mutableListOf<SpotifyItem>()
        artists.values.sortedByDescending { it.ms }.take(40).forEach { a ->
            resultItems.add(
                SpotifyItem(
                    itemType = SpotifyItemType.ARTIST.name,
                    name = a.artist,
                    subtitle = "${a.periods.size} active months",
                    dataSource = SpotifyDataSource.EXTENDED_HISTORY.name,
                    playCount = a.plays,
                    totalMsPlayed = a.ms,
                    periodLabel = a.periods.sorted().let { if (it.size >= 2) "${it.first()}..${it.last()}" else it.firstOrNull().orEmpty() }
                )
            )
        }
        tracks.values.sortedByDescending { it.ms }.take(50).forEach { t ->
            resultItems.add(
                SpotifyItem(
                    itemType = SpotifyItemType.TRACK.name,
                    name = t.track,
                    subtitle = t.artist,
                    dataSource = SpotifyDataSource.EXTENDED_HISTORY.name,
                    playCount = t.plays,
                    totalMsPlayed = t.ms,
                    albumName = t.album,
                    lastPlayedAtLabel = t.lastTs,
                    periodLabel = "Extended History"
                )
            )
        }
        albums.values.sortedByDescending { it.ms }.take(25).forEach { alb ->
            resultItems.add(
                SpotifyItem(
                    itemType = SpotifyItemType.ALBUM.name,
                    name = alb.album,
                    subtitle = alb.artist,
                    dataSource = SpotifyDataSource.EXTENDED_HISTORY.name,
                    playCount = alb.plays,
                    totalMsPlayed = alb.ms,
                    albumName = alb.album,
                    periodLabel = "Extended History"
                )
            )
        }
        periods.values.sortedBy { it.period }.takeLast(24).forEach { p ->
            resultItems.add(
                SpotifyItem(
                    itemType = SpotifyItemType.STREAM_STAT.name,
                    name = p.period,
                    subtitle = "${p.artists.size} unique artists",
                    dataSource = SpotifyDataSource.EXTENDED_HISTORY.name,
                    playCount = p.plays,
                    totalMsPlayed = p.ms,
                    periodLabel = p.period,
                    popularity = p.artists.size.coerceIn(0, 100).toLong()
                )
            )
        }

        ExtendedHistoryParseResult(
            items = resultItems,
            rawStreamsParsed = rawParsed,
            totalMinutes = totalMsAll / 60_000.0
        )
    }

    private fun generateRandomUrlSafeString(length: Int): String {
        val bytes = ByteArray(length)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            .take(length)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}

package com.sam.baixaki.engine

import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.model.TrackSpec
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val SPOTIFY_TAG = "SpotifyExtractor"

object SpotifyExtractor {
    private val spotifyRegex = Regex(
        """open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(playlist|album|track)/([A-Za-z0-9]+)"""
    )
    private val nextDataRegex = Regex(
        """<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun isSpotifyUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("open.spotify.com") ||
            lower.contains("spotify.link") ||
            lower.contains("spoti.fi")
    }

    fun extract(url: String): AnalyzedMedia {
        var match = spotifyRegex.find(url)
        if (match == null) {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            httpClient.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                match = spotifyRegex.find(finalUrl)
            }
        }
        val validMatch = match ?: throw IllegalArgumentException("Link do Spotify inválido ou não reconhecido.")
        val type = validMatch.groupValues[1]
        val itemId = validMatch.groupValues[2]

        val embedUrl = "https://open.spotify.com/embed/$type/$itemId"
        val html = httpClient.newCall(
            Request.Builder().url(embedUrl).header("User-Agent", USER_AGENT).build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Não foi possível acessar o Spotify (HTTP ${resp.code}).")
            }
            resp.body?.string().orEmpty()
        }

        val jsonText = nextDataRegex.find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Não foi possível ler os dados públicos desta página do Spotify.")

        val root = JSONObject(jsonText)
        val entity = root
            .getJSONObject("props")
            .getJSONObject("pageProps")
            .getJSONObject("state")
            .getJSONObject("data")
            .getJSONObject("entity")

        val mainCover = extractBestCover(entity)

        if (type == "track") {
            val title = entity.optString("title").ifBlank { entity.optString("name", "Música") }
            val artistsArr = entity.optJSONArray("artists")
            val artistList = mutableListOf<String>()
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    val name = artistsArr.optJSONObject(i)?.optString("name").orEmpty()
                    if (name.isNotBlank()) artistList.add(name)
                }
            }
            val artist = if (artistList.isNotEmpty()) {
                artistList.joinToString(", ")
            } else {
                entity.optString("subtitle").replace('\u00A0', ' ').trim()
            }
            val durationSec = ((entity.optLong("duration", 0L)) / 1000L).toInt()
            val displayTitle = if (artist.isNotBlank()) "$artist - $title" else title

            return AnalyzedMedia(
                originalUrl = url,
                kind = MediaKind.SINGLE_VIDEO,
                sourceName = "Spotify",
                title = displayTitle,
                author = artist,
                durationSec = durationSec,
                thumbnailUrl = mainCover,
                qualities = listOf(
                    QualityOption(
                        id = "mp3",
                        label = "🎵 MP3 Studio (320 kbps)",
                        subtitle = "Áudio de alta qualidade com capa oficial do Spotify",
                        height = null,
                        isAudioOnly = true
                    )
                ),
                tracks = listOf(
                    TrackSpec(
                        title = title,
                        artist = artist,
                        durationSec = durationSec,
                        coverUrl = mainCover,
                        spotifyUri = entity.optString("uri")
                    )
                )
            )
        }

        val collectionTitle = entity.optString("title").ifBlank {
            entity.optString("name", "Playlist do Spotify")
        }
        val collectionAuthor = entity.optString("subtitle").replace('\u00A0', ' ').trim()
        val trackListArr: JSONArray = entity.optJSONArray("trackList")
            ?: entity.optJSONArray("tracks")
            ?: JSONArray()

        if (trackListArr.length() == 0) {
            throw IllegalArgumentException("Esta playlist ou álbum do Spotify está vazia ou é privada.")
        }

        val tracks = mutableListOf<TrackSpec>()
        val limit = minOf(trackListArr.length(), 500)
        for (i in 0 until limit) {
            val raw = trackListArr.optJSONObject(i) ?: continue
            val item = raw.optJSONObject("track") ?: raw
            val tTitle = item.optString("title").ifBlank { item.optString("name", "Música") }
            val tArtist = item.optString("subtitle", collectionAuthor).replace('\u00A0', ' ').trim()
            val durMs = item.optLong("duration", item.optLong("duration_ms", 0L))
            tracks.add(
                TrackSpec(
                    title = tTitle,
                    artist = tArtist,
                    durationSec = (durMs / 1000L).toInt(),
                    coverUrl = if (type == "album") mainCover else null,
                    spotifyUri = item.optString("uri")
                )
            )
        }

        return AnalyzedMedia(
            originalUrl = url,
            kind = MediaKind.PLAYLIST_COLLECTION,
            sourceName = "Spotify",
            title = collectionTitle,
            author = collectionAuthor,
            thumbnailUrl = mainCover,
            tracks = tracks
        )
    }

    fun fetchTrackCoverBytes(spotifyUri: String?, fallbackCoverUrl: String?): ByteArray? {
        var coverUrl = fallbackCoverUrl
        try {
            if (coverUrl.isNullOrBlank() && !spotifyUri.isNullOrBlank() && spotifyUri.startsWith("spotify:track:")) {
                val trackId = spotifyUri.substringAfterLast(":")
                val oembedUrl = "https://open.spotify.com/oembed?url=https://open.spotify.com/track/$trackId"
                httpClient.newCall(
                    Request.Builder().url(oembedUrl).header("User-Agent", USER_AGENT).build()
                ).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val obj = JSONObject(resp.body?.string().orEmpty())
                        coverUrl = obj.optString("thumbnail_url").takeIf { it.isNotBlank() }
                    }
                }
            }
            if (!coverUrl.isNullOrBlank()) {
                httpClient.newCall(
                    Request.Builder().url(coverUrl!!).header("User-Agent", USER_AGENT).build()
                ).execute().use { resp ->
                    if (resp.isSuccessful) return resp.body?.bytes()
                }
            }
        } catch (e: Exception) {
            Log.w(SPOTIFY_TAG, "Falha ao buscar capa do Spotify", e)
        }
        return null
    }

    private fun extractBestCover(entity: JSONObject): String? {
        val images = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
            ?: entity.optJSONObject("coverArt")?.optJSONArray("sources")
            ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until images.length()) {
            val img = images.optJSONObject(i) ?: continue
            val w = img.optInt("maxWidth", img.optInt("width", 0))
            val u = img.optString("url")
            if (u.isNotBlank() && w >= bestWidth) {
                bestWidth = w
                bestUrl = u
            }
        }
        return bestUrl
    }
}

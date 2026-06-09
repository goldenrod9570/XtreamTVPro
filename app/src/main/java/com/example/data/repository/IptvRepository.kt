package com.example.data.repository

import com.example.data.local.IptvDao
import com.example.data.model.*
import com.example.data.remote.XtreamService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class IptvRepository(private val iptvDao: IptvDao) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun getXtreamService(serverUrl: String): XtreamService {
        var formattedUrl = serverUrl.trim()
        if (!formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
            formattedUrl = "http://$formattedUrl"
        }
        if (!formattedUrl.endsWith("/")) {
            formattedUrl = "$formattedUrl/"
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.HEADERS
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(formattedUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(XtreamService::class.java)
    }

    // Playlists
    val allPlaylists: Flow<List<Playlist>> = iptvDao.getAllPlaylists()

    suspend fun getPlaylist(id: Long): Playlist? = withContext(Dispatchers.IO) {
        if (id == -1L) {
            return@withContext Playlist(
                id = -1,
                name = "Demo IPTV (Ücretsiz Yayınlar)",
                serverUrl = "http://demo",
                username = "demo",
                password = "demo",
                isDemo = true
            )
        }
        iptvDao.getPlaylistById(id)
    }

    suspend fun addPlaylist(playlist: Playlist): Long = withContext(Dispatchers.IO) {
        iptvDao.insertPlaylist(playlist)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        iptvDao.deletePlaylistById(playlistId)
    }

    // Favorites
    fun getFavorites(playlistId: Long): Flow<List<FavoriteChannel>> = iptvDao.getFavoritesByPlaylistId(playlistId)

    suspend fun isFavorite(favoriteId: String): Boolean = withContext(Dispatchers.IO) {
        iptvDao.isFavorite(favoriteId)
    }

    suspend fun addFavorite(favorite: FavoriteChannel) = withContext(Dispatchers.IO) {
        iptvDao.insertFavorite(favorite)
    }

    suspend fun removeFavorite(favoriteId: String) = withContext(Dispatchers.IO) {
        iptvDao.deleteFavoriteById(favoriteId)
    }

    // Test connection / Login
    suspend fun testConnection(serverUrl: String, username: String, password: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val service = getXtreamService(serverUrl)
            val response = service.login(username, password)
            response.userInfo != null
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Categories
    suspend fun getCategories(playlist: Playlist, type: String): List<XtreamCategory> = withContext(Dispatchers.IO) {
        if (playlist.isDemo) {
            return@withContext getDemoCategories(type)
        }
        try {
            val service = getXtreamService(playlist.serverUrl)
            when (type.lowercase()) {
                "live" -> service.getLiveCategories(playlist.username, playlist.password)
                "movie" -> service.getVodCategories(playlist.username, playlist.password)
                "series" -> service.getSeriesCategories(playlist.username, playlist.password)
                else -> emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // Streams/Channels
    suspend fun getStreams(playlist: Playlist, type: String, categoryId: String? = null): List<XtreamStream> = withContext(Dispatchers.IO) {
        if (playlist.isDemo) {
            return@withContext getDemoStreams(type, categoryId)
        }
        try {
            val service = getXtreamService(playlist.serverUrl)
            val allStreams = when (type.lowercase()) {
                "live" -> service.getLiveStreams(playlist.username, playlist.password)
                "movie" -> service.getVodStreams(playlist.username, playlist.password)
                "series" -> {
                    // Adapt Series to standard XtreamStream for unified processing
                    val rawSeries = service.getSeries(playlist.username, playlist.password)
                    rawSeries.map {
                        XtreamStream(
                            num = it.num,
                            name = it.name,
                            streamId = it.seriesId,
                            streamIcon = it.cover,
                            categoryId = it.categoryId,
                            containerExtension = "series"
                        )
                    }
                }
                else -> emptyList()
            }

            if (categoryId != null && categoryId != "all") {
                allStreams.filter { it.categoryId == categoryId }
            } else {
                allStreams
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    // Build stream URL for ExoPlayer
    fun buildStreamUrl(playlist: Playlist, streamId: String, type: String, containerExtension: String?): String {
        if (playlist.isDemo) {
            return getDemoStreamUrl(streamId)
        }
        // General Xtream Codes stream URL formats:
        // Live: http://server:port/live/username/password/stream_id.ts
        // Movie: http://server:port/movie/username/password/stream_id.mp4
        // Series: http://server:port/series/username/password/stream_id.mp4
        var baseUrl = playlist.serverUrl.trim()
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            baseUrl = "http://$baseUrl"
        }
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.dropLast(1)
        }

        val streamTypeDir = when (type.lowercase()) {
            "live" -> "live"
            "movie" -> "movie"
            "series" -> "series"
            else -> "live"
        }

        val ext = if (type.lowercase() == "live") {
            containerExtension ?: "ts"
        } else {
            containerExtension ?: "mp4"
        }

        return "$baseUrl/$streamTypeDir/${playlist.username}/${playlist.password}/$streamId.$ext"
    }

    // Demo Data Generators
    private fun getDemoCategories(type: String): List<XtreamCategory> {
        return when (type.lowercase()) {
            "live" -> listOf(
                XtreamCategory("all", "Tüm Kanallar"),
                XtreamCategory("news_science", "Bilim & Uzay 🌌"),
                XtreamCategory("sports", "Spor & Aksiyon 🏎️"),
                XtreamCategory("nature", "Zarif Doğa Belgeselleri 🎬")
            )
            "movie" -> listOf(
                XtreamCategory("all", "Tüm Filmler"),
                XtreamCategory("scifi", "Bilim Kurgu & Test 🚀"),
                XtreamCategory("classics", "Klasik Sanat Eserleri 🎥")
            )
            "series" -> listOf(
                XtreamCategory("all", "Tüm Diziler"),
                XtreamCategory("animation", "Bağımsız Kısa Animasyonlar 👾")
            )
            else -> emptyList()
        }
    }

    private fun getDemoStreams(type: String, categoryId: String?): List<XtreamStream> {
        val all = when (type.lowercase()) {
            "live" -> listOf(
                XtreamStream(
                    num = 1,
                    name = "NASA TV Public (Ana Kanal)",
                    streamId = "demo_nasa_1",
                    streamIcon = "https://www.nasa.gov/wp-content/uploads/2020/11/nasa-logo.png",
                    categoryId = "news_science"
                ),
                XtreamStream(
                    num = 2,
                    name = "NASA TV Media (Eğitim Yayını)",
                    streamId = "demo_nasa_2",
                    streamIcon = "https://www.nasa.gov/wp-content/uploads/2015/10/nasa-logo-print_0.jpg",
                    categoryId = "news_science"
                ),
                XtreamStream(
                    num = 3,
                    name = "Red Bull TV Live Extreme Sports",
                    streamId = "demo_redbull",
                    streamIcon = "https://styles.redditmedia.com/t5_2sk96/styles/communityIcon_vhmvewyuayz21.png",
                    categoryId = "sports"
                ),
                XtreamStream(
                    num = 4,
                    name = "Mavi Derinlikler Oceans",
                    streamId = "demo_oceans",
                    streamIcon = "https://images.unsplash.com/photo-1544551763-46a013bb70d5?w=200",
                    categoryId = "nature"
                )
            )
            "movie" -> listOf(
                XtreamStream(
                    num = 1,
                    name = "Big Buck Bunny (UHD Film)",
                    streamId = "demo_movie_bbb",
                    streamIcon = "https://upload.wikimedia.org/wikipedia/commons/c/c5/Big_Buck_Bunny_Main_Poster.jpg",
                    categoryId = "scifi",
                    containerExtension = "mp4"
                ),
                XtreamStream(
                    num = 2,
                    name = "Sintel (Sinematik Sanat)",
                    streamId = "demo_movie_sintel",
                    streamIcon = "https://durian.blender.org/wp-content/themes/durian/images/logo.png",
                    categoryId = "classics",
                    containerExtension = "mp4"
                )
            )
            "series" -> listOf(
                XtreamStream(
                    num = 1,
                    name = "Tears of Steel (Sezon 1 Bölüm 1)",
                    streamId = "demo_series_tos",
                    streamIcon = "https://mango.blender.org/wp-content/uploads/2012/09/cropped-header_blog2.jpg",
                    categoryId = "animation",
                    containerExtension = "mp4"
                ),
                XtreamStream(
                    num = 2,
                    name = "Elephants Dream (Sezon 1 Bölüm 2)",
                    streamId = "demo_series_ed",
                    streamIcon = "https://upload.wikimedia.org/wikipedia/commons/e/e8/Elephants_Dream_s3_prod_dirty.jpg",
                    categoryId = "animation",
                    containerExtension = "mp4"
                )
            )
            else -> emptyList()
        }

        return if (categoryId != null && categoryId != "all") {
            all.filter { it.categoryId == categoryId }
        } else {
            all
        }
    }

    private fun getDemoStreamUrl(streamId: String): String {
        return when (streamId) {
            "demo_nasa_1" -> "https://ntv1.akamaized.net/hls/live/2012437/NASA-NTV1-HLS/master.m3u8"
            "demo_nasa_2" -> "https://ntv2.akamaized.net/hls/live/2012438/NASA-NTV2-HLS/master.m3u8"
            "demo_redbull" -> "https://rbmn-live.akamaized.net/hls/live/590964/sports/master.m3u8"
            "demo_oceans" -> "https://playertest.longtailvideo.com/adaptive/oceans/oceans.m3u8"
            "demo_movie_bbb" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
            "demo_movie_sintel" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
            "demo_series_tos" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4"
            "demo_series_ed" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
            else -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        }
    }
}

package com.sam.baixaki.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadStatus
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.model.TrackSpec
import com.sam.baixaki.service.DownloadForegroundService
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val ENGINE_TAG = "DownloadManagerEngine"
private const val PREFS_NAME = "baixaki_prefs"
private const val KEY_CONCURRENT = "concurrent_downloads"
private const val KEY_DARK_THEME = "dark_theme"

object DownloadManagerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var appContext: Context

    private val _engineReady = MutableStateFlow(false)
    val engineReady: StateFlow<Boolean> = _engineReady.asStateFlow()

    private val _engineStatus = MutableStateFlow("Inicializando motor interno...")
    val engineStatus: StateFlow<String> = _engineStatus.asStateFlow()

    private val _isUpdatingEngine = MutableStateFlow(false)
    val isUpdatingEngine: StateFlow<Boolean> = _isUpdatingEngine.asStateFlow()

    private val _tasks = MutableStateFlow<List<DownloadTaskItem>>(emptyList())
    val tasks: StateFlow<List<DownloadTaskItem>> = _tasks.asStateFlow()

    private val _concurrentLimit = MutableStateFlow(3)
    val concurrentLimit: StateFlow<Int> = _concurrentLimit.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val urlExtractorRegex = Regex("""https?://[^\s"'<>]+""")

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _concurrentLimit.value = prefs.getInt(KEY_CONCURRENT, 3).coerceIn(1, 5)
        _isDarkTheme.value = prefs.getBoolean(KEY_DARK_THEME, true)
        loadHistory()

        scope.launch {
            cleanOrphanedTempDirs()
            try {
                // Inicializa Python (yt-dlp) e FFmpeg em paralelo em núcleos separados (2x mais rápido!)
                coroutineScope {
                    val pyJob = async(Dispatchers.IO) { YoutubeDL.getInstance().init(appContext) }
                    val ffJob = async(Dispatchers.IO) { FFmpeg.getInstance().init(appContext) }
                    pyJob.await()
                    ffJob.await()
                }
                _engineReady.value = true

                val ver = YoutubeDL.getInstance().version(appContext)
                _engineStatus.value = if (!ver.isNullOrBlank()) "Motor pronto ($ver)" else "Motor yt-dlp pronto"

                val lastUpdate = prefs.getLong("last_ytdlp_update", 0L)
                if (System.currentTimeMillis() - lastUpdate > 20L * 3600L * 1000L) {
                    updateEngineInternal(silentIfUpToDate = true)
                }
            } catch (e: Exception) {
                _engineStatus.value = "Erro ao iniciar motor: ${e.message?.take(60)}"
            }
        }
    }

    fun setConcurrentLimit(limit: Int) {
        val valid = limit.coerceIn(1, 5)
        _concurrentLimit.value = valid
        if (::appContext.isInitialized) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_CONCURRENT, valid)
                .apply()
        }
    }

    fun setDarkTheme(dark: Boolean) {
        _isDarkTheme.value = dark
        if (::appContext.isInitialized) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DARK_THEME, dark)
                .apply()
        }
    }

    fun triggerManualEngineUpdate() {
        if (_isUpdatingEngine.value || !_engineReady.value) return
        scope.launch {
            updateEngineInternal(silentIfUpToDate = false)
        }
    }

    private fun updateEngineInternal(silentIfUpToDate: Boolean) {
        _isUpdatingEngine.value = true
        _engineStatus.value = "Atualizando extratores yt-dlp..."
        try {
            val status = try {
                YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.NIGHTLY)
            } catch (ignored: Exception) {
                YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.STABLE)
            }
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong("last_ytdlp_update", System.currentTimeMillis())
                .apply()

            val ver = YoutubeDL.getInstance().version(appContext).orEmpty()
            _engineStatus.value = when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Atualizado ($ver)"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ->
                    if (silentIfUpToDate && ver.isNotBlank()) "Motor pronto ($ver)" else "Já atualizado ($ver)"
                else -> "Motor pronto"
            }
        } catch (e: Exception) {
            Log.w(ENGINE_TAG, "Falha ao atualizar motor", e)
            val ver = YoutubeDL.getInstance().version(appContext).orEmpty()
            _engineStatus.value = if (ver.isNotBlank()) "Motor pronto ($ver)" else "Motor pronto"
        } finally {
            _isUpdatingEngine.value = false
        }
    }

    fun extractFirstUrl(rawText: String): String? {
        return urlExtractorRegex.find(rawText.trim())?.value
    }

    suspend fun analyzeUrl(rawInput: String, forcePlaylist: Boolean = false): AnalyzedMedia =
        withContext(Dispatchers.IO) {
            val cleanUrl = extractFirstUrl(rawInput)
                ?: throw IllegalArgumentException("Cole um link válido começando com http:// ou https://")

            var waitCount = 0
            while (!_engineReady.value && waitCount < 60) {
                delay(250)
                waitCount++
            }
            if (!_engineReady.value) {
                throw IllegalStateException("O motor interno ainda está inicializando. Tente novamente em instantes.")
            }

            if (SpotifyExtractor.isSpotifyUrl(cleanUrl)) {
                return@withContext SpotifyExtractor.extract(cleanUrl)
            }

            val parsedUri = Uri.parse(cleanUrl)
            val host = (parsedUri.host ?: "").lowercase()
            val isYoutube = host.contains("youtube.com") || host.contains("youtu.be")
            val listId = parsedUri.getQueryParameter("list")
            val videoId = parsedUri.getQueryParameter("v")
            val path = parsedUri.path.orEmpty()

            val playlistUrl = if (isYoutube && !listId.isNullOrBlank() && !listId.startsWith("RD")) {
                "https://www.youtube.com/playlist?list=$listId"
            } else null

            val isDirectPlaylist = isYoutube && path.contains("/playlist") && playlistUrl != null
            if (isDirectPlaylist || (forcePlaylist && playlistUrl != null)) {
                return@withContext analyzeYoutubePlaylist(playlistUrl!!)
            }

            val req = YoutubeDLRequest(cleanUrl).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val info = YoutubeDL.getInstance().getInfo(req)

            val heights = info.formats
                ?.mapNotNull { fmt ->
                    val vcodec = fmt.vcodec ?: "none"
                    if (vcodec != "none" && fmt.height > 0) fmt.height else null
                }
                ?.distinct()
                ?.sortedDescending()
                .orEmpty()

            val standardTiers = listOf(
                2160 to ("🎬 4K Ultra HD" to "2160p • Máxima nitidez"),
                1440 to ("🎬 2K Quad HD" to "1440p • Alta definição"),
                1080 to ("📺 1080p Full HD" to "Excelente qualidade"),
                720 to ("📱 720p HD" to "Ótimo equilíbrio de tamanho"),
                480 to ("⚡ 480p SD" to "Download rápido e leve"),
                360 to ("💾 360p Econômico" to "Menor consumo de espaço")
            )

            val qualityList = mutableListOf<QualityOption>()
            val maxFound = heights.maxOrNull() ?: info.height

            if (maxFound > 0) {
                for ((tierHeight, labels) in standardTiers) {
                    if (heights.any { it in (tierHeight - 80)..(tierHeight + 120) } ||
                        (qualityList.isEmpty() && maxFound >= tierHeight)
                    ) {
                        qualityList.add(
                            QualityOption(
                                id = "v_$tierHeight",
                                label = labels.first,
                                subtitle = labels.second,
                                height = tierHeight,
                                isAudioOnly = false
                            )
                        )
                    }
                }
            }

            if (qualityList.isEmpty()) {
                qualityList.add(
                    QualityOption(
                        id = "v_best",
                        label = "🎬 Melhor Qualidade (HD)",
                        subtitle = "Vídeo original em máxima resolução disponível",
                        height = null,
                        isAudioOnly = false
                    )
                )
            }

            qualityList.add(
                QualityOption(
                    id = "mp3",
                    label = "🎵 Somente Áudio MP3 (320 kbps)",
                    subtitle = "Extrai música limpa com capa e metadados",
                    height = null,
                    isAudioOnly = true
                )
            )

            val relatedPl = if (!isDirectPlaylist && playlistUrl != null && (!videoId.isNullOrBlank() || host.contains("youtu.be"))) {
                playlistUrl
            } else null

            AnalyzedMedia(
                originalUrl = cleanUrl,
                kind = MediaKind.SINGLE_VIDEO,
                sourceName = info.extractorKey ?: host.removePrefix("www."),
                title = info.title?.takeIf { it.isNotBlank() } ?: "Vídeo",
                author = info.uploader.orEmpty(),
                durationSec = info.duration,
                thumbnailUrl = info.thumbnail,
                qualities = qualityList,
                relatedPlaylistUrl = relatedPl
            )
        }

    private fun analyzeYoutubePlaylist(playlistUrl: String): AnalyzedMedia {
        val req = YoutubeDLRequest(playlistUrl).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--playlist-end", "500")
            addOption("--no-warnings")
        }
        val resp = YoutubeDL.getInstance().execute(req, null, null)
        val root = JSONObject(resp.out)
        val entries = root.optJSONArray("entries") ?: JSONArray()
        if (entries.length() == 0) {
            throw IllegalArgumentException("Esta playlist do YouTube está vazia ou é privada.")
        }

        val tracks = mutableListOf<TrackSpec>()
        var firstThumb: String? = extractYoutubeJsonThumb(root)

        for (i in 0 until entries.length()) {
            val item = entries.optJSONObject(i) ?: continue
            val vidId = item.optString("id")
            var vidUrl = item.optString("url")
            if (vidUrl.isBlank() && vidId.isNotBlank()) {
                vidUrl = "https://www.youtube.com/watch?v=$vidId"
            } else if (vidUrl.isNotBlank() && !vidUrl.startsWith("http")) {
                vidUrl = "https://www.youtube.com/watch?v=$vidUrl"
            }
            if (vidUrl.isBlank()) continue

            val itemThumb = extractYoutubeJsonThumb(item)
                ?: vidId.takeIf { it.isNotBlank() }?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            if (firstThumb.isNullOrBlank() && !itemThumb.isNullOrBlank()) {
                firstThumb = itemThumb
            }

            tracks.add(
                TrackSpec(
                    title = item.optString("title", "Faixa ${i + 1}"),
                    artist = item.optString("channel").ifBlank { item.optString("uploader", "") },
                    durationSec = item.optInt("duration", 0),
                    directVideoUrl = vidUrl,
                    coverUrl = itemThumb
                )
            )
        }

        if (tracks.isEmpty()) {
            throw IllegalArgumentException("Não foram encontradas faixas válidas nesta playlist.")
        }

        return AnalyzedMedia(
            originalUrl = playlistUrl,
            kind = MediaKind.PLAYLIST_COLLECTION,
            sourceName = "YouTube Playlist",
            title = root.optString("title", "Playlist do YouTube"),
            author = root.optString("uploader").ifBlank { root.optString("channel", "") },
            thumbnailUrl = firstThumb,
            tracks = tracks
        )
    }

    private fun extractYoutubeJsonThumb(obj: JSONObject): String? {
        val direct = obj.optString("thumbnail")
        if (direct.startsWith("http")) return direct
        val thumbs = obj.optJSONArray("thumbnails") ?: return null
        for (i in thumbs.length() - 1 downTo 0) {
            val u = thumbs.optJSONObject(i)?.optString("url").orEmpty()
            if (u.startsWith("http")) return u
        }
        return null
    }

    fun enqueueSingleDownload(media: AnalyzedMedia, option: QualityOption): String {
        val taskId = UUID.randomUUID().toString()
        val badge = if (option.isAudioOnly) "MP3 320k" else (option.height?.let { "${it}p MP4" } ?: "HD MP4")
        val initialTask = DownloadTaskItem(
            id = taskId,
            title = media.title,
            subtitle = media.author.ifBlank { media.sourceName },
            thumbnailUrl = media.thumbnailUrl,
            formatBadge = badge,
            statusText = "Preparando download...",
            status = DownloadStatus.RUNNING,
            sourceUrl = media.originalUrl,
            retryHeight = option.height,
            retryAudioOnly = option.isAudioOnly,
            retryIsPlaylist = false,
            retryAsZip = false
        )
        prependTask(initialTask)

        val job = scope.launch {
            val jobDir = File(appContext.cacheDir, "dl_$taskId").apply { mkdirs() }
            try {
                val saved = if (media.sourceName == "Spotify" && media.tracks.isNotEmpty()) {
                    downloadSingleTrackAsMp3(
                        track = media.tracks.first(),
                        jobDir = jobDir,
                        processId = taskId,
                        onProgress = { pct, line ->
                            updateTask(taskId) {
                                it.copy(
                                    progress = pct.coerceIn(0f, 99f),
                                    statusText = line
                                )
                            }
                        }
                    ).let { mp3File ->
                        MediaSaver.saveToPublicDownloads(appContext, mp3File, mp3File.name)
                    }
                } else if (option.isAudioOnly) {
                    val req = YoutubeDLRequest(media.originalUrl).apply {
                        addOption("--no-playlist")
                        addOption("--concurrent-fragments", "8")
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                        addOption("--embed-metadata")
                        addOption("--embed-thumbnail")
                        addOption("-o", "${jobDir.absolutePath}/%(title).90B.%(ext)s")
                    }
                    YoutubeDL.getInstance().execute(req, taskId) { progress, eta, _ ->
                        val p = if (progress > 0f) progress else 0f
                        val etaTxt = if (eta > 0) " • ${eta}s restantes" else ""
                        updateTask(taskId) {
                            it.copy(
                                progress = p.coerceIn(0f, 99f),
                                statusText = "Baixando e convertendo MP3: ${p.toInt()}%$etaTxt"
                            )
                        }
                    }
                    val resultFile = findDownloadedFile(jobDir)
                        ?: throw IllegalStateException("Arquivo MP3 não encontrado após conversão.")
                    MediaSaver.saveToPublicDownloads(
                        appContext,
                        resultFile,
                        "${MediaSaver.sanitizeFileName(media.title)}.mp3"
                    )
                } else {
                    val formatSelector = if (option.height != null) {
                        "bestvideo[height<=${option.height}]+bestaudio/best[height<=${option.height}]/best"
                    } else {
                        "bestvideo+bestaudio/best"
                    }
                    val req = YoutubeDLRequest(media.originalUrl).apply {
                        addOption("--no-playlist")
                        addOption("--concurrent-fragments", "8")
                        addOption("-f", formatSelector)
                        addOption("--merge-output-format", "mp4")
                        addOption("-o", "${jobDir.absolutePath}/%(title).90B.%(ext)s")
                    }
                    YoutubeDL.getInstance().execute(req, taskId) { progress, eta, _ ->
                        val p = if (progress > 0f) progress else 0f
                        val etaTxt = if (eta > 0) " • ${eta}s restantes" else ""
                        updateTask(taskId) {
                            it.copy(
                                progress = p.coerceIn(0f, 99f),
                                statusText = "Baixando vídeo: ${p.toInt()}%$etaTxt"
                            )
                        }
                    }
                    val resultFile = findDownloadedFile(jobDir)
                        ?: throw IllegalStateException("Arquivo de vídeo não encontrado após o download.")
                    val ext = resultFile.extension.ifBlank { "mp4" }
                    MediaSaver.saveToPublicDownloads(
                        appContext,
                        resultFile,
                        "${MediaSaver.sanitizeFileName(media.title)}.$ext"
                    )
                }

                updateTask(taskId, persist = true) {
                    it.copy(
                        progress = 100f,
                        status = DownloadStatus.COMPLETED,
                        statusText = "Salvo em ${saved.displayPath}",
                        savedUriString = saved.uriString,
                        savedDisplayPath = saved.displayPath,
                        mimeType = saved.mimeType
                    )
                }
            } catch (ignored: YoutubeDL.CanceledException) {
                markCanceled(taskId)
            } catch (ignored: CancellationException) {
                markCanceled(taskId)
            } catch (e: Exception) {
                updateTask(taskId, persist = true) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        statusText = "Falhou: ${cleanErrorMessage(e)}"
                    )
                }
            } finally {
                activeJobs.remove(taskId)
                jobDir.deleteRecursively()
                maybeStopForegroundService()
            }
        }
        activeJobs[taskId] = job
        DownloadForegroundService.start(appContext)
        return taskId
    }

    private fun maybeStopForegroundService() {
        if (activeJobs.isEmpty()) {
            DownloadForegroundService.stop(appContext)
        }
    }

    fun enqueuePlaylistDownload(media: AnalyzedMedia, asZip: Boolean): String {
        val taskId = UUID.randomUUID().toString()
        val total = media.tracks.size
        val badge = if (asZip) "ZIP ($total MP3)" else "PLAYLIST ($total MP3)"
        val initialTask = DownloadTaskItem(
            id = taskId,
            title = media.title,
            subtitle = "${media.sourceName} • $total faixas",
            thumbnailUrl = media.thumbnailUrl,
            formatBadge = badge,
            statusText = "Iniciando playlist (0/$total)...",
            status = DownloadStatus.RUNNING,
            sourceUrl = media.originalUrl,
            retryIsPlaylist = true,
            retryAsZip = asZip
        )
        prependTask(initialTask)

        val job = scope.launch {
            val jobDir = File(appContext.cacheDir, "pl_$taskId").apply { mkdirs() }
            try {
                val concurrency = _concurrentLimit.value.coerceIn(1, 5)
                val semaphore = Semaphore(concurrency)
                val completedCount = AtomicInteger(0)
                val successCount = AtomicInteger(0)
                val playlistFolder = MediaSaver.sanitizeFileName(media.title, 55)
                var lastSavedIndividual: SavedMediaResult? = null

                val downloadedMp3Files: List<File?> = coroutineScope {
                    media.tracks.mapIndexed { idx, track ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val trackDir = File(jobDir, "t_$idx").apply { mkdirs() }
                                try {
                                    val subPid = "${taskId}_$idx"
                                    val mp3 = downloadSingleTrackAsMp3(
                                        track = track,
                                        jobDir = trackDir,
                                        processId = subPid,
                                        onProgress = null
                                    )
                                    if (!asZip) {
                                        val saved = MediaSaver.saveToPublicDownloads(
                                            context = appContext,
                                            sourceFile = mp3,
                                            desiredFileName = mp3.name,
                                            subFolder = playlistFolder
                                        )
                                        lastSavedIndividual = saved
                                        trackDir.deleteRecursively()
                                        successCount.incrementAndGet()
                                        null
                                    } else {
                                        val staged = File(jobDir, "%03d - %s".format(idx + 1, mp3.name))
                                        mp3.copyTo(staged, overwrite = true)
                                        trackDir.deleteRecursively()
                                        successCount.incrementAndGet()
                                        staged
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (ignored: Exception) {
                                    trackDir.deleteRecursively()
                                    null
                                } finally {
                                    val doneNow = completedCount.incrementAndGet()
                                    val pct = (doneNow.toFloat() / total.toFloat()) * (if (asZip) 90f else 100f)
                                    updateTask(taskId) {
                                        it.copy(
                                            progress = pct.coerceIn(1f, 99f),
                                            statusText = "Baixando faixas: $doneNow/$total (${successCount.get()} prontas)"
                                        )
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }

                val okTotal = successCount.get()
                if (okTotal == 0) {
                    throw IllegalStateException("Nenhuma faixa pôde ser baixada nesta playlist.")
                }

                if (asZip) {
                    updateTask(taskId) {
                        it.copy(progress = 94f, statusText = "Empacotando $okTotal músicas no arquivo .ZIP...")
                    }
                    val zipFile = File(jobDir, "$playlistFolder.zip")
                    ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                        zos.setLevel(Deflater.NO_COMPRESSION)
                        for (mp3 in downloadedMp3Files.filterNotNull()) {
                            if (!mp3.exists()) continue
                            zos.putNextEntry(ZipEntry(mp3.name))
                            mp3.inputStream().use { it.copyTo(zos, 256 * 1024) }
                            zos.closeEntry()
                        }
                    }
                    val savedZip = MediaSaver.saveToPublicDownloads(
                        context = appContext,
                        sourceFile = zipFile,
                        desiredFileName = "$playlistFolder.zip"
                    )
                    updateTask(taskId, persist = true) {
                        it.copy(
                            progress = 100f,
                            status = DownloadStatus.COMPLETED,
                            statusText = "$okTotal/$total músicas salvas em ${savedZip.displayPath}",
                            savedUriString = savedZip.uriString,
                            savedDisplayPath = savedZip.displayPath,
                            mimeType = savedZip.mimeType
                        )
                    }
                } else {
                    val sample = lastSavedIndividual
                    updateTask(taskId, persist = true) {
                        it.copy(
                            progress = 100f,
                            status = DownloadStatus.COMPLETED,
                            statusText = "$okTotal/$total MP3s salvos em Download/BaixakiDoSam/$playlistFolder",
                            savedUriString = sample?.uriString,
                            savedDisplayPath = "Download/BaixakiDoSam/$playlistFolder",
                            mimeType = "audio/mpeg"
                        )
                    }
                }
            } catch (ignored: CancellationException) {
                markCanceled(taskId)
            } catch (e: Exception) {
                updateTask(taskId, persist = true) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        statusText = "Falhou: ${cleanErrorMessage(e)}"
                    )
                }
            } finally {
                activeJobs.remove(taskId)
                jobDir.deleteRecursively()
                maybeStopForegroundService()
            }
        }
        activeJobs[taskId] = job
        DownloadForegroundService.start(appContext)
        return taskId
    }

    fun retryTask(taskId: String): Boolean {
        val oldTask = _tasks.value.firstOrNull { it.id == taskId } ?: return false
        val url = oldTask.sourceUrl?.takeIf { it.isNotBlank() } ?: return false

        _tasks.update { list -> list.filterNot { it.id == taskId } }
        saveHistory()

        scope.launch {
            try {
                val analyzed = analyzeUrl(url, forcePlaylist = oldTask.retryIsPlaylist)
                if (oldTask.retryIsPlaylist || analyzed.kind == MediaKind.PLAYLIST_COLLECTION) {
                    enqueuePlaylistDownload(analyzed, asZip = oldTask.retryAsZip)
                } else {
                    val opt = QualityOption(
                        id = if (oldTask.retryAudioOnly) "mp3" else "retry",
                        label = oldTask.formatBadge,
                        subtitle = "",
                        height = oldTask.retryHeight,
                        isAudioOnly = oldTask.retryAudioOnly
                    )
                    enqueueSingleDownload(analyzed, opt)
                }
            } catch (e: Exception) {
                prependTask(
                    oldTask.copy(
                        status = DownloadStatus.FAILED,
                        statusText = "Falhou ao tentar novamente: ${cleanErrorMessage(e)}"
                    )
                )
            }
        }
        return true
    }

    private fun downloadSingleTrackAsMp3(
        track: TrackSpec,
        jobDir: File,
        processId: String,
        onProgress: ((Float, String) -> Unit)?
    ): File {
        val targetQueryOrUrl = if (!track.directVideoUrl.isNullOrBlank()) {
            track.directVideoUrl
        } else {
            val q = listOf(track.artist, track.title).filter { it.isNotBlank() }.joinToString(" - ")
            "ytsearch1:$q official audio"
        }

        val rawBase = File(jobDir, "raw_audio")
        val req = YoutubeDLRequest(targetQueryOrUrl).apply {
            addOption("--no-playlist")
            addOption("--concurrent-fragments", "4")
            addOption("-f", "bestaudio/best")
            addOption("-o", "${rawBase.absolutePath}.%(ext)s")
        }

        YoutubeDL.getInstance().execute(req, processId) { progress, _, _ ->
            val p = if (progress > 0f) progress * 0.8f else 15f
            onProgress?.invoke(p, "Baixando áudio: ${progress.toInt().coerceAtLeast(0)}%")
        }

        val rawAudioFile = jobDir.listFiles()?.firstOrNull {
            it.isFile && it.name.startsWith("raw_audio.") && !it.name.endsWith(".part")
        } ?: throw IllegalStateException("Áudio base não encontrado para ${track.title}")

        onProgress?.invoke(88f, "Aplicando capa oficial e tags MP3 320 kbps...")

        val coverBytes = SpotifyExtractor.fetchTrackCoverBytes(track.spotifyUri, track.coverUrl)
        val coverFile = if (coverBytes != null && coverBytes.isNotEmpty()) {
            File(jobDir, "cover.jpg").apply { writeBytes(coverBytes) }
        } else null

        val niceName = if (track.artist.isNotBlank() &&
            !track.title.lowercase().contains(track.artist.lowercase())
        ) {
            "${track.artist} - ${track.title}"
        } else {
            track.title
        }
        val outMp3 = File(jobDir, "${MediaSaver.sanitizeFileName(niceName)}.mp3")

        convertToTaggedMp3WithFfmpeg(
            rawAudio = rawAudioFile,
            outMp3 = outMp3,
            title = track.title,
            artist = track.artist,
            coverFile = coverFile
        )
        return outMp3
    }

    private fun convertToTaggedMp3WithFfmpeg(
        rawAudio: File,
        outMp3: File,
        title: String,
        artist: String,
        coverFile: File?
    ) {
        val binDir = File(appContext.applicationInfo.nativeLibraryDir)
        val ffmpegBin = File(binDir, "libffmpeg.so")
        val packagesDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
        val ldPath = listOf(
            File(packagesDir, "python/usr/lib").absolutePath,
            File(packagesDir, "ffmpeg/usr/lib").absolutePath
        ).joinToString(":")

        val cmd = mutableListOf(
            ffmpegBin.absolutePath,
            "-y",
            "-threads", "2",
            "-i", rawAudio.absolutePath
        )

        if (coverFile != null && coverFile.exists()) {
            cmd.addAll(
                listOf(
                    "-i", coverFile.absolutePath,
                    "-map", "0:a:0",
                    "-map", "1:v:0",
                    "-c:v", "mjpeg",
                    "-disposition:v:0", "attached_pic"
                )
            )
        } else {
            cmd.addAll(listOf("-vn"))
        }

        cmd.addAll(
            listOf(
                "-c:a", "libmp3lame",
                "-q:a", "0",
                "-id3v2_version", "3",
                "-metadata", "title=$title",
                "-metadata", "artist=$artist",
                outMp3.absolutePath
            )
        )

        val pb = ProcessBuilder(cmd)
        pb.environment()["LD_LIBRARY_PATH"] = ldPath
        pb.redirectErrorStream(true)
        val proc = pb.start()
        val logOutput = proc.inputStream.bufferedReader().readText()
        val code = proc.waitFor()
        if (code != 0 || !outMp3.exists()) {
            throw IllegalStateException("Erro FFmpeg ($code): ${logOutput.takeLast(160)}")
        }
    }

    fun cancelDownload(taskId: String) {
        YoutubeDL.getInstance().destroyProcessById(taskId)
        for (i in 0..500) {
            YoutubeDL.getInstance().destroyProcessById("${taskId}_$i")
        }
        activeJobs.remove(taskId)?.cancel()
        markCanceled(taskId)
        maybeStopForegroundService()
    }

    fun clearFinishedTasks() {
        _tasks.update { list ->
            list.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED }
        }
        saveHistory()
    }

    fun clearTempCache(): Long {
        if (!::appContext.isInitialized) return 0L
        if (activeJobs.isNotEmpty()) return 0L
        return cleanOrphanedTempDirs()
    }

    private fun cleanOrphanedTempDirs(): Long {
        var freedBytes = 0L
        runCatching {
            appContext.cacheDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("dl_") || file.name.startsWith("pl_") || file.name.endsWith(".part")) {
                    freedBytes += calculateSize(file)
                    file.deleteRecursively()
                }
            }
        }
        return freedBytes
    }

    private fun calculateSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { calculateSize(it) } ?: 0L
    }

    private fun markCanceled(taskId: String) {
        updateTask(taskId, persist = true) {
            it.copy(status = DownloadStatus.CANCELED, statusText = "Download cancelado")
        }
    }

    private fun findDownloadedFile(dir: File): File? {
        return dir.listFiles()
            ?.filter {
                it.isFile &&
                    !it.name.endsWith(".part") &&
                    !it.name.endsWith(".ytdl") &&
                    !it.name.endsWith(".webp") &&
                    !it.name.endsWith(".jpg") &&
                    !it.name.endsWith(".png")
            }
            ?.maxByOrNull { it.length() }
    }

    private fun cleanErrorMessage(e: Exception): String {
        val raw = e.message.orEmpty().trim()
        val errorLine = raw.lines().lastOrNull { it.contains("ERROR:", ignoreCase = true) }
            ?: raw.lines().lastOrNull { it.isNotBlank() }
            ?: "Erro inesperado durante o download."
        return errorLine.removePrefix("ERROR:").trim().take(140)
    }

    private fun prependTask(item: DownloadTaskItem) {
        _tasks.update { listOf(item) + it }
        saveHistory()
    }

    private fun updateTask(
        taskId: String,
        persist: Boolean = false,
        transform: (DownloadTaskItem) -> DownloadTaskItem
    ) {
        _tasks.update { list ->
            list.map { if (it.id == taskId) transform(it) else it }
        }
        if (persist) saveHistory()
    }

    private fun historyFile(): File = File(appContext.filesDir, "downloads_history.json")

    private fun saveHistory() {
        try {
            val arr = JSONArray()
            for (item in _tasks.value.take(80)) {
                if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED) continue
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("subtitle", item.subtitle)
                        put("thumbnailUrl", item.thumbnailUrl ?: "")
                        put("formatBadge", item.formatBadge)
                        put("progress", item.progress.toDouble())
                        put("statusText", item.statusText)
                        put("status", item.status.name)
                        put("savedUriString", item.savedUriString ?: "")
                        put("savedDisplayPath", item.savedDisplayPath ?: "")
                        put("mimeType", item.mimeType)
                        put("createdAt", item.createdAt)
                        put("sourceUrl", item.sourceUrl ?: "")
                        if (item.retryHeight != null) put("retryHeight", item.retryHeight)
                        put("retryAudioOnly", item.retryAudioOnly)
                        put("retryIsPlaylist", item.retryIsPlaylist)
                        put("retryAsZip", item.retryAsZip)
                    }
                )
            }
            historyFile().writeText(arr.toString())
        } catch (e: Exception) {
            Log.w(ENGINE_TAG, "Falha ao salvar histórico de downloads", e)
        }
    }

    private fun loadHistory() {
        try {
            val f = historyFile()
            if (!f.exists()) return
            val arr = JSONArray(f.readText())
            val loaded = mutableListOf<DownloadTaskItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val st = runCatching { DownloadStatus.valueOf(o.optString("status")) }
                    .getOrDefault(DownloadStatus.COMPLETED)
                loaded.add(
                    DownloadTaskItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        subtitle = o.optString("subtitle"),
                        thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                        formatBadge = o.optString("formatBadge"),
                        progress = o.optDouble("progress", 100.0).toFloat(),
                        statusText = o.optString("statusText"),
                        status = st,
                        savedUriString = o.optString("savedUriString").takeIf { it.isNotBlank() },
                        savedDisplayPath = o.optString("savedDisplayPath").takeIf { it.isNotBlank() },
                        mimeType = o.optString("mimeType", "*/*"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        sourceUrl = o.optString("sourceUrl").takeIf { it.isNotBlank() },
                        retryHeight = if (o.has("retryHeight")) o.optInt("retryHeight") else null,
                        retryAudioOnly = o.optBoolean("retryAudioOnly", false),
                        retryIsPlaylist = o.optBoolean("retryIsPlaylist", false),
                        retryAsZip = o.optBoolean("retryAsZip", false)
                    )
                )
            }
            _tasks.value = loaded
        } catch (e: Exception) {
            Log.w(ENGINE_TAG, "Falha ao carregar histórico de downloads", e)
        }
    }
}

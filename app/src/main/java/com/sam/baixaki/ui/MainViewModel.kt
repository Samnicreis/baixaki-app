package com.sam.baixaki.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sam.baixaki.BuildConfig
import com.sam.baixaki.R
import com.sam.baixaki.di.AppContainer
import com.sam.baixaki.engine.AppUpdater
import com.sam.baixaki.engine.ReleaseUpdateInfo
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadStatus
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "MainViewModel"

data class AppUpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val githubRepo: String = AppUpdater.DEFAULT_GITHUB_REPO,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val latestInfo: ReleaseUpdateInfo? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

data class MainUiState(
    val engineStatus: String = "Inicializando…",
    val isUpdatingEngine: Boolean = false,
    val tasks: List<DownloadTaskUi> = emptyList(),
    val urlInput: String = "",
    val detectedClipboardUrl: String? = null,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
    val analyzedMedia: AnalyzedMedia? = null,
    val selectedTrackIndices: Set<Int> = emptySet(),
    val showAllPlaylistTracks: Boolean = false,
    val selectedTab: Int = 0,
    val activeRunningCount: Int = 0,
    val concurrentLimit: Int = 3,
    val isDarkTheme: Boolean = true,
    val appUpdate: AppUpdateUiState = AppUpdateUiState()
)

data class DownloadTaskUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val formatBadge: String,
    val progress: Float,
    val statusText: String,
    val status: DownloadStatus,
    val savedUriString: String?,
    val savedDisplayPath: String?,
    val mimeType: String,
    val createdAt: Long
)

private data class LocalScreenState(
    val urlInput: String = "",
    val detectedClipboardUrl: String? = null,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
    val analyzedMedia: AnalyzedMedia? = null,
    val selectedTrackIndices: Set<Int> = emptySet(),
    val showAllPlaylistTracks: Boolean = false,
    val selectedTab: Int = 0,
    val appUpdate: AppUpdateUiState = AppUpdateUiState()
)

private data class RepoSnapshot(
    val engineStatus: String,
    val isUpdating: Boolean,
    val tasks: List<DownloadTaskItem>,
    val concurrentLimit: Int,
    val isDarkTheme: Boolean
)

class MainViewModel(
    private val sharedTextFlow: StateFlow<String?>,
    private val onConsumeSharedText: () -> Unit,
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val localState = MutableStateFlow(
        LocalScreenState(
            appUpdate = AppUpdateUiState(
                currentVersion = BuildConfig.VERSION_NAME,
                githubRepo = AppUpdater.getConfiguredRepo(context)
            )
        )
    )
    private var currentMedia: AnalyzedMedia? = null
    private var lastDismissedClipboardUrl: String? = null
    private var lastAnalyzedUrl: String? = null
    private var downloadedApkCache: File? = null

    private val repoFlow = combine(
        container.downloadRepository.engineStatus,
        container.downloadRepository.isUpdatingEngine,
        container.downloadRepository.tasks,
        container.downloadRepository.concurrentLimit,
        container.downloadRepository.isDarkTheme
    ) { status, updating, tasks, concurrent, dark ->
        RepoSnapshot(status, updating, tasks, concurrent, dark)
    }

    val uiState: StateFlow<MainUiState> = combine(repoFlow, localState) { repo, local ->
        MainUiState(
            engineStatus = repo.engineStatus,
            isUpdatingEngine = repo.isUpdating,
            tasks = repo.tasks.map { toUi(it) },
            urlInput = local.urlInput,
            detectedClipboardUrl = local.detectedClipboardUrl,
            isAnalyzing = local.isAnalyzing,
            errorMessage = local.errorMessage,
            analyzedMedia = local.analyzedMedia,
            selectedTrackIndices = local.selectedTrackIndices,
            showAllPlaylistTracks = local.showAllPlaylistTracks,
            selectedTab = local.selectedTab,
            activeRunningCount = repo.tasks.count {
                it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED
            },
            concurrentLimit = repo.concurrentLimit,
            isDarkTheme = repo.isDarkTheme,
            appUpdate = local.appUpdate
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

    init {
        viewModelScope.launch {
            sharedTextFlow.collect { raw ->
                if (raw.isNullOrBlank()) return@collect
                onConsumeSharedText()
                val extracted = container.downloadRepository.extractFirstUrl(raw) ?: raw
                lastDismissedClipboardUrl = extracted
                localState.update {
                    it.copy(urlInput = extracted, detectedClipboardUrl = null, selectedTab = 0)
                }
                runAnalysis(extracted)
            }
        }

        // Checagem silenciosa de nova versão do APK em segundo plano
        viewModelScope.launch {
            delay(3500)
            runCatching {
                val info = AppUpdater.checkLatestRelease(context)
                if (info.isNewer) {
                    localState.update { state ->
                        state.copy(
                            appUpdate = state.appUpdate.copy(
                                latestInfo = info,
                                statusMessage = "Nova versão v${info.latestVersion} disponível!",
                                isError = false
                            )
                        )
                    }
                }
            }
        }
    }

    fun onAppWindowFocused() {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val rawClip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            val url = container.downloadRepository.extractFirstUrl(rawClip) ?: return
            if (url.contains("github.com/", ignoreCase = true)) return

            val current = localState.value
            if (url == current.urlInput.trim() ||
                url == lastDismissedClipboardUrl ||
                url == lastAnalyzedUrl ||
                current.isAnalyzing
            ) {
                return
            }
            localState.update { it.copy(detectedClipboardUrl = url) }
        }
    }

    fun onAcceptClipboardUrl() {
        val detected = localState.value.detectedClipboardUrl ?: return
        lastDismissedClipboardUrl = detected
        localState.update {
            it.copy(urlInput = detected, detectedClipboardUrl = null, selectedTab = 0)
        }
        runAnalysis(detected)
    }

    fun onDismissClipboardUrl() {
        val detected = localState.value.detectedClipboardUrl
        if (detected != null) {
            lastDismissedClipboardUrl = detected
        }
        localState.update { it.copy(detectedClipboardUrl = null) }
    }

    fun onUrlChange(text: String) {
        localState.update { it.copy(urlInput = text, errorMessage = null) }
    }

    fun onAnalyzeClick() {
        runAnalysis(localState.value.urlInput)
    }

    fun onUpdateEngineClick() {
        container.downloadRepository.triggerManualEngineUpdate()
    }

    fun onPasteClick() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (pasted.isNotBlank()) {
            val clean = container.downloadRepository.extractFirstUrl(pasted) ?: pasted
            lastDismissedClipboardUrl = clean
            localState.update {
                it.copy(urlInput = clean, detectedClipboardUrl = null, selectedTab = 0)
            }
            runAnalysis(clean)
        } else {
            localState.update { it.copy(errorMessage = context.getString(R.string.clipboard_empty)) }
        }
    }

    fun onSwitchToPlaylist(playlistUrl: String) {
        localState.update { it.copy(urlInput = playlistUrl, selectedTab = 0) }
        runAnalysis(playlistUrl, forcePlaylist = true)
    }

    fun onToggleTrackSelection(index: Int) {
        localState.update { state ->
            val updated = state.selectedTrackIndices.toMutableSet()
            if (!updated.add(index)) {
                updated.remove(index)
            }
            state.copy(selectedTrackIndices = updated)
        }
    }

    fun onToggleSelectAllTracks() {
        localState.update { state ->
            val total = state.analyzedMedia?.tracks?.size ?: 0
            val nextSet = if (state.selectedTrackIndices.size == total) {
                emptySet()
            } else {
                (0 until total).toSet()
            }
            state.copy(selectedTrackIndices = nextSet)
        }
    }

    fun onToggleShowAllTracks() {
        localState.update { it.copy(showAllPlaylistTracks = !it.showAllPlaylistTracks) }
    }

    fun onSelectSingleQuality(media: AnalyzedMedia, option: QualityOption) {
        currentMedia = media
        val taskId = container.downloadSingleUseCase.invoke(media, option)
        localState.update { it.copy(errorMessage = null, selectedTab = 1) }
        context.toastShort(context.getString(R.string.download_started))
        Log.i(TAG, "Single download enqueued: $taskId")
    }

    fun onSelectPlaylistMode(media: AnalyzedMedia, asZip: Boolean) {
        val selectedIndices = localState.value.selectedTrackIndices
        val chosenTracks = media.tracks.filterIndexed { idx, _ -> idx in selectedIndices }
        if (chosenTracks.isEmpty()) {
            context.toastShort("Selecione pelo menos 1 música da playlist!")
            return
        }
        val filteredMedia = media.copy(tracks = chosenTracks)
        currentMedia = filteredMedia
        val taskId = container.downloadPlaylistUseCase.invoke(filteredMedia, asZip = asZip)
        localState.update { it.copy(errorMessage = null, selectedTab = 1) }
        context.toastShort("${chosenTracks.size} músicas adicionadas à fila!")
        Log.i(TAG, "Playlist download enqueued (tracks=${chosenTracks.size}, asZip=$asZip): $taskId")
    }

    fun onCancelTask(taskId: String) {
        container.cancelDownloadUseCase.invoke(taskId)
    }

    fun onClearFinished() {
        container.clearHistoryUseCase.invoke()
    }

    fun onThemeChanged(dark: Boolean) {
        container.downloadRepository.setDarkTheme(dark)
    }

    fun onConcurrentLimitChanged(limit: Int) {
        container.downloadRepository.setConcurrentLimit(limit)
    }

    fun onClearTempCache() {
        val freed = container.downloadRepository.clearTempCache()
        val mb = freed.toDouble() / (1024.0 * 1024.0)
        val msg = if (freed > 0L) {
            "Cache limpo: %.1f MB liberados!".format(mb)
        } else {
            "O cache temporário já está limpo (0 MB)."
        }
        context.toastShort(msg)
    }

    fun onGithubRepoChanged(repoSlug: String) {
        AppUpdater.setConfiguredRepo(context, repoSlug)
        localState.update { state ->
            state.copy(
                appUpdate = state.appUpdate.copy(
                    githubRepo = repoSlug,
                    statusMessage = null,
                    isError = false
                )
            )
        }
    }

    fun onCheckAppUpdate() {
        if (localState.value.appUpdate.isChecking || localState.value.appUpdate.isDownloading) return
        AppUpdater.setConfiguredRepo(context, localState.value.appUpdate.githubRepo)

        localState.update { state ->
            state.copy(
                appUpdate = state.appUpdate.copy(
                    githubRepo = AppUpdater.getConfiguredRepo(context),
                    isChecking = true,
                    statusMessage = "Consultando última versão no GitHub...",
                    isError = false
                )
            )
        }

        viewModelScope.launch {
            try {
                val info = AppUpdater.checkLatestRelease(context)
                val msg = if (info.isNewer) {
                    "🔥 Nova versão v${info.latestVersion} disponível para instalar!"
                } else {
                    "✅ Você já está na versão mais recente (v${info.currentVersion})."
                }
                localState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            isChecking = false,
                            latestInfo = info,
                            statusMessage = msg,
                            isError = false
                        )
                    )
                }
            } catch (e: Exception) {
                localState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            isChecking = false,
                            statusMessage = e.message ?: "Erro ao verificar atualização.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onDownloadAndInstallUpdate() {
        val updateState = localState.value.appUpdate
        if (updateState.isDownloading) return
        val info = updateState.latestInfo ?: return

        val cached = downloadedApkCache
        if (cached != null && cached.exists()) {
            try {
                AppUpdater.installDownloadedApk(context, cached)
                return
            } catch (e: Exception) {
                localState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            statusMessage = e.message,
                            isError = true
                        )
                    )
                }
                return
            }
        }

        localState.update { state ->
            state.copy(
                appUpdate = state.appUpdate.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    statusMessage = "Baixando nova versão v${info.latestVersion}...",
                    isError = false
                )
            )
        }

        viewModelScope.launch {
            try {
                val apkFile = AppUpdater.downloadUpdateApk(
                    context = context,
                    downloadUrl = info.downloadUrl,
                    onProgress = { pct ->
                        localState.update { state ->
                            state.copy(
                                appUpdate = state.appUpdate.copy(
                                    downloadProgress = pct,
                                    statusMessage = "Baixando APK: ${pct.toInt()}%"
                                )
                            )
                        }
                    }
                )
                downloadedApkCache = apkFile
                localState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            isDownloading = false,
                            downloadProgress = 100f,
                            statusMessage = "Download concluído! Abrindo instalador do Android...",
                            isError = false
                        )
                    )
                }
                AppUpdater.installDownloadedApk(context, apkFile)
            } catch (e: Exception) {
                localState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            isDownloading = false,
                            statusMessage = e.message ?: "Falha ao baixar/instalar atualização.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onOpenTask(item: DownloadTaskUi) {
        val uriStr = item.savedUriString ?: return
        try {
            val uri = Uri.parse(uriStr)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, context.getString(R.string.button_open)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (ignored: Exception) {
            context.toastLong(
                context.getString(
                    R.string.toast_file_saved,
                    item.savedDisplayPath ?: "Download/BaixakiDoSam"
                )
            )
        }
    }

    fun onShareTask(item: DownloadTaskUi) {
        val uriStr = item.savedUriString ?: return
        try {
            val uri = Uri.parse(uriStr)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(item.title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, context.getString(R.string.button_share)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (ignored: Exception) {
            context.toastShort(context.getString(R.string.toast_cannot_share))
        }
    }

    fun retryFailed(taskId: String) {
        val retriedById = container.retryDownloadUseCase.invokeByTaskId(taskId)
        if (!retriedById) {
            val media = currentMedia ?: return
            container.retryDownloadUseCase.invoke(media)
        }
    }

    fun onTabSelected(tab: Int) {
        localState.update { it.copy(selectedTab = tab, errorMessage = null) }
    }

    private fun runAnalysis(targetUrl: String, forcePlaylist: Boolean = false) {
        if (targetUrl.isBlank()) {
            localState.update { it.copy(errorMessage = context.getString(R.string.error_paste_link)) }
            return
        }
        lastAnalyzedUrl = targetUrl.trim()
        localState.update {
            it.copy(
                isAnalyzing = true,
                errorMessage = null,
                analyzedMedia = null,
                detectedClipboardUrl = null,
                selectedTrackIndices = emptySet(),
                showAllPlaylistTracks = false
            )
        }

        viewModelScope.launch {
            try {
                val media = container.analyzeUrlUseCase.invoke(targetUrl, forcePlaylist)
                currentMedia = media
                val allSelected = if (media.kind == MediaKind.PLAYLIST_COLLECTION) {
                    media.tracks.indices.toSet()
                } else {
                    emptySet()
                }
                localState.update {
                    it.copy(
                        isAnalyzing = false,
                        analyzedMedia = media,
                        selectedTrackIndices = allSelected,
                        showAllPlaylistTracks = false
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Analysis failed", e)
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.error_cannot_analyze)
                localState.update { it.copy(isAnalyzing = false, errorMessage = message) }
            }
        }
    }

    private fun toUi(item: DownloadTaskItem): DownloadTaskUi =
        DownloadTaskUi(
            id = item.id,
            title = item.title,
            subtitle = item.subtitle,
            thumbnailUrl = item.thumbnailUrl,
            formatBadge = item.formatBadge,
            progress = item.progress,
            statusText = item.statusText,
            status = item.status,
            savedUriString = item.savedUriString,
            savedDisplayPath = item.savedDisplayPath,
            mimeType = item.mimeType,
            createdAt = item.createdAt
        )
}

class MainViewModelFactory(
    private val sharedTextFlow: StateFlow<String?>,
    private val onConsumeSharedText: () -> Unit,
    private val context: Context,
    private val container: AppContainer
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(sharedTextFlow, onConsumeSharedText, context, container) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}

private fun Context.toastShort(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

private fun Context.toastLong(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}

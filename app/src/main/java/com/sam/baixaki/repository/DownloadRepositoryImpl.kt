package com.sam.baixaki.repository

import android.content.Context
import com.sam.baixaki.engine.DownloadManagerEngine
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.QualityOption
import kotlinx.coroutines.flow.StateFlow

class DownloadRepositoryImpl(context: Context) : DownloadRepository {

    init {
        DownloadManagerEngine.init(context)
    }

    override fun init(androidContext: Context) {
        DownloadManagerEngine.init(androidContext)
    }

    override val engineStatus: StateFlow<String> = DownloadManagerEngine.engineStatus
    override val isUpdatingEngine: StateFlow<Boolean> = DownloadManagerEngine.isUpdatingEngine
    override val tasks: StateFlow<List<DownloadTaskItem>> = DownloadManagerEngine.tasks
    override val concurrentLimit: StateFlow<Int> = DownloadManagerEngine.concurrentLimit
    override val isDarkTheme: StateFlow<Boolean> = DownloadManagerEngine.isDarkTheme

    override suspend fun analyzeUrl(rawInput: String, forcePlaylist: Boolean): AnalyzedMedia =
        DownloadManagerEngine.analyzeUrl(rawInput, forcePlaylist = forcePlaylist)

    override fun enqueueSingleDownload(media: AnalyzedMedia, option: QualityOption): String =
        DownloadManagerEngine.enqueueSingleDownload(media, option)

    override fun enqueuePlaylistDownload(media: AnalyzedMedia, asZip: Boolean): String =
        DownloadManagerEngine.enqueuePlaylistDownload(media, asZip = asZip)

    override fun retryTask(taskId: String): Boolean =
        DownloadManagerEngine.retryTask(taskId)

    override fun cancelDownload(taskId: String) {
        DownloadManagerEngine.cancelDownload(taskId)
    }

    override fun clearFinishedTasks() {
        DownloadManagerEngine.clearFinishedTasks()
    }

    override fun triggerManualEngineUpdate() {
        DownloadManagerEngine.triggerManualEngineUpdate()
    }

    override fun extractFirstUrl(rawText: String): String? =
        DownloadManagerEngine.extractFirstUrl(rawText)

    override fun setConcurrentLimit(limit: Int) {
        DownloadManagerEngine.setConcurrentLimit(limit)
    }

    override fun setDarkTheme(dark: Boolean) {
        DownloadManagerEngine.setDarkTheme(dark)
    }

    override fun clearTempCache(): Long =
        DownloadManagerEngine.clearTempCache()
}

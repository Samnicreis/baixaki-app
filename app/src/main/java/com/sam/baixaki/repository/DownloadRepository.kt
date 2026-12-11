package com.sam.baixaki.repository

import android.content.Context
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.QualityOption
import kotlinx.coroutines.flow.StateFlow

interface DownloadRepository {
    val engineStatus: StateFlow<String>
    val isUpdatingEngine: StateFlow<Boolean>
    val tasks: StateFlow<List<DownloadTaskItem>>
    val concurrentLimit: StateFlow<Int>
    val isDarkTheme: StateFlow<Boolean>

    suspend fun analyzeUrl(rawInput: String, forcePlaylist: Boolean): AnalyzedMedia
    fun enqueueSingleDownload(media: AnalyzedMedia, option: QualityOption): String
    fun enqueuePlaylistDownload(media: AnalyzedMedia, asZip: Boolean): String
    fun retryTask(taskId: String): Boolean
    fun cancelDownload(taskId: String)
    fun clearFinishedTasks()
    fun triggerManualEngineUpdate()
    fun extractFirstUrl(rawText: String): String?
    fun setConcurrentLimit(limit: Int)
    fun setDarkTheme(dark: Boolean)
    fun clearTempCache(): Long
    fun init(androidContext: Context)
}

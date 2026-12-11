package com.sam.baixaki.usecase

import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.repository.DownloadRepository

class RetryDownloadUseCase(private val repository: DownloadRepository) {

    fun invokeByTaskId(taskId: String): Boolean = repository.retryTask(taskId)

    fun invoke(media: AnalyzedMedia): String {
        val option = media.qualities.firstOrNull { it.isAudioOnly } ?: media.qualities.firstOrNull()
            ?: throw IllegalStateException("Nenhuma qualidade disponível para retry")
        return repository.enqueueSingleDownload(media, option)
    }
}

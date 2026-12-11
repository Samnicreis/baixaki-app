package com.sam.baixaki.usecase

import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.repository.DownloadRepository

class DownloadSingleUseCase(private val repository: DownloadRepository) {

    fun invoke(media: AnalyzedMedia, option: QualityOption): String =
        repository.enqueueSingleDownload(media, option)
}

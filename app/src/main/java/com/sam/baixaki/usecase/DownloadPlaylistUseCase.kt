package com.sam.baixaki.usecase

import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.repository.DownloadRepository

class DownloadPlaylistUseCase(private val repository: DownloadRepository) {

    fun invoke(media: AnalyzedMedia, asZip: Boolean): String =
        repository.enqueuePlaylistDownload(media, asZip = asZip)
}

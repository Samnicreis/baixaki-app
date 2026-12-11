package com.sam.baixaki.usecase

import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.repository.DownloadRepository

class AnalyzeUrlUseCase(private val repository: DownloadRepository) {

    suspend fun invoke(rawInput: String, forcePlaylist: Boolean): AnalyzedMedia =
        repository.analyzeUrl(rawInput, forcePlaylist)
}

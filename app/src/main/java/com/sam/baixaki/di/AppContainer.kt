package com.sam.baixaki.di

import android.content.Context
import com.sam.baixaki.repository.DownloadRepository
import com.sam.baixaki.repository.DownloadRepositoryImpl
import com.sam.baixaki.usecase.AnalyzeUrlUseCase
import com.sam.baixaki.usecase.CancelDownloadUseCase
import com.sam.baixaki.usecase.ClearHistoryUseCase
import com.sam.baixaki.usecase.DownloadPlaylistUseCase
import com.sam.baixaki.usecase.DownloadSingleUseCase
import com.sam.baixaki.usecase.RetryDownloadUseCase

class AppContainer(private val context: Context) {

    private val repository: DownloadRepository by lazy { DownloadRepositoryImpl(context.applicationContext) }

    val analyzeUrlUseCase: AnalyzeUrlUseCase by lazy { AnalyzeUrlUseCase(repository) }
    val downloadSingleUseCase: DownloadSingleUseCase by lazy { DownloadSingleUseCase(repository) }
    val downloadPlaylistUseCase: DownloadPlaylistUseCase by lazy { DownloadPlaylistUseCase(repository) }
    val cancelDownloadUseCase: CancelDownloadUseCase by lazy { CancelDownloadUseCase(repository) }
    val clearHistoryUseCase: ClearHistoryUseCase by lazy { ClearHistoryUseCase(repository) }
    val retryDownloadUseCase: RetryDownloadUseCase by lazy { RetryDownloadUseCase(repository) }

    val downloadRepository: DownloadRepository get() = repository
}

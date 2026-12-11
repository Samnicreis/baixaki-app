package com.sam.baixaki.usecase

import com.sam.baixaki.repository.DownloadRepository

class CancelDownloadUseCase(private val repository: DownloadRepository) {

    fun invoke(taskId: String) {
        repository.cancelDownload(taskId)
    }
}

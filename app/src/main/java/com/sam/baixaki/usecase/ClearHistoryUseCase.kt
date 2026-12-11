package com.sam.baixaki.usecase

import com.sam.baixaki.repository.DownloadRepository

class ClearHistoryUseCase(private val repository: DownloadRepository) {

    fun invoke() {
        repository.clearFinishedTasks()
    }
}

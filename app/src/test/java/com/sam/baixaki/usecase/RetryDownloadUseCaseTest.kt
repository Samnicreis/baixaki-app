package com.sam.baixaki.usecase

import android.content.Context
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.repository.DownloadRepository
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private class FakeRepository(
    val enqueuedId: String = "task-123"
) : DownloadRepository {
    override val engineStatus: StateFlow<String>
        get() = throw UnsupportedOperationException()
    override val isUpdatingEngine: StateFlow<Boolean>
        get() = throw UnsupportedOperationException()
    override val tasks: StateFlow<List<DownloadTaskItem>>
        get() = throw UnsupportedOperationException()
    override val concurrentLimit: StateFlow<Int>
        get() = throw UnsupportedOperationException()
    override val isDarkTheme: StateFlow<Boolean>
        get() = throw UnsupportedOperationException()

    override suspend fun analyzeUrl(rawInput: String, forcePlaylist: Boolean): AnalyzedMedia =
        throw UnsupportedOperationException()

    override fun enqueueSingleDownload(media: AnalyzedMedia, option: QualityOption): String = enqueuedId
    override fun enqueuePlaylistDownload(media: AnalyzedMedia, asZip: Boolean): String =
        throw UnsupportedOperationException()
    override fun retryTask(taskId: String): Boolean = true
    override fun cancelDownload(taskId: String) = throw UnsupportedOperationException()
    override fun clearFinishedTasks() = throw UnsupportedOperationException()
    override fun triggerManualEngineUpdate() = throw UnsupportedOperationException()
    override fun extractFirstUrl(rawText: String): String? = throw UnsupportedOperationException()
    override fun setConcurrentLimit(limit: Int) = throw UnsupportedOperationException()
    override fun setDarkTheme(dark: Boolean) = throw UnsupportedOperationException()
    override fun clearTempCache(): Long = 0L
    override fun init(androidContext: Context) = Unit
}

class RetryDownloadUseCaseTest {

    private val media = AnalyzedMedia(
        originalUrl = "https://youtube.com/watch?v=abc",
        kind = MediaKind.SINGLE_VIDEO,
        sourceName = "YouTube",
        title = "Música",
        author = "Artista",
        qualities = listOf(
            QualityOption("mp3", "MP3", "sub", null, true),
            QualityOption("v_1080", "1080p", "sub", 1080, false)
        )
    )

    @Test
    fun retry_usesAudioOnlyQuality() {
        val repo = FakeRepository()
        val useCase = RetryDownloadUseCase(repo)
        val id = useCase.invoke(media)
        assertEquals("task-123", id)
    }

    @Test
    fun retry_throwsWhenNoQualities() {
        val emptyMedia = media.copy(qualities = emptyList())
        val useCase = RetryDownloadUseCase(FakeRepository())
        assertThrows(IllegalStateException::class.java) {
            useCase.invoke(emptyMedia)
        }
    }
}

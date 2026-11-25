package com.sam.baixaki.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

data class SavedMediaResult(
    val uriString: String,
    val displayPath: String,
    val mimeType: String
)

object MediaSaver {
    private const val ROOT_FOLDER = "BaixakiDoSam"

    fun sanitizeFileName(raw: String, maxLen: Int = 95): String {
        val cleaned = raw
            .replace(Regex("""[<>:"/\\|?*\x00-\x1F]"""), "_")
            .trim()
            .trim('.')
        return (if (cleaned.isBlank()) "arquivo" else cleaned).take(maxLen)
    }

    fun guessMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus", "ogg" -> "audio/ogg"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    fun saveToPublicDownloads(
        context: Context,
        sourceFile: File,
        desiredFileName: String,
        subFolder: String? = null
    ): SavedMediaResult {
        val ext = desiredFileName.substringAfterLast('.', sourceFile.extension.ifBlank { "bin" })
        val base = sanitizeFileName(desiredFileName.substringBeforeLast('.', desiredFileName))
        val finalName = "$base.$ext"
        val cleanSub = subFolder?.let { sanitizeFileName(it, 60) }?.takeIf { it.isNotBlank() }
        val mime = guessMimeType(finalName)

        val relFolder = if (cleanSub != null) {
            "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER/$cleanSub"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relFolder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Não foi possível criar arquivo na pasta Downloads.")

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 256 * 1024)
                    }
                } ?: throw IllegalStateException("Falha ao abrir stream de escrita na pasta Downloads.")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }

            return SavedMediaResult(
                uriString = itemUri.toString(),
                displayPath = "$relFolder/$finalName",
                mimeType = mime
            )
        } else {
            @Suppress("DEPRECATION")
            val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = if (cleanSub != null) {
                File(downloadsRoot, "$ROOT_FOLDER/$cleanSub")
            } else {
                File(downloadsRoot, ROOT_FOLDER)
            }
            targetDir.mkdirs()

            var destFile = File(targetDir, finalName)
            var counter = 1
            while (destFile.exists()) {
                destFile = File(targetDir, "${base}_($counter).$ext")
                counter++
            }
            sourceFile.copyTo(destFile, overwrite = true)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mime),
                null
            )

            val fileUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                destFile
            )
            return SavedMediaResult(
                uriString = fileUri.toString(),
                displayPath = "$relFolder/${destFile.name}",
                mimeType = mime
            )
        }
    }
}

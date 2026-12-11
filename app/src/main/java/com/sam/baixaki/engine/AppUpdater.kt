package com.sam.baixaki.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.sam.baixaki.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ReleaseUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val isNewer: Boolean,
    val downloadUrl: String,
    val releaseNotes: String
)

object AppUpdater {
    const val DEFAULT_GITHUB_REPO = "Samnicreis/baixaki-app"
    private const val PREFS_NAME = "baixaki_prefs"
    private const val KEY_GITHUB_REPO = "github_repo_slug"

    fun getConfiguredRepo(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GITHUB_REPO, DEFAULT_GITHUB_REPO)
            ?.trim()
            .orEmpty()
        return saved.ifBlank { DEFAULT_GITHUB_REPO }
    }

    fun setConfiguredRepo(context: Context, slug: String) {
        val cleaned = slug.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
            .ifBlank { DEFAULT_GITHUB_REPO }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GITHUB_REPO, cleaned)
            .apply()
    }

    suspend fun checkLatestRelease(context: Context): ReleaseUpdateInfo = withContext(Dispatchers.IO) {
        val repoSlug = getConfiguredRepo(context)
        val apiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
        val req = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "BaixakiDoSam-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val bodyText = SpotifyExtractor.httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) {
                throw IllegalStateException(
                    "Nenhuma Release pública encontrada em '$repoSlug'. Deixe o repositório Público no GitHub para ativar atualizações automáticas!"
                )
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("Erro ao consultar GitHub (HTTP ${resp.code}).")
            }
            resp.body?.string().orEmpty()
        }

        val json = JSONObject(bodyText)
        val rawTag = json.optString("tag_name").removePrefix("v").removePrefix("V").trim()
        val notes = json.optString("body").trim()
        val assets = json.optJSONArray("assets")
            ?: throw IllegalStateException("A última release não contém nenhum arquivo .APK anexado.")

        var preferredApkUrl: String? = null
        var fallbackApkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val dlUrl = asset.optString("browser_download_url")
            if (!name.endsWith(".apk", ignoreCase = true) || dlUrl.isBlank()) continue

            if (fallbackApkUrl == null) fallbackApkUrl = dlUrl
            if (!name.contains("32bits", ignoreCase = true)) {
                preferredApkUrl = dlUrl
                break
            }
        }

        val finalApkUrl = preferredApkUrl ?: fallbackApkUrl
            ?: throw IllegalStateException("Nenhum arquivo .APK encontrado na última release do GitHub.")

        val currentVer = BuildConfig.VERSION_NAME.removePrefix("v").trim()
        val latestVer = rawTag.ifBlank { currentVer }
        val newer = isVersionNewer(current = currentVer, remote = latestVer)

        ReleaseUpdateInfo(
            latestVersion = latestVer,
            currentVersion = currentVer,
            isNewer = newer,
            downloadUrl = finalApkUrl,
            releaseNotes = notes
        )
    }

    suspend fun downloadUpdateApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "apk_updates").apply {
            deleteRecursively()
            mkdirs()
        }
        val outApk = File(updatesDir, "BaixakiDoSam-update.apk")

        val req = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", "BaixakiDoSam-Android/${BuildConfig.VERSION_NAME}")
            .build()

        SpotifyExtractor.httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Falha ao baixar atualização (HTTP ${resp.code}).")
            }
            val body = resp.body ?: throw IllegalStateException("Resposta vazia ao baixar APK.")
            val totalBytes = body.contentLength()
            var downloaded = 0L

            body.byteStream().use { input ->
                FileOutputStream(outApk).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = (downloaded.toFloat() / totalBytes.toFloat()) * 100f
                            onProgress(pct.coerceIn(0f, 100f))
                        }
                    }
                }
            }
        }

        if (!outApk.exists() || outApk.length() < 100_000L) {
            throw IllegalStateException("O arquivo APK baixado está incompleto ou corrompido.")
        }
        outApk
    }

    fun installDownloadedApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            throw IllegalStateException(
                "Autorize 'Instalar apps desconhecidos' para o Baixaki do Sam e toque em Instalar novamente!"
            )
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    fun isVersionNewer(current: String, remote: String): Boolean {
        if (remote.equals("latest", ignoreCase = true)) return true
        if (current == remote) return false
        val cParts = current.split('.', '-').mapNotNull { it.toIntOrNull() }
        val rParts = remote.split('.', '-').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(cParts.size, rParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val r = rParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return remote != current
    }
}

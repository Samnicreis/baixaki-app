package com.sam.baixaki.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sam.baixaki.R
import com.sam.baixaki.engine.DownloadManagerEngine
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadStatus
import com.sam.baixaki.model.DownloadTaskItem
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.ui.theme.BgDeepDark
import com.sam.baixaki.ui.theme.NeonCyan
import com.sam.baixaki.ui.theme.NeonGreen
import com.sam.baixaki.ui.theme.NeonPink
import com.sam.baixaki.ui.theme.NeonPurple
import com.sam.baixaki.ui.theme.SurfaceCardDark
import com.sam.baixaki.ui.theme.SurfaceElevatedDark
import com.sam.baixaki.ui.theme.TextPrimary
import com.sam.baixaki.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    sharedTextFlow: StateFlow<String?>,
    onConsumeSharedText: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val engineStatus by DownloadManagerEngine.engineStatus.collectAsState()
    val isUpdatingEngine by DownloadManagerEngine.isUpdatingEngine.collectAsState()
    val tasks by DownloadManagerEngine.tasks.collectAsState()
    val sharedIncoming by sharedTextFlow.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var analyzedMedia by remember { mutableStateOf<AnalyzedMedia?>(null) }

    fun runAnalysis(targetUrl: String, forcePlaylist: Boolean = false) {
        if (targetUrl.isBlank()) {
            errorMessage = "Cole um link de vídeo, música ou playlist primeiro."
            return
        }
        focusManager.clearFocus()
        isAnalyzing = true
        errorMessage = null
        analyzedMedia = null
        scope.launch {
            try {
                analyzedMedia = DownloadManagerEngine.analyzeUrl(targetUrl, forcePlaylist = forcePlaylist)
            } catch (e: Exception) {
                errorMessage = e.message ?: "Não foi possível analisar este link."
            } finally {
                isAnalyzing = false
            }
        }
    }

    LaunchedEffect(sharedIncoming) {
        val raw = sharedIncoming ?: return@LaunchedEffect
        onConsumeSharedText()
        val extracted = DownloadManagerEngine.extractFirstUrl(raw) ?: raw
        urlInput = extracted
        selectedTab = 0
        runAnalysis(extracted)
    }

    val activeRunningCount = tasks.count {
        it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED
    }

    Scaffold(
        containerColor = BgDeepDark,
        topBar = {
            TopNeonHeader(
                engineStatus = engineStatus,
                isUpdating = isUpdatingEngine,
                onUpdateClick = { DownloadManagerEngine.triggerManualEngineUpdate() }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceCardDark,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Download, contentDescription = "Baixar") },
                    label = { Text("Baixar", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonCyan,
                        selectedTextColor = NeonCyan,
                        indicatorColor = NeonPurple.copy(alpha = 0.22f),
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (activeRunningCount > 0) {
                                    Badge(containerColor = NeonPink, contentColor = Color.White) {
                                        Text("$activeRunningCount")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = "Downloads")
                        }
                    },
                    label = { Text("Downloads", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonCyan,
                        selectedTextColor = NeonCyan,
                        indicatorColor = NeonPurple.copy(alpha = 0.22f),
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            HomeAnalyzeTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                urlInput = urlInput,
                onUrlChange = { urlInput = it },
                isAnalyzing = isAnalyzing,
                errorMessage = errorMessage,
                analyzedMedia = analyzedMedia,
                onPasteClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (pasted.isNotBlank()) {
                        val clean = DownloadManagerEngine.extractFirstUrl(pasted) ?: pasted
                        urlInput = clean
                        runAnalysis(clean)
                    } else {
                        Toast.makeText(context, "Área de transferência vazia", Toast.LENGTH_SHORT).show()
                    }
                },
                onAnalyzeClick = { runAnalysis(urlInput) },
                onSwitchToPlaylist = { plUrl ->
                    urlInput = plUrl
                    runAnalysis(plUrl, forcePlaylist = true)
                },
                onSelectSingleQuality = { media, opt ->
                    DownloadManagerEngine.enqueueSingleDownload(media, opt)
                    Toast.makeText(context, "Download iniciado!", Toast.LENGTH_SHORT).show()
                    selectedTab = 1
                },
                onSelectPlaylistMode = { media, asZip ->
                    DownloadManagerEngine.enqueuePlaylistDownload(media, asZip = asZip)
                    Toast.makeText(context, "Download da playlist iniciado!", Toast.LENGTH_SHORT).show()
                    selectedTab = 1
                }
            )
        } else {
            DownloadsListTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                tasks = tasks,
                onCancelTask = { DownloadManagerEngine.cancelDownload(it) },
                onClearFinished = { DownloadManagerEngine.clearFinishedTasks() },
                onOpenTask = { item -> openSavedMedia(context, item) },
                onShareTask = { item -> shareSavedMedia(context, item) }
            )
        }
    }
}

@Composable
private fun TopNeonHeader(
    engineStatus: String,
    isUpdating: Boolean,
    onUpdateClick: () -> Unit
) {
    val gradientBorder = Brush.horizontalGradient(listOf(NeonPurple, NeonCyan, NeonPink))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCardDark)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_baixaki),
                contentDescription = "Logo Baixaki do Sam",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .border(2.dp, gradientBorder, CircleShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Baixaki do Sam",
                    color = TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = engineStatus,
                    color = NeonCyan,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onUpdateClick,
                enabled = !isUpdating
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = NeonCyan,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Atualizar yt-dlp",
                        tint = TextSecondary
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(gradientBorder)
        )
    }
}

@Composable
private fun HomeAnalyzeTab(
    modifier: Modifier,
    urlInput: String,
    onUrlChange: (String) -> Unit,
    isAnalyzing: Boolean,
    errorMessage: String?,
    analyzedMedia: AnalyzedMedia?,
    onPasteClick: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onSwitchToPlaylist: (String) -> Unit,
    onSelectSingleQuality: (AnalyzedMedia, QualityOption) -> Unit,
    onSelectPlaylistMode: (AnalyzedMedia, Boolean) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCardDark),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Cole qualquer link ou use o botão Compartilhar",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "YouTube (até 4K e Playlists) • Spotify • TikTok • Instagram • X/Twitter • Reddit",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("https://youtube.com/... ou open.spotify.com/...", color = TextSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = NeonPurple.copy(alpha = 0.4f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = SurfaceElevatedDark,
                            unfocusedContainerColor = SurfaceElevatedDark
                        ),
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpar", tint = TextSecondary)
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPasteClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Colar e Analisar", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onAnalyzeClick,
                            enabled = !isAnalyzing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analisando...")
                            } else {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Analisar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2D121E)),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = NeonPink)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(errorMessage, color = TextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        if (analyzedMedia != null) {
            item {
                AnalyzedMediaCard(
                    media = analyzedMedia,
                    onSwitchToPlaylist = onSwitchToPlaylist,
                    onSelectSingleQuality = onSelectSingleQuality,
                    onSelectPlaylistMode = onSelectPlaylistMode
                )
            }
        }
    }
}

@Composable
private fun AnalyzedMediaCard(
    media: AnalyzedMedia,
    onSwitchToPlaylist: (String) -> Unit,
    onSelectSingleQuality: (AnalyzedMedia, QualityOption) -> Unit,
    onSelectPlaylistMode: (AnalyzedMedia, Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCardDark),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!media.thumbnailUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevatedDark)
                ) {
                    AsyncImage(
                        model = media.thumbnailUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = BgDeepDark.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = media.sourceName.uppercase(),
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (media.durationSec > 0) {
                        Surface(
                            color = BgDeepDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = formatDuration(media.durationSec),
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                text = media.title,
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (media.author.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = media.author,
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }

            if (media.relatedPlaylistUrl != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onSwitchToPlaylist(media.relatedPlaylistUrl) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonPink)
                ) {
                    Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = NeonPink)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Este vídeo pertence a uma Playlist — Abrir Playlist inteira",
                        color = NeonPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (media.kind == MediaKind.SINGLE_VIDEO) {
                Text(
                    text = "Escolha o formato para baixar no celular:",
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (opt in media.qualities) {
                        val accent = if (opt.isAudioOnly) NeonPink else NeonPurple
                        Surface(
                            color = SurfaceElevatedDark,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectSingleQuality(media, opt) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.label,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = opt.subtitle,
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(
                                    imageVector = if (opt.isAudioOnly) Icons.Default.MusicNote else Icons.Default.Download,
                                    contentDescription = null,
                                    tint = accent
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "🎶 ${media.tracks.size} músicas encontradas nesta coleção:",
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onSelectPlaylistMode(media, false) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Baixar todas em MP3 (Pasta de Músicas)",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { onSelectPlaylistMode(media, true) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonCyan),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.FolderZip, contentDescription = null, tint = NeonCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Baixar todas juntas em arquivo .ZIP",
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    media.tracks.take(10).forEachIndexed { idx, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceElevatedDark.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                color = NeonPurple,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.width(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        text = track.artist,
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (media.tracks.size > 10) {
                        Text(
                            text = "... e mais ${media.tracks.size - 10} faixas prontas para download",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsListTab(
    modifier: Modifier,
    tasks: List<DownloadTaskItem>,
    onCancelTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onOpenTask: (DownloadTaskItem) -> Unit,
    onShareTask: (DownloadTaskItem) -> Unit
) {
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Meus Downloads",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Salvos em Armazenamento Interno / Download / BaixakiDoSam",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            if (tasks.any { it.status != DownloadStatus.RUNNING && it.status != DownloadStatus.QUEUED }) {
                IconButton(onClick = onClearFinished) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = "Limpar histórico",
                        tint = TextSecondary
                    )
                }
            }
        }

        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = NeonPurple.copy(alpha = 0.5f),
                        modifier = Modifier.size(58.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Nenhum download por aqui ainda",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Analise um link na primeira aba ou compartilhe direto de outro app!",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tasks, key = { it.id }) { item ->
                    DownloadItemCard(
                        item = item,
                        onCancel = { onCancelTask(item.id) },
                        onOpen = { onOpenTask(item) },
                        onShare = { onShareTask(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadTaskItem,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val borderColor = when (item.status) {
        DownloadStatus.RUNNING, DownloadStatus.QUEUED -> NeonCyan.copy(alpha = 0.6f)
        DownloadStatus.COMPLETED -> NeonGreen.copy(alpha = 0.5f)
        DownloadStatus.FAILED -> NeonPink.copy(alpha = 0.65f)
        DownloadStatus.CANCELED -> TextSecondary.copy(alpha = 0.3f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCardDark),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevatedDark)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = NeonPurple.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.formatBadge,
                                color = NeonCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (item.status == DownloadStatus.COMPLETED) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = NeonGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.statusText,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Default.Close, contentDescription = "Cancelar", tint = NeonPink)
                    }
                }
            }

            AnimatedVisibility(visible = item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = NeonCyan,
                        trackColor = SurfaceElevatedDark
                    )
                }
            }

            if (item.status == DownloadStatus.COMPLETED && !item.savedUriString.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpen,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonCyan),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartilhar", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatDuration(totalSec: Int): String {
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

private fun openSavedMedia(context: Context, item: DownloadTaskItem) {
    val uriStr = item.savedUriString ?: return
    try {
        val uri = Uri.parse(uriStr)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Abrir com"))
    } catch (ignored: Exception) {
        Toast.makeText(
            context,
            "Arquivo salvo em: ${item.savedDisplayPath ?: "Downloads/BaixakiDoSam"}",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun shareSavedMedia(context: Context, item: DownloadTaskItem) {
    val uriStr = item.savedUriString ?: return
    try {
        val uri = Uri.parse(uriStr)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(item.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartilhar arquivo"))
    } catch (ignored: Exception) {
        Toast.makeText(context, "Não foi possível compartilhar este arquivo.", Toast.LENGTH_SHORT).show()
    }
}

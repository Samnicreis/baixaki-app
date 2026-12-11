package com.sam.baixaki.ui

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
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sam.baixaki.R
import com.sam.baixaki.model.AnalyzedMedia
import com.sam.baixaki.model.DownloadStatus
import com.sam.baixaki.model.MediaKind
import com.sam.baixaki.model.QualityOption
import com.sam.baixaki.ui.theme.BgDeepDark
import com.sam.baixaki.ui.theme.NeonCyan
import com.sam.baixaki.ui.theme.NeonGreen
import com.sam.baixaki.ui.theme.NeonPink
import com.sam.baixaki.ui.theme.NeonPurple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsScreen(
            isDarkTheme = uiState.isDarkTheme,
            concurrentLimit = uiState.concurrentLimit,
            appUpdate = uiState.appUpdate,
            onBack = { showSettings = false },
            onThemeChanged = { viewModel.onThemeChanged(it) },
            onConcurrentChanged = { viewModel.onConcurrentLimitChanged(it) },
            onClearTempCache = { viewModel.onClearTempCache() },
            onGithubRepoChanged = { viewModel.onGithubRepoChanged(it) },
            onCheckAppUpdate = { viewModel.onCheckAppUpdate() },
            onDownloadAndInstallUpdate = { viewModel.onDownloadAndInstallUpdate() }
        )
        return
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopNeonHeader(
                engineStatus = uiState.engineStatus,
                isUpdating = uiState.isUpdatingEngine,
                hasAppUpdateAvailable = uiState.appUpdate.latestInfo?.isNewer == true,
                onUpdateClick = { viewModel.onUpdateEngineClick() },
                onSettingsClick = { showSettings = true }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = colors.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.onTabSelected(0) },
                    icon = { Icon(Icons.Default.Download, contentDescription = "Baixar") },
                    label = { Text("Baixar", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonCyan,
                        selectedTextColor = NeonCyan,
                        indicatorColor = NeonPurple.copy(alpha = 0.22f),
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.onTabSelected(1) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.activeRunningCount > 0) {
                                    Badge(containerColor = NeonPink, contentColor = Color.White) {
                                        Text("${uiState.activeRunningCount}")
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
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
            }
        }
    ) { innerPadding ->
        if (uiState.selectedTab == 0) {
            HomeAnalyzeTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                urlInput = uiState.urlInput,
                detectedClipboardUrl = uiState.detectedClipboardUrl,
                onUrlChange = { viewModel.onUrlChange(it) },
                onAcceptClipboardUrl = {
                    focusManager.clearFocus()
                    viewModel.onAcceptClipboardUrl()
                },
                onDismissClipboardUrl = { viewModel.onDismissClipboardUrl() },
                isAnalyzing = uiState.isAnalyzing,
                errorMessage = uiState.errorMessage,
                analyzedMedia = uiState.analyzedMedia,
                selectedTrackIndices = uiState.selectedTrackIndices,
                showAllPlaylistTracks = uiState.showAllPlaylistTracks,
                onToggleTrackSelection = { viewModel.onToggleTrackSelection(it) },
                onToggleSelectAllTracks = { viewModel.onToggleSelectAllTracks() },
                onToggleShowAllTracks = { viewModel.onToggleShowAllTracks() },
                onPasteClick = {
                    focusManager.clearFocus()
                    viewModel.onPasteClick()
                },
                onAnalyzeClick = {
                    focusManager.clearFocus()
                    viewModel.onAnalyzeClick()
                },
                onSwitchToPlaylist = { viewModel.onSwitchToPlaylist(it) },
                onSelectSingleQuality = { media, opt -> viewModel.onSelectSingleQuality(media, opt) },
                onSelectPlaylistMode = { media, asZip -> viewModel.onSelectPlaylistMode(media, asZip) }
            )
        } else {
            DownloadsListTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                tasks = uiState.tasks,
                onCancelTask = { viewModel.onCancelTask(it) },
                onClearFinished = { viewModel.onClearFinished() },
                onOpenTask = { viewModel.onOpenTask(it) },
                onShareTask = { viewModel.onShareTask(it) },
                onRetry = { viewModel.retryFailed(it) }
            )
        }
    }
}

@Composable
private fun TopNeonHeader(
    engineStatus: String,
    isUpdating: Boolean,
    hasAppUpdateAvailable: Boolean,
    onUpdateClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val gradientBorder = Brush.horizontalGradient(listOf(NeonPurple, NeonCyan, NeonPink))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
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
                    text = stringResource(R.string.header_title),
                    color = colors.onSurface,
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
                        contentDescription = stringResource(R.string.button_update_engine),
                        tint = colors.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onSettingsClick) {
                BadgedBox(
                    badge = {
                        if (hasAppUpdateAvailable) {
                            Badge(containerColor = NeonPink)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Configurações",
                        tint = if (hasAppUpdateAvailable) NeonPink else colors.onSurfaceVariant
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
    detectedClipboardUrl: String?,
    onUrlChange: (String) -> Unit,
    onAcceptClipboardUrl: () -> Unit,
    onDismissClipboardUrl: () -> Unit,
    isAnalyzing: Boolean,
    errorMessage: String?,
    analyzedMedia: AnalyzedMedia?,
    selectedTrackIndices: Set<Int>,
    showAllPlaylistTracks: Boolean,
    onToggleTrackSelection: (Int) -> Unit,
    onToggleSelectAllTracks: () -> Unit,
    onToggleShowAllTracks: () -> Unit,
    onPasteClick: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onSwitchToPlaylist: (String) -> Unit,
    onSelectSingleQuality: (AnalyzedMedia, QualityOption) -> Unit,
    onSelectPlaylistMode: (AnalyzedMedia, Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!detectedClipboardUrl.isNullOrBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NeonCyan)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Link copiado detectado!",
                                color = NeonCyan,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = detectedClipboardUrl,
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onAcceptClipboardUrl,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Baixar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismissClipboardUrl) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Ignorar",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.label_paste_link),
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.supported_platforms),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(stringResource(R.string.hint_url), color = colors.onSurfaceVariant)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = NeonPurple.copy(alpha = 0.4f),
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            focusedContainerColor = colors.surfaceVariant,
                            unfocusedContainerColor = colors.surfaceVariant
                        ),
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpar", tint = colors.onSurfaceVariant)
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
                            Text(stringResource(R.string.label_paste_and_analyze), color = NeonCyan, fontWeight = FontWeight.SemiBold)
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
                                Text(stringResource(R.string.label_analyzing))
                            } else {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.label_analyze), fontWeight = FontWeight.Bold)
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
                        Text(errorMessage, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }

        if (analyzedMedia != null) {
            item {
                AnalyzedMediaCard(
                    media = analyzedMedia,
                    selectedTrackIndices = selectedTrackIndices,
                    showAllPlaylistTracks = showAllPlaylistTracks,
                    onToggleTrackSelection = onToggleTrackSelection,
                    onToggleSelectAllTracks = onToggleSelectAllTracks,
                    onToggleShowAllTracks = onToggleShowAllTracks,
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
    selectedTrackIndices: Set<Int>,
    showAllPlaylistTracks: Boolean,
    onToggleTrackSelection: (Int) -> Unit,
    onToggleSelectAllTracks: () -> Unit,
    onToggleShowAllTracks: () -> Unit,
    onSwitchToPlaylist: (String) -> Unit,
    onSelectSingleQuality: (AnalyzedMedia, QualityOption) -> Unit,
    onSelectPlaylistMode: (AnalyzedMedia, Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surface),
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
                        .background(colors.surfaceVariant)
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
                                color = Color.White,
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
                color = colors.onSurface,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (media.author.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = media.author,
                    color = colors.onSurfaceVariant,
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
                        stringResource(R.string.playlist_in_collection),
                        color = NeonPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (media.kind == MediaKind.SINGLE_VIDEO) {
                Text(
                    text = stringResource(R.string.choose_format),
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (opt in media.qualities) {
                        val accent = if (opt.isAudioOnly) NeonPink else NeonPurple
                        Surface(
                            color = colors.surfaceVariant,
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
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = opt.subtitle,
                                        color = colors.onSurfaceVariant,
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
                val totalTracks = media.tracks.size
                val selectedCount = selectedTrackIndices.size

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🎶 $selectedCount de $totalTracks selecionadas",
                        color = NeonCyan,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleSelectAllTracks) {
                        Text(
                            text = if (selectedCount == totalTracks) "Desmarcar todas" else "Marcar todas",
                            color = NeonPink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onSelectPlaylistMode(media, false) },
                    enabled = selectedCount > 0,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Baixar $selectedCount em MP3 (Pasta de Músicas)",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { onSelectPlaylistMode(media, true) },
                    enabled = selectedCount > 0,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (selectedCount > 0) NeonCyan else colors.onSurfaceVariant),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp)
                ) {
                    Icon(
                        Icons.Default.FolderZip,
                        contentDescription = null,
                        tint = if (selectedCount > 0) NeonCyan else colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Baixar $selectedCount juntas em .ZIP",
                        color = if (selectedCount > 0) NeonCyan else colors.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                val visibleTracks = if (showAllPlaylistTracks) media.tracks else media.tracks.take(12)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visibleTracks.forEachIndexed { idx, track ->
                        val isSelected = idx in selectedTrackIndices
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) colors.surfaceVariant.copy(alpha = 0.85f)
                                    else colors.surfaceVariant.copy(alpha = 0.35f)
                                )
                                .clickable { onToggleTrackSelection(idx) }
                                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleTrackSelection(idx) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = NeonCyan,
                                    checkmarkColor = BgDeepDark,
                                    uncheckedColor = colors.onSurfaceVariant
                                )
                            )
                            Text(
                                text = "${idx + 1}.",
                                color = if (isSelected) NeonPurple else colors.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.width(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        text = track.artist,
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (track.durationSec > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formatDuration(track.durationSec),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    if (totalTracks > 12) {
                        TextButton(
                            onClick = onToggleShowAllTracks,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (showAllPlaylistTracks) {
                                    "Recolher lista de músicas ▴"
                                } else {
                                    "Ver e escolher entre todas as $totalTracks músicas ▾"
                                },
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsListTab(
    modifier: Modifier,
    tasks: List<DownloadTaskUi>,
    onCancelTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onOpenTask: (DownloadTaskUi) -> Unit,
    onShareTask: (DownloadTaskUi) -> Unit,
    onRetry: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showClearDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredTasks = tasks.filter {
        searchQuery.isBlank() ||
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.subtitle.contains(searchQuery, ignoreCase = true)
    }

    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_downloads),
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = stringResource(R.string.subtitle_downloads_path),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            if (tasks.any { it.status != DownloadStatus.RUNNING && it.status != DownloadStatus.QUEUED }) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = stringResource(R.string.button_clear_history),
                        tint = colors.onSurfaceVariant
                    )
                }
            }
        }

        if (tasks.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                singleLine = true,
                placeholder = { Text("Buscar downloads…", color = colors.onSurfaceVariant) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = colors.onSurfaceVariant)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpar busca", tint = colors.onSurfaceVariant)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NeonPurple.copy(alpha = 0.4f),
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    focusedContainerColor = colors.surfaceVariant,
                    unfocusedContainerColor = colors.surfaceVariant
                )
            )
        }

        if (filteredTasks.isEmpty()) {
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
                        text = stringResource(R.string.empty_downloads_title),
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.empty_downloads_subtitle),
                        color = colors.onSurfaceVariant,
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
                items(filteredTasks, key = { it.id }) { item ->
                    DownloadItemCard(
                        item = item,
                        onCancel = { onCancelTask(item.id) },
                        onOpen = { onOpenTask(item) },
                        onShare = { onShareTask(item) },
                        onRetry = { onRetry(item.id) }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        ConfirmDialog(
            onDismiss = { showClearDialog = false },
            onConfirm = {
                onClearFinished()
                showClearDialog = false
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadTaskUi,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val borderColor = when (item.status) {
        DownloadStatus.RUNNING, DownloadStatus.QUEUED -> NeonCyan.copy(alpha = 0.6f)
        DownloadStatus.COMPLETED -> NeonGreen.copy(alpha = 0.5f)
        DownloadStatus.FAILED -> NeonPink.copy(alpha = 0.65f)
        DownloadStatus.CANCELED -> colors.onSurfaceVariant.copy(alpha = 0.3f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surface),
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
                            .background(colors.surfaceVariant)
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
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.statusText,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                            .format(Date(item.createdAt)),
                        color = colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }

                when (item.status) {
                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = "Cancelar", tint = NeonPink)
                        }
                    }
                    DownloadStatus.FAILED -> {
                        TextButton(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = "Tentar novamente", tint = NeonCyan)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.button_try_again), color = NeonCyan)
                        }
                    }
                    else -> {}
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
                        trackColor = colors.surfaceVariant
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
                        Text(stringResource(R.string.button_open), fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                        Text(stringResource(R.string.button_share), color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_clear_title)) },
        text = { Text(stringResource(R.string.dialog_clear_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.dialog_confirm), color = NeonPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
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

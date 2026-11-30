package com.example.simoeror

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.simoeror.ui.theme.SimoerorTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }

            SimoerorTheme(darkTheme = isDarkTheme) {
                MxPlayerFolderScreen(
                    isDark = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }
}

/**
 * Model Data Folder
 */
data class VideoFolder(
    val id: String,
    val name: String,
    val videoCount: Int,
    val badgeCount: Int? = null
)

/**
 * Model Data Video
 */
data class VideoItem(
    val id: Long,
    val title: String,
    val duration: Long,
    val size: Long,
    val contentUri: Uri
)

fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun formatFileSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

/**
 * Ambil daftar folder video dari HP
 */
fun queryDeviceVideoFolders(context: Context): List<VideoFolder> {
    val folderMap = mutableMapOf<String, Int>()
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME
    )
    val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

    try {
        context.contentResolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
            val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val folderName = if (bucketCol != -1) {
                    cursor.getString(bucketCol) ?: "Internal"
                } else {
                    "Internal"
                }
                folderMap[folderName] = (folderMap[folderName] ?: 0) + 1
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }

    return folderMap.entries.mapIndexed { index, entry ->
        VideoFolder(
            id = index.toString(),
            name = entry.key,
            videoCount = entry.value,
            badgeCount = if (index == 0 && entry.value > 0) entry.value.coerceAtMost(9) else null
        )
    }
}

/**
 * Ambil daftar video di dalam folder tertentu
 */
fun queryVideosInFolder(context: Context, folderName: String): List<VideoItem> {
    val list = mutableListOf<VideoItem>()
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME
    )
    val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val selection = "${MediaStore.Video.Media.BUCKET_DISPLAY_NAME} = ?"
    val selectionArgs = arrayOf(folderName)
    val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

    try {
        context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "Video $id"
                val dur = cursor.getLong(durCol)
                val sz = cursor.getLong(sizeCol)
                val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

                list.add(VideoItem(id, name, dur, sz, contentUri))
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return list
}

/**
 * Layar Utama MX Player
 */
@Composable
fun MxPlayerFolderScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = true,
    onToggleTheme: () -> Unit = {}
) {
    val context = LocalContext.current

    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, requiredPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    var videoFolders by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
    var selectedFolder by remember { mutableStateOf<VideoFolder?>(null) }
    var videosInFolder by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playingVideo by remember { mutableStateOf<VideoItem?>(null) }

    // Navigasi Back tombol HP
    BackHandler(enabled = playingVideo != null || selectedFolder != null) {
        if (playingVideo != null) {
            playingVideo = null
        } else {
            selectedFolder = null
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            videoFolders = queryDeviceVideoFolders(context)
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            videoFolders = queryDeviceVideoFolders(context)
        } else {
            permissionLauncher.launch(requiredPermission)
        }
    }

    LaunchedEffect(selectedFolder) {
        val folder = selectedFolder
        if (folder != null) {
            videosInFolder = queryVideosInFolder(context, folder.name)
        }
    }

    var isGridView by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf<String?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    val backgroundColor = if (isDark) Color(0xFF121418) else Color.White
    val topBarColor = if (isDark) Color(0xFF1E222A) else Color(0xFFEFEFEF)
    val titleTextColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF1A1D20)
    val subtitleTextColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF8A9BA8)
    val chipBgColor = if (isDark) Color(0xFF262C38) else Color(0xFFE8EFF5)
    val chipSelectedBgColor = if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
    val chipTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF2C3E50)
    val folderTabColor = if (isDark) Color(0xFF333E52) else Color(0xFFD6DFE8)
    val folderBodyColor = if (isDark) Color(0xFF475569) else Color(0xFFDDE5ED)
    val iconButtonColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF212529)

    // JIKA SEDANG MEMUTAR VIDEO: Tampilkan Layar Pemutar Video Internal Bawaan
    val activeVideo = playingVideo
    if (activeVideo != null) {
        InternalVideoPlayerScreen(
            video = activeVideo,
            onBack = { playingVideo = null }
        )
        return
    }

    val currentFolder = selectedFolder

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (currentFolder == null) {
                MainTopBar(
                    isDark = isDark,
                    containerColor = topBarColor,
                    titleColor = titleTextColor,
                    iconColor = iconButtonColor,
                    isGridView = isGridView,
                    showMenu = showMenu,
                    onToggleTheme = onToggleTheme,
                    onSearchClick = {
                        isSearching = !isSearching
                        if (!isSearching) searchQuery = ""
                    },
                    onToggleGrid = { isGridView = !isGridView },
                    onMenuClick = { showMenu = true },
                    onDismissMenu = { showMenu = false },
                    onMenuAction = { actionName ->
                        showMenu = false
                        if (actionName == "Refresh") {
                            videoFolders = queryDeviceVideoFolders(context)
                            Toast.makeText(context, "Daftar folder diperbarui", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
                FolderDetailTopBar(
                    folderName = currentFolder.name,
                    videoCount = videosInFolder.size,
                    containerColor = topBarColor,
                    titleColor = titleTextColor,
                    iconColor = iconButtonColor,
                    onBackClick = { selectedFolder = null }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundColor)
        ) {
            if (currentFolder != null) {
                // Tampilan Daftar Video di Dalam Folder
                if (videosInFolder.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Tidak ada video di folder ini", color = subtitleTextColor)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(videosInFolder, key = { it.id }) { video ->
                            VideoRowItem(
                                video = video,
                                titleColor = titleTextColor,
                                subtitleColor = subtitleTextColor,
                                onClick = {
                                    // Buka pemutar video internal langsung!
                                    playingVideo = video
                                }
                            )
                        }
                    }
                }
            } else {
                // Tampilan Daftar Folder Utama
                if (isSearching) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { Text("Cari folder...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = titleTextColor,
                            unfocusedTextColor = titleTextColor,
                            focusedContainerColor = topBarColor,
                            unfocusedContainerColor = topBarColor
                        )
                    )
                }

                CategoryChipsSection(
                    selectedChip = selectedChip,
                    chipBg = chipBgColor,
                    chipSelectedBg = chipSelectedBgColor,
                    chipTextColor = chipTextColor,
                    onChipClick = { label ->
                        selectedChip = if (selectedChip == label) null else label
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                val filtered = videoFolders.filter { it.name.contains(searchQuery, ignoreCase = true) }

                if (!hasPermission) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(text = "📁", fontSize = 54.sp)
                            Text(
                                text = "Izin Akses Video Diperlukan",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleTextColor
                            )
                            Button(
                                onClick = { permissionLauncher.launch(requiredPermission) },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Berikan Izin")
                            }
                        }
                    }
                } else if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Tidak ada video ditemukan", color = subtitleTextColor)
                    }
                } else if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { folder ->
                            FolderGridItem(
                                folder = folder,
                                titleColor = titleTextColor,
                                subtitleColor = subtitleTextColor,
                                cardBgColor = topBarColor,
                                folderTabColor = folderTabColor,
                                folderBodyColor = folderBodyColor,
                                onClick = { selectedFolder = folder }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filtered, key = { it.id }) { folder ->
                            FolderRowItem(
                                folder = folder,
                                titleColor = titleTextColor,
                                subtitleColor = subtitleTextColor,
                                folderTabColor = folderTabColor,
                                folderBodyColor = folderBodyColor,
                                onClick = { selectedFolder = folder }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Layar Pemutar Video Internal di Dalam Aplikasi (Tanpa Butuh Aplikasi Lain)
 */
@Composable
fun InternalVideoPlayerScreen(
    video: VideoItem,
    onBack: () -> Unit
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            videoViewRef?.stopPlayback()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Pemutar Video Native Android
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewRef = this
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(video.contentUri)
                    setOnPreparedListener { mp ->
                        mp.start()
                    }
                    setOnErrorListener { _, _, _ ->
                        Toast.makeText(ctx, "Gagal memutar video", Toast.LENGTH_SHORT).show()
                        true
                    }
                }
            }
        )

        // Bilah Header Atas Pemutar Video (Tombol Kembali & Judul)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp, start = 16.dp, end = 16.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = {
                    videoViewRef?.stopPlayback()
                    onBack()
                },
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Text(text = "←", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                text = video.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * TopBar Halaman Utama
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopBar(
    isDark: Boolean,
    containerColor: Color,
    titleColor: Color,
    iconColor: Color,
    isGridView: Boolean,
    showMenu: Boolean,
    onToggleTheme: () -> Unit,
    onSearchClick: () -> Unit,
    onToggleGrid: () -> Unit,
    onMenuClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onMenuAction: (String) -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = "Folders",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = titleColor,
                maxLines = 1
            )
        },
        navigationIcon = {
            IconButton(onClick = { onMenuAction("Menu") }) {
                Text(text = "☰", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = iconColor)
            }
        },
        actions = {
            IconButton(onClick = onToggleTheme) {
                Text(text = if (isDark) "🌙" else "☀️", fontSize = 16.sp)
            }
            IconButton(onClick = onSearchClick) {
                Text(text = "🔍", fontSize = 16.sp, color = iconColor)
            }
            IconButton(onClick = onToggleGrid) {
                Text(text = if (isGridView) "☰" else "☵", fontSize = 16.sp, color = iconColor)
            }
            Box {
                IconButton(onClick = onMenuClick) {
                    Text(text = "⋮", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = iconColor)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = onDismissMenu) {
                    DropdownMenuItem(text = { Text("Refresh") }, onClick = { onMenuAction("Refresh") })
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor)
    )
}

/**
 * TopBar Detail Folder (Rapi tanpa tumpang tindih)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailTopBar(
    folderName: String,
    videoCount: Int,
    containerColor: Color,
    titleColor: Color,
    iconColor: Color,
    onBackClick: () -> Unit
) {
    TopAppBar(
        title = {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = folderName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$videoCount video",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Text(text = "←", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = iconColor)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor)
    )
}

/**
 * Baris Item Video Asli di HP
 */
@Composable
fun VideoRowItem(
    video: VideoItem,
    titleColor: Color,
    subtitleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF262C38)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "▶", fontSize = 18.sp, color = Color.White)

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = formatDuration(video.duration),
                    fontSize = 9.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = video.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatFileSize(video.size),
                fontSize = 12.sp,
                color = subtitleColor
            )
        }
    }
}

/**
 * Kategori Chips
 */
@Composable
fun CategoryChipsSection(
    selectedChip: String?,
    chipBg: Color,
    chipSelectedBg: Color,
    chipTextColor: Color,
    onChipClick: (String) -> Unit
) {
    val chips = listOf(
        "🎵" to "Music",
        "🔒" to "Privacy",
        "📲" to "MXShare",
        "📑" to "Video Playlist"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        chips.forEach { (icon, label) ->
            val isSelected = selectedChip == label
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) chipSelectedBg else chipBg)
                    .clickable { onChipClick(label) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = icon, fontSize = 13.sp)
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else chipTextColor
                    )
                }
            }
        }
    }
}

/**
 * Baris Folder (List)
 */
@Composable
fun FolderRowItem(
    folder: VideoFolder,
    titleColor: Color,
    subtitleColor: Color,
    folderTabColor: Color,
    folderBodyColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FolderIconWithBadge(
            badgeCount = folder.badgeCount,
            tabColor = folderTabColor,
            bodyColor = folderBodyColor
        )

        Spacer(modifier = Modifier.width(18.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = folder.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${folder.videoCount} video${if (folder.videoCount > 1) "s" else ""}",
                fontSize = 13.sp,
                color = subtitleColor
            )
        }
    }
}

/**
 * Kartu Folder (Grid)
 */
@Composable
fun FolderGridItem(
    folder: VideoFolder,
    titleColor: Color,
    subtitleColor: Color,
    cardBgColor: Color,
    folderTabColor: Color,
    folderBodyColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBgColor)
            .clickable { onClick() }
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FolderIconWithBadge(
                badgeCount = folder.badgeCount,
                tabColor = folderTabColor,
                bodyColor = folderBodyColor
            )

            Text(
                text = folder.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${folder.videoCount} videos",
                fontSize = 12.sp,
                color = subtitleColor
            )
        }
    }
}

/**
 * Bentuk Ikon Folder
 */
@Composable
fun FolderIconWithBadge(
    badgeCount: Int?,
    tabColor: Color,
    bodyColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(width = 54.dp, height = 44.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 10.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(tabColor)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = 54.dp, height = 38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(bodyColor)
        )

        if (badgeCount != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-2).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeCount.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(name = "Dark Theme", showBackground = true)
@Composable
fun MxPlayerDarkPreview() {
    SimoerorTheme(darkTheme = true) {
        MxPlayerFolderScreen(isDark = true)
    }
}

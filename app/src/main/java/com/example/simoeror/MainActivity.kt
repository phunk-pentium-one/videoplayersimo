package com.example.simoeror

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.simoeror.ui.theme.SimoerorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private var expandVideoState by mutableStateOf<VideoItem?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleExpandIntent(intent)
        enableEdgeToEdge()
        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }

            SimoerorTheme(darkTheme = isDarkTheme) {
                MxPlayerFolderScreen(
                    isDark = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme },
                    externalVideo = expandVideoState,
                    onExternalVideoConsumed = { expandVideoState = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExpandIntent(intent)
    }

    private fun handleExpandIntent(intent: Intent?) {
        val uriString = intent?.getStringExtra(FloatingVideoService.EXTRA_VIDEO_URI) ?: return
        val videoId = intent.getLongExtra(FloatingVideoService.EXTRA_VIDEO_ID, -1L)
        val title = intent.getStringExtra(FloatingVideoService.EXTRA_VIDEO_TITLE) ?: "Video"
        val duration = intent.getLongExtra(FloatingVideoService.EXTRA_VIDEO_DURATION, 0L)
        val size = intent.getLongExtra(FloatingVideoService.EXTRA_VIDEO_SIZE, 0L)
        val startPos = intent.getLongExtra(FloatingVideoService.EXTRA_START_POS, 0L)

        if (videoId != -1L && startPos > 1000L) {
            getSharedPreferences("video_resume_cache", MODE_PRIVATE)
                .edit()
                .putLong("resume_$videoId", startPos)
                .apply()
        }

        expandVideoState = VideoItem(
            id = videoId,
            title = title,
            duration = duration,
            size = size,
            contentUri = Uri.parse(uriString)
        )
        intent.removeExtra(FloatingVideoService.EXTRA_VIDEO_URI)
    }
}

data class VideoFolder(
    val id: String,
    val name: String,
    val videoCount: Int,
    val badgeCount: Int? = null
)

data class VideoItem(
    val id: Long,
    val title: String,
    val duration: Long,
    val size: Long,
    val contentUri: Uri
)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun formatFileSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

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

@Composable
fun MxPlayerFolderScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = true,
    onToggleTheme: () -> Unit = {},
    externalVideo: VideoItem? = null,
    onExternalVideoConsumed: () -> Unit = {}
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

    LaunchedEffect(externalVideo) {
        if (externalVideo != null) {
            playingVideo = externalVideo
            onExternalVideoConsumed()
        }
    }

    BackHandler(enabled = playingVideo != null || selectedFolder != null) {
        android.util.Log.d("SimoTrace", "BackHandler triggered: playingVideo=$playingVideo", Exception())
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

    // JIKA MEMUTAR VIDEO: Jalankan Pemutar Video Canggih ExoPlayer
    val activeVideo = playingVideo
    if (activeVideo != null) {
        ExoVideoPlayerScreen(
            video = activeVideo,
            onBack = {
                android.util.Log.d("SimoTrace", "onBack lambda called", Exception())
                playingVideo = null
            }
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
                                onClick = { playingVideo = video }
                            )
                        }
                    }
                }
            } else {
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

enum class GestureMode {
    NONE, BRIGHTNESS, VOLUME, SEEK
}

/**
 * Pemutar Video Canggih Menggunakan ExoPlayer (Mendukung MKV, MP4, Anime 10-bit, Gestur MX Player)
 */
@Composable
fun ExoVideoPlayerScreen(
    video: VideoItem,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    val prefs = remember { context.getSharedPreferences("video_resume_cache", Context.MODE_PRIVATE) }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(video.duration.coerceAtLeast(1L)) }

    var showControls by remember { mutableStateOf(true) }
    var isSpeed2x by remember { mutableStateOf(false) }

    var gestureMode by remember { mutableStateOf(GestureMode.NONE) }
    var gestureOverlayIcon by remember { mutableStateOf("") }
    var gestureOverlayText by remember { mutableStateOf("") }
    var showGestureOverlay by remember { mutableStateOf(false) }

    var screenSize by remember { mutableStateOf(IntSize.Zero) }

    var startDragX by remember { mutableFloatStateOf(0f) }
    var startDragY by remember { mutableFloatStateOf(0f) }
    var initialBrightness by remember { mutableFloatStateOf(0.5f) }
    var initialVolume by remember { mutableIntStateOf(0) }
    var initialSeekPosition by remember { mutableLongStateOf(0L) }
    var targetSeekPosition by remember { mutableLongStateOf(0L) }

    // Pastikan tidak ada floating window lain yang aktif bersamaan
    LaunchedEffect(video.id) {
        context.stopService(Intent(context, FloatingVideoService::class.java))
    }

    // INISIALISASI EXOPLAYER (Sangat tangguh untuk semua format video)
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(video.contentUri)
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true

            // Lanjutkan dari menit terakhir jika pernah ditonton
            val savedLastPos = prefs.getLong("resume_${video.id}", 0L)
            if (savedLastPos > 3000L) {
                seekTo(savedLastPos)
                Toast.makeText(context, "Melanjutkan dari ${formatDuration(savedLastPos)}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val startFloatingWindow = {
        val currentPos = exoPlayer.currentPosition
        if (currentPos > 1000L) {
            prefs.edit().putLong("resume_${video.id}", currentPos).apply()
        }
        val serviceIntent = Intent(context, FloatingVideoService::class.java).apply {
            putExtra(FloatingVideoService.EXTRA_VIDEO_ID, video.id)
            putExtra(FloatingVideoService.EXTRA_VIDEO_TITLE, video.title)
            putExtra(FloatingVideoService.EXTRA_VIDEO_URI, video.contentUri.toString())
            putExtra(FloatingVideoService.EXTRA_VIDEO_DURATION, video.duration)
            putExtra(FloatingVideoService.EXTRA_VIDEO_SIZE, video.size)
            putExtra(FloatingVideoService.EXTRA_START_POS, currentPos)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
        onBack()
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            startFloatingWindow()
        } else {
            Toast.makeText(
                context,
                "Izin 'Display over other apps' diperlukan untuk Floating Window",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Listener ExoPlayer untuk sinkronisasi state
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    if (exoPlayer.duration > 0) totalDurationMs = exoPlayer.duration
                } else if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    prefs.edit().remove("resume_${video.id}").apply()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isPlaying = false
                Toast.makeText(
                    context,
                    "Gagal memutar video: ${error.errorCodeName}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Rotasi Otomatis ke Landscape & Simpan Posisi Saat Keluar
    DisposableEffect(Unit) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            android.util.Log.d("SimoTrace", "ExoVideoPlayerScreen onDispose", Exception())
            val lastPos = exoPlayer.currentPosition
            if (lastPos > 1000L) {
                prefs.edit().putLong("resume_${video.id}", lastPos).apply()
            }
            exoPlayer.release()

            activity?.requestedOrientation = originalOrientation
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-hide kontrol
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(4000)
            showControls = false
        }
    }

    // Update waktu secara kontinu
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            currentPosMs = exoPlayer.currentPosition
            if (exoPlayer.duration > 0) totalDurationMs = exoPlayer.duration
            delay(400)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { screenSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val startPos = down.position
                    val touchSlop = viewConfiguration.touchSlop

                    startDragX = startPos.x
                    startDragY = startPos.y
                    gestureMode = GestureMode.NONE

                    var decidedMode = 0 // 0 = hold timeout, 1 = tap, 2 = drag, 3 = consumed by child
                    var lastDragPos = startPos

                    val waitResult = withTimeoutOrNull(350L) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || change.isConsumed) {
                                decidedMode = 3
                                return@withTimeoutOrNull Unit
                            }
                            if (!change.pressed) {
                                decidedMode = 1
                                return@withTimeoutOrNull Unit
                            }
                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                                decidedMode = 2
                                lastDragPos = change.position
                                change.consume()
                                return@withTimeoutOrNull Unit
                            }
                        }
                    }

                    when {
                        decidedMode == 1 -> {
                            showControls = !showControls
                        }
                        decidedMode == 3 -> {
                            // Event ditangani oleh komponen kontrol (tombol/slider)
                        }
                        decidedMode == 2 -> {
                            val curBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                            initialBrightness = if (curBrightness < 0f) 0.5f else curBrightness
                            initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            initialSeekPosition = exoPlayer.currentPosition
                            targetSeekPosition = initialSeekPosition

                            fun applyDrag(posX: Float, posY: Float) {
                                val totalDx = posX - startDragX
                                val totalDy = posY - startDragY

                                if (gestureMode == GestureMode.NONE) {
                                    if (abs(totalDx) > abs(totalDy) && abs(totalDx) > 30f) {
                                        gestureMode = GestureMode.SEEK
                                    } else if (abs(totalDy) > 30f) {
                                        val halfWidth = if (screenSize.width > 0) screenSize.width / 2f else 500f
                                        gestureMode = if (startDragX < halfWidth) GestureMode.BRIGHTNESS else GestureMode.VOLUME
                                    }
                                }

                                val h = if (screenSize.height > 0) screenSize.height.toFloat() else 1000f
                                val w = if (screenSize.width > 0) screenSize.width.toFloat() else 1800f

                                when (gestureMode) {
                                    GestureMode.BRIGHTNESS -> {
                                        val delta = -totalDy / h
                                        val newBrightness = (initialBrightness + delta).coerceIn(0.01f, 1.0f)
                                        activity?.let { act ->
                                            val lp = act.window.attributes
                                            lp.screenBrightness = newBrightness
                                            act.window.attributes = lp
                                        }
                                        gestureOverlayIcon = "☀️"
                                        gestureOverlayText = "${(newBrightness * 100).toInt()}%"
                                        showGestureOverlay = true
                                    }
                                    GestureMode.VOLUME -> {
                                        val delta = (-totalDy / h) * maxVolume
                                        val newVol = (initialVolume + delta.toInt()).coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                        gestureOverlayIcon = if (newVol == 0) "🔇" else "🔊"
                                        gestureOverlayText = "$newVol / $maxVolume"
                                        showGestureOverlay = true
                                    }
                                    GestureMode.SEEK -> {
                                        val seekDeltaMs = ((totalDx / w) * 90_000L).toLong()
                                        val newTargetMs = (initialSeekPosition + seekDeltaMs).coerceIn(0L, totalDurationMs)
                                        targetSeekPosition = newTargetMs

                                        val diffMs = newTargetMs - initialSeekPosition
                                        val sign = if (diffMs >= 0) "+" else "-"
                                        gestureOverlayIcon = if (diffMs >= 0) "⏩" else "⏪"
                                        gestureOverlayText = "$sign${formatDuration(abs(diffMs))}  (${formatDuration(newTargetMs)} / ${formatDuration(totalDurationMs)})"
                                        showGestureOverlay = true
                                    }
                                    GestureMode.NONE -> {}
                                }
                            }

                            applyDrag(lastDragPos.x, lastDragPos.y)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    break
                                }
                                change.consume()
                                applyDrag(change.position.x, change.position.y)
                            }

                            if (gestureMode == GestureMode.SEEK) {
                                exoPlayer.seekTo(targetSeekPosition)
                                currentPosMs = targetSeekPosition
                            }
                            gestureMode = GestureMode.NONE
                            showGestureOverlay = false
                        }
                        waitResult == null -> {
                            // Tekan & tahan: percepat pemutaran menjadi 2x sampai jari dilepas
                            isSpeed2x = true
                            exoPlayer.setPlaybackSpeed(2.0f)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                    if (!event.changes.any { it.pressed }) {
                                        break
                                    }
                                }
                            } finally {
                                isSpeed2x = false
                                exoPlayer.setPlaybackSpeed(1.0f)
                            }
                        }
                    }
                }
            }
    ) {
        // Tampilan ExoPlayer Asli
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false // Pakai kontrol UI Jetpack Compose kita sendiri
                }
            }
        )

        // Indikator Kecepatan 2x Saat Tekan & Tahan
        AnimatedVisibility(
            visible = isSpeed2x,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⏩ 2x Speed",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Indikator Gestur Overlay di Tengah
        AnimatedVisibility(
            visible = showGestureOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = gestureOverlayIcon, fontSize = 36.sp)
                    Text(
                        text = gestureOverlayText,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Kontrol Pemutar Video (Header Atas, Tombol Tengah, Bar Bawah)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Header Atas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = {
                            val lastPos = exoPlayer.currentPosition
                            if (lastPos > 1000L) {
                                prefs.edit().putLong("resume_${video.id}", lastPos).apply()
                            }
                            onBack()
                        }
                    ) {
                        Text(text = "←", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = {
                            if (Settings.canDrawOverlays(context)) {
                                startFloatingWindow()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Aktifkan izin 'Display over other apps' untuk Floating Window",
                                    Toast.LENGTH_LONG
                                ).show()
                                val permIntent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                overlayPermissionLauncher.launch(permIntent)
                            }
                        }
                    ) {
                        Text(text = "⧉", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Tombol Play / Pause Tengah
                IconButton(
                    onClick = {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (isPlaying) "⏸" else "▶",
                        color = Color.White,
                        fontSize = 28.sp
                    )
                }

                // Bar Bawah
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(currentPosMs),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = formatDuration(totalDurationMs),
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Slider(
                        value = if (totalDurationMs > 0) currentPosMs.toFloat() / totalDurationMs else 0f,
                        onValueChange = { ratio ->
                            val targetMs = (ratio * totalDurationMs).toLong()
                            currentPosMs = targetMs
                            exoPlayer.seekTo(targetMs)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF3B82F6),
                            activeTrackColor = Color(0xFF3B82F6),
                            inactiveTrackColor = Color.Gray.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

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
 * Komponen Thumbnail Video Asli dari HP
 */
@Composable
fun VideoThumbnail(
    video: VideoItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thumbnailBitmap by remember(video.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(video.id) {
        withContext(Dispatchers.IO) {
            val bmp = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(video.contentUri, Size(240, 160), null)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver,
                        video.id,
                        MediaStore.Video.Thumbnails.MINI_KIND,
                        null
                    )
                }
            } catch (_: Exception) {
                null
            }
            thumbnailBitmap = bmp
        }
    }

    Box(
        modifier = modifier
            .size(width = 86.dp, height = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF262C38)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumbnailBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(text = "▶", fontSize = 18.sp, color = Color.White.copy(alpha = 0.5f))
        }

        // Durasi di pojok kanan bawah
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = formatDuration(video.duration),
                fontSize = 9.sp,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Thumbnail Cuplikan Video Asli
        VideoThumbnail(video = video)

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

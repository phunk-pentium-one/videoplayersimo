package com.example.simoeror

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.simoeror.ui.theme.SimoerorTheme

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

data class VideoFolder(
    val id: String,
    val name: String,
    val videoCount: Int,
    val badgeCount: Int? = null
)

/**
 * Layar Utama MX Player dengan Tombol & State Interaktif
 */
@Composable
fun MxPlayerFolderScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = true,
    onToggleTheme: () -> Unit = {}
) {
    val context = LocalContext.current

    // --- State Interaktif untuk Tombol ---
    var isGridView by remember { mutableStateOf(false) } // Mode List vs Grid
    var isSearching by remember { mutableStateOf(false) } // Buka/Tutup kolom cari
    var searchQuery by remember { mutableStateOf("") } // Teks pencarian
    var selectedChip by remember { mutableStateOf<String?>(null) } // Chip yang aktif
    var showMenu by remember { mutableStateOf(false) } // Dropdown menu opsi

    // Definisi palet warna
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

    val allFolders = listOf(
        VideoFolder("1", "60d0291e7c3d39657dd387c1", 1),
        VideoFolder("2", "Ambient", 2),
        VideoFolder("3", "Camera", 5),
        VideoFolder("4", "cartoon_cat", 8),
        VideoFolder("5", "Download", 1, badgeCount = 1),
        VideoFolder("6", "Movies", 4),
        VideoFolder("7", "Music Videos", 12),
        VideoFolder("8", "Screen Recorder", 3),
        VideoFolder("9", "End", 1),
        VideoFolder("10", "Filmora Recover", 3),
        VideoFolder("11", "WhatsApp Video", 14),
        VideoFolder("12", "Telegram", 6)
    )

    // Filter folder berdasarkan input pencarian
    val filteredFolders = allFolders.filter {
        it.name.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MxPlayerTopBar(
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
                    Toast.makeText(context, actionName, Toast.LENGTH_SHORT).show()
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundColor)
        ) {
            // Kolom Input Pencarian (muncul saat tombol 🔍 diklik)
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

            // 1. Kategori / Filter Chips yang bisa diklik
            CategoryChipsSection(
                selectedChip = selectedChip,
                chipBg = chipBgColor,
                chipSelectedBg = chipSelectedBgColor,
                chipTextColor = chipTextColor,
                onChipClick = { label ->
                    selectedChip = if (selectedChip == label) null else label
                    Toast.makeText(context, "Kategori: $label", Toast.LENGTH_SHORT).show()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Tampilan Daftar Folder: Berganti antara List dan Grid secara instan
            if (isGridView) {
                // Tampilan Kotak Grid (2 Kolom)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredFolders, key = { it.id }) { folder ->
                        FolderGridItem(
                            folder = folder,
                            titleColor = titleTextColor,
                            subtitleColor = subtitleTextColor,
                            cardBgColor = topBarColor,
                            folderTabColor = folderTabColor,
                            folderBodyColor = folderBodyColor,
                            onClick = {
                                Toast.makeText(context, "Buka folder: ${folder.name}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            } else {
                // Tampilan List Biasa (1 Kolom Vertikal)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(filteredFolders, key = { it.id }) { folder ->
                        FolderRowItem(
                            folder = folder,
                            titleColor = titleTextColor,
                            subtitleColor = subtitleTextColor,
                            folderTabColor = folderTabColor,
                            folderBodyColor = folderBodyColor,
                            onClick = {
                                Toast.makeText(context, "Buka folder: ${folder.name}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Top App Bar dengan aksi klik fungsional
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MxPlayerTopBar(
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
                fontSize = 20.sp,
                color = titleColor
            )
        },
        navigationIcon = {
            IconButton(onClick = { onMenuAction("Buka Menu Drawer") }) {
                Text(text = "☰", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = iconColor)
            }
        },
        actions = {
            // 1. Tombol Ganti Tema
            IconButton(onClick = onToggleTheme) {
                Text(text = if (isDark) "🌙" else "☀️", fontSize = 18.sp)
            }
            // 2. Tombol Cari
            IconButton(onClick = onSearchClick) {
                Text(text = "🔍", fontSize = 18.sp, color = iconColor)
            }
            // 3. Tombol Ubah Tampilan List / Grid
            IconButton(onClick = onToggleGrid) {
                Text(text = if (isGridView) "☰" else "☵", fontSize = 18.sp, color = iconColor)
            }
            // 4. Tombol Menu ⋮ dengan Dropdown
            Box {
                IconButton(onClick = onMenuClick) {
                    Text(text = "⋮", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = iconColor)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = onDismissMenu
                ) {
                    DropdownMenuItem(
                        text = { Text("Urutkan...") },
                        onClick = { onMenuAction("Urutkan berdasarkan nama") }
                    )
                    DropdownMenuItem(
                        text = { Text("Refresh") },
                        onClick = { onMenuAction("Memuat ulang data...") }
                    )
                    DropdownMenuItem(
                        text = { Text("Pengaturan") },
                        onClick = { onMenuAction("Buka Pengaturan") }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor
        )
    )
}

/**
 * Baris Kategori Chips dengan interaksi klik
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
 * Baris Item Folder untuk Tampilan List (1 Kolom)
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
 * Kartu Item Folder untuk Tampilan Grid (2 Kolom Kotak)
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
 * Bentuk Ikon Folder Khas MX Player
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

@Preview(name = "Light Theme", showBackground = true)
@Composable
fun MxPlayerLightPreview() {
    SimoerorTheme(darkTheme = false) {
        MxPlayerFolderScreen(isDark = false)
    }
}

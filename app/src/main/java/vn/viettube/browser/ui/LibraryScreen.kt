package vn.viettube.browser.ui

import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import vn.viettube.browser.data.BackupPreview
import vn.viettube.browser.data.library.BookmarkView
import vn.viettube.browser.data.library.LibraryVideo
import vn.viettube.browser.data.library.PlaylistEntity
import vn.viettube.browser.data.library.toEntity
import vn.viettube.browser.engine.YouTubeJs
import vn.viettube.browser.util.TimeFormat
import vn.viettube.browser.vm.BrowserState
import vn.viettube.browser.vm.BrowserViewModel
import vn.viettube.browser.vm.LibraryViewModel

enum class LibrarySection(val label: String) {
    CONTINUE("Tiếp tục xem"),
    HISTORY("Lịch sử"),
    FAVORITES("Yêu thích"),
    WATCH_LATER("Xem sau"),
    PLAYLISTS("Danh sách phát"),
    CHANNELS("Kênh yêu thích"),
    BOOKMARKS("Đoạn đã đánh dấu"),
    ACCOUNT("Tài khoản"),
    BACKUP("Sao lưu & khôi phục"),
    SETTINGS("Cài đặt thư viện")
}

@Composable
fun LibraryScreen(
    browserVm: BrowserViewModel,
    libraryVm: LibraryViewModel,
    browserState: BrowserState,
    onClose: () -> Unit,
    onOpenAppAccount: () -> Unit
) {
    val context = LocalContext.current
    var section by rememberSaveable { mutableStateOf(LibrarySection.CONTINUE) }
    val preview by libraryVm.importPreview.collectAsStateWithLifecycle()
    val msg by libraryVm.message.collectAsStateWithLifecycle()

    LaunchedEffect(msg) {
        val m = msg
        if (m != null) {
            Toast.makeText(context, m, Toast.LENGTH_SHORT).show()
            libraryVm.clearMessage()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.List, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Thư viện",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Đóng") }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibrarySection.entries) { s ->
                    FilterChip(
                        selected = s == section,
                        onClick = { section = s },
                        label = { Text(s.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            HorizontalDivider()
            Box(modifier = Modifier.fillMaxSize()) {
                when (section) {
                    LibrarySection.CONTINUE -> ContinueSection(libraryVm, browserVm)
                    LibrarySection.HISTORY -> HistorySection(libraryVm, browserVm)
                    LibrarySection.FAVORITES -> FavoritesSection(libraryVm, browserVm)
                    LibrarySection.WATCH_LATER -> WatchLaterSection(libraryVm, browserVm)
                    LibrarySection.PLAYLISTS -> PlaylistsSection(libraryVm, browserVm)
                    LibrarySection.CHANNELS -> ChannelsSection(libraryVm, browserVm)
                    LibrarySection.BOOKMARKS -> BookmarksSection(libraryVm, browserVm)
                    LibrarySection.ACCOUNT -> AccountSection(browserState, browserVm, onOpenAppAccount)
                    LibrarySection.BACKUP -> BackupSection(libraryVm)
                    LibrarySection.SETTINGS -> LibrarySettingsSection(libraryVm, browserState, browserVm)
                }
            }
        }
    }

    preview?.let { p ->
        ImportPreviewDialog(preview = p, onConfirm = { libraryVm.confirmImport() }, onCancel = { libraryVm.cancelImport() })
    }
}

// ---------------------------------------------------------------------------
// Các mục thư viện
// ---------------------------------------------------------------------------

@Composable
private fun ContinueSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val list by libraryVm.continueWatching.collectAsStateWithLifecycle()
    var pickFor by remember { mutableStateOf<LibraryVideo?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Tiếp tục xem", style = MaterialTheme.typography.titleMedium) }
        if (list.isEmpty()) {
            item { Text("Chưa có video nào đang xem dở. Khi bạn xem dở một video, nó sẽ xuất hiện ở đây.") }
        }
        items(list, key = { it.videoId }) { item ->
            LibraryVideoCard(
                item = item,
                onOpen = { browserVm.openFromLibrary(item.url) },
                onAnnounce = { browserVm.announce(it) },
                actions = listOf(
                    "Thêm vào DS phát" to { pickFor = item },
                    "Bỏ khỏi tiếp tục xem" to { libraryVm.clearProgress(item.videoId) }
                )
            )
        }
    }
    pickFor?.let { video -> PlaylistPickerForVideo(video, libraryVm, onDismiss = { pickFor = null }) }
}

@Composable
private fun HistorySection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val list by libraryVm.historyView.collectAsStateWithLifecycle()
    val query by libraryVm.query.collectAsStateWithLifecycle()
    val filter by libraryVm.filter.collectAsStateWithLifecycle()
    val newest by libraryVm.sortNewest.collectAsStateWithLifecycle()
    var confirmClearAll by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<LibraryVideo?>(null) }
    val context = LocalContext.current

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) libraryVm.setQuery(text)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { libraryVm.setQuery(it) },
                label = { Text("Tìm theo tên video hoặc kênh") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(
                onClick = {
                    try {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói tên video hoặc tên kênh")
                        }
                        voiceLauncher.launch(intent)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Thiết bị không hỗ trợ tìm kiếm giọng nói", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Tìm bằng giọng nói")
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                "all" to "Tất cả",
                "inprogress" to "Đang xem dở",
                "completed" to "Đã hoàn thành",
                "long" to "Video dài",
                "shorts" to "Shorts"
            )
            items(filters) { f ->
                FilterChip(
                    selected = filter == f.first,
                    onClick = { libraryVm.setFilter(f.first) },
                    label = { Text(f.second) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { libraryVm.setSortNewest(!newest) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (newest) "Sắp xếp: mới nhất" else "Sắp xếp: cũ nhất")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { confirmClearAll = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Xóa toàn bộ")
            }
        }
        if (list.isEmpty()) {
            Text("Không có video nào trong lịch sử.", modifier = Modifier.padding(16.dp))
        } else {
            val now = System.currentTimeMillis()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                var lastBucket = -1
                list.forEach { item ->
                    val bucket = TimeFormat.dayBucket(item.watchedAt, now)
                    if (bucket != lastBucket) {
                        lastBucket = bucket
                        item(key = "hdr_" + bucket) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    TimeFormat.bucketLabel(bucket),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { libraryVm.clearHistoryBucket(bucket) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Xóa nhóm này") }
                            }
                        }
                    }
                    item(key = "v_" + item.videoId) {
                        LibraryVideoCard(
                            item = item,
                            onOpen = { browserVm.openFromLibrary(item.url) },
                            onAnnounce = { browserVm.announce(it) },
                            actions = listOf(
                                "Thêm vào DS phát" to { pickFor = item },
                                "Xóa khỏi lịch sử" to { libraryVm.removeHistory(item.videoId) }
                            )
                        )
                    }
                }
            }
        }
    }
    pickFor?.let { video -> PlaylistPickerForVideo(video, libraryVm, onDismiss = { pickFor = null }) }
    if (confirmClearAll) {
        ConfirmDialog(
            title = "Xóa toàn bộ lịch sử?",
            text = "Chỉ xóa lịch sử xem. Video yêu thích, danh sách phát và tiến trình đang xem được giữ nguyên.",
            confirmLabel = "Xóa",
            onConfirm = { libraryVm.clearHistory(); confirmClearAll = false },
            onDismiss = { confirmClearAll = false }
        )
    }
}

@Composable
private fun FavoritesSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val list by libraryVm.favoritesView.collectAsStateWithLifecycle()
    val query by libraryVm.favQuery.collectAsStateWithLifecycle()
    val byName by libraryVm.favSortName.collectAsStateWithLifecycle()
    var pickFor by remember { mutableStateOf<LibraryVideo?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { libraryVm.setFavQuery(it) },
                label = { Text("Tìm video đã lưu") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { libraryVm.setFavSortName(!byName) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (byName) "Sắp xếp: tên A–Z" else "Sắp xếp: mới thêm")
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (list.isEmpty()) item { Text("Chưa có video yêu thích nào. Khi đang xem video, mở menu → Thêm vào yêu thích.") }
            items(list, key = { it.videoId }) { item ->
                LibraryVideoCard(
                    item = item,
                    onOpen = { browserVm.openFromLibrary(item.url) },
                    onAnnounce = { browserVm.announce(it) },
                    actions = listOf(
                        "Thêm vào DS phát" to { pickFor = item },
                        "Bỏ yêu thích" to { libraryVm.removeFavorite(item.videoId) }
                    )
                )
            }
        }
    }
    pickFor?.let { video -> PlaylistPickerForVideo(video, libraryVm, onDismiss = { pickFor = null }) }
}

@Composable
private fun WatchLaterSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val list by libraryVm.watchLater.collectAsStateWithLifecycle()
    var pickFor by remember { mutableStateOf<LibraryVideo?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Xem sau", style = MaterialTheme.typography.titleMedium) }
        if (list.isEmpty()) item { Text("Chưa có video nào trong danh sách xem sau. Khi đang xem video, mở menu → Thêm vào xem sau.") }
        items(list, key = { it.videoId }) { item ->
            LibraryVideoCard(
                item = item,
                onOpen = { browserVm.openFromLibrary(item.url) },
                onAnnounce = { browserVm.announce(it) },
                actions = listOf(
                    "Thêm vào DS phát" to { pickFor = item },
                    "Xóa khỏi xem sau" to { libraryVm.removeWatchLater(item.videoId) }
                )
            )
        }
    }
    pickFor?.let { video -> PlaylistPickerForVideo(video, libraryVm, onDismiss = { pickFor = null }) }
}

@Composable
private fun PlaylistsSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val playlists by libraryVm.playlists.collectAsStateWithLifecycle()
    val selectedId by libraryVm.selectedPlaylistId.collectAsStateWithLifecycle()
    val videos by libraryVm.playlistVideos.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var loop by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<LibraryVideo?>(null) }

    val selected = selectedId
    if (selected == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Danh sách phát",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showCreate = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Tạo mới") }
                }
            }
            if (playlists.isEmpty()) {
                item { Text("Chưa có danh sách phát. Bấm Tạo mới để tạo, ví dụ: Nhạc Bolero, Nhạc thư giãn, Truyện dài tập, Podcast, Học tập...") }
            }
            items(playlists, key = { it.id }) { p ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        TextButton(
                            onClick = { libraryVm.selectPlaylist(p.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                        ) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                        }
                        Row {
                            TextButton(onClick = { renameTarget = p }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Đổi tên") }
                            TextButton(onClick = { deleteTarget = p }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Xóa") }
                        }
                    }
                }
            }
        }
    } else {
        val playlist = playlists.firstOrNull { it.id == selected }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { libraryVm.selectPlaylist(null) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Quay lại") }
                Text(
                    playlist?.name ?: "Danh sách phát",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Button(
                        onClick = { browserVm.playPlaylist(videos, playlist?.name ?: "", false, loop) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Phát tất cả") }
                }
                item {
                    OutlinedButton(
                        onClick = { browserVm.playPlaylist(videos, playlist?.name ?: "", true, loop) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Phát ngẫu nhiên") }
                }
                item {
                    FilterChip(
                        selected = loop,
                        onClick = { loop = !loop },
                        label = { Text(if (loop) "Lặp lại: bật" else "Lặp lại: tắt") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                item {
                    TextButton(onClick = { playlist?.let { renameTarget = it } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Đổi tên") }
                }
                item {
                    TextButton(onClick = { playlist?.let { deleteTarget = it } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Xóa danh sách") }
                }
            }
            if (videos.isEmpty()) {
                Text(
                    "Danh sách trống. Thêm video từ mục Lịch sử / Yêu thích / Xem sau, hoặc từ menu khi đang xem video.",
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(videos, key = { it.videoId }) { item ->
                        LibraryVideoCard(
                            item = item,
                            onOpen = { browserVm.openFromLibrary(item.url) },
                            onAnnounce = { browserVm.announce(it) },
                            actions = listOf(
                                "Lên" to { libraryVm.moveInPlaylist(selected, item.videoId, -1) },
                                "Xuống" to { libraryVm.moveInPlaylist(selected, item.videoId, 1) },
                                "Xóa" to { libraryVm.removeFromPlaylist(selected, item.videoId) }
                            )
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        TextInputDialog(
            title = "Tạo danh sách phát",
            initial = "",
            confirmLabel = "Tạo",
            onConfirm = { name -> libraryVm.createPlaylist(name); showCreate = false },
            onDismiss = { showCreate = false }
        )
    }
    renameTarget?.let { p ->
        TextInputDialog(
            title = "Đổi tên danh sách phát",
            initial = p.name,
            confirmLabel = "Lưu",
            onConfirm = { name -> libraryVm.renamePlaylist(p.id, name); renameTarget = null },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { p ->
        ConfirmDialog(
            title = "Xóa danh sách phát?",
            text = "Xóa danh sách phát \"" + p.name + "\"? Video trong danh sách không bị xóa khỏi lịch sử hay yêu thích.",
            confirmLabel = "Xóa",
            onConfirm = { libraryVm.deletePlaylist(p.id); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
    pickFor?.let { video -> PlaylistPickerForVideo(video, libraryVm, onDismiss = { pickFor = null }) }
}

@Composable
private fun ChannelsSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val channels by libraryVm.favoriteChannels.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Kênh yêu thích", style = MaterialTheme.typography.titleMedium) }
        if (channels.isEmpty()) item { Text("Chưa có kênh yêu thích. Khi đang xem video của một kênh, mở menu → Yêu thích kênh này.") }
        items(channels, key = { it.channelId }) { ch ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    TextButton(
                        onClick = { browserVm.openFromLibrary(ch.url.ifBlank { YouTubeJs.HOME_URL }) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    ) { Text(ch.name) }
                    Row {
                        TextButton(onClick = { libraryVm.removeChannel(ch.channelId) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Bỏ yêu thích") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksSection(libraryVm: LibraryViewModel, browserVm: BrowserViewModel) {
    val bookmarks by libraryVm.bookmarks.collectAsStateWithLifecycle()
    var renameTarget by remember { mutableStateOf<BookmarkView?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Đoạn đã đánh dấu", style = MaterialTheme.typography.titleMedium) }
        if (bookmarks.isEmpty()) {
            item { Text("Chưa có đoạn nào được đánh dấu. Khi đang xem video, mở menu → Đánh dấu đoạn này.") }
        }
        items(bookmarks, key = { it.id }) { b ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(b.label, style = MaterialTheme.typography.titleSmall)
                    Text(b.videoTitle, style = MaterialTheme.typography.bodySmall)
                    Text("Ở " + TimeFormat.clock(b.positionMs) + (if (b.note.isNotBlank()) " — " + b.note else ""), style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(
                            onClick = { browserVm.openFromLibrary("https://youtu.be/" + b.videoId + "?t=" + (b.positionMs / 1000) + "s") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Mở đoạn này") }
                        TextButton(
                            onClick = { browserVm.share("https://youtu.be/" + b.videoId + "?t=" + (b.positionMs / 1000) + "s") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Chia sẻ") }
                        TextButton(onClick = { renameTarget = b }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Đổi tên") }
                        TextButton(onClick = { libraryVm.deleteBookmark(b.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Xóa") }
                    }
                }
            }
        }
    }
    renameTarget?.let { b ->
        TextInputDialog(
            title = "Đổi tên dấu trang",
            initial = b.label,
            confirmLabel = "Lưu",
            onConfirm = { name -> libraryVm.renameBookmark(b.id, name); renameTarget = null },
            onDismiss = { renameTarget = null }
        )
    }
}

@Composable
private fun AccountSection(state: BrowserState, vm: BrowserViewModel, onOpenAppAccount: () -> Unit) {
    val status = when (state.signedIn) {
        true -> "Có vẻ bạn ĐANG đăng nhập YouTube trong ứng dụng."
        false -> "Có vẻ bạn CHƯA đăng nhập YouTube (chế độ khách)."
        else -> "Chưa kiểm tra trạng thái đăng nhập."
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Tài khoản", style = MaterialTheme.typography.titleMedium)
        Text("Tài khoản VietTube (ứng dụng)", style = MaterialTheme.typography.titleSmall)
        Text(
            "Đăng nhập bằng Google để có tài khoản VietTube riêng. Tài khoản này tách biệt với tài khoản YouTube " +
                "bên dưới; đăng xuất VietTube không đăng xuất YouTube."
        )
        Button(
            onClick = onOpenAppAccount,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) { Text("Mở Tài khoản VietTube (Google)") }
        Text(
            "Tài khoản VietTube dùng Credential Manager của Google Play Services. " +
                "Ứng dụng không nhận và không lưu mật khẩu Google."
        )
        Text("Tài khoản YouTube (trình duyệt WebView)", style = MaterialTheme.typography.titleSmall)
        Text("Trạng thái: " + status)
        Text("Đăng nhập YouTube mở trang đăng nhập chính thức của Google ngay trong trình duyệt của ứng dụng. Mật khẩu Google không bao giờ được ứng dụng lưu lại. Bạn vẫn dùng được toàn bộ thư viện cục bộ khi không đăng nhập.")
        Button(onClick = { vm.accountLogin() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Đăng nhập YouTube") }
        OutlinedButton(onClick = { vm.accountRegister() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Tạo tài khoản Google") }
        OutlinedButton(onClick = { vm.accountSwitch() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Chuyển đổi tài khoản") }
        OutlinedButton(onClick = { vm.accountManage() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Quản lý tài khoản Google") }
        OutlinedButton(onClick = { vm.accountLogout() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Đăng xuất YouTube") }
        OutlinedButton(onClick = { vm.checkSignIn() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Kiểm tra trạng thái đăng nhập") }
        OutlinedButton(onClick = { vm.clearCookies() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Xóa cookie và phiên đăng nhập trong ứng dụng") }
        TextButton(onClick = { vm.openExternal(YouTubeJs.LOGIN_URL) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Mở trang đăng nhập bằng trình duyệt hệ thống")
        }
        Text(
            "Lưu ý: Google có thể từ chối đăng nhập trong trình duyệt nhúng (báo \"trình duyệt này có thể không an toàn\"). Khi đó hãy thử nút mở bằng trình duyệt hệ thống. Đăng nhập trên trình duyệt ngoài KHÔNG tự động đăng nhập vào ứng dụng này — đó là giới hạn bảo mật của Google; ứng dụng không sao chép cookie, không trích xuất token đăng nhập."
        )
    }
}

@Composable
private fun BackupSection(libraryVm: LibraryViewModel) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) libraryVm.writeBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) libraryVm.prepareImport(uri)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Sao lưu và khôi phục", style = MaterialTheme.typography.titleMedium)
        Text("Xuất toàn bộ thư viện cục bộ ra một file JSON trên máy để chép sang điện thoại mới. Bao gồm: lịch sử xem, yêu thích, xem sau, danh sách phát, kênh yêu thích, vị trí video đang xem dở, đoạn đã đánh dấu và cài đặt.")
        Text("Tuyệt đối KHÔNG bao gồm: mật khẩu, cookie, token đăng nhập Google, khóa ký ứng dụng.")
        Button(
            onClick = {
                try {
                    exportLauncher.launch("VietTube_Backup_" + TimeFormat.dateStamp(System.currentTimeMillis()) + ".json")
                } catch (e: Exception) {
                    Toast.makeText(context, "Không mở được hộp thoại lưu file", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) { Text("Xuất bản sao lưu (JSON)") }
        OutlinedButton(
            onClick = {
                try {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                } catch (e: Exception) {
                    Toast.makeText(context, "Không mở được hộp thoại chọn file", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) { Text("Nhập bản sao lưu (JSON)") }
        Text("Khi nhập, dữ liệu được hợp nhất với thư viện hiện tại (không xóa dữ liệu đang có, loại bỏ trùng lặp).")
    }
}

@Composable
private fun LibrarySettingsSection(libraryVm: LibraryViewModel, browserState: BrowserState, browserVm: BrowserViewModel) {
    val s by libraryVm.settings.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Cài đặt thư viện", style = MaterialTheme.typography.titleMedium)
        LibrarySwitch("Ghi nhớ tiến trình xem", s.rememberProgress) { libraryVm.setRememberProgress(it) }
        Text("Khi mở lại video đang xem dở:", style = MaterialTheme.typography.bodyMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ask" to "Luôn hỏi", "auto" to "Tự động tiếp tục", "never" to "Không tiếp tục").forEach { (v, label) ->
                FilterChip(
                    selected = s.resumeMode == v,
                    onClick = { libraryVm.setResumeMode(v) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Text("Lùi lại khi tiếp tục: " + s.rewindSeconds + " giây", style = MaterialTheme.typography.bodyMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 3, 5, 10).forEach { sec ->
                FilterChip(
                    selected = s.rewindSeconds == sec,
                    onClick = { libraryVm.setRewindSeconds(sec) },
                    label = { Text(sec.toString() + " giây") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        LibrarySwitch("Tự động mở video gần nhất khi khởi động", s.autoOpenLast) { libraryVm.setAutoOpenLast(it) }
        LibrarySwitch("Tạm dừng lưu lịch sử", s.pauseHistory) { libraryVm.setPauseHistory(it) }
        Text("Thời gian lưu lịch sử:", style = MaterialTheme.typography.bodyMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90, 365, 0).forEach { d ->
                FilterChip(
                    selected = s.historyRetentionDays == d,
                    onClick = { libraryVm.setHistoryRetentionDays(d) },
                    label = { Text(if (d == 0) "Không giới hạn" else d.toString() + " ngày") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        LibrarySwitch("Chế độ riêng tư thư viện (không lưu lịch sử, tiến trình mới)", browserState.privateMode) {
            browserVm.setPrivateMode(it)
        }
        LibrarySwitch("Thông báo bằng giọng nói qua TalkBack", s.announce) { libraryVm.setAnnounce(it) }
    }
}

// ---------------------------------------------------------------------------
// Thành phần dùng chung
// ---------------------------------------------------------------------------

@Composable
private fun LibrarySwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LibraryVideoCard(
    item: LibraryVideo,
    onOpen: () -> Unit,
    onAnnounce: (String) -> Unit,
    actions: List<Pair<String, () -> Unit>>
) {
    val remaining = if (item.durationMs > item.positionMs) item.durationMs - item.positionMs else 0L
    val spoken = buildSpoken(item)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Mở video", onClick = onOpen)
                    .semantics { contentDescription = spoken }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(112.dp)
                        .height(63.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title.ifBlank { "Video YouTube" }, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    if (item.channelName.isNotBlank()) {
                        Text(item.channelName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    if (item.durationMs > 0) {
                        Text("Thời lượng " + TimeFormat.clock(item.durationMs), style = MaterialTheme.typography.bodySmall)
                    }
                    if (item.positionMs > 0 && item.completed == 0) {
                        Text(
                            "Đã xem " + item.percent + "% · còn " + TimeFormat.spoken(remaining),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (item.completed != 0) {
                        Text("Đã xem hoàn thành", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (item.positionMs > 0 && item.durationMs > 0) {
                LinearProgressIndicator(
                    progress = { item.percent.coerceIn(0, 100) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )
            }
            if (actions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp)
                ) {
                    actions.forEach { (label, action) ->
                        TextButton(onClick = action, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
                    }
                    TextButton(
                        onClick = { onAnnounce(if (remaining > 0) "Thời gian còn lại " + TimeFormat.spoken(remaining) else "Video đã xem hết") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Đọc thời gian còn lại") }
                }
            }
        }
    }
}

private fun buildSpoken(item: LibraryVideo): String {
    val sb = StringBuilder()
    sb.append(item.title.ifBlank { "Video YouTube" }).append(". ")
    if (item.channelName.isNotBlank()) sb.append("Kênh ").append(item.channelName).append(". ")
    if (item.durationMs > 0) sb.append("Thời lượng ").append(TimeFormat.spoken(item.durationMs)).append(". ")
    val pos = item.positionMs
    if (item.completed != 0) {
        sb.append("Đã xem hoàn thành. ")
    } else if (pos > 0) {
        sb.append("Đã xem ").append(TimeFormat.spoken(pos)).append(". ")
        if (item.durationMs > pos) {
            sb.append("Còn lại ").append(TimeFormat.spoken(item.durationMs - pos)).append(". ")
        }
        sb.append("Đã xem ").append(item.percent).append(" phần trăm. ")
    }
    sb.append("Nhấn đúp để mở.")
    return sb.toString()
}

@Composable
private fun PlaylistPickerForVideo(video: LibraryVideo, libraryVm: LibraryViewModel, onDismiss: () -> Unit) {
    val playlists by libraryVm.playlists.collectAsStateWithLifecycle()
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm vào danh sách phát") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(video.title, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                if (playlists.isEmpty()) Text("Chưa có danh sách phát nào. Tạo ở ô bên dưới.")
                playlists.forEach { p ->
                    TextButton(
                        onClick = { libraryVm.addToPlaylist(video.toEntity(), p.id); onDismiss() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) { Text(p.name) }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Tạo danh sách mới") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val n = newName.trim()
                        if (n.isNotEmpty()) {
                            libraryVm.createPlaylistAndAdd(n, video.toEntity())
                            onDismiss()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Tạo và thêm") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Tên") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val t = text.trim()
                    if (t.isNotEmpty()) onConfirm(t)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hủy") } }
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hủy") } }
    )
}

@Composable
private fun ImportPreviewDialog(preview: BackupPreview, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Nhập bản sao lưu") },
        text = {
            Text(
                "File hợp lệ. Nội dung: " + preview.videos + " video, " + preview.history + " lịch sử, " +
                    preview.progress + " tiến trình, " + preview.favorites + " yêu thích, " +
                    preview.watchLater + " xem sau, " + preview.playlists + " danh sách phát, " +
                    preview.channels + " kênh, " + preview.bookmarks + " đoạn đánh dấu, " +
                    preview.settings + " cài đặt.\n\nDữ liệu sẽ được HỢP NHẤT vào thư viện hiện tại, không xóa dữ liệu cũ, loại bỏ trùng lặp."
            )
        },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text("Nhập") } },
        dismissButton = { TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hủy") } }
    )
}

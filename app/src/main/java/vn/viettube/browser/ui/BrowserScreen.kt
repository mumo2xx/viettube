package vn.viettube.browser.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.viettube.browser.data.library.toEntity
import vn.viettube.browser.engine.WebViewEngine
import vn.viettube.browser.util.TimeFormat
import vn.viettube.browser.vm.BrowserState
import vn.viettube.browser.vm.BrowserViewModel
import vn.viettube.browser.vm.AuthViewModel
import vn.viettube.browser.vm.LibraryViewModel
import vn.viettube.browser.vm.ResumePrompt

@Composable
fun BrowserScreen(vm: BrowserViewModel, engine: WebViewEngine) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val libraryVm: LibraryViewModel = viewModel()
    val authVm: AuthViewModel = viewModel()
    val authState by authVm.state.collectAsStateWithLifecycle()

    BackHandler(enabled = true) {
        when {
            authState.route != null -> if (!authState.signingIn) authVm.close()
            state.isFullscreen -> vm.exitFullscreen()
            state.resumePrompt != null -> vm.resumeDismiss()
            state.showLibrary -> vm.showLibrary(false)
            state.showSettings || state.showSleepTimer || state.showSearchDialog || state.showBookmarks ||
                state.showDiag || state.showTimestampDialog || state.showPlaylistPicker -> vm.closeDialogs()
            else -> if (!vm.goBack()) (context as? Activity)?.finish()
        }
    }

    LaunchedEffect(state.snackbar) {
        val msg = state.snackbar
        if (msg != null) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(state.announcement) {
        val msg = state.announcement
        if (msg != null) {
            try {
                engine.webView.announceForAccessibility(msg)
            } catch (_: Exception) {
            }
            vm.clearAnnouncement()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AndroidView(factory = { engine.webView }, modifier = Modifier.fillMaxSize())

        if (state.isLoading && state.progress < 100) {
            LinearProgressIndicator(
                progress = { state.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            )
        }

        state.recoveryMessage?.let { msg ->
            RecoveryBanner(
                message = msg,
                onRetry = { vm.retryRecovery() },
                onDismiss = { vm.dismissRecovery() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 24.dp)
            )
        }

        if (!state.pipMode) {
            Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                if (state.accessibilityMode) {
                    AccessibilityPanel(vm = vm, onOpenAccount = { authVm.openAccount() })
                }
                if (state.toolbarVisible) {
                    BottomToolbar(state = state, vm = vm, onOpenAccount = { authVm.openAccount() })
                }
            }
        }

        if (state.showSettings) SettingsDialog(state, vm)
        if (state.showSleepTimer) SleepTimerDialog(state, vm)
        if (state.showSearchDialog) SearchDialog(vm)
        if (state.showBookmarks) BookmarksDialog(state, vm)
        if (state.showDiag) DiagDialog(state, vm)
        state.resumePrompt?.let { prompt -> ResumeDialog(prompt, vm) }
        if (state.showTimestampDialog) TimestampDialog(state, vm, libraryVm)
        if (state.showPlaylistPicker) PlaylistPickerDialog(state, vm, libraryVm)
        if (state.showLibrary && !state.pipMode) {
            LibraryScreen(
                browserVm = vm,
                libraryVm = libraryVm,
                browserState = state,
                onClose = { vm.showLibrary(false) },
                onOpenAppAccount = { authVm.openAccount() }
            )
        }
        if (authState.route != null && !state.pipMode) {
            AppAccountScreen(authVm = authVm, onClose = { authVm.close() })
        }
    }
}

@Composable
private fun BottomToolbar(state: BrowserState, vm: BrowserViewModel, onOpenAccount: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ToolbarButton(Icons.Filled.Home, "Trang chủ", enabled = true) { vm.loadHome() }
            ToolbarButton(Icons.Filled.ArrowBack, "Quay lại", enabled = state.canGoBack) { vm.goBack() }
            ToolbarButton(Icons.Filled.ArrowForward, "Tiến lên", enabled = state.canGoForward) { vm.goForward() }
            ToolbarButton(Icons.Filled.Refresh, "Tải lại", enabled = true) { vm.reload() }
            Box {
                ToolbarButton(Icons.Filled.Menu, "Trình đơn", enabled = true) { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Trang chủ") }, onClick = { menuOpen = false; vm.loadHome() })
                    DropdownMenuItem(text = { Text("Tìm kiếm") }, onClick = { menuOpen = false; vm.showSearchDialog(true) })
                    DropdownMenuItem(text = { Text("Thư viện") }, onClick = { menuOpen = false; vm.showLibrary(true) })
                    DropdownMenuItem(text = { Text("Tài khoản VietTube") }, onClick = { menuOpen = false; onOpenAccount() })
                    DropdownMenuItem(
                        text = { Text(if (state.isFavorite) "Xóa khỏi yêu thích" else "Thêm vào yêu thích") },
                        onClick = { menuOpen = false; vm.toggleFavorite() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.isWatchLater) "Xóa khỏi xem sau" else "Thêm vào xem sau") },
                        onClick = { menuOpen = false; vm.toggleWatchLater() }
                    )
                    DropdownMenuItem(text = { Text("Thêm vào danh sách phát") }, onClick = { menuOpen = false; vm.openPlaylistPicker() })
                    DropdownMenuItem(text = { Text("Đánh dấu đoạn này") }, onClick = { menuOpen = false; vm.openTimestampDialog() })
                    DropdownMenuItem(text = { Text("Yêu thích kênh này") }, onClick = { menuOpen = false; vm.favoriteCurrentChannel() })
                    DropdownMenuItem(text = { Text("Chia sẻ kèm thời điểm hiện tại") }, onClick = { menuOpen = false; vm.shareWithTimestamp() })
                    DropdownMenuItem(text = { Text("Cài đặt") }, onClick = { menuOpen = false; vm.showSettings(true) })
                    DropdownMenuItem(text = { Text("Hẹn giờ tắt") }, onClick = { menuOpen = false; vm.showSleepTimer(true) })
                    DropdownMenuItem(text = { Text("Đánh dấu yêu thích") }, onClick = { menuOpen = false; vm.showBookmarks(true) })
                    DropdownMenuItem(
                        text = { Text(if (state.accessibilityMode) "Tắt chế độ khả dụng" else "Bật chế độ khả dụng") },
                        onClick = { menuOpen = false; vm.setAccessibilityMode(!state.accessibilityMode) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.desktopMode) "Chế độ di động" else "Chế độ máy tính") },
                        onClick = { menuOpen = false; vm.setDesktopMode(!state.desktopMode) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.toolbarVisible) "Ẩn thanh công cụ" else "Hiện thanh công cụ") },
                        onClick = { menuOpen = false; vm.setToolbarVisible(!state.toolbarVisible) }
                    )
                    DropdownMenuItem(text = { Text("Thu nhỏ cửa sổ (PiP)") }, onClick = { menuOpen = false; vm.requestPip() })
                    DropdownMenuItem(text = { Text("Chia sẻ liên kết") }, onClick = { menuOpen = false; vm.shareCurrent() })
                    DropdownMenuItem(text = { Text("Đánh dấu trang này") }, onClick = { menuOpen = false; vm.addBookmark() })
                }
            }
        }
    }
}

@Composable
private fun ToolbarButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(56.dp)) {
        Icon(imageVector = icon, contentDescription = label)
    }
}

@Composable
private fun AccessibilityPanel(vm: BrowserViewModel, onOpenAccount: () -> Unit) {
    val controls: List<Pair<String, () -> Unit>> = listOf(
        "Trang chủ" to { vm.loadHome() },
        "Tìm kiếm" to { vm.showSearchDialog(true) },
        "Quay lại" to { vm.goBack() },
        "Phát hoặc tạm dừng" to { vm.togglePlayPause() },
        "Video tiếp theo" to { vm.mediaNext() },
        "Video trước" to { vm.mediaPrev() },
        "Tua tiến 10 giây" to { vm.seekBy(10) },
        "Tua lùi 10 giây" to { vm.seekBy(-10) },
        "Toàn màn hình" to { vm.toggleFullscreenJs() },
        "Hẹn giờ tắt" to { vm.showSleepTimer(true) },
        "Cài đặt" to { vm.showSettings(true) },
        "Thư viện" to { vm.showLibrary(true) },
        "Tài khoản VietTube" to onOpenAccount
    )
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            controls.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { pair ->
                        Button(
                            onClick = pair.second,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text(pair.first, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(state: BrowserState, vm: BrowserViewModel) {
    AlertDialog(
        onDismissRequest = { vm.closeDialogs() },
        title = { Text("Cài đặt") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SettingSwitch("Giao diện tối", state.themeMode == "dark") { vm.setThemeMode(if (it) "dark" else "light") }
                SettingSwitch("Chế độ khả dụng", state.accessibilityMode) { vm.setAccessibilityMode(it) }
                SettingSwitch("Chế độ máy tính", state.desktopMode) { vm.setDesktopMode(it) }
                SettingSwitch("Duyệt ẩn danh", state.privateMode) { vm.setPrivateMode(it) }
                SettingSwitch("Bộ lọc quảng cáo (thử nghiệm)", state.contentFilter) { vm.setContentFilter(it) }
                SettingSwitch("Hiện thanh công cụ", state.toolbarVisible) { vm.setToolbarVisible(it) }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { vm.clearHistory() }) { Text("Xóa lịch sử") }
                TextButton(onClick = { vm.clearCookies() }) { Text("Xóa cookie") }
                TextButton(onClick = { vm.clearCache() }) { Text("Xóa bộ nhớ đệm") }
                Spacer(Modifier.height(8.dp))
                SettingSwitch("Bật nhật ký chẩn đoán", state.diagEnabled) { vm.setDiagEnabled(it) }
                TextButton(onClick = { vm.showSettings(false); vm.showDiag(true) }) { Text("Chẩn đoán lỗi") }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeDialogs() }) { Text("Đóng") } }
    )
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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
private fun SleepTimerDialog(state: BrowserState, vm: BrowserViewModel) {
    var custom by remember { mutableStateOf("") }
    val options = listOf(5, 10, 15, 30, 45, 60, 90, 120)
    AlertDialog(
        onDismissRequest = { vm.closeDialogs() },
        title = { Text("Hẹn giờ tắt") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val remaining = state.sleepRemainingMinutes
                Text(if (remaining != null) "Còn " + remaining + " phút" else "Chưa bật hẹn giờ")
                Spacer(Modifier.height(8.dp))
                options.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { m ->
                            OutlinedButton(
                                onClick = { vm.startSleepTimer(m) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                Text(m.toString())
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = custom,
                    onValueChange = { text -> custom = text.filter { c -> c.isDigit() } },
                    label = { Text("Số phút tùy chỉnh") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row {
                    TextButton(onClick = {
                        val v = custom.toIntOrNull()
                        if (v != null && v > 0) vm.startSleepTimer(v)
                    }) { Text("Bắt đầu") }
                    TextButton(onClick = { vm.cancelSleepTimer() }) { Text("Hủy hẹn giờ") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeDialogs() }) { Text("Đóng") } }
    )
}

@Composable
private fun SearchDialog(vm: BrowserViewModel) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { vm.closeDialogs() },
        title = { Text("Tìm kiếm YouTube") },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Từ khóa") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { vm.search(query); vm.closeDialogs() }) { Text("Tìm") }
        },
        dismissButton = { TextButton(onClick = { vm.closeDialogs() }) { Text("Hủy") } }
    )
}

@Composable
private fun BookmarksDialog(state: BrowserState, vm: BrowserViewModel) {
    AlertDialog(
        onDismissRequest = { vm.closeDialogs() },
        title = { Text("Đánh dấu yêu thích") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = { vm.addBookmark() }) { Text("Đánh dấu trang hiện tại") }
                if (state.bookmarks.isEmpty()) {
                    Text("Chưa có trang nào được đánh dấu.")
                } else {
                    state.bookmarks.forEach { b ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { vm.openBookmark(b) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(b.title, maxLines = 2)
                            }
                            TextButton(onClick = { vm.removeBookmark(b.url) }) { Text("Xóa") }
                        }
                    }
                }
                if (state.history.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Lịch sử gần đây")
                    state.history.take(20).forEach { h ->
                        TextButton(
                            onClick = { vm.navigate(h.url); vm.closeDialogs() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(h.title, maxLines = 2)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeDialogs() }) { Text("Đóng") } }
    )
}

@Composable
private fun DiagDialog(state: BrowserState, vm: BrowserViewModel) {
    AlertDialog(
        onDismissRequest = { vm.showDiag(false) },
        title = { Text("Chẩn đoán lỗi") },
        text = {
            Column {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = state.diagText.ifEmpty { "Chưa có nhật ký." },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    TextButton(onClick = { vm.exportDiag() }) { Text("Xuất nhật ký lỗi") }
                    TextButton(onClick = { vm.clearDiag() }) { Text("Xóa nhật ký lỗi") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.showDiag(false) }) { Text("Đóng") } }
    )
}

@Composable
private fun ResumeDialog(prompt: ResumePrompt, vm: BrowserViewModel) {
    AlertDialog(
        onDismissRequest = { vm.resumeDismiss() },
        title = { Text("Tiếp tục xem?") },
        text = {
            Column {
                if (prompt.title.isNotBlank()) {
                    Text(prompt.title, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                }
                Text("Bạn đã xem video này đến " + TimeFormat.spoken(prompt.positionMs) + ".")
                Text("Bạn có muốn tiếp tục xem không?")
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { vm.resumeRestart() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Xem lại từ đầu") }
                TextButton(onClick = { vm.resumeAlwaysAuto() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Luôn tự động tiếp tục") }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.resumeContinue() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Tiếp tục xem") }
        },
        dismissButton = {
            TextButton(onClick = { vm.resumeDismiss() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hủy") }
        }
    )
}

@Composable
private fun TimestampDialog(state: BrowserState, vm: BrowserViewModel, libraryVm: LibraryViewModel) {
    var label by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val pos = state.timestampPositionMs
    val cv = state.currentVideo
    AlertDialog(
        onDismissRequest = { vm.closeTimestampDialog() },
        title = { Text("Đánh dấu đoạn video") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Thời điểm: " + TimeFormat.clock(pos))
                if (cv != null) Text(cv.title, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Tên dấu trang") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val c = cv
                    if (c != null) {
                        val name = label.trim().ifBlank { "Đoạn " + TimeFormat.clock(pos) }
                        libraryVm.addBookmark(c.toEntity(), name, note.trim(), pos)
                        vm.announce("Đã đánh dấu đoạn " + TimeFormat.clock(pos))
                    }
                    vm.closeTimestampDialog()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeTimestampDialog() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hủy") }
        }
    )
}

@Composable
private fun PlaylistPickerDialog(state: BrowserState, vm: BrowserViewModel, libraryVm: LibraryViewModel) {
    val playlists by libraryVm.playlists.collectAsStateWithLifecycle()
    var newName by remember { mutableStateOf("") }
    val cv = state.currentVideo
    AlertDialog(
        onDismissRequest = { vm.closePlaylistPicker() },
        title = { Text("Thêm vào danh sách phát") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (cv == null) {
                    Text("Chưa nhận diện được video đang phát.")
                } else {
                    Text(cv.title, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                if (playlists.isEmpty()) Text("Chưa có danh sách phát nào. Tạo ở ô bên dưới.")
                playlists.forEach { p ->
                    TextButton(
                        onClick = {
                            val c = cv
                            if (c != null) {
                                libraryVm.addToPlaylist(c.toEntity(), p.id)
                                vm.announce("Đã thêm vào danh sách phát " + p.name)
                            }
                            vm.closePlaylistPicker()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) { Text(p.name) }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Tạo danh sách phát mới") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val n = newName.trim()
                        val c = cv
                        if (n.isNotEmpty() && c != null) {
                            libraryVm.createPlaylistAndAdd(n, c.toEntity())
                            vm.announce("Đã tạo danh sách phát " + n + " và thêm video")
                            vm.closePlaylistPicker()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Tạo và thêm") }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closePlaylistPicker() }) { Text("Đóng") } }
    )
}

@Composable
private fun RecoveryBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onRetry) { Text("Thử lại") }
                TextButton(onClick = onDismiss) { Text("Đóng") }
            }
        }
    }
}

package vn.viettube.browser.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import vn.viettube.browser.BuildConfig
import vn.viettube.browser.R
import vn.viettube.browser.auth.AuthFailure
import vn.viettube.browser.auth.AuthUser
import vn.viettube.browser.util.TimeFormat
import vn.viettube.browser.vm.AuthDestination
import vn.viettube.browser.vm.AuthStatus
import vn.viettube.browser.vm.AuthUiState
import vn.viettube.browser.vm.AuthViewModel

/**
 * Trang Tài khoản VietTube (yêu cầu đăng nhập) + màn hình đăng nhập Google.
 * Tài khoản này độc lập với đăng nhập YouTube trong WebView.
 */
@Composable
fun AppAccountScreen(authVm: AuthViewModel, onClose: () -> Unit) {
    val state by authVm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()

    BackHandler {
        if (!state.signingIn) authVm.close()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val user = state.user
        if (state.status == AuthStatus.SIGNED_IN && user != null) {
            AccountContent(
                state = state,
                user = user,
                onSignOut = { authVm.signOut() },
                onClose = onClose
            )
        } else {
            SignInContent(
                state = state,
                configured = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(),
                onSignIn = { activity?.let { authVm.signIn(it) } },
                onClose = onClose
            )
        }
    }
}

@Composable
private fun SignInContent(
    state: AuthUiState,
    configured: Boolean,
    onSignIn: () -> Unit,
    onClose: () -> Unit
) {
    val loadingSession = state.status == AuthStatus.LOADING
    Column(modifier = Modifier.fillMaxSize()) {
        AccountTopBar(title = "Đăng nhập VietTube", onClose = onClose, closeEnabled = !state.signingIn)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                Icons.Filled.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(88.dp)
            )
            Text(
                "Đăng nhập bằng Google",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                "Dùng tài khoản Google để đăng nhập vào VietTube. Đây là tài khoản riêng của ứng dụng, " +
                    "không phải đăng nhập YouTube trong trình duyệt.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            if (state.pendingDestination == AuthDestination.ACCOUNT) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "Trang Tài khoản VietTube cần đăng nhập. Sau khi đăng nhập xong, ứng dụng sẽ quay lại trang đó.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (loadingSession) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Đang kiểm tra phiên đăng nhập…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!configured) {
                AuthErrorCard(AuthFailure.NOT_CONFIGURED)
            } else {
                state.error?.let { AuthErrorCard(it) }
            }
            GoogleSignInButton(
                enabled = configured && state.status != AuthStatus.LOADING && !state.signingIn,
                loading = state.signingIn,
                onClick = onSignIn
            )
            Text(
                "Ứng dụng chỉ nhận tên, ảnh đại diện, email đã được Google xác minh và mã tài khoản Google (sub). " +
                    "Ứng dụng không nhận mật khẩu và không có quyền truy cập Gmail, Drive hay YouTube API. " +
                    "Đăng nhập hoặc đăng xuất VietTube không thay đổi đăng nhập YouTube trong trình duyệt.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "ID token chỉ dùng một lần để xác minh rồi bị bỏ; ứng dụng không lưu ID token. " +
                    "Phiên đăng nhập cục bộ được lưu trên thiết bị tối đa 30 ngày.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.heightIn(min = 8.dp))
        }
    }
}

@Composable
private fun AccountContent(
    state: AuthUiState,
    user: AuthUser,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    val displayName = user.name.ifBlank { user.email.substringBefore('@') }

    Column(modifier = Modifier.fillMaxSize()) {
        AccountTopBar(title = "Tài khoản VietTube", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (user.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = user.avatarUrl,
                        contentDescription = "Ảnh đại diện của " + displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Text(
                displayName,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(user.email, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(
                "Email đã được Google xác minh",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (user.createdAt > 0L) {
                Text(
                    "Thành viên từ " + TimeFormat.dateStamp(user.createdAt),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "Đây là tài khoản VietTube (đăng nhập bằng Google), tách biệt với tài khoản YouTube trong trình duyệt. " +
                        "Đăng xuất ở đây sẽ không đăng xuất YouTube và không xoá thư viện cục bộ.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            state.error?.let { AuthErrorCard(it) }
            OutlinedButton(
                onClick = { confirmSignOut = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) { Text("Đăng xuất khỏi VietTube") }
            TextButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Đóng") }
            Spacer(modifier = Modifier.heightIn(min = 8.dp))
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Đăng xuất khỏi VietTube?") },
            text = {
                Text(
                    "Phiên đăng nhập VietTube trên thiết bị sẽ bị xoá. Bạn vẫn đăng nhập YouTube trong trình duyệt " +
                        "và thư viện cục bộ vẫn còn nguyên."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Đăng xuất") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmSignOut = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun AccountTopBar(title: String, onClose: () -> Unit, closeEnabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.AccountCircle, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        TextButton(
            onClick = onClose,
            enabled = closeEnabled,
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text("Đóng") }
    }
}

@Composable
private fun GoogleSignInButton(
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFFDADCE0)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF1F1F1F),
            disabledContainerColor = Color(0xFFF1F3F4),
            disabledContentColor = Color(0xFF5F6368)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF4285F4)
            )
        } else {
            Icon(
                painterResource(R.drawable.ic_google_g),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            if (loading) "Đang đăng nhập…" else "Đăng nhập bằng Google",
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AuthErrorCard(failure: AuthFailure) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Text(
            authFailureMessage(failure),
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

internal fun authFailureMessage(failure: AuthFailure): String = when (failure) {
    AuthFailure.NOT_CONFIGURED ->
        "Bản cài này chưa cấu hình GOOGLE_WEB_CLIENT_ID nên chưa thể đăng nhập bằng Google. " +
            "Xem hướng dẫn trong README.md để thêm Web client ID."
    AuthFailure.CANCELLED -> "Bạn đã hủy đăng nhập."
    AuthFailure.NO_CREDENTIAL ->
        "Không tìm thấy tài khoản Google phù hợp trên thiết bị. Hãy thêm tài khoản Google trong Cài đặt Android rồi thử lại."
    AuthFailure.PROVIDER_UNAVAILABLE ->
        "Không thể dùng Google Play Services để đăng nhập. Hãy cập nhật Google Play Services rồi thử lại."
    AuthFailure.INTERRUPTED -> "Quá trình đăng nhập bị gián đoạn. Vui lòng thử lại."
    AuthFailure.NETWORK_ERROR ->
        "Không thể kết nối tới Google để xác minh đăng nhập. Hãy kiểm tra mạng rồi thử lại."
    AuthFailure.TOKEN_INVALID ->
        "Không xác minh được phản hồi đăng nhập từ Google. Vui lòng thử lại."
    AuthFailure.EMAIL_UNVERIFIED ->
        "Email của tài khoản Google này chưa được xác minh nên không thể đăng nhập."
    AuthFailure.EMAIL_CONFLICT ->
        "Email này đã gắn với một tài khoản Google khác trong ứng dụng. Hãy đăng nhập bằng tài khoản đã dùng trước đó."
    AuthFailure.SESSION_EXPIRED -> "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
    AuthFailure.TOO_MANY_ATTEMPTS -> "Quá nhiều lần thử đăng nhập. Vui lòng đợi khoảng 30 giây rồi thử lại."
    AuthFailure.STORAGE_ERROR ->
        "Không lưu được tài khoản trên thiết bị. Vui lòng kiểm tra dung lượng và thử lại."
    AuthFailure.UNKNOWN -> "Đăng nhập không thành công. Vui lòng thử lại."
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val base = current.baseContext
        if (base === current) break
        current = base
    }
    return current as? Activity
}

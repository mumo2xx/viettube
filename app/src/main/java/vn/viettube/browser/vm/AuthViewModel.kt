package vn.viettube.browser.vm

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.viettube.browser.BuildConfig
import vn.viettube.browser.VietTubeApp
import vn.viettube.browser.auth.AuthFailure
import vn.viettube.browser.auth.AuthSession
import vn.viettube.browser.auth.AuthUser
import vn.viettube.browser.auth.CredentialManagerGoogleIdTokenSource
import vn.viettube.browser.auth.SessionRestoreResult
import vn.viettube.browser.auth.SignInResult
import vn.viettube.browser.diag.Diagnostics

enum class AuthStatus { LOADING, SIGNED_OUT, SIGNED_IN }

/** Đích đến sau khi đăng nhập xong (hiện chỉ có trang Tài khoản VietTube). */
enum class AuthDestination { ACCOUNT }

enum class AuthRoute { SIGN_IN, ACCOUNT }

data class AuthUiState(
    val status: AuthStatus = AuthStatus.LOADING,
    val user: AuthUser? = null,
    val signingIn: Boolean = false,
    val error: AuthFailure? = null,
    val route: AuthRoute? = null,
    val pendingDestination: AuthDestination? = null
)

/**
 * Quản lý luồng đăng nhập cấp ứng dụng + điều hướng có bảo vệ:
 * mở trang Tài khoản khi chưa đăng nhập → chuyển sang màn hình đăng nhập,
 * đăng nhập xong quay lại đúng trang Tài khoản (pendingDestination).
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VietTubeApp
    private val repo = app.authRepo
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repo.session
                .catch { e ->
                    Diagnostics.log("AUTH", "session-flow-error " + e.javaClass.simpleName)
                    _state.update { it.copy(status = AuthStatus.SIGNED_OUT, user = null) }
                }
                .collect { session -> onSession(session) }
        }
    }

    private suspend fun onSession(session: AuthSession?) {
        when (val result = repo.restoreSession(session)) {
            is SessionRestoreResult.Valid -> _state.update { s ->
                s.copy(
                    status = AuthStatus.SIGNED_IN,
                    user = result.user,
                    signingIn = false,
                    error = null,
                    route = if (s.route == AuthRoute.SIGN_IN) AuthRoute.ACCOUNT else s.route,
                    pendingDestination = null
                )
            }
            SessionRestoreResult.SignedOut, SessionRestoreResult.Expired -> _state.update { s ->
                val wasProtected = s.route == AuthRoute.ACCOUNT
                s.copy(
                    status = AuthStatus.SIGNED_OUT,
                    user = null,
                    signingIn = false,
                    route = if (wasProtected) AuthRoute.SIGN_IN else s.route,
                    pendingDestination = if (wasProtected) AuthDestination.ACCOUNT else s.pendingDestination,
                    error = if (result == SessionRestoreResult.Expired) AuthFailure.SESSION_EXPIRED else s.error
                )
            }
        }
    }

    /** Mở trang Tài khoản (có bảo vệ). Chưa đăng nhập thì chuyển tới màn hình đăng nhập và ghi nhớ đích quay lại. */
    fun openAccount() {
        _state.update { s ->
            when (s.status) {
                AuthStatus.SIGNED_IN -> s.copy(route = AuthRoute.ACCOUNT, pendingDestination = null)
                AuthStatus.SIGNED_OUT, AuthStatus.LOADING -> s.copy(
                    route = AuthRoute.SIGN_IN,
                    pendingDestination = AuthDestination.ACCOUNT
                )
            }
        }
    }

    fun close() {
        _state.update { it.copy(route = null, pendingDestination = null, error = null) }
    }

    fun signIn(activity: Activity) {
        val current = _state.value
        if (current.signingIn || current.status == AuthStatus.SIGNED_IN) return
        _state.update { it.copy(signingIn = true, error = null) }
        Diagnostics.log("AUTH", "sign-in-start")
        val source = CredentialManagerGoogleIdTokenSource(activity, BuildConfig.GOOGLE_WEB_CLIENT_ID)
        viewModelScope.launch {
            when (val result = repo.signIn(source)) {
                is SignInResult.Success -> {
                    Diagnostics.log("AUTH", "sign-in-success")
                    _state.update { s ->
                        s.copy(
                            status = AuthStatus.SIGNED_IN,
                            user = result.user,
                            signingIn = false,
                            error = null,
                            route = AuthRoute.ACCOUNT,
                            pendingDestination = null
                        )
                    }
                }
                is SignInResult.Failure -> {
                    Diagnostics.log("AUTH", "sign-in-failure " + result.reason.name)
                    _state.update { it.copy(signingIn = false, error = result.reason) }
                }
            }
        }
    }

    /**
     * Xoá phiên cục bộ trước, rồi mới xoá trạng thái Credential Manager. Không đụng cookie
     * YouTube trong WebView: đăng xuất VietTube không đăng xuất YouTube.
     */
    fun signOut() {
        if (_state.value.signingIn) return
        viewModelScope.launch {
            val localCleared = try {
                repo.signOut()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Diagnostics.log("AUTH", "sign-out-local-error " + e.javaClass.simpleName)
                false
            }
            if (!localCleared) {
                _state.update { it.copy(error = AuthFailure.STORAGE_ERROR) }
                return@launch
            }
            CredentialManagerGoogleIdTokenSource(
                getApplication<Application>(),
                BuildConfig.GOOGLE_WEB_CLIENT_ID
            ).clearCredentialState()
            Diagnostics.log("AUTH", "sign-out")
            _state.update { s ->
                val protectedPage = s.route == AuthRoute.ACCOUNT
                s.copy(
                    status = AuthStatus.SIGNED_OUT,
                    user = null,
                    signingIn = false,
                    route = if (protectedPage) AuthRoute.SIGN_IN else s.route,
                    pendingDestination = if (protectedPage) AuthDestination.ACCOUNT else s.pendingDestination,
                    error = null
                )
            }
        }
    }
}

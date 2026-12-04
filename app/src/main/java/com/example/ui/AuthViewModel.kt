package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.ApiCallOutcome
import com.example.network.ConfirmOtpResponse
import com.example.network.HttpInspectorEntry
import com.example.network.MuseApiErrorDetail
import com.example.network.MuseAuthRepository
import com.example.network.PostLoginCallResult
import com.example.network.SendOtpResponse
import com.example.network.StoredCookie
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class InitPhase {
  IDLE,
  INITIALIZING,
  READY,
  NO_CSRF,
  FAILED,
}

enum class AuthStage {
  EMAIL,
  OTP,
  OIDC,
  DASHBOARD,
}

sealed interface AuthNavEvent {
  data object ToEmail : AuthNavEvent

  data class ToOtp(val email: String) : AuthNavEvent

  data object ToDashboard : AuthNavEvent
}

data class AuthUiState(
  val initPhase: InitPhase = InitPhase.IDLE,
  val activeStage: AuthStage = AuthStage.EMAIL,
  val waterfallId: String = "",
  val csrfToken: String? = null,
  val email: String = "",
  val region: String = "US",
  val otpCode: String = "",
  val rememberDevice: Boolean = true,
  val sendOtpResponse: SendOtpResponse? = null,
  val confirmOtpResponse: ConfirmOtpResponse? = null,
  val frlAccountId: String? = null,
  val oidcFinalUrl: String? = null,
  val oidcFinalStatusCode: Int? = null,
  val postLoginResults: List<PostLoginCallResult> = emptyList(),
  val isLoading: Boolean = false,
  val loadingLabel: String? = null,
  val activeError: MuseApiErrorDetail? = null,
  val hasRestoredSession: Boolean = false,
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = MuseAuthRepository(application)

  val cookies: StateFlow<List<StoredCookie>> = repository.cookiesFlow
  val inspectorEntries: StateFlow<List<HttpInspectorEntry>> = repository.inspectorEntriesFlow

  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  private val _navEvents = MutableSharedFlow<AuthNavEvent>(extraBufferCapacity = 4)
  val navEvents: SharedFlow<AuthNavEvent> = _navEvents.asSharedFlow()

  init {
    bootstrapInitialState()
  }

  private fun bootstrapInitialState() {
    val savedAccountId = repository.getSavedFrlAccountId()
    val savedEmail = repository.getSavedEmail()
    val hasSessCookie = !repository.cookieJar.getCookieValue("hatch_sess", "muse.ai").isNullOrBlank()
    val existingCsrf = repository.resolveActiveCsrfToken()

    _uiState.update {
      it.copy(
        waterfallId = repository.getWaterfallId(),
        csrfToken = existingCsrf,
        email = savedEmail,
        frlAccountId = savedAccountId,
        hasRestoredSession = hasSessCookie && !savedAccountId.isNullOrBlank(),
        activeStage =
          if (hasSessCookie && !savedAccountId.isNullOrBlank()) AuthStage.DASHBOARD
          else AuthStage.EMAIL,
      )
    }

    if (hasSessCookie && !savedAccountId.isNullOrBlank()) {
      _uiState.update { it.copy(initPhase = InitPhase.READY) }
      _navEvents.tryEmit(AuthNavEvent.ToDashboard)
      runPostLoginPipeline()
    } else {
      initializeSession()
    }
  }

  fun initializeSession() {
    if (_uiState.value.initPhase == InitPhase.INITIALIZING) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          initPhase = InitPhase.INITIALIZING,
          activeError = null,
        )
      }
      when (val result = repository.initializeSession()) {
        is ApiCallOutcome.Success -> {
          val token = repository.resolveActiveCsrfToken() ?: result.data
          _uiState.update {
            it.copy(
              initPhase = if (!token.isNullOrBlank()) InitPhase.READY else InitPhase.NO_CSRF,
              csrfToken = token,
              waterfallId = repository.getWaterfallId(),
            )
          }
        }
        is ApiCallOutcome.Failure -> {
          _uiState.update {
            it.copy(
              initPhase = InitPhase.FAILED,
              csrfToken = repository.resolveActiveCsrfToken(),
              activeError = result.error,
            )
          }
        }
      }
    }
  }

  fun onEmailChanged(newEmail: String) {
    _uiState.update { it.copy(email = newEmail, activeError = null) }
  }

  fun onRegionSelected(newRegion: String) {
    _uiState.update { it.copy(region = newRegion) }
  }

  fun onOtpChanged(newOtp: String) {
    val digitsOnly = newOtp.filter { it.isDigit() }.take(6)
    _uiState.update { it.copy(otpCode = digitsOnly, activeError = null) }
  }

  fun onRememberDeviceChanged(remember: Boolean) {
    _uiState.update { it.copy(rememberDevice = remember) }
  }

  fun clearError() {
    _uiState.update { it.copy(activeError = null) }
  }

  fun clearInspectorLogs() {
    repository.clearInspectorLogs()
  }

  fun sendOtp() {
    val email = _uiState.value.email.trim()
    if (email.isEmpty() || !email.contains("@")) {
      _uiState.update {
        it.copy(
          activeError =
            MuseApiErrorDetail(
              endpoint = "Client Validation",
              statusCode = null,
              statusMessage = "Invalid Email",
              rawBody = "Please enter a valid email address before requesting an OTP.",
            )
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = true,
          loadingLabel = "Sending OTP via /api/auth/native/send-otp…",
          activeError = null,
        )
      }

      when (val outcome = repository.sendOtp(email, _uiState.value.region)) {
        is ApiCallOutcome.Success -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              loadingLabel = null,
              csrfToken = repository.resolveActiveCsrfToken() ?: it.csrfToken,
              sendOtpResponse = outcome.data,
              otpCode = "",
              activeStage = AuthStage.OTP,
              initPhase = InitPhase.READY,
            )
          }
          _navEvents.tryEmit(AuthNavEvent.ToOtp(email))
        }
        is ApiCallOutcome.Failure -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              loadingLabel = null,
              csrfToken = repository.resolveActiveCsrfToken() ?: it.csrfToken,
              activeError = outcome.error,
            )
          }
        }
      }
    }
  }

  fun resendOtp() {
    sendOtp()
  }

  fun returnToEmailStage() {
    _uiState.update {
      it.copy(
        activeStage = AuthStage.EMAIL,
        otpCode = "",
        activeError = null,
      )
    }
    _navEvents.tryEmit(AuthNavEvent.ToEmail)
  }

  fun confirmOtpAndBootstrap() {
    val otp = _uiState.value.otpCode.trim()
    if (otp.length != 6) {
      _uiState.update {
        it.copy(
          activeError =
            MuseApiErrorDetail(
              endpoint = "Client Validation",
              statusCode = null,
              statusMessage = "Incomplete Code",
              rawBody = "Enter all 6 digits from your muse.ai verification email.",
            )
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = true,
          loadingLabel = "Confirming 6-digit OTP…",
          activeError = null,
        )
      }

      when (val confirmOutcome = repository.confirmOtp(otp, _uiState.value.rememberDevice)) {
        is ApiCallOutcome.Failure -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              loadingLabel = null,
              activeError = confirmOutcome.error,
            )
          }
          return@launch
        }
        is ApiCallOutcome.Success -> {
          val confirmData = confirmOutcome.data
          val frlToken = confirmData.authMetaSession?.frlAccessToken
          val frlAccountId = confirmData.authMetaSession?.frlAccountId

          _uiState.update {
            it.copy(
              confirmOtpResponse = confirmData,
              frlAccountId = frlAccountId ?: it.frlAccountId,
              csrfToken = repository.resolveActiveCsrfToken() ?: it.csrfToken,
              activeStage = AuthStage.OIDC,
              loadingLabel = "Bootstrapping Meta OIDC session (auth.meta.com)…",
            )
          }

          if (!frlToken.isNullOrBlank()) {
            when (val oidcOutcome = repository.bootstrapMetaSession(frlToken)) {
              is ApiCallOutcome.Success -> {
                val (code, finalUrl) = oidcOutcome.data
                _uiState.update {
                  it.copy(
                    oidcFinalStatusCode = code,
                    oidcFinalUrl = finalUrl,
                    activeStage = AuthStage.DASHBOARD,
                    isLoading = false,
                    loadingLabel = null,
                  )
                }
                _navEvents.tryEmit(AuthNavEvent.ToDashboard)
                runPostLoginPipeline()
              }
              is ApiCallOutcome.Failure -> {
                _uiState.update {
                  it.copy(
                    isLoading = false,
                    loadingLabel = null,
                    activeError = oidcOutcome.error,
                  )
                }
              }
            }
          } else {
            _uiState.update {
              it.copy(
                activeStage = AuthStage.DASHBOARD,
                isLoading = false,
                loadingLabel = null,
              )
            }
            _navEvents.tryEmit(AuthNavEvent.ToDashboard)
            runPostLoginPipeline()
          }
        }
      }
    }
  }

  fun runPostLoginPipeline() {
    viewModelScope.launch {
      val initialPlaceholders =
        listOf(
          PostLoginCallResult("Consent Status", "GET", "https://muse.ai/api/consent/status", isLoading = true),
          PostLoginCallResult("Save Account", "POST", "https://muse.ai/api/auth/save-account", isLoading = true),
          PostLoginCallResult("Stateful Sharing", "POST", "https://muse.ai/api/hatch/stateful-sharing", isLoading = true),
          PostLoginCallResult("VM Wake", "POST", "https://muse.ai/api/hatch/vm/wake", isLoading = true),
        )
      _uiState.update { it.copy(postLoginResults = initialPlaceholders) }

      val results =
        listOf(
          async { repository.fetchConsentStatus() },
          async { repository.saveAccount() },
          async { repository.statefulSharing() },
          async { repository.wakeVm() },
        ).awaitAll()

      _uiState.update {
        it.copy(
          postLoginResults = results,
          csrfToken = repository.resolveActiveCsrfToken() ?: it.csrfToken,
        )
      }
    }
  }

  fun signOutAndReset() {
    repository.clearSession()
    _uiState.value =
      AuthUiState(
        waterfallId = repository.getWaterfallId(),
        activeStage = AuthStage.EMAIL,
      )
    _navEvents.tryEmit(AuthNavEvent.ToEmail)
    initializeSession()
  }
}

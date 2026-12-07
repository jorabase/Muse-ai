package com.example.ui.auth

import android.app.Application
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuraPersistedSession
import com.example.network.HttpInspectorEntry
import com.example.network.StoredCookie
import com.example.network.auth.AuthCredentialsJson
import com.example.network.auth.AuthSavedAccountJson
import com.example.network.auth.AuthSelectableAccountJson
import com.example.network.auth.AuthTransportMode
import com.example.network.auth.HatchAuthOutcome
import com.example.network.auth.HatchAuthProblem
import com.example.network.auth.HatchAuthRepository
import com.example.network.auth.NativeLoginStep
import com.example.network.auth.PostLoginCallResult
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthRootDestination {
  RESTORING,
  LANDING,
  CONTACT_ENTRY,
  OTP_VERIFY,
  PASSWORD_VERIFY,
  TWO_FACTOR,
  ACCOUNT_SELECT,
  REGISTER_COMPLETION,
  WORKSPACE,
}

enum class ContactInputType {
  EMAIL,
  PHONE,
}

data class CountryOption(
  val regionCode: String,
  val dialCode: String,
  val label: String,
)

data class AuthUiState(
  val destination: AuthRootDestination = AuthRootDestination.RESTORING,
  val currentStep: NativeLoginStep = NativeLoginStep.START,
  val transportMode: AuthTransportMode = AuthTransportMode.NATIVE_HATCH,
  val contactInputType: ContactInputType = ContactInputType.EMAIL,
  val smartContactInput: String = "",
  val emailInput: String = "",
  val phoneInput: String = "",
  val countryOption: CountryOption = SUPPORTED_COUNTRIES.first(),
  val otpInput: String = "",
  val passwordInput: String = "",
  val twoFactorCodeInput: String = "",
  val firstNameInput: String = "",
  val lastNameInput: String = "",
  val dobInput: String = "",
  val tosAccepted: Boolean = true,
  val tosVersion: String = "v1",
  val tosSummary: String = "By continuing, you agree to the Meta AI / Muse Terms of Service and Privacy Policy.",
  val rememberDevice: Boolean = true,
  val authStateToken: String? = null,
  val completionHandle: String? = null,
  val isLinkedRegistration: Boolean = false,
  val passwordLoginAvailable: Boolean = false,
  val passkeyChallengeJson: String? = null,
  val savedAccounts: List<AuthSavedAccountJson> = emptyList(),
  val selectableAccounts: List<AuthSelectableAccountJson> = emptyList(),
  val twoFactorMethods: List<String> = emptyList(),
  val selectedTwoFactorMethod: String? = null,
  val securityKeyChallenge: String? = null,
  val checkpointUrl: String? = null,
  val pendingDeletionPrompt: Boolean = false,
  val accountExistsPrompt: String? = null,
  val isGeoGated: Boolean = false,
  val isLoading: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val postLoginResults: List<PostLoginCallResult> = emptyList(),
  val persistedSession: AuraPersistedSession = AuraPersistedSession(),
) {
  val isLikelyPhoneInput: Boolean
    get() {
      val trimmed = smartContactInput.trim()
      if (trimmed.isEmpty() || trimmed.contains("@") || trimmed.any { it.isLetter() }) return false
      return trimmed.any { it.isDigit() }
    }

  val effectiveContactPoint: String
    get() = when {
      smartContactInput.isNotBlank() -> {
        val raw = smartContactInput.trim()
        if (isLikelyPhoneInput) {
          if (raw.startsWith("+")) raw else "${countryOption.dialCode}${raw.filter { it.isDigit() }}"
        } else {
          raw
        }
      }
      contactInputType == ContactInputType.EMAIL -> emailInput.trim()
      else -> {
        val raw = phoneInput.trim()
        if (raw.startsWith("+")) raw else "${countryOption.dialCode}$raw"
      }
    }

  companion object {
    val SUPPORTED_COUNTRIES = listOf(
      CountryOption("US", "+1", "United States (+1)"),
      CountryOption("CA", "+1", "Canada (+1)"),
      CountryOption("GB", "+44", "United Kingdom (+44)"),
      CountryOption("BD", "+880", "Bangladesh (+880)"),
      CountryOption("IN", "+91", "India (+91)"),
      CountryOption("AU", "+61", "Australia (+61)"),
      CountryOption("DE", "+49", "Germany (+49)"),
      CountryOption("SG", "+65", "Singapore (+65)"),
    )
  }
}

sealed interface AuthUiEvent {
  data class ShowMessage(val text: String) : AuthUiEvent
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {
  val authRepository = HatchAuthRepository(application.applicationContext)

  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  val cookies: StateFlow<List<StoredCookie>> = authRepository.cookiesFlow
  val inspectorEntries: StateFlow<List<HttpInspectorEntry>> = authRepository.inspectorEntriesFlow

  private val _events = Channel<AuthUiEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  init {
    viewModelScope.launch {
      authRepository.persistedSessionFlow.collect { persisted ->
        _uiState.update { it.copy(persistedSession = persisted) }
      }
    }
    restoreOrStartSession()
  }

  private fun restoreOrStartSession() {
    viewModelScope.launch {
      val persisted = authRepository.getPersistedSession()
      val hasMuseCookie = authRepository.cookieJar.hasMuseSessionCookie()
      if (persisted.isAuthenticated || hasMuseCookie) {
        val mode =
          if (persisted.authChannel == AuthTransportMode.WEB_MUSE_BRIDGE.id) AuthTransportMode.WEB_MUSE_BRIDGE
          else AuthTransportMode.NATIVE_HATCH
        _uiState.update {
          it.copy(
            destination = AuthRootDestination.WORKSPACE,
            transportMode = mode,
            persistedSession = persisted,
          )
        }
        runPostLoginPipeline()
      } else {
        _uiState.update { it.copy(destination = AuthRootDestination.LANDING) }
        bootstrapAuthStart()
      }
    }
  }

  fun bootstrapAuthStart() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      if (_uiState.value.transportMode == AuthTransportMode.NATIVE_HATCH) {
        when (val startRes = authRepository.nativeStart()) {
          is HatchAuthOutcome.Success -> {
            val saved = (authRepository.nativeFetchSavedAccounts() as? HatchAuthOutcome.Success)
              ?.data?.savedAccounts.orEmpty()
            val opts = (authRepository.nativeLoginOptions() as? HatchAuthOutcome.Success)?.data
            _uiState.update {
              it.copy(
                isLoading = false,
                savedAccounts = saved,
                passkeyChallengeJson = opts?.passkeyChallenge,
                statusMessage = "Hatch native auth ready",
              )
            }
          }
          is HatchAuthOutcome.Failure -> {
            _uiState.update {
              it.copy(
                isLoading = false,
                statusMessage = "Native /hatch/auth/start unavailable (${startRes.problem.message.take(70)}). Web Bridge available.",
              )
            }
          }
        }
      } else {
        when (val res = authRepository.initializeWebSession()) {
          is HatchAuthOutcome.Success -> {
            _uiState.update {
              it.copy(isLoading = false, statusMessage = "Muse Web CSRF session active")
            }
          }
          is HatchAuthOutcome.Failure -> {
            _uiState.update {
              it.copy(isLoading = false, errorMessage = res.problem.message)
            }
          }
        }
      }
    }
  }

  fun setTransportMode(mode: AuthTransportMode) {
    viewModelScope.launch {
      authRepository.sessionStore.setAuthChannel(mode.id)
      _uiState.update { it.copy(transportMode = mode, errorMessage = null) }
      bootstrapAuthStart()
    }
  }

  fun navigateToContactEntry() {
    _uiState.update { it.copy(destination = AuthRootDestination.CONTACT_ENTRY, errorMessage = null) }
  }

  fun navigateToLanding() {
    _uiState.update { it.copy(destination = AuthRootDestination.LANDING, errorMessage = null) }
  }

  fun setContactInputType(type: ContactInputType) {
    _uiState.update { it.copy(contactInputType = type, errorMessage = null) }
  }

  fun onSmartContactChanged(v: String) = _uiState.update {
    val isPhone = v.trim().isNotEmpty() && !v.contains("@") && v.none { ch -> ch.isLetter() } && v.any { ch -> ch.isDigit() }
    it.copy(
      smartContactInput = v,
      contactInputType = if (isPhone) ContactInputType.PHONE else ContactInputType.EMAIL,
      emailInput = if (isPhone) it.emailInput else v,
      phoneInput = if (isPhone) v else it.phoneInput,
      errorMessage = null,
    )
  }

  fun onEmailChanged(v: String) = _uiState.update { it.copy(emailInput = v, smartContactInput = v, errorMessage = null) }
  fun onPhoneChanged(v: String) = _uiState.update { it.copy(phoneInput = v, smartContactInput = v, errorMessage = null) }
  fun onCountrySelected(c: CountryOption) = _uiState.update { it.copy(countryOption = c) }
  fun onOtpChanged(v: String) = _uiState.update { it.copy(otpInput = v.filter { ch -> ch.isDigit() || ch == '-' }.take(8), errorMessage = null) }
  fun onPasswordChanged(v: String) = _uiState.update { it.copy(passwordInput = v, errorMessage = null) }
  fun onTwoFactorCodeChanged(v: String) = _uiState.update { it.copy(twoFactorCodeInput = v.take(10), errorMessage = null) }
  fun onFirstNameChanged(v: String) = _uiState.update { it.copy(firstNameInput = v, errorMessage = null) }
  fun onLastNameChanged(v: String) = _uiState.update { it.copy(lastNameInput = v, errorMessage = null) }
  fun onDobChanged(v: String) = _uiState.update { it.copy(dobInput = v, errorMessage = null) }
  fun onTosAcceptedChanged(v: Boolean) = _uiState.update { it.copy(tosAccepted = v, errorMessage = null) }
  fun onRememberDeviceChanged(v: Boolean) = _uiState.update { it.copy(rememberDevice = v) }
  fun clearError() = _uiState.update { it.copy(errorMessage = null, accountExistsPrompt = null) }
  fun dismissCheckpoint() = _uiState.update { it.copy(checkpointUrl = null) }

  fun sendOtp(isResend: Boolean = false) {
    val state = _uiState.value
    val contact = state.effectiveContactPoint
    if (contact.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Please enter your email address or phone number.") }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = true,
          errorMessage = null,
          currentStep = if (isResend) NativeLoginStep.SEND_OTP_RESEND else NativeLoginStep.SEND_OTP,
        )
      }
      if (state.transportMode == AuthTransportMode.NATIVE_HATCH) {
        when (val res = authRepository.nativeSendOtp(contact, state.countryOption.regionCode, state.authStateToken)) {
          is HatchAuthOutcome.Success -> {
            _uiState.update {
              it.copy(
                isLoading = false,
                authStateToken = res.data.authState ?: it.authStateToken,
                passwordLoginAvailable = res.data.passwordLoginAvailable,
                destination = AuthRootDestination.OTP_VERIFY,
                currentStep = NativeLoginStep.CONFIRM_OTP,
                statusMessage = if (isResend) "Verification code resent" else "Verification code sent to $contact",
              )
            }
          }
          is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
        }
      } else {
        when (val res = authRepository.webSendOtp(contact, state.countryOption.regionCode)) {
          is HatchAuthOutcome.Success -> {
            _uiState.update {
              it.copy(
                isLoading = false,
                passwordLoginAvailable = res.data.passwordLoginAvailable,
                destination = AuthRootDestination.OTP_VERIFY,
                currentStep = NativeLoginStep.CONFIRM_OTP,
                statusMessage = if (isResend) "Code resent" else "Code sent to $contact",
              )
            }
          }
          is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
        }
      }
    }
  }

  fun sendSavedAccountOtp(account: AuthSavedAccountJson) {
    val accountId = account.accountId ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      when (val res = authRepository.nativeSendSavedAccountOtp(accountId)) {
        is HatchAuthOutcome.Success -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              authStateToken = res.data.authState,
              emailInput = account.contactPoint ?: it.emailInput,
              passwordLoginAvailable = res.data.passwordLoginAvailable,
              destination = AuthRootDestination.OTP_VERIFY,
              currentStep = NativeLoginStep.CONFIRM_OTP,
              statusMessage = "Code sent for ${account.displayName ?: account.contactPoint ?: accountId}",
            )
          }
        }
        is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
      }
    }
  }

  fun verifyOtp() {
    val state = _uiState.value
    val code = state.otpInput.trim()
    if (code.length < 4) {
      _uiState.update { it.copy(errorMessage = "Enter the verification code sent to your contact.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.CONFIRM_OTP) }
      val outcome =
        if (state.transportMode == AuthTransportMode.NATIVE_HATCH) {
          authRepository.nativeConfirmOtp(code, state.authStateToken, state.rememberDevice)
        } else {
          authRepository.webConfirmOtp(code, state.rememberDevice)
        }
      when (outcome) {
        is HatchAuthOutcome.Success -> handleCredentialsResponse(outcome.data)
        is HatchAuthOutcome.Failure -> handleAuthProblem(outcome.problem)
      }
    }
  }

  fun openPasswordStep() {
    _uiState.update {
      it.copy(
        destination = AuthRootDestination.PASSWORD_VERIFY,
        currentStep = NativeLoginStep.CONFIRM_PASSWORD,
        errorMessage = null,
      )
    }
  }

  fun confirmPassword() {
    val state = _uiState.value
    if (state.passwordInput.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "Enter your password.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.CONFIRM_PASSWORD) }
      when (val res = authRepository.nativeConfirmPassword(state.effectiveContactPoint.ifBlank { null }, state.passwordInput, state.authStateToken)) {
        is HatchAuthOutcome.Success -> handleCredentialsResponse(res.data)
        is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
      }
    }
  }

  fun selectAccount(account: AuthSelectableAccountJson) {
    val id = account.resolvedId
    if (id.isBlank()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.SELECT_ACCOUNT) }
      val outcome =
        if (_uiState.value.transportMode == AuthTransportMode.NATIVE_HATCH) {
          authRepository.nativeSelectAccount(id, _uiState.value.authStateToken, _uiState.value.rememberDevice)
        } else {
          authRepository.webSelectAccount(id, _uiState.value.rememberDevice)
        }
      when (outcome) {
        is HatchAuthOutcome.Success -> handleCredentialsResponse(outcome.data)
        is HatchAuthOutcome.Failure -> handleAuthProblem(outcome.problem)
      }
    }
  }

  fun sendTwoFactorCode(method: String) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = true,
          errorMessage = null,
          selectedTwoFactorMethod = method,
          currentStep = NativeLoginStep.TWO_FACTOR_SEND,
        )
      }
      when (val res = authRepository.nativeTwoFactorSendCode(_uiState.value.authStateToken, method)) {
        is HatchAuthOutcome.Success -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              currentStep = NativeLoginStep.TWO_FACTOR_CONFIRM,
              statusMessage = "2FA code sent via $method",
            )
          }
        }
        is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
      }
    }
  }

  fun confirmTwoFactorCode() {
    val code = _uiState.value.twoFactorCodeInput.trim()
    if (code.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Enter the 2FA verification code.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.TWO_FACTOR_CONFIRM) }
      when (val res = authRepository.nativeTwoFactorConfirm(code, _uiState.value.authStateToken)) {
        is HatchAuthOutcome.Success -> handleCredentialsResponse(res.data)
        is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
      }
    }
  }

  fun cancelAccountDeletion() {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoading = true,
          pendingDeletionPrompt = false,
          currentStep = NativeLoginStep.CANCEL_DELETION,
        )
      }
      when (val res = authRepository.nativeCancelDeletion(_uiState.value.authStateToken)) {
        is HatchAuthOutcome.Success -> handleCredentialsResponse(res.data)
        is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
      }
    }
  }

  fun dismissPendingDeletion() {
    _uiState.update { it.copy(pendingDeletionPrompt = false) }
  }

  fun submitRegistrationCompletion() {
    val state = _uiState.value
    if (state.firstNameInput.isBlank() || state.lastNameInput.isBlank()) {
      _uiState.update { it.copy(errorMessage = "First and last name are required.") }
      return
    }
    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(state.dobInput.trim())) {
      _uiState.update { it.copy(errorMessage = "Enter date of birth as YYYY-MM-DD.") }
      return
    }
    if (!state.tosAccepted) {
      _uiState.update { it.copy(errorMessage = "Please accept the Terms of Service to continue.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      if (state.transportMode == AuthTransportMode.NATIVE_HATCH) {
        when (
          val res = authRepository.nativeRegisterCompletion(
            contactPoint = state.effectiveContactPoint,
            firstName = state.firstNameInput,
            lastName = state.lastNameInput,
            dateOfBirth = state.dobInput,
            password = state.passwordInput.takeIf { it.isNotBlank() },
            region = state.countryOption.regionCode,
            completionHandle = state.completionHandle,
            tosContentVersion = state.tosVersion,
            isLinked = state.isLinkedRegistration,
          )
        ) {
          is HatchAuthOutcome.Success -> {
            completeBootstrapAndEnterWorkspace(res.data.frlAccessToken ?: res.data.abraAccessToken)
          }
          is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
        }
      } else {
        when (
          val res = authRepository.webRegisterCompletion(
            contactPoint = state.effectiveContactPoint,
            firstName = state.firstNameInput,
            lastName = state.lastNameInput,
            dob = state.dobInput,
            tosVersion = state.tosVersion,
            rememberDevice = state.rememberDevice,
            region = state.countryOption.regionCode,
          )
        ) {
          is HatchAuthOutcome.Success -> handleCredentialsResponse(res.data)
          is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
        }
      }
    }
  }

  fun signInWithGoogle(activityContext: Context) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.GOOGLE_EXCHANGE) }
      try {
        val cm = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(false)
          .setServerClientId(GOOGLE_WEB_CLIENT_ID_PLACEHOLDER)
          .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val result = cm.getCredential(activityContext, request)
        val cred = result.credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
          when (val ex = authRepository.nativeSsoExchange("google", googleCred.idToken)) {
            is HatchAuthOutcome.Success -> handleCredentialsResponse(ex.data)
            is HatchAuthOutcome.Failure -> handleAuthProblem(ex.problem)
          }
        } else {
          _uiState.update { it.copy(isLoading = false, errorMessage = "Unsupported Google credential type.") }
        }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isLoading = false,
            errorMessage = "Google Sign-In unavailable on this build/device (${t.message ?: t.javaClass.simpleName}). Use Email, Phone, or Web Auth.",
          )
        }
      }
    }
  }

  fun signInWithPasskey(activityContext: Context) {
    val challenge = _uiState.value.passkeyChallengeJson
    if (challenge.isNullOrBlank()) {
      _uiState.update {
        it.copy(errorMessage = "Passkey challenge unavailable for this account. Enter your email/phone first or use OTP.")
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null, currentStep = NativeLoginStep.CONFIRM_PASSKEY) }
      try {
        val cm = CredentialManager.create(activityContext)
        val passkeyOpt = GetPublicKeyCredentialOption(requestJson = challenge)
        val request = GetCredentialRequest.Builder().addCredentialOption(passkeyOpt).build()
        val result = cm.getCredential(activityContext, request)
        val cred = result.credential
        if (cred is PublicKeyCredential) {
          when (val res = authRepository.nativeConfirmPasskey(cred.authenticationResponseJson, _uiState.value.authStateToken)) {
            is HatchAuthOutcome.Success -> handleCredentialsResponse(res.data)
            is HatchAuthOutcome.Failure -> handleAuthProblem(res.problem)
          }
        } else {
          _uiState.update { it.copy(isLoading = false, errorMessage = "No Passkey returned.") }
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(isLoading = false, errorMessage = "Passkey aborted: ${t.message ?: t.javaClass.simpleName}") }
      }
    }
  }

  private suspend fun handleCredentialsResponse(creds: AuthCredentialsJson) {
    if (creds.pendingDeletion) {
      _uiState.update {
        it.copy(
          isLoading = false,
          authStateToken = creds.authState ?: it.authStateToken,
          pendingDeletionPrompt = true,
        )
      }
      return
    }
    if (creds.checkpointRequired && !creds.checkpointUrl.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          isLoading = false,
          authStateToken = creds.authState ?: it.authStateToken,
          checkpointUrl = creds.checkpointUrl,
        )
      }
      return
    }
    if (creds.twoFactorRequired) {
      _uiState.update {
        it.copy(
          isLoading = false,
          authStateToken = creds.twoFactorState ?: creds.authState ?: it.authStateToken,
          twoFactorMethods = creds.twoFactorMethods.ifEmpty { listOf("SMS", "TOTP") },
          securityKeyChallenge = creds.securityKeyChallenge,
          destination = AuthRootDestination.TWO_FACTOR,
          currentStep = if (!creds.securityKeyChallenge.isNullOrBlank()) {
            NativeLoginStep.TWO_FACTOR_SECURITY_KEY_OPTIONS
          } else {
            NativeLoginStep.TWO_FACTOR_SEND
          },
        )
      }
      return
    }
    if (creds.accounts.isNotEmpty()) {
      _uiState.update {
        it.copy(
          isLoading = false,
          authStateToken = creds.authState ?: it.authStateToken,
          selectableAccounts = creds.accounts,
          destination = AuthRootDestination.ACCOUNT_SELECT,
          currentStep = NativeLoginStep.SELECT_ACCOUNT,
        )
      }
      return
    }
    if (!creds.completionHandle.isNullOrBlank() || creds.registrationState?.contains("INCOMPLETE", true) == true) {
      val isLinked = creds.registrationState?.contains("LINKED", true) == true
      _uiState.update {
        it.copy(
          isLoading = false,
          authStateToken = creds.authState ?: it.authStateToken,
          completionHandle = creds.completionHandle,
          isLinkedRegistration = isLinked,
          tosVersion = creds.tosContentVersion ?: creds.tos?.contentVersion ?: it.tosVersion,
          tosSummary = creds.tos?.summary ?: it.tosSummary,
          destination = AuthRootDestination.REGISTER_COMPLETION,
          currentStep = if (isLinked) NativeLoginStep.REGISTER_COMPLETION_LINKED else NativeLoginStep.REGISTER_COMPLETION,
        )
      }
      return
    }

    val frlToken = creds.frlAccessToken ?: creds.authMetaSession?.frlAccessToken
    val abraToken = creds.abraAccessToken ?: creds.authMetaSession?.abraAccessToken
    completeBootstrapAndEnterWorkspace(frlToken ?: abraToken)
  }

  private suspend fun completeBootstrapAndEnterWorkspace(bootstrapToken: String?) {
    if (!bootstrapToken.isNullOrBlank()) {
      when (val b = authRepository.bootstrapMetaSession(bootstrapToken)) {
        is HatchAuthOutcome.Success -> {
          _uiState.update { it.copy(isGeoGated = b.data.isGeoGated) }
        }
        is HatchAuthOutcome.Failure -> {
          // Continue to workspace & allow post-login checks / VM lease to surface status honestly
        }
      }
    }
    val checks = authRepository.runPostLoginChecks()
    val refreshedSession = authRepository.getPersistedSession()
    _uiState.update {
      it.copy(
        isLoading = false,
        destination = AuthRootDestination.WORKSPACE,
        postLoginResults = checks,
        persistedSession = refreshedSession,
        statusMessage = "Signed in to Muse",
      )
    }
  }

  fun runPostLoginPipeline() {
    viewModelScope.launch {
      val checks = authRepository.runPostLoginChecks()
      _uiState.update { it.copy(postLoginResults = checks) }
    }
  }

  private fun handleAuthProblem(problem: HatchAuthProblem) {
    when (problem) {
      is HatchAuthProblem.CheckpointRequired -> {
        _uiState.update {
          it.copy(
            isLoading = false,
            checkpointUrl = problem.checkpointUrl,
            errorMessage = problem.message,
          )
        }
      }
      is HatchAuthProblem.TosMismatch -> {
        _uiState.update {
          it.copy(
            isLoading = false,
            tosVersion = problem.newVersion ?: it.tosVersion,
            tosAccepted = false,
            errorMessage = "Updated Terms of Service (${problem.newVersion ?: "latest"}) require acceptance.",
          )
        }
      }
      is HatchAuthProblem.AccountExists -> {
        _uiState.update {
          it.copy(
            isLoading = false,
            accountExistsPrompt = problem.message,
            errorMessage = problem.message,
          )
        }
      }
      else -> {
        _uiState.update {
          it.copy(isLoading = false, errorMessage = problem.message)
        }
      }
    }
  }

  fun signOutAndReset() {
    viewModelScope.launch {
      authRepository.signOutAndClear()
      _uiState.value = AuthUiState(destination = AuthRootDestination.LANDING)
      bootstrapAuthStart()
    }
  }

  fun clearInspectorLogs() {
    authRepository.clearInspectorLogs()
  }

  companion object {
    private const val GOOGLE_WEB_CLIENT_ID_PLACEHOLDER = "921401190744-aura-muse-client.apps.googleusercontent.com"
  }
}

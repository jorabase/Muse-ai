package com.example.network.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Exact 15 native login steps from com.facebook.aura.auth.login.nativeflow.NativeLoginStep.
 */
enum class NativeLoginStep {
  START,
  SEND_OTP,
  SEND_OTP_RESEND,
  CONFIRM_OTP,
  CONFIRM_PASSKEY,
  CONFIRM_PASSWORD,
  CANCEL_DELETION,
  SELECT_ACCOUNT,
  REGISTER_COMPLETION,
  REGISTER_COMPLETION_LINKED,
  SSO,
  GOOGLE_EXCHANGE,
  TWO_FACTOR_SEND,
  TWO_FACTOR_SECURITY_KEY_OPTIONS,
  TWO_FACTOR_CONFIRM,
}

enum class NativeLoginInitialDestination {
  LANDING,
  PHONE_ENTRY,
}

enum class AuthTransportMode(val id: String, val label: String) {
  NATIVE_HATCH("native", "Native Hatch API (hatch-api.meta.ai)"),
  WEB_MUSE_BRIDGE("web", "Muse Web Auth (muse.ai)"),
}

/**
 * Exact StefiHatchPath endpoints on https://hatch-api.meta.ai from Part 2 & Part 5.
 */
enum class StefiHatchPath(val path: String) {
  AuthStart("/hatch/auth/start"),
  AuthSendOtp("/hatch/auth/send_otp"),
  AuthSendSavedAccountOtp("/hatch/auth/send_saved_account_otp"),
  AuthConfirmOtp("/hatch/auth/confirm_otp"),
  AuthRegisterCompletion("/hatch/auth/register_completion"),
  AuthRegisterCompletionLinked("/hatch/auth/register_completion_linked"),
  AuthConfirmPassword("/hatch/auth/confirm_password"),
  AuthConfirmPasskey("/hatch/auth/confirm_passkey"),
  AuthSelectAccount("/hatch/auth/select_account"),
  AuthSavedAccounts("/hatch/auth/saved_accounts"),
  AuthLoginOptions("/hatch/auth/login_options"),
  AuthSsoExchange("/hatch/auth/sso_exchange"),
  AuthTwoFactorSendCode("/hatch/auth/two_factor/send_code"),
  AuthTwoFactorConfirm("/hatch/auth/two_factor"),
  AuthCancelDeletion("/hatch/auth/cancel_deletion"),
  FetchVms("/hatch/fetch_vms"),
  LeaseVm("/hatch/lease_vm"),
}

// ---------- Native Hatch Auth Request & Response Models (hatch-api.meta.ai) ----------

@Serializable
data class AuthStartRequestJson(
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthStartResponseJson(
  @SerialName("access_token") val accessToken: String? = null,
  @SerialName("id_for_aymh") val idForAymh: String? = null,
)

@Serializable
data class AuthSendOtpRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("contact_point") val contactPoint: String,
  @SerialName("device_id") val deviceId: String,
  val region: String = "US",
  @SerialName("registration_source") val registrationSource: String = "android",
  @SerialName("silent_auth_capability") val silentAuthCapability: Boolean = false,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthSendSavedOtpRequestJson(
  @SerialName("account_id") val accountId: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthSendOtpResponseJson(
  @SerialName("auth_state") val authState: String? = null,
  val flow: String? = null,
  @SerialName("has_muse_account") val hasMuseAccount: Boolean = false,
  @SerialName("ntp_source_app") val ntpSourceApp: String? = null,
  @SerialName("password_copy") val passwordCopy: String? = null,
  @SerialName("password_login_available") val passwordLoginAvailable: Boolean = false,
  @SerialName("registration_state") val registrationState: String? = null,
  @SerialName("silent_auth") val silentAuth: Boolean = false,
)

@Serializable
data class AuthConfirmOtpRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("device_id") val deviceId: String,
  @SerialName("otp_code") val otpCode: String,
  @SerialName("waterfall_id") val waterfallId: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
)

@Serializable
data class AuthConfirmPasswordRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("contact_point") val contactPoint: String? = null,
  val password: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthConfirmPasskeyRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("credential_json") val credentialJson: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthSelectAccountRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("account_id") val accountId: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
)

@Serializable
data class AuthTwoFactorSendCodeRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  val method: String? = null,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthTwoFactorConfirmRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  val code: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
  @SerialName("trust_device") val trustDevice: Boolean = true,
)

@Serializable
data class AuthSsoExchangeRequestJson(
  @SerialName("provider") val provider: String = "google",
  @SerialName("id_token") val idToken: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthCancelDeletionRequestJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("device_id") val deviceId: String,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthRegisterCompletionRequestJson(
  val attestation: String? = null,
  @SerialName("completion_handle") val completionHandle: String? = null,
  @SerialName("contact_point") val contactPoint: String,
  @SerialName("date_of_birth") val dateOfBirth: String,
  @SerialName("device_id") val deviceId: String,
  @SerialName("first_name") val firstName: String,
  @SerialName("last_name") val lastName: String,
  val password: String? = null,
  val region: String = "US",
  @SerialName("tos_content_version") val tosContentVersion: String = "v1",
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class AuthRegisterCompletionResponseJson(
  @SerialName("abra_access_token") val abraAccessToken: String? = null,
  @SerialName("abra_user_id") val abraUserId: String? = null,
  @SerialName("frl_access_token") val frlAccessToken: String? = null,
  @SerialName("frl_account_id") val frlAccountId: String? = null,
  @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
data class AuthSelectableAccountJson(
  @SerialName("account_id") val accountId: String? = null,
  @SerialName("id") val id: String? = null,
  val name: String? = null,
  @SerialName("display_name") val displayName: String? = null,
  val username: String? = null,
  val email: String? = null,
  @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
  @SerialName("has_muse_account") val hasMuseAccount: Boolean = false,
) {
  val resolvedId: String
    get() = accountId ?: id ?: ""
  val resolvedName: String
    get() = displayName ?: name ?: username ?: email ?: resolvedId
}

@Serializable
data class AuthSavedAccountJson(
  @SerialName("account_id") val accountId: String? = null,
  @SerialName("display_name") val displayName: String? = null,
  @SerialName("contact_point") val contactPoint: String? = null,
  @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
  @SerialName("account_type") val accountType: String? = null,
)

@Serializable
data class AuthSavedAccountsResponseJson(
  @SerialName("saved_accounts") val savedAccounts: List<AuthSavedAccountJson> = emptyList(),
)

@Serializable
data class AuthLoginOptionsResponseJson(
  @SerialName("passkey_available") val passkeyAvailable: Boolean = false,
  @SerialName("passkey_challenge") val passkeyChallenge: String? = null,
  @SerialName("password_available") val passwordAvailable: Boolean = false,
  @SerialName("google_available") val googleAvailable: Boolean = true,
  @SerialName("sso_available") val ssoAvailable: Boolean = false,
)

@Serializable
data class TosInfoJson(
  @SerialName("content_version") val contentVersion: String? = null,
  val url: String? = null,
  val summary: String? = null,
)

@Serializable
data class AuthCredentialsJson(
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("abra_access_token") val abraAccessToken: String? = null,
  @SerialName("abra_user_id") val abraUserId: String? = null,
  @SerialName("frl_access_token") val frlAccessToken: String? = null,
  @SerialName("frl_account_id") val frlAccountId: String? = null,
  @SerialName("refresh_token") val refreshToken: String? = null,
  @SerialName("user_id") val userId: String? = null,
  @SerialName("registration_state") val registrationState: String? = null,
  @SerialName("completion_handle") val completionHandle: String? = null,
  @SerialName("checkpoint_url") val checkpointUrl: String? = null,
  @SerialName("checkpoint_required") val checkpointRequired: Boolean = false,
  @SerialName("two_factor_required") val twoFactorRequired: Boolean = false,
  @SerialName("two_factor_methods") val twoFactorMethods: List<String> = emptyList(),
  @SerialName("two_factor_state") val twoFactorState: String? = null,
  @SerialName("security_key_challenge") val securityKeyChallenge: String? = null,
  @SerialName("pending_deletion") val pendingDeletion: Boolean = false,
  @SerialName("accounts") val accounts: List<AuthSelectableAccountJson> = emptyList(),
  val tos: TosInfoJson? = null,
  @SerialName("tos_content_version") val tosContentVersion: String? = null,
  @SerialName("attestation_request") val attestationRequest: JsonElement? = null,
  @SerialName("auth_meta_session") val authMetaSession: AuthMetaSessionJson? = null,
  @SerialName("has_muse_account") val hasMuseAccount: Boolean = false,
  @SerialName("ntp_upsell_eligible") val ntpUpsellEligible: Boolean = false,
  @SerialName("reactivation_required") val reactivationRequired: Boolean = false,
)

@Serializable
data class AuthMetaSessionJson(
  @SerialName("frl_access_token") val frlAccessToken: String? = null,
  @SerialName("frl_account_id") val frlAccountId: String? = null,
  @SerialName("abra_access_token") val abraAccessToken: String? = null,
  @SerialName("abra_user_id") val abraUserId: String? = null,
)

// ---------- Error Handling Model (`HatchProblemJson`) ----------

@Serializable
data class HatchProblemJson(
  val type: String? = null,
  val title: String? = null,
  val detail: String? = null,
  val status: Int? = null,
  @SerialName("error_code") val errorCode: String? = null,
  @SerialName("auth_state") val authState: String? = null,
  @SerialName("checkpoint_url") val checkpointUrl: String? = null,
  @SerialName("has_muse_account") val hasMuseAccount: Boolean? = null,
  @SerialName("password_copy") val passwordCopy: String? = null,
  @SerialName("password_login_available") val passwordLoginAvailable: Boolean? = null,
  @SerialName("tos_content_version") val tosContentVersion: String? = null,
)

sealed class HatchAuthProblem(
  open val message: String,
  open val httpStatus: Int? = null,
  open val rawBody: String = "",
) {
  data class Network(override val message: String) : HatchAuthProblem(message, -1)
  data class SessionExpired(override val message: String) : HatchAuthProblem(message, 401)
  data class RateLimited(override val message: String) : HatchAuthProblem(message, 429)
  data class InvalidCode(override val message: String) : HatchAuthProblem(message, 400)
  data class CheckpointRequired(override val message: String, val checkpointUrl: String?) : HatchAuthProblem(message, 403)
  data class InvalidPassword(override val message: String) : HatchAuthProblem(message, 401)
  data class AccountExists(override val message: String, val contactType: String) : HatchAuthProblem(message, 409)
  data class TosMismatch(override val message: String, val newVersion: String?) : HatchAuthProblem(message, 409)
  data class TwoFactorError(override val message: String, val problemType: String) : HatchAuthProblem(message, 400)
  data class CompletionError(override val message: String) : HatchAuthProblem(message, 400)
  data class ResponseMissingBody(val code: Int) : HatchAuthProblem("Server returned HTTP $code with empty body", code)
  data class ServerFailure(
    override val message: String,
    override val httpStatus: Int?,
    val problemType: String? = null,
    override val rawBody: String = "",
  ) : HatchAuthProblem(message, httpStatus, rawBody)

  companion object {
    fun fromProblemJson(httpStatus: Int, p: HatchProblemJson, raw: String): HatchAuthProblem {
      val msg = listOfNotNull(p.title, p.detail).joinToString(": ").ifBlank { "HTTP $httpStatus (${p.type ?: "error"})" }
      val t = p.type?.lowercase().orEmpty()
      return when {
        httpStatus == -1 -> Network(msg)
        httpStatus == 401 && t != "invalidpassword" -> SessionExpired(msg)
        httpStatus == 429 -> RateLimited(msg)
        t.contains("invalidcode") || t.contains("invalid_code") -> InvalidCode(msg)
        t.contains("checkpointrequired") || t.contains("checkpoint") -> CheckpointRequired(msg, p.checkpointUrl)
        t.contains("invalidpassword") || t.contains("invalid_password") -> InvalidPassword(msg)
        t.contains("emailalreadyinuse") || t.contains("phonealreadyinuse") -> AccountExists(msg, t)
        t.contains("toscontentversionmismatch") -> TosMismatch(msg, p.tosContentVersion)
        t.contains("twofactor") || t.contains("contactpointistwofactormethod") -> TwoFactorError(msg, t)
        t.contains("completionhandleinvalid") -> CompletionError(msg)
        else -> ServerFailure(msg, httpStatus, p.type, raw)
      }
    }
  }
}

// ---------- Muse Web Auth Bridge Models (muse.ai/api/auth/native/*) ----------

@Serializable
data class WebRestartAuthResponse(
  @SerialName("csrf_token") val csrfToken: String? = null,
  val status: String? = null,
)

@Serializable
data class WebSendOtpRequest(
  @SerialName("contact_point") val contactPoint: String,
  val region: String = "US",
)

@Serializable
data class WebSendOtpResponse(
  val flow: String? = null,
  @SerialName("contact_point") val contactPoint: String? = null,
  @SerialName("registration_state") val registrationState: String? = null,
  @SerialName("password_login_available") val passwordLoginAvailable: Boolean = false,
)

@Serializable
data class WebConfirmOtpRequest(
  @SerialName("otp_code") val otpCode: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
  @SerialName("supports_muse_link_transparency") val supportsMuseLinkTransparency: Boolean = true,
  @SerialName("security_key_related_origins") val securityKeyRelatedOrigins: Boolean = true,
)

@Serializable
data class WebSelectAccountRequest(
  @SerialName("account_id") val accountId: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
)

@Serializable
data class WebRegisterCompletionRequest(
  @SerialName("date_of_birth") val dateOfBirth: String,
  @SerialName("first_name") val firstName: String,
  @SerialName("last_name") val lastName: String,
  @SerialName("tos_content_version") val tosContentVersion: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
)

@Serializable
data class CaaEventItem(
  val table: String,
  @SerialName("event_name") val eventName: String,
  val state: String? = null,
  @SerialName("event_category") val eventCategory: String? = null,
  @SerialName("event_flow") val eventFlow: String? = null,
  @SerialName("event_step") val eventStep: String? = null,
  @SerialName("entry_point") val entryPoint: String? = null,
  @SerialName("contact_point_type") val contactPointType: String? = null,
  @SerialName("logged_in_identifier") val loggedInIdentifier: String? = null,
  @SerialName("created_user_id") val createdUserId: String? = null,
  @SerialName("extra_client_data") val extraClientData: Map<String, String>? = null,
  @SerialName("waterfall_id") val waterfallId: String,
)

@Serializable
data class CaaEventsBatchRequest(
  val events: List<CaaEventItem>,
)

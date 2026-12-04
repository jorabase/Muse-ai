package com.example.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SendOtpRequest(
  @SerialName("contact_point") val contactPoint: String,
  val region: String = "US",
)

@Serializable
data class SendOtpResponse(
  @SerialName("registration_state") val registrationState: String? = null,
  @SerialName("password_login_available") val passwordLoginAvailable: Boolean? = null,
  val flow: String? = null,
  @SerialName("has_muse_account") val hasMuseAccount: Boolean? = null,
)

@Serializable
data class ConfirmOtpRequest(
  @SerialName("otp_code") val otpCode: String,
  @SerialName("remember_device") val rememberDevice: Boolean = true,
  @SerialName("supports_muse_link_transparency") val supportsMuseLinkTransparency: Boolean = true,
  @SerialName("security_key_related_origins") val securityKeyRelatedOrigins: Boolean = true,
)

@Serializable
data class AuthMetaSession(
  @SerialName("frl_access_token") val frlAccessToken: String? = null,
  @SerialName("frl_account_id") val frlAccountId: String? = null,
)

@Serializable
data class ConfirmOtpResponse(
  @SerialName("redirect_to") val redirectTo: String? = null,
  @SerialName("auth_meta_session") val authMetaSession: AuthMetaSession? = null,
)

@Serializable
data class CaaEventRequest(
  val event: String,
  @SerialName("entry_point") val entryPoint: String = "login_home",
  @SerialName("waterfall_id") val waterfallId: String,
  val flow: String = "login",
  val timestamp: Long = System.currentTimeMillis(),
)

@Serializable
data class VmWakeRequest(
  @SerialName("vm_id") val vmId: String,
  @SerialName("retry_count") val retryCount: Int = 0,
  @SerialName("connect_attempt_id") val connectAttemptId: String,
  @SerialName("wake_trigger") val wakeTrigger: String = "mount",
  @SerialName("open_id") val openId: String,
  @SerialName("away_ms") val awayMs: Long = 0,
)

@Serializable
data class MuseApiErrorDetail(
  val endpoint: String,
  val statusCode: Int?,
  val statusMessage: String,
  val rawBody: String,
)

data class PostLoginCallResult(
  val label: String,
  val method: String,
  val endpoint: String,
  val statusCode: Int? = null,
  val rawBody: String? = null,
  val errorMessage: String? = null,
  val isLoading: Boolean = false,
) {
  val isSuccess: Boolean
    get() = statusCode != null && statusCode in 200..299 && errorMessage == null
}

data class SessionMetadata(
  val waterfallId: String,
  val csrfToken: String? = null,
  val email: String = "",
  val region: String = "US",
  val sendOtpResponse: SendOtpResponse? = null,
  val confirmOtpResponse: ConfirmOtpResponse? = null,
  val oidcFinalUrl: String? = null,
  val oidcFinalStatusCode: Int? = null,
)

sealed interface ApiCallOutcome<out T> {
  data class Success<T>(val data: T, val statusCode: Int, val rawBody: String) : ApiCallOutcome<T>

  data class Failure(val error: MuseApiErrorDetail) : ApiCallOutcome<Nothing>
}

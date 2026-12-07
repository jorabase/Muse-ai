package com.example.network.auth

import android.content.Context
import com.example.data.AuraPersistedSession
import com.example.data.AuraSessionStore
import com.example.network.HttpInspectorEntry
import com.example.network.HttpInspectorStore
import com.example.network.LiveApiInspectorInterceptor
import com.example.network.PersistentCookieJar
import com.example.network.StoredCookie
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed interface HatchAuthOutcome<out T> {
  data class Success<T>(
    val data: T,
    val statusCode: Int,
    val rawBody: String,
  ) : HatchAuthOutcome<T>

  data class Failure(val problem: HatchAuthProblem) : HatchAuthOutcome<Nothing>
}

data class PostLoginCallResult(
  val label: String,
  val method: String,
  val endpoint: String,
  val statusCode: Int?,
  val rawBody: String?,
  val errorMessage: String?,
  val isLoading: Boolean = false,
)

/**
 * Dual-transport Muse / Hatch Auth repository:
 * 1) Official APK Native Auth (`https://hatch-api.meta.ai/hatch/auth/...` via StefiHatchPath)
 * 2) Muse Web Auth Bridge (`https://muse.ai/api/auth/native/...` + `auth.meta.com/hatch/session/bootstrap/`)
 * Backed by Jetpack DataStore (`AuraSessionStore`) and `PersistentCookieJar`.
 */
class HatchAuthRepository(context: Context) {

  private val appContext = context.applicationContext
  val sessionStore = AuraSessionStore(appContext)
  val cookieJar = PersistentCookieJar(appContext)
  val inspectorStore = HttpInspectorStore()

  val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    isLenient = true
  }

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  @Volatile
  private var waterfallId: String = ""

  @Volatile
  private var deviceId: String = ""

  @Volatile
  private var nodeId: String = ""

  @Volatile
  private var nativeCsrfToken: String? = null

  @Volatile
  private var bearerToken: String? = null

  @Volatile
  private var abraTokenOnly: String? = null

  @Volatile
  private var lastLandingReferer: String = "$BASE_MUSE_URL/"

  @Volatile
  private var lastPostAuthReferer: String = "$BASE_MUSE_URL/"

  init {
    val snap = runBlocking {
      val ids = sessionStore.ensureIds()
      waterfallId = ids.first
      deviceId = ids.second
      nodeId = ids.third
      sessionStore.snapshot()
    }
    nativeCsrfToken = snap.nativeCsrf.ifBlank { null }
    abraTokenOnly = snap.abraAccessToken.ifBlank { null }
    bearerToken = snap.abraAccessToken.ifBlank { snap.frlAccessToken.ifBlank { null } }
  }

  private val headerInterceptor = Interceptor { chain ->
    val original = chain.request()
    val builder =
      original
        .newBuilder()
        .header("User-Agent", ANDROID_USER_AGENT)
        .header("Accept-Language", "en-US,en;q=0.9")

    if (isHatchApiHost(original.url)) {
      builder.header("Accept", "application/json")
      builder.header("X-API-Version", "1.0.0")
      if (original.header("Authorization") == null && !bearerToken.isNullOrBlank()) {
        builder.header("Authorization", "Bearer $bearerToken")
      }
      if (original.header("X-Family-Device-Id") == null && deviceId.isNotBlank()) {
        builder.header("X-Family-Device-Id", deviceId)
      }
    } else if (isMuseHost(original.url)) {
      val path = original.url.encodedPath
      if (path.startsWith("/api/")) {
        builder.header("Origin", BASE_MUSE_URL)
        if (original.header("Referer") == null) {
          builder.header("Referer", "$BASE_MUSE_URL/")
        }
        builder.header("Sec-Fetch-Site", "same-origin")
        builder.header("Sec-Fetch-Mode", "cors")
        builder.header("Sec-Fetch-Dest", "empty")
        if (path.startsWith("/api/auth/") && !path.endsWith("/caa-events")) {
          builder.header("x-hatch-waterfall-id", waterfallId)
          if (!path.endsWith("/restart") && !path.endsWith("/save-account") && !path.endsWith("/check")) {
            builder.header("x-hatch-caa-reg-entry-point", "login_home")
            val csrf = resolveActiveCsrfToken()
            if (!csrf.isNullOrBlank()) {
              builder.header("x-hatch-csrf-token", csrf)
            }
          }
        }
        if (original.header("Accept") == null) {
          builder.header("Accept", "*/*")
        }
      }
    }
    chain.proceed(builder.build())
  }

  val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .cookieJar(cookieJar)
      .addInterceptor(headerInterceptor)
      .addNetworkInterceptor(LiveApiInspectorInterceptor(inspectorStore))
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .build()

  val cookiesFlow: StateFlow<List<StoredCookie>> = cookieJar.cookies
  val inspectorEntriesFlow: StateFlow<List<HttpInspectorEntry>> = inspectorStore.entries
  val persistedSessionFlow: Flow<AuraPersistedSession> = sessionStore.sessionFlow

  fun getOrCreateNodeId(): String {
    if (nodeId.isNotBlank()) return nodeId
    val ids = runBlocking { sessionStore.ensureIds() }
    nodeId = ids.third
    return nodeId
  }

  fun getDeviceId(): String = deviceId.ifBlank { getOrCreateNodeId() }

  fun getWaterfallId(): String = waterfallId

  fun currentBearerToken(): String? = bearerToken

  fun currentAbraToken(): String? =
    abraTokenOnly?.takeIf { it.isNotBlank() && !it.startsWith("FRL", ignoreCase = true) }

  fun resolveActiveCsrfToken(): String? {
    val cookieVal = cookieJar.getCookieValue("hatch_native_auth_csrf", "muse.ai") ?: return nativeCsrfToken
    val prefix = cookieVal.substringBefore(".").takeIf { it.isNotBlank() }
    val stored = nativeCsrfToken?.takeIf { it.isNotBlank() }
    if (stored != null && (prefix == null || cookieVal.startsWith(stored))) return stored
    return prefix
  }

  suspend fun getPersistedSession(): AuraPersistedSession = sessionStore.snapshot()

  suspend fun signOutAndClear() {
    cookieJar.clearAll()
    nativeCsrfToken = null
    bearerToken = null
    abraTokenOnly = null
    lastLandingReferer = "$BASE_MUSE_URL/"
    lastPostAuthReferer = "$BASE_MUSE_URL/"
    sessionStore.clearAuthSession()
    val ids = sessionStore.ensureIds()
    waterfallId = ids.first
    deviceId = ids.second
    nodeId = ids.third
  }

  fun clearInspectorLogs() {
    inspectorStore.clear()
  }

  // ==================== 1. NATIVE HATCH API (hatch-api.meta.ai) ====================

  suspend fun nativeStart(): HatchAuthOutcome<AuthStartResponseJson> =
    postNativeHatch(
      StefiHatchPath.AuthStart,
      jsonCodec.encodeToString(AuthStartRequestJson(deviceId = getDeviceId(), waterfallId = waterfallId)),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthStartResponseJson>(raw)
      if (!parsed.accessToken.isNullOrBlank()) {
        bearerToken = parsed.accessToken
        if (!parsed.accessToken.startsWith("FRL", ignoreCase = true)) {
          abraTokenOnly = parsed.accessToken
        }
      }
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeFetchSavedAccounts(): HatchAuthOutcome<AuthSavedAccountsResponseJson> =
    postNativeHatch(
      StefiHatchPath.AuthSavedAccounts,
      """{"device_id":${q(getDeviceId())},"waterfall_id":${q(waterfallId)}}""",
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthSavedAccountsResponseJson>(raw)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeLoginOptions(contactPoint: String? = null): HatchAuthOutcome<AuthLoginOptionsResponseJson> =
    postNativeHatch(
      StefiHatchPath.AuthLoginOptions,
      """{"device_id":${q(getDeviceId())},"waterfall_id":${q(waterfallId)}${if (!contactPoint.isNullOrBlank()) ""","contact_point":${q(contactPoint)}""" else ""}}""",
    ) { code, raw ->
      HatchAuthOutcome.Success(jsonCodec.decodeFromString<AuthLoginOptionsResponseJson>(raw), code, raw)
    }

  suspend fun nativeSendOtp(
    contactPoint: String,
    region: String,
    authState: String? = null,
  ): HatchAuthOutcome<AuthSendOtpResponseJson> =
    postNativeHatch(
      StefiHatchPath.AuthSendOtp,
      jsonCodec.encodeToString(
        AuthSendOtpRequestJson(
          authState = authState,
          contactPoint = contactPoint.trim(),
          deviceId = getDeviceId(),
          region = region,
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthSendOtpResponseJson>(raw)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeSendSavedAccountOtp(accountId: String): HatchAuthOutcome<AuthSendOtpResponseJson> =
    postNativeHatch(
      StefiHatchPath.AuthSendSavedAccountOtp,
      jsonCodec.encodeToString(AuthSendSavedOtpRequestJson(accountId = accountId, deviceId = getDeviceId(), waterfallId = waterfallId)),
    ) { code, raw ->
      HatchAuthOutcome.Success(jsonCodec.decodeFromString<AuthSendOtpResponseJson>(raw), code, raw)
    }

  suspend fun nativeConfirmOtp(
    otpCode: String,
    authState: String?,
    rememberDevice: Boolean,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthConfirmOtp,
      jsonCodec.encodeToString(
        AuthConfirmOtpRequestJson(
          authState = authState,
          deviceId = getDeviceId(),
          otpCode = otpCode.trim(),
          waterfallId = waterfallId,
          rememberDevice = rememberDevice,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeConfirmPassword(
    contactPoint: String?,
    password: String,
    authState: String?,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthConfirmPassword,
      jsonCodec.encodeToString(
        AuthConfirmPasswordRequestJson(
          authState = authState,
          contactPoint = contactPoint?.trim(),
          password = password,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, contactPoint)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeConfirmPasskey(
    credentialJson: String,
    authState: String?,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthConfirmPasskey,
      jsonCodec.encodeToString(
        AuthConfirmPasskeyRequestJson(
          authState = authState,
          credentialJson = credentialJson,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeSelectAccount(
    accountId: String,
    authState: String?,
    rememberDevice: Boolean,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthSelectAccount,
      jsonCodec.encodeToString(
        AuthSelectAccountRequestJson(
          authState = authState,
          accountId = accountId,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
          rememberDevice = rememberDevice,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeTwoFactorSendCode(
    authState: String?,
    method: String?,
  ): HatchAuthOutcome<Unit> =
    postNativeHatch(
      StefiHatchPath.AuthTwoFactorSendCode,
      jsonCodec.encodeToString(
        AuthTwoFactorSendCodeRequestJson(
          authState = authState,
          method = method,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
      allowEmpty2xx = true,
    ) { code, raw ->
      HatchAuthOutcome.Success(Unit, code, raw)
    }

  suspend fun nativeTwoFactorConfirm(
    codeStr: String,
    authState: String?,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthTwoFactorConfirm,
      jsonCodec.encodeToString(
        AuthTwoFactorConfirmRequestJson(
          authState = authState,
          code = codeStr.trim(),
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeSsoExchange(
    provider: String,
    idToken: String,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthSsoExchange,
      jsonCodec.encodeToString(
        AuthSsoExchangeRequestJson(
          provider = provider,
          idToken = idToken,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeCancelDeletion(authState: String?): HatchAuthOutcome<AuthCredentialsJson> =
    postNativeHatch(
      StefiHatchPath.AuthCancelDeletion,
      jsonCodec.encodeToString(
        AuthCancelDeletionRequestJson(
          authState = authState,
          deviceId = getDeviceId(),
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(raw)
      persistCredentialsIfPresent("native", parsed, null)
      HatchAuthOutcome.Success(parsed, code, raw)
    }

  suspend fun nativeRegisterCompletion(
    contactPoint: String,
    firstName: String,
    lastName: String,
    dateOfBirth: String,
    password: String?,
    region: String,
    completionHandle: String?,
    tosContentVersion: String,
    isLinked: Boolean = false,
  ): HatchAuthOutcome<AuthRegisterCompletionResponseJson> {
    val path = if (isLinked) StefiHatchPath.AuthRegisterCompletionLinked else StefiHatchPath.AuthRegisterCompletion
    return postNativeHatch(
      path,
      jsonCodec.encodeToString(
        AuthRegisterCompletionRequestJson(
          completionHandle = completionHandle,
          contactPoint = contactPoint.trim(),
          dateOfBirth = dateOfBirth.trim(),
          deviceId = getDeviceId(),
          firstName = firstName.trim(),
          lastName = lastName.trim(),
          password = password?.takeIf { it.isNotBlank() },
          region = region,
          tosContentVersion = tosContentVersion.ifBlank { "v1" },
          waterfallId = waterfallId,
        )
      ),
    ) { code, raw ->
      val parsed = jsonCodec.decodeFromString<AuthRegisterCompletionResponseJson>(raw)
      if (!parsed.abraAccessToken.isNullOrBlank()) {
        abraTokenOnly = parsed.abraAccessToken
        bearerToken = parsed.abraAccessToken
      } else if (!parsed.frlAccessToken.isNullOrBlank()) {
        bearerToken = parsed.frlAccessToken
      }
      runBlocking {
        sessionStore.saveAuthCredentials(
          authChannel = "native",
          frlAccountId = parsed.frlAccountId,
          frlAccessToken = parsed.frlAccessToken,
          abraUserId = parsed.abraUserId,
          abraAccessToken = parsed.abraAccessToken,
          refreshToken = parsed.refreshToken,
          contactPoint = contactPoint.trim(),
          region = region,
        )
      }
      HatchAuthOutcome.Success(parsed, code, raw)
    }
  }

  private suspend inline fun <T> postNativeHatch(
    stefiPath: StefiHatchPath,
    payloadJson: String,
    allowEmpty2xx: Boolean = false,
    crossinline decode: (code: Int, rawBody: String) -> HatchAuthOutcome<T>,
  ): HatchAuthOutcome<T> =
    withContext(Dispatchers.IO) {
      val url = "$BASE_HATCH_API_URL${stefiPath.path}"
      val request =
        Request.Builder()
          .url(url)
          .post(payloadJson.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      try {
        httpClient.newCall(request).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (resp.isSuccessful) {
            if (body.isBlank() && !allowEmpty2xx) {
              return@withContext HatchAuthOutcome.Failure(HatchAuthProblem.ResponseMissingBody(resp.code))
            }
            return@withContext try {
              decode(resp.code, body)
            } catch (t: Throwable) {
              HatchAuthOutcome.Failure(
                HatchAuthProblem.ServerFailure(
                  message = "Decode error: ${t.message ?: t.javaClass.simpleName}",
                  httpStatus = resp.code,
                  rawBody = body,
                )
              )
            }
          } else {
            val probJson = runCatching { jsonCodec.decodeFromString<HatchProblemJson>(body) }.getOrNull()
            val mapped =
              if (probJson != null && (!probJson.type.isNullOrBlank() || !probJson.title.isNullOrBlank() || !probJson.detail.isNullOrBlank())) {
                HatchAuthProblem.fromProblemJson(resp.code, probJson, body)
              } else {
                HatchAuthProblem.ServerFailure(
                  message = "HTTP ${resp.code} ${resp.message}".trim() + if (body.isNotBlank()) "\n${body.take(260)}" else "",
                  httpStatus = resp.code,
                  rawBody = body,
                )
              }
            return@withContext HatchAuthOutcome.Failure(mapped)
          }
        }
      } catch (e: IOException) {
        HatchAuthOutcome.Failure(HatchAuthProblem.Network("${e.javaClass.simpleName}: ${e.message ?: "Network error"}"))
      }
    }

  // ==================== 2. MUSE WEB AUTH BRIDGE (muse.ai + auth.meta.com) ====================

  suspend fun initializeWebSession(): HatchAuthOutcome<WebRestartAuthResponse> =
    withContext(Dispatchers.IO) {
      try {
        httpClient.newCall(
          Request.Builder()
            .url("$BASE_MUSE_URL/")
            .get()
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()
        ).execute().use { resp ->
          if (resp.isSuccessful) {
            lastLandingReferer = resp.request.url.toString()
          }
        }
      } catch (e: IOException) {
        return@withContext HatchAuthOutcome.Failure(HatchAuthProblem.Network(e.message ?: "Failed loading muse.ai"))
      }

      val restartUrl = "$BASE_MUSE_URL/api/auth/native/restart"
      val request =
        Request.Builder()
          .url(restartUrl)
          .post("{}".toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .header("Referer", lastLandingReferer)
          .build()

      executeWebJson(request) { code, body ->
        val parsed = runCatching { jsonCodec.decodeFromString<WebRestartAuthResponse>(body) }.getOrElse { WebRestartAuthResponse() }
        val tok = parsed.csrfToken?.takeIf { it.isNotBlank() }
          ?: cookieJar.getCookieValue("hatch_native_auth_csrf", "muse.ai")?.substringBefore(".")
        if (!tok.isNullOrBlank()) {
          nativeCsrfToken = tok
          runBlocking { sessionStore.saveAuthCredentials(nativeCsrf = tok) }
        }
        HatchAuthOutcome.Success(parsed, code, body)
      }
    }

  suspend fun webSendOtp(contactPoint: String, region: String): HatchAuthOutcome<WebSendOtpResponse> =
    withContext(Dispatchers.IO) {
      if (resolveActiveCsrfToken().isNullOrBlank()) {
        val initRes = initializeWebSession()
        if (initRes is HatchAuthOutcome.Failure) return@withContext initRes
      }
      val payload = jsonCodec.encodeToString(WebSendOtpRequest(contactPoint = contactPoint.trim(), region = region))
      val req =
        Request.Builder()
          .url("$BASE_MUSE_URL/api/auth/native/send-otp")
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      executeWebJson(req) { code, body ->
        HatchAuthOutcome.Success(jsonCodec.decodeFromString<WebSendOtpResponse>(body), code, body)
      }
    }

  suspend fun webConfirmOtp(otpCode: String, rememberDevice: Boolean): HatchAuthOutcome<AuthCredentialsJson> =
    withContext(Dispatchers.IO) {
      val payload = jsonCodec.encodeToString(WebConfirmOtpRequest(otpCode = otpCode.trim(), rememberDevice = rememberDevice))
      val req =
        Request.Builder()
          .url("$BASE_MUSE_URL/api/auth/native/confirm-otp")
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      executeWebJson(req) { code, body ->
        val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(body)
        persistCredentialsIfPresent("web", parsed, null)
        HatchAuthOutcome.Success(parsed, code, body)
      }
    }

  suspend fun webSelectAccount(accountId: String, rememberDevice: Boolean): HatchAuthOutcome<AuthCredentialsJson> =
    withContext(Dispatchers.IO) {
      val payload = jsonCodec.encodeToString(WebSelectAccountRequest(accountId = accountId, rememberDevice = rememberDevice))
      val req =
        Request.Builder()
          .url("$BASE_MUSE_URL/api/auth/native/select-account")
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      executeWebJson(req) { code, body ->
        val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(body)
        persistCredentialsIfPresent("web", parsed, null)
        HatchAuthOutcome.Success(parsed, code, body)
      }
    }

  suspend fun webRegisterCompletion(
    contactPoint: String,
    firstName: String,
    lastName: String,
    dob: String,
    tosVersion: String,
    rememberDevice: Boolean,
    region: String,
  ): HatchAuthOutcome<AuthCredentialsJson> =
    withContext(Dispatchers.IO) {
      val payload =
        jsonCodec.encodeToString(
          WebRegisterCompletionRequest(
            dateOfBirth = dob.trim(),
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            tosContentVersion = tosVersion.ifBlank { "v1" },
            rememberDevice = rememberDevice,
          )
        )
      val req =
        Request.Builder()
          .url("$BASE_MUSE_URL/api/auth/native/register-completion")
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      executeWebJson(req) { code, body ->
        val parsed = jsonCodec.decodeFromString<AuthCredentialsJson>(body)
        persistCredentialsIfPresent("web", parsed, contactPoint, region)
        HatchAuthOutcome.Success(parsed, code, body)
      }
    }

  data class BootstrapOutcome(
    val statusCode: Int,
    val finalUrl: String,
    val isGeoGated: Boolean,
  )

  suspend fun bootstrapMetaSession(frlAccessToken: String): HatchAuthOutcome<BootstrapOutcome> =
    withContext(Dispatchers.IO) {
      val form = FormBody.Builder().add("frl_access_token", frlAccessToken).build()
      val req =
        Request.Builder()
          .url("$META_AUTH_URL/hatch/session/bootstrap/")
          .post(form)
          .header("Content-Type", "application/x-www-form-urlencoded")
          .header("Origin", BASE_MUSE_URL)
          .header("Referer", "$BASE_MUSE_URL/")
          .build()

      try {
        httpClient.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          val finalUrl = resp.request.url.toString()
          if (resp.isSuccessful) {
            lastPostAuthReferer = finalUrl
            val isGate =
              finalUrl.contains("/access", ignoreCase = true) ||
                body.contains(""""isGeoGated":true""") ||
                body.contains("Join the waitlist for Muse", ignoreCase = true)
            HatchAuthOutcome.Success(BootstrapOutcome(resp.code, finalUrl, isGate), resp.code, body)
          } else {
            HatchAuthOutcome.Failure(HatchAuthProblem.ServerFailure("Bootstrap HTTP ${resp.code}", resp.code, rawBody = body))
          }
        }
      } catch (e: IOException) {
        HatchAuthOutcome.Failure(HatchAuthProblem.Network(e.message ?: "Bootstrap network error"))
      }
    }

  suspend fun runPostLoginChecks(): List<PostLoginCallResult> =
    listOf(
      execSimple("Consent Status", "GET", "$BASE_MUSE_URL/api/consent/status", null),
      execSimple("Save Account", "POST", "$BASE_MUSE_URL/api/auth/save-account", null),
      execSimple("Auth Check", "POST", "$BASE_MUSE_URL/api/auth/check", null),
      execSimple("Stateful Sharing", "POST", "$BASE_MUSE_URL/api/hatch/stateful-sharing", """{"enabled":false}"""),
      execSimple("Link Shim Info", "GET", "$BASE_MUSE_URL/api/hatch/trpc/links.getLinkShimInfo", null),
      execSimple("Feature Invites", "GET", "$BASE_MUSE_URL/api/hatch/feature-invites/mine", null),
    )

  private suspend fun execSimple(
    label: String,
    method: String,
    url: String,
    bodyJson: String?,
  ): PostLoginCallResult =
    withContext(Dispatchers.IO) {
      val builder = Request.Builder().url(url).header("Referer", lastPostAuthReferer)
      if (method == "POST") {
        if (bodyJson != null) {
          builder.post(bodyJson.toRequestBody(jsonMediaType)).header("Content-Type", "application/json")
        } else {
          builder.post(ByteArray(0).toRequestBody(null, 0, 0))
        }
      } else {
        builder.get()
      }
      try {
        httpClient.newCall(builder.build()).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          PostLoginCallResult(
            label = label,
            method = method,
            endpoint = url,
            statusCode = resp.code,
            rawBody = raw.ifBlank { "(empty)" },
            errorMessage = if (resp.isSuccessful) null else "HTTP ${resp.code} ${resp.message}".trim(),
          )
        }
      } catch (e: IOException) {
        PostLoginCallResult(
          label = label,
          method = method,
          endpoint = url,
          statusCode = null,
          rawBody = null,
          errorMessage = e.message ?: e.javaClass.simpleName,
        )
      }
    }

  private inline fun <T> executeWebJson(
    request: Request,
    decode: (code: Int, body: String) -> HatchAuthOutcome<T>,
  ): HatchAuthOutcome<T> {
    return try {
      httpClient.newCall(request).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (resp.isSuccessful) {
          if (body.isBlank()) HatchAuthOutcome.Failure(HatchAuthProblem.ResponseMissingBody(resp.code))
          else try {
            decode(resp.code, body)
          } catch (t: Throwable) {
            HatchAuthOutcome.Failure(HatchAuthProblem.ServerFailure("Decode error: ${t.message}", resp.code, rawBody = body))
          }
        } else {
          val prob = runCatching { jsonCodec.decodeFromString<HatchProblemJson>(body) }.getOrNull()
          if (prob != null && (!prob.type.isNullOrBlank() || !prob.detail.isNullOrBlank())) {
            HatchAuthOutcome.Failure(HatchAuthProblem.fromProblemJson(resp.code, prob, body))
          } else {
            HatchAuthOutcome.Failure(HatchAuthProblem.ServerFailure("HTTP ${resp.code}: ${body.take(240)}", resp.code, rawBody = body))
          }
        }
      }
    } catch (e: IOException) {
      HatchAuthOutcome.Failure(HatchAuthProblem.Network(e.message ?: e.javaClass.simpleName))
    }
  }

  private fun persistCredentialsIfPresent(
    channel: String,
    creds: AuthCredentialsJson,
    contactPoint: String?,
    region: String? = null,
  ) {
    val frlToken = creds.frlAccessToken ?: creds.authMetaSession?.frlAccessToken
    val frlId = creds.frlAccountId ?: creds.authMetaSession?.frlAccountId
    val abraToken = creds.abraAccessToken ?: creds.authMetaSession?.abraAccessToken
    val abraId = creds.abraUserId ?: creds.authMetaSession?.abraUserId

    if (!abraToken.isNullOrBlank()) {
      abraTokenOnly = abraToken
      bearerToken = abraToken
    } else if (!frlToken.isNullOrBlank()) {
      bearerToken = frlToken
    }

    runBlocking {
      sessionStore.saveAuthCredentials(
        authChannel = channel,
        frlAccountId = frlId,
        frlAccessToken = frlToken,
        abraUserId = abraId,
        abraAccessToken = abraToken,
        refreshToken = creds.refreshToken,
        userId = creds.userId,
        contactPoint = contactPoint,
        region = region,
      )
    }
  }

  private fun isHatchApiHost(url: HttpUrl): Boolean =
    url.host.equals("hatch-api.meta.ai", ignoreCase = true)

  private fun isMuseHost(url: HttpUrl): Boolean =
    url.host.equals("muse.ai", ignoreCase = true) || url.host.endsWith(".muse.ai", ignoreCase = true)

  private fun q(value: String): String =
    buildString {
      append('"')
      for (c in value) {
        when (c) {
          '"' -> append("\\\"")
          '\\' -> append("\\\\")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(c)
        }
      }
      append('"')
    }

  companion object {
    const val BASE_HATCH_API_URL = "https://hatch-api.meta.ai"
    const val BASE_MUSE_URL = "https://muse.ai"
    const val META_AUTH_URL = "https://auth.meta.com"
    private const val ANDROID_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
  }
}

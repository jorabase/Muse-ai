package com.example.network

import android.content.Context
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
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
import okhttp3.Response

class MuseAuthRepository(context: Context) {

  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)

  val cookieJar = PersistentCookieJar(appContext)
  val inspectorStore = HttpInspectorStore()

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
  }

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  @Volatile
  private var waterfallId: String = loadOrCreateWaterfallId()

  @Volatile
  private var htmlExtractedCsrf: String? = prefs.getString(KEY_HTML_CSRF, null)

  @Volatile
  private var currentFlow: String = "login"

  private val headerInterceptor = Interceptor { chain ->
    val original = chain.request()
    val builder =
      original
        .newBuilder()
        .header("User-Agent", ANDROID_CHROME_USER_AGENT)
        .header("Accept-Language", "en-US,en;q=0.9")

    if (isMuseHost(original.url)) {
      val isApiCall = original.url.encodedPath.startsWith("/api/")
      if (isApiCall) {
        builder.header("Origin", BASE_MUSE_URL)
        builder.header("Referer", "$BASE_MUSE_URL/")
        builder.header("x-hatch-waterfall-id", waterfallId)
        builder.header("x-hatch-caa-reg-entry-point", ENTRY_POINT)
        builder.header("Sec-Fetch-Site", "same-origin")
        builder.header("Sec-Fetch-Mode", "cors")
        builder.header("Sec-Fetch-Dest", "empty")

        val csrf = resolveActiveCsrfToken()
        if (!csrf.isNullOrBlank()) {
          builder.header("x-hatch-csrf-token", csrf)
        }
        if (original.header("Accept") == null) {
          builder.header("Accept", "application/json, text/plain, */*")
        }
      } else {
        builder.header("Sec-Fetch-Site", "none")
        builder.header("Sec-Fetch-Mode", "navigate")
        builder.header("Sec-Fetch-Dest", "document")
        builder.header("Upgrade-Insecure-Requests", "1")
      }
    }

    chain.proceed(builder.build())
  }

  private val client: OkHttpClient =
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

  fun getWaterfallId(): String = waterfallId

  fun resolveActiveCsrfToken(): String? =
    cookieJar.getCookieValue("hatch_native_auth_csrf", "muse.ai")?.takeIf { it.isNotBlank() }
      ?: htmlExtractedCsrf?.takeIf { it.isNotBlank() }

  fun getSavedFrlAccountId(): String? = prefs.getString(KEY_FRL_ACCOUNT_ID, null)

  fun getSavedEmail(): String = prefs.getString(KEY_SAVED_EMAIL, "") ?: ""

  fun clearSession() {
    cookieJar.clearAll()
    htmlExtractedCsrf = null
    waterfallId = UUID.randomUUID().toString()
    prefs.edit().clear().putString(KEY_WATERFALL_ID, waterfallId).apply()
  }

  fun clearInspectorLogs() {
    inspectorStore.clear()
  }

  /**
   * Step 0: GET https://muse.ai/ to populate datr, hatch_native_auth_csrf,
   * hatch_native_auth_temp, hatch_native_auth_device and extract CSRF token.
   */
  suspend fun initializeSession(): ApiCallOutcome<String?> =
    withContext(Dispatchers.IO) {
      val primaryOutcome = fetchPageForCsrf("$BASE_MUSE_URL/")
      if (primaryOutcome is ApiCallOutcome.Success && resolveActiveCsrfToken().isNullOrBlank()) {
        val loginOutcome = fetchPageForCsrf("$BASE_MUSE_URL/login")
        if (loginOutcome is ApiCallOutcome.Success && !resolveActiveCsrfToken().isNullOrBlank()) {
          return@withContext loginOutcome
        }
      }
      primaryOutcome
    }

  private fun fetchPageForCsrf(url: String): ApiCallOutcome<String?> {
    val request =
      Request.Builder()
        .url(url)
        .get()
        .header(
          "Accept",
          "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
        )
        .build()

    return executeRawCall(url, request) { code, bodyText ->
      val cookieCsrf = cookieJar.getCookieValue("hatch_native_auth_csrf", "muse.ai")
      val parsedHtmlCsrf = extractCsrfFromHtml(bodyText)
      val resolved = cookieCsrf ?: parsedHtmlCsrf
      if (!parsedHtmlCsrf.isNullOrBlank()) {
        htmlExtractedCsrf = parsedHtmlCsrf
        prefs.edit().putString(KEY_HTML_CSRF, parsedHtmlCsrf).apply()
      }
      ApiCallOutcome.Success(resolved, code, bodyText)
    }
  }

  /**
   * Step 1: POST https://muse.ai/api/auth/native/send-otp + CAA telemetry events.
   */
  suspend fun sendOtp(email: String, region: String): ApiCallOutcome<SendOtpResponse> =
    withContext(Dispatchers.IO) {
      val trimmedEmail = email.trim()
      prefs.edit().putString(KEY_SAVED_EMAIL, trimmedEmail).apply()

      // Ensure CSRF/session cookies exist before calling send-otp
      if (resolveActiveCsrfToken().isNullOrBlank()) {
        initializeSession()
      }

      val payload = json.encodeToString(SendOtpRequest(contactPoint = trimmedEmail, region = region))
      val url = "$BASE_MUSE_URL/api/auth/native/send-otp"
      val request =
        Request.Builder()
          .url(url)
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      val outcome =
        executeRawCall(url, request) { code, bodyText ->
          val parsed =
            runCatching { json.decodeFromString<SendOtpResponse>(bodyText) }
              .getOrElse { SendOtpResponse() }
          currentFlow = parsed.flow ?: "login"
          ApiCallOutcome.Success(parsed, code, bodyText)
        }

      // Send real CAA telemetry events as specified
      postCaaEvent("contactpoint_continue_clicked")
      if (outcome is ApiCallOutcome.Success) {
        postCaaEvent("otp_page_shown")
      }
      outcome
    }

  /**
   * Step 2: POST https://muse.ai/api/auth/native/confirm-otp + CAA telemetry events.
   */
  suspend fun confirmOtp(
    otpCode: String,
    rememberDevice: Boolean,
  ): ApiCallOutcome<ConfirmOtpResponse> =
    withContext(Dispatchers.IO) {
      postCaaEvent("login_button_clicked")
      postCaaEvent("login_attempt")

      val payload =
        json.encodeToString(
          ConfirmOtpRequest(
            otpCode = otpCode.trim(),
            rememberDevice = rememberDevice,
            supportsMuseLinkTransparency = true,
            securityKeyRelatedOrigins = true,
          )
        )
      val url = "$BASE_MUSE_URL/api/auth/native/confirm-otp"
      val request =
        Request.Builder()
          .url(url)
          .post(payload.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()

      val outcome =
        executeRawCall(url, request) { code, bodyText ->
          val parsed =
            runCatching { json.decodeFromString<ConfirmOtpResponse>(bodyText) }
              .getOrElse { ConfirmOtpResponse() }
          val accountId = parsed.authMetaSession?.frlAccountId
          if (!accountId.isNullOrBlank()) {
            prefs.edit().putString(KEY_FRL_ACCOUNT_ID, accountId).apply()
          }
          ApiCallOutcome.Success(parsed, code, bodyText)
        }

      if (outcome is ApiCallOutcome.Success) {
        postCaaEvent("login_success")
      }
      outcome
    }

  /**
   * Step 3: POST https://auth.meta.com/hatch/session/bootstrap/ with frl_access_token
   * following 302 redirect to https://auth.meta.com/oidc/callback/?code=...&state=... and back to muse.ai.
   */
  suspend fun bootstrapMetaSession(frlAccessToken: String): ApiCallOutcome<Pair<Int, String>> =
    withContext(Dispatchers.IO) {
      val url = "$META_AUTH_URL/hatch/session/bootstrap/"
      val formBody = FormBody.Builder().add("frl_access_token", frlAccessToken).build()

      val request =
        Request.Builder()
          .url(url)
          .post(formBody)
          .header("Content-Type", "application/x-www-form-urlencoded")
          .header("Origin", BASE_MUSE_URL)
          .header("Referer", "$BASE_MUSE_URL/")
          .build()

      try {
        client.newCall(request).execute().use { response ->
          val bodyText = response.body?.string().orEmpty()
          val finalUrl = response.request.url.toString()
          if (response.isSuccessful) {
            ApiCallOutcome.Success(response.code to finalUrl, response.code, bodyText)
          } else {
            ApiCallOutcome.Failure(
              MuseApiErrorDetail(
                endpoint = url,
                statusCode = response.code,
                statusMessage = response.message.ifBlank { "HTTP ${response.code}" },
                rawBody = bodyText.ifBlank { "(empty response body)" },
              )
            )
          }
        }
      } catch (e: IOException) {
        ApiCallOutcome.Failure(
          MuseApiErrorDetail(
            endpoint = url,
            statusCode = null,
            statusMessage = e.javaClass.simpleName,
            rawBody = e.message ?: e.toString(),
          )
        )
      }
    }

  /**
   * Step 4: Post-login API calls executed sequentially against production endpoints.
   */
  suspend fun fetchConsentStatus(): PostLoginCallResult =
    executePostLoginEndpoint(
      label = "Consent Status",
      method = "GET",
      url = "$BASE_MUSE_URL/api/consent/status",
      jsonBody = null,
    )

  suspend fun saveAccount(): PostLoginCallResult =
    executePostLoginEndpoint(
      label = "Save Account",
      method = "POST",
      url = "$BASE_MUSE_URL/api/auth/save-account",
      jsonBody = "{}",
    )

  suspend fun statefulSharing(): PostLoginCallResult =
    executePostLoginEndpoint(
      label = "Stateful Sharing",
      method = "POST",
      url = "$BASE_MUSE_URL/api/hatch/stateful-sharing",
      jsonBody = "{}",
    )

  suspend fun wakeVm(): PostLoginCallResult {
    val wakePayload =
      json.encodeToString(
        VmWakeRequest(
          vmId = UUID.randomUUID().toString(),
          retryCount = 0,
          connectAttemptId = UUID.randomUUID().toString(),
          wakeTrigger = "mount",
          openId = UUID.randomUUID().toString(),
          awayMs = 0L,
        )
      )
    return executePostLoginEndpoint(
      label = "VM Wake",
      method = "POST",
      url = "$BASE_MUSE_URL/api/hatch/vm/wake",
      jsonBody = wakePayload,
    )
  }

  private suspend fun postCaaEvent(eventName: String) {
    val url = "$BASE_MUSE_URL/api/auth/caa-events"
    val payload =
      json.encodeToString(
        CaaEventRequest(
          event = eventName,
          entryPoint = ENTRY_POINT,
          waterfallId = waterfallId,
          flow = currentFlow,
        )
      )
    val request =
      Request.Builder()
        .url(url)
        .post(payload.toRequestBody(jsonMediaType))
        .header("Content-Type", "application/json")
        .build()

    runCatching {
      client.newCall(request).execute().use { response ->
        response.body?.string()
      }
    }
  }

  private suspend fun executePostLoginEndpoint(
    label: String,
    method: String,
    url: String,
    jsonBody: String?,
  ): PostLoginCallResult =
    withContext(Dispatchers.IO) {
      val builder = Request.Builder().url(url)
      if (method == "POST") {
        builder.post((jsonBody ?: "{}").toRequestBody(jsonMediaType))
        builder.header("Content-Type", "application/json")
      } else {
        builder.get()
      }

      try {
        client.newCall(builder.build()).execute().use { response ->
          val rawBody = response.body?.string().orEmpty()
          PostLoginCallResult(
            label = label,
            method = method,
            endpoint = url,
            statusCode = response.code,
            rawBody = rawBody.ifBlank { "(empty)" },
            errorMessage =
              if (response.isSuccessful) null else "HTTP ${response.code} ${response.message}".trim(),
            isLoading = false,
          )
        }
      } catch (e: IOException) {
        PostLoginCallResult(
          label = label,
          method = method,
          endpoint = url,
          statusCode = null,
          rawBody = null,
          errorMessage = "${e.javaClass.simpleName}: ${e.message}",
          isLoading = false,
        )
      }
    }

  private inline fun <T> executeRawCall(
    endpoint: String,
    request: Request,
    onSuccess: (statusCode: Int, bodyText: String) -> ApiCallOutcome<T>,
  ): ApiCallOutcome<T> {
    return try {
      client.newCall(request).execute().use { response: Response ->
        val bodyText = response.body?.string().orEmpty()
        if (response.isSuccessful) {
          onSuccess(response.code, bodyText)
        } else {
          ApiCallOutcome.Failure(
            MuseApiErrorDetail(
              endpoint = endpoint,
              statusCode = response.code,
              statusMessage = response.message.ifBlank { "HTTP ${response.code}" },
              rawBody = bodyText.ifBlank { "(empty response body)" },
            )
          )
        }
      }
    } catch (e: IOException) {
      ApiCallOutcome.Failure(
        MuseApiErrorDetail(
          endpoint = endpoint,
          statusCode = null,
          statusMessage = e.javaClass.simpleName,
          rawBody = e.message ?: e.toString(),
        )
      )
    }
  }

  private fun extractCsrfFromHtml(html: String): String? {
    if (html.isBlank()) return null
    val patterns =
      listOf(
        Regex("""hatch_native_auth_csrf["']?\s*[:=]\s*["']([A-Za-z0-9_\-:.]+)["']"""),
        Regex("""\\?"csrf_token\\?"\s*:\s*\\?"([^"\\]+)\\?""""),
        Regex("""\\?"csrfToken\\?"\s*:\s*\\?"([^"\\]+)\\?""""),
        Regex("""<meta[^>]+name=["']csrf-token["'][^>]+content=["']([^"']+)["']"""),
        Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+name=["']csrf-token["']"""),
      )
    for (regex in patterns) {
      val match = regex.find(html)?.groupValues?.getOrNull(1)
      if (!match.isNullOrBlank()) return match
    }
    return null
  }

  private fun isMuseHost(url: HttpUrl): Boolean =
    url.host.equals("muse.ai", ignoreCase = true) ||
      url.host.endsWith(".muse.ai", ignoreCase = true)

  private fun loadOrCreateWaterfallId(): String {
    val existing = prefs.getString(KEY_WATERFALL_ID, null)
    if (!existing.isNullOrBlank()) return existing
    val created = UUID.randomUUID().toString()
    prefs.edit().putString(KEY_WATERFALL_ID, created).apply()
    return created
  }

  companion object {
    private const val BASE_MUSE_URL = "https://muse.ai"
    private const val META_AUTH_URL = "https://auth.meta.com"
    private const val ENTRY_POINT = "login_home"
    private const val ANDROID_CHROME_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private const val PREFS_SESSION = "muse_auth_session_meta"
    private const val KEY_WATERFALL_ID = "waterfall_id"
    private const val KEY_HTML_CSRF = "html_csrf"
    private const val KEY_FRL_ACCOUNT_ID = "frl_account_id"
    private const val KEY_SAVED_EMAIL = "saved_email"
  }
}

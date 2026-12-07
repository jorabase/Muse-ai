package com.example.network.hatch

import com.example.network.auth.HatchAuthRepository
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Exact gateway lease & wake models from Part 5 §3 (FetchLeasedVmV2ResponseJson / WakeVmRequestJson).
 */
@Serializable
data class VmEntryV2Json(
  @SerialName("vm_id") val vmId: String? = null,
  @SerialName("vmName") val vmName: String? = null,
  @SerialName("vm_ws_url") val vmWsUrl: String? = null,
  @SerialName("endpoint_url") val endpointUrl: String? = null,
  @SerialName("gateway_url") val gatewayUrl: String? = null,
  @SerialName("vm_auth_token") val vmAuthToken: String? = null,
  @SerialName("vm_notary_tokens") val vmNotaryTokens: List<String> = emptyList(),
  @SerialName("notary_token_expiration_ts") val notaryTokenExpirationTs: Long? = null,
  @SerialName("migration_state") val migrationState: String? = null,
  val status: String? = null,
)

@Serializable
data class CvmEligibilityJson(
  val state: String? = null,
)

@Serializable
data class FetchLeasedVmV2ResponseJson(
  @SerialName("vm_list") val vmList: List<VmEntryV2Json> = emptyList(),
  @SerialName("error_title") val errorTitle: String? = null,
  @SerialName("error_summary") val errorSummary: String? = null,
  @SerialName("backend_error_code") val backendErrorCode: String? = null,
  @SerialName("retry_after_ms") val retryAfterMs: Long = 0L,
  @SerialName("max_retry_count") val maxRetryCount: Int = 0,
  @SerialName("cvm_eligibility") val cvmEligibility: CvmEligibilityJson? = null,
  @SerialName("vm_lease_attestation_requested") val vmLeaseAttestationRequested: Boolean = false,
)

data class HatchVmBootstrap(
  val vmId: String,
  val gatewayUrl: String,
  val authToken: String,
  val notaryToken: String?,
  val accessToken: String?,
  val locale: String,
  val maxRetryCount: Int = 10,
  val retryAfterMs: Long = 2000L,
) {
  fun websocketUrl(): String {
    val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
    val sb = StringBuilder("wss://hatch.metaaivm.com/v1/noise?")
    sb.append("vm_id=").append(enc(vmId))
    sb.append("&auth_token=").append(enc(authToken))
    sb.append("&app_id=hatch-web")
    sb.append("&app_version=2")
    sb.append("&request_id=").append(enc(UUID.randomUUID().toString()))
    if (!notaryToken.isNullOrBlank()) {
      sb.append("&notary_token=").append(enc(notaryToken))
    }
    return sb.toString()
  }
}

class HatchBootstrapException(
  message: String,
  val isGeoGatedOrWaitlist: Boolean = false,
  val isVmStarting: Boolean = false,
  val problemCode: String? = null,
) : RuntimeException(message)

/**
 * Discovers the user's Confidential VM via:
 * 1) `GET /api/session?vm_state=live`
 * 2) `GET https://hatch-api.meta.ai/hatch/fetch_vms` (FetchLeasedVmV2ResponseJson)
 * 3) `GET https://muse.ai/` HTML hydration fallback
 * 4) `POST /api/hatch/lease-vm` & `POST https://hatch-api.meta.ai/hatch/lease_vm`
 * Then wakes the VM via `POST /api/hatch/vm/wake` and acquires admission JWT + notary token.
 */
class HatchBootstrap(
  private val authRepository: HatchAuthRepository,
) {
  private val client = authRepository.httpClient
  private val json: Json = authRepository.jsonCodec
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun bootstrap(wakeFirst: Boolean = true): HatchVmBootstrap =
    withContext(Dispatchers.IO) {
      val persisted = authRepository.getPersistedSession()
      val accessToken = fetchAccessToken()
        ?: persisted.abraAccessToken.ifBlank { persisted.frlAccessToken.ifBlank { null } }

      var vmId: String? = null
      var gatewayUrl: String? = null
      var initialAuthToken: String? = null
      var initialNotaryToken: String? = null
      var maxRetryCount = 10
      var retryAfterMs = 2_000L
      var locale = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
      var sessionUnavailableReason: String? = null

      // 1. Official muse.ai /api/session?vm_state=live
      val sessionObj = getSessionJson()
      if (sessionObj != null) {
        vmId = sessionObj.str("vm_id", "vmName")
        gatewayUrl = sessionObj.str("endpoint_url", "gateway_url", "gatewayUrl")
        val status = sessionObj.str("status")
        if (vmId.isNullOrBlank() || status == "none" || status == "unavailable") {
          val issue = sessionObj["vm_resolution_issue"]?.let {
            runCatching { it.jsonObject.str("kind") }.getOrNull()
          }
          sessionUnavailableReason = issue ?: status
        }
      }

      // 2. Native APK route: hatch-api.meta.ai/hatch/fetch_vms
      if (vmId.isNullOrBlank() && !accessToken.isNullOrBlank()) {
        val fetched = fetchLeasedVmsNative(accessToken)
        if (fetched != null) {
          if (fetched.maxRetryCount > 0) maxRetryCount = fetched.maxRetryCount
          if (fetched.retryAfterMs > 0) retryAfterMs = fetched.retryAfterMs
          val firstVm = fetched.vmList.firstOrNull()
          if (firstVm != null) {
            vmId = firstVm.vmId?.takeIf { it.isNotBlank() } ?: firstVm.vmName?.takeIf { it.isNotBlank() }
            gatewayUrl = firstVm.vmWsUrl ?: firstVm.endpointUrl ?: firstVm.gatewayUrl
            initialAuthToken = firstVm.vmAuthToken
            initialNotaryToken = firstVm.vmNotaryTokens.firstOrNull()
          }
        }
      }

      // 3. Fallback: scrape hydrated bootstrap fields from muse.ai/
      if (vmId.isNullOrBlank() || gatewayUrl.isNullOrBlank()) {
        val htmlBootstrap = scrapeHomeHtml()
        if (htmlBootstrap != null) {
          if (htmlBootstrap.isGeoGated) {
            throw HatchBootstrapException(
              "Muse VM access is geo-gated or waitlisted for this IP region. Connect US/CA VPN and retry.",
              isGeoGatedOrWaitlist = true,
            )
          }
          vmId = vmId?.takeIf { it.isNotBlank() } ?: htmlBootstrap.vmName
          gatewayUrl = gatewayUrl?.takeIf { it.isNotBlank() } ?: htmlBootstrap.gatewayUrl
          initialAuthToken = initialAuthToken ?: htmlBootstrap.authToken
          initialNotaryToken = initialNotaryToken ?: htmlBootstrap.notaryToken
          if (!htmlBootstrap.locale.isNullOrBlank()) {
            locale = htmlBootstrap.locale.replace("_", "-")
          }
        }
      }

      // 4. Fallback: lease VM via POST /api/hatch/lease-vm
      if (vmId.isNullOrBlank()) {
        val leaseObj = leaseStandardVm(accessToken)
        if (leaseObj != null) {
          vmId = leaseObj.str("vmName", "vm_id")
          gatewayUrl = leaseObj.str("endpoint_url", "gatewayUrl", "gateway_url")
        }
      }

      val resolvedVmId = vmId?.takeIf { it.isNotBlank() }
        ?: deriveVmIdFromGateway(gatewayUrl)
        ?: throw HatchBootstrapException(
          if (sessionUnavailableReason != null) {
            "Personal Muse VM is currently $sessionUnavailableReason. Tap Reconnect in a few seconds."
          } else {
            "Could not discover your personal Muse VM ID. Verify active login session or US/CA VPN."
          },
          isVmStarting = sessionUnavailableReason != null,
        )

      val resolvedGatewayUrl = gatewayUrl?.takeIf { it.isNotBlank() }
        ?: "wss://$resolvedVmId.metaaivm.com/"

      authRepository.sessionStore.saveGatewayPrefs(
        vmId = resolvedVmId,
        gatewayUrl = resolvedGatewayUrl,
        maxRetryCount = maxRetryCount,
        retryAfterMs = retryAfterMs,
      )

      if (wakeFirst) {
        wakeVm(resolvedVmId, accessToken, retryCount = 0, wakeTrigger = "mount")
      }

      val tokenPair = fetchHatchToken(resolvedGatewayUrl, resolvedVmId, accessToken)
      val finalAuthToken = tokenPair.first ?: initialAuthToken
        ?: throw HatchBootstrapException("Hatch admission token missing from /api/hatch/token response.")
      val finalNotary = tokenPair.second ?: initialNotaryToken ?: fetchNotaryToken(resolvedVmId, accessToken)

      HatchVmBootstrap(
        vmId = resolvedVmId,
        gatewayUrl = resolvedGatewayUrl,
        authToken = finalAuthToken,
        notaryToken = finalNotary,
        accessToken = accessToken,
        locale = locale,
        maxRetryCount = maxRetryCount,
        retryAfterMs = retryAfterMs,
      )
    }

  suspend fun wakeVm(
    vmId: String,
    accessToken: String? = null,
    retryCount: Int = 0,
    wakeTrigger: String = "mount",
  ): Boolean =
    withContext(Dispatchers.IO) {
      val bodyJson =
        """{"vm_id":${q(vmId)},"retry_count":$retryCount,"connect_attempt_id":${q(UUID.randomUUID().toString())},"wake_trigger":${q(wakeTrigger)},"open_id":${q(UUID.randomUUID().toString())},"away_ms":0}"""
      val builder =
        Request.Builder()
          .url("$BASE_MUSE_URL/api/hatch/vm/wake")
          .post(bodyJson.toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
      if (!accessToken.isNullOrBlank()) {
        builder.header("Authorization", "Bearer $accessToken")
      }
      runCatching {
        client.newCall(builder.build()).execute().use { resp ->
          resp.body?.string()
          resp.isSuccessful
        }
      }.getOrDefault(false)
    }

  suspend fun runInitialSetupProbe() = withContext(Dispatchers.IO) {
    runCatching { client.newCall(Request.Builder().url("$BASE_MUSE_URL/?activation_view=setup").get().build()).execute().close() }
    runCatching { client.newCall(Request.Builder().url("$BASE_MUSE_URL/api/consent/status").get().build()).execute().close() }
    runCatching {
      client.newCall(
        Request.Builder()
          .url("$BASE_MUSE_URL/api/hatch/stateful-sharing")
          .post("""{"enabled":false}""".toRequestBody(jsonMediaType))
          .header("Content-Type", "application/json")
          .build()
      ).execute().close()
    }
    runCatching { client.newCall(Request.Builder().url("$BASE_MUSE_URL/api/hatch/trpc/links.getLinkShimInfo").get().build()).execute().close() }
    runCatching { client.newCall(Request.Builder().url("$BASE_MUSE_URL/api/hatch/feature-invites/mine").get().build()).execute().close() }
  }

  private fun fetchAccessToken(): String? {
    runCatching {
      client.newCall(
        Request.Builder()
          .url("$BASE_MUSE_URL/api/auth/save-account")
          .post(ByteArray(0).toRequestBody(null, 0, 0))
          .build()
      ).execute().close()
    }
    val req = Request.Builder()
      .url("$BASE_MUSE_URL/api/auth/check")
      .post(ByteArray(0).toRequestBody(null, 0, 0))
      .build()
    return runCatching {
      client.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) return@use null
        json.parseToJsonElement(raw).jsonObject.str("access_token")
      }
    }.getOrNull()
  }

  private fun fetchLeasedVmsNative(accessToken: String): FetchLeasedVmV2ResponseJson? {
    val req =
      Request.Builder()
        .url("${HatchAuthRepository.BASE_HATCH_API_URL}/hatch/fetch_vms")
        .get()
        .header("Authorization", "Bearer $accessToken")
        .build()
    return runCatching {
      client.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || raw.isBlank()) return@use null
        json.decodeFromString<FetchLeasedVmV2ResponseJson>(raw)
      }
    }.getOrNull()
  }

  private fun getSessionJson(): JsonObject? {
    val req = Request.Builder()
      .url("$BASE_MUSE_URL/api/session?vm_state=live")
      .get()
      .header("Accept", "application/json")
      .build()
    return runCatching {
      client.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || raw.isBlank()) return@use null
        json.parseToJsonElement(raw).jsonObject
      }
    }.getOrNull()
  }

  private data class HtmlScrapeResult(
    val gatewayUrl: String?,
    val vmName: String?,
    val authToken: String?,
    val notaryToken: String?,
    val locale: String?,
    val isGeoGated: Boolean,
  )

  private fun scrapeHomeHtml(): HtmlScrapeResult? {
    val req = Request.Builder()
      .url("$BASE_MUSE_URL/")
      .get()
      .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
      .build()

    return try {
      client.newCall(req).execute().use { resp ->
        val html = resp.body?.string().orEmpty()
        val finalUrl = resp.request.url.toString()
        val normalized = html.replace("&quot;", "\"").replace("\\\"", "\"").replace("\\/", "/")
        val isGeoGated = finalUrl.contains("/access", ignoreCase = true) ||
          normalized.contains("\"isGeoGated\":true") ||
          normalized.contains("Join the waitlist for Muse", ignoreCase = true)

        HtmlScrapeResult(
          gatewayUrl = findJsonStringField(normalized, "gatewayUrl") ?: findJsonStringField(normalized, "activeGatewayUrl"),
          vmName = findJsonStringField(normalized, "vmName") ?: findJsonStringField(normalized, "vm_id"),
          authToken = findJsonStringField(normalized, "authToken"),
          notaryToken = findJsonStringField(normalized, "notaryToken"),
          locale = findJsonStringField(normalized, "viewerLocale"),
          isGeoGated = isGeoGated,
        )
      }
    } catch (_: IOException) {
      null
    }
  }

  private fun leaseStandardVm(accessToken: String?): JsonObject? {
    val builder = Request.Builder()
      .url("$BASE_MUSE_URL/api/hatch/lease-vm")
      .post("""{"vmType":"standard"}""".toRequestBody(jsonMediaType))
      .header("Content-Type", "application/json")
    if (!accessToken.isNullOrBlank()) {
      builder.header("Authorization", "Bearer $accessToken")
    }
    return runCatching {
      client.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || raw.isBlank()) return@use null
        json.parseToJsonElement(raw).jsonObject
      }
    }.getOrNull()
  }

  private fun fetchHatchToken(
    gatewayUrl: String,
    vmId: String,
    accessToken: String?,
  ): Pair<String?, String?> {
    val payload = """{"vmAddress":${q(gatewayUrl)},"vmName":${q(vmId)}}"""
    val builder = Request.Builder()
      .url("$BASE_MUSE_URL/api/hatch/token")
      .post(payload.toRequestBody(jsonMediaType))
      .header("Content-Type", "application/json")
    if (!accessToken.isNullOrBlank()) {
      builder.header("Authorization", "Bearer $accessToken")
    }
    return client.newCall(builder.build()).execute().use { resp ->
      val raw = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw HatchBootstrapException("POST /api/hatch/token failed (${resp.code}): ${raw.take(220)}")
      }
      val obj = json.parseToJsonElement(raw).jsonObject
      val tok = obj.str("token")
      val notary = obj.str("notary_token", "notaryToken")
      tok to notary
    }
  }

  private fun fetchNotaryToken(vmId: String, accessToken: String?): String? {
    val payload = """{"vmName":${q(vmId)}}"""
    val builder = Request.Builder()
      .url("$BASE_MUSE_URL/api/hatch/noise-notary-token")
      .post(payload.toRequestBody(jsonMediaType))
      .header("Content-Type", "application/json")
    if (!accessToken.isNullOrBlank()) {
      builder.header("Authorization", "Bearer $accessToken")
    }
    return runCatching {
      client.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || raw.isBlank()) return@use null
        json.parseToJsonElement(raw).jsonObject.str("notaryToken", "notary_token")
      }
    }.getOrNull()
  }

  private fun deriveVmIdFromGateway(gatewayUrl: String?): String? {
    if (gatewayUrl.isNullOrBlank()) return null
    val host = gatewayUrl.removePrefix("wss://").removePrefix("https://").substringBefore("/")
    return host.substringBefore(".").takeIf { it.isNotBlank() && it != "hatch" }
  }

  private fun findJsonStringField(text: String, field: String): String? {
    val regex = Regex(""""${Regex.escape(field)}"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
    return regex.find(text)?.groupValues?.getOrNull(1)
  }

  private fun JsonObject.str(vararg keys: String): String? {
    for (key in keys) {
      val v = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
      if (!v.isNullOrBlank()) return v
    }
    return null
  }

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
    private const val BASE_MUSE_URL = "https://muse.ai"
  }
}

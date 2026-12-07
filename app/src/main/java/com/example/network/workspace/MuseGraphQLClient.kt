package com.example.network.workspace

import com.example.network.auth.HatchAuthRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.Request

data class GraphQLErrorInfo(
  val code: Int? = null,
  val apiErrorCode: Int? = null,
  val requiresReauth: Boolean = false,
  val isTransient: Boolean = false,
  val isSilent: Boolean = false,
  val severity: String? = null,
  val summary: String? = null,
  val description: String? = null,
) {
  val isSessionInvalid: Boolean
    get() = code == 190 || apiErrorCode == 190 || requiresReauth

  val isCheckpoint: Boolean
    get() = code == 3571065 || apiErrorCode == 3571065
}

data class GraphQLResponse(
  val ok: Boolean,
  val docId: String,
  val friendlyName: String,
  val data: JsonObject? = null,
  val errors: List<GraphQLErrorInfo> = emptyList(),
  val rawBody: String = "",
)

/**
 * Persisted GraphQL client aligned with `AuraGraphQLExecutorFactory` (Part 5 & Part 6).
 * Sends `doc_id` + `variables` to `graph.meta.ai` / `genai-graph.facebook.com`.
 */
class MuseGraphQLClient(
  private val authRepository: HatchAuthRepository,
) {
  private val client = authRepository.httpClient
  private val json = authRepository.jsonCodec

  suspend fun executePersistedQuery(
    friendlyName: String,
    docId: String,
    variables: JsonObject = buildJsonObject { },
    useGenAiHost: Boolean = false,
  ): GraphQLResponse =
    withContext(Dispatchers.IO) {
      val hostUrl = if (useGenAiHost) GENAI_GRAPH_URL else GRAPH_META_AI_URL
      val token = authRepository.currentAbraToken()
      if (token.isNullOrBlank()) {
        return@withContext GraphQLResponse(
          ok = false,
          docId = docId,
          friendlyName = friendlyName,
          errors = listOf(
            GraphQLErrorInfo(
              summary = "ABRA token unavailable on current FRL session.",
              isSilent = true,
            )
          ),
          rawBody = "Skipped $friendlyName: GraphQL requires an ABRA token (current session uses FRL credentials).",
        )
      }
      val formBuilder = FormBody.Builder()
        .add("doc_id", docId)
        .add("fb_api_req_friendly_name", friendlyName)
        .add("variables", variables.toString())
        .add("fb_api_caller_class", "RelayModern")
        .add("access_token", token)

      val reqBuilder = Request.Builder()
        .url(hostUrl)
        .post(formBuilder.build())
        .header("Accept", "application/json")
        .header("X-FB-Friendly-Name", friendlyName)
        .header("Authorization", "Bearer $token")

      try {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
          val dataObj = root?.get("data")?.let { runCatching { it.jsonObject }.getOrNull() }
          val errors = parseErrors(root?.get("errors"))
          val topError = root?.get("error")?.let { runCatching { it.jsonObject }.getOrNull() }
          val allErrors = if (topError != null) errors + parseSingleError(topError) else errors

          GraphQLResponse(
            ok = resp.isSuccessful && allErrors.isEmpty(),
            docId = docId,
            friendlyName = friendlyName,
            data = dataObj,
            errors = allErrors,
            rawBody = raw,
          )
        }
      } catch (e: IOException) {
        GraphQLResponse(
          ok = false,
          docId = docId,
          friendlyName = friendlyName,
          errors = listOf(GraphQLErrorInfo(summary = e.message ?: "GraphQL network failure", isTransient = true)),
          rawBody = e.message.orEmpty(),
        )
      }
    }

  suspend fun fetchDcpProductInfo(): GraphQLResponse =
    executePersistedQuery(
      friendlyName = "DCPProductInfoQuery",
      docId = DOC_DCP_PRODUCT_INFO,
      variables = buildJsonObject {
        put("product_type", "SUBSCRIPTION")
      },
    )

  suspend fun fetchIacProductInfo(): GraphQLResponse =
    executePersistedQuery(
      friendlyName = "IACQueryProductInfo",
      docId = DOC_IAC_PRODUCT_INFO,
      variables = buildJsonObject {
        put("app", "AURA")
      },
    )

  suspend fun fetchMetaPlaceDetails(placeId: String): GraphQLResponse =
    executePersistedQuery(
      friendlyName = "MetaPlaceDetails",
      docId = DOC_META_PLACE_DETAILS,
      variables = buildJsonObject {
        put("place_id", placeId)
      },
    )

  suspend fun registerPushToken(token: String, deviceId: String): GraphQLResponse =
    executePersistedQuery(
      friendlyName = "ABRARegisterPushTokenMutation",
      docId = DOC_REGISTER_PUSH_TOKEN,
      variables = buildJsonObject {
        put("input", buildJsonObject {
          put("token", token)
          put("device_id", deviceId)
          put("app", "AURA")
        })
      },
    )

  suspend fun unregisterPushToken(tokenId: String): GraphQLResponse =
    executePersistedQuery(
      friendlyName = "ABRAUnregisterPushTokenMutation",
      docId = DOC_UNREGISTER_PUSH_TOKEN,
      variables = buildJsonObject {
        put("input", buildJsonObject {
          put("token_id", tokenId)
        })
      },
    )

  private fun parseErrors(element: JsonElement?): List<GraphQLErrorInfo> {
    if (element == null || element !is JsonArray) return emptyList()
    return element.mapNotNull { item ->
      runCatching { parseSingleError(item.jsonObject) }.getOrNull()
    }
  }

  private fun parseSingleError(obj: JsonObject): GraphQLErrorInfo =
    GraphQLErrorInfo(
      code = obj["code"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() },
      apiErrorCode = obj["api_error_code"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() },
      requiresReauth = obj["requires_reauth"]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } ?: false,
      isTransient = obj["is_transient"]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } ?: false,
      isSilent = obj["is_silent"]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } ?: false,
      severity = obj["severity"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() },
      summary = obj["summary"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        ?: obj["message"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() },
      description = obj["description"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() },
    )

  companion object {
    const val GRAPH_META_AI_URL = "https://graph.meta.ai/graphql"
    const val GENAI_GRAPH_URL = "https://genai-graph.facebook.com/graphql"

    // Exact persisted doc-ids from Part 5 / Part 6 flatbuffer schema extraction
    const val DOC_DCP_CREATE_PURCHASE_QUOTE = "36651592974662623831280499052"
    const val DOC_DCP_CREATE_PURCHASED_ORDER = "31731260367471479066332490105"
    const val DOC_DCP_FULFILL_IAP = "4317662308953256518531366636"
    const val DOC_DCP_PRODUCT_INFO = "180519934416907117579165793222"
    const val DOC_IAC_PRODUCT_INFO = "9007973791558341972822525003"
    const val DOC_META_PLACE_DETAILS = "997993706113575029788106515"
    const val DOC_REGISTER_PUSH_TOKEN = "4031729182130553690036888407"
    const val DOC_UNREGISTER_PUSH_TOKEN = "261641195412177938380645681928"
    const val DOC_FRL_BLOKS_APP_ROOT = "616550760289040519743181607"
    const val DOC_FRL_BLOKS_ASYNC_ACTION = "2538893941228892083057983102"
  }
}

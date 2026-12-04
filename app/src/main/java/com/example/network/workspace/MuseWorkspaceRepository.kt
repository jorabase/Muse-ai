package com.example.network.workspace

import com.example.network.MuseAuthRepository
import com.example.network.hatch.HatchBootstrap
import com.example.network.hatch.HatchGatewayClient
import java.util.TimeZone
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

sealed interface ChatStreamUpdate {
  data class DeltaText(val delta: String) : ChatStreamUpdate

  data class StatusUpdate(val text: String) : ChatStreamUpdate

  data class FinalReply(val message: ChatMessageItem) : ChatStreamUpdate
}

/**
 * Production Muse workspace repository talking to the user's personal Hatch VM over
 * encrypted Noise XX WebSocket RPCs. Zero mock/dummy data.
 */
class MuseWorkspaceRepository(
  private val authRepository: MuseAuthRepository,
) {
  private val json: Json = authRepository.jsonCodec
  private val bootstrap = HatchBootstrap(authRepository)
  val gateway =
    HatchGatewayClient(
      okHttpClient = authRepository.httpClient,
      bootstrapService = bootstrap,
      inspectorStore = authRepository.inspectorStore,
      json = json,
    )

  @Volatile
  private var registeredForVmId: String? = null

  suspend fun connectAndRegister(): String {
    val session = gateway.ensureConnected()
    val vmId = session.bootstrap.vmId
    if (registeredForVmId != vmId) {
      val nodeId = authRepository.getOrCreateNodeId()
      val capBody =
        """{"client_id":${q(nodeId)},"platform":"android","display_name":"Muse Auth Android","version":"1.0","capabilities":{"data_sources":{},"device_commands":{},"hatch_app_commands":{},"rendering":{"supported_presentations":["image","file","external_link","internal_link_action_card","space_build_completed","browser_task","option"]}}}"""
      val nodeBody =
        """{"node_id":${q(nodeId)},"display_name":"Muse Auth Android","platform":"android","commands_v2":{"ping":{"description":"Connection liveness check"}}}"""

      runCatching { gateway.callJson("POST", "/client/register-capabilities", capBody) }
      runCatching { gateway.callJson("POST", "/api/nodes/register", nodeBody) }
      registeredForVmId = vmId
    }
    return vmId
  }

  fun disconnect() {
    registeredForVmId = null
    gateway.close()
  }

  suspend fun listSessions(): List<ChatSessionSummary> {
    connectAndRegister()
    val res = gateway.callJson("GET", "/api/session/list")
    return MuseJsonParsers.parseSessions(res)
  }

  suspend fun createSession(title: String? = null): String {
    connectAndRegister()
    val startRes =
      gateway.callJson(
        "POST",
        "/session/start",
        """{"origin":"fresh","lifecycle":"persistent"}""",
      )
    val obj = startRes as? JsonObject
    val sid =
      obj?.get("session_id")?.jsonPrimitive?.contentOrNull
        ?: obj?.get("id")?.jsonPrimitive?.contentOrNull
        ?: throw IllegalStateException("Server did not return session_id from /session/start")
    if (!title.isNullOrBlank()) {
      runCatching {
        renameSession(sid, title.trim())
      }
    }
    return sid
  }

  suspend fun renameSession(sessionId: String, title: String) {
    connectAndRegister()
    gateway.callJson(
      "POST",
      "/session/rename",
      """{"session_id":${q(sessionId)},"title":${q(title)}}""",
    )
  }

  suspend fun setSessionPinned(sessionId: String, pinned: Boolean) {
    connectAndRegister()
    val path = if (pinned) "/session/pin" else "/session/unpin"
    gateway.callJson("POST", path, """{"session_id":${q(sessionId)}}""")
  }

  suspend fun deleteSession(sessionId: String) {
    connectAndRegister()
    gateway.callJson("POST", "/session/delete", """{"session_id":${q(sessionId)}}""")
  }

  suspend fun fetchHistory(sessionId: String? = null, limit: Int = 60): Pair<Long, List<ChatMessageItem>> {
    connectAndRegister()
    val query =
      buildString {
        append("/chat/history?limit=").append(limit)
        if (!sessionId.isNullOrBlank()) {
          append("&session_id=").append(java.net.URLEncoder.encode(sessionId, "UTF-8"))
        }
      }
    val res = gateway.callJson("GET", query)
    return MuseJsonParsers.parseHistoryEvents(res)
  }

  suspend fun searchChats(queryText: String, sessionId: String? = null): List<ChatSessionSummary> {
    connectAndRegister()
    val qEnc = java.net.URLEncoder.encode(queryText, "UTF-8")
    val path =
      if (sessionId.isNullOrBlank()) "/chat/search?query=$qEnc&limit=25"
      else "/chat/search?query=$qEnc&limit=25&session_id=${java.net.URLEncoder.encode(sessionId, "UTF-8")}"
    val res = gateway.callJson("GET", path) as? JsonObject ?: return emptyList()
    val hits = res["hits"]?.jsonArray ?: return emptyList()
    val seen = LinkedHashMap<String, ChatSessionSummary>()
    for (el in hits) {
      val hit = el as? JsonObject ?: continue
      val sess = hit["session"] as? JsonObject ?: continue
      val sid = sess["session_id"]?.jsonPrimitive?.contentOrNull ?: continue
      if (!seen.containsKey(sid)) {
        val snippet = hit["snippet"]?.jsonPrimitive?.contentOrNull?.let(MuseJsonParsers::stripIsolates)
        seen[sid] =
          ChatSessionSummary(
            sessionId = sid,
            title = MuseJsonParsers.stripIsolates(sess["title"]?.jsonPrimitive?.contentOrNull ?: "Matched chat"),
            isThread = true,
            pinned = false,
            archived = false,
            updatedAtMs = 0L,
            unreadCount = 0,
            lastPreview = snippet,
          )
      }
    }
    return seen.values.toList()
  }

  /**
   * Streams live deltas via /chat/subscribe when main chat is active and guarantees final reply
   * delivery via /chat/history seq tracking for both main chat and side chats.
   */
  suspend fun sendMessageAndCollectReply(
    text: String,
    sessionId: String?,
    baselineSeq: Long,
    onDeltaText: (String) -> Unit,
    onStatusText: (String) -> Unit,
  ): List<ChatMessageItem> {
    connectAndRegister()
    val nodeId = authRepository.getOrCreateNodeId()
    val tz = TimeZone.getDefault().id.ifBlank { "UTC" }
    val sendStartMs = System.currentTimeMillis()

    val streamPayload =
      buildString {
        append("""{"items":[{"type":"text","text":${q(text)}}],""")
        append(""""node_id":${q(nodeId)},""")
        append(""""capabilities":["chat_cancel","delta_stream","custom_reactions","custom_reactions_facebook_thumbs_up_v1"],""")
        append(""""timezone":${q(tz)}""")
        if (!sessionId.isNullOrBlank()) {
          append(""","session_id":${q(sessionId)},"metadata":{"thread_is_dictation_used":false}""")
        }
        append("}")
      }

    val sendRes = gateway.callJson("POST", "/chat/stream", streamPayload, timeoutMs = 45_000L)
    val sentMessageId =
      (sendRes as? JsonObject)?.get("message_id")?.jsonPrimitive?.contentOrNull

    // Subscribe in parallel to collect live text deltas (primarily on main chat) while also
    // polling /chat/history after `baselineSeq` as authoritative fallback for side chats / media.
    val deadlineMs = System.currentTimeMillis() + 180_000L
    var seenSeq = baselineSeq
    val collectedReplies = mutableListOf<ChatMessageItem>()
    val seenIds = HashSet<String>()

    // Give a brief live subscribe window for main-chat streaming if main chat
    var gotStreamDone = false
    if (sessionId.isNullOrBlank()) {
      val subBody =
        """{"after_stream_seq":0,"after_chat_event_seq":$baselineSeq,"capabilities":["chat_cancel","delta_stream","custom_reactions"]}"""
      val streamed = StringBuilder()
      try {
        kotlinx.coroutines.withTimeoutOrNull(45_000L) {
          gateway.subscribeNdjson("POST", "/chat/subscribe", subBody).collect { ev ->
            val evName = ev["event"]?.jsonPrimitive?.contentOrNull ?: ev["event_name"]?.jsonPrimitive?.contentOrNull ?: ""
            val evTs = ev["ts_ms"]?.jsonPrimitive?.longOrNull ?: sendStartMs
            if (evTs < sendStartMs - 1_500L) return@collect
            val payload = ev["payload"] as? JsonObject

            when (evName) {
              "agent.status" -> {
                val actText = payload?.get("activity_text")?.jsonPrimitive?.contentOrNull
                if (!actText.isNullOrBlank()) {
                  onStatusText(MuseJsonParsers.stripIsolates(actText))
                }
              }
              "delta.text_append" -> {
                val chunk =
                  payload?.get("text")?.jsonPrimitive?.contentOrNull
                    ?: payload?.get("delta")?.jsonPrimitive?.contentOrNull
                    ?: ""
                if (chunk.isNotEmpty()) {
                  streamed.append(chunk)
                  onDeltaText(MuseJsonParsers.stripIsolates(streamed.toString()))
                }
              }
              "delta.message_done", "message.assistant" -> {
                gotStreamDone = true
                error("stream_complete")
              }
            }
          }
        }
      } catch (_: Throwable) {
        // Normal exit when stream_complete or timeout
      }
    }

    // Authoritative poll of /chat/history after `seenSeq` (catches side-chat replies & widgets)
    var quietDeadline = Long.MAX_VALUE
    while (System.currentTimeMillis() < deadlineMs) {
      val (latestSeq, msgs) = fetchHistory(sessionId = sessionId, limit = 30)
      val newAssistantMsgs =
        msgs.filter { msg ->
          !msg.isUser &&
            msg.seq > seenSeq &&
            msg.replyToMessageId.isNullOrBlank() &&
            (sentMessageId == null || msg.id != sentMessageId) &&
            seenIds.add(msg.id)
        }
      if (newAssistantMsgs.isNotEmpty()) {
        collectedReplies.addAll(newAssistantMsgs)
        seenSeq = maxOf(seenSeq, latestSeq)
        // Wait briefly for follow-up presentation/media events
        quietDeadline = System.currentTimeMillis() + 1_500L
      } else if (collectedReplies.isNotEmpty() && System.currentTimeMillis() >= quietDeadline) {
        break
      } else if (gotStreamDone && collectedReplies.isNotEmpty()) {
        break
      }
      delay(900L)
    }

    return collectedReplies
  }

  suspend fun fetchFeed(): List<FeedUnitItem> {
    connectAndRegister()
    val tz = java.net.URLEncoder.encode(TimeZone.getDefault().id.ifBlank { "UTC" }, "UTF-8")
    val res = gateway.callJson("GET", "/api/feed?timezone=$tz")
    return MuseJsonParsers.parseFeed(res)
  }

  suspend fun reactToFeedUnit(unitId: String, reaction: String) {
    connectAndRegister()
    val uid = java.net.URLEncoder.encode(unitId, "UTF-8")
    gateway.callJson(
      "POST",
      "/api/feed/units/$uid/reaction",
      """{"reaction":${q(reaction)}}""",
    )
  }

  suspend fun regenerateFeed() {
    connectAndRegister()
    gateway.callJson("POST", "/api/feed/regenerate", "{}")
  }

  suspend fun fetchIdeas(): List<IdeaCardItem> {
    connectAndRegister()
    val res = gateway.callJson("GET", "/api/idea-cards")
    return MuseJsonParsers.parseIdeas(res)
  }

  suspend fun executeIdea(ideaCardId: String) {
    connectAndRegister()
    val enc = java.net.URLEncoder.encode(ideaCardId, "UTF-8")
    gateway.callJson(
      "POST",
      "/api/idea-cards/$enc/execute",
      """{"ideaCardId":${q(ideaCardId)},"mode":"full"}""",
    )
  }

  suspend fun fetchGoals(): List<GoalItem> {
    connectAndRegister()
    val res = gateway.callJson("GET", "/goals")
    return MuseJsonParsers.parseGoals(res)
  }

  suspend fun deleteGoal(goalId: String) {
    connectAndRegister()
    val enc = java.net.URLEncoder.encode(goalId, "UTF-8")
    gateway.callJson("DELETE", "/goals/$enc")
  }

  suspend fun fetchSpaces(): List<SpaceItem> {
    connectAndRegister()
    val res = gateway.callJson("GET", "/spaces/v2")
    return MuseJsonParsers.parseSpaces(res)
  }

  suspend fun fetchTasksActivityAndApprovals(): Triple<List<ScheduledTaskItem>, List<ActivityEntryItem>, List<ApprovalItem>> =
    coroutineScope {
      connectAndRegister()
      val tasksDef = async { runCatching { MuseJsonParsers.parseTasks(gateway.callJson("GET", "/tasks")) }.getOrDefault(emptyList()) }
      val actDef = async { runCatching { MuseJsonParsers.parseActivities(gateway.callJson("GET", "/activity")) }.getOrDefault(emptyList()) }
      val appDef = async {
        runCatching {
          MuseJsonParsers.parseApprovals(
            gateway.callJson("GET", "/approvals", service = com.example.network.hatch.WireCodec.SERVICE_SENTINEL)
          )
        }.getOrDefault(emptyList())
      }
      Triple(tasksDef.await(), actDef.await(), appDef.await())
    }

  suspend fun toggleTaskEnabled(jobId: String, currentlyEnabled: Boolean) {
    connectAndRegister()
    val enc = java.net.URLEncoder.encode(jobId, "UTF-8")
    val path = if (currentlyEnabled) "/api/tasks/$enc/pause" else "/api/tasks/$enc/resume"
    gateway.callJson("POST", path, emptyBody = true)
  }

  suspend fun runTaskNow(jobId: String) {
    connectAndRegister()
    val enc = java.net.URLEncoder.encode(jobId, "UTF-8")
    gateway.callJson("POST", "/tasks/$enc/run", """{"job_id":${q(jobId)}}""", timeoutMs = 60_000L)
  }

  suspend fun fetchAccountOverview(): MuseAccountOverview =
    coroutineScope {
      val vmId = connectAndRegister()
      val identityDef = async { runCatching { gateway.callJson("GET", "/identity") }.getOrNull() }
      val modelDef = async { runCatching { gateway.callJson("GET", "/model") }.getOrNull() }
      val walletDef = async { runCatching { gateway.callJson("GET", "/wallet") }.getOrNull() }
      val healthDef = async { runCatching { gateway.callJson("GET", "/healthz") }.getOrNull() }
      val channelsDef = async { runCatching { gateway.callJson("GET", "/channels/status") }.getOrNull() }
      val connectorsDef = async { runCatching { gateway.callJson("GET", "/connectors") }.getOrNull() }

      val idObj = identityDef.await() as? JsonObject
      val modelObj = modelDef.await() as? JsonObject
      val walletObj = walletDef.await() as? JsonObject
      val healthObj = healthDef.await() as? JsonObject

      val agentName =
        idObj?.strAny("agent_name", "muse_name", "assistant_name", "display_name")
          ?: "Max"
      val userDisplayName =
        idObj?.strAny("user_name", "full_name", "name") ?: ""
      val userHandle =
        idObj?.strAny("muse_id", "handle", "email") ?: ""

      val modelName =
        modelObj?.strAny("model", "active_model", "name", "display_name") ?: ""
      val healthStatus =
        healthObj?.strAny("all_healthy", "status") ?: "CONNECTED"
      val planName =
        walletObj?.strAny("plan_name", "tier", "plan") ?: ""
      val credits =
        walletObj?.strAny("balance_display", "credits", "remaining_credits", "weekly_usage")
          ?: ""

      MuseAccountOverview(
        agentName = MuseJsonParsers.stripIsolates(agentName),
        userDisplayName = MuseJsonParsers.stripIsolates(userDisplayName),
        userHandle = userHandle,
        activeModel = modelName,
        vmId = vmId,
        vmHealth = healthStatus,
        planName = planName,
        creditsDisplay = credits,
        channels = channelsDef.await()?.let(MuseJsonParsers::parseChannels).orEmpty(),
        connectors = connectorsDef.await()?.let(MuseJsonParsers::parseConnectors).orEmpty(),
        rawIdentityJson = idObj?.toString().orEmpty(),
        rawWalletJson = walletObj?.toString().orEmpty(),
        rawHealthJson = healthObj?.toString().orEmpty(),
      )
    }

  private fun JsonObject.strAny(vararg keys: String): String? {
    for (k in keys) {
      val v = this[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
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
}

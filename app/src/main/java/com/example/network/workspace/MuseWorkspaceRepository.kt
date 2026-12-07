package com.example.network.workspace

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.network.auth.HatchAuthRepository
import com.example.network.hatch.HatchBootstrap
import com.example.network.hatch.HatchGatewayClient
import com.example.network.hatch.HatchGatewayException
import com.example.network.hatch.HatchGatewayStateSnapshot
import com.example.network.hatch.VmMediaFetcher
import com.example.network.hatch.WireCodec
import com.example.network.workspace.MuseJsonParsers.str
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class SendMessageResult(
  val sessionId: String,
  val replyMessage: ChatMessageItem,
)

/**
 * Full-fidelity Muse Workspace repository backed by:
 * - Encrypted Confidential VM Noise Gateway (`HatchGatewayClient`)
 * - Official `muse.ai/api/...` HTTP endpoints
 * - Persisted GraphQL (`MuseGraphQLClient`)
 */
class MuseWorkspaceRepository(
  private val appContext: Context,
  val authRepository: HatchAuthRepository,
) {
  val bootstrapService = HatchBootstrap(authRepository)
  val gatewayClient = HatchGatewayClient(
    okHttpClient = authRepository.httpClient,
    bootstrapService = bootstrapService,
    inspectorStore = authRepository.inspectorStore,
    json = authRepository.jsonCodec,
  )
  val graphQLClient = MuseGraphQLClient(authRepository)

  val gatewayStateFlow: StateFlow<HatchGatewayStateSnapshot> = gatewayClient.stateSnapshot

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val unavailableRoutes = ConcurrentHashMap.newKeySet<String>()

  suspend fun connectGateway(forceReconnect: Boolean = false): HatchGatewayStateSnapshot {
    gatewayClient.ensureConnected(forceReconnect = forceReconnect)
    return gatewayClient.stateSnapshot.value
  }

  fun disconnectGateway(reason: String = "user_disconnected") {
    gatewayClient.close(reason)
  }

  // ==================== 1. SESSIONS (Active, Archived, Pin, Rename, Delete) ====================

  suspend fun fetchSessions(
    view: String = "active",
    cursor: String? = null,
    limit: Int = 20,
  ): Pair<List<ChatSessionSummary>, String?> {
    val isArchived = view == "archived"
    val query = buildString {
      append("?limit=").append(limit)
      append("&view=").append(view)
      if (!cursor.isNullOrBlank()) append("&cursor=").append(URLEncoder.encode(cursor, "UTF-8"))
    }
    return try {
      val jsonEl = gatewayClient.callJson("GET", "/session/list$query", timeoutMs = 20_000L)
      MuseJsonParsers.parseSessionsPage(jsonEl, defaultArchived = isArchived)
    } catch (e: HatchGatewayException) {
      if (e.status == 404) {
        val httpEl = fetchMuseHttpJson("/api/session/list$query")
        if (httpEl != null) return MuseJsonParsers.parseSessionsPage(httpEl, defaultArchived = isArchived)
      }
      throw e
    }
  }

  suspend fun fetchSessionDetail(sessionId: String): ChatSessionSummary? {
    val encId = URLEncoder.encode(sessionId, "UTF-8")
    return try {
      val el = gatewayClient.callJson("GET", "/session/list/$encId", timeoutMs = 15_000L)
      MuseJsonParsers.parseSingleSession(el)
    } catch (e: HatchGatewayException) {
      if (e.status == 404) {
        val httpEl = fetchMuseHttpJson("/api/session/list/$encId")
        if (httpEl != null) return MuseJsonParsers.parseSingleSession(httpEl)
      }
      null
    }
  }

  suspend fun startNewSession(title: String? = null): String {
    val body = if (!title.isNullOrBlank()) """{"title":${q(title)}}""" else "{}"
    val el = try {
      gatewayClient.callJson("POST", "/session/start", bodyJson = body)
    } catch (_: Throwable) {
      gatewayClient.callJson("POST", "/api/session/start", bodyJson = body)
    }
    val obj = el as? JsonObject
    return obj?.str("session_id", "sessionId", "id")
      ?: UUID.randomUUID().toString()
  }

  suspend fun renameSession(sessionId: String, newTitle: String) {
    val trimmed = newTitle.trim()
    if (trimmed.length > 120) {
      throw IllegalArgumentException("TITLE_TOO_LONG: Title must be at most 120 characters.")
    }
    val payload = """{"method":"/api/session/rename","session_id":${q(sessionId)},"title":${q(trimmed)}}"""
    try {
      gatewayClient.callJson("POST", "/session/rename", bodyJson = payload)
    } catch (e: HatchGatewayException) {
      if (e.message?.contains("120 characters", true) == true) {
        throw IllegalArgumentException("TITLE_TOO_LONG: Title must be at most 120 characters.")
      }
      if (e.status == 404) {
        postMuseHttpJson("/api/session/rename", payload)
      } else {
        throw e
      }
    }
  }

  suspend fun pinSession(sessionId: String, pin: Boolean) {
    val path = if (pin) "/session/pin" else "/session/unpin"
    val payload = """{"method":"/api$path","session_id":${q(sessionId)},"pinned":$pin}"""
    try {
      gatewayClient.callJson("POST", path, bodyJson = payload)
    } catch (e: HatchGatewayException) {
      if (e.status == 404) postMuseHttpJson("/api$path", payload) else throw e
    }
  }

  suspend fun archiveSession(sessionId: String, archive: Boolean) {
    val path = if (archive) "/session/archive" else "/session/unarchive"
    val payload = """{"method":"/api$path","session_id":${q(sessionId)},"archived":$archive}"""
    try {
      gatewayClient.callJson("POST", path, bodyJson = payload)
    } catch (e: HatchGatewayException) {
      if (e.status == 404) postMuseHttpJson("/api$path", payload) else throw e
    }
  }

  suspend fun deleteSession(sessionId: String) {
    val payload = """{"method":"/api/session/delete","session_id":${q(sessionId)}}"""
    try {
      gatewayClient.callJson("POST", "/session/delete", bodyJson = payload)
    } catch (e: HatchGatewayException) {
      if (e.message?.contains("voice_call_active", true) == true) {
        throw IllegalStateException("End your active voice call before deleting this chat session.")
      }
      if (e.status == 404) postMuseHttpJson("/api/session/delete", payload) else throw e
    }
  }

  suspend fun hasUnreadThreads(): Boolean {
    return runCatching {
      val obj = fetchMuseHttpJson("/api/session/has-unread-threads") as? JsonObject
      obj?.get("has_unread_threads")?.jsonPrimitive?.booleanOrNull ?: false
    }.getOrDefault(false)
  }

  suspend fun fetchChatHistory(sessionId: String): List<ChatMessageItem> {
    val encId = URLEncoder.encode(sessionId, "UTF-8")
    val el = try {
      gatewayClient.callJson("GET", "/chat/history?session_id=$encId", timeoutMs = 25_000L)
    } catch (e: HatchGatewayException) {
      if (e.status == 404 || e.status == 405) {
        val body = """{"session_id":${q(sessionId)}}"""
        gatewayClient.callJson("POST", "/chat/history", bodyJson = body, timeoutMs = 25_000L)
      } else {
        throw e
      }
    }
    return MuseJsonParsers.parseChatHistory(el)
  }

  /**
   * Sends a message (with optional uploaded photo attachments) and collects BOTH
   * streaming text deltas AND all generated image presentations / artifacts / files.
   */
  suspend fun sendMessageAndCollectReply(
    sessionId: String,
    promptText: String,
    photoAttachments: List<PendingPhotoAttachment> = emptyList(),
    onStreamingUpdate: (partialText: String, partialMedia: List<ChatMediaAttachment>) -> Unit,
  ): SendMessageResult = coroutineScope {
    val activeSessionId = sessionId.ifBlank { startNewSession() }
    val uploadedMediaRefs = mutableListOf<String>()

    for (photo in photoAttachments) {
      val uploaded = uploadPhotoToVmOrMuse(photo)
      if (uploaded != null) {
        uploadedMediaRefs.add(uploaded)
      }
    }

    val subscribePayload = """{"session_id":${q(activeSessionId)}}"""
    val deltaText = StringBuilder()
    val streamedAttachments = mutableListOf<ChatMediaAttachment>()
    val streamedQuickReplies = mutableListOf<String>()
    var sawMessageDone = false
    var sawToolOrPresentationActivity = false
    var lastEventAtMs = System.currentTimeMillis()
    var finalReplyFromEvent: ChatMessageItem? = null

    val subscribeJob = launch(Dispatchers.IO) {
      try {
        gatewayClient.subscribeNdjson("POST", "/chat/subscribe", subscribePayload).collect { event ->
          lastEventAtMs = System.currentTimeMillis()
          val type = event.str("type") ?: ""
          when {
            type == "delta.text" -> {
              val d = event["delta"]?.let { runCatching { it.jsonObject }.getOrNull() }
              val chunk = d?.str("text", "content") ?: event.str("text", "delta") ?: ""
              if (chunk.isNotEmpty()) {
                deltaText.append(chunk)
                MuseJsonParsers.extractMediaFromMarkdown(deltaText.toString(), streamedAttachments)
                onStreamingUpdate(deltaText.toString(), MuseJsonParsers.dedupeAttachments(streamedAttachments))
              }
            }
            type.contains("presentation", ignoreCase = true) ||
              type.contains("artifact", ignoreCase = true) ||
              type.contains("attachment", ignoreCase = true) ||
              type.contains("image", ignoreCase = true) ||
              type.contains("media", ignoreCase = true) -> {
              sawToolOrPresentationActivity = true
              MuseJsonParsers.extractMediaFromElement(event, streamedAttachments)
              onStreamingUpdate(deltaText.toString(), MuseJsonParsers.dedupeAttachments(streamedAttachments))
            }
            type.contains("tool", ignoreCase = true) -> {
              sawToolOrPresentationActivity = true
              MuseJsonParsers.extractMediaFromElement(event, streamedAttachments)
            }
            type == "delta.message_done" || type == "message.done" || type == "message_done" -> {
              MuseJsonParsers.extractMediaFromElement(event, streamedAttachments)
              sawMessageDone = true
              onStreamingUpdate(deltaText.toString(), MuseJsonParsers.dedupeAttachments(streamedAttachments))
            }
            type == "message.assistant" || type == "assistant.message" -> {
              val msgObj = event["message"]?.let { runCatching { it.jsonObject }.getOrNull() } ?: event
              val parsed = MuseJsonParsers.parseChatMessageObject(msgObj)
              if (parsed != null) {
                finalReplyFromEvent = parsed
                streamedAttachments.addAll(parsed.attachments)
                streamedQuickReplies.addAll(parsed.quickReplies)
                if (parsed.text.isNotBlank() && deltaText.isEmpty()) {
                  deltaText.append(parsed.text)
                }
                onStreamingUpdate(deltaText.toString().ifBlank { parsed.text }, MuseJsonParsers.dedupeAttachments(streamedAttachments))
              }
              sawMessageDone = true
            }
            else -> {
              // Capture any piggybacked attachments or quick replies on any unknown delta event
              val beforeCount = streamedAttachments.size
              MuseJsonParsers.extractMediaFromElement(event["presentation"] ?: event["presentations"] ?: event["attachments"] ?: event["artifacts"], streamedAttachments)
              if (streamedAttachments.size > beforeCount) {
                sawToolOrPresentationActivity = true
                onStreamingUpdate(deltaText.toString(), MuseJsonParsers.dedupeAttachments(streamedAttachments))
              }
            }
          }
        }
      } catch (_: CancellationException) {
      } catch (_: Throwable) {
      }
    }

    // Small delay so subscribe stream opens on VM before POST /chat/send
    delay(250L)

    val sendBody = buildString {
      append("""{"session_id":${q(activeSessionId)},"text":${q(promptText)},"node_id":${q(authRepository.getOrCreateNodeId())}""")
      if (uploadedMediaRefs.isNotEmpty()) {
        append(""","attachments":[""")
        uploadedMediaRefs.forEachIndexed { idx, ref ->
          if (idx > 0) append(",")
          append("""{"url":${q(ref)}}""")
        }
        append("]")
      }
      append("}")
    }
    val sendResp = gatewayClient.callJson("POST", "/chat/send", bodyJson = sendBody, timeoutMs = 45_000L)
    if (sendResp is JsonObject) {
      MuseJsonParsers.extractMediaFromElement(sendResp, streamedAttachments)
    }

    // Wait for stream completion + generous trailing presentation window (critical for generated images!)
    val maxDeadlineMs = System.currentTimeMillis() + 90_000L
    val looksLikeImagePrompt = promptText.contains("image", true) ||
      promptText.contains("draw", true) ||
      promptText.contains("picture", true) ||
      promptText.contains("photo", true) ||
      promptText.contains("ছবি", true) ||
      promptText.contains("ইমেজ", true)

    var messageDoneAtMs: Long? = null
    while (System.currentTimeMillis() < maxDeadlineMs) {
      val now = System.currentTimeMillis()
      if (sawMessageDone) {
        val doneAt = messageDoneAtMs ?: now.also { messageDoneAtMs = it }
        val trailingWindow = if (looksLikeImagePrompt || sawToolOrPresentationActivity) 3_500L else 1_200L
        if (now - lastEventAtMs >= trailingWindow && now - doneAt >= trailingWindow) {
          break
        }
      } else if ((deltaText.isNotEmpty() || streamedAttachments.isNotEmpty()) && now - lastEventAtMs >= 8_000L) {
        break
      }
      delay(250L)
    }

    subscribeJob.cancel()

    // Authoritative sync with /chat/history to capture persisted presentations / artifacts / share URL
    val historyAfter = runCatching { fetchChatHistory(activeSessionId) }.getOrNull().orEmpty()
    val latestAssistant = historyAfter.lastOrNull { it.role == ChatRole.ASSISTANT }

    val mergedAttachments = MuseJsonParsers.dedupeAttachments(
      buildList {
        addAll(streamedAttachments)
        finalReplyFromEvent?.attachments?.let { addAll(it) }
        latestAssistant?.attachments?.let { addAll(it) }
      }
    )

    val mergedText = deltaText.toString().trim()
      .ifBlank { finalReplyFromEvent?.text.orEmpty() }
      .ifBlank { latestAssistant?.text.orEmpty() }
      .ifBlank {
        if (mergedAttachments.isNotEmpty()) "Generated media attached below." else "(Empty response from Muse VM)"
      }

    MuseJsonParsers.extractMediaFromMarkdown(mergedText, streamedAttachments)
    val finalMedia = MuseJsonParsers.dedupeAttachments(mergedAttachments + streamedAttachments)

    val reply = ChatMessageItem(
      id = latestAssistant?.id ?: finalReplyFromEvent?.id ?: UUID.randomUUID().toString(),
      role = ChatRole.ASSISTANT,
      text = mergedText,
      timestampMs = latestAssistant?.timestampMs ?: System.currentTimeMillis(),
      attachments = finalMedia,
      quickReplies = (streamedQuickReplies + (finalReplyFromEvent?.quickReplies ?: emptyList()) + (latestAssistant?.quickReplies ?: emptyList())).distinct(),
      shareUrl = latestAssistant?.shareUrl ?: finalReplyFromEvent?.shareUrl,
      isStreaming = false,
    )
    SendMessageResult(activeSessionId, reply)
  }

  suspend fun deleteMessageWithRetry(sessionId: String, messageId: String) {
    // Exact retry backoff from Part 3 §4: [250, 500, 1000, 2000, 2000, 2000, 2000]
    val backoffs = listOf(250L, 500L, 1000L, 2000L, 2000L, 2000L, 2000L)
    val payload = """{"session_id":${q(sessionId)},"message_id":${q(messageId)}}"""
    var lastErr: Throwable? = null
    for (i in 0..backoffs.size) {
      try {
        gatewayClient.callJson("POST", "/chat/delete", bodyJson = payload)
        return
      } catch (t: Throwable) {
        lastErr = t
        if (i < backoffs.size) delay(backoffs[i])
      }
    }
    throw lastErr ?: IOException("Failed deleting message")
  }

  suspend fun reportContent(shortcode: String, reason: String) {
    val url = "https://muse.ai/api/hatch/report-content?shortcode=${URLEncoder.encode(shortcode, "UTF-8")}"
    postMuseHttpJson(url.removePrefix("https://muse.ai"), """{"shortcode":${q(shortcode)},"reason":${q(reason)}}""")
  }

  private suspend fun uploadPhotoToVmOrMuse(photo: PendingPhotoAttachment): String? =
    withContext(Dispatchers.IO) {
      val bytes = runCatching {
        appContext.contentResolver.openInputStream(photo.uri)?.use { it.readBytes() }
      }.getOrNull() ?: return@withContext null

      // Try /files/upload or /api/upload on muse.ai first
      val multipart = MultipartBody.Builder()
        .setType(MultipartBody.FORM)
        .addFormDataPart(
          "file",
          photo.displayName,
          bytes.toRequestBody(photo.mimeType.toMediaType()),
        )
        .build()

      val httpReq = Request.Builder()
        .url("https://muse.ai/api/upload")
        .post(multipart)
        .build()

      val uploadedUrl = runCatching {
        authRepository.httpClient.newCall(httpReq).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful || raw.isBlank()) return@use null
          val obj = authRepository.jsonCodec.parseToJsonElement(raw).jsonObject
          obj.str("url", "file_url", "path")
        }
      }.getOrNull()
      if (!uploadedUrl.isNullOrBlank()) return@withContext uploadedUrl

      // Fallback: write directly to Confidential VM filesystem via /fs/write
      val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
      val vmPath = "/tmp/muse_upload_${System.currentTimeMillis()}_${photo.displayName.replace(" ", "_")}"
      val vmUploaded = runCatching {
        val resp = gatewayClient.callJson(
          "POST",
          "/fs/write",
          bodyJson = """{"path":${q(vmPath)},"content_base64":${q(b64)},"mime_type":${q(photo.mimeType)}}""",
        )
        (resp as? JsonObject)?.str("path", "url") ?: vmPath
      }.getOrNull()
      if (!vmUploaded.isNullOrBlank()) return@withContext vmUploaded

      // Last resort inline data URI
      "data:${photo.mimeType};base64,$b64"
    }

  // ==================== 2. CONFIDENTIAL VM FILESYSTEM (`FsList`, `FsRead`, `FsDelete`) ====================

  suspend fun listVmFiles(directoryPath: String = "."): List<VmFileEntry> {
    val el = try {
      gatewayClient.callJson("POST", "/fs/list", bodyJson = """{"path":${q(directoryPath)}}""")
    } catch (e: HatchGatewayException) {
      if (e.status == 405) {
        val enc = URLEncoder.encode(directoryPath, "UTF-8")
        gatewayClient.callJson("GET", "/fs/list?path=$enc")
      } else if (e.status == 404) {
        return emptyList()
      } else {
        throw e
      }
    }
    return MuseJsonParsers.parseVmFiles(el)
  }

  suspend fun readVmFileText(path: String): String {
    val (bytes, headers) = try {
      gatewayClient.callBytes(
        verb = "POST",
        path = "/fs/read",
        bodyBytes = """{"path":${q(path)}}""".toByteArray(Charsets.UTF_8),
      )
    } catch (e: HatchGatewayException) {
      if (e.status == 405) {
        val enc = URLEncoder.encode(path, "UTF-8")
        gatewayClient.callBytes("GET", "/fs/read?path=$enc")
      } else {
        throw e
      }
    }
    val rawText = bytes.toString(Charsets.UTF_8)
    val contentType = headers.firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value.orEmpty()
    if (contentType.contains("application/json", ignoreCase = true) || rawText.trimStart().startsWith("{")) {
      val obj = runCatching { authRepository.jsonCodec.parseToJsonElement(rawText).jsonObject }.getOrNull()
      if (obj != null) {
        val target = (obj["result"] as? JsonObject) ?: obj
        target.str("content", "text", "markdown")?.let { return it }
        target.str("content_base64", "bytes_base64", "data")?.let { b64 ->
          val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT).toString(Charsets.UTF_8) }.getOrNull()
          if (decoded != null) return decoded
        }
      }
    }
    return rawText
  }

  suspend fun writeVmFileText(path: String, content: String) {
    val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    gatewayClient.callJson(
      "POST",
      "/fs/write",
      bodyJson = """{"path":${q(path)},"content_base64":${q(b64)},"mime_type":"text/markdown"}""",
    )
  }

  suspend fun deleteVmFile(path: String) {
    val payload = """{"path":${q(path)}}"""
    try {
      gatewayClient.callJson("POST", "/fs/delete", bodyJson = payload)
    } catch (_: Throwable) {
      gatewayClient.callJson("DELETE", "/fs/delete?path=${URLEncoder.encode(path, "UTF-8")}")
    }
  }

  // ==================== 3. FEED, IDEAS, GOALS, SPACES ====================

  suspend fun fetchFeed(): List<FeedUnitItem> =
    MuseJsonParsers.parseFeed(getFirstAvailableJson("/feed", "/api/hatch/feed", "/api/feed"))

  suspend fun reactToFeedUnit(unitId: String, reaction: String) {
    val payload = """{"unit_id":${q(unitId)},"reaction":${q(reaction)}}"""
    runCatching { gatewayClient.callJson("POST", "/feed/react", bodyJson = payload) }
      .onFailure { postMuseHttpJson("/api/hatch/feed/react", payload) }
  }

  suspend fun regenerateFeed() {
    runCatching { gatewayClient.callJson("POST", "/feed/regenerate", bodyJson = "{}") }
      .onFailure { postMuseHttpJson("/api/hatch/feed/regenerate", "{}") }
  }

  suspend fun fetchIdeas(): List<IdeaCardItem> =
    MuseJsonParsers.parseIdeas(getFirstAvailableJson("/ideas", "/api/hatch/ideas", "/api/ideas"))

  suspend fun fetchGoals(): List<GoalItem> =
    MuseJsonParsers.parseGoals(getFirstAvailableJson("/goals", "/api/hatch/goals", "/api/goals"))

  suspend fun createGoal(title: String, description: String, cadence: String): GoalItem? {
    val payload = """{"title":${q(title)},"description":${q(description)},"cadence":${q(cadence)}}"""
    val el = try {
      gatewayClient.callJson("POST", "/goals", bodyJson = payload)
    } catch (_: Throwable) {
      postMuseHttpJson("/api/hatch/goals", payload)
    }
    return MuseJsonParsers.parseGoals(el ?: JsonObject(emptyMap())).firstOrNull()
  }

  suspend fun deleteGoal(goalId: String) {
    runCatching { gatewayClient.callJson("DELETE", "/goals/${URLEncoder.encode(goalId, "UTF-8")}") }
      .onFailure { postMuseHttpJson("/api/hatch/goals/delete", """{"goal_id":${q(goalId)}}""") }
  }

  suspend fun fetchSpaces(): List<SpaceItem> {
    val el = getFirstAvailableOrNull("/api/peers/") ?: return emptyList()
    return MuseJsonParsers.parseSpaces(el).distinctBy { it.id }
  }

  suspend fun fetchPeerSpaceById(spaceId: String): SpaceItem? {
    val el = fetchMuseHttpJson("/api/peer-spaces/by-id/${URLEncoder.encode(spaceId, "UTF-8")}") ?: return null
    return MuseJsonParsers.parseSpaces(el).firstOrNull()
  }

  suspend fun createSpace(title: String, description: String) {
    val payload = """{"title":${q(title)},"description":${q(description)}}"""
    if (!unavailableRoutes.contains("/spaces")) {
      try {
        gatewayClient.callJson("POST", "/spaces", bodyJson = payload)
        return
      } catch (e: HatchGatewayException) {
        if (e.status == 404) unavailableRoutes.add("/spaces")
      } catch (_: Throwable) {
      }
    }
    postMuseHttpJson("/api/peers/", payload)
  }

  suspend fun fetchSharedSpaceFrameUrl(spaceId: String): String? {
    val el = fetchMuseHttpJson("/api/hatch/cloudflare-shared-space-frame-url?space_id=${URLEncoder.encode(spaceId, "UTF-8")}")
    return (el as? JsonObject)?.str("url", "frame_url")
  }

  // ==================== 4. TASKS, ACTIVITY, APPROVALS ====================

  suspend fun fetchTasks(): List<ScheduledTaskItem> =
    MuseJsonParsers.parseTasks(getFirstAvailableOrNull("/tasks", "/schedules", "/api/hatch/tasks") ?: return emptyList())

  suspend fun fetchActivity(): List<ActivityEntryItem> =
    MuseJsonParsers.parseActivity(getFirstAvailableOrNull("/activity", "/tasks/activity", "/api/hatch/activity") ?: return emptyList())

  suspend fun fetchApprovals(): List<ApprovalItem> =
    MuseJsonParsers.parseApprovals(getFirstAvailableOrNull("/api/hatch/approvals", "/approvals") ?: return emptyList())

  suspend fun respondToApproval(approvalId: String, approve: Boolean) {
    val action = if (approve) "approve" else "deny"
    val path = "/approvals/${URLEncoder.encode(approvalId, "UTF-8")}/$action"
    val body = """{"approval_id":${q(approvalId)},"approved":$approve}"""
    try {
      gatewayClient.callJson("POST", path, bodyJson = body)
    } catch (_: Throwable) {
      postMuseHttpJson("/api/hatch/approvals/$action", body)
    }
  }

  suspend fun toggleTaskAction(taskId: String, action: String) {
    val enc = URLEncoder.encode(taskId, "UTF-8")
    try {
      gatewayClient.callJson("POST", "/tasks/$enc/$action", bodyJson = """{"task_id":${q(taskId)}}""")
    } catch (_: Throwable) {
      postMuseHttpJson("/api/hatch/tasks/$action", """{"task_id":${q(taskId)}}""")
    }
  }

  // ==================== 5. CHANNELS, CONNECTORS, ACCOUNT, INVITES, USAGE ====================

  suspend fun fetchConnectors(): List<ConnectorItem> =
    MuseJsonParsers.parseConnectors(getFirstAvailableOrNull("/connectors", "/skills", "/api/hatch/connectors") ?: return emptyList())

  suspend fun fetchChannels(): List<ChannelStatusItem> =
    MuseJsonParsers.parseChannels(getFirstAvailableOrNull("/api/hatch/channels", "/channels") ?: return emptyList())

  suspend fun fetchAccountOverview(): MuseAccountOverview {
    val persisted = authRepository.getPersistedSession()
    val el = getFirstAvailableOrNull("/api/hatch/account", "/api/account")
    val remote = if (el != null) MuseJsonParsers.parseAccountOverview(el) else MuseAccountOverview()
    return remote.copy(
      fullName = remote.fullName.ifBlank { persisted.contactPoint },
      email = remote.email.ifBlank { if (persisted.contactPoint.contains("@")) persisted.contactPoint else "" },
      phone = remote.phone.ifBlank { if (!persisted.contactPoint.contains("@")) persisted.contactPoint else "" },
      userId = remote.userId.ifBlank { persisted.abraUserId.ifBlank { persisted.frlAccountId } },
    )
  }

  suspend fun fetchInviteInfo(): InviteInfo {
    val el = getFirstAvailableOrNull("/api/hatch/feature-invites/mine") ?: JsonObject(emptyMap())
    return MuseJsonParsers.parseInviteInfo(el)
  }

  suspend fun redeemInviteToken(code: String): InviteInfo {
    val payload = """{"code":${q(code.trim())},"token":${q(code.trim())}}"""
    val el = postMuseHttpJson("/api/hatch/feature-invites/redeem", payload)
      ?: postMuseHttpJson("/api/hatch/token/redeem", payload)
      ?: JsonObject(emptyMap())
    return MuseJsonParsers.parseInviteInfo(el)
  }

  suspend fun fetchTokenUsage(): TokenUsageInfo? {
    val el = getFirstAvailableOrNull("/api/hatch/usage") ?: return null
    return MuseJsonParsers.parseTokenUsage(el)
  }

  suspend fun setStatefulSharing(enabled: Boolean) {
    authRepository.sessionStore.saveStatefulSharing(enabled)
    postMuseHttpJson("/api/hatch/stateful-sharing", """{"enabled":$enabled}""")
  }

  // ==================== HTTP / RPC HELPERS ====================

  private suspend fun getFirstAvailableOrNull(vararg paths: String): JsonElement? {
    var lastNon404Error: Throwable? = null
    for (p in paths) {
      if (unavailableRoutes.contains(p)) continue
      if (p.startsWith("/api/")) {
        try {
          val el = fetchMuseHttpJson(p)
          if (el != null) return el
          unavailableRoutes.add(p)
        } catch (t: Throwable) {
          lastNon404Error = t
        }
      } else {
        try {
          return gatewayClient.callJson("GET", p, timeoutMs = 18_000L)
        } catch (e: HatchGatewayException) {
          if (e.status == 404) {
            unavailableRoutes.add(p)
          } else {
            lastNon404Error = e
          }
        } catch (t: Throwable) {
          lastNon404Error = t
        }
      }
    }
    if (lastNon404Error != null) throw lastNon404Error
    return null
  }

  private suspend fun getFirstAvailableJson(vararg paths: String): JsonElement {
    return getFirstAvailableOrNull(*paths)
      ?: throw IOException("Endpoint unavailable: ${paths.joinToString()}")
  }

  private suspend fun fetchMuseHttpJson(path: String): JsonElement? =
    withContext(Dispatchers.IO) {
      val url = if (path.startsWith("http")) path else "https://muse.ai$path"
      val builder = Request.Builder().url(url).get().header("Accept", "application/json")
      authRepository.currentBearerToken()?.takeIf { it.isNotBlank() }?.let {
        builder.header("Authorization", "Bearer $it")
      }
      authRepository.httpClient.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || raw.isBlank()) {
          if (resp.code == 404) return@use null
          throw HatchGatewayException(resp.code, "HTTP ${resp.code} on $path: ${raw.take(200)}")
        }
        authRepository.jsonCodec.parseToJsonElement(raw)
      }
    }

  private suspend fun postMuseHttpJson(path: String, bodyJson: String): JsonElement? =
    withContext(Dispatchers.IO) {
      val url = if (path.startsWith("http")) path else "https://muse.ai$path"
      val builder = Request.Builder()
        .url(url)
        .post(bodyJson.toRequestBody(jsonMediaType))
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")
      authRepository.currentBearerToken()?.takeIf { it.isNotBlank() }?.let {
        builder.header("Authorization", "Bearer $it")
      }
      authRepository.httpClient.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          if (resp.code == 404) return@use null
          throw HatchGatewayException(resp.code, "HTTP ${resp.code} on $path: ${raw.take(200)}")
        }
        if (raw.isBlank()) JsonObject(emptyMap()) else authRepository.jsonCodec.parseToJsonElement(raw)
      }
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

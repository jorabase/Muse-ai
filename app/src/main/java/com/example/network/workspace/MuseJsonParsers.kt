package com.example.network.workspace

import com.example.network.hatch.VmMediaFetcher
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Defensive JSON parsers matching Part 3 / Part 4 / Part 5 Muse & Hatch VM schemas.
 * Specifically extracts all generated image presentations, base64 payloads,
 * content[] blocks, tool_results, markdown images, and VM filesystem artifact paths.
 */
object MuseJsonParsers {

  private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }
  private val markdownImageRegex = Regex("""!\[([^]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
  private val sandboxLinkRegex = Regex("""\((sandbox:[^)\s]+|/tmp/[^)\s]+|/home/[^)\s]+|/workspace/[^)\s]+|/artifacts/[^)\s]+)\)""")

  fun parseSessionsPage(root: JsonElement, defaultArchived: Boolean = false): Pair<List<ChatSessionSummary>, String?> {
    val arr = extractArray(root, "sessions", "items", "threads", "data")
    val nextCursor = (root as? JsonObject)?.str("next_cursor", "nextCursor", "cursor")
    val list = arr.mapNotNull { el ->
      runCatching { parseSessionItem(el.jsonObject, defaultArchived) }.getOrNull()
    }.filter { item ->
      if (!defaultArchived) !item.isArchived else true
    }
    return sortSessions(list) to nextCursor
  }

  fun parseSingleSession(root: JsonElement, defaultArchived: Boolean = false): ChatSessionSummary? {
    val obj = root as? JsonObject ?: return null
    val sessionObj = obj["session"]?.let { runCatching { it.jsonObject }.getOrNull() }
      ?: obj["sessions"]?.let { runCatching { it.jsonArray.firstOrNull()?.jsonObject }.getOrNull() }
      ?: obj
    val archivedOverride = obj.bool("archived") ?: defaultArchived
    return runCatching { parseSessionItem(sessionObj, archivedOverride) }.getOrNull()
  }

  private fun parseSessionItem(obj: JsonObject, defaultArchived: Boolean): ChatSessionSummary? {
    val id = obj.str("session_id", "id", "thread_id", "chat_id") ?: return null
    val rawTitle = obj.str("title", "name", "topic")?.takeIf { it.isNotBlank() }
      ?: obj.str("snippet")?.take(48)?.takeIf { it.isNotBlank() }
      ?: "Muse Chat"
    val title = rawTitle.replace("\u2068", "").replace("\u2069", "").trim().ifBlank { "Muse Chat" }
    return ChatSessionSummary(
      id = id,
      title = title,
      snippet = obj.str("snippet", "last_message", "preview") ?: "",
      unreadCount = obj.int("unread_count", "unreadCount") ?: 0,
      isPinned = obj.bool("pinned", "is_pinned", "isPinned") ?: false,
      isArchived = obj.bool("archived", "is_archived", "isArchived") ?: defaultArchived,
      isPrimary = obj.bool("is_primary", "isPrimary") ?: false,
      isThread = obj.bool("is_thread", "isThread") ?: false,
      channel = obj.str("channel"),
      accountUsername = obj.str("account_username", "accountUsername"),
      canSendMessages = obj.bool("can_send_messages", "canSendMessages") ?: true,
      createdAtMs = obj.longVal("created_at_ms", "created_at", "createdAt"),
      updatedAtMs = obj.longVal("updated_at_ms", "updated_at", "updatedAt"),
    )
  }

  fun sortSessions(sessions: List<ChatSessionSummary>): List<ChatSessionSummary> {
    return sessions
      .distinctBy { it.id }
      .sortedWith(
        compareByDescending<ChatSessionSummary> { it.isPinned }
          .thenByDescending { it.isPrimary }
          .thenByDescending { it.updatedAtMs ?: it.createdAtMs ?: 0L }
      )
  }

  private val widgetPlaceholderRegex = Regex("""\[\[hatch_widget:[^]]+]]""")

  fun parseHistoryEvents(root: JsonElement): Pair<Long, List<ChatMessageItem>> {
    val arr = extractArray(root, "chat_events", "messages", "history", "items", "events", "turns", "data")
    var maxSeq = 0L
    val parsed = arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val seq = obj.longVal("seq", "sequence") ?: 0L
      if (seq > maxSeq) maxSeq = seq
      val payload = obj["payload"]?.let { runCatching { it.jsonObject }.getOrNull() }
      val targetObj = payload ?: obj
      val eventName = obj.str("event_name", "type")?.lowercase().orEmpty()
      val roleHint = targetObj.str("role", "sender", "author", "type")
        ?: if (eventName.contains("user")) "user" else "assistant"
      val fallbackTs = seq.takeIf { it > 0 } ?: (idx.toLong() + 1L)
      runCatching { parseChatMessageObject(targetObj, roleHint = roleHint, fallbackTimestampMs = fallbackTs) }.getOrNull()
    }
    return maxSeq to parsed.sortedBy { it.timestampMs }
  }

  fun parseChatHistory(root: JsonElement): List<ChatMessageItem> {
    return parseHistoryEvents(root).second
  }

  fun parseChatMessageObject(
    obj: JsonObject,
    roleHint: String? = null,
    fallbackTimestampMs: Long? = null,
  ): ChatMessageItem? {
    val roleStr = (obj.str("role", "sender", "author", "type") ?: roleHint ?: "assistant").lowercase()
    val role = when {
      roleStr.contains("user") || roleStr == "human" -> ChatRole.USER
      roleStr.contains("system") -> ChatRole.SYSTEM
      else -> ChatRole.ASSISTANT
    }

    val textBuilder = StringBuilder()
    val collectedAttachments = mutableListOf<ChatMediaAttachment>()
    val quickReplies = mutableListOf<String>()

    val contentEl = obj["content"]
    when (contentEl) {
      is JsonPrimitive -> textBuilder.append(contentEl.contentOrNull.orEmpty())
      is JsonArray -> {
        contentEl.forEach { part ->
          val partObj = part as? JsonObject
          if (partObj != null) {
            val partType = (partObj.str("type") ?: "").lowercase()
            if (partType == "text" || partType == "output_text" || partType == "input_text") {
              val t = partObj.str("text", "content", "value")
              if (!t.isNullOrBlank()) {
                if (textBuilder.isNotEmpty()) textBuilder.append("\n")
                textBuilder.append(t)
              }
            } else {
              extractMediaFromElement(partObj, collectedAttachments)
            }
          } else if (part is JsonPrimitive) {
            val s = part.contentOrNull.orEmpty()
            if (s.isNotBlank()) textBuilder.append(s)
          }
        }
      }
      is JsonObject -> {
        val t = contentEl.str("text", "markdown", "message")
        if (!t.isNullOrBlank()) textBuilder.append(t)
        extractMediaFromElement(contentEl, collectedAttachments)
      }
      null -> Unit
    }

    if (textBuilder.isBlank()) {
      val fallbackText = obj.str("display_text", "text", "message", "body", "output_text", "summary")
      if (!fallbackText.isNullOrBlank()) {
        textBuilder.append(fallbackText)
      }
    }

    // Extract media from all common Muse / OpenAI / Hatch VM artifact containers
    val mediaKeys = listOf(
      "attachments", "presentations", "presentation", "artifacts",
      "resources", "media", "images", "files", "tool_results",
      "tool_outputs", "outputs", "result", "image", "image_url",
      "widgets",
    )
    for (key in mediaKeys) {
      obj[key]?.let { extractMediaFromElement(it, collectedAttachments) }
    }

    // Extract option labels from widgets[].data.options[]
    obj["widgets"]?.let { widgetsEl ->
      if (widgetsEl is JsonArray) {
        widgetsEl.forEach { w ->
          val wObj = w as? JsonObject ?: return@forEach
          val dataObj = wObj["data"] as? JsonObject
          val options = dataObj?.get("options") as? JsonArray
          options?.forEach { opt ->
            val label = (opt as? JsonPrimitive)?.contentOrNull
              ?: (opt as? JsonObject)?.str("label", "title", "text", "value")
            if (!label.isNullOrBlank()) quickReplies.add(label)
          }
        }
      }
    }

    // Also parse markdown images & local sandbox image links inside text
    extractMediaFromMarkdown(textBuilder.toString(), collectedAttachments)

    obj["quick_replies"]?.let { el ->
      if (el is JsonArray) {
        el.forEach { q ->
          val txt = (q as? JsonPrimitive)?.contentOrNull ?: (q as? JsonObject)?.str("title", "label", "text")
          if (!txt.isNullOrBlank()) quickReplies.add(txt)
        }
      }
    }
    obj["suggestions"]?.let { el ->
      if (el is JsonArray && quickReplies.isEmpty()) {
        el.forEach { q ->
          val txt = (q as? JsonPrimitive)?.contentOrNull ?: (q as? JsonObject)?.str("title", "label", "text")
          if (!txt.isNullOrBlank()) quickReplies.add(txt)
        }
      }
    }

    val finalText = textBuilder.toString()
      .replace(widgetPlaceholderRegex, "")
      .trim()
    val dedupedMedia = dedupeAttachments(collectedAttachments)
    if (finalText.isBlank() && dedupedMedia.isEmpty()) return null

    val id = obj.str("message_id", "id", "uuid") ?: UUID.randomUUID().toString()
    val ts = obj.longVal("timestamp_ms", "created_at_ms", "created_at", "timestamp")
      ?: fallbackTimestampMs
      ?: System.currentTimeMillis()
    val shareId = obj.str("share_id", "shortcode")
    val shareUrl = obj.str("share_url") ?: shareId?.let { "https://muse.ai/share/m/$it" }

    val reactions = parseReactions(obj)

    return ChatMessageItem(
      id = id,
      role = role,
      text = finalText,
      timestampMs = ts,
      attachments = dedupedMedia,
      quickReplies = quickReplies.distinct(),
      reactions = reactions,
      shareUrl = shareUrl,
      isStreaming = false,
    )
  }

  private fun parseReactions(obj: JsonObject): List<String> {
    val result = mutableListOf<String>()
    obj["reactions"]?.let { el ->
      when (el) {
        is JsonArray -> el.forEach { item ->
          val r = (item as? JsonPrimitive)?.contentOrNull
            ?: (item as? JsonObject)?.str("emoji", "reaction", "type", "value")
          if (!r.isNullOrBlank()) result.add(r)
        }
        is JsonObject -> el.entries.forEach { (k, _) ->
          if (k.isNotBlank()) result.add(k)
        }
        is JsonPrimitive -> el.contentOrNull?.takeIf { it.isNotBlank() }?.let { result.add(it) }
      }
    }
    obj["reaction"]?.let { el ->
      val single = (el as? JsonPrimitive)?.contentOrNull
        ?: (el as? JsonObject)?.str("emoji", "reaction", "type", "value")
      if (!single.isNullOrBlank()) result.add(single)
    }
    return result.distinct()
  }

  /**
   * Deeply traverses any presentation/attachment/artifact JSON element to recover
   * generated image URLs, base64 payloads, or VM file paths.
   */
  fun extractMediaFromElement(
    element: JsonElement?,
    out: MutableList<ChatMediaAttachment>,
    depth: Int = 0,
  ) {
    if (element == null || depth > 7) return
    when (element) {
      is JsonArray -> {
        element.forEach { extractMediaFromElement(it, out, depth + 1) }
      }
      is JsonPrimitive -> {
        val raw = element.contentOrNull?.trim().orEmpty()
        if ((raw.startsWith("{") && raw.endsWith("}")) || (raw.startsWith("[") && raw.endsWith("]"))) {
          val nested = runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull()
          if (nested != null) {
            extractMediaFromElement(nested, out, depth + 1)
          }
        }
        maybeAddMediaString(raw, null, null, out)
      }
      is JsonObject -> {
        val mime = element.str("mime_type", "mimeType", "media_type", "content_type")
        val title = element.str("title", "name", "filename", "file_name", "alt", "caption")

        // Base64 payloads
        val b64 = element.str("b64_json", "image_base64", "base64", "content_base64")
          ?: if (element.str("type") == "base64") element.str("data") else null
        if (!b64.isNullOrBlank()) {
          val cleanMime = mime?.takeIf { it.startsWith("image/", true) } ?: "image/png"
          val uri = if (b64.startsWith("data:", true)) b64 else "data:$cleanMime;base64,$b64"
          out.add(ChatMediaAttachment(url = uri, mimeType = cleanMime, title = title))
        }

        // Direct URL / path fields
        val urlCandidate = element.str(
          "url", "image_url", "imageUrl", "media_url", "mediaUrl",
          "src", "href", "download_url", "asset_url", "cdn_url",
          "thumbnail_url", "preview_url", "uri", "signed_url",
        )
        if (!urlCandidate.isNullOrBlank()) {
          maybeAddMediaString(urlCandidate, mime, title, out)
        }

        // VM filesystem path fields
        val vmPath = element.str(
          "path", "file_path", "filePath", "artifact_path",
          "output_path", "local_path", "vm_path", "fs_path",
        )
        if (!vmPath.isNullOrBlank()) {
          val resolved = VmMediaFetcher.toVmUri(vmPath)
          val resolvedMime = mime ?: guessMimeFromPath(vmPath)
          out.add(
            ChatMediaAttachment(
              url = resolved,
              mimeType = resolvedMime,
              title = title ?: vmPath.substringAfterLast('/'),
              vmPath = vmPath,
            )
          )
        }

        // Recurse known nested child objects/arrays
        val nestedKeys = listOf(
          "image_url", "image", "source", "file", "asset", "artifact",
          "presentation", "presentations", "attachments", "artifacts",
          "resources", "media", "images", "files", "data", "payload",
          "result", "output", "outputs", "content", "blocks", "items", "variants",
        )
        for (k in nestedKeys) {
          element[k]?.let { child ->
            extractMediaFromElement(child, out, depth + 1)
          }
        }
      }
    }
  }

  fun extractMediaFromMarkdown(text: String, out: MutableList<ChatMediaAttachment>) {
    if (text.isBlank()) return
    markdownImageRegex.findAll(text).forEach { match ->
      val alt = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
      val rawUrl = match.groupValues.getOrNull(2).orEmpty().trim()
      maybeAddMediaString(rawUrl, null, alt, out)
    }
    sandboxLinkRegex.findAll(text).forEach { match ->
      val rawPath = match.groupValues.getOrNull(1).orEmpty().removePrefix("sandbox:")
      if (isLikelyImagePathOrUrl(rawPath)) {
        maybeAddMediaString(rawPath, null, rawPath.substringAfterLast('/'), out)
      }
    }
  }

  private fun maybeAddMediaString(
    raw: String,
    mimeHint: String?,
    title: String?,
    out: MutableList<ChatMediaAttachment>,
  ) {
    if (raw.isBlank()) return
    val clean = raw.removePrefix("sandbox:")
    val lower = clean.lowercase()
    val looksLikeRelativeImg = lower.endsWith(".png") ||
      lower.endsWith(".jpg") ||
      lower.endsWith(".jpeg") ||
      lower.endsWith(".webp") ||
      lower.endsWith(".gif")
    val looksValid = lower.startsWith("data:image/") ||
      lower.startsWith("muse-vm://") ||
      lower.startsWith("http://") ||
      lower.startsWith("https://") ||
      lower.startsWith("/fs/") ||
      lower.startsWith("/files/") ||
      lower.startsWith("/api/files/") ||
      lower.startsWith("/tmp/") ||
      lower.startsWith("/home/") ||
      lower.startsWith("/workspace/") ||
      lower.startsWith("/artifacts/") ||
      lower.startsWith("artifacts/") ||
      looksLikeRelativeImg

    if (!looksValid) return

    val resolvedUrl = when {
      lower.startsWith("/api/") -> "https://muse.ai$clean"
      lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("data:") || lower.startsWith("muse-vm://") -> clean
      else -> VmMediaFetcher.toVmUri(clean)
    }

    val mime = mimeHint?.takeIf { it.isNotBlank() } ?: guessMimeFromPath(clean)
    val isImgOrKnownMedia = mime.startsWith("image/", true) ||
      isLikelyImagePathOrUrl(clean) ||
      lower.startsWith("data:image/") ||
      lower.startsWith("muse-vm://") ||
      lower.contains("fbcdn.net") ||
      lower.contains("oaiusercontent") ||
      lower.contains("/files/") ||
      lower.contains("/fs/read")

    if (isImgOrKnownMedia) {
      out.add(
        ChatMediaAttachment(
          url = resolvedUrl,
          mimeType = mime,
          title = title,
          vmPath = if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("data:")) clean else null,
        )
      )
    }
  }

  private fun isLikelyImagePathOrUrl(s: String): Boolean {
    val l = s.lowercase().substringBefore('?')
    return l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg") ||
      l.endsWith(".webp") || l.endsWith(".gif") || l.endsWith(".svg") ||
      l.contains("image") || l.contains("avatar") || l.contains("media")
  }

  private fun guessMimeFromPath(path: String): String {
    val l = path.lowercase().substringBefore('?')
    return when {
      l.endsWith(".jpg") || l.endsWith(".jpeg") -> "image/jpeg"
      l.endsWith(".webp") -> "image/webp"
      l.endsWith(".gif") -> "image/gif"
      l.endsWith(".pdf") -> "application/pdf"
      else -> "image/png"
    }
  }

  fun dedupeAttachments(list: List<ChatMediaAttachment>): List<ChatMediaAttachment> {
    return list.distinctBy { it.url }
  }

  // ---------- VM Filesystem (`/fs/list`) ----------

  fun parseVmFiles(root: JsonElement): List<VmFileEntry> {
    val arr = extractArray(root, "entries", "files", "items", "list", "data")
    return arr.mapNotNull { el ->
      val obj = el as? JsonObject ?: return@mapNotNull null
      val path = obj.str("path", "full_path", "fullPath", "name") ?: return@mapNotNull null
      val name = obj.str("name", "filename") ?: path.substringAfterLast('/').ifBlank { path }
      val typeStr = obj.str("type", "kind")?.lowercase().orEmpty()
      val isDir = obj.bool("is_dir", "isDirectory", "is_directory") ?: (typeStr == "dir" || typeStr == "directory")
      VmFileEntry(
        name = name,
        path = path,
        isDirectory = isDir,
        sizeBytes = obj.longVal("size", "size_bytes", "bytes"),
        modifiedAtMs = obj.longVal("modified_at_ms", "mtime_ms", "updated_at_ms", "mtime"),
        mimeType = obj.str("mime_type", "content_type"),
      )
    }.sortedWith(compareByDescending<VmFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
  }

  // ---------- Feed / Ideas / Goals / Spaces / Tasks / Approvals / Connectors ----------

  fun parseFeed(root: JsonElement): List<FeedUnitItem> {
    val nestedDaysUnits = mutableListOf<JsonElement>()
    val rootObj = root as? JsonObject
    val daysArr = rootObj?.get("days") as? JsonArray
    daysArr?.forEach { dayEl ->
      val dayObj = dayEl as? JsonObject ?: return@forEach
      val editionsArr = dayObj["editions"] as? JsonArray ?: return@forEach
      editionsArr.forEach { edEl ->
        val edObj = edEl as? JsonObject ?: return@forEach
        val unitsArr = edObj["units"] as? JsonArray ?: return@forEach
        nestedDaysUnits.addAll(unitsArr)
      }
    }
    val arr = if (nestedDaysUnits.isNotEmpty()) {
      nestedDaysUnits
    } else {
      extractArray(root, "items", "feed", "units", "entries", "posts", "cards", "data")
    }
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val id = obj.str("id", "unit_id", "item_id") ?: "feed_$idx"
      val title = obj.str("title", "headline", "heading", "topic") ?: obj.str("summary")?.take(54) ?: return@mapIndexedNotNull null
      val body = obj.str("body", "summary", "description", "content", "text", "subtitle") ?: ""
      val img = obj.str("image_url", "thumbnail_url", "cover_url", "icon_url")
        ?: obj["media"]?.let { m -> (m as? JsonObject)?.str("url", "image_url") }
      FeedUnitItem(
        id = id,
        title = title,
        body = body,
        category = obj.str("category", "tag", "type", "source") ?: "",
        timestampText = obj.str("created_at", "timestamp", "time_label") ?: "",
        imageUrl = img?.let { if (it.startsWith("/")) VmMediaFetcher.toVmUri(it) else it },
        promptAction = obj.str("prompt", "follow_up_prompt", "action_prompt"),
        reaction = obj.str("reaction", "user_reaction"),
      )
    }
  }

  fun parseIdeas(root: JsonElement): List<IdeaCardItem> {
    val arr = extractArray(root, "ideas", "items", "cards", "suggestions", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "name", "headline") ?: return@mapIndexedNotNull null
      val prompt = obj.str("prompt", "instruction", "query", "description") ?: title
      IdeaCardItem(
        id = obj.str("id", "idea_id") ?: "idea_$idx",
        title = title,
        description = obj.str("description", "subtitle", "summary") ?: "",
        prompt = prompt,
        category = obj.str("category", "tag") ?: "",
        badge = obj.str("badge", "label") ?: "",
      )
    }
  }

  fun parseGoals(root: JsonElement): List<GoalItem> {
    val arr = extractArray(root, "goals", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "name", "goal") ?: return@mapIndexedNotNull null
      GoalItem(
        id = obj.str("id", "goal_id") ?: "goal_$idx",
        title = title,
        description = obj.str("description", "notes", "summary") ?: "",
        status = obj.str("status", "state") ?: "active",
        progressPercent = obj.int("progress", "progress_percent"),
        cadence = obj.str("cadence", "frequency", "target_date") ?: "",
      )
    }
  }

  fun parseSpaces(root: JsonElement): List<SpaceItem> {
    val arr = extractArray(root, "spaces", "peer_spaces", "peers", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "name", "display_name") ?: return@mapIndexedNotNull null
      SpaceItem(
        id = obj.str("id", "space_id", "peer_id") ?: "space_$idx",
        title = title,
        description = obj.str("description", "summary", "topic") ?: "",
        role = obj.str("role", "membership_role") ?: "member",
        memberCount = obj.int("member_count", "members_count") ?: 1,
        sharedFrameUrl = obj.str("frame_url", "shared_space_frame_url", "url"),
        coverImageUrl = obj.str("cover_url", "avatar_url", "photo_url"),
      )
    }
  }

  fun parseTasks(root: JsonElement): List<ScheduledTaskItem> {
    val arr = extractArray(root, "tasks", "jobs", "schedules", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "name", "prompt", "instruction") ?: return@mapIndexedNotNull null
      ScheduledTaskItem(
        id = obj.str("id", "task_id", "job_id") ?: "task_$idx",
        title = title,
        description = obj.str("description", "instruction", "summary") ?: "",
        schedule = obj.str("schedule", "cron", "cadence", "next_run") ?: "",
        status = obj.str("status", "state") ?: "active",
        sessionId = obj.str("session_id", "sessionId"),
      )
    }
  }

  fun parseActivity(root: JsonElement): List<ActivityEntryItem> {
    val arr = extractArray(root, "activity", "events", "logs", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "action", "tool", "name", "type") ?: return@mapIndexedNotNull null
      ActivityEntryItem(
        id = obj.str("id", "event_id") ?: "act_$idx",
        title = title,
        detail = obj.str("detail", "description", "summary", "message") ?: "",
        status = obj.str("status", "outcome") ?: "",
        timestampText = obj.str("timestamp", "created_at", "time") ?: "",
      )
    }
  }

  fun parseApprovals(root: JsonElement): List<ApprovalItem> {
    val arr = extractArray(root, "approvals", "pending", "items", "requests", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val title = obj.str("title", "action", "tool_name", "summary") ?: return@mapIndexedNotNull null
      ApprovalItem(
        id = obj.str("id", "approval_id", "request_id") ?: "apr_$idx",
        title = title,
        description = obj.str("description", "reason", "details", "command") ?: "",
        riskLevel = obj.str("risk_level", "severity") ?: "",
        target = obj.str("target", "resource", "domain") ?: "",
        status = obj.str("status", "state") ?: "pending",
      )
    }
  }

  fun parseConnectors(root: JsonElement): List<ConnectorItem> {
    val arr = extractArray(root, "connectors", "skills", "integrations", "catalog", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val name = obj.str("name", "title", "display_name", "provider") ?: return@mapIndexedNotNull null
      ConnectorItem(
        id = obj.str("id", "connector_id", "slug", "provider") ?: "conn_$idx",
        name = name,
        description = obj.str("description", "summary") ?: "",
        category = obj.str("category", "type") ?: "",
        connected = obj.bool("connected", "is_connected", "enabled") ?: false,
        authUrl = obj.str("auth_url", "oauth_url", "connect_url"),
      )
    }
  }

  fun parseChannels(root: JsonElement): List<ChannelStatusItem> {
    val arr = extractArray(root, "channels", "items", "data")
    return arr.mapIndexedNotNull { idx, el ->
      val obj = el as? JsonObject ?: return@mapIndexedNotNull null
      val name = obj.str("name", "channel", "platform", "title") ?: return@mapIndexedNotNull null
      ChannelStatusItem(
        id = obj.str("id", "channel_id", "channel", "platform") ?: "ch_$idx",
        name = name,
        connected = obj.bool("connected", "is_connected", "enabled", "active") ?: false,
        handle = obj.str("handle", "username", "phone_number", "account_name"),
        statusText = obj.str("status", "status_text") ?: "",
      )
    }
  }

  fun parseAccountOverview(root: JsonElement): MuseAccountOverview {
    val obj = (root as? JsonObject)?.let { o ->
      o["user"]?.let { runCatching { it.jsonObject }.getOrNull() }
        ?: o["account"]?.let { runCatching { it.jsonObject }.getOrNull() }
        ?: o["profile"]?.let { runCatching { it.jsonObject }.getOrNull() }
        ?: o
    } ?: JsonObject(emptyMap())
    return MuseAccountOverview(
      fullName = obj.str("full_name", "display_name", "name") ?: "",
      username = obj.str("username", "handle") ?: "",
      email = obj.str("email", "contact_email") ?: "",
      phone = obj.str("phone", "phone_number") ?: "",
      userId = obj.str("user_id", "id", "account_id") ?: "",
      avatarUrl = obj.str("avatar_url", "profile_picture_url", "picture"),
      planName = obj.str("plan", "tier", "subscription_tier") ?: "",
      creditsDisplay = obj.str("credits_display", "credits", "balance") ?: "",
    )
  }

  fun parseInviteInfo(root: JsonElement): InviteInfo {
    val obj = root as? JsonObject ?: JsonObject(emptyMap())
    return InviteInfo(
      invitesRemaining = obj.int("invites_remaining", "remaining", "remaining_count"),
      inviteCode = obj.str("code", "invite_code", "token"),
      redeemStatusMessage = obj.str("message", "status", "detail"),
      referralUrl = obj.str("url", "referral_url", "invite_url"),
    )
  }

  fun parseTokenUsage(root: JsonElement): TokenUsageInfo {
    val obj = (root as? JsonObject)?.let { o ->
      o["usage"]?.let { runCatching { it.jsonObject }.getOrNull() } ?: o
    } ?: JsonObject(emptyMap())
    val modelsArr = obj["available_models"]?.let { runCatching { it.jsonArray }.getOrNull() }
      ?: obj["models"]?.let { runCatching { it.jsonArray }.getOrNull() }
    val models = modelsArr?.mapNotNull { m ->
      (m as? JsonPrimitive)?.contentOrNull ?: (m as? JsonObject)?.str("id", "name", "model")
    } ?: emptyList()

    return TokenUsageInfo(
      activeModel = obj.str("active_model", "model", "default_model") ?: "",
      tokensUsed = obj.longVal("tokens_used", "used_tokens", "total_tokens"),
      tokensLimit = obj.longVal("tokens_limit", "token_limit", "quota"),
      contextUsed = obj.longVal("context_used", "context_tokens"),
      contextLimit = obj.longVal("context_limit", "max_context_tokens"),
      periodLabel = obj.str("period", "billing_period", "reset_at") ?: "",
      availableModels = models,
    )
  }

  // ---------- JSON Primitive Helpers ----------

  private fun extractArray(root: JsonElement, vararg keys: String): List<JsonElement> {
    if (root is JsonArray) return root
    if (root is JsonObject) {
      for (k in keys) {
        val v = root[k]
        if (v is JsonArray) return v
        if (v is JsonObject) {
          for (inner in keys) {
            val iv = v[inner]
            if (iv is JsonArray) return iv
          }
        }
      }
    }
    return emptyList()
  }

  fun JsonObject.str(vararg keys: String): String? {
    for (k in keys) {
      val v = this[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
      if (!v.isNullOrBlank()) return v
    }
    return null
  }

  fun JsonObject.bool(vararg keys: String): Boolean? {
    for (k in keys) {
      val v = this[k]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() }
      if (v != null) return v
    }
    return null
  }

  fun JsonObject.int(vararg keys: String): Int? {
    for (k in keys) {
      val v = this[k]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
      if (v != null) return v
    }
    return null
  }

  fun JsonObject.longVal(vararg keys: String): Long? {
    for (k in keys) {
      val v = this[k]?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() }
      if (v != null) return v
    }
    return null
  }
}

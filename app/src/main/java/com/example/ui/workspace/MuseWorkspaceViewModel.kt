package com.example.ui.workspace

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.network.auth.HatchAuthRepository
import com.example.network.hatch.HatchGatewayStateSnapshot
import com.example.network.voice.MuseVoiceAsrClient
import com.example.network.voice.VoiceCallConnectionState
import com.example.network.workspace.ActivityEntryItem
import com.example.network.workspace.ApprovalItem
import com.example.network.workspace.ChannelStatusItem
import com.example.network.workspace.ChatMediaAttachment
import com.example.network.workspace.ChatMessageItem
import com.example.network.workspace.ChatRole
import com.example.network.workspace.ChatSessionSummary
import com.example.network.workspace.ConnectorItem
import com.example.network.workspace.FeedUnitItem
import com.example.network.workspace.GoalItem
import com.example.network.workspace.GraphQLResponse
import com.example.network.workspace.IdeaCardItem
import com.example.network.workspace.InviteInfo
import com.example.network.workspace.MuseAccountOverview
import com.example.network.workspace.MuseJsonParsers
import com.example.network.workspace.MuseWorkspaceRepository
import com.example.network.workspace.PendingPhotoAttachment
import com.example.network.workspace.ScheduledTaskItem
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.SettingsSubScreen
import com.example.network.workspace.SpaceItem
import com.example.network.workspace.StoredCredentialEntry
import com.example.network.workspace.TokenUsageInfo
import com.example.network.workspace.TravelerProfileData
import com.example.network.workspace.VmFileEntry
import com.example.network.workspace.WorkspaceTab
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString

data class MuseWorkspaceUiState(
  val selectedTab: WorkspaceTab = WorkspaceTab.MAIN_CHAT,
  val settingsSubScreen: SettingsSubScreen = SettingsSubScreen.ROOT,
  val activeProfileTab: Int = 0, // 0=Activity, 1=Approvals, 2=Browser, 3=Identity, 4=Email
  val sessionViewMode: String = "active", // "active" | "archived"
  val searchQuery: String = "",
  val sessions: List<ChatSessionSummary> = emptyList(),
  val archivedSessions: List<ChatSessionSummary> = emptyList(),
  val nextActiveCursor: String? = null,
  val nextArchivedCursor: String? = null,
  val isLoadingSessions: Boolean = false,
  val activeSessionId: String = "",
  val activeMessages: List<ChatMessageItem> = emptyList(),
  val isLoadingMessages: Boolean = false,
  val composerText: String = "",
  val pendingPhotos: List<PendingPhotoAttachment> = emptyList(),
  val isSending: Boolean = false,
  val streamingPartialText: String = "",
  val streamingMedia: List<ChatMediaAttachment> = emptyList(),
  val hasUnreadThreads: Boolean = false,
  val workspaceError: String? = null,
  val gatewayState: HatchGatewayStateSnapshot = HatchGatewayStateSnapshot(),
  val feedState: SectionLoadState<List<FeedUnitItem>> = SectionLoadState.Idle,
  val ideasState: SectionLoadState<List<IdeaCardItem>> = SectionLoadState.Idle,
  val goalsState: SectionLoadState<List<GoalItem>> = SectionLoadState.Idle,
  val spacesState: SectionLoadState<List<SpaceItem>> = SectionLoadState.Idle,
  val filesState: SectionLoadState<List<VmFileEntry>> = SectionLoadState.Idle,
  val currentDirectory: String = ".",
  val previewFileTitle: String? = null,
  val previewFileText: String? = null,
  val tasksState: SectionLoadState<List<ScheduledTaskItem>> = SectionLoadState.Idle,
  val activityState: SectionLoadState<List<ActivityEntryItem>> = SectionLoadState.Idle,
  val approvalsState: SectionLoadState<List<ApprovalItem>> = SectionLoadState.Idle,
  val connectorsState: SectionLoadState<List<ConnectorItem>> = SectionLoadState.Idle,
  val channelsState: SectionLoadState<List<ChannelStatusItem>> = SectionLoadState.Idle,
  val selectedConnector: ConnectorItem? = null,
  val connectorPermissionsMap: Map<String, Map<String, String>> = emptyMap(),
  val accountOverview: SectionLoadState<MuseAccountOverview> = SectionLoadState.Idle,
  val inviteInfo: InviteInfo? = null,
  val inviteSheetVisible: Boolean = false,
  val tokenUsage: TokenUsageInfo? = null,
  val lastGraphQlResponse: GraphQLResponse? = null,
  val browserUrl: String = "https://muse.ai",
  val activeCloudBrowserUrl: String? = null,
  val isUserInBrowserControl: Boolean = false,
  val voicePiPActive: Boolean = false,
  val voiceCaptionsEnabled: Boolean = true,
  val soulContent: String? = null,
  val memoryContent: String? = null,
  val isLoadingIdentityDocs: Boolean = false,
  val themeMode: String = "system",
  val chatThemeKey: String = "default",
  val avatarSizeLabel: String = "Extra large",
  val avatarBackgroundLabel: String = "System",
  val selectedVoiceName: String = "Placid Dock",
  val liveAvatarEnabled: Boolean = true,
  val backgroundConversationsEnabled: Boolean = true,
  val voiceAutoSpeak: Boolean = true,
  val allowNotifications: Boolean = true,
  val appLockRequired: Boolean = false,
  val helpImproveAiModels: Boolean = true,
  val allowCommunityDevices: Boolean = false,
  val connectorDefaultPolicy: String = "ask_some",
  val webAccessDefaultPolicy: String = "ask_some",
  val feedPromptInstruction: String = "Make me a feed about my interests. Keep the tone clear and direct. Ensure it is quick to skim. Try to avoid clickbait.",
  val feedPromptDismissed: Boolean = false,
  val savedCredentials: List<StoredCredentialEntry> = emptyList(),
  val travelerProfile: TravelerProfileData = TravelerProfileData(),
) {
  val activeSessionTitle: String
    get() = (sessions + archivedSessions).firstOrNull { it.id == activeSessionId }?.title ?: "Muse"

  val visibleSessions: List<ChatSessionSummary>
    get() {
      val base = if (sessionViewMode == "archived") archivedSessions else sessions
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return base
      return base.filter {
        it.title.lowercase().contains(q) || it.snippet.lowercase().contains(q)
      }
    }

  val isRootTab: Boolean
    get() = selectedTab in ROOT_TABS &&
      activeCloudBrowserUrl == null &&
      selectedTab != WorkspaceTab.VOICE_CALL &&
      selectedTab != WorkspaceTab.MUSE_PROFILE &&
      selectedTab != WorkspaceTab.SETTINGS

  companion object {
    val ROOT_TABS = listOf(
      WorkspaceTab.MAIN_CHAT,
      WorkspaceTab.FEED,
      WorkspaceTab.IDEAS,
      WorkspaceTab.GOALS,
      WorkspaceTab.LIBRARY,
    )
  }
}

class MuseWorkspaceViewModel(
  private val application: Application,
  val authRepository: HatchAuthRepository,
) : ViewModel() {

  val repository = MuseWorkspaceRepository(application.applicationContext, authRepository)
  val voiceClient = MuseVoiceAsrClient(application.applicationContext, authRepository)

  private val _uiState = MutableStateFlow(MuseWorkspaceUiState())
  val uiState: StateFlow<MuseWorkspaceUiState> = _uiState.asStateFlow()

  val voiceConnectionState: StateFlow<VoiceCallConnectionState> = voiceClient.connectionState
  val voiceTranscript: StateFlow<String> = voiceClient.liveTranscript
  val voiceMicLevel: StateFlow<Float> = voiceClient.micLevel
  val voiceIsMuted: StateFlow<Boolean> = voiceClient.isMuted

  private var initializedGateway = false
  private var sendJob: Job? = null

  init {
    viewModelScope.launch {
      repository.gatewayStateFlow.collect { snap ->
        _uiState.update { it.copy(gatewayState = snap) }
      }
    }
    viewModelScope.launch {
      authRepository.persistedSessionFlow.collect { persisted ->
        val creds = runCatching {
          authRepository.jsonCodec.decodeFromString(
            ListSerializer(StoredCredentialEntry.serializer()),
            persisted.savedCredentialsJson,
          )
        }.getOrDefault(emptyList())
        val traveler = if (persisted.travelerDetailsJson.isNotBlank()) {
          runCatching {
            authRepository.jsonCodec.decodeFromString(
              TravelerProfileData.serializer(),
              persisted.travelerDetailsJson,
            )
          }.getOrDefault(TravelerProfileData())
        } else {
          TravelerProfileData()
        }
        _uiState.update {
          it.copy(
            themeMode = persisted.themeMode,
            chatThemeKey = persisted.chatThemeKey,
            avatarSizeLabel = persisted.avatarSizeLabel,
            avatarBackgroundLabel = persisted.avatarBackgroundLabel,
            selectedVoiceName = persisted.selectedVoiceName,
            liveAvatarEnabled = persisted.liveAvatarEnabled,
            backgroundConversationsEnabled = persisted.backgroundConversationsEnabled,
            voiceAutoSpeak = persisted.voiceAutoSpeak,
            allowNotifications = persisted.allowNotifications,
            appLockRequired = persisted.appLockRequired,
            helpImproveAiModels = persisted.helpImproveAiModels,
            allowCommunityDevices = persisted.allowCommunityDevices,
            connectorDefaultPolicy = persisted.connectorDefaultPolicy,
            webAccessDefaultPolicy = persisted.webAccessDefaultPolicy,
            feedPromptInstruction = persisted.feedPromptInstruction,
            feedPromptDismissed = persisted.feedPromptDismissed,
            savedCredentials = creds,
            travelerProfile = traveler,
          )
        }
      }
    }
  }

  fun onWorkspaceEntered() {
    if (initializedGateway) return
    initializedGateway = true
    connectAndLoadInitialData()
  }

  fun connectAndLoadInitialData(forceReconnect: Boolean = false) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSessions = true, workspaceError = null) }
      try {
        repository.connectGateway(forceReconnect = forceReconnect)
        val (activeList, nextCursor) = repository.fetchSessions(view = "active", cursor = null)
        val unread = repository.hasUnreadThreads()
        val chosenId = _uiState.value.activeSessionId.ifBlank { activeList.firstOrNull()?.id.orEmpty() }
        _uiState.update {
          it.copy(
            isLoadingSessions = false,
            sessions = activeList,
            nextActiveCursor = nextCursor,
            activeSessionId = chosenId,
            hasUnreadThreads = unread,
          )
        }
        if (chosenId.isNotBlank()) {
          loadMessagesForSession(chosenId)
        }
        launch { refreshTokenUsage() }
        launch { runCatching { repository.fetchSpaces() }.onSuccess { sp -> _uiState.update { it.copy(spacesState = SectionLoadState.Ready(sp)) } } }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            isLoadingSessions = false,
            workspaceError = t.message ?: "Failed connecting to Confidential VM gateway.",
          )
        }
      }
    }
  }

  fun refreshSessions(viewMode: String = _uiState.value.sessionViewMode) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSessions = true, workspaceError = null, sessionViewMode = viewMode) }
      try {
        val (list, cursor) = repository.fetchSessions(view = viewMode, cursor = null)
        _uiState.update {
          if (viewMode == "archived") {
            it.copy(isLoadingSessions = false, archivedSessions = list, nextArchivedCursor = cursor)
          } else {
            it.copy(isLoadingSessions = false, sessions = list, nextActiveCursor = cursor)
          }
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(isLoadingSessions = false, workspaceError = t.message) }
      }
    }
  }

  fun loadMoreSessions() {
    val state = _uiState.value
    val isArchived = state.sessionViewMode == "archived"
    val cursor = if (isArchived) state.nextArchivedCursor else state.nextActiveCursor
    if (cursor.isNullOrBlank() || state.isLoadingSessions) return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSessions = true) }
      try {
        val (more, next) = repository.fetchSessions(view = state.sessionViewMode, cursor = cursor)
        _uiState.update {
          if (isArchived) {
            it.copy(
              isLoadingSessions = false,
              archivedSessions = MuseJsonParsers.sortSessions(it.archivedSessions + more),
              nextArchivedCursor = next,
            )
          } else {
            it.copy(
              isLoadingSessions = false,
              sessions = MuseJsonParsers.sortSessions(it.sessions + more),
              nextActiveCursor = next,
            )
          }
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(isLoadingSessions = false, workspaceError = t.message) }
      }
    }
  }

  fun selectSession(sessionId: String) {
    _uiState.update {
      it.copy(
        selectedTab = WorkspaceTab.MAIN_CHAT,
        activeSessionId = sessionId,
        workspaceError = null,
      )
    }
    loadMessagesForSession(sessionId)
  }

  fun startNewChat() {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          selectedTab = WorkspaceTab.MAIN_CHAT,
          activeSessionId = "",
          activeMessages = emptyList(),
          workspaceError = null,
        )
      }
      runCatching { repository.startNewSession() }
        .onSuccess { newId ->
          val summary = ChatSessionSummary(id = newId, title = "New conversation", updatedAtMs = System.currentTimeMillis())
          _uiState.update {
            it.copy(
              activeSessionId = newId,
              sessions = MuseJsonParsers.sortSessions(listOf(summary) + it.sessions),
            )
          }
        }
    }
  }

  fun renameSession(sessionId: String, newTitle: String) {
    viewModelScope.launch {
      try {
        repository.renameSession(sessionId, newTitle)
        _uiState.update { st ->
          st.copy(
            sessions = st.sessions.map { if (it.id == sessionId) it.copy(title = newTitle.trim()) else it },
            archivedSessions = st.archivedSessions.map { if (it.id == sessionId) it.copy(title = newTitle.trim()) else it },
          )
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun togglePinSession(session: ChatSessionSummary) {
    val nextPin = !session.isPinned
    viewModelScope.launch {
      try {
        repository.pinSession(session.id, nextPin)
        _uiState.update { st ->
          val updated = st.sessions.map { if (it.id == session.id) it.copy(isPinned = nextPin) else it }
          st.copy(sessions = MuseJsonParsers.sortSessions(updated))
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun toggleArchiveSession(session: ChatSessionSummary) {
    val nextArch = !session.isArchived
    viewModelScope.launch {
      try {
        repository.archiveSession(session.id, nextArch)
        refreshSessions("active")
        refreshSessions("archived")
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun deleteSession(sessionId: String) {
    if (voiceConnectionState.value is VoiceCallConnectionState.Live) {
      _uiState.update { it.copy(workspaceError = "End your active voice call before deleting a chat session.") }
      return
    }
    viewModelScope.launch {
      try {
        repository.deleteSession(sessionId)
        _uiState.update { st ->
          val remaining = st.sessions.filterNot { it.id == sessionId }
          val nextId = if (st.activeSessionId == sessionId) remaining.firstOrNull()?.id.orEmpty() else st.activeSessionId
          st.copy(
            sessions = remaining,
            archivedSessions = st.archivedSessions.filterNot { it.id == sessionId },
            activeSessionId = nextId,
            activeMessages = if (st.activeSessionId == sessionId) emptyList() else st.activeMessages,
          )
        }
        val curId = _uiState.value.activeSessionId
        if (curId.isNotBlank()) loadMessagesForSession(curId)
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  private fun loadMessagesForSession(sessionId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingMessages = true, workspaceError = null) }
      try {
        val msgs = repository.fetchChatHistory(sessionId)
        _uiState.update {
          if (it.activeSessionId == sessionId) {
            it.copy(isLoadingMessages = false, activeMessages = msgs)
          } else it
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(isLoadingMessages = false, workspaceError = t.message) }
      }
    }
  }

  fun onSearchQueryChanged(q: String) = _uiState.update { it.copy(searchQuery = q) }
  fun onComposerChanged(v: String) = _uiState.update { it.copy(composerText = v) }
  fun dismissWorkspaceError() = _uiState.update { it.copy(workspaceError = null) }

  fun addPickedPhotoUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val cr = application.contentResolver
      val mime = cr.getType(uri) ?: "image/jpeg"
      var name = "attachment_${System.currentTimeMillis()}"
      var size = 0
      cr.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
          if (sizeIdx >= 0) size = cursor.getInt(sizeIdx)
        }
      }
      val attachment = PendingPhotoAttachment(uri, name, mime, size)
      _uiState.update { it.copy(pendingPhotos = it.pendingPhotos + attachment) }
    }
  }

  fun addCapturedBitmap(bitmap: android.graphics.Bitmap) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val cacheFile = java.io.File(application.cacheDir, "camera_capture_${System.currentTimeMillis()}.jpg")
        cacheFile.outputStream().use { out ->
          bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
        }
        val uri = Uri.fromFile(cacheFile)
        val attachment = PendingPhotoAttachment(uri, cacheFile.name, "image/jpeg", cacheFile.length().toInt())
        _uiState.update { it.copy(pendingPhotos = it.pendingPhotos + attachment) }
      }
    }
  }

  fun removePendingPhoto(uri: Uri) {
    _uiState.update { it.copy(pendingPhotos = it.pendingPhotos.filterNot { p -> p.uri == uri }) }
  }

  fun sendMessage(overridePrompt: String? = null, speakReply: Boolean = false) {
    val state = _uiState.value
    val text = (overridePrompt ?: state.composerText).trim()
    val photos = if (overridePrompt == null) state.pendingPhotos else emptyList()
    if ((text.isBlank() && photos.isEmpty()) || state.isSending) return

    val userMsg = ChatMessageItem(
      id = "local_user_${UUID.randomUUID()}",
      role = ChatRole.USER,
      text = text.ifBlank { "Attached ${photos.size} file(s)" },
      attachments = photos.map {
        ChatMediaAttachment(url = it.uri.toString(), mimeType = it.mimeType, title = it.displayName)
      },
    )

    _uiState.update {
      it.copy(
        selectedTab = WorkspaceTab.MAIN_CHAT,
        composerText = if (overridePrompt == null) "" else it.composerText,
        pendingPhotos = if (overridePrompt == null) emptyList() else it.pendingPhotos,
        isSending = true,
        streamingPartialText = "",
        streamingMedia = emptyList(),
        workspaceError = null,
        activeMessages = it.activeMessages + userMsg,
      )
    }

    sendJob?.cancel()
    sendJob = viewModelScope.launch {
      try {
        val result = repository.sendMessageAndCollectReply(
          sessionId = state.activeSessionId,
          promptText = text.ifBlank { "Analyze the attached file(s)." },
          photoAttachments = photos,
          onStreamingUpdate = { partialText, partialMedia ->
            _uiState.update {
              it.copy(streamingPartialText = partialText, streamingMedia = partialMedia)
            }
          },
        )
        _uiState.update { st ->
          val updatedSessions =
            if (st.sessions.none { it.id == result.sessionId }) {
              MuseJsonParsers.sortSessions(
                listOf(
                  ChatSessionSummary(
                    id = result.sessionId,
                    title = text.take(40).ifBlank { "Muse Chat" },
                    snippet = result.replyMessage.text.take(80),
                    updatedAtMs = System.currentTimeMillis(),
                  )
                ) + st.sessions
              )
            } else {
              MuseJsonParsers.sortSessions(
                st.sessions.map {
                  if (it.id == result.sessionId) {
                    it.copy(snippet = result.replyMessage.text.take(80), updatedAtMs = System.currentTimeMillis())
                  } else it
                }
              )
            }
          st.copy(
            activeSessionId = result.sessionId,
            isSending = false,
            streamingPartialText = "",
            streamingMedia = emptyList(),
            activeMessages = st.activeMessages + result.replyMessage,
            sessions = updatedSessions,
          )
        }
        if (speakReply && _uiState.value.voiceAutoSpeak) {
          voiceClient.speakAssistantReply(result.replyMessage.text)
        }
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (t: Throwable) {
        val errMsg = ChatMessageItem(
          role = ChatRole.ASSISTANT,
          text = "Error: ${t.message ?: t.javaClass.simpleName}",
          isError = true,
        )
        _uiState.update {
          it.copy(
            isSending = false,
            streamingPartialText = "",
            streamingMedia = emptyList(),
            workspaceError = t.message,
            activeMessages = it.activeMessages + errMsg,
          )
        }
      } finally {
        sendJob = null
      }
    }
  }

  fun stopSending() {
    sendJob?.cancel()
    sendJob = null
    _uiState.update { st ->
      val partial = st.streamingPartialText.trim()
      val media = st.streamingMedia
      val finalized = if (partial.isNotEmpty() || media.isNotEmpty()) {
        st.activeMessages + ChatMessageItem(
          role = ChatRole.ASSISTANT,
          text = partial,
          attachments = media,
          isStreaming = false,
        )
      } else {
        st.activeMessages
      }
      st.copy(
        isSending = false,
        streamingPartialText = "",
        streamingMedia = emptyList(),
        activeMessages = finalized,
      )
    }
  }

  fun deleteMessage(messageId: String) {
    val sid = _uiState.value.activeSessionId
    if (sid.isBlank()) return
    viewModelScope.launch {
      try {
        repository.deleteMessageWithRetry(sid, messageId)
        _uiState.update { st ->
          st.copy(activeMessages = st.activeMessages.filterNot { it.id == messageId })
        }
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  // ==================== VOICE CALL & LIVE AVATAR OVERLAY ====================

  fun openVoiceCall(startImmediately: Boolean = false) {
    _uiState.update {
      it.copy(
        selectedTab = WorkspaceTab.VOICE_CALL,
        voicePiPActive = false,
      )
    }
    if (startImmediately) {
      startVoiceCall()
    }
  }

  fun minimizeVoiceCallToPiP() {
    val isLive = voiceConnectionState.value is VoiceCallConnectionState.Live ||
      voiceConnectionState.value is VoiceCallConnectionState.Connecting
    _uiState.update {
      it.copy(
        selectedTab = WorkspaceTab.MAIN_CHAT,
        voicePiPActive = isLive,
      )
    }
  }

  fun expandVoiceFromPiP() {
    _uiState.update {
      it.copy(
        selectedTab = WorkspaceTab.VOICE_CALL,
        voicePiPActive = false,
      )
    }
  }

  fun startVoiceCall() {
    voiceClient.startDuplexSession(viewModelScope) { finalTranscript ->
      if (finalTranscript.isNotBlank()) {
        sendMessage(overridePrompt = finalTranscript, speakReply = true)
      }
    }
  }

  fun stopVoiceCall() {
    voiceClient.stopSession()
    _uiState.update {
      it.copy(
        voicePiPActive = false,
        selectedTab = if (it.selectedTab == WorkspaceTab.VOICE_CALL) WorkspaceTab.MAIN_CHAT else it.selectedTab,
      )
    }
  }

  fun toggleVoiceMute() = voiceClient.setMuted(!voiceClient.isMuted.value)
  fun toggleVoiceCaptions() = _uiState.update { it.copy(voiceCaptionsEnabled = !it.voiceCaptionsEnabled) }
  fun setVoiceAutoSpeak(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveVoiceAutoSpeak(enabled) }
  }

  // ==================== CLOUD BROWSER OVERLAY & PROFILE ====================

  fun openCloudBrowser(url: String) {
    val normalized = if (url.startsWith("http")) url else "https://$url"
    _uiState.update {
      it.copy(
        browserUrl = normalized,
        activeCloudBrowserUrl = normalized,
        isUserInBrowserControl = false,
      )
    }
  }

  fun closeCloudBrowser() {
    _uiState.update { it.copy(activeCloudBrowserUrl = null, isUserInBrowserControl = false) }
  }

  fun toggleBrowserControl() {
    _uiState.update { it.copy(isUserInBrowserControl = !it.isUserInBrowserControl) }
  }

  fun openProfile(initialTab: Int = 0) {
    _uiState.update { it.copy(selectedTab = WorkspaceTab.MUSE_PROFILE, activeProfileTab = initialTab) }
    refreshTasksAndApprovals()
    loadIdentityDocs()
  }

  fun selectProfileTab(index: Int) {
    _uiState.update { it.copy(activeProfileTab = index) }
    when (index) {
      0, 1 -> refreshTasksAndApprovals()
      3 -> loadIdentityDocs()
    }
  }

  fun loadIdentityDocs() {
    if (_uiState.value.isLoadingIdentityDocs) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingIdentityDocs = true) }
      val soul = runCatching { repository.readVmFileText("SOUL.md") }.getOrNull()
      val memory = runCatching { repository.readVmFileText("MEMORY.md") }.getOrNull()
      _uiState.update {
        it.copy(
          isLoadingIdentityDocs = false,
          soulContent = soul,
          memoryContent = memory,
        )
      }
    }
  }

  fun saveIdentityDoc(path: String, content: String) {
    viewModelScope.launch {
      runCatching { repository.writeVmFileText(path, content) }
        .onSuccess {
          if (path.contains("SOUL", true)) {
            _uiState.update { it.copy(soulContent = content) }
          } else {
            _uiState.update { it.copy(memoryContent = content) }
          }
        }
        .onFailure { t -> _uiState.update { it.copy(workspaceError = t.message) } }
    }
  }

  // ==================== INVITE SHEET ====================

  fun openInviteSheet() {
    _uiState.update { it.copy(inviteSheetVisible = true) }
    viewModelScope.launch {
      runCatching { repository.fetchInviteInfo() }.onSuccess { inv ->
        _uiState.update { it.copy(inviteInfo = inv) }
      }
    }
  }

  fun closeInviteSheet() = _uiState.update { it.copy(inviteSheetVisible = false) }

  // ==================== NAVIGATION & TABS ====================

  fun selectTab(tab: WorkspaceTab) {
    _uiState.update {
      it.copy(
        selectedTab = tab,
        settingsSubScreen = if (tab == WorkspaceTab.SETTINGS) SettingsSubScreen.ROOT else it.settingsSubScreen,
        workspaceError = null,
      )
    }
    when (tab) {
      WorkspaceTab.FEED -> if (_uiState.value.feedState is SectionLoadState.Idle) refreshFeed()
      WorkspaceTab.IDEAS -> if (_uiState.value.ideasState is SectionLoadState.Idle) refreshIdeas()
      WorkspaceTab.GOALS -> if (_uiState.value.goalsState is SectionLoadState.Idle) refreshGoals()
      WorkspaceTab.LIBRARY -> {
        if (_uiState.value.spacesState is SectionLoadState.Idle) refreshSpaces()
        if (_uiState.value.filesState is SectionLoadState.Idle) refreshFiles()
      }
      WorkspaceTab.SPACES -> if (_uiState.value.spacesState is SectionLoadState.Idle) refreshSpaces()
      WorkspaceTab.BROWSER_FILES -> if (_uiState.value.filesState is SectionLoadState.Idle) refreshFiles()
      WorkspaceTab.MUSE_PROFILE -> {
        refreshTasksAndApprovals()
        loadIdentityDocs()
      }
      WorkspaceTab.TASKS_APPROVALS -> refreshTasksAndApprovals()
      WorkspaceTab.CONNECTORS -> refreshConnectorsAndChannels()
      WorkspaceTab.SETTINGS -> refreshSettingsData()
      else -> Unit
    }
  }

  fun openSettings(subScreen: SettingsSubScreen = SettingsSubScreen.ROOT) {
    _uiState.update {
      it.copy(selectedTab = WorkspaceTab.SETTINGS, settingsSubScreen = subScreen, workspaceError = null)
    }
    refreshSettingsData()
    if (subScreen == SettingsSubScreen.CONNECTORS || subScreen == SettingsSubScreen.MESSAGING_CHANNELS) {
      refreshConnectorsAndChannels()
    }
  }

  fun navigateSettingsBack(): Boolean {
    val state = _uiState.value
    if (state.selectedTab != WorkspaceTab.SETTINGS) return false
    val prev = when (state.settingsSubScreen) {
      SettingsSubScreen.ROOT -> {
        _uiState.update { it.copy(selectedTab = WorkspaceTab.MAIN_CHAT) }
        return true
      }
      SettingsSubScreen.CONNECTOR_DETAIL -> SettingsSubScreen.CONNECTORS
      SettingsSubScreen.TRAVELER_DETAILS -> SettingsSubScreen.CREDENTIALS_STORE
      SettingsSubScreen.DEVICE_DETAIL -> SettingsSubScreen.DEVICES
      SettingsSubScreen.VOICE_PICKER -> SettingsSubScreen.VOICE_AVATAR
      else -> SettingsSubScreen.ROOT
    }
    _uiState.update { it.copy(settingsSubScreen = prev) }
    return true
  }

  fun openConnectorDetail(connector: ConnectorItem) {
    _uiState.update {
      it.copy(
        selectedConnector = connector,
        selectedTab = WorkspaceTab.SETTINGS,
        settingsSubScreen = SettingsSubScreen.CONNECTOR_DETAIL,
      )
    }
  }

  fun setConnectorPermission(connectorId: String, permissionKey: String, level: String) {
    _uiState.update { st ->
      val currentMap = st.connectorPermissionsMap.toMutableMap()
      val inner = (currentMap[connectorId] ?: emptyMap()).toMutableMap()
      inner[permissionKey] = level
      currentMap[connectorId] = inner
      st.copy(connectorPermissionsMap = currentMap)
    }
  }

  // ==================== FEED, IDEAS, GOALS, SPACES, FILES ====================

  fun refreshFeed() = loadSection({ _uiState.update { s -> s.copy(feedState = it) } }) { repository.fetchFeed() }
  fun reactFeed(id: String, reaction: String) {
    viewModelScope.launch {
      runCatching { repository.reactToFeedUnit(id, reaction) }
      val cur = (_uiState.value.feedState as? SectionLoadState.Ready)?.data ?: return@launch
      _uiState.update {
        it.copy(feedState = SectionLoadState.Ready(cur.map { item -> if (item.id == id) item.copy(reaction = reaction) else item }))
      }
    }
  }

  fun regenerateFeed() {
    viewModelScope.launch {
      _uiState.update { it.copy(feedState = SectionLoadState.Loading) }
      runCatching { repository.regenerateFeed() }
      refreshFeed()
    }
  }

  fun saveFeedPromptInstruction(prompt: String) {
    viewModelScope.launch { authRepository.sessionStore.saveFeedPromptInstruction(prompt) }
  }

  fun dismissFeedPromptCard(dismissed: Boolean = true) {
    viewModelScope.launch { authRepository.sessionStore.saveFeedPromptDismissed(dismissed) }
  }

  fun refreshIdeas() = loadSection({ _uiState.update { s -> s.copy(ideasState = it) } }) { repository.fetchIdeas() }
  fun refreshGoals() = loadSection({ _uiState.update { s -> s.copy(goalsState = it) } }) { repository.fetchGoals() }

  fun createGoal(title: String, desc: String, cadence: String) {
    viewModelScope.launch {
      try {
        repository.createGoal(title, desc, cadence)
        refreshGoals()
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun deleteGoal(id: String) {
    viewModelScope.launch {
      runCatching { repository.deleteGoal(id) }
      refreshGoals()
    }
  }

  fun refreshSpaces() = loadSection({ _uiState.update { s -> s.copy(spacesState = it) } }) { repository.fetchSpaces() }
  fun createSpace(title: String, desc: String) {
    viewModelScope.launch {
      try {
        repository.createSpace(title, desc)
        refreshSpaces()
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun refreshFiles(path: String = _uiState.value.currentDirectory) {
    _uiState.update { it.copy(currentDirectory = path, filesState = SectionLoadState.Loading) }
    viewModelScope.launch {
      try {
        val list = repository.listVmFiles(path)
        _uiState.update { it.copy(filesState = SectionLoadState.Ready(list)) }
      } catch (t: Throwable) {
        _uiState.update { it.copy(filesState = SectionLoadState.Error(t.message ?: "Unable to read VM files")) }
      }
    }
  }

  fun previewVmFile(entry: VmFileEntry) {
    if (entry.isDirectory) {
      refreshFiles(entry.path)
      return
    }
    viewModelScope.launch {
      runCatching { repository.readVmFileText(entry.path) }
        .onSuccess { text -> _uiState.update { it.copy(previewFileTitle = entry.name, previewFileText = text) } }
        .onFailure { t -> _uiState.update { it.copy(workspaceError = t.message) } }
    }
  }

  fun closeFilePreview() = _uiState.update { it.copy(previewFileTitle = null, previewFileText = null) }

  fun deleteVmFile(entry: VmFileEntry) {
    viewModelScope.launch {
      runCatching { repository.deleteVmFile(entry.path) }
        .onFailure { t -> _uiState.update { it.copy(workspaceError = t.message) } }
      refreshFiles()
    }
  }

  fun refreshTasksAndApprovals() {
    loadSection({ _uiState.update { s -> s.copy(tasksState = it) } }) { repository.fetchTasks() }
    loadSection({ _uiState.update { s -> s.copy(activityState = it) } }) { repository.fetchActivity() }
    loadSection({ _uiState.update { s -> s.copy(approvalsState = it) } }) { repository.fetchApprovals() }
  }

  fun respondApproval(id: String, approve: Boolean) {
    viewModelScope.launch {
      runCatching { repository.respondToApproval(id, approve) }
        .onFailure { t -> _uiState.update { it.copy(workspaceError = t.message) } }
      refreshTasksAndApprovals()
    }
  }

  fun toggleTask(id: String, action: String) {
    viewModelScope.launch {
      runCatching { repository.toggleTaskAction(id, action) }
        .onFailure { t -> _uiState.update { it.copy(workspaceError = t.message) } }
      refreshTasksAndApprovals()
    }
  }

  fun refreshConnectorsAndChannels() {
    loadSection({ _uiState.update { s -> s.copy(connectorsState = it) } }) { repository.fetchConnectors() }
    loadSection({ _uiState.update { s -> s.copy(channelsState = it) } }) { repository.fetchChannels() }
  }

  fun refreshSettingsData() {
    loadSection({ _uiState.update { s -> s.copy(accountOverview = it) } }) { repository.fetchAccountOverview() }
    viewModelScope.launch {
      runCatching { repository.fetchInviteInfo() }.onSuccess { inv -> _uiState.update { it.copy(inviteInfo = inv) } }
      refreshTokenUsage()
    }
  }

  fun refreshTokenUsage() {
    viewModelScope.launch {
      runCatching { repository.fetchTokenUsage() }.onSuccess { u -> _uiState.update { it.copy(tokenUsage = u) } }
    }
  }

  fun redeemInvite(code: String) {
    viewModelScope.launch {
      try {
        val res = repository.redeemInviteToken(code)
        _uiState.update { it.copy(inviteInfo = res) }
      } catch (t: Throwable) {
        _uiState.update { it.copy(workspaceError = t.message) }
      }
    }
  }

  fun probeGraphQl(kind: String) {
    viewModelScope.launch {
      val resp = when (kind) {
        "dcp" -> repository.graphQLClient.fetchDcpProductInfo()
        "iac" -> repository.graphQLClient.fetchIacProductInfo()
        else -> repository.graphQLClient.fetchMetaPlaceDetails("108152395881568")
      }
      _uiState.update { it.copy(lastGraphQlResponse = resp) }
    }
  }

  // ==================== PREFERENCE MUTATORS ====================

  fun setThemeMode(mode: String) {
    viewModelScope.launch { authRepository.sessionStore.saveThemeMode(mode) }
  }

  fun setChatThemeKey(key: String) {
    viewModelScope.launch { authRepository.sessionStore.saveChatThemeKey(key) }
  }

  fun setAvatarSizeLabel(size: String) {
    viewModelScope.launch { authRepository.sessionStore.saveAvatarSizeLabel(size) }
  }

  fun setAvatarBackgroundLabel(bg: String) {
    viewModelScope.launch { authRepository.sessionStore.saveAvatarBackgroundLabel(bg) }
  }

  fun setSelectedVoiceName(name: String) {
    viewModelScope.launch { authRepository.sessionStore.saveSelectedVoiceName(name) }
  }

  fun setLiveAvatarEnabled(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveLiveAvatarEnabled(enabled) }
  }

  fun setBackgroundConversations(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveBackgroundConversations(enabled) }
  }

  fun setAllowNotifications(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveAllowNotifications(enabled) }
  }

  fun setAppLockRequired(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveAppLockRequired(enabled) }
  }

  fun setHelpImproveAiModels(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveHelpImproveAi(enabled) }
  }

  fun setAllowCommunityDevices(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveAllowCommunityDevices(enabled) }
  }

  fun setConnectorDefaultPolicy(policy: String) {
    viewModelScope.launch { authRepository.sessionStore.saveConnectorDefaultPolicy(policy) }
  }

  fun setWebAccessDefaultPolicy(policy: String) {
    viewModelScope.launch { authRepository.sessionStore.saveWebAccessDefaultPolicy(policy) }
  }

  fun addCredentialEntry(website: String, username: String, password: String) {
    viewModelScope.launch {
      val masked = if (password.isEmpty()) "" else "•".repeat(password.length.coerceIn(6, 12))
      val next = _uiState.value.savedCredentials + StoredCredentialEntry(
        website = website.trim(),
        username = username.trim(),
        passwordMasked = masked,
      )
      val json = authRepository.jsonCodec.encodeToString(ListSerializer(StoredCredentialEntry.serializer()), next)
      authRepository.sessionStore.saveSavedCredentialsJson(json)
    }
  }

  fun deleteCredentialEntry(id: String) {
    viewModelScope.launch {
      val next = _uiState.value.savedCredentials.filterNot { it.id == id }
      val json = authRepository.jsonCodec.encodeToString(ListSerializer(StoredCredentialEntry.serializer()), next)
      authRepository.sessionStore.saveSavedCredentialsJson(json)
    }
  }

  fun saveTravelerDetails(profile: TravelerProfileData) {
    viewModelScope.launch {
      val json = authRepository.jsonCodec.encodeToString(TravelerProfileData.serializer(), profile)
      authRepository.sessionStore.saveTravelerDetailsJson(json)
    }
  }

  fun resetMuseData() {
    viewModelScope.launch {
      _uiState.value.sessions.forEach { s ->
        runCatching { repository.deleteSession(s.id) }
      }
      authRepository.sessionStore.saveSavedCredentialsJson("[]")
      authRepository.sessionStore.saveTravelerDetailsJson("")
      _uiState.update {
        it.copy(
          sessions = emptyList(),
          archivedSessions = emptyList(),
          activeMessages = emptyList(),
          activeSessionId = "",
          settingsSubScreen = SettingsSubScreen.ROOT,
          selectedTab = WorkspaceTab.MAIN_CHAT,
        )
      }
    }
  }

  fun setStatefulSharing(enabled: Boolean) {
    viewModelScope.launch { repository.setStatefulSharing(enabled) }
  }

  fun updateBrowserUrl(url: String) = _uiState.update { it.copy(browserUrl = url) }

  fun askMuseInChat(prompt: String) {
    _uiState.update { it.copy(selectedTab = WorkspaceTab.MAIN_CHAT) }
    sendMessage(overridePrompt = prompt)
  }

  fun handleIncomingExternalPrompt(prompt: String) {
    _uiState.update { it.copy(selectedTab = WorkspaceTab.MAIN_CHAT, composerText = prompt) }
  }

  fun disconnectGateway() {
    repository.disconnectGateway()
  }

  private fun <T> loadSection(
    updateState: (SectionLoadState<T>) -> Unit,
    block: suspend () -> T,
  ) {
    updateState(SectionLoadState.Loading)
    viewModelScope.launch {
      try {
        val data = withContext(Dispatchers.IO) { block() }
        updateState(SectionLoadState.Ready(data))
      } catch (t: Throwable) {
        updateState(SectionLoadState.Error(t.message ?: "Request failed"))
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    voiceClient.release()
    repository.disconnectGateway("viewmodel_cleared")
  }

  class Factory(
    private val application: Application,
    private val authRepository: HatchAuthRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MuseWorkspaceViewModel(application, authRepository) as T
    }
  }
}

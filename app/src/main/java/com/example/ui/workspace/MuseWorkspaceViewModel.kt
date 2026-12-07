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
import com.example.network.workspace.SpaceItem
import com.example.network.workspace.TokenUsageInfo
import com.example.network.workspace.VmFileEntry
import com.example.network.workspace.WorkspaceTab
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MuseWorkspaceUiState(
  val selectedTab: WorkspaceTab = WorkspaceTab.MAIN_CHAT,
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
  val accountOverview: SectionLoadState<MuseAccountOverview> = SectionLoadState.Idle,
  val inviteInfo: InviteInfo? = null,
  val tokenUsage: TokenUsageInfo? = null,
  val lastGraphQlResponse: GraphQLResponse? = null,
  val browserUrl: String = "https://muse.ai",
  val themeMode: String = "system",
  val voiceAutoSpeak: Boolean = true,
) {
  val activeSessionTitle: String
    get() = (sessions + archivedSessions).firstOrNull { it.id == activeSessionId }?.title ?: "Muse Chat"

  val visibleSessions: List<ChatSessionSummary>
    get() {
      val base = if (sessionViewMode == "archived") archivedSessions else sessions
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return base
      return base.filter {
        it.title.lowercase().contains(q) || it.snippet.lowercase().contains(q)
      }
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

  init {
    viewModelScope.launch {
      repository.gatewayStateFlow.collect { snap ->
        _uiState.update { it.copy(gatewayState = snap) }
      }
    }
    viewModelScope.launch {
      authRepository.persistedSessionFlow.collect { persisted ->
        _uiState.update {
          it.copy(
            themeMode = persisted.themeMode,
            voiceAutoSpeak = persisted.voiceAutoSpeak,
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
          val summary = ChatSessionSummary(id = newId, title = "New Muse Chat", updatedAtMs = System.currentTimeMillis())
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
      var name = "photo_${System.currentTimeMillis()}.jpg"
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
      text = text.ifBlank { "Attached ${photos.size} image(s)" },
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

    viewModelScope.launch {
      try {
        val result = repository.sendMessageAndCollectReply(
          sessionId = state.activeSessionId,
          promptText = text.ifBlank { "Analyze the attached image(s)." },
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
      }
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

  // ==================== VOICE CALL ====================

  fun startVoiceCall() {
    voiceClient.startDuplexSession(viewModelScope) { finalTranscript ->
      if (finalTranscript.isNotBlank()) {
        sendMessage(overridePrompt = finalTranscript, speakReply = true)
      }
    }
  }

  fun stopVoiceCall() = voiceClient.stopSession()
  fun toggleVoiceMute() = voiceClient.setMuted(!voiceClient.isMuted.value)
  fun setVoiceAutoSpeak(enabled: Boolean) {
    viewModelScope.launch { authRepository.sessionStore.saveVoiceAutoSpeak(enabled) }
  }

  // ==================== TABS & SUB-FEATURES ====================

  fun selectTab(tab: WorkspaceTab) {
    _uiState.update { it.copy(selectedTab = tab, workspaceError = null) }
    when (tab) {
      WorkspaceTab.FEED -> if (_uiState.value.feedState is SectionLoadState.Idle) refreshFeed()
      WorkspaceTab.IDEAS -> if (_uiState.value.ideasState is SectionLoadState.Idle) refreshIdeas()
      WorkspaceTab.GOALS -> if (_uiState.value.goalsState is SectionLoadState.Idle) refreshGoals()
      WorkspaceTab.SPACES -> if (_uiState.value.spacesState is SectionLoadState.Idle) refreshSpaces()
      WorkspaceTab.BROWSER_FILES -> if (_uiState.value.filesState is SectionLoadState.Idle) refreshFiles()
      WorkspaceTab.TASKS_APPROVALS -> refreshTasksAndApprovals()
      WorkspaceTab.CONNECTORS -> refreshConnectorsAndChannels()
      WorkspaceTab.SETTINGS -> refreshSettingsData()
      else -> Unit
    }
  }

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

  fun setThemeMode(mode: String) {
    viewModelScope.launch { authRepository.sessionStore.saveThemeMode(mode) }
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

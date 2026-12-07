package com.example.ui.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.network.StoredCookie
import com.example.network.hatch.HatchGatewayConnectionState
import com.example.network.workspace.ChatRole
import com.example.network.workspace.WorkspaceTab
import com.example.ui.auth.AuthUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseWorkspaceShell(
  authState: AuthUiState,
  workspaceViewModel: MuseWorkspaceViewModel,
  cookies: List<StoredCookie>,
  showInspectorShortcut: Boolean,
  onRefreshPostLogin: () -> Unit,
  onSignOut: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  val uiState by workspaceViewModel.uiState.collectAsStateWithLifecycle()
  val voiceState by workspaceViewModel.voiceConnectionState.collectAsStateWithLifecycle()
  val voiceTranscript by workspaceViewModel.voiceTranscript.collectAsStateWithLifecycle()
  val voiceMicLevel by workspaceViewModel.voiceMicLevel.collectAsStateWithLifecycle()
  val voiceMuted by workspaceViewModel.voiceIsMuted.collectAsStateWithLifecycle()

  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    workspaceViewModel.onWorkspaceEntered()
  }

  // Back navigation rules: close open drawer, or return from secondary tab to MAIN_CHAT
  BackHandler(enabled = drawerState.isOpen || uiState.selectedTab != WorkspaceTab.MAIN_CHAT) {
    if (drawerState.isOpen) {
      scope.launch { drawerState.close() }
    } else {
      workspaceViewModel.selectTab(WorkspaceTab.MAIN_CHAT)
    }
  }

  val drawerContentBlock: @Composable () -> Unit = {
    MuseDrawerContent(
      uiState = uiState,
      showInspectorItem = showInspectorShortcut,
      onSelectTab = workspaceViewModel::selectTab,
      onSelectSession = workspaceViewModel::selectSession,
      onNewChat = workspaceViewModel::startNewChat,
      onSearchQueryChange = workspaceViewModel::onSearchQueryChanged,
      onSessionViewChange = { mode -> workspaceViewModel.refreshSessions(mode) },
      onLoadMoreSessions = workspaceViewModel::loadMoreSessions,
      onRefreshSessions = { workspaceViewModel.refreshSessions() },
      onRenameSession = workspaceViewModel::renameSession,
      onTogglePinSession = workspaceViewModel::togglePinSession,
      onToggleArchiveSession = workspaceViewModel::toggleArchiveSession,
      onDeleteSession = workspaceViewModel::deleteSession,
      onOpenInspector = onOpenInspector,
      onCloseDrawer = { scope.launch { drawerState.close() } },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val usePermanentDrawer = maxWidth >= 980.dp

    val mainScaffold: @Composable () -> Unit = {
      Scaffold(
        topBar = {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            navigationIcon = {
              if (!usePermanentDrawer) {
                IconButton(
                  onClick = { scope.launch { drawerState.open() } },
                  modifier = Modifier.testTag("open_drawer_button"),
                ) {
                  Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                }
              }
            },
            title = {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                  painter = painterResource(R.drawable.ic_muse_avatar),
                  contentDescription = stringResource(R.string.app_name),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(30.dp).clip(CircleShape),
                )
                Column {
                  Text(
                    text = if (uiState.selectedTab == WorkspaceTab.MAIN_CHAT) uiState.activeSessionTitle else uiState.selectedTab.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val connColor = when (uiState.gatewayState.connection) {
                      is HatchGatewayConnectionState.Connected -> MaterialTheme.colorScheme.tertiary
                      is HatchGatewayConnectionState.Error -> MaterialTheme.colorScheme.error
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val connText = when (val c = uiState.gatewayState.connection) {
                      is HatchGatewayConnectionState.Connected -> "CVM Ready • ${uiState.gatewayState.vmId.take(10)}"
                      is HatchGatewayConnectionState.Connecting -> "Connecting CVM…"
                      is HatchGatewayConnectionState.Reconnecting -> "Reconnecting (${c.attempt})…"
                      is HatchGatewayConnectionState.Error -> "CVM Offline"
                      else -> "Standby"
                    }
                    Text(connText, style = MaterialTheme.typography.labelSmall, color = connColor, maxLines = 1)
                    val model = uiState.tokenUsage?.activeModel
                    if (!model.isNullOrBlank()) {
                      Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                          text = model,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSecondaryContainer,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                      }
                    }
                  }
                }
              }
            },
            actions = {
              IconButton(
                onClick = { workspaceViewModel.selectTab(WorkspaceTab.VOICE_CALL) },
                modifier = Modifier.testTag("topbar_voice_button"),
              ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.cd_voice_call))
              }
              IconButton(
                onClick = workspaceViewModel::startNewChat,
                modifier = Modifier.testTag("topbar_new_chat_button"),
              ) {
                Icon(Icons.Rounded.AddComment, contentDescription = stringResource(R.string.cd_new_chat))
              }
              if (showInspectorShortcut) {
                IconButton(
                  onClick = onOpenInspector,
                  modifier = Modifier.testTag("topbar_inspector_button"),
                ) {
                  Icon(Icons.Rounded.Http, contentDescription = stringResource(R.string.cd_open_inspector))
                }
              }
            },
          )
        },
      ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          when (uiState.selectedTab) {
            WorkspaceTab.MAIN_CHAT -> {
              MuseChatScreen(
                uiState = uiState,
                onComposerChange = workspaceViewModel::onComposerChanged,
                onSend = { prompt -> workspaceViewModel.sendMessage(overridePrompt = prompt) },
                onPickPhotoUri = workspaceViewModel::addPickedPhotoUri,
                onRemovePendingPhoto = workspaceViewModel::removePendingPhoto,
                onDeleteMessage = workspaceViewModel::deleteMessage,
                onStartVoiceCall = {
                  workspaceViewModel.selectTab(WorkspaceTab.VOICE_CALL)
                  workspaceViewModel.startVoiceCall()
                },
                onReconnectGateway = { workspaceViewModel.connectAndLoadInitialData(forceReconnect = true) },
                onDismissError = workspaceViewModel::dismissWorkspaceError,
              )
            }
            WorkspaceTab.VOICE_CALL -> {
              MuseVoiceCallScreen(
                connectionState = voiceState,
                liveTranscript = voiceTranscript,
                micLevel = voiceMicLevel,
                isMuted = voiceMuted,
                autoSpeak = uiState.voiceAutoSpeak,
                lastAssistantReply = uiState.activeMessages.lastOrNull { it.role == ChatRole.ASSISTANT }?.text,
                onStartCall = workspaceViewModel::startVoiceCall,
                onEndCall = workspaceViewModel::stopVoiceCall,
                onToggleMute = workspaceViewModel::toggleVoiceMute,
                onAutoSpeakChange = workspaceViewModel::setVoiceAutoSpeak,
              )
            }
            WorkspaceTab.FEED -> {
              MuseFeedScreen(
                feedState = uiState.feedState,
                onRefresh = workspaceViewModel::refreshFeed,
                onRegenerate = workspaceViewModel::regenerateFeed,
                onReact = workspaceViewModel::reactFeed,
                onOpenInChat = workspaceViewModel::askMuseInChat,
              )
            }
            WorkspaceTab.IDEAS -> {
              MuseIdeasScreen(
                ideasState = uiState.ideasState,
                onRefresh = workspaceViewModel::refreshIdeas,
                onExecuteIdea = workspaceViewModel::askMuseInChat,
              )
            }
            WorkspaceTab.GOALS -> {
              MuseGoalsScreen(
                goalsState = uiState.goalsState,
                onRefresh = workspaceViewModel::refreshGoals,
                onCreateGoal = workspaceViewModel::createGoal,
                onDeleteGoal = workspaceViewModel::deleteGoal,
              )
            }
            WorkspaceTab.SPACES -> {
              MuseSpacesScreen(
                spacesState = uiState.spacesState,
                onRefresh = workspaceViewModel::refreshSpaces,
                onCreateSpace = workspaceViewModel::createSpace,
                onOpenSharedFrame = { url ->
                  workspaceViewModel.updateBrowserUrl(url)
                  workspaceViewModel.selectTab(WorkspaceTab.BROWSER_FILES)
                },
              )
            }
            WorkspaceTab.BROWSER_FILES -> {
              MuseBrowserAndFilesScreen(
                browserUrl = uiState.browserUrl,
                onBrowserUrlChange = workspaceViewModel::updateBrowserUrl,
                onAskMuseAboutUrl = { url -> workspaceViewModel.askMuseInChat("Browse and summarize this URL: $url") },
                filesState = uiState.filesState,
                currentDir = uiState.currentDirectory,
                previewTitle = uiState.previewFileTitle,
                previewText = uiState.previewFileText,
                onRefreshFiles = { workspaceViewModel.refreshFiles(uiState.currentDirectory) },
                onNavigateParent = { workspaceViewModel.refreshFiles(".") },
                onOpenFileOrDir = workspaceViewModel::previewVmFile,
                onClosePreview = workspaceViewModel::closeFilePreview,
                onDeleteFile = workspaceViewModel::deleteVmFile,
              )
            }
            WorkspaceTab.TASKS_APPROVALS -> {
              MuseTasksAndApprovalsScreen(
                tasksState = uiState.tasksState,
                activityState = uiState.activityState,
                approvalsState = uiState.approvalsState,
                onRefresh = workspaceViewModel::refreshTasksAndApprovals,
                onRespondApproval = workspaceViewModel::respondApproval,
                onToggleTask = workspaceViewModel::toggleTask,
              )
            }
            WorkspaceTab.CONNECTORS -> {
              MuseConnectorsScreen(
                connectorsState = uiState.connectorsState,
                channelsState = uiState.channelsState,
                onRefresh = workspaceViewModel::refreshConnectorsAndChannels,
                onLaunchOAuthUrl = { url ->
                  workspaceViewModel.updateBrowserUrl(url)
                  workspaceViewModel.selectTab(WorkspaceTab.BROWSER_FILES)
                },
              )
            }
            WorkspaceTab.TRAVEL_SHOP_MAIL -> {
              MuseTravelShopMailScreen(onDispatchPrompt = workspaceViewModel::askMuseInChat)
            }
            WorkspaceTab.SETTINGS -> {
              MuseSettingsScreen(
                uiState = uiState,
                authState = authState,
                onThemeChange = workspaceViewModel::setThemeMode,
                onReconnectGateway = { workspaceViewModel.connectAndLoadInitialData(forceReconnect = true) },
                onDisconnectGateway = workspaceViewModel::disconnectGateway,
                onRefreshAccount = workspaceViewModel::refreshSettingsData,
                onRedeemInvite = workspaceViewModel::redeemInvite,
                onToggleStatefulSharing = workspaceViewModel::setStatefulSharing,
                onProbeGraphQl = workspaceViewModel::probeGraphQl,
                onRefreshPostLogin = onRefreshPostLogin,
                onSignOut = {
                  workspaceViewModel.disconnectGateway()
                  onSignOut()
                },
              )
            }
            WorkspaceTab.SESSION_INSPECTOR -> {
              MuseSessionAndCookiesScreen(
                authState = authState,
                cookies = cookies,
                onRefreshPostLogin = onRefreshPostLogin,
              )
            }
          }
        }
      }
    }

    if (usePermanentDrawer) {
      PermanentNavigationDrawer(
        drawerContent = drawerContentBlock,
        content = mainScaffold,
      )
    } else {
      ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = drawerContentBlock,
        content = mainScaffold,
      )
    }
  }
}

package com.example.ui.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.network.StoredCookie
import com.example.network.voice.VoiceCallConnectionState
import com.example.network.workspace.ChatRole
import com.example.network.workspace.SettingsSubScreen
import com.example.network.workspace.WorkspaceTab
import com.example.ui.auth.AuthUiState
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.MuseLiveGreenBg
import com.example.ui.theme.MuseRed
import com.example.ui.theme.museColors
import kotlinx.coroutines.launch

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
  var showFeedPromptDialog by remember { mutableStateOf(false) }
  var showCreateSpaceDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    workspaceViewModel.onWorkspaceEntered()
  }

  // Unified BackHandler covering overlays, modals, settings sub-screens, and tabs
  BackHandler(
    enabled = drawerState.isOpen ||
      uiState.activeCloudBrowserUrl != null ||
      uiState.inviteSheetVisible ||
      uiState.selectedTab != WorkspaceTab.MAIN_CHAT,
  ) {
    when {
      drawerState.isOpen -> scope.launch { drawerState.close() }
      uiState.activeCloudBrowserUrl != null -> workspaceViewModel.closeCloudBrowser()
      uiState.inviteSheetVisible -> workspaceViewModel.closeInviteSheet()
      uiState.selectedTab == WorkspaceTab.VOICE_CALL -> workspaceViewModel.minimizeVoiceCallToPiP()
      uiState.selectedTab == WorkspaceTab.SETTINGS -> {
        workspaceViewModel.navigateSettingsBack()
      }
      uiState.selectedTab != WorkspaceTab.MAIN_CHAT -> workspaceViewModel.selectTab(WorkspaceTab.MAIN_CHAT)
    }
  }

  val drawerContentBlock: @Composable () -> Unit = {
    MuseDrawerContent(
      uiState = uiState,
      showInspectorItem = showInspectorShortcut,
      onSelectTab = workspaceViewModel::selectTab,
      onOpenSettings = { workspaceViewModel.openSettings(SettingsSubScreen.ROOT) },
      onOpenConnectors = { workspaceViewModel.openSettings(SettingsSubScreen.CONNECTORS) },
      onOpenCreateSpace = { showCreateSpaceDialog = true },
      onOpenSpace = { space ->
        val frame = space.sharedFrameUrl
        if (!frame.isNullOrBlank()) {
          workspaceViewModel.openCloudBrowser(frame)
        } else {
          workspaceViewModel.askMuseInChat("Open my space '${space.title}' and continue where we left off.")
        }
      },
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
          if (uiState.isRootTab) {
            MuseFloatingRootTopBar(
              selectedTab = uiState.selectedTab,
              hasUnreadThreads = uiState.hasUnreadThreads,
              showDrawerButton = !usePermanentDrawer,
              showInspectorShortcut = showInspectorShortcut,
              isLivePiP = uiState.voicePiPActive &&
                (voiceState is VoiceCallConnectionState.Live || voiceState is VoiceCallConnectionState.Connecting),
              voiceMuted = voiceMuted,
              onOpenDrawer = { scope.launch { drawerState.open() } },
              onOpenProfile = { workspaceViewModel.openProfile(0) },
              onOpenVoiceCall = { workspaceViewModel.openVoiceCall(startImmediately = false) },
              onExpandPiP = workspaceViewModel::expandVoiceFromPiP,
              onEndPiPCall = workspaceViewModel::stopVoiceCall,
              onTogglePiPMute = workspaceViewModel::toggleVoiceMute,
              onOpenInvite = workspaceViewModel::openInviteSheet,
              onNewChat = workspaceViewModel::startNewChat,
              onOpenBrowser = { workspaceViewModel.openCloudBrowser(uiState.browserUrl) },
              onOpenSettings = { workspaceViewModel.openSettings(SettingsSubScreen.ROOT) },
              onOpenFeedTune = { showFeedPromptDialog = true },
              onRefreshActiveTab = {
                when (uiState.selectedTab) {
                  WorkspaceTab.FEED -> workspaceViewModel.refreshFeed()
                  WorkspaceTab.IDEAS -> workspaceViewModel.refreshIdeas()
                  WorkspaceTab.GOALS -> workspaceViewModel.refreshGoals()
                  WorkspaceTab.LIBRARY -> {
                    workspaceViewModel.refreshSpaces()
                    workspaceViewModel.refreshFiles()
                  }
                  else -> workspaceViewModel.refreshSessions()
                }
              },
              onOpenInspector = onOpenInspector,
            )
          }
        },
        bottomBar = {
          if (uiState.isRootTab) {
            MuseFiveTabBottomBar(
              selectedTab = uiState.selectedTab,
              onSelectTab = workspaceViewModel::selectTab,
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          when (uiState.selectedTab) {
            WorkspaceTab.MAIN_CHAT -> {
              MuseChatScreen(
                uiState = uiState,
                onComposerChange = workspaceViewModel::onComposerChanged,
                onSend = { prompt -> workspaceViewModel.sendMessage(overridePrompt = prompt) },
                onPickPhotoUri = workspaceViewModel::addPickedPhotoUri,
                onCapturedBitmap = workspaceViewModel::addCapturedBitmap,
                onRemovePendingPhoto = workspaceViewModel::removePendingPhoto,
                onDeleteMessage = workspaceViewModel::deleteMessage,
                onOpenCloudBrowser = workspaceViewModel::openCloudBrowser,
                onStartVoiceCall = {
                  workspaceViewModel.openVoiceCall(startImmediately = true)
                },
                onReconnectGateway = { workspaceViewModel.connectAndLoadInitialData(forceReconnect = true) },
                onDismissError = workspaceViewModel::dismissWorkspaceError,
              )
            }
            WorkspaceTab.FEED -> {
              MuseFeedScreen(
                feedState = uiState.feedState,
                promptInstruction = uiState.feedPromptInstruction,
                promptDismissed = uiState.feedPromptDismissed,
                onEditPromptClick = { showFeedPromptDialog = true },
                onDismissPromptClick = { workspaceViewModel.dismissFeedPromptCard(true) },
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
            WorkspaceTab.LIBRARY -> {
              MuseLibraryScreen(
                uiState = uiState,
                onRefreshSpaces = workspaceViewModel::refreshSpaces,
                onRefreshFiles = { workspaceViewModel.refreshFiles(uiState.currentDirectory) },
                onCreateSpace = workspaceViewModel::createSpace,
                onOpenSpace = { space ->
                  val frame = space.sharedFrameUrl
                  if (!frame.isNullOrBlank()) {
                    workspaceViewModel.openCloudBrowser(frame)
                  } else {
                    workspaceViewModel.askMuseInChat("Open my space '${space.title}'")
                  }
                },
                onOpenFileOrDir = workspaceViewModel::previewVmFile,
                onClosePreview = workspaceViewModel::closeFilePreview,
                onDeleteFile = workspaceViewModel::deleteVmFile,
              )
            }
            WorkspaceTab.VOICE_CALL -> {
              MuseVoiceCallScreen(
                connectionState = voiceState,
                liveTranscript = voiceTranscript,
                micLevel = voiceMicLevel,
                isMuted = voiceMuted,
                captionsEnabled = uiState.voiceCaptionsEnabled,
                autoSpeak = uiState.voiceAutoSpeak,
                lastAssistantReply = uiState.activeMessages.lastOrNull { it.role == ChatRole.ASSISTANT }?.text,
                onStartCall = workspaceViewModel::startVoiceCall,
                onEndCall = workspaceViewModel::stopVoiceCall,
                onMinimizeToPiP = workspaceViewModel::minimizeVoiceCallToPiP,
                onToggleMute = workspaceViewModel::toggleVoiceMute,
                onToggleCaptions = workspaceViewModel::toggleVoiceCaptions,
                onAutoSpeakChange = workspaceViewModel::setVoiceAutoSpeak,
              )
            }
            WorkspaceTab.MUSE_PROFILE -> {
              MuseProfileScreen(
                uiState = uiState,
                onClose = { workspaceViewModel.selectTab(WorkspaceTab.MAIN_CHAT) },
                onSelectTab = workspaceViewModel::selectProfileTab,
                onRefreshTasksAndApprovals = workspaceViewModel::refreshTasksAndApprovals,
                onRespondApproval = workspaceViewModel::respondApproval,
                onToggleTask = workspaceViewModel::toggleTask,
                onOpenCloudBrowser = { workspaceViewModel.openCloudBrowser(uiState.browserUrl) },
                onSaveIdentityDoc = workspaceViewModel::saveIdentityDoc,
                onReloadIdentityDocs = workspaceViewModel::loadIdentityDocs,
                onConfigureEmail = { workspaceViewModel.openSettings(SettingsSubScreen.CONNECTORS) },
              )
            }
            WorkspaceTab.SPACES -> {
              MuseSpacesScreen(
                spacesState = uiState.spacesState,
                onRefresh = workspaceViewModel::refreshSpaces,
                onCreateSpace = workspaceViewModel::createSpace,
                onOpenSharedFrame = workspaceViewModel::openCloudBrowser,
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
                onLaunchOAuthUrl = workspaceViewModel::openCloudBrowser,
              )
            }
            WorkspaceTab.TRAVEL_SHOP_MAIL -> {
              MuseTravelShopMailScreen(onDispatchPrompt = workspaceViewModel::askMuseInChat)
            }
            WorkspaceTab.SETTINGS -> {
              MuseSettingsScreen(
                uiState = uiState,
                authState = authState,
                workspaceViewModel = workspaceViewModel,
                onRefreshPostLogin = onRefreshPostLogin,
                onOpenSessionInspector = { workspaceViewModel.selectTab(WorkspaceTab.SESSION_INSPECTOR) },
                onOpenApiInspector = onOpenInspector,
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
                onBack = { workspaceViewModel.openSettings(SettingsSubScreen.ROOT) },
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
        gesturesEnabled = uiState.isRootTab,
        drawerContent = drawerContentBlock,
        content = mainScaffold,
      )
    }

    // Full-screen Cloud Browser modal overlay (Batch 2 Pages 23-24)
    AnimatedVisibility(
      visible = uiState.activeCloudBrowserUrl != null,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      uiState.activeCloudBrowserUrl?.let { url ->
        MuseCloudBrowserScreen(
          initialUrl = url,
          isUserInControl = uiState.isUserInBrowserControl,
          onUrlChanged = workspaceViewModel::updateBrowserUrl,
          onToggleControl = workspaceViewModel::toggleBrowserControl,
          onAskMuse = { curUrl ->
            workspaceViewModel.closeCloudBrowser()
            workspaceViewModel.askMuseInChat("Inspect and summarize this webpage: $curUrl")
          },
          onClose = workspaceViewModel::closeCloudBrowser,
        )
      }
    }

    // Invite Friends Bottom Sheet (Batch 2 Page 15)
    if (uiState.inviteSheetVisible) {
      MuseInviteFriendsBottomSheet(
        inviteInfo = uiState.inviteInfo,
        onRedeemCode = workspaceViewModel::redeemInvite,
        onDismiss = workspaceViewModel::closeInviteSheet,
      )
    }

    // Feed Prompt Instructions Editor Dialog (Page 13)
    if (showFeedPromptDialog) {
      FeedPromptEditorDialog(
        currentPrompt = uiState.feedPromptInstruction,
        onSave = { updated ->
          workspaceViewModel.saveFeedPromptInstruction(updated)
          workspaceViewModel.dismissFeedPromptCard(false)
          showFeedPromptDialog = false
          workspaceViewModel.regenerateFeed()
        },
        onDismiss = { showFeedPromptDialog = false },
      )
    }

    // Create Space Dialog triggered from Drawer
    if (showCreateSpaceDialog) {
      CreateSpaceDialog(
        onCreate = { title, desc ->
          workspaceViewModel.createSpace(title, desc)
          showCreateSpaceDialog = false
        },
        onDismiss = { showCreateSpaceDialog = false },
      )
    }
  }
}

@Composable
private fun MuseFloatingRootTopBar(
  selectedTab: WorkspaceTab,
  hasUnreadThreads: Boolean,
  showDrawerButton: Boolean,
  showInspectorShortcut: Boolean,
  isLivePiP: Boolean,
  voiceMuted: Boolean,
  onOpenDrawer: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenVoiceCall: () -> Unit,
  onExpandPiP: () -> Unit,
  onEndPiPCall: () -> Unit,
  onTogglePiPMute: () -> Unit,
  onOpenInvite: () -> Unit,
  onNewChat: () -> Unit,
  onOpenBrowser: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenFeedTune: () -> Unit,
  onRefreshActiveTab: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  var overflowOpen by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    // Left Hamburger circular pill with optional blue unread dot
    if (showDrawerButton) {
      Box(modifier = Modifier.align(Alignment.TopStart)) {
        Surface(
          onClick = onOpenDrawer,
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
          modifier = Modifier
            .size(44.dp)
            .testTag("open_drawer_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Menu,
              contentDescription = stringResource(R.string.cd_open_drawer),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        if (hasUnreadThreads) {
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(top = 8.dp, end = 8.dp)
              .size(8.dp)
              .clip(CircleShape)
              .background(MuseBlue),
          )
        }
      }
    }

    // Center: Muse Avatar + overlapping "Muse" pill (plus "Live" badge if PiP call active)
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .clickable(onClick = if (isLivePiP) onExpandPiP else onOpenProfile)
        .testTag("topbar_muse_profile_button"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .border(
              width = if (isLivePiP) 2.dp else 1.5.dp,
              color = if (isLivePiP) MuseLiveGreen else MaterialTheme.museColors.cardWhite,
              shape = CircleShape,
            ),
        ) {
          Image(
            painter = painterResource(R.drawable.ic_muse_avatar),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        if (isLivePiP) {
          Surface(
            shape = CircleShape,
            color = MuseLiveGreenBg,
          ) {
            Text(
              text = "Live",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MuseLiveGreen,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }
      Surface(
        shape = CircleShape,
        color = MaterialTheme.museColors.cardWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.offset(y = (-6).dp),
      ) {
        Text(
          text = "Muse",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
        )
      }
    }

    // Right Pill Controls matching Pages 07, 13, 15, 16, 18 & Batch 2 Pages 01, 06, 14
    Box(modifier = Modifier.align(Alignment.TopEnd)) {
      if (isLivePiP) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onEndPiPCall,
              modifier = Modifier.size(38.dp).testTag("pip_end_call_button"),
            ) {
              Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = MuseRed, modifier = Modifier.size(19.dp))
            }
            IconButton(
              onClick = onTogglePiPMute,
              modifier = Modifier.size(38.dp).testTag("pip_mute_button"),
            ) {
              Icon(
                if (voiceMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                contentDescription = "Mute",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp),
              )
            }
            IconButton(
              onClick = onExpandPiP,
              modifier = Modifier.size(38.dp).testTag("pip_expand_button"),
            ) {
              Icon(Icons.Rounded.OpenInFull, contentDescription = "Expand call", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
          }
        }
      } else {
        when (selectedTab) {
          WorkspaceTab.MAIN_CHAT -> {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.museColors.cardWhite,
              shadowElevation = 2.dp,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = onOpenVoiceCall,
                  modifier = Modifier.size(40.dp).testTag("topbar_voice_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Call,
                    contentDescription = stringResource(R.string.cd_voice_call),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                  )
                }
                IconButton(
                  onClick = { overflowOpen = true },
                  modifier = Modifier.size(40.dp).testTag("topbar_more_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "More chat options",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
          WorkspaceTab.FEED -> {
            Surface(
              onClick = onOpenFeedTune,
              shape = CircleShape,
              color = MaterialTheme.museColors.cardWhite,
              shadowElevation = 2.dp,
              modifier = Modifier.size(44.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Tune, contentDescription = "Feed instructions", modifier = Modifier.size(20.dp))
              }
            }
          }
          WorkspaceTab.IDEAS -> {
            Surface(
              onClick = onRefreshActiveTab,
              shape = CircleShape,
              color = MaterialTheme.museColors.cardWhite,
              shadowElevation = 2.dp,
              modifier = Modifier.size(44.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh ideas", modifier = Modifier.size(20.dp))
              }
            }
          }
          else -> {
            Surface(
              onClick = { overflowOpen = true },
              shape = CircleShape,
              color = MaterialTheme.museColors.cardWhite,
              shadowElevation = 2.dp,
              modifier = Modifier.size(44.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "Options", modifier = Modifier.size(20.dp))
              }
            }
          }
        }
      }

      DropdownMenu(
        expanded = overflowOpen,
        onDismissRequest = { overflowOpen = false },
        containerColor = MaterialTheme.museColors.cardWhite,
      ) {
        DropdownMenuItem(
          text = { Text("New conversation") },
          leadingIcon = { Icon(Icons.Rounded.AddComment, contentDescription = null) },
          onClick = { overflowOpen = false; onNewChat() },
        )
        DropdownMenuItem(
          text = { Text("Invite friends") },
          leadingIcon = { Icon(Icons.Outlined.CardGiftcard, contentDescription = null) },
          onClick = { overflowOpen = false; onOpenInvite() },
        )
        DropdownMenuItem(
          text = { Text("Cloud browser") },
          leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null) },
          onClick = { overflowOpen = false; onOpenBrowser() },
        )
        DropdownMenuItem(
          text = { Text("Refresh") },
          leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
          onClick = { overflowOpen = false; onRefreshActiveTab() },
        )
        DropdownMenuItem(
          text = { Text("Settings") },
          leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
          onClick = { overflowOpen = false; onOpenSettings() },
        )
        if (showInspectorShortcut) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.nav_inspector)) },
            leadingIcon = { Icon(Icons.Rounded.Http, contentDescription = null) },
            onClick = { overflowOpen = false; onOpenInspector() },
          )
        }
      }
    }
  }
}

@Composable
private fun MuseFiveTabBottomBar(
  selectedTab: WorkspaceTab,
  onSelectTab: (WorkspaceTab) -> Unit,
) {
  Surface(
    color = MaterialTheme.museColors.cardWhite,
    tonalElevation = 0.dp,
    shadowElevation = 4.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      HorizontalDivider(color = MaterialTheme.museColors.softDivider, thickness = 0.5.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.navigationBars)
          .height(60.dp)
          .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val tabs = listOf(
          Triple(WorkspaceTab.MAIN_CHAT, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
          Triple(WorkspaceTab.FEED, Icons.Filled.Newspaper, Icons.Outlined.Newspaper),
          Triple(WorkspaceTab.IDEAS, Icons.Filled.Lightbulb, Icons.Outlined.Lightbulb),
          Triple(WorkspaceTab.GOALS, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle),
          Triple(WorkspaceTab.LIBRARY, Icons.Filled.GridView, Icons.Outlined.GridView),
        )
        tabs.forEach { (tab, filledIcon, outlineIcon) ->
          val isSelected = selectedTab == tab
          IconButton(
            onClick = { onSelectTab(tab) },
            modifier = Modifier
              .size(52.dp)
              .testTag("bottom_tab_${tab.name.lowercase()}"),
          ) {
            Icon(
              imageVector = if (isSelected) filledIcon else outlineIcon,
              contentDescription = tab.label,
              tint = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(25.dp),
            )
          }
        }
      }
    }
  }
}

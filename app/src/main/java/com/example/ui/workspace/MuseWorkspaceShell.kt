package com.example.ui.workspace

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.StoredCookie
import com.example.network.workspace.ChatSessionSummary
import com.example.network.workspace.MuseNavTab
import com.example.network.workspace.VmConnectionPhase
import com.example.ui.AuthUiState
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.LocalMuseExtendedColors
import kotlinx.coroutines.launch

@Composable
fun MuseWorkspaceShell(
  authState: AuthUiState,
  workspaceState: MuseWorkspaceUiState,
  cookies: List<StoredCookie>,
  showInspectorShortcut: Boolean,
  workspaceViewModel: MuseWorkspaceViewModel,
  onRefreshPostLogin: () -> Unit,
  onSignOut: () -> Unit,
  onOpenInspector: () -> Unit,
  onDismissAuthError: () -> Unit,
) {
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val extended = LocalMuseExtendedColors.current

  var showNewChatDialog by rememberSaveable { mutableStateOf(false) }
  var newChatTitle by rememberSaveable { mutableStateOf("") }
  var renameTarget by rememberSaveable { mutableStateOf<String?>(null) }
  var renameTitle by rememberSaveable { mutableStateOf("") }

  LaunchedEffect(Unit) {
    if (workspaceState.vmPhase == VmConnectionPhase.DISCONNECTED) {
      workspaceViewModel.connectWorkspace()
    }
  }

  LaunchedEffect(workspaceState.snackMessage) {
    val msg = workspaceState.snackMessage
    if (!msg.isNullOrBlank()) {
      Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      workspaceViewModel.clearSnackMessage()
    }
  }

  if (drawerState.isOpen) {
    BackHandler {
      scope.launch { drawerState.close() }
    }
  } else if (workspaceState.activeTab != MuseNavTab.CHAT) {
    BackHandler {
      workspaceViewModel.selectTab(MuseNavTab.CHAT)
    }
  }

  if (showNewChatDialog) {
    AlertDialog(
      onDismissRequest = { showNewChatDialog = false },
      title = { Text("Create new chat") },
      text = {
        OutlinedTextField(
          value = newChatTitle,
          onValueChange = { newChatTitle = it },
          label = { Text("Title (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_chat_title_input"),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            val title = newChatTitle
            newChatTitle = ""
            showNewChatDialog = false
            workspaceViewModel.createNewChat(title)
            scope.launch { drawerState.close() }
          },
          modifier = Modifier.testTag("confirm_new_chat_button"),
        ) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewChatDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  if (renameTarget != null) {
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename chat") },
      text = {
        OutlinedTextField(
          value = renameTitle,
          onValueChange = { renameTitle = it },
          label = { Text("Chat title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            val sid = renameTarget
            val title = renameTitle
            renameTarget = null
            if (sid != null) {
              workspaceViewModel.renameChat(sid, title)
            }
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text("Cancel")
        }
      },
    )
  }

  val statusDotColor =
    when (workspaceState.vmPhase) {
      VmConnectionPhase.CONNECTED -> extended.httpSuccess
      VmConnectionPhase.CONNECTING, VmConnectionPhase.WAKING -> MaterialTheme.colorScheme.primary
      VmConnectionPhase.GEO_GATED -> extended.httpRedirect
      VmConnectionPhase.DISCONNECTED, VmConnectionPhase.ERROR -> extended.httpError
    }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      MuseDrawerContent(
        uiState = workspaceState,
        showInspectorShortcut = showInspectorShortcut,
        onSelectMainChat = {
          workspaceViewModel.selectMainChat()
          scope.launch { drawerState.close() }
        },
        onSelectTab = { tab ->
          workspaceViewModel.selectTab(tab)
          scope.launch { drawerState.close() }
        },
        onSelectChat = { chat ->
          workspaceViewModel.selectChatSession(chat)
          scope.launch { drawerState.close() }
        },
        onNewChatClick = {
          newChatTitle = ""
          showNewChatDialog = true
        },
        onRenameChatClick = { chat: ChatSessionSummary ->
          renameTarget = chat.sessionId
          renameTitle = chat.title
        },
        onTogglePinChat = workspaceViewModel::togglePinChat,
        onDeleteChat = { chat -> workspaceViewModel.deleteChat(chat.sessionId) },
        onSearchQueryChanged = workspaceViewModel::onSearchQueryChanged,
        onRefreshChats = workspaceViewModel::refreshSessions,
        onReconnectVm = { workspaceViewModel.connectWorkspace(forceReconnect = true) },
        onOpenInspector = {
          scope.launch { drawerState.close() }
          onOpenInspector()
        },
      )
    },
  ) {
    Scaffold(
      topBar = {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(42.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  IconButton(
                    onClick = { scope.launch { drawerState.open() } },
                    modifier = Modifier.testTag("open_drawer_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DragHandle,
                      contentDescription = "Open sidebar",
                      tint = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Surface(
                    shape = CircleShape,
                    color = statusDotColor,
                    modifier =
                      Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(8.dp),
                  ) {}
                }
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    when (workspaceState.activeTab) {
                      MuseNavTab.CHAT -> workspaceState.activeSessionTitle
                      MuseNavTab.FEED -> stringResource(R.string.tab_feed)
                      MuseNavTab.IDEAS -> stringResource(R.string.tab_ideas)
                      MuseNavTab.GOALS -> stringResource(R.string.tab_goals)
                      MuseNavTab.SPACES -> stringResource(R.string.tab_library)
                      MuseNavTab.TASKS -> stringResource(R.string.tab_tasks_activity)
                      MuseNavTab.SETTINGS -> stringResource(R.string.tab_settings)
                      MuseNavTab.SESSION_INSPECTOR -> stringResource(R.string.tab_session_inspector)
                    },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    "${workspaceState.overview.agentName.ifBlank { "Muse" }} • ${workspaceState.vmStatusMessage}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { workspaceViewModel.selectTab(MuseNavTab.TASKS) },
                modifier = Modifier.testTag("topbar_tasks_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Schedule,
                  contentDescription = "Tasks & activity",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = {
                  newChatTitle = ""
                  showNewChatDialog = true
                },
                modifier = Modifier.testTag("topbar_new_chat_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Create,
                  contentDescription = stringResource(R.string.cd_new_chat),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              if (showInspectorShortcut) {
                IconButton(
                  onClick = onOpenInspector,
                  modifier = Modifier.testTag("topbar_inspector_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Http,
                    contentDescription = stringResource(R.string.cd_open_inspector),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      },
      bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
          NavigationBarItem(
            selected = workspaceState.activeTab == MuseNavTab.CHAT,
            onClick = { workspaceViewModel.selectTab(MuseNavTab.CHAT) },
            icon = { Icon(Icons.Rounded.ChatBubble, contentDescription = null) },
            label = { Text("Chat") },
          )
          NavigationBarItem(
            selected = workspaceState.activeTab == MuseNavTab.FEED,
            onClick = { workspaceViewModel.selectTab(MuseNavTab.FEED) },
            icon = { Icon(Icons.Rounded.Newspaper, contentDescription = null) },
            label = { Text("Feed") },
          )
          NavigationBarItem(
            selected = workspaceState.activeTab == MuseNavTab.IDEAS,
            onClick = { workspaceViewModel.selectTab(MuseNavTab.IDEAS) },
            icon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null) },
            label = { Text("Ideas") },
          )
          NavigationBarItem(
            selected = workspaceState.activeTab == MuseNavTab.GOALS,
            onClick = { workspaceViewModel.selectTab(MuseNavTab.GOALS) },
            icon = { Icon(Icons.Rounded.CheckBox, contentDescription = null) },
            label = { Text("Goals") },
          )
        }
      },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        when (workspaceState.activeTab) {
          MuseNavTab.CHAT -> {
            MuseChatScreen(
              uiState = workspaceState,
              onComposerChange = workspaceViewModel::onComposerTextChanged,
              onSendMessage = workspaceViewModel::sendMessage,
              onNewChatClick = {
                newChatTitle = ""
                showNewChatDialog = true
              },
              onReconnectVm = { workspaceViewModel.connectWorkspace(forceReconnect = true) },
              onOpenInspector = onOpenInspector,
              onDismissError = workspaceViewModel::clearWorkspaceError,
            )
          }
          MuseNavTab.FEED -> {
            FeedTabContent(
              items = workspaceState.feedItems,
              isLoading = workspaceState.isLoadingFeed,
              onRefresh = workspaceViewModel::loadFeed,
              onRegenerate = workspaceViewModel::regenerateFeed,
              onReact = workspaceViewModel::reactToFeedUnit,
              onDiscussInChat = { unit ->
                workspaceViewModel.selectMainChat()
                workspaceViewModel.sendMessage("Tell me more about: ${unit.title}")
              },
            )
          }
          MuseNavTab.IDEAS -> {
            IdeasTabContent(
              items = workspaceState.ideaItems,
              isLoading = workspaceState.isLoadingIdeas,
              onRefresh = workspaceViewModel::loadIdeas,
              onRunIdea = workspaceViewModel::runIdeaCard,
            )
          }
          MuseNavTab.GOALS -> {
            GoalsTabContent(
              items = workspaceState.goalItems,
              isLoading = workspaceState.isLoadingGoals,
              onRefresh = workspaceViewModel::loadGoals,
              onDeleteGoal = workspaceViewModel::deleteGoal,
            )
          }
          MuseNavTab.SPACES -> {
            SpacesTabContent(
              items = workspaceState.spaceItems,
              isLoading = workspaceState.isLoadingSpaces,
              onRefresh = workspaceViewModel::loadSpaces,
            )
          }
          MuseNavTab.TASKS -> {
            TasksTabContent(
              uiState = workspaceState,
              onRefresh = workspaceViewModel::loadTasksAndActivity,
              onToggleTask = workspaceViewModel::toggleTaskEnabled,
              onRunTask = workspaceViewModel::runTaskNow,
            )
          }
          MuseNavTab.SETTINGS -> {
            MuseSettingsScreen(
              authState = authState,
              workspaceState = workspaceState,
              onBackToChat = { workspaceViewModel.selectTab(MuseNavTab.CHAT) },
              onRefreshOverview = workspaceViewModel::loadOverview,
              onReconnectVm = { workspaceViewModel.connectWorkspace(forceReconnect = true) },
              onOpenSessionInspector = { workspaceViewModel.selectTab(MuseNavTab.SESSION_INSPECTOR) },
              onOpenApiInspector = onOpenInspector,
              onOpenRedeemDialog = workspaceViewModel::openRedeemDialog,
              onCloseRedeemDialog = workspaceViewModel::closeRedeemDialog,
              onRedeemCode = workspaceViewModel::redeemReferralCode,
              onSignOut = {
                workspaceViewModel.resetAndDisconnect()
                onSignOut()
              },
            )
          }
          MuseNavTab.SESSION_INSPECTOR -> {
            DashboardScreen(
              uiState = authState,
              cookies = cookies,
              showInspectorButton = showInspectorShortcut,
              onRefreshPostLogin = onRefreshPostLogin,
              onSignOut = {
                workspaceViewModel.resetAndDisconnect()
                onSignOut()
              },
              onOpenInspector = onOpenInspector,
              onDismissError = onDismissAuthError,
            )
          }
        }
      }
    }
  }
}

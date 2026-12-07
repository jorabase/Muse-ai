package com.example.ui.workspace

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.hatch.HatchGatewayConnectionState
import com.example.network.workspace.ChatSessionSummary
import com.example.network.workspace.WorkspaceTab

@Composable
fun MuseDrawerContent(
  uiState: MuseWorkspaceUiState,
  showInspectorItem: Boolean,
  onSelectTab: (WorkspaceTab) -> Unit,
  onSelectSession: (String) -> Unit,
  onNewChat: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSessionViewChange: (String) -> Unit,
  onLoadMoreSessions: () -> Unit,
  onRefreshSessions: () -> Unit,
  onRenameSession: (String, String) -> Unit,
  onTogglePinSession: (ChatSessionSummary) -> Unit,
  onToggleArchiveSession: (ChatSessionSummary) -> Unit,
  onDeleteSession: (String) -> Unit,
  onOpenInspector: () -> Unit,
  onCloseDrawer: () -> Unit,
) {
  var renameTarget by remember { mutableStateOf<ChatSessionSummary?>(null) }
  var renameInput by remember { mutableStateOf("") }

  ModalDrawerSheet(
    modifier = Modifier.width(316.dp).fillMaxHeight(),
    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(modifier = Modifier.fillMaxHeight()) {
      // Brand Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Image(
            painter = painterResource(R.drawable.ic_muse_avatar),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(34.dp).clip(CircleShape),
          )
          Column {
            Text("Muse", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val statusLabel = when (uiState.gatewayState.connection) {
              is HatchGatewayConnectionState.Connected -> "CVM Connected"
              is HatchGatewayConnectionState.Connecting,
              is HatchGatewayConnectionState.Reconnecting -> "Connecting VM…"
              is HatchGatewayConnectionState.Error -> "VM Error"
              else -> "Standby"
            }
            Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          }
        }
        Row {
          IconButton(onClick = onRefreshSessions, modifier = Modifier.testTag("drawer_refresh_chats")) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh_chats))
          }
          IconButton(
            onClick = {
              onNewChat()
              onCloseDrawer()
            },
            modifier = Modifier.testTag("drawer_new_chat"),
          ) {
            Icon(Icons.Rounded.AddComment, contentDescription = stringResource(R.string.cd_new_chat))
          }
        }
      }

      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text(stringResource(R.string.drawer_search_placeholder), maxLines = 1) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
          .testTag("drawer_search_input"),
      )

      Spacer(Modifier.height(8.dp))

      LazyColumn(
        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        item { DrawerSectionLabel(stringResource(R.string.drawer_section_workspace)) }

        item {
          DrawerNavItem(WorkspaceTab.MAIN_CHAT, Icons.Rounded.Forum, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.MAIN_CHAT); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.VOICE_CALL, Icons.Rounded.PhoneInTalk, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.VOICE_CALL); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.FEED, Icons.Rounded.DynamicFeed, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.FEED); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.IDEAS, Icons.Rounded.Lightbulb, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.IDEAS); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.GOALS, Icons.Rounded.Flag, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.GOALS); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.SPACES, Icons.Rounded.Groups, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.SPACES); onCloseDrawer()
          }
        }

        item { DrawerSectionLabel(stringResource(R.string.drawer_section_tools)) }

        item {
          DrawerNavItem(WorkspaceTab.BROWSER_FILES, Icons.Rounded.Language, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.BROWSER_FILES); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.TASKS_APPROVALS, Icons.Rounded.Checklist, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.TASKS_APPROVALS); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.CONNECTORS, Icons.Rounded.Extension, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.CONNECTORS); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.TRAVEL_SHOP_MAIL, Icons.Rounded.FlightTakeoff, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.TRAVEL_SHOP_MAIL); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.SETTINGS, Icons.Rounded.Settings, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.SETTINGS); onCloseDrawer()
          }
        }
        item {
          DrawerNavItem(WorkspaceTab.SESSION_INSPECTOR, Icons.Rounded.Cookie, uiState.selectedTab) {
            onSelectTab(WorkspaceTab.SESSION_INSPECTOR); onCloseDrawer()
          }
        }
        if (showInspectorItem) {
          item {
            NavigationDrawerItem(
              label = { Text(stringResource(R.string.nav_inspector)) },
              icon = { Icon(Icons.Rounded.Http, contentDescription = null) },
              selected = false,
              onClick = {
                onCloseDrawer()
                onOpenInspector()
              },
              modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).testTag("drawer_nav_inspector"),
            )
          }
        }

        item {
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp))
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = uiState.sessionViewMode == "active",
              onClick = { onSessionViewChange("active") },
              label = { Text("Active (${uiState.sessions.size})") },
              modifier = Modifier.testTag("filter_active_chats"),
            )
            FilterChip(
              selected = uiState.sessionViewMode == "archived",
              onClick = { onSessionViewChange("archived") },
              label = { Text("Archived") },
              modifier = Modifier.testTag("filter_archived_chats"),
            )
          }
        }

        if (uiState.isLoadingSessions && uiState.visibleSessions.isEmpty()) {
          item {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
          }
        } else if (uiState.visibleSessions.isEmpty()) {
          item {
            Text(
              text = if (uiState.sessionViewMode == "archived") "No archived chats" else "No chats loaded yet",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
          }
        } else {
          items(uiState.visibleSessions, key = { it.id }) { session ->
            SessionDrawerRow(
              session = session,
              selected = uiState.selectedTab == WorkspaceTab.MAIN_CHAT && uiState.activeSessionId == session.id,
              onClick = {
                onSelectSession(session.id)
                onCloseDrawer()
              },
              onRename = {
                renameTarget = session
                renameInput = session.title
              },
              onTogglePin = { onTogglePinSession(session) },
              onToggleArchive = { onToggleArchiveSession(session) },
              onDelete = { onDeleteSession(session.id) },
            )
          }
        }

        val hasNext =
          if (uiState.sessionViewMode == "archived") !uiState.nextArchivedCursor.isNullOrBlank()
          else !uiState.nextActiveCursor.isNullOrBlank()
        if (hasNext) {
          item {
            OutlinedButton(
              onClick = onLoadMoreSessions,
              enabled = !uiState.isLoadingSessions,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("load_more_sessions"),
            ) {
              Text("Load more chats")
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Chat") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = renameInput,
            onValueChange = { if (it.length <= 120) renameInput = it },
            singleLine = true,
            label = { Text("Title (${renameInput.length}/120)") },
            modifier = Modifier.fillMaxWidth().testTag("rename_session_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameSession(target.id, renameInput)
            renameTarget = null
          },
          enabled = renameInput.isNotBlank(),
          modifier = Modifier.testTag("confirm_rename_session"),
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun DrawerSectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
  )
}

@Composable
private fun DrawerNavItem(
  tab: WorkspaceTab,
  icon: ImageVector,
  activeTab: WorkspaceTab,
  onClick: () -> Unit,
) {
  NavigationDrawerItem(
    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    icon = { Icon(icon, contentDescription = null) },
    selected = activeTab == tab,
    onClick = onClick,
    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).testTag("drawer_tab_${tab.name.lowercase()}"),
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionDrawerRow(
  session: ChatSessionSummary,
  selected: Boolean,
  onClick: () -> Unit,
  onRename: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleArchive: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuOpen by remember { mutableStateOf(false) }

  Box(modifier = Modifier.padding(horizontal = 8.dp)) {
    NavigationDrawerItem(
      label = {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (session.isPinned) {
              Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(
              text = session.title,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
          }
          if (session.snippet.isNotBlank()) {
            Text(
              text = session.snippet,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      badge = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (session.unreadCount > 0) {
            Badge { Text("${session.unreadCount}") }
          }
          IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "Session options", modifier = Modifier.size(16.dp))
          }
        }
      },
      selected = selected,
      onClick = onClick,
      modifier = Modifier
        .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
        .testTag("session_row_${session.id}"),
    )

    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
      DropdownMenuItem(
        text = { Text(if (session.isPinned) "Unpin" else "Pin") },
        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
        onClick = { menuOpen = false; onTogglePin() },
      )
      DropdownMenuItem(
        text = { Text("Rename") },
        leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
        onClick = { menuOpen = false; onRename() },
      )
      DropdownMenuItem(
        text = { Text(if (session.isArchived) "Unarchive" else "Archive") },
        leadingIcon = { Icon(if (session.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null) },
        onClick = { menuOpen = false; onToggleArchive() },
      )
      DropdownMenuItem(
        text = { Text("Delete") },
        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        onClick = { menuOpen = false; onDelete() },
      )
    }
  }
}

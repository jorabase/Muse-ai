package com.example.ui.workspace

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.hatch.HatchGatewayConnectionState
import com.example.network.workspace.ChatSessionSummary
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.SpaceItem
import com.example.network.workspace.WorkspaceTab
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.museColors

@Composable
fun MuseDrawerContent(
  uiState: MuseWorkspaceUiState,
  showInspectorItem: Boolean,
  onSelectTab: (WorkspaceTab) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenConnectors: () -> Unit,
  onOpenCreateSpace: () -> Unit,
  onOpenSpace: (SpaceItem) -> Unit,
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
    modifier = Modifier
      .width(304.dp)
      .fillMaxHeight(),
    drawerContainerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxHeight()
        .windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
      // Header matching Pages 06 & 19 ("Muse" bold title)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Muse",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          val isConnected = uiState.gatewayState.connection is HatchGatewayConnectionState.Connected
          Surface(
            shape = CircleShape,
            color = MaterialTheme.museColors.cardWhite,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(if (isConnected) MuseLiveGreen else MaterialTheme.colorScheme.outline),
              )
              Text(
                text = if (isConnected) "Live" else "Standby",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onRefreshSessions, modifier = Modifier.size(36.dp).testTag("drawer_refresh_chats")) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh_chats), modifier = Modifier.size(18.dp))
          }
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        // TABS Section (Page 06)
        item {
          Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
              text = "TABS",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              letterSpacing = 0.8.sp,
            )
            Text(
              text = "You can reorder with long press",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            )
          }
        }

        val rootTabs = listOf(
          Triple(WorkspaceTab.MAIN_CHAT, Icons.Outlined.ChatBubbleOutline, "Main chat"),
          Triple(WorkspaceTab.FEED, Icons.Outlined.Newspaper, "Feed"),
          Triple(WorkspaceTab.IDEAS, Icons.Outlined.Lightbulb, "Ideas"),
          Triple(WorkspaceTab.GOALS, Icons.Outlined.CheckCircle, "Goals"),
          Triple(WorkspaceTab.LIBRARY, Icons.Outlined.GridView, "Library"),
        )
        items(rootTabs, key = { it.first.name }) { (tab, icon, label) ->
          DrawerTabRow(
            label = label,
            icon = icon,
            selected = uiState.selectedTab == tab,
            onClick = {
              onSelectTab(tab)
              onCloseDrawer()
            },
            modifier = Modifier.testTag("drawer_tab_${tab.name.lowercase()}"),
          )
        }

        item {
          HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            color = MaterialTheme.museColors.softDivider,
          )
          Text(
            text = "SPACES",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
          )
        }

        // Connectors shortcut under SPACES (matching Page 06)
        item {
          DrawerTabRow(
            label = "Connectors",
            icon = Icons.Outlined.GridView,
            selected = uiState.selectedTab == WorkspaceTab.SETTINGS &&
              uiState.settingsSubScreen == com.example.network.workspace.SettingsSubScreen.CONNECTORS,
            onClick = {
              onOpenConnectors()
              onCloseDrawer()
            },
            modifier = Modifier.testTag("drawer_spaces_connectors"),
          )
        }

        val spacesList = (uiState.spacesState as? SectionLoadState.Ready)?.data.orEmpty()
        items(spacesList, key = { "space_${it.id}" }) { space ->
          DrawerTabRow(
            label = space.title,
            icon = Icons.Outlined.Terrain,
            selected = false,
            onClick = {
              onOpenSpace(space)
              onCloseDrawer()
            },
          )
        }

        // Create a space row
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable {
                onCloseDrawer()
                onOpenCreateSpace()
              }
              .padding(horizontal = 12.dp, vertical = 11.dp)
              .testTag("drawer_create_space"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.AddBox,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Create a space",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item {
          HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            color = MaterialTheme.museColors.softDivider,
          )
          Text(
            text = "SIDE CHATS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
          )
        }

        // "Start a new conversation" pill (Page 06 & 19)
        item {
          Surface(
            onClick = {
              onNewChat()
              onCloseDrawer()
            },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.museColors.assistantBubbleBg,
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp)
              .testTag("drawer_new_chat"),
          ) {
            Text(
              text = "Start a new conversation",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
          }
        }

        // Active / Archived filter pills
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = uiState.sessionViewMode == "active",
              onClick = { onSessionViewChange("active") },
              label = { Text("Active (${uiState.sessions.size})", style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier.testTag("filter_active_chats"),
            )
            FilterChip(
              selected = uiState.sessionViewMode == "archived",
              onClick = { onSessionViewChange("archived") },
              label = { Text("Archived", style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier.testTag("filter_archived_chats"),
            )
          }
        }

        if (uiState.isLoadingSessions && uiState.visibleSessions.isEmpty()) {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
          }
        } else if (uiState.visibleSessions.isEmpty()) {
          item {
            Text(
              text = if (uiState.sessionViewMode == "archived") "No archived side chats" else "No side chats yet",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
            TextButton(
              onClick = onLoadMoreSessions,
              enabled = !uiState.isLoadingSessions,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("load_more_sessions"),
            ) {
              Text("Load more chats", color = MuseBlue)
            }
          }
        }

        if (showInspectorItem) {
          item {
            DrawerTabRow(
              label = stringResource(R.string.nav_inspector),
              icon = Icons.Rounded.Http,
              selected = false,
              onClick = {
                onCloseDrawer()
                onOpenInspector()
              },
              modifier = Modifier.testTag("drawer_nav_inspector"),
            )
          }
        }
      }

      // Pinned Drawer Bottom Bar: Gear | Search Pill | Compose Pencil (Pages 06 & 19)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = {
            onCloseDrawer()
            onOpenSettings()
          },
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 1.dp,
          modifier = Modifier
            .size(44.dp)
            .testTag("drawer_tab_settings"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = "Settings",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 1.dp,
          modifier = Modifier
            .weight(1f)
            .height(44.dp),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
              if (uiState.searchQuery.isEmpty()) {
                Text(
                  text = "Search",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              BasicTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 14.sp,
                ),
                cursorBrush = SolidColor(MuseBlue),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("drawer_search_input"),
              )
            }
          }
        }

        Surface(
          onClick = {
            onNewChat()
            onCloseDrawer()
          },
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 1.dp,
          modifier = Modifier
            .size(44.dp)
            .testTag("drawer_compose_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "New chat",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Rename Chat", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = renameInput,
          onValueChange = { if (it.length <= 120) renameInput = it },
          singleLine = true,
          label = { Text("Title (${renameInput.length}/120)") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rename_session_input"),
        )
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
private fun DrawerTabRow(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.size(20.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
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

  Box {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent)
        .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        .testTag("session_row_${session.id}"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (session.isPinned) {
            Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", modifier = Modifier.size(13.dp), tint = MuseBlue)
          }
          Text(
            text = session.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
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

      if (session.unreadCount > 0) {
        Badge(containerColor = MuseBlue) { Text("${session.unreadCount}") }
      }
      IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
        Icon(
          Icons.Rounded.MoreHoriz,
          contentDescription = "Session options",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
    }

    DropdownMenu(
      expanded = menuOpen,
      onDismissRequest = { menuOpen = false },
      containerColor = MaterialTheme.museColors.cardWhite,
    ) {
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
        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        onClick = { menuOpen = false; onDelete() },
      )
    }
  }
}

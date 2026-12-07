package com.example.ui.workspace

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.hatch.HatchGatewayConnectionState
import com.example.network.workspace.SectionLoadState
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.museColors

/**
 * Full-screen Muse Profile (Pages 08-12):
 * - Top "×" and Share pill buttons
 * - Centered avatar with edit badge, "Muse", "online"
 * - 5-icon white pill tab bar: Activity | Approvals | Browser | Identity | Email
 */
@Composable
fun MuseProfileScreen(
  uiState: MuseWorkspaceUiState,
  onClose: () -> Unit,
  onSelectTab: (Int) -> Unit,
  onRefreshTasksAndApprovals: () -> Unit,
  onRespondApproval: (String, Boolean) -> Unit,
  onToggleTask: (String, String) -> Unit,
  onOpenCloudBrowser: () -> Unit,
  onSaveIdentityDoc: (String, String) -> Unit,
  onReloadIdentityDocs: () -> Unit,
  onConfigureEmail: () -> Unit,
) {
  val context = LocalContext.current
  var editingDocPath by remember { mutableStateOf<String?>(null) }
  var editingDocText by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Top bar: Left "×", Right Share (Pages 08-12)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        onClick = onClose,
        shape = CircleShape,
        color = MaterialTheme.museColors.cardWhite,
        shadowElevation = 2.dp,
        modifier = Modifier
          .size(44.dp)
          .testTag("profile_close_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.Close, contentDescription = "Close profile", tint = MaterialTheme.colorScheme.onSurface)
        }
      }

      Surface(
        onClick = {
          val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://muse.ai")
          }
          context.startActivity(Intent.createChooser(intent, "Share Muse"))
        },
        shape = CircleShape,
        color = MaterialTheme.museColors.cardWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.Share, contentDescription = "Share Muse", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
      }
    }

    // Profile Identity Header
    Box(contentAlignment = Alignment.BottomEnd) {
      Image(
        painter = painterResource(R.drawable.ic_muse_avatar),
        contentDescription = "Muse avatar",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(90.dp)
          .clip(CircleShape)
          .border(2.dp, MaterialTheme.museColors.cardWhite, CircleShape),
      )
      Surface(
        onClick = { onSelectTab(3) },
        shape = CircleShape,
        color = MaterialTheme.museColors.cardWhite,
        shadowElevation = 2.dp,
        modifier = Modifier.size(28.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Outlined.Edit, contentDescription = "Edit identity", modifier = Modifier.size(14.dp))
        }
      }
    }

    Spacer(Modifier.height(10.dp))
    Text(
      text = "Muse",
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      val isOnline = uiState.gatewayState.connection is HatchGatewayConnectionState.Connected
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(if (isOnline) MuseLiveGreen else MaterialTheme.colorScheme.outline),
      )
      Text(
        text = if (isOnline) "online" else "standby",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(16.dp))

    // 5-Icon Pill Tab Bar (Pages 08-12)
    Surface(
      shape = CircleShape,
      color = MaterialTheme.museColors.cardWhite,
      shadowElevation = 1.dp,
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val icons = listOf(
          Icons.AutoMirrored.Rounded.FormatListBulleted to "Activity",
          Icons.Outlined.VerifiedUser to "Approvals",
          Icons.Outlined.Computer to "Browser",
          Icons.Rounded.Fingerprint to "Identity",
          Icons.Outlined.MailOutline to "Email",
        )
        icons.forEachIndexed { idx, (icon, desc) ->
          val selected = uiState.activeProfileTab == idx
          Surface(
            onClick = { onSelectTab(idx) },
            shape = CircleShape,
            color = if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent,
            modifier = Modifier
              .weight(1f)
              .height(42.dp)
              .testTag("profile_tab_$idx"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp),
              )
            }
          }
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    Box(
      modifier = Modifier
        .weight(1f)
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    ) {
      when (uiState.activeProfileTab) {
        0 -> ProfileActivityTab(
          uiState = uiState,
          onRefresh = onRefreshTasksAndApprovals,
          onToggleTask = onToggleTask,
        )
        1 -> ProfileApprovalsTab(
          approvalsState = uiState.approvalsState,
          onRefresh = onRefreshTasksAndApprovals,
          onRespondApproval = onRespondApproval,
        )
        2 -> ProfileBrowserTab(onOpenCloudBrowser = onOpenCloudBrowser)
        3 -> ProfileIdentityTab(
          uiState = uiState,
          onReload = onReloadIdentityDocs,
          onEditDoc = { path, initial ->
            editingDocPath = path
            editingDocText = initial
          },
        )
        else -> ProfileEmailTab(onConfigureEmail = onConfigureEmail)
      }
    }
  }

  editingDocPath?.let { docPath ->
    AlertDialog(
      onDismissRequest = { editingDocPath = null },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Edit $docPath", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = editingDocText,
          onValueChange = { editingDocText = it },
          label = { Text("Markdown content") },
          minLines = 6,
          maxLines = 12,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveIdentityDoc(docPath, editingDocText)
            editingDocPath = null
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { editingDocPath = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun ProfileActivityTab(
  uiState: MuseWorkspaceUiState,
  onRefresh: () -> Unit,
  onToggleTask: (String, String) -> Unit,
) {
  var tasksExpanded by remember { mutableStateOf(true) }
  var todayExpanded by remember { mutableStateOf(true) }

  val tasks = (uiState.tasksState as? SectionLoadState.Ready)?.data.orEmpty()
  val activities = (uiState.activityState as? SectionLoadState.Ready)?.data.orEmpty()
  val isLoading = uiState.tasksState is SectionLoadState.Loading || uiState.activityState is SectionLoadState.Loading

  LazyColumn(
    contentPadding = PaddingValues(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { tasksExpanded = !tasksExpanded }
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (tasks.size == 1) "1 scheduled task" else "${tasks.size} scheduled tasks",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Icon(
          if (tasksExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
          contentDescription = "Toggle tasks",
        )
      }
    }

    if (tasksExpanded && tasks.isNotEmpty()) {
      items(tasks, key = { "task_${it.id}" }) { t ->
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.museColors.cardWhite,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              Text(t.status, style = MaterialTheme.typography.labelSmall, color = MuseBlue)
            }
            if (t.description.isNotBlank()) {
              Text(t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { onToggleTask(t.id, "run") }, shape = CircleShape) { Text("Run") }
              OutlinedButton(
                onClick = { onToggleTask(t.id, if (t.status == "paused") "resume" else "pause") },
                shape = CircleShape,
              ) { Text(if (t.status == "paused") "Resume" else "Pause") }
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { todayExpanded = !todayExpanded }
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
          if (todayExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
          contentDescription = "Toggle activity",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (isLoading && activities.isEmpty()) {
      item {
        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MuseBlue)
        }
      }
    } else if (todayExpanded && activities.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.museColors.cardWhite,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("No activity logged today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onRefresh) { Text("Refresh", color = MuseBlue) }
          }
        }
      }
    } else if (todayExpanded) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.museColors.cardWhite,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            activities.forEachIndexed { idx, act ->
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color(0xFFEAF0FA),
                  modifier = Modifier.size(38.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(18.dp))
                  }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(act.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  if (act.detail.isNotBlank()) {
                    Text(act.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  if (act.timestampText.isNotBlank() || act.status.isNotBlank()) {
                    Text(
                      "${act.status} ${act.timestampText}".trim(),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
              if (idx < activities.lastIndex) {
                HorizontalDivider(modifier = Modifier.padding(start = 64.dp), color = MaterialTheme.museColors.softDivider)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileApprovalsTab(
  approvalsState: SectionLoadState<List<com.example.network.workspace.ApprovalItem>>,
  onRefresh: () -> Unit,
  onRespondApproval: (String, Boolean) -> Unit,
) {
  val items = (approvalsState as? SectionLoadState.Ready)?.data.orEmpty()
  if (approvalsState is SectionLoadState.Loading && items.isEmpty()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(color = MuseBlue)
    }
    return
  }
  if (items.isEmpty()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Approvals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("No approvals yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  } else {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      items(items, key = { it.id }) { apr ->
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(apr.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (apr.description.isNotBlank()) {
              Text(apr.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { onRespondApproval(apr.id, true) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Approve")
              }
              OutlinedButton(onClick = { onRespondApproval(apr.id, false) }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                Text("Deny")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileBrowserTab(onOpenCloudBrowser: () -> Unit) {
  Column(modifier = Modifier.fillMaxSize()) {
    // Pale blue rounded illustration card matching Page 10
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFFE6EEFA),
      modifier = Modifier
        .fillMaxWidth()
        .height(250.dp),
    ) {
      Box(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        // Miniature browser window illustration
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.White,
          shadowElevation = 2.dp,
          modifier = Modifier
            .align(Alignment.Center)
            .fillMaxWidth(0.84f)
            .height(155.dp),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF6B6B)))
              Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFFD166)))
              Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF06D6A0)))
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              Image(
                painter = painterResource(R.drawable.ic_muse_avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(54.dp).clip(CircleShape),
              )
            }
            Box(
              modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(10.dp)
                .align(Alignment.CenterHorizontally)
                .clip(CircleShape)
                .background(Color(0xFFECEFF4)),
            )
          }
        }

        Surface(
          onClick = onOpenCloudBrowser,
          shape = CircleShape,
          color = Color.White,
          shadowElevation = 2.dp,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .testTag("profile_open_browser_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("Open browser", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFF111214))
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = Color(0xFF111214), modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileIdentityTab(
  uiState: MuseWorkspaceUiState,
  onReload: () -> Unit,
  onEditDoc: (String, String) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Muse", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

    Surface(
      onClick = { onEditDoc("SOUL.md", uiState.soulContent.orEmpty()) },
      shape = CircleShape,
      color = MaterialTheme.museColors.assistantBubbleBg,
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .testTag("profile_edit_identity_button"),
    ) {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Edit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      }
    }

    // Side-by-side SOUL (brown/mauve gradient) and MEMORY (green gradient) cards (Page 11)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        onClick = { onEditDoc("SOUL.md", uiState.soulContent.orEmpty()) },
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
          .weight(1f)
          .height(160.dp)
          .testTag("identity_soul_card"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF8A656B), Color(0xFF5E4348))))
            .padding(16.dp),
        ) {
          Icon(
            Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier
              .align(Alignment.TopEnd)
              .size(22.dp),
          )
          Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text("SOUL", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text("ACCESS WITH CARE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
            if (!uiState.soulContent.isNullOrBlank()) {
              Text(
                text = uiState.soulContent.lines().firstOrNull().orEmpty(),
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
              )
            }
          }
        }
      }

      Surface(
        onClick = { onEditDoc("MEMORY.md", uiState.memoryContent.orEmpty()) },
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
          .weight(1f)
          .height(160.dp)
          .testTag("identity_memory_card"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF4F8B6D), Color(0xFF33634B))))
            .padding(16.dp),
        ) {
          Icon(
            Icons.Outlined.ChatBubbleOutline,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier
              .align(Alignment.TopEnd)
              .size(22.dp),
          )
          Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text("MEMORY", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text("ACCESS WITH CARE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
            if (!uiState.memoryContent.isNullOrBlank()) {
              Text(
                text = uiState.memoryContent.lines().firstOrNull().orEmpty(),
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
              )
            }
          }
        }
      }
    }

    if (uiState.isLoadingIdentityDocs) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MuseBlue)
        Spacer(Modifier.width(8.dp))
        Text("Syncing VM identity files…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else if (uiState.soulContent == null && uiState.memoryContent == null) {
      TextButton(onClick = onReload, modifier = Modifier.align(Alignment.CenterHorizontally)) {
        Text("Refresh VM Identity Docs", color = MuseBlue)
      }
    }
  }
}

@Composable
private fun ProfileEmailTab(onConfigureEmail: () -> Unit) {
  // Empty state matching Page 12
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .widthIn(max = 360.dp)
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.size(64.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Outlined.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(30.dp))
        }
      }
      Text(
        text = "Give your Muse an email address",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "Muse doesn't have an email address yet",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = onConfigureEmail,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("profile_create_email_button"),
      ) {
        Text("Create an email", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

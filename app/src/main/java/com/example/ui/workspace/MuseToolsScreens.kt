package com.example.ui.workspace

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.SubcomposeAsyncImage
import com.example.network.hatch.VmMediaFetcher
import com.example.network.workspace.ActivityEntryItem
import com.example.network.workspace.ApprovalItem
import com.example.network.workspace.ChannelStatusItem
import com.example.network.workspace.ConnectorItem
import com.example.network.workspace.ScheduledTaskItem
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.VmFileEntry
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.museColors

@Composable
private fun PillSegmentedControl(
  labels: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  tagPrefix: String,
) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.museColors.cardWhite,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 8.dp),
  ) {
    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      labels.forEachIndexed { idx, label ->
        val selected = idx == selectedIndex
        Surface(
          onClick = { onSelect(idx) },
          shape = CircleShape,
          color = if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent,
          modifier = Modifier
            .weight(1f)
            .testTag("${tagPrefix}_$idx"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MuseBrowserAndFilesScreen(
  browserUrl: String,
  onBrowserUrlChange: (String) -> Unit,
  onAskMuseAboutUrl: (String) -> Unit,
  filesState: SectionLoadState<List<VmFileEntry>>,
  currentDir: String,
  previewTitle: String?,
  previewText: String?,
  onRefreshFiles: () -> Unit,
  onNavigateParent: () -> Unit,
  onOpenFileOrDir: (VmFileEntry) -> Unit,
  onClosePreview: () -> Unit,
  onDeleteFile: (VmFileEntry) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  var urlField by remember(browserUrl) { mutableStateOf(browserUrl) }
  var imagePreviewEntry by remember { mutableStateOf<VmFileEntry?>(null) }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    PillSegmentedControl(
      labels = listOf("In-App Browser", "VM Files (/fs)"),
      selectedIndex = subTab,
      onSelect = { subTab = it },
      tagPrefix = "subtab_browser_files",
    )

    if (subTab == 0) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = urlField,
          onValueChange = { urlField = it },
          singleLine = true,
          placeholder = { Text("https://") },
          shape = CircleShape,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.museColors.cardWhite,
            unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
          ),
          modifier = Modifier.weight(1f).testTag("browser_url_input"),
        )
        Button(
          onClick = {
            val normalized = if (urlField.startsWith("http")) urlField else "https://$urlField"
            onBrowserUrlChange(normalized)
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
          modifier = Modifier.testTag("browser_go_button"),
        ) { Text("Go") }
        OutlinedButton(
          onClick = { onAskMuseAboutUrl(browserUrl) },
          shape = CircleShape,
          modifier = Modifier.testTag("browser_ask_muse_button"),
        ) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Ask")
        }
      }

      AndroidView(
        factory = { ctx ->
          WebView(ctx).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
              override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrBlank()) {
                  onBrowserUrlChange(url)
                }
              }
            }
            loadUrl(browserUrl)
          }
        },
        update = { webView ->
          if (webView.url != browserUrl) {
            webView.loadUrl(browserUrl)
          }
        },
        modifier = Modifier.weight(1f).fillMaxWidth(),
      )
    } else {
      Box(modifier = Modifier.padding(horizontal = 20.dp)) {
        SectionHeaderBar(
          title = "VM Files ($currentDir)",
          onRefresh = onRefreshFiles,
          extraActionLabel = if (currentDir != ".") "Root" else null,
          onExtraAction = if (currentDir != ".") onNavigateParent else null,
        )
      }
      SectionBodyHost(
        state = filesState,
        emptyMessage = "No files found in $currentDir on your Confidential VM.",
        onRetry = onRefreshFiles,
      ) { files ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(files, key = { it.path }) { entry ->
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.museColors.cardWhite,
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (entry.isImageFile) imagePreviewEntry = entry else onOpenFileOrDir(entry)
                }
                .testTag("vm_file_${entry.name}"),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = when {
                    entry.isDirectory -> Icons.Rounded.Folder
                    entry.isImageFile -> Icons.Rounded.Image
                    else -> Icons.Rounded.Description
                  },
                  contentDescription = null,
                  tint = MuseBlue,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(entry.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  val sizeText = entry.sizeBytes?.let { "$it bytes" } ?: if (entry.isDirectory) "Directory" else "File"
                  Text("${entry.path} · $sizeText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!entry.isDirectory) {
                  IconButton(onClick = { onDeleteFile(entry) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                  }
                } else {
                  Icon(Icons.Rounded.FolderOpen, contentDescription = "Open folder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }
    }
  }

  if (previewTitle != null && previewText != null) {
    AlertDialog(
      onDismissRequest = onClosePreview,
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text(previewTitle, fontWeight = FontWeight.Bold) },
      text = {
        Box(modifier = Modifier.height(340.dp).verticalScroll(rememberScrollState())) {
          Text(previewText, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = { TextButton(onClick = onClosePreview) { Text("Close") } },
    )
  }

  imagePreviewEntry?.let { entry ->
    AlertDialog(
      onDismissRequest = { imagePreviewEntry = null },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text(entry.name, fontWeight = FontWeight.Bold) },
      text = {
        SubcomposeAsyncImage(
          model = VmMediaFetcher.toVmUri(entry.path),
          contentDescription = entry.name,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(14.dp)),
        )
      },
      confirmButton = { TextButton(onClick = { imagePreviewEntry = null }) { Text("Close") } },
    )
  }
}

@Composable
fun MuseTasksAndApprovalsScreen(
  tasksState: SectionLoadState<List<ScheduledTaskItem>>,
  activityState: SectionLoadState<List<ActivityEntryItem>>,
  approvalsState: SectionLoadState<List<ApprovalItem>>,
  onRefresh: () -> Unit,
  onRespondApproval: (String, Boolean) -> Unit,
  onToggleTask: (String, String) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
      SectionHeaderBar(title = "Tasks & Approvals", onRefresh = onRefresh)
    }
    PillSegmentedControl(
      labels = listOf("Approvals", "Tasks", "Activity"),
      selectedIndex = subTab,
      onSelect = { subTab = it },
      tagPrefix = "subtab_tasks",
    )

    when (subTab) {
      0 -> SectionBodyHost(approvalsState, "No pending permission or tool approvals.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { apr ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(apr.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (apr.description.isNotBlank()) Text(apr.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                  OutlinedButton(
                    onClick = { onRespondApproval(apr.id, false) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Deny")
                  }
                }
              }
            }
          }
        }
      }
      1 -> SectionBodyHost(tasksState, "No scheduled background tasks active on VM.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { t ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                  Surface(shape = CircleShape, color = MaterialTheme.museColors.assistantBubbleBg) {
                    Text(t.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                  }
                }
                if (t.schedule.isNotBlank()) Text("Schedule: ${t.schedule}", style = MaterialTheme.typography.labelSmall, color = MuseBlue)
                if (t.description.isNotBlank()) Text(t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = { onToggleTask(t.id, "run") }, shape = CircleShape) { Text("Run Now") }
                  OutlinedButton(onClick = { onToggleTask(t.id, if (t.status == "paused") "resume" else "pause") }, shape = CircleShape) {
                    Text(if (t.status == "paused") "Resume" else "Pause")
                  }
                }
              }
            }
          }
        }
      }
      else -> SectionBodyHost(activityState, "No recent tool or task execution logs.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(items, key = { it.id }) { act ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(act.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (act.detail.isNotBlank()) Text(act.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${act.status} ${act.timestampText}".trim(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MuseConnectorsScreen(
  connectorsState: SectionLoadState<List<ConnectorItem>>,
  channelsState: SectionLoadState<List<ChannelStatusItem>>,
  onRefresh: () -> Unit,
  onLaunchOAuthUrl: (String) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
      SectionHeaderBar(title = "Channels & Connectors", onRefresh = onRefresh)
    }
    PillSegmentedControl(
      labels = listOf("Connectors & Skills", "Messaging Channels"),
      selectedIndex = subTab,
      onSelect = { subTab = it },
      tagPrefix = "subtab_connectors",
    )

    if (subTab == 0) {
      SectionBodyHost(connectorsState, "No skills or OAuth connectors returned from VM.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { conn ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(conn.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  if (conn.description.isNotBlank()) Text(conn.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(if (conn.connected) "Connected" else "Not connected", style = MaterialTheme.typography.labelSmall, color = MuseBlue)
                }
                val oauthTarget = conn.authUrl ?: "https://muse.ai/api/hatch/oauth/callback?connector=${conn.id}"
                OutlinedButton(onClick = { onLaunchOAuthUrl(oauthTarget) }, shape = CircleShape) {
                  Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (conn.connected) "Manage" else "Connect")
                }
              }
            }
          }
        }
      }
    } else {
      SectionBodyHost(channelsState, "No messaging channel links returned yet (WhatsApp, Messenger, Instagram, Threads, Telegram).", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { ch ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  text = if (ch.connected) "Connected${ch.handle?.let { " ($it)" } ?: ""}" else ch.statusText.ifBlank { "Disconnected" },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (ch.connected) MuseLiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MuseTravelShopMailScreen(
  onDispatchPrompt: (String) -> Unit,
) {
  var origin by remember { mutableStateOf("") }
  var destination by remember { mutableStateOf("") }
  var dates by remember { mutableStateOf("") }
  var productQuery by remember { mutableStateOf("") }
  var mailTask by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Travel, Shopping & Email", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
      "Launch live agent tasks straight to your Confidential VM.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Flight, contentDescription = null, tint = MuseBlue)
          Text("Flights, Hotels & Rental Cars", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Origin city / airport") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text("Destination") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = dates, onValueChange = { dates = it }, label = { Text("Dates") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onDispatchPrompt("Search flights from $origin to $destination on dates $dates and compare best options.") },
            enabled = destination.isNotBlank(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
            modifier = Modifier.weight(1f),
          ) { Text("Flights") }
          OutlinedButton(
            onClick = { onDispatchPrompt("Find top-rated hotels in $destination for dates $dates.") },
            enabled = destination.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Hotel, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Hotels")
          }
          OutlinedButton(
            onClick = { onDispatchPrompt("Compare rental cars in $destination for dates $dates.") },
            enabled = destination.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cars")
          }
        }
      }
    }

    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = MuseBlue)
          Text("Shopping Agent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
          value = productQuery,
          onValueChange = { productQuery = it },
          label = { Text("Product or budget query") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = { onDispatchPrompt("Research and compare top options to buy: $productQuery") },
          enabled = productQuery.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Search Products via Muse") }
      }
    }

    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Mail, contentDescription = null, tint = MuseBlue)
          Text("Email Triage & Drafts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
          value = mailTask,
          onValueChange = { mailTask = it },
          label = { Text("Email instruction or draft topic") },
          maxLines = 3,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { onDispatchPrompt("Summarize my urgent unread emails and highlight follow-ups needed.") },
            shape = CircleShape,
            modifier = Modifier.weight(1f),
          ) { Text("Triage Inbox") }
          Button(
            onClick = { onDispatchPrompt("Help me draft and manage this email task: $mailTask") },
            enabled = mailTask.isNotBlank(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
            modifier = Modifier.weight(1f),
          ) { Text("Run Email Task") }
        }
      }
    }
  }
}

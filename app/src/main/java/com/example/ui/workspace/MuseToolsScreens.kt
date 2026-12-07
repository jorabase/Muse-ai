package com.example.ui.workspace

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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

  Column(modifier = Modifier.fillMaxSize()) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
      SegmentedButton(
        selected = subTab == 0,
        onClick = { subTab = 0 },
        shape = SegmentedButtonDefaults.itemShape(0, 2),
        modifier = Modifier.testTag("subtab_inapp_browser"),
      ) { Text("In-App Browser") }
      SegmentedButton(
        selected = subTab == 1,
        onClick = { subTab = 1 },
        shape = SegmentedButtonDefaults.itemShape(1, 2),
        modifier = Modifier.testTag("subtab_vm_files"),
      ) { Text("VM Files (/fs)") }
    }

    if (subTab == 0) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = urlField,
          onValueChange = { urlField = it },
          singleLine = true,
          label = { Text("URL") },
          modifier = Modifier.weight(1f).testTag("browser_url_input"),
        )
        Button(
          onClick = {
            val normalized = if (urlField.startsWith("http")) urlField else "https://$urlField"
            onBrowserUrlChange(normalized)
          },
          modifier = Modifier.testTag("browser_go_button"),
        ) { Text("Go") }
        OutlinedButton(
          onClick = { onAskMuseAboutUrl(browserUrl) },
          modifier = Modifier.testTag("browser_ask_muse_button"),
        ) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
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
      SectionHeaderBar(
        title = "VM Files ($currentDir)",
        onRefresh = onRefreshFiles,
        extraActionLabel = if (currentDir != ".") "Root" else null,
        onExtraAction = if (currentDir != ".") onNavigateParent else null,
      )
      SectionBodyHost(
        state = filesState,
        emptyMessage = "No files found in $currentDir on your Confidential VM.",
        onRetry = onRefreshFiles,
      ) { files ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(files, key = { it.path }) { entry ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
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
                  tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(entry.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  val sizeText = entry.sizeBytes?.let { "$it bytes" } ?: if (entry.isDirectory) "Directory" else "File"
                  Text("${entry.path} • $sizeText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!entry.isDirectory) {
                  IconButton(onClick = { onDeleteFile(entry) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                  }
                } else {
                  Icon(Icons.Rounded.FolderOpen, contentDescription = "Open folder")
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
      title = { Text(previewTitle) },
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
      title = { Text(entry.name) },
      text = {
        SubcomposeAsyncImage(
          model = VmMediaFetcher.toVmUri(entry.path),
          contentDescription = entry.name,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(300.dp).clip(MaterialTheme.shapes.small),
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
  Column(modifier = Modifier.fillMaxSize()) {
    SectionHeaderBar(title = "Tasks, Approvals & Activity", onRefresh = onRefresh)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
      SegmentedButton(selected = subTab == 0, onClick = { subTab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 3)) {
        Text("Approvals")
      }
      SegmentedButton(selected = subTab == 1, onClick = { subTab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 3)) {
        Text("Tasks")
      }
      SegmentedButton(selected = subTab == 2, onClick = { subTab = 2 }, shape = SegmentedButtonDefaults.itemShape(2, 3)) {
        Text("Activity")
      }
    }

    when (subTab) {
      0 -> SectionBodyHost(approvalsState, "No pending permission or tool approvals.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { apr ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(apr.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (apr.description.isNotBlank()) Text(apr.description, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(onClick = { onRespondApproval(apr.id, true) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve")
                  }
                  OutlinedButton(onClick = { onRespondApproval(apr.id, false) }, modifier = Modifier.weight(1f)) {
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
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { t ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                  Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(t.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                  }
                }
                if (t.schedule.isNotBlank()) Text("Schedule: ${t.schedule}", style = MaterialTheme.typography.labelSmall)
                if (t.description.isNotBlank()) Text(t.description, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = { onToggleTask(t.id, "run") }) { Text("Run Now") }
                  OutlinedButton(onClick = { onToggleTask(t.id, if (t.status == "paused") "resume" else "pause") }) {
                    Text(if (t.status == "paused") "Resume" else "Pause")
                  }
                }
              }
            }
          }
        }
      }
      else -> SectionBodyHost(activityState, "No recent tool/task execution logs.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(items, key = { it.id }) { act ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(act.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (act.detail.isNotBlank()) Text(act.detail, style = MaterialTheme.typography.bodySmall)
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
  Column(modifier = Modifier.fillMaxSize()) {
    SectionHeaderBar(title = "Channels & Connectors", onRefresh = onRefresh)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
      SegmentedButton(selected = subTab == 0, onClick = { subTab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
        Text("Connectors & Skills")
      }
      SegmentedButton(selected = subTab == 1, onClick = { subTab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
        Text("Messaging Channels")
      }
    }

    if (subTab == 0) {
      SectionBodyHost(connectorsState, "No skills or OAuth connectors returned from VM.", onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { conn ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(conn.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  if (conn.description.isNotBlank()) Text(conn.description, style = MaterialTheme.typography.bodySmall)
                  Text(if (conn.connected) "Connected" else "Not connected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                val oauthTarget = conn.authUrl ?: "https://muse.ai/api/hatch/oauth/callback?connector=${conn.id}"
                OutlinedButton(onClick = { onLaunchOAuthUrl(oauthTarget) }) {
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
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items, key = { it.id }) { ch ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  text = if (ch.connected) "Connected${ch.handle?.let { " ($it)" } ?: ""}" else ch.statusText.ifBlank { "Disconnected" },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (ch.connected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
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
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Travel, Shopping & Email Hub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(
      "Launch live agent tasks straight to your Confidential VM.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Flight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Flights, Hotels & Rental Cars", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Origin city / airport") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text("Destination") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = dates, onValueChange = { dates = it }, label = { Text("Dates") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onDispatchPrompt("Search flights from $origin to $destination on dates $dates and compare best options.") },
            enabled = destination.isNotBlank(),
            modifier = Modifier.weight(1f),
          ) { Text("Flights") }
          OutlinedButton(
            onClick = { onDispatchPrompt("Find top-rated hotels in $destination for dates $dates.") },
            enabled = destination.isNotBlank(),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Hotel, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Hotels")
          }
          OutlinedButton(
            onClick = { onDispatchPrompt("Compare rental cars in $destination for dates $dates.") },
            enabled = destination.isNotBlank(),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cars")
          }
        }
      }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Text("Shopping Agent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
          value = productQuery,
          onValueChange = { productQuery = it },
          label = { Text("Product or budget query") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = { onDispatchPrompt("Research and compare top options to buy: $productQuery") },
          enabled = productQuery.isNotBlank(),
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Search Products via Muse") }
      }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Mail, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
          Text("Email Triage & Drafts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
          value = mailTask,
          onValueChange = { mailTask = it },
          label = { Text("Email instruction or draft topic") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { onDispatchPrompt("Summarize my urgent unread emails and highlight follow-ups needed.") },
            modifier = Modifier.weight(1f),
          ) { Text("Triage Inbox") }
          Button(
            onClick = { onDispatchPrompt("Help me draft and manage this email task: $mailTask") },
            enabled = mailTask.isNotBlank(),
            modifier = Modifier.weight(1f),
          ) { Text("Run Email Task") }
        }
      }
    }
  }
}

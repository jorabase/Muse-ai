package com.example.ui.workspace

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.network.hatch.HatchGatewayStateSnapshot
import com.example.network.workspace.ChannelStatusItem
import com.example.network.workspace.ConnectorItem
import com.example.network.workspace.GraphQLResponse
import com.example.network.workspace.MuseVoiceOption
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.StoredCredentialEntry
import com.example.network.workspace.TravelerProfileData
import com.example.system.MuseDeviceActions
import com.example.system.MuseDevicePermissions
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.MuseRed
import com.example.ui.theme.museColors

// ==================== 1. CONNECTORS & DETAIL (Pages 24-31) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectorsSubScreen(
  connectorsState: SectionLoadState<List<ConnectorItem>>,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onConnectUrl: (String) -> Unit,
  onManageConnector: (ConnectorItem) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableIntStateOf(0) } // 0 = Available, 1 = Connected
  var pendingConnect by remember { mutableStateOf<ConnectorItem?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(
      title = "Connectors",
      onBack = onBack,
      trailingContent = {
        Surface(
          onClick = onRefresh,
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh connectors", modifier = Modifier.size(20.dp))
          }
        }
      },
    )

    Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search connectors") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.museColors.cardWhite,
          unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
          focusedBorderColor = Color.Transparent,
          unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
      )

      Surface(shape = CircleShape, color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf("Available", "Connected").forEachIndexed { idx, label ->
            val selected = selectedFilter == idx
            Surface(
              onClick = { selectedFilter = idx },
              shape = CircleShape,
              color = if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent,
              modifier = Modifier.weight(1f),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
              }
            }
          }
        }
      }
    }

    SectionBodyHost(
      state = connectorsState,
      emptyMessage = "No connectors returned from your Confidential VM yet.",
      onRetry = onRefresh,
    ) { all ->
      val filtered = all.filter { item ->
        val matchesTab = if (selectedFilter == 1) item.connected else true
        val q = searchQuery.trim().lowercase()
        val matchesQ = q.isEmpty() || item.name.lowercase().contains(q) || item.category.lowercase().contains(q)
        matchesTab && matchesQ
      }
      if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(
            text = if (selectedFilter == 1) "No connected connectors yet." else "No connectors match \"$searchQuery\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        val grouped = filtered.groupBy { it.category.ifBlank { "Featured" } }
        LazyColumn(
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          grouped.forEach { (category, list) ->
            item(key = "cat_$category") {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = category,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
                SettingsGroupedCard {
                  list.forEachIndexed { idx, conn ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                          if (conn.connected) onManageConnector(conn) else pendingConnect = conn
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.museColors.assistantBubbleBg,
                        modifier = Modifier.size(40.dp),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(Icons.Outlined.Extension, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(20.dp))
                        }
                      }
                      Column(modifier = Modifier.weight(1f)) {
                        Text(conn.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (conn.description.isNotBlank()) {
                          Text(
                            conn.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      Surface(
                        onClick = {
                          if (conn.connected) onManageConnector(conn) else pendingConnect = conn
                        },
                        shape = CircleShape,
                        color = if (conn.connected) MaterialTheme.museColors.assistantBubbleBg else MuseBlue,
                      ) {
                        Text(
                          text = if (conn.connected) "Manage" else "Connect",
                          style = MaterialTheme.typography.labelMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = if (conn.connected) MaterialTheme.colorScheme.onSurface else Color.White,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                      }
                    }
                    if (idx < list.lastIndex) {
                      SettingsGroupDivider()
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingConnect?.let { conn ->
    ModalBottomSheet(
      onDismissRequest = { pendingConnect = null },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MaterialTheme.museColors.cardWhite,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.museColors.assistantBubbleBg, modifier = Modifier.size(64.dp)) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Extension, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(30.dp))
          }
        }
        Text("Connect ${conn.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
          text = conn.description.ifBlank { "Authorize Muse to access ${conn.name} securely through your Meta account." },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Button(
          onClick = {
            val target = conn.authUrl ?: "https://muse.ai/api/hatch/oauth/callback?connector=${conn.id}"
            pendingConnect = null
            onConnectUrl(target)
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Connect", fontWeight = FontWeight.SemiBold) }
        OutlinedButton(
          onClick = { pendingConnect = null },
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Cancel") }
        TextButton(onClick = { onManageConnector(conn); pendingConnect = null }) {
          Text("Learn more", color = MuseBlue)
        }
      }
    }
  }
}

@Composable
fun ConnectorDetailSubScreen(
  connector: ConnectorItem?,
  permissionsMap: Map<String, Map<String, String>>,
  onSetPermission: (String, String, String) -> Unit,
  onOpenOAuth: (String) -> Unit,
  onBack: () -> Unit,
) {
  val item = connector ?: ConnectorItem(id = "connector", name = "Connector")
  val perms = permissionsMap[item.id].orEmpty()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = item.name, onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.padding(18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.museColors.assistantBubbleBg, modifier = Modifier.size(52.dp)) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Outlined.Extension, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(26.dp))
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(if (item.connected) "Connected" else "Ready to connect", style = MaterialTheme.typography.bodySmall, color = MuseBlue)
          }
          OutlinedButton(
            onClick = {
              onOpenOAuth(item.authUrl ?: "https://muse.ai/api/hatch/oauth/callback?connector=${item.id}")
            },
            shape = CircleShape,
          ) { Text("Manage") }
        }
      }

      PermissionBucketCard(
        heading = "Read permissions",
        keys = listOf("Read items & metadata", "Search history & context"),
        perms = perms,
        connectorId = item.id,
        onSetPermission = onSetPermission,
      )
      PermissionBucketCard(
        heading = "Write permissions",
        keys = listOf("Create drafts & entries", "Modify existing items"),
        perms = perms,
        connectorId = item.id,
        onSetPermission = onSetPermission,
      )
      PermissionBucketCard(
        heading = "Background actions",
        keys = listOf("Run scheduled triggers"),
        perms = perms,
        connectorId = item.id,
        onSetPermission = onSetPermission,
      )
    }
  }
}

@Composable
private fun PermissionBucketCard(
  heading: String,
  keys: List<String>,
  perms: Map<String, String>,
  connectorId: String,
  onSetPermission: (String, String, String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SettingsGroupedCard {
      keys.forEachIndexed { idx, key ->
        var expanded by remember { mutableStateOf(false) }
        val current = perms[key] ?: "Ask"
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(key, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
          Box {
            Surface(shape = CircleShape, color = MaterialTheme.museColors.assistantBubbleBg) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(current, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
              }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = MaterialTheme.museColors.cardWhite) {
              listOf("Allow", "Ask", "Deny").forEach { option ->
                DropdownMenuItem(
                  text = { Text(option) },
                  onClick = {
                    expanded = false
                    onSetPermission(connectorId, key, option)
                  },
                )
              }
            }
          }
        }
        if (idx < keys.lastIndex) SettingsGroupDivider()
      }
    }
  }
}

// ==================== 2. WALLET (Batch 2 Page 13) ====================

@Composable
fun WalletSubScreen(
  lastGraphQlResponse: GraphQLResponse?,
  onProbeWallet: (String) -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Wallet", onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SettingsGroupedCard {
        SettingsRowItem(
          icon = Icons.Outlined.AccountBalanceWallet,
          title = "Preapproved purchases",
          subtitle = "Inspect DCP & IAC purchase entitlements",
          onClick = { onProbeWallet("dcp") },
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Connected wallets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          WalletAddRow("Link", onAdd = { onProbeWallet("dcp") })
          SettingsGroupDivider()
          WalletAddRow("Shop Pay", onAdd = { onProbeWallet("iac") })
        }
      }

      lastGraphQlResponse?.let { gql ->
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${gql.friendlyName} (${if (gql.ok) "OK" else "Notice"})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(gql.rawBody.take(360), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
private fun WalletAddRow(
  name: String,
  onAdd: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    Surface(onClick = onAdd, shape = CircleShape, color = MaterialTheme.museColors.assistantBubbleBg) {
      Text("Add", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
    }
  }
}

// ==================== 3. CREDENTIALS STORE & TRAVELER DETAILS (Pages 32-35) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialsStoreSubScreen(
  credentials: List<StoredCredentialEntry>,
  travelerProfile: TravelerProfileData,
  onAddCredential: (String, String, String) -> Unit,
  onDeleteCredential: (String) -> Unit,
  onOpenTravelerDetails: () -> Unit,
  onBack: () -> Unit,
) {
  var addMenuOpen by remember { mutableStateOf(false) }
  var showAddLoginSheet by remember { mutableStateOf(false) }
  val hasTravelerData = travelerProfile.firstName.isNotBlank() || travelerProfile.lastName.isNotBlank()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(
      title = "Secure credentials store",
      onBack = onBack,
      trailingContent = {
        Box {
          Surface(
            onClick = { addMenuOpen = true },
            shape = CircleShape,
            color = MaterialTheme.museColors.cardWhite,
            shadowElevation = 2.dp,
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Add, contentDescription = "Add info")
            }
          }
          DropdownMenu(
            expanded = addMenuOpen,
            onDismissRequest = { addMenuOpen = false },
            containerColor = MaterialTheme.museColors.cardWhite,
          ) {
            DropdownMenuItem(
              text = { Text("Add login") },
              leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
              onClick = { addMenuOpen = false; showAddLoginSheet = true },
            )
            DropdownMenuItem(
              text = { Text("Add traveler details") },
              leadingIcon = { Icon(Icons.Outlined.Flight, contentDescription = null) },
              onClick = { addMenuOpen = false; onOpenTravelerDetails() },
            )
          }
        }
      },
    )

    if (credentials.isEmpty() && !hasTravelerData) {
      Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(42.dp))
          Text("No info saved", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            text = "Save website logins or traveler details locally so Muse can fill forms on your command.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Button(
            onClick = { addMenuOpen = true },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
          ) { Text("Add") }
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (credentials.isNotEmpty()) {
          Text("Saved logins", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
          SettingsGroupedCard {
            credentials.forEachIndexed { idx, entry ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = MuseBlue)
                Column(modifier = Modifier.weight(1f)) {
                  Text(entry.website, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text("${entry.username} · ${entry.passwordMasked}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDeleteCredential(entry.id) }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete credential", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
              }
              if (idx < credentials.lastIndex) SettingsGroupDivider()
            }
          }
        }

        if (hasTravelerData) {
          Text("Traveler profiles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
          SettingsGroupedCard {
            SettingsRowItem(
              icon = Icons.Outlined.Flight,
              title = "${travelerProfile.firstName} ${travelerProfile.lastName}".trim(),
              subtitle = "${travelerProfile.relationship}${if (travelerProfile.knownTravelerNumber.isNotBlank()) " · KTN saved" else ""}",
              onClick = onOpenTravelerDetails,
            )
          }
        }
      }
    }
  }

  if (showAddLoginSheet) {
    var website by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    ModalBottomSheet(
      onDismissRequest = { showAddLoginSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MaterialTheme.museColors.cardWhite,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 22.dp)
          .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Outlined.Key, contentDescription = null, tint = MuseBlue)
          Text("Add password", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username or email") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text("Password") },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle visibility")
            }
          },
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = {
            onAddCredential(website, username, password)
            showAddLoginSheet = false
          },
          enabled = website.isNotBlank() && username.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Enter", fontWeight = FontWeight.SemiBold) }
        OutlinedButton(
          onClick = { showAddLoginSheet = false },
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Cancel") }
      }
    }
  }
}

@Composable
fun TravelerDetailsSubScreen(
  initialProfile: TravelerProfileData,
  onSave: (TravelerProfileData) -> Unit,
  onBack: () -> Unit,
) {
  var profile by remember(initialProfile) { mutableStateOf(initialProfile) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Traveler details", onBack = onBack)

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Who this is", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          OutlinedTextField(value = profile.relationship, onValueChange = { profile = profile.copy(relationship = it) }, label = { Text("Relationship (You, Partner, etc.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      }

      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Identification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          OutlinedTextField(value = profile.firstName, onValueChange = { profile = profile.copy(firstName = it) }, label = { Text("First name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.middleName, onValueChange = { profile = profile.copy(middleName = it) }, label = { Text("Middle name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.lastName, onValueChange = { profile = profile.copy(lastName = it) }, label = { Text("Last name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.dateOfBirth, onValueChange = { profile = profile.copy(dateOfBirth = it) }, label = { Text("Date of birth (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

          Text("Gender", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          listOf("Male (M)", "Female (F)", "Unspecified (X)").forEach { g ->
            Row(
              modifier = Modifier.fillMaxWidth().clickable { profile = profile.copy(gender = g) },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(selected = profile.gender == g, onClick = { profile = profile.copy(gender = g) })
              Text(g, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }

      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Airport security & Passport", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          OutlinedTextField(value = profile.knownTravelerNumber, onValueChange = { profile = profile.copy(knownTravelerNumber = it) }, label = { Text("Known Traveler Number (KTN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.redressNumber, onValueChange = { profile = profile.copy(redressNumber = it) }, label = { Text("Redress number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.passportNumber, onValueChange = { profile = profile.copy(passportNumber = it) }, label = { Text("Passport number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.issuingCountry, onValueChange = { profile = profile.copy(issuingCountry = it) }, label = { Text("Issuing country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.expirationDate, onValueChange = { profile = profile.copy(expirationDate = it) }, label = { Text("Expiration date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      }

      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Loyalty & Addresses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          OutlinedTextField(value = profile.loyaltyProgram, onValueChange = { profile = profile.copy(loyaltyProgram = it) }, label = { Text("Loyalty programs") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.homeAddress, onValueChange = { profile = profile.copy(homeAddress = it) }, label = { Text("Home airport / city") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profile.streetAddress, onValueChange = { profile = profile.copy(streetAddress = it) }, label = { Text("Street address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
      Button(
        onClick = { onSave(profile) },
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(50.dp),
      ) { Text("Save", fontWeight = FontWeight.SemiBold) }
    }
  }
}

// ==================== 4. PERMISSIONS & CHANNELS (Pages 36-37) ====================

@Composable
fun PermissionsSubScreen(
  connectorPolicy: String,
  webAccessPolicy: String,
  onConnectorPolicyChange: (String) -> Unit,
  onWebAccessPolicyChange: (String) -> Unit,
  onOpenConnectors: () -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Permissions", onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      PolicyRadioSection(
        heading = "Connector defaults",
        selectedKey = connectorPolicy,
        onSelect = onConnectorPolicyChange,
      )
      PolicyRadioSection(
        heading = "Web access defaults",
        selectedKey = webAccessPolicy,
        onSelect = onWebAccessPolicyChange,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Manage permissions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          SettingsRowItem(title = "Connectors", onClick = onOpenConnectors)
        }
      }
    }
  }
}

@Composable
private fun PolicyRadioSection(
  heading: String,
  selectedKey: String,
  onSelect: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SettingsGroupedCard {
      val opts = listOf("ask_some" to "Ask for some actions", "always_ask" to "Always ask")
      opts.forEachIndexed { idx, (key, label) ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(key) }
            .padding(horizontal = 18.dp, vertical = 15.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          RadioCheckCircle(selected = selectedKey == key)
        }
        if (idx < opts.lastIndex) SettingsGroupDivider()
      }
    }
  }
}

@Composable
fun MessagingChannelsSubScreen(
  channelsState: SectionLoadState<List<ChannelStatusItem>>,
  onRefresh: () -> Unit,
  onLinkInBrowser: (String) -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(
      title = "Messaging channels",
      onBack = onBack,
      trailingContent = {
        Surface(onClick = onRefresh, shape = CircleShape, color = MaterialTheme.museColors.cardWhite, shadowElevation = 2.dp, modifier = Modifier.size(44.dp)) {
          Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh channels", modifier = Modifier.size(20.dp)) }
        }
      },
    )
    SectionBodyHost(channelsState, "No messaging channel links returned yet.", onRefresh) { items ->
      LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          SettingsGroupedCard {
            items.forEachIndexed { idx, ch ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onLinkInBrowser("https://muse.ai/settings/channels") }
                  .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = MuseBlue)
                Column(modifier = Modifier.weight(1f)) {
                  Text(ch.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = if (ch.connected) "Connected${ch.handle?.let { " ($it)" } ?: ""}" else ch.statusText.ifBlank { "Not linked" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ch.connected) MuseLiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (idx < items.lastIndex) SettingsGroupDivider()
            }
          }
        }
      }
    }
  }
}

// ==================== 5. DEVICES & DETAIL (Pages 38-40) ====================

@Composable
fun DevicesSubScreen(
  gatewayState: HatchGatewayStateSnapshot,
  allowCommunityDevices: Boolean,
  onToggleCommunityDevices: (Boolean) -> Unit,
  onOpenDeviceDetail: () -> Unit,
  onReconnectVm: () -> Unit,
  onDisconnectVm: () -> Unit,
  onOpenApiInspector: () -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Devices", onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("This device", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onOpenDeviceDetail)
              .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Outlined.Devices, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
              Text(Build.MODEL, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MuseLiveGreen))
                Text("Active · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Developer mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Allow community devices", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
              Text("Allow experimental hardware nodes on VM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = allowCommunityDevices, onCheckedChange = onToggleCommunityDevices)
          }
        }
      }

      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Confidential VM Gateway", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("VM ID: ${gatewayState.vmId.ifBlank { "Pending discovery" }}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
          Text("Connection: ${gatewayState.connection} • Auth: ${gatewayState.authentication}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onReconnectVm,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
              modifier = Modifier.weight(1f).testTag("settings_reconnect_vm"),
            ) { Text("Reconnect VM") }
            OutlinedButton(
              onClick = onDisconnectVm,
              shape = CircleShape,
              modifier = Modifier.weight(1f).testTag("settings_disconnect_vm"),
            ) { Text("Disconnect") }
          }
          OutlinedButton(onClick = onOpenApiInspector, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text("Open Live API Inspector")
          }
        }
      }
    }
  }
}

@Composable
fun DeviceDetailSubScreen(
  gatewayState: HatchGatewayStateSnapshot,
  onReconnectVm: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var refreshTick by remember { mutableIntStateOf(0) }
  val specs = remember { MuseDevicePermissions.allSpecs() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshTick++
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    refreshTick++
    if (!granted) {
      MuseDeviceActions.openAppPermissionSettings(context)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = Build.MODEL, onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SettingsGroupedCard {
        DeviceInfoRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
        SettingsGroupDivider()
        DeviceInfoRow("Last seen", "Now")
        SettingsGroupDivider()
        DeviceInfoRow("OS", "Android ${Build.VERSION.RELEASE}")
        SettingsGroupDivider()
        DeviceInfoRow("Gateway cycle", "${gatewayState.connection} (#${gatewayState.connectionCycle})")
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Device permissions",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingsGroupedCard {
          specs.forEachIndexed { idx, spec ->
            val granted = remember(refreshTick, spec.id) {
              MuseDevicePermissions.isGranted(context, spec.permission)
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  val perm = spec.permission
                  if (perm != null && !granted) {
                    permissionLauncher.launch(perm)
                  } else {
                    MuseDeviceActions.openAppPermissionSettings(context)
                  }
                }
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .testTag("device_perm_${spec.id}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(spec.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  text = spec.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = if (granted) MuseLiveGreen.copy(alpha = 0.14f) else MaterialTheme.museColors.assistantBubbleBg,
                ) {
                  Text(
                    text = if (granted) "Allow" else "Never",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) MuseLiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                Icon(
                  Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (idx < specs.lastIndex) SettingsGroupDivider()
          }
        }
      }

      OutlinedButton(
        onClick = { MuseDeviceActions.openAppPermissionSettings(context) },
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
      ) { Text("System App Permissions") }

      Button(
        onClick = onReconnectVm,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Reconnect Gateway") }
    }
  }
}

@Composable
private fun DeviceInfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
  }
}

// ==================== 6. NOTIFICATIONS & APP LOCK (Pages 41, 46) ====================

@Composable
fun NotificationsSubScreen(
  allowNotifications: Boolean,
  onToggleNotifications: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    onToggleNotifications(granted)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Notifications", onBack = onBack)

    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
      SettingsGroupedCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Allow notifications", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Alerts for completed tasks and approvals", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = allowNotifications,
            onCheckedChange = { want ->
              if (want && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
              ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                onToggleNotifications(want)
              }
            },
          )
        }
      }
    }
  }
}

@Composable
fun AppLockSubScreen(
  appLockRequired: Boolean,
  onAppLockChange: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "App lock", onBack = onBack)

    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SettingsGroupedCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Require biometrics", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Protect your Muse workspace when opening the app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = appLockRequired, onCheckedChange = onAppLockChange)
        }
      }
    }
  }
}

// ==================== 7. APPEARANCE (Page 42) ====================

@Composable
fun AppearanceSubScreen(
  themeMode: String,
  chatThemeKey: String,
  avatarSizeLabel: String,
  avatarBackgroundLabel: String,
  onThemeModeChange: (String) -> Unit,
  onChatThemeChange: (String) -> Unit,
  onAvatarSizeChange: (String) -> Unit,
  onAvatarBackgroundChange: (String) -> Unit,
  onBack: () -> Unit,
) {
  var showSizePicker by remember { mutableStateOf(false) }
  var showBgPicker by remember { mutableStateOf(false) }

  val themeSwatches = remember {
    listOf(
      "default" to Color(0xFFEAE5F2),
      "blue" to Color(0xFF0064E0),
      "charcoal" to Color(0xFF23252A),
      "taupe" to Color(0xFF7B6D65),
      "sky" to Color(0xFF3E84C9),
      "lavender" to Color(0xFF7B63D6),
      "pink" to Color(0xFFC23B6C),
      "peach" to Color(0xFFD96432),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Appearance", onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Live Chat Bubble Preview Card (Page 42)
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.background,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.museColors.softDivider),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.museColors.userBubbleBg,
            ) {
              Text(
                text = "Hey, how's our plan looking today?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.museColors.userBubbleFg,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.museColors.assistantBubbleBg,
          ) {
            Text(
              text = "Everything is synced and ready when you are.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.museColors.assistantBubbleFg,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Chat theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(themeSwatches, key = { it.first }) { (key, swatchColor) ->
            val selected = chatThemeKey == key
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                  width = if (selected) 3.dp else 1.dp,
                  color = if (selected) MuseBlue else MaterialTheme.colorScheme.outlineVariant,
                  shape = CircleShape,
                )
                .clickable { onChatThemeChange(key) },
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  Icons.Rounded.Check,
                  contentDescription = "Selected $key",
                  tint = if (key == "default") MaterialTheme.colorScheme.onSurface else Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Avatar appearance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          SettingsRowItem(title = "Size", subtitle = avatarSizeLabel, onClick = { showSizePicker = true })
          SettingsGroupDivider()
          SettingsRowItem(title = "Background color", subtitle = avatarBackgroundLabel, onClick = { showBgPicker = true })
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroupedCard {
          val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
          modes.forEachIndexed { idx, (key, label) ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onThemeModeChange(key) }
                .padding(horizontal = 18.dp, vertical = 15.dp)
                .testTag("theme_chip_$key"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
              RadioCheckCircle(selected = themeMode == key)
            }
            if (idx < modes.lastIndex) SettingsGroupDivider()
          }
        }
      }
    }
  }

  if (showSizePicker) {
    OptionPickerDialog(
      title = "Avatar size",
      options = listOf("Compact", "Medium", "Large", "Extra large"),
      selected = avatarSizeLabel,
      onSelect = { onAvatarSizeChange(it); showSizePicker = false },
      onDismiss = { showSizePicker = false },
    )
  }

  if (showBgPicker) {
    OptionPickerDialog(
      title = "Avatar background",
      options = listOf("System", "Lavender", "Neutral"),
      selected = avatarBackgroundLabel,
      onSelect = { onAvatarBackgroundChange(it); showBgPicker = false },
      onDismiss = { showBgPicker = false },
    )
  }
}

@Composable
private fun OptionPickerDialog(
  title: String,
  options: List<String>,
  selected: String,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.museColors.cardWhite,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column {
        options.forEach { opt ->
          Row(
            modifier = Modifier.fillMaxWidth().clickable { onSelect(opt) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(opt, style = MaterialTheme.typography.bodyLarge)
            RadioCheckCircle(selected = opt == selected)
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

// ==================== 8. VOICE & AVATAR + VOICE PICKER (Pages 43-44) ====================

@Composable
fun VoiceAndAvatarSubScreen(
  selectedVoiceName: String,
  liveAvatarEnabled: Boolean,
  backgroundConversations: Boolean,
  onOpenVoicePicker: () -> Unit,
  onLiveAvatarChange: (Boolean) -> Unit,
  onBackgroundConversationsChange: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Voice and Avatar", onBack = onBack)

    Column(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SettingsGroupedCard {
        SettingsRowItem(
          title = "Voice",
          subtitle = selectedVoiceName,
          onClick = onOpenVoicePicker,
        )
        SettingsGroupDivider()
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Live avatar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Show animated Muse avatar during calls", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = liveAvatarEnabled, onCheckedChange = onLiveAvatarChange)
        }
        SettingsGroupDivider()
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Background conversations", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Keep voice sessions alive when minimized", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = backgroundConversations, onCheckedChange = onBackgroundConversationsChange)
        }
      }
    }
  }
}

@Composable
fun VoicePickerSubScreen(
  selectedVoiceName: String,
  onSelectVoice: (String) -> Unit,
  onPreviewVoice: (MuseVoiceOption) -> Unit,
  onBack: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var genderFilter by remember { mutableStateOf("All") }
  var accentFilter by remember { mutableStateOf("All") }
  var toneFilter by remember { mutableStateOf("All") }

  val voices = remember {
    listOf(
      MuseVoiceOption("Placid Dock", "Female", "American", "Calm", "Measured, composed, reassuring"),
      MuseVoiceOption("Aria", "Female", "American", "Warm", "Clear, crisp, natural cadence"),
      MuseVoiceOption("Helio", "Male", "British", "Crisp", "Articulate, confident, focused"),
      MuseVoiceOption("Neighborly Syrup", "Male", "American", "Warm", "Friendly, relaxed, conversational"),
      MuseVoiceOption("Soothing Ribbon", "Female", "British", "Calm", "Gentle, unhurried, serene"),
      MuseVoiceOption("Boomy Mountain", "Male", "American", "Deep", "Resonant, grounded, steady"),
      MuseVoiceOption("Engaging Plum", "Female", "Australian", "Bright", "Upbeat, expressive, energetic"),
      MuseVoiceOption("Lilting Swing", "Female", "Irish", "Warm", "Melodic, approachable, lively"),
      MuseVoiceOption("Fluid Hammock", "Male", "Australian", "Calm", "Easygoing, smooth, steady"),
      MuseVoiceOption("Bubbly Pompom", "Female", "American", "Bright", "Playful, quick, cheerful"),
    )
  }

  val filtered = voices.filter { v ->
    val q = query.trim().lowercase()
    val matchQ = q.isEmpty() || v.name.lowercase().contains(q) || v.subtitle.lowercase().contains(q)
    val matchG = genderFilter == "All" || v.gender == genderFilter
    val matchA = accentFilter == "All" || v.accent == accentFilter
    val matchT = toneFilter == "All" || v.tone == toneFilter
    matchQ && matchG && matchA && matchT
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Voice", onBack = onBack)

    Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search voices") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.museColors.cardWhite,
          unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
          focusedBorderColor = Color.Transparent,
          unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
      )

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          VoiceFilterChip("Gender: $genderFilter") {
            genderFilter = when (genderFilter) {
              "All" -> "Female"
              "Female" -> "Male"
              else -> "All"
            }
          }
        }
        item {
          VoiceFilterChip("Accent: $accentFilter") {
            accentFilter = when (accentFilter) {
              "All" -> "American"
              "American" -> "British"
              "British" -> "Australian"
              else -> "All"
            }
          }
        }
        item {
          VoiceFilterChip("Tone: $toneFilter") {
            toneFilter = when (toneFilter) {
              "All" -> "Warm"
              "Warm" -> "Calm"
              "Calm" -> "Bright"
              "Bright" -> "Crisp"
              "Crisp" -> "Deep"
              else -> "All"
            }
          }
        }
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        SettingsGroupedCard {
          filtered.forEachIndexed { idx, voice ->
            val selected = voice.name == selectedVoiceName
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectVoice(voice.name) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Image(
                painter = painterResource(R.drawable.ic_muse_avatar),
                contentDescription = voice.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(CircleShape),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(voice.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${voice.gender} · ${voice.accent} · ${voice.tone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              IconButton(onClick = { onPreviewVoice(voice) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview ${voice.name}", tint = MuseBlue)
              }
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MuseBlue)
              }
            }
            if (idx < filtered.lastIndex) SettingsGroupDivider()
          }
        }
      }
    }
  }
}

@Composable
private fun VoiceFilterChip(label: String, onClick: () -> Unit) {
  Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.museColors.cardWhite) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
      Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
    }
  }
}

// ==================== 9. DATA CONTROLS (Page 48) ====================

@Composable
fun DataControlsSubScreen(
  uiState: MuseWorkspaceUiState,
  helpImproveAi: Boolean,
  onHelpImproveChange: (Boolean) -> Unit,
  onOpenArchivedChats: () -> Unit,
  onImportMemory: (String) -> Unit,
  onResetMuse: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var showImportMemoryDialog by remember { mutableStateOf(false) }
  var showResetConfirm by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(title = "Data controls", onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SettingsGroupedCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Help improve our AI models", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("Your privacy is important to us. Control how interactions help train future updates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = helpImproveAi, onCheckedChange = onHelpImproveChange)
        }
        SettingsGroupDivider()
        SettingsRowItem(
          title = "Archived side chats",
          subtitle = "${uiState.archivedSessions.size} archived",
          onClick = onOpenArchivedChats,
        )
        SettingsGroupDivider()
        SettingsRowItem(
          title = "Import memory to Muse",
          subtitle = "Append personal notes into VM MEMORY.md",
          onClick = { showImportMemoryDialog = true },
        )
        SettingsGroupDivider()
        SettingsRowItem(
          title = "Download your agent data",
          subtitle = "Export conversations & saved credentials",
          onClick = {
            val exportSummary = buildString {
              appendLine("Muse Agent Export")
              appendLine("Sessions: ${uiState.sessions.size} active, ${uiState.archivedSessions.size} archived")
              appendLine("Saved credentials entries: ${uiState.savedCredentials.size}")
              appendLine("\n--- SOUL.md ---\n${uiState.soulContent.orEmpty()}")
              appendLine("\n--- MEMORY.md ---\n${uiState.memoryContent.orEmpty()}")
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_SUBJECT, "Muse Agent Data Export")
              putExtra(Intent.EXTRA_TEXT, exportSummary)
            }
            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Export Muse agent data")) }
          },
        )
      }

      Surface(
        onClick = { showResetConfirm = true },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Reset Muse",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MuseRed,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
        )
      }
    }
  }

  if (showImportMemoryDialog) {
    var notes by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showImportMemoryDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Import memory to Muse", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Paste memory notes for MEMORY.md") },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onImportMemory(notes.trim())
            showImportMemoryDialog = false
          },
          enabled = notes.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        ) { Text("Import") }
      },
      dismissButton = { TextButton(onClick = { showImportMemoryDialog = false }) { Text("Cancel") } },
    )
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Reset Muse?", fontWeight = FontWeight.Bold) },
      text = { Text("This deletes your active conversations and clears locally stored credentials and traveler details.") },
      confirmButton = {
        Button(
          onClick = {
            showResetConfirm = false
            onResetMuse()
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseRed, contentColor = Color.White),
        ) { Text("Reset") }
      },
      dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun RadioCheckCircle(selected: Boolean) {
  Box(
    modifier = Modifier
      .size(22.dp)
      .clip(CircleShape)
      .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
      .border(
        width = 1.6.dp,
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        shape = CircleShape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    if (selected) {
      Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(14.dp))
    }
  }
}

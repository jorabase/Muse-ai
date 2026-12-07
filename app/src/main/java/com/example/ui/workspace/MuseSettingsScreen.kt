package com.example.ui.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.network.StoredCookie
import com.example.network.workspace.InviteInfo
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.SettingsSubScreen
import com.example.ui.auth.AuthUiState
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseRed
import com.example.ui.theme.museColors

@Composable
fun MuseSettingsScreen(
  uiState: MuseWorkspaceUiState,
  authState: AuthUiState,
  workspaceViewModel: MuseWorkspaceViewModel,
  onRefreshPostLogin: () -> Unit,
  onOpenSessionInspector: () -> Unit,
  onOpenApiInspector: () -> Unit,
  onSignOut: () -> Unit,
) {
  when (uiState.settingsSubScreen) {
    SettingsSubScreen.ROOT -> {
      MuseSettingsRootScreen(
        uiState = uiState,
        authState = authState,
        workspaceViewModel = workspaceViewModel,
        onOpenSessionInspector = onOpenSessionInspector,
        onOpenApiInspector = onOpenApiInspector,
        onSignOut = onSignOut,
      )
    }
    SettingsSubScreen.CONNECTORS -> {
      ConnectorsSubScreen(
        connectorsState = uiState.connectorsState,
        onBack = { workspaceViewModel.navigateSettingsBack() },
        onRefresh = workspaceViewModel::refreshConnectorsAndChannels,
        onConnectUrl = workspaceViewModel::openCloudBrowser,
        onManageConnector = workspaceViewModel::openConnectorDetail,
      )
    }
    SettingsSubScreen.CONNECTOR_DETAIL -> {
      ConnectorDetailSubScreen(
        connector = uiState.selectedConnector,
        permissionsMap = uiState.connectorPermissionsMap,
        onSetPermission = workspaceViewModel::setConnectorPermission,
        onOpenOAuth = workspaceViewModel::openCloudBrowser,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.WALLET -> {
      WalletSubScreen(
        lastGraphQlResponse = uiState.lastGraphQlResponse,
        onProbeWallet = { workspaceViewModel.probeGraphQl(it) },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.CREDENTIALS_STORE -> {
      CredentialsStoreSubScreen(
        credentials = uiState.savedCredentials,
        travelerProfile = uiState.travelerProfile,
        onAddCredential = workspaceViewModel::addCredentialEntry,
        onDeleteCredential = workspaceViewModel::deleteCredentialEntry,
        onOpenTravelerDetails = { workspaceViewModel.openSettings(SettingsSubScreen.TRAVELER_DETAILS) },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.TRAVELER_DETAILS -> {
      TravelerDetailsSubScreen(
        initialProfile = uiState.travelerProfile,
        onSave = { profile ->
          workspaceViewModel.saveTravelerDetails(profile)
          workspaceViewModel.navigateSettingsBack()
        },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.PERMISSIONS -> {
      PermissionsSubScreen(
        connectorPolicy = uiState.connectorDefaultPolicy,
        webAccessPolicy = uiState.webAccessDefaultPolicy,
        onConnectorPolicyChange = workspaceViewModel::setConnectorDefaultPolicy,
        onWebAccessPolicyChange = workspaceViewModel::setWebAccessDefaultPolicy,
        onOpenConnectors = { workspaceViewModel.openSettings(SettingsSubScreen.CONNECTORS) },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.MESSAGING_CHANNELS -> {
      MessagingChannelsSubScreen(
        channelsState = uiState.channelsState,
        onRefresh = workspaceViewModel::refreshConnectorsAndChannels,
        onLinkInBrowser = workspaceViewModel::openCloudBrowser,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.DEVICES -> {
      DevicesSubScreen(
        gatewayState = uiState.gatewayState,
        allowCommunityDevices = uiState.allowCommunityDevices,
        onToggleCommunityDevices = workspaceViewModel::setAllowCommunityDevices,
        onOpenDeviceDetail = { workspaceViewModel.openSettings(SettingsSubScreen.DEVICE_DETAIL) },
        onReconnectVm = { workspaceViewModel.connectAndLoadInitialData(forceReconnect = true) },
        onDisconnectVm = workspaceViewModel::disconnectGateway,
        onOpenApiInspector = onOpenApiInspector,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.DEVICE_DETAIL -> {
      DeviceDetailSubScreen(
        gatewayState = uiState.gatewayState,
        onReconnectVm = { workspaceViewModel.connectAndLoadInitialData(forceReconnect = true) },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.NOTIFICATIONS -> {
      NotificationsSubScreen(
        allowNotifications = uiState.allowNotifications,
        onToggleNotifications = workspaceViewModel::setAllowNotifications,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.APPEARANCE -> {
      AppearanceSubScreen(
        themeMode = uiState.themeMode,
        chatThemeKey = uiState.chatThemeKey,
        avatarSizeLabel = uiState.avatarSizeLabel,
        avatarBackgroundLabel = uiState.avatarBackgroundLabel,
        onThemeModeChange = workspaceViewModel::setThemeMode,
        onChatThemeChange = workspaceViewModel::setChatThemeKey,
        onAvatarSizeChange = workspaceViewModel::setAvatarSizeLabel,
        onAvatarBackgroundChange = workspaceViewModel::setAvatarBackgroundLabel,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.VOICE_AVATAR -> {
      VoiceAndAvatarSubScreen(
        selectedVoiceName = uiState.selectedVoiceName,
        liveAvatarEnabled = uiState.liveAvatarEnabled,
        backgroundConversations = uiState.backgroundConversationsEnabled,
        onOpenVoicePicker = { workspaceViewModel.openSettings(SettingsSubScreen.VOICE_PICKER) },
        onLiveAvatarChange = workspaceViewModel::setLiveAvatarEnabled,
        onBackgroundConversationsChange = workspaceViewModel::setBackgroundConversations,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.VOICE_PICKER -> {
      VoicePickerSubScreen(
        selectedVoiceName = uiState.selectedVoiceName,
        onSelectVoice = workspaceViewModel::setSelectedVoiceName,
        onPreviewVoice = { voice ->
          workspaceViewModel.voiceClient.speakAssistantReply(
            "Hi! I'm ${voice.name}, your Muse voice assistant."
          )
        },
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.APP_LOCK -> {
      AppLockSubScreen(
        appLockRequired = uiState.appLockRequired,
        onAppLockChange = workspaceViewModel::setAppLockRequired,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
    SettingsSubScreen.DATA_CONTROLS -> {
      DataControlsSubScreen(
        uiState = uiState,
        helpImproveAi = uiState.helpImproveAiModels,
        onHelpImproveChange = workspaceViewModel::setHelpImproveAiModels,
        onOpenArchivedChats = {
          workspaceViewModel.refreshSessions("archived")
          workspaceViewModel.selectTab(com.example.network.workspace.WorkspaceTab.MAIN_CHAT)
        },
        onImportMemory = { imported ->
          val existing = uiState.memoryContent.orEmpty()
          val merged = if (existing.isBlank()) imported else "$existing\n\n$imported"
          workspaceViewModel.saveIdentityDoc("MEMORY.md", merged)
        },
        onResetMuse = workspaceViewModel::resetMuseData,
        onBack = { workspaceViewModel.navigateSettingsBack() },
      )
    }
  }
}

@Composable
private fun MuseSettingsRootScreen(
  uiState: MuseWorkspaceUiState,
  authState: AuthUiState,
  workspaceViewModel: MuseWorkspaceViewModel,
  onOpenSessionInspector: () -> Unit,
  onOpenApiInspector: () -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  var showUpgradeDialog by remember { mutableStateOf(false) }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showReportDialog by remember { mutableStateOf(false) }
  var showLegalDialog by remember { mutableStateOf(false) }
  var showLogoutConfirm by remember { mutableStateOf(false) }

  val accountData = (uiState.accountOverview as? SectionLoadState.Ready)?.data
  val usage = uiState.tokenUsage
  val planLabel = accountData?.planName?.ifBlank { null } ?: "Muse Account"
  val tokensUsed = usage?.tokensUsed
  val tokensLimit = usage?.tokensLimit?.takeIf { it > 0L }
  val usageFraction = if (tokensUsed != null && tokensLimit != null) {
    (tokensUsed.toFloat() / tokensLimit.toFloat()).coerceIn(0f, 1f)
  } else null
  val usagePct = usageFraction?.let { (it * 100f).toInt() }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(
      title = "Settings",
      onBack = { workspaceViewModel.navigateSettingsBack() },
      trailingContent = {
        Surface(
          onClick = { workspaceViewModel.refreshSettingsData() },
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh settings", modifier = Modifier.size(20.dp))
          }
        }
      },
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Plan & Token Usage Card (Page 21)
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(planLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (usagePct != null) {
              Text(
                text = "$usagePct%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (usageFraction != null) {
            LinearProgressIndicator(
              progress = { usageFraction },
              color = MuseBlue,
              trackColor = MaterialTheme.museColors.assistantBubbleBg,
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            )
          }
          if (usage != null && (usage.activeModel.isNotBlank() || (tokensUsed != null && tokensLimit != null))) {
            val extraLabel = if (usage.activeModel.isNotBlank()) {
              "Model · ${usage.activeModel}"
            } else {
              "Token usage"
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(extraLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (tokensUsed != null && tokensLimit != null) {
                Text(
                  text = "$tokensUsed / $tokensLimit",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          Button(
            onClick = {
              workspaceViewModel.probeGraphQl("dcp")
              showUpgradeDialog = true
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
            modifier = Modifier
              .fillMaxWidth()
              .height(46.dp),
          ) {
            Text("Upgrade", fontWeight = FontWeight.SemiBold)
          }
        }
      }

      // Group 1 (Pages 21-22)
      SettingsGroupedCard {
        SettingsRowItem(
          icon = Icons.Outlined.Apps,
          title = "Connectors",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.CONNECTORS) },
          testTag = "settings_row_connectors",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.AccountBalanceWallet,
          title = "Wallet",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.WALLET) },
          testTag = "settings_row_wallet",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Key,
          title = "Secure credentials store",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.CREDENTIALS_STORE) },
          testTag = "settings_row_credentials",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Security,
          title = "Permissions",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.PERMISSIONS) },
          testTag = "settings_row_permissions",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.ChatBubbleOutline,
          title = "Messaging channels",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.MESSAGING_CHANNELS) },
          testTag = "settings_row_channels",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Devices,
          title = "Devices",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.DEVICES) },
          testTag = "settings_row_devices",
        )
      }

      // Group 2 (Page 22)
      SettingsGroupedCard {
        SettingsRowItem(
          icon = Icons.Outlined.Notifications,
          title = "Notifications",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.NOTIFICATIONS) },
          testTag = "settings_row_notifications",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Palette,
          title = "Appearance",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.APPEARANCE) },
          testTag = "settings_row_appearance",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.GraphicEq,
          title = "Voice and Avatar",
          subtitle = uiState.selectedVoiceName,
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.VOICE_AVATAR) },
          testTag = "settings_row_voice",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Lock,
          title = "App lock",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.APP_LOCK) },
          testTag = "settings_row_app_lock",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Assistant,
          title = "Set as default assistant",
          onClick = {
            runCatching {
              context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            }.onFailure {
              runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
          },
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.AddToHomeScreen,
          title = "Add to home screen",
          onClick = {
            if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
              val shortcut = ShortcutInfoCompat.Builder(context, "muse_quick_chat")
                .setShortLabel("Muse")
                .setLongLabel("Ask Muse")
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_muse_avatar))
                .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
                .build()
              ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            } else {
              Toast.makeText(context, "Pinning shortcuts is not supported by this launcher.", Toast.LENGTH_SHORT).show()
            }
          },
        )
      }

      // Redeem Referral Code Card (Page 22)
      SettingsGroupedCard {
        SettingsRowItem(
          icon = Icons.Outlined.CardGiftcard,
          title = "Redeem referral code",
          onClick = { workspaceViewModel.openInviteSheet() },
          testTag = "settings_row_referral",
        )
      }

      // Group 3 (Pages 22-23)
      SettingsGroupedCard {
        SettingsRowItem(
          icon = Icons.Outlined.Policy,
          title = "Data controls",
          onClick = { workspaceViewModel.openSettings(SettingsSubScreen.DATA_CONTROLS) },
          testTag = "settings_row_data_controls",
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Flag,
          title = "Report an issue",
          onClick = { showReportDialog = true },
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.HelpOutline,
          title = "Help & support",
          onClick = { workspaceViewModel.openCloudBrowser("https://muse.ai/help") },
        )
        SettingsGroupDivider()
        SettingsRowItem(
          icon = Icons.Outlined.Description,
          title = "Legal info",
          onClick = { showLegalDialog = true },
        )
      }

      // Your Account section (Page 23)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Your account",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsGroupedCard {
          SettingsRowItem(
            icon = Icons.Outlined.Person,
            title = "Meta Account",
            subtitle = accountData?.fullName?.ifBlank { null }
              ?: authState.persistedSession.contactPoint.ifBlank { "Manage session & stateful sharing" },
            onClick = { showAccountSheet = true },
            testTag = "settings_row_meta_account",
          )
        }
      }

      // Log Out Card (Page 23)
      Surface(
        onClick = { showLogoutConfirm = true },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("settings_sign_out_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MuseRed, modifier = Modifier.size(21.dp))
          Text("Log out", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MuseRed)
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }

  if (showUpgradeDialog) {
    val gqlText = uiState.lastGraphQlResponse?.let {
      "${it.friendlyName}: ${it.rawBody.take(260)}"
    } ?: "Querying Meta DCP / IAC entitlement catalog…"
    AlertDialog(
      onDismissRequest = { showUpgradeDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Muse Plan & Tokens", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val summaryText = if (usagePct != null) "Current plan: $planLabel ($usagePct% used)" else "Current plan: $planLabel"
          Text(summaryText, style = MaterialTheme.typography.bodyMedium)
          Text(gqlText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { workspaceViewModel.probeGraphQl("iac") }, shape = CircleShape) {
              Text("Refresh Offers")
            }
            Button(
              onClick = {
                showUpgradeDialog = false
                workspaceViewModel.openInviteSheet()
              },
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
            ) { Text("1B Promo") }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showUpgradeDialog = false }) { Text("Close") } },
    )
  }

  if (showAccountSheet) {
    AlertDialog(
      onDismissRequest = { showAccountSheet = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Meta Account", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = accountData?.fullName?.ifBlank { authState.persistedSession.contactPoint } ?: "Signed-in Muse Account",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          if (!accountData?.email.isNullOrBlank()) {
            Text("Email: ${accountData?.email}", style = MaterialTheme.typography.bodySmall)
          }
          Text(
            text = "FRL ID: ${authState.persistedSession.frlAccountId.ifBlank { "-" }}\nABRA ID: ${authState.persistedSession.abraUserId.ifBlank { "-" }}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(color = MaterialTheme.museColors.softDivider)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Stateful Sharing", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = authState.persistedSession.statefulSharingEnabled,
              onCheckedChange = workspaceViewModel::setStatefulSharing,
              modifier = Modifier.testTag("stateful_sharing_switch"),
            )
          }
          OutlinedButton(
            onClick = {
              showAccountSheet = false
              onOpenSessionInspector()
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Session, Tokens & Cookies") }
          OutlinedButton(
            onClick = {
              showAccountSheet = false
              onOpenApiInspector()
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Http, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("API Traffic Inspector")
          }
        }
      },
      confirmButton = { TextButton(onClick = { showAccountSheet = false }) { Text("Done") } },
    )
  }

  if (showReportDialog) {
    var issueText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showReportDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Report an issue", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = issueText,
          onValueChange = { issueText = it },
          label = { Text("Describe what happened") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showReportDialog = false
            workspaceViewModel.askMuseInChat("Report an issue for diagnostics: $issueText")
          },
          enabled = issueText.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        ) { Text("Submit") }
      },
      dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } },
    )
  }

  if (showLegalDialog) {
    AlertDialog(
      onDismissRequest = { showLegalDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Legal info", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Muse Terms of Service & AI Privacy Notice apply to Confidential VM sessions and connected tools.")
          OutlinedButton(
            onClick = {
              showLegalDialog = false
              workspaceViewModel.openCloudBrowser("https://muse.ai/legal")
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Open Terms in Cloud Browser") }
        }
      },
      confirmButton = { TextButton(onClick = { showLegalDialog = false }) { Text("Close") } },
    )
  }

  if (showLogoutConfirm) {
    AlertDialog(
      onDismissRequest = { showLogoutConfirm = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Log out of Muse?", fontWeight = FontWeight.Bold) },
      text = { Text("This clears your session cookies and disconnects your Confidential VM.") },
      confirmButton = {
        Button(
          onClick = {
            showLogoutConfirm = false
            onSignOut()
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseRed, contentColor = Color.White),
        ) { Text("Log out") }
      },
      dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") } },
    )
  }
}

// ==================== SHARED SETTINGS CHROME ====================

@Composable
fun SettingsTopBar(
  title: String,
  onBack: () -> Unit,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      onClick = onBack,
      shape = CircleShape,
      color = MaterialTheme.museColors.cardWhite,
      shadowElevation = 2.dp,
      modifier = Modifier
        .size(44.dp)
        .testTag("settings_back_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(21.dp))
      }
    }
    Spacer(Modifier.width(12.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (trailingContent != null) {
      Spacer(Modifier.width(12.dp))
      trailingContent.invoke()
    } else {
      Spacer(Modifier.width(56.dp))
    }
  }
}

@Composable
fun SettingsGroupedCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.museColors.cardWhite,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column {
      content()
    }
  }
}

@Composable
fun SettingsGroupDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(start = 54.dp, end = 16.dp),
    color = MaterialTheme.museColors.softDivider,
    thickness = 0.7.dp,
  )
}

@Composable
fun SettingsRowItem(
  icon: ImageVector? = null,
  title: String,
  subtitle: String? = null,
  showChevron: Boolean = true,
  titleColor: Color = MaterialTheme.colorScheme.onSurface,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .clickable(onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 15.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = titleColor)
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (showChevron) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

// ==================== INVITE FRIENDS BOTTOM SHEET (Batch 2 Page 15) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseInviteFriendsBottomSheet(
  inviteInfo: InviteInfo?,
  onRedeemCode: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var promoCodeInput by remember { mutableStateOf("") }

  val shareCode = inviteInfo?.inviteCode?.ifBlank { null }
  val shareUrl = inviteInfo?.referralUrl?.ifBlank { null } ?: "https://muse.ai"
  val remainingText = inviteInfo?.invitesRemaining?.let { "$it invites remaining" } ?: "Invite links available"

  fun shareViaPackage(targetPkg: String?) {
    val body = if (shareCode != null) {
      "Join me on Muse! Use invite code $shareCode or open $shareUrl"
    } else {
      "Join me on Muse: $shareUrl"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, body)
      if (targetPkg != null) setPackage(targetPkg)
    }
    runCatching {
      context.startActivity(
        if (targetPkg != null) intent else Intent.createChooser(intent, "Invite friends to Muse")
      )
    }.onFailure {
      runCatching {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, body)
        }, "Invite friends to Muse"))
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.museColors.cardWhite,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 22.dp)
        .padding(bottom = 26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.img_invite_friends_characters_1796656914953),
        contentDescription = "Invite friends illustration",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxWidth()
          .height(144.dp)
          .clip(RoundedCornerShape(22.dp))
          .border(1.dp, MaterialTheme.museColors.softDivider, RoundedCornerShape(22.dp)),
      )

      Text("Invite friends", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      Text(
        text = "48 hours · 1B tokens · $remainingText",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (shareCode != null) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.museColors.assistantBubbleBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Your invite code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(shareCode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            IconButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Muse Invite Code", shareCode))
                Toast.makeText(context, "Invite code copied", Toast.LENGTH_SHORT).show()
              },
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code")
            }
          }
        }
      }

      // Horizontal Share Target Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
      ) {
        InviteShareButton("Share", Icons.Rounded.Share, MuseBlue, Color.White) { shareViaPackage(null) }
        InviteShareButton("Messages", Icons.Rounded.Sms, Color(0xFF2B6F56), Color.White) { shareViaPackage(null) }
        InviteShareButton("WhatsApp", Icons.Rounded.Forum, Color(0xFF25D366), Color.White) { shareViaPackage("com.whatsapp") }
        InviteShareButton("Messenger", Icons.Rounded.Forum, Color(0xFF0084FF), Color.White) { shareViaPackage("com.facebook.orca") }
      }

      HorizontalDivider(color = MaterialTheme.museColors.softDivider)

      Text(
        text = "Redeem a code",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = promoCodeInput,
          onValueChange = { promoCodeInput = it },
          placeholder = { Text("Enter referral or 1B promo code") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = { onRedeemCode(promoCodeInput.trim()) },
          enabled = promoCodeInput.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
          modifier = Modifier.height(50.dp),
        ) {
          Text("Redeem")
        }
      }

      inviteInfo?.redeemStatusMessage?.let { status ->
        Text(status, style = MaterialTheme.typography.bodySmall, color = MuseBlue, fontWeight = FontWeight.Medium)
      }
    }
  }
}

@Composable
private fun InviteShareButton(
  label: String,
  icon: ImageVector,
  containerColor: Color,
  iconTint: Color,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier
      .clickable(onClick = onClick)
      .padding(6.dp),
  ) {
    Surface(
      shape = CircleShape,
      color = containerColor,
      shadowElevation = 2.dp,
      modifier = Modifier.size(52.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(22.dp))
      }
    }
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
  }
}

// ==================== SESSION & COOKIES INSPECTOR SCREEN ====================

@Composable
fun MuseSessionAndCookiesScreen(
  authState: AuthUiState,
  cookies: List<StoredCookie>,
  onBack: () -> Unit,
  onRefreshPostLogin: () -> Unit,
) {
  val context = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    SettingsTopBar(
      title = "Session & Cookies",
      onBack = onBack,
      trailingContent = {
        TextButton(onClick = onRefreshPostLogin) { Text("Re-run Checks", color = MuseBlue) }
      },
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("PERSISTED CREDENTIALS", style = MaterialTheme.typography.labelSmall, color = MuseBlue, fontWeight = FontWeight.Bold)
          TokenRow("Channel", authState.transportMode.label, context)
          TokenRow("Waterfall ID", authState.persistedSession.waterfallId, context)
          TokenRow("Device ID", authState.persistedSession.deviceId, context)
          TokenRow("Node ID", authState.persistedSession.nodeId, context)
          TokenRow("FRL Account", authState.persistedSession.frlAccountId, context)
          TokenRow("ABRA User", authState.persistedSession.abraUserId, context)
          TokenRow("Native CSRF", authState.persistedSession.nativeCsrf, context)
        }
      }

      if (authState.postLoginResults.isNotEmpty()) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("POST-LOGIN PROBES", style = MaterialTheme.typography.labelSmall, color = MuseBlue, fontWeight = FontWeight.Bold)
            authState.postLoginResults.forEach { res ->
              Text(
                "${res.method} ${res.label} -> ${res.statusCode ?: "ERR"}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
              )
            }
          }
        }
      }

      Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("PERSISTENT COOKIES (${cookies.size})", style = MaterialTheme.typography.labelSmall, color = MuseBlue, fontWeight = FontWeight.Bold)
          if (cookies.isEmpty()) {
            Text("No cookies stored yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            cookies.forEach { c ->
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.museColors.softDivider)
              Text("${c.name} @ ${c.domain}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
              Text(
                text = c.value.take(120),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TokenRow(
  label: String,
  value: String,
  context: Context,
) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(modifier = Modifier.weight(1f)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value.ifBlank { "(empty)" }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
    if (value.isNotBlank()) {
      IconButton(
        onClick = {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
          cm?.setPrimaryClip(ClipData.newPlainText(label, value))
          Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
        },
        modifier = Modifier.size(32.dp),
      ) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(15.dp))
      }
    }
  }
}

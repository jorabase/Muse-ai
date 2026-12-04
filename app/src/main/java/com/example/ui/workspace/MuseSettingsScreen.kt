package com.example.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.workspace.VmConnectionPhase
import com.example.ui.AuthUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMuseExtendedColors

@Composable
fun MuseSettingsScreen(
  authState: AuthUiState,
  workspaceState: MuseWorkspaceUiState,
  onBackToChat: () -> Unit,
  onRefreshOverview: () -> Unit,
  onReconnectVm: () -> Unit,
  onOpenSessionInspector: () -> Unit,
  onOpenApiInspector: () -> Unit,
  onOpenRedeemDialog: () -> Unit,
  onCloseRedeemDialog: () -> Unit,
  onRedeemCode: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val extended = LocalMuseExtendedColors.current
  val overview = workspaceState.overview
  var showConnectors by rememberSaveable { mutableStateOf(false) }

  if (workspaceState.showRedeemDialog) {
    var codeInput by rememberSaveable { mutableStateOf("") }
    val isRedeemed = overview.inviteInfo?.hasRedeemedInviteCode == true ||
      workspaceState.redeemResult?.success == true ||
      (overview.tokenUsage?.topupBalance ?: 0L) > 0L

    AlertDialog(
      onDismissRequest = onCloseRedeemDialog,
      icon = {
        Icon(
          imageVector = Icons.Rounded.CardGiftcard,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      },
      title = {
        Text("Redeem referral code", style = MaterialTheme.typography.titleLarge)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          if (isRedeemed) {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = extended.httpSuccess.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, extended.httpSuccess.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "✓ 1 Billion Tokens Active!",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = extended.httpSuccess,
                )
                Text(
                  text = overview.tokenUsage?.topupRowValueLabel?.takeIf { it.isNotBlank() }
                    ?: "0% used (1B tokens left)",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          } else {
            Text(
              text = overview.inviteInfo?.subtitle?.ifBlank { null }
                ?: "Invite a friend and you'll both get 1 billion Muse tokens when they redeem your code in Settings within 48 hours of joining.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = codeInput,
              onValueChange = { codeInput = it.uppercase().take(12) },
              label = { Text("Referral code") },
              placeholder = { Text("e.g. 75H25G") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              enabled = !workspaceState.isRedeemingCode,
            )
            if (workspaceState.redeemResult != null && !workspaceState.redeemResult.success) {
              Text(
                text = workspaceState.redeemResult.errorMessage ?: "Redemption failed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      },
      confirmButton = {
        if (!isRedeemed) {
          Button(
            onClick = { onRedeemCode(codeInput) },
            enabled = codeInput.isNotBlank() && !workspaceState.isRedeemingCode,
          ) {
            if (workspaceState.isRedeemingCode) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(8.dp))
            }
            Text("Redeem")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = onCloseRedeemDialog) {
          Text(if (isRedeemed) "Done" else "Cancel")
        }
      }
    )
  }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconButton(onClick = onBackToChat) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back to chat")
          }
          Text(
            text = stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        IconButton(onClick = onRefreshOverview) {
          if (workspaceState.isLoadingOverview) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh settings")
          }
        }
      }

      // Plan / Wallet / Model card (real data from /wallet, /model, /identity)
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(4.dp)) {
          SettingsInfoRow(
            icon = Icons.Rounded.Person,
            title = "Muse Identity & Account",
            value =
              listOf(
                overview.agentName.ifBlank { "Muse" },
                overview.userDisplayName.ifBlank { authState.email },
                overview.userHandle,
              )
                .filter { it.isNotBlank() }
                .joinToString(" • "),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          SettingsInfoRow(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Wallet & Plan",
            value =
              listOf(overview.planName, overview.creditsDisplay)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { if (workspaceState.vmPhase == VmConnectionPhase.CONNECTED) "Loaded from /wallet" else "Connect VM to load" },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          SettingsInfoRow(
            icon = Icons.Rounded.Memory,
            title = "Active Model",
            value = overview.activeModel.ifBlank { "From /model" },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          SettingsInfoRow(
            icon = Icons.Rounded.Dns,
            title = "Personal VM & Noise Tunnel",
            value =
              buildString {
                if (overview.vmId.isNotBlank()) append(overview.vmId)
                else append("No VM connected")
                if (overview.vmHealth.isNotBlank()) append(" (${overview.vmHealth})")
              },
            trailingBadge = workspaceState.vmPhase.name,
            badgeColor =
              if (workspaceState.vmPhase == VmConnectionPhase.CONNECTED) extended.httpSuccess
              else MaterialTheme.colorScheme.primary,
            onClick = onReconnectVm,
          )
        }
      }

      // Connectors & Messaging Channels card
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(4.dp)) {
          SettingsInfoRow(
            icon = Icons.Rounded.Extension,
            title = "Connectors (${overview.connectors.size})",
            value =
              "${overview.connectors.count { it.state == "connected" }} connected • Tap to inspect",
            onClick = { showConnectors = !showConnectors },
          )
          AnimatedVisibility(visible = showConnectors) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (overview.connectors.isEmpty()) {
                Text(
                  text = "No connectors loaded yet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                overview.connectors.take(40).forEach { c ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = c.name,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.weight(1f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = if (c.needsReauth) "reauth" else c.state,
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFontFamily,
                      color =
                        if (c.state == "connected" && !c.needsReauth) extended.httpSuccess
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          SettingsInfoRow(
            icon = Icons.Rounded.Forum,
            title = "Messaging channels (${overview.channels.size})",
            value =
              if (overview.channels.isEmpty()) "Checked via GET /channels/status"
              else overview.channels.joinToString(", ") { "${it.name}: ${if (it.connected) "linked" else "off"}" },
          )
        }
      }

      // Session, Cookies & API Diagnostics card
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(4.dp)) {
          SettingsInfoRow(
            icon = Icons.Rounded.VerifiedUser,
            title = stringResource(R.string.tab_session_inspector),
            value = "FRL Account ID, Cookies & Post-Login Pipeline",
            onClick = onOpenSessionInspector,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          SettingsInfoRow(
            icon = Icons.Rounded.Http,
            title = stringResource(R.string.nav_inspector),
            value = "Real HTTPS & Noise RPC request/response logs",
            onClick = onOpenApiInspector,
          )
        }
      }

      // Redeem referral code card
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(4.dp)) {
          val isRedeemed = overview.inviteInfo?.hasRedeemedInviteCode == true ||
            (overview.tokenUsage?.topupBalance ?: 0L) > 0L
          SettingsInfoRow(
            icon = Icons.Rounded.CardGiftcard,
            title = "Redeem referral code",
            value =
              if (isRedeemed) {
                overview.tokenUsage?.topupRowValueLabel?.takeIf { it.isNotBlank() }
                  ?: "1 Billion tokens active"
              } else {
                "Redeem code for 1B tokens"
              },
            trailingBadge = if (isRedeemed) "1B active" else "Get 1B",
            badgeColor = if (isRedeemed) extended.httpSuccess else MaterialTheme.colorScheme.primary,
            onClick = onOpenRedeemDialog,
          )
        }
      }

      OutlinedButton(
        onClick = onSignOut,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Logout,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Log out", fontWeight = FontWeight.SemiBold)
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
private fun SettingsInfoRow(
  icon: ImageVector,
  title: String,
  value: String,
  trailingBadge: String? = null,
  badgeColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
  onClick: (() -> Unit)? = null,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(20.dp),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (value.isNotBlank()) {
        Text(
          text = value,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!trailingBadge.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = badgeColor.copy(alpha = 0.16f),
      ) {
        Text(
          text = trailingBadge,
          style = MaterialTheme.typography.labelSmall,
          color = badgeColor,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    } else if (onClick != null) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

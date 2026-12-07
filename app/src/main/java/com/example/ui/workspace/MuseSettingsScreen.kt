package com.example.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.network.StoredCookie
import com.example.network.workspace.SectionLoadState
import com.example.ui.auth.AuthUiState

@Composable
fun MuseSettingsScreen(
  uiState: MuseWorkspaceUiState,
  authState: AuthUiState,
  onThemeChange: (String) -> Unit,
  onReconnectGateway: () -> Unit,
  onDisconnectGateway: () -> Unit,
  onRefreshAccount: () -> Unit,
  onRedeemInvite: (String) -> Unit,
  onToggleStatefulSharing: (Boolean) -> Unit,
  onProbeGraphQl: (String) -> Unit,
  onRefreshPostLogin: () -> Unit,
  onSignOut: () -> Unit,
) {
  var inviteCodeInput by remember { mutableStateOf("") }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("Settings & VM Telemetry", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      IconButton(onClick = onRefreshAccount) {
        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh settings")
      }
    }

    // Account Card
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("ACCOUNT IDENTITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        when (val acc = uiState.accountOverview) {
          is SectionLoadState.Ready -> {
            val d = acc.data
            Text(d.fullName.ifBlank { d.username.ifBlank { authState.persistedSession.contactPoint.ifBlank { "Muse User" } } }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (d.email.isNotBlank()) Text("Email: ${d.email}", style = MaterialTheme.typography.bodySmall)
            if (d.phone.isNotBlank()) Text("Phone: ${d.phone}", style = MaterialTheme.typography.bodySmall)
            if (d.planName.isNotBlank()) Text("Plan: ${d.planName} ${d.creditsDisplay}", style = MaterialTheme.typography.bodySmall)
          }
          is SectionLoadState.Error -> {
            Text(authState.persistedSession.contactPoint.ifBlank { "Signed-in Muse Account" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Account endpoint notice: ${acc.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          else -> {
            Text(authState.persistedSession.contactPoint.ifBlank { "Loading account profile…" }, style = MaterialTheme.typography.bodyMedium)
          }
        }
        Text("FRL ID: ${authState.persistedSession.frlAccountId.ifBlank { "-" }} • ABRA ID: ${authState.persistedSession.abraUserId.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
      }
    }

    // Appearance / Theme Switcher
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("system" to "System", "dark" to "Dark", "light" to "Light").forEach { (key, label) ->
            FilterChip(
              selected = uiState.themeMode == key,
              onClick = { onThemeChange(key) },
              label = { Text(label) },
              modifier = Modifier.testTag("theme_chip_$key"),
            )
          }
        }
      }
    }

    // Gateway & CVM Controls
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("CONFIDENTIAL VM GATEWAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text("VM ID: ${uiState.gatewayState.vmId.ifBlank { authState.persistedSession.activeVmId.ifBlank { "Pending discovery" } }}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        Text("Connection: ${uiState.gatewayState.connection}", style = MaterialTheme.typography.bodySmall)
        Text("CVM Auth: ${uiState.gatewayState.authentication} • Cycles: ${uiState.gatewayState.connectionCycle}", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onReconnectGateway, modifier = Modifier.weight(1f).testTag("settings_reconnect_vm")) {
            Text("Reconnect VM")
          }
          OutlinedButton(onClick = onDisconnectGateway, modifier = Modifier.weight(1f).testTag("settings_disconnect_vm")) {
            Text("Disconnect")
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Stateful Sharing", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = authState.persistedSession.statefulSharingEnabled,
            onCheckedChange = onToggleStatefulSharing,
            modifier = Modifier.testTag("stateful_sharing_switch"),
          )
        }
      }
    }

    // Token Usage & Context Window
    uiState.tokenUsage?.let { usage ->
      Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("TOKEN USAGE & MODELS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          if (usage.activeModel.isNotBlank()) Text("Active Model: ${usage.activeModel}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
          if (usage.tokensUsed != null && usage.tokensLimit != null && usage.tokensLimit > 0) {
            Text("${usage.tokensUsed} / ${usage.tokensLimit} tokens", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { (usage.tokensUsed.toFloat() / usage.tokensLimit.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
          }
          if (usage.availableModels.isNotEmpty()) {
            Text("Models: ${usage.availableModels.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    // 1B Token Invite Redeem
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("FEATURE INVITES & 1B TOKEN REDEEM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        uiState.inviteInfo?.invitesRemaining?.let {
          Text("Invites remaining: $it", style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = inviteCodeInput,
            onValueChange = { inviteCodeInput = it },
            label = { Text("Invite / promo code") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(onClick = { onRedeemInvite(inviteCodeInput) }, enabled = inviteCodeInput.isNotBlank()) {
            Text("Redeem")
          }
        }
        uiState.inviteInfo?.redeemStatusMessage?.let { msg ->
          Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
      }
    }

    // Persisted GraphQL Diagnostics
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PERSISTED GRAPHQL QUERIES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { onProbeGraphQl("dcp") }, modifier = Modifier.weight(1f)) { Text("DCP Info") }
          OutlinedButton(onClick = { onProbeGraphQl("iac") }, modifier = Modifier.weight(1f)) { Text("IAC Info") }
          OutlinedButton(onClick = { onProbeGraphQl("place") }, modifier = Modifier.weight(1f)) { Text("Place") }
        }
        uiState.lastGraphQlResponse?.let { gql ->
          Text(
            text = "${gql.friendlyName} (${gql.docId}) -> ok=${gql.ok}\n${gql.rawBody.take(400)}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
          )
        }
      }
    }

    Button(
      onClick = onSignOut,
      colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button"),
    ) {
      Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
      Spacer(Modifier.width(8.dp))
      Text("Sign Out & Clear Session")
    }
  }
}

@Composable
fun MuseSessionAndCookiesScreen(
  authState: AuthUiState,
  cookies: List<StoredCookie>,
  onRefreshPostLogin: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("Session, Tokens & Cookies", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      OutlinedButton(onClick = onRefreshPostLogin) { Text("Re-run Checks") }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("PERSISTED CREDENTIALS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        TokenRow("Channel", authState.transportMode.label, clipboard)
        TokenRow("Waterfall ID", authState.persistedSession.waterfallId, clipboard)
        TokenRow("Device ID", authState.persistedSession.deviceId, clipboard)
        TokenRow("Node ID", authState.persistedSession.nodeId, clipboard)
        TokenRow("FRL Account", authState.persistedSession.frlAccountId, clipboard)
        TokenRow("ABRA User", authState.persistedSession.abraUserId, clipboard)
        TokenRow("Native CSRF", authState.persistedSession.nativeCsrf, clipboard)
      }
    }

    if (authState.postLoginResults.isNotEmpty()) {
      Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("POST-LOGIN PROBES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("PERSISTENT COOKIES (${cookies.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        if (cookies.isEmpty()) {
          Text("No cookies stored yet.", style = MaterialTheme.typography.bodySmall)
        } else {
          cookies.forEach { c ->
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("${c.name} @ ${c.domain}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(c.value.take(120), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
  clipboard: androidx.compose.ui.platform.ClipboardManager,
) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(modifier = Modifier.weight(1f)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value.ifBlank { "(empty)" }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
    if (value.isNotBlank()) {
      IconButton(onClick = { clipboard.setText(AnnotatedString(value)) }, modifier = Modifier.size(32.dp)) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(15.dp))
      }
    }
  }
}

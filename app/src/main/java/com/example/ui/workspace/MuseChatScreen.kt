package com.example.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.workspace.ChatMessageItem
import com.example.network.workspace.VmConnectionPhase
import com.example.ui.theme.LocalMuseExtendedColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuseChatScreen(
  uiState: MuseWorkspaceUiState,
  onComposerChange: (String) -> Unit,
  onSendMessage: (String?) -> Unit,
  onNewChatClick: () -> Unit,
  onReconnectVm: () -> Unit,
  onOpenInspector: () -> Unit,
  onDismissError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(uiState.messages.size, uiState.streamingReplyText, uiState.isSendingMessage) {
    val totalCount = uiState.messages.size + (if (uiState.isSendingMessage) 1 else 0)
    if (totalCount > 0) {
      listState.animateScrollToItem(totalCount - 1)
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Error / connection status banner
    if (uiState.vmPhase != VmConnectionPhase.CONNECTED || !uiState.workspaceError.isNullOrBlank()) {
      VmStatusBanner(
        uiState = uiState,
        onReconnect = onReconnectVm,
        onOpenInspector = onOpenInspector,
        onDismissError = onDismissError,
      )
    }

    // Message transcript
    Box(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      if (uiState.isLoadingHistory && uiState.messages.isEmpty()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CircularProgressIndicator()
          Text(
            text = "Loading ${uiState.activeSessionTitle}…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else if (uiState.messages.isEmpty() && !uiState.isSendingMessage) {
        Column(
          modifier = Modifier.padding(28.dp).widthIn(max = 440.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text =
              if (uiState.activeSessionId == null) {
                "Start talking with ${uiState.overview.agentName.ifBlank { "Muse" }}"
              } else {
                uiState.activeSessionTitle
              },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (uiState.vmPhase == VmConnectionPhase.CONNECTED) {
                "Connected directly to your personal Muse VM over Noise XX. Send any message below."
              } else {
                "Waiting for personal VM connection (requires active US/CA session)."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize().testTag("chat_message_list"),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          items(uiState.messages, key = { it.id }) { msg ->
            ChatMessageRow(
              msg = msg,
              onQuickReply = { optionText -> onSendMessage(optionText) },
            )
          }
          if (uiState.isSendingMessage) {
            item(key = "streaming_bubble") {
              StreamingAssistantRow(
                activityText = uiState.agentActivityText,
                partialText = uiState.streamingReplyText,
              )
            }
          }
        }
      }
    }

    // Bottom Composer matching Muse app screenshot: (+) [ Message ] (Send)
    Surface(
      color = MaterialTheme.colorScheme.background,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(46.dp),
        ) {
          IconButton(
            onClick = onNewChatClick,
            modifier = Modifier.testTag("composer_new_chat_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.cd_new_chat),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (uiState.composerText.isEmpty()) {
              Text(
                text = stringResource(R.string.chat_composer_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            BasicTextField(
              value = uiState.composerText,
              onValueChange = onComposerChange,
              maxLines = 5,
              textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
              ),
              cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().testTag("chat_composer_input"),
            )
          }
        }

        val canSend =
          uiState.composerText.isNotBlank() &&
            !uiState.isSendingMessage &&
            uiState.vmPhase == VmConnectionPhase.CONNECTED

        Surface(
          shape = CircleShape,
          color =
            if (canSend) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(46.dp),
        ) {
          IconButton(
            onClick = { onSendMessage(null) },
            enabled = canSend,
            modifier = Modifier.testTag("chat_send_button"),
          ) {
            if (uiState.isSendingMessage) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.cd_send_message),
                tint =
                  if (canSend) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageRow(
  msg: ChatMessageItem,
  onQuickReply: (String) -> Unit,
) {
  if (msg.isUser) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      Surface(
        shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.widthIn(max = 310.dp),
      ) {
        SelectionContainer {
          Text(
            text = msg.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }
    }
  } else {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!msg.presentationKind.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        ) {
          Text(
            text = msg.presentationKind.replace("_", " ").uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }
      if (msg.text.isNotBlank()) {
        SelectionContainer {
          Text(
            text = msg.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
          )
        }
      }
      if (msg.quickReplies.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          msg.quickReplies.forEach { opt ->
            AssistChip(
              onClick = { onQuickReply(opt.text) },
              label = { Text(opt.text, style = MaterialTheme.typography.bodySmall) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StreamingAssistantRow(
  activityText: String,
  partialText: String,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
      Text(
        text = activityText.ifBlank { "Muse is thinking…" },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    if (partialText.isNotBlank()) {
      Text(
        text = partialText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
  }
}

@Composable
private fun VmStatusBanner(
  uiState: MuseWorkspaceUiState,
  onReconnect: () -> Unit,
  onOpenInspector: () -> Unit,
  onDismissError: () -> Unit,
) {
  val extended = LocalMuseExtendedColors.current
  val isError = uiState.vmPhase == VmConnectionPhase.ERROR || !uiState.workspaceError.isNullOrBlank()
  val accent =
    when (uiState.vmPhase) {
      VmConnectionPhase.GEO_GATED -> extended.httpRedirect
      VmConnectionPhase.CONNECTING, VmConnectionPhase.WAKING -> MaterialTheme.colorScheme.primary
      else -> if (isError) extended.httpError else MaterialTheme.colorScheme.primary
    }

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (uiState.vmPhase == VmConnectionPhase.CONNECTING || uiState.vmPhase == VmConnectionPhase.WAKING) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
        } else {
          Icon(
            imageVector = Icons.Rounded.CloudOff,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
        }
        Text(
          text = uiState.workspaceError ?: uiState.vmStatusMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (uiState.vmPhase != VmConnectionPhase.CONNECTING && uiState.vmPhase != VmConnectionPhase.WAKING) {
          Button(
            onClick = onReconnect,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reconnect VM", style = MaterialTheme.typography.labelMedium)
          }
        }
        OutlinedButton(
          onClick = onOpenInspector,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Text("API Inspector", style = MaterialTheme.typography.labelMedium)
        }
        if (!uiState.workspaceError.isNullOrBlank()) {
          TextButton(onClick = onDismissError) {
            Text("Dismiss", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }
  }
}

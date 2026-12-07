package com.example.ui.workspace

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.example.R
import com.example.network.workspace.ChatMediaAttachment
import com.example.network.workspace.ChatMessageItem
import com.example.network.workspace.ChatRole
import com.example.ui.theme.LocalMuseExtendedColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuseChatScreen(
  uiState: MuseWorkspaceUiState,
  onComposerChange: (String) -> Unit,
  onSend: (String?) -> Unit,
  onPickPhotoUri: (android.net.Uri) -> Unit,
  onRemovePendingPhoto: (android.net.Uri) -> Unit,
  onDeleteMessage: (String) -> Unit,
  onStartVoiceCall: () -> Unit,
  onReconnectGateway: () -> Unit,
  onDismissError: () -> Unit,
) {
  val listState = rememberLazyListState()
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  var lightboxAttachment by remember { mutableStateOf<ChatMediaAttachment?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) onPickPhotoUri(uri)
  }

  LaunchedEffect(uiState.activeMessages.size, uiState.streamingPartialText, uiState.streamingMedia.size) {
    val total = uiState.activeMessages.size + if (uiState.isSending) 1 else 0
    if (total > 0) {
      runCatching { listState.animateScrollToItem(total - 1) }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    if (!uiState.workspaceError.isNullOrBlank()) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = uiState.workspaceError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onReconnectGateway) { Text("Reconnect") }
          IconButton(onClick = onDismissError, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      if (uiState.isLoadingMessages && uiState.activeMessages.isEmpty()) {
        CircularProgressIndicator()
      } else if (uiState.activeMessages.isEmpty() && !uiState.isSending) {
        Column(
          modifier = Modifier.widthIn(max = 540.dp).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Image(
            painter = painterResource(R.drawable.ic_muse_avatar),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(72.dp).clip(CircleShape),
          )
          Text(
            text = "How can Muse help you today?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Encrypted Confidential VM is ready for chat, image generation, browsing tasks, and voice.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              "Generate an image of a futuristic observatory at dusk",
              "Summarize my recent tasks & goals",
              "Help me plan a weekend trip",
            ).forEach { starter ->
              AssistChip(
                onClick = { onSend(starter) },
                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(starter, maxLines = 1) },
              )
            }
          }
        }
      } else {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
        ) {
          items(uiState.activeMessages, key = { it.id }) { msg ->
            ChatMessageBubble(
              message = msg,
              onAttachmentClick = { lightboxAttachment = it },
              onQuickReplyClick = { onSend(it) },
              onCopyClick = { clipboard.setText(AnnotatedString(msg.text)) },
              onShareClick = {
                val shareBody = msg.shareUrl ?: msg.text
                val intent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, shareBody)
                }
                context.startActivity(Intent.createChooser(intent, "Share Muse response"))
              },
              onDeleteClick = { onDeleteMessage(msg.id) },
            )
          }

          if (uiState.isSending) {
            item(key = "streaming_bubble") {
              ChatMessageBubble(
                message = ChatMessageItem(
                  id = "streaming_now",
                  role = ChatRole.ASSISTANT,
                  text = uiState.streamingPartialText.ifBlank { "Thinking…" },
                  attachments = uiState.streamingMedia,
                  isStreaming = true,
                ),
                onAttachmentClick = { lightboxAttachment = it },
                onQuickReplyClick = {},
                onCopyClick = {},
                onShareClick = {},
                onDeleteClick = {},
              )
            }
          }
        }
      }
    }

    // Pending Photo Picker attachments strip
    if (uiState.pendingPhotos.isNotEmpty()) {
      LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(uiState.pendingPhotos, key = { it.uri.toString() }) { photo ->
          Box(modifier = Modifier.size(72.dp)) {
            SubcomposeAsyncImage(
              model = photo.uri,
              contentDescription = photo.displayName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small),
            )
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(22.dp)
                .clickable { onRemovePendingPhoto(photo.uri) },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove photo", modifier = Modifier.size(14.dp))
              }
            }
          }
        }
      }
    }

    // Bottom Composer
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          onClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          modifier = Modifier.size(48.dp).testTag("attach_photo_button"),
        ) {
          Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = stringResource(R.string.cd_attach_photo))
        }

        OutlinedTextField(
          value = uiState.composerText,
          onValueChange = onComposerChange,
          placeholder = { Text(stringResource(R.string.chat_composer_placeholder)) },
          maxLines = 5,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.weight(1f).testTag("chat_composer_input"),
        )

        IconButton(
          onClick = onStartVoiceCall,
          modifier = Modifier.size(48.dp).testTag("composer_voice_button"),
        ) {
          Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.cd_voice_call))
        }

        FilledIconButton(
          onClick = { onSend(null) },
          enabled = !uiState.isSending && (uiState.composerText.isNotBlank() || uiState.pendingPhotos.isNotEmpty()),
          modifier = Modifier.size(48.dp).testTag("send_message_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.cd_send_message))
        }
      }
    }
  }

  lightboxAttachment?.let { media ->
    ImageLightboxDialog(
      attachment = media,
      onDismiss = { lightboxAttachment = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageBubble(
  message: ChatMessageItem,
  onAttachmentClick: (ChatMediaAttachment) -> Unit,
  onQuickReplyClick: (String) -> Unit,
  onCopyClick: () -> Unit,
  onShareClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val extended = LocalMuseExtendedColors.current
  val isUser = message.role == ChatRole.USER

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
  ) {
    Surface(
      shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isUser) 20.dp else 6.dp,
        bottomEnd = if (isUser) 6.dp else 20.dp,
      ),
      color = when {
        message.isError -> MaterialTheme.colorScheme.errorContainer
        isUser -> extended.userBubbleBg
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
      },
      modifier = Modifier.widthIn(max = 580.dp),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (message.attachments.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            message.attachments.forEach { att ->
              GeneratedMediaCard(
                attachment = att,
                onClick = { onAttachmentClick(att) },
              )
            }
          }
        }

        if (message.text.isNotBlank()) {
          SelectionContainer {
            Text(
              text = message.text,
              style = MaterialTheme.typography.bodyLarge,
              color = when {
                message.isError -> MaterialTheme.colorScheme.onErrorContainer
                isUser -> extended.userBubbleFg
                else -> MaterialTheme.colorScheme.onSurface
              },
            )
          }
        }

        if (message.isStreaming) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            Text("Generating response…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    if (!isUser && !message.isStreaming) {
      Row(
        modifier = Modifier.padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconButton(onClick = onCopyClick, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy message", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onShareClick, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Rounded.Share, contentDescription = "Share message", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!message.isError) {
          IconButton(onClick = onDeleteClick, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete message", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    if (message.quickReplies.isNotEmpty()) {
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        message.quickReplies.forEach { reply ->
          Surface(
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.clickable { onQuickReplyClick(reply) },
          ) {
            Text(
              text = reply,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GeneratedMediaCard(
  attachment: ChatMediaAttachment,
  onClick: () -> Unit,
) {
  var reloadKey by remember { mutableStateOf(0) }
  val context = LocalContext.current

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 160.dp, max = 320.dp)
      .clip(MaterialTheme.shapes.medium)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
      .background(MaterialTheme.colorScheme.surfaceContainerLowest)
      .clickable(onClick = onClick)
      .testTag("chat_media_${attachment.id}"),
    contentAlignment = Alignment.Center,
  ) {
    SubcomposeAsyncImage(
      model = ImageRequest.Builder(context)
        .data(attachment.url)
        .setParameter("retry", reloadKey, memoryCacheKey = null)
        .crossfade(true)
        .build(),
      contentDescription = attachment.title ?: "Muse generated image",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    ) {
      when (val st = painter.state) {
        is AsyncImagePainter.State.Loading -> {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            Text("Loading image…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        is AsyncImagePainter.State.Error -> {
          Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(
              text = "Image failed: ${st.result.throwable.message ?: "unknown"}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { reloadKey++ }) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Retry")
            }
          }
        }
        else -> {
          SubcomposeAsyncImageContent()
        }
      }
    }
  }
}

@Composable
private fun ImageLightboxDialog(
  attachment: ChatMediaAttachment,
  onDismiss: () -> Unit,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  val clipboard = LocalClipboardManager.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackHandler(onBack = onDismiss)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.94f)),
    ) {
      SubcomposeAsyncImage(
        model = attachment.url,
        contentDescription = attachment.title ?: "Full screen generated image",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
              scale = (scale * zoom).coerceIn(1f, 5f)
              offset = if (scale == 1f) Offset.Zero else offset + pan
            }
          }
          .graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offset.x,
            translationY = offset.y,
          ),
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.TopCenter)
          .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = attachment.title ?: "Generated Image",
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { clipboard.setText(AnnotatedString(attachment.url)) }) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy image URL", tint = Color.White)
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close lightbox", tint = Color.White)
        }
      }
    }
  }
}

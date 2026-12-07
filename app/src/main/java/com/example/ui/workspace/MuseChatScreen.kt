package com.example.ui.workspace

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.network.workspace.ChatMediaAttachment
import com.example.network.workspace.ChatMessageItem
import com.example.network.workspace.ChatRole
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.MuseRed
import com.example.ui.theme.museColors
import java.io.ByteArrayOutputStream
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuseChatScreen(
  uiState: MuseWorkspaceUiState,
  onComposerChange: (String) -> Unit,
  onSend: (String?) -> Unit,
  onStopSending: () -> Unit,
  onPickPhotoUri: (android.net.Uri) -> Unit,
  onCapturedBitmap: (android.graphics.Bitmap) -> Unit,
  onRemovePendingPhoto: (android.net.Uri) -> Unit,
  onDeleteMessage: (String) -> Unit,
  onOpenCloudBrowser: (String) -> Unit,
  onStartVoiceCall: () -> Unit,
  onReconnectGateway: () -> Unit,
  onDismissError: () -> Unit,
) {
  val listState = rememberLazyListState()
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var lightboxItem by remember { mutableStateOf<Pair<ChatMediaAttachment, String>?>(null) }
  var attachMenuExpanded by remember { mutableStateOf(false) }
  var isRecordingBarActive by remember { mutableStateOf(false) }
  var recordSeconds by remember { mutableIntStateOf(0) }

  // Launchers (zero broad storage permissions — Android Photo Picker, OpenDocument, TakePicturePreview)
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) onPickPhotoUri(uri)
  }

  val videoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) onPickPhotoUri(uri)
  }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) onPickPhotoUri(uri)
  }

  val cameraPreviewLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicturePreview(),
  ) { bitmap ->
    if (bitmap != null) onCapturedBitmap(bitmap)
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) cameraPreviewLauncher.launch(null)
  }

  val audioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      recordSeconds = 0
      isRecordingBarActive = true
    }
  }

  LaunchedEffect(isRecordingBarActive) {
    if (isRecordingBarActive) {
      while (isRecordingBarActive) {
        delay(1000L)
        recordSeconds++
      }
    }
  }

  LaunchedEffect(uiState.activeMessages.size, uiState.streamingPartialText, uiState.streamingMedia.size) {
    val total = uiState.activeMessages.size + if (uiState.isSending) 1 else 0
    if (total > 0) {
      runCatching { listState.animateScrollToItem(total - 1) }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    if (!uiState.workspaceError.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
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

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      if (uiState.isLoadingMessages && uiState.activeMessages.isEmpty()) {
        CircularProgressIndicator(color = MuseBlue)
      } else if (uiState.activeMessages.isEmpty() && !uiState.isSending) {
        Column(
          modifier = Modifier
            .widthIn(max = 460.dp)
            .padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Box(
              modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(
                  Brush.radialGradient(
                    colors = listOf(MuseBlue.copy(alpha = 0.22f), Color.Transparent),
                  ),
                ),
            )
            Image(
              painter = painterResource(R.drawable.ic_muse_avatar),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(78.dp)
                .clip(CircleShape)
                .border(2.dp, MaterialTheme.museColors.cardWhite, CircleShape),
            )
          }
          Text(
            text = "How can Muse help today?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Send a message, share a photo, or start a live voice conversation.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize(),
        ) {
          itemsIndexed(uiState.activeMessages, key = { _, msg -> msg.id }) { index, msg ->
            val prev = uiState.activeMessages.getOrNull(index - 1)
            val showTimestampHeader = prev == null || (msg.timestampMs - prev.timestampMs) > 5 * 60_000L
            if (showTimestampHeader) {
              val headerLabel = remember(msg.timestampMs) {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(msg.timestampMs))
              }
              Text(
                text = headerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp),
              )
            }
            ChatMessageBubble(
              message = msg,
              onAttachmentClick = { att -> lightboxItem = att to msg.id },
              onOpenBrowserUrl = onOpenCloudBrowser,
              onQuickReplyClick = { onSend(it) },
              onReplyClick = {
                val snippet = msg.text.trim().take(80)
                if (snippet.isNotEmpty()) {
                  onComposerChange("\"$snippet\"\n")
                }
              },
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
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StreamingStatusPill(
                  lastUserText = uiState.activeMessages.lastOrNull { it.role == ChatRole.USER }?.text.orEmpty(),
                  hasMedia = uiState.streamingMedia.isNotEmpty(),
                )
                ChatMessageBubble(
                  message = ChatMessageItem(
                    id = "streaming_now",
                    role = ChatRole.ASSISTANT,
                    text = uiState.streamingPartialText,
                    attachments = uiState.streamingMedia,
                    isStreaming = true,
                  ),
                  onAttachmentClick = { att -> lightboxItem = att to "streaming_now" },
                  onOpenBrowserUrl = onOpenCloudBrowser,
                  onQuickReplyClick = {},
                  onReplyClick = {},
                  onCopyClick = {},
                  onShareClick = {},
                  onDeleteClick = {},
                )
              }
            }
          }
        }
      }

      // Floating 4-row Attachment Picker Card (Page 20: Camera, Photos, Videos, Files)
      androidx.compose.animation.AnimatedVisibility(
        visible = attachMenuExpanded,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 14.dp, bottom = 8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 6.dp,
          modifier = Modifier.width(210.dp),
        ) {
          Column(modifier = Modifier.padding(vertical = 6.dp)) {
            AttachmentMenuRow(
              icon = Icons.Outlined.CameraAlt,
              label = "Camera",
              onClick = {
                attachMenuExpanded = false
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                  PackageManager.PERMISSION_GRANTED
                if (granted) cameraPreviewLauncher.launch(null)
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
              },
            )
            HorizontalDivider(color = MaterialTheme.museColors.softDivider, modifier = Modifier.padding(horizontal = 12.dp))
            AttachmentMenuRow(
              icon = Icons.Outlined.Image,
              label = "Photos",
              onClick = {
                attachMenuExpanded = false
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
            )
            HorizontalDivider(color = MaterialTheme.museColors.softDivider, modifier = Modifier.padding(horizontal = 12.dp))
            AttachmentMenuRow(
              icon = Icons.Outlined.PlayCircle,
              label = "Videos",
              onClick = {
                attachMenuExpanded = false
                videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
              },
            )
            HorizontalDivider(color = MaterialTheme.museColors.softDivider, modifier = Modifier.padding(horizontal = 12.dp))
            AttachmentMenuRow(
              icon = Icons.Outlined.AttachFile,
              label = "Files",
              onClick = {
                attachMenuExpanded = false
                filePickerLauncher.launch(arrayOf("*/*"))
              },
            )
          }
        }
      }
    }

    // Pending Photo / File strip
    if (uiState.pendingPhotos.isNotEmpty()) {
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(uiState.pendingPhotos, key = { it.uri.toString() }) { photo ->
          Box(modifier = Modifier.size(68.dp)) {
            SubcomposeAsyncImage(
              model = photo.uri,
              contentDescription = photo.displayName,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp)),
            )
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(20.dp)
                .clickable { onRemovePendingPhoto(photo.uri) },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(13.dp))
              }
            }
          }
        }
      }
    }

    // Bottom Composer Pill (Page 07) or Voice Recording Bar (Batch 2 Page 20)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (isRecordingBarActive) {
        VoiceRecordingComposerBar(
          seconds = recordSeconds,
          onCancel = { isRecordingBarActive = false },
          onStopAndLiveCall = {
            isRecordingBarActive = false
            onStartVoiceCall()
          },
          onSendVoicePrompt = {
            isRecordingBarActive = false
            onStartVoiceCall()
          },
        )
      } else {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IconButton(
              onClick = { attachMenuExpanded = !attachMenuExpanded },
              modifier = Modifier
                .size(44.dp)
                .testTag("attach_photo_button"),
            ) {
              Icon(
                imageVector = if (attachMenuExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_attach_photo),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }

            val sessionLabel = uiState.activeSessionTitle.ifBlank { "Muse" }
            Box(
              modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (uiState.composerText.isEmpty()) {
                Text(
                  text = "Message in $sessionLabel",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = uiState.composerText,
                onValueChange = {
                  attachMenuExpanded = false
                  onComposerChange(it)
                },
                maxLines = 4,
                textStyle = TextStyle(
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 16.sp,
                ),
                cursorBrush = SolidColor(MuseBlue),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("chat_composer_input"),
              )
            }

            if (uiState.isSending) {
              Surface(
                onClick = {
                  attachMenuExpanded = false
                  onStopSending()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                  .size(40.dp)
                  .testTag("stop_sending_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop generating",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            } else if (uiState.composerText.isNotBlank() || uiState.pendingPhotos.isNotEmpty()) {
              Surface(
                onClick = {
                  attachMenuExpanded = false
                  onSend(null)
                },
                shape = CircleShape,
                color = MuseBlue,
                modifier = Modifier
                  .size(40.dp)
                  .testTag("send_message_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.cd_send_message),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            } else {
              IconButton(
                onClick = {
                  attachMenuExpanded = false
                  val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                  if (granted) {
                    recordSeconds = 0
                    isRecordingBarActive = true
                  } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                },
                modifier = Modifier
                  .size(44.dp)
                  .testTag("composer_voice_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Mic,
                  contentDescription = stringResource(R.string.cd_voice_call),
                  tint = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    }
  }

  // Fullscreen Image Viewer (Batch 2 Page 27)
  lightboxItem?.let { (media, parentMsgId) ->
    ImageViewerDialog(
      attachment = media,
      onReply = {
        onComposerChange("Regarding image '${media.title ?: "attached"}': ")
        lightboxItem = null
      },
      onDownload = {
        scope.launch {
          val saved = saveImageToMediaStore(context, media.url, media.title ?: "muse_image_${System.currentTimeMillis()}.png")
          Toast.makeText(context, if (saved) "Saved to Downloads" else "Could not download image", Toast.LENGTH_SHORT).show()
        }
      },
      onDelete = {
        onDeleteMessage(parentMsgId)
        lightboxItem = null
      },
      onDismiss = { lightboxItem = null },
    )
  }
}

@Composable
private fun AttachmentMenuRow(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
  }
}

@Composable
private fun VoiceRecordingComposerBar(
  seconds: Int,
  onCancel: () -> Unit,
  onStopAndLiveCall: () -> Unit,
  onSendVoicePrompt: () -> Unit,
) {
  val mm = seconds / 60
  val ss = (seconds % 60).toString().padStart(2, '0')
  val waveAnim = rememberInfiniteTransition(label = "rec_wave")
  val phase by waveAnim.animateFloat(
    initialValue = 0.3f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
    label = "wave_phase",
  )

  Surface(
    shape = CircleShape,
    color = MaterialTheme.museColors.assistantBubbleBg,
    modifier = Modifier
      .widthIn(max = 760.dp)
      .fillMaxWidth()
      .height(52.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Cancel recording", tint = MaterialTheme.colorScheme.onSurface)
      }
      Text(
        text = "$mm:$ss",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val bars = listOf(0.4f, 0.8f, 0.6f, 1.0f, 0.5f, 0.9f, 0.7f, 0.45f, 0.85f, 0.55f)
        bars.forEachIndexed { idx, amp ->
          val h = (6f + 16f * amp * (if (idx % 2 == 0) phase else (1.3f - phase).coerceIn(0.3f, 1f))).dp
          Box(
            modifier = Modifier
              .width(3.dp)
              .height(h)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.onSurfaceVariant),
          )
        }
      }
      Surface(
        onClick = onStopAndLiveCall,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(16.dp))
        }
      }
      Surface(
        onClick = onSendVoicePrompt,
        shape = CircleShape,
        color = MuseBlue,
        modifier = Modifier.size(38.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.ArrowUpward, contentDescription = "Open voice session", tint = Color.White, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
private fun StreamingStatusPill(
  lastUserText: String,
  hasMedia: Boolean,
) {
  val isImage = lastUserText.contains("image", true) ||
    lastUserText.contains("draw", true) ||
    lastUserText.contains("photo", true) ||
    lastUserText.contains("picture", true)
  val isWeb = lastUserText.contains("http", true) ||
    lastUserText.contains("browse", true) ||
    lastUserText.contains("website", true)

  val (icon, label) = when {
    isImage && !hasMedia -> Icons.Outlined.Palette to "Creating image"
    isWeb -> Icons.Rounded.Language to "Opening website"
    else -> Icons.Rounded.GraphicEq to "Thinking…"
  }

  Surface(
    shape = CircleShape,
    color = MaterialTheme.museColors.cardWhite,
    shadowElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(icon, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(15.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
  message: ChatMessageItem,
  onAttachmentClick: (ChatMediaAttachment) -> Unit,
  onOpenBrowserUrl: (String) -> Unit,
  onQuickReplyClick: (String) -> Unit,
  onReplyClick: () -> Unit,
  onCopyClick: () -> Unit,
  onShareClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val extended = MaterialTheme.museColors
  val isUser = message.role == ChatRole.USER
  val detectedUrls = remember(message.text) { extractUrlsFromText(message.text) }
  var menuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
  ) {
    if (isUser) {
      Box {
        Column(horizontalAlignment = Alignment.End) {
          Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
            color = extended.userBubbleBg,
            modifier = Modifier
              .widthIn(max = 560.dp)
              .combinedClickable(
                onClick = {},
                onLongClick = { menuExpanded = true },
              ),
          ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              message.attachments.forEach { att ->
                GeneratedMediaCard(attachment = att, onClick = { onAttachmentClick(att) })
              }
              if (message.text.isNotBlank()) {
                Text(
                  text = message.text,
                  style = MaterialTheme.typography.bodyLarge,
                  color = extended.userBubbleFg,
                )
              }
            }
          }
          if (message.reactions.isNotEmpty()) {
            Row(
              modifier = Modifier.padding(top = 2.dp, end = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              message.reactions.forEach { emoji ->
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.museColors.cardWhite,
                  shadowElevation = 1.dp,
                ) {
                  Text(
                    text = emoji,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
          }
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = MaterialTheme.museColors.cardWhite,
        ) {
          DropdownMenuItem(
            text = { Text("Reply") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
            onClick = { menuExpanded = false; onReplyClick() },
          )
          if (message.text.isNotBlank()) {
            DropdownMenuItem(
              text = { Text("Copy") },
              leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
              onClick = { menuExpanded = false; onCopyClick() },
            )
            DropdownMenuItem(
              text = { Text("Share") },
              leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
              onClick = { menuExpanded = false; onShareClick() },
            )
          }
          DropdownMenuItem(
            text = { Text("Delete", color = MuseRed) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MuseRed) },
            onClick = { menuExpanded = false; onDeleteClick() },
          )
        }
      }
    } else {
      Box {
        Column(
          modifier = Modifier.widthIn(max = 600.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (message.attachments.isNotEmpty()) {
            message.attachments.forEach { att ->
              GeneratedMediaCard(attachment = att, onClick = { onAttachmentClick(att) })
            }
          }

          if (message.text.isNotBlank() || message.isStreaming || message.quickReplies.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
              color = if (message.isError) MaterialTheme.colorScheme.errorContainer else extended.assistantBubbleBg,
              modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                  enabled = !message.isStreaming,
                  onClick = {},
                  onLongClick = { menuExpanded = true },
                ),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (message.text.isNotBlank()) {
                  SelectionContainer {
                    Text(
                      text = message.text,
                      style = MaterialTheme.typography.bodyLarge,
                      color = if (message.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
                if (message.quickReplies.isNotEmpty() && !message.isStreaming) {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    message.quickReplies.forEach { reply ->
                      Surface(
                        onClick = { onQuickReplyClick(reply) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.museColors.cardWhite.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Text(
                          text = reply,
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.Medium,
                          color = MaterialTheme.colorScheme.onSurface,
                          textAlign = TextAlign.Center,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                      }
                    }
                  }
                }
                if (message.isStreaming) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MuseBlue)
                    Text("Streaming response…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }

          if (message.reactions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              message.reactions.forEach { emoji ->
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.museColors.cardWhite,
                  shadowElevation = 1.dp,
                ) {
                  Text(
                    text = emoji,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
          }

          // Browser Tool Card & Sources Chips (Batch 2 Pages 21-22, 26, 28)
          if (detectedUrls.isNotEmpty() && !message.isStreaming) {
            val primaryUrl = detectedUrls.first()
            val host = runCatching { URI(primaryUrl).host ?: primaryUrl }.getOrDefault(primaryUrl)
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFFEAF0FA),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Rounded.Language, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(20.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Browser", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF111214))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MuseLiveGreen, modifier = Modifier.size(14.dp))
                      Text(
                        text = "Completed · $host",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF555963),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
                Surface(
                  onClick = { onOpenBrowserUrl(primaryUrl) },
                  shape = CircleShape,
                  color = Color.White,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text("Open browser", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFF111214))
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = Color(0xFF111214), modifier = Modifier.size(15.dp))
                  }
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "Sources:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically),
              )
              detectedUrls.take(3).forEachIndexed { idx, link ->
                Surface(
                  onClick = { onOpenBrowserUrl(link) },
                  shape = CircleShape,
                  color = MaterialTheme.museColors.cardWhite,
                ) {
                  Text(
                    text = "[${idx + 1}]",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MuseBlue,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }
        }

        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = MaterialTheme.museColors.cardWhite,
        ) {
          DropdownMenuItem(
            text = { Text("Reply") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
            onClick = { menuExpanded = false; onReplyClick() },
          )
          if (message.text.isNotBlank()) {
            DropdownMenuItem(
              text = { Text("Copy") },
              leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
              onClick = { menuExpanded = false; onCopyClick() },
            )
            DropdownMenuItem(
              text = { Text("Share") },
              leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
              onClick = { menuExpanded = false; onShareClick() },
            )
          }
          if (!message.isError) {
            DropdownMenuItem(
              text = { Text("Delete", color = MuseRed) },
              leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MuseRed) },
              onClick = { menuExpanded = false; onDeleteClick() },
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
  var reloadKey by remember { mutableIntStateOf(0) }
  val context = LocalContext.current

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 180.dp, max = 340.dp)
      .clip(RoundedCornerShape(20.dp))
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
      .background(MaterialTheme.museColors.cardWhite)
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
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp, color = MuseBlue)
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
        else -> SubcomposeAsyncImageContent()
      }
    }
  }
}

@Composable
private fun ImageViewerDialog(
  attachment: ChatMediaAttachment,
  onReply: () -> Unit,
  onDownload: () -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var menuOpen by remember { mutableStateOf(false) }
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackHandler(onBack = onDismiss)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
    ) {
      SubcomposeAsyncImage(
        model = attachment.url,
        contentDescription = attachment.title ?: "Image viewer",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp, vertical = 72.dp)
          .clip(RoundedCornerShape(22.dp))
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

      // Top bar: Left "×", Right Download + "•••" Pill (Batch 2 Page 27)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.TopCenter)
          .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onDismiss,
          shape = CircleShape,
          color = MaterialTheme.museColors.cardWhite,
          shadowElevation = 2.dp,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = MaterialTheme.colorScheme.onSurface)
          }
        }

        Box {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.museColors.cardWhite,
            shadowElevation = 2.dp,
          ) {
            Row(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
              IconButton(onClick = onDownload, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = "Download image", tint = MaterialTheme.colorScheme.onSurface)
              }
              IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "Image actions", tint = MaterialTheme.colorScheme.onSurface)
              }
            }
          }

          DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = MaterialTheme.museColors.cardWhite,
          ) {
            DropdownMenuItem(
              text = { Text("Reply") },
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
              onClick = { menuOpen = false; onReply() },
            )
            DropdownMenuItem(
              text = { Text("Share") },
              leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
              onClick = {
                menuOpen = false
                val intent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, attachment.url)
                }
                context.startActivity(Intent.createChooser(intent, "Share image"))
              },
            )
            DropdownMenuItem(
              text = { Text("Copy") },
              leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
              onClick = {
                menuOpen = false
                clipboard.setText(AnnotatedString(attachment.url))
                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
              },
            )
            DropdownMenuItem(
              text = { Text("Delete", color = MuseRed) },
              leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MuseRed) },
              onClick = { menuOpen = false; onDelete() },
            )
          }
        }
      }
    }
  }
}

private fun extractUrlsFromText(text: String): List<String> {
  val regex = Regex("""https?://[^\s\)\]\>"']+""")
  return regex.findAll(text).map { it.value.trimEnd('.', ',', ';') }.distinct().toList()
}

private suspend fun saveImageToMediaStore(context: Context, imageUrl: String, fileName: String): Boolean =
  withContext(Dispatchers.IO) {
    runCatching {
      val result = context.imageLoader.execute(
        ImageRequest.Builder(context)
          .data(imageUrl)
          .allowHardware(false)
          .build(),
      )
      val drawable = (result as? SuccessResult)?.drawable ?: return@withContext false
      val bitmap = drawable.toBitmap()
      val outStream = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, outStream)
      val bytes = outStream.toByteArray()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, fileName)
          put(MediaStore.Downloads.MIME_TYPE, "image/png")
          put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        true
      } else {
        false
      }
    }.getOrDefault(false)
  }

package com.example.ui.workspace

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.network.voice.VoiceCallConnectionState
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseLiveGreen
import com.example.ui.theme.MuseRed

/**
 * Full-screen Live Avatar Voice Call matching Batch 2 Pages 02-12:
 * - Pure white canvas (dark in dark mode), centered animated Muse portrait
 * - Top "Muse" pill
 * - Right vertical 4-button pill (Red CallEnd, Mic, Minimize to PiP, CC Captions toggle)
 * - Bottom dark bar with drag handle + live CC caption bubble when enabled
 */
@Composable
fun MuseVoiceCallScreen(
  connectionState: VoiceCallConnectionState,
  liveTranscript: String,
  micLevel: Float,
  isMuted: Boolean,
  captionsEnabled: Boolean,
  autoSpeak: Boolean,
  lastAssistantReply: String?,
  onStartCall: () -> Unit,
  onEndCall: () -> Unit,
  onMinimizeToPiP: () -> Unit,
  onToggleMute: () -> Unit,
  onToggleCaptions: () -> Unit,
  onAutoSpeakChange: (Boolean) -> Unit,
) {
  val context = LocalContext.current
  var hasRecordAudioPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDeniedNotice by remember { mutableStateOf(false) }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasRecordAudioPermission = granted
    permissionDeniedNotice = !granted
    if (granted) onStartCall()
  }

  val isLive = connectionState is VoiceCallConnectionState.Live
  val isConnecting = connectionState is VoiceCallConnectionState.Connecting
  val animatedScale by animateFloatAsState(
    targetValue = if (isLive && !isMuted) 1f + (micLevel * 0.16f) else 1f,
    label = "avatar_pulse",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .pointerInput(Unit) {
        detectVerticalDragGestures { _, dragAmount ->
          if (dragAmount > 36f) {
            onMinimizeToPiP()
          }
        }
      },
  ) {
    // Top center "Muse" pill (Batch 2 Page 02)
    Surface(
      shape = CircleShape,
      color = Color.White,
      shadowElevation = 2.dp,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(top = 14.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isLive) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(MuseLiveGreen),
          )
        }
        Text(
          text = "Muse",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF111214),
        )
      }
    }

    // Center Live Animated Avatar Portrait (Batch 2 Pages 02-12)
    Column(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(bottom = 110.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      val idlePulse = rememberInfiniteTransition(label = "voice_halo")
      val ambientScale by idlePulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "ambient_scale",
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(286.dp)
          .clickable {
            if (!isLive && !isConnecting) {
              if (hasRecordAudioPermission) onStartCall()
              else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
      ) {
        Box(
          modifier = Modifier
            .size(276.dp)
            .scale(if (isLive) animatedScale * 1.06f else ambientScale)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(
                  (if (isLive) MuseBlue else Color(0xFF9C7CEB)).copy(alpha = if (isLive) 0.22f else 0.14f),
                  Color.Transparent,
                ),
              ),
            ),
        )
        Box(
          modifier = Modifier
            .size(240.dp)
            .scale(animatedScale)
            .clip(CircleShape)
            .background(
              if (isLive) MuseBlue.copy(alpha = 0.12f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ),
        )
        Image(
          painter = painterResource(R.drawable.ic_muse_avatar),
          contentDescription = "Muse live avatar",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(216.dp)
            .scale(1f + (micLevel * 0.06f))
            .clip(CircleShape)
            .border(
              width = if (isLive) 3.dp else 1.5.dp,
              color = if (isLive) MuseBlue.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
              shape = CircleShape,
            ),
        )
      }

      val statusText = when (connectionState) {
        VoiceCallConnectionState.Idle -> "Tap avatar or Start to begin live voice call"
        VoiceCallConnectionState.Connecting -> "Connecting encrypted Voyager ASR…"
        VoiceCallConnectionState.Live -> if (isMuted) "Microphone muted" else "Listening live…"
        is VoiceCallConnectionState.Error -> connectionState.message
      }
      Text(
        text = statusText,
        style = MaterialTheme.typography.bodyMedium,
        color = if (connectionState is VoiceCallConnectionState.Error) MuseRed else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 32.dp),
      )

      if (!isLive && !isConnecting) {
        Surface(
          onClick = {
            if (hasRecordAudioPermission) onStartCall()
            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          },
          shape = CircleShape,
          color = MuseBlue,
          modifier = Modifier.testTag("voice_start_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text("Start Live Call", color = Color.White, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      if (permissionDeniedNotice) {
        Text(
          text = "Microphone permission is required for live voice calls.",
          style = MaterialTheme.typography.bodySmall,
          color = MuseRed,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 28.dp),
        )
      }
    }

    // Right Vertical 4-Button Pill (Batch 2 Pages 02-12)
    Surface(
      shape = CircleShape,
      color = Color.White,
      shadowElevation = 4.dp,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(top = 14.dp, end = 14.dp),
    ) {
      Column(
        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconButton(
          onClick = onEndCall,
          modifier = Modifier
            .size(42.dp)
            .testTag("voice_end_button"),
        ) {
          Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = MuseRed, modifier = Modifier.size(21.dp))
        }
        IconButton(
          onClick = onToggleMute,
          enabled = isLive,
          modifier = Modifier
            .size(42.dp)
            .testTag("voice_mute_button"),
        ) {
          Icon(
            imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = if (isMuted) "Unmute" else "Mute",
            tint = if (isMuted) MuseRed else Color(0xFF111214),
            modifier = Modifier.size(21.dp),
          )
        }
        IconButton(
          onClick = onMinimizeToPiP,
          modifier = Modifier
            .size(42.dp)
            .testTag("voice_minimize_button"),
        ) {
          Icon(Icons.Rounded.CloseFullscreen, contentDescription = "Minimize to chat", tint = Color(0xFF111214), modifier = Modifier.size(20.dp))
        }
        IconButton(
          onClick = onToggleCaptions,
          modifier = Modifier
            .size(42.dp)
            .testTag("voice_cc_button"),
        ) {
          Icon(
            imageVector = if (captionsEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
            contentDescription = "Toggle captions",
            tint = if (captionsEnabled) MuseBlue else Color(0xFF686C75),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }

    // Bottom Dark Bar with Drag Handle + Live Captions Bubble (Batch 2 Pages 02-05)
    Surface(
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      color = Color(0xFF1A1B1E),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(Color(0xFF555963))
            .clickable(onClick = onMinimizeToPiP),
        )

        if (captionsEnabled) {
          val captionText = when {
            liveTranscript.isNotBlank() -> liveTranscript
            !lastAssistantReply.isNullOrBlank() -> lastAssistantReply
            else -> "Captions will appear here when you or Muse speak."
          }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF2B2D33),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = captionText,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFECEDF0),
              maxLines = 4,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Color(0xFFA0A5B0), modifier = Modifier.size(18.dp))
            Text("Auto-speak replies (TTS)", style = MaterialTheme.typography.labelLarge, color = Color(0xFFECEDF0))
          }
          Switch(
            checked = autoSpeak,
            onCheckedChange = onAutoSpeakChange,
            modifier = Modifier.testTag("voice_autospeak_switch"),
          )
        }
      }
    }
  }
}

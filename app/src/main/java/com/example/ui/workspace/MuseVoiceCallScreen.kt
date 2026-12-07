package com.example.ui.workspace

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.network.voice.VoiceCallConnectionState

@Composable
fun MuseVoiceCallScreen(
  connectionState: VoiceCallConnectionState,
  liveTranscript: String,
  micLevel: Float,
  isMuted: Boolean,
  autoSpeak: Boolean,
  lastAssistantReply: String?,
  onStartCall: () -> Unit,
  onEndCall: () -> Unit,
  onToggleMute: () -> Unit,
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
    if (granted) {
      onStartCall()
    }
  }

  val animatedScale by animateFloatAsState(
    targetValue = if (connectionState is VoiceCallConnectionState.Live && !isMuted) {
      1f + (micLevel * 0.42f)
    } else 1f,
    label = "voice_orb_scale",
  )

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .widthIn(max = 540.dp)
        .fillMaxSize()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Muse Live Voice", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
          text = when (connectionState) {
            VoiceCallConnectionState.Idle -> "Ready for duplex ASR (shortwave.facebook.com)"
            VoiceCallConnectionState.Connecting -> "Opening encrypted Voyager ASR WebSocket…"
            VoiceCallConnectionState.Live -> if (isMuted) "Muted • Live call active" else "Listening live…"
            is VoiceCallConnectionState.Error -> connectionState.message
          },
          style = MaterialTheme.typography.bodyMedium,
          color = if (connectionState is VoiceCallConnectionState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      // Reactive Pulsing Orb
      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
        Box(
          modifier = Modifier
            .size(190.dp)
            .scale(animatedScale)
            .clip(CircleShape)
            .background(
              if (connectionState is VoiceCallConnectionState.Live) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              }
            ),
        )
        Surface(
          shape = CircleShape,
          color = if (connectionState is VoiceCallConnectionState.Live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(116.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.GraphicEq,
              contentDescription = "Voice orb",
              tint = if (connectionState is VoiceCallConnectionState.Live) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(48.dp),
            )
          }
        }
      }

      // Live Transcript & Reply Cards
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (permissionDeniedNotice) {
          Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Text(
              text = "Microphone permission is required for live voice calls. Please grant RECORD_AUDIO permission.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("LIVE TRANSCRIPT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(
              text = liveTranscript.ifBlank { "Speak naturally once the call starts." },
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        if (!lastAssistantReply.isNullOrBlank()) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("MUSE REPLY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
              Text(lastAssistantReply, style = MaterialTheme.typography.bodySmall, maxLines = 4)
            }
          }
        }
      }

      // Call Controls
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null)
            Text("Auto-speak replies (TTS)", style = MaterialTheme.typography.bodyMedium)
          }
          Switch(
            checked = autoSpeak,
            onCheckedChange = onAutoSpeakChange,
            modifier = Modifier.testTag("voice_autospeak_switch"),
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(18.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilledTonalIconButton(
            onClick = onToggleMute,
            enabled = connectionState is VoiceCallConnectionState.Live,
            modifier = Modifier.size(56.dp).testTag("voice_mute_button"),
          ) {
            Icon(
              imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
              contentDescription = if (isMuted) "Unmute microphone" else "Mute microphone",
            )
          }

          if (connectionState is VoiceCallConnectionState.Live || connectionState is VoiceCallConnectionState.Connecting) {
            Button(
              onClick = onEndCall,
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.height(56.dp).testTag("voice_end_button"),
            ) {
              Icon(Icons.Rounded.CallEnd, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("End Call")
            }
          } else {
            Button(
              onClick = {
                if (hasRecordAudioPermission) {
                  onStartCall()
                } else {
                  permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              },
              modifier = Modifier.height(56.dp).testTag("voice_start_button"),
            ) {
              Icon(Icons.Rounded.Mic, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Start Voice Call")
            }
          }
        }
      }
    }
  }
}

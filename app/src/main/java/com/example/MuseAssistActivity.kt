package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseTheme
import com.example.ui.theme.museColors

/**
 * Floating Assistant Overlay Activity triggered by Android ASSIST action
 * ("Set as default assistant" in Settings).
 */
class MuseAssistActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      MuseTheme {
        MuseAssistSheet(
          onDispatchPrompt = { prompt ->
            startActivity(
              Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_TARGET_TAB, "MAIN_CHAT")
                putExtra(EXTRA_PREFILL_PROMPT, prompt)
              }
            )
            finish()
          },
          onStartVoiceCall = {
            startActivity(
              Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_TARGET_TAB, "VOICE_CALL")
              }
            )
            finish()
          },
          onDismiss = { finish() },
        )
      }
    }
  }

  companion object {
    const val EXTRA_TARGET_TAB = "extra_target_tab"
    const val EXTRA_PREFILL_PROMPT = "extra_prefill_prompt"
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuseAssistSheet(
  onDispatchPrompt: (String) -> Unit,
  onStartVoiceCall: () -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.35f))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss,
      ),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = MaterialTheme.museColors.cardWhite,
      shadowElevation = 12.dp,
      modifier = Modifier
        .fillMaxWidth()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        ),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
              painter = painterResource(R.drawable.ic_muse_avatar),
              contentDescription = "Muse Assistant",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(38.dp).clip(CircleShape),
            )
            Column {
              Text("Muse Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text("Ready on your Confidential VM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss assistant")
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            "Summarize my day",
            "Check unread emails",
            "Plan a quick task",
          ).forEach { chip ->
            Surface(
              onClick = { onDispatchPrompt(chip) },
              shape = CircleShape,
              color = MaterialTheme.museColors.assistantBubbleBg,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(14.dp))
                Text(chip, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Ask Muse anything…") },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.background,
              unfocusedContainerColor = MaterialTheme.colorScheme.background,
              focusedBorderColor = MuseBlue,
              unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
          )
          Surface(
            onClick = onStartVoiceCall,
            shape = CircleShape,
            color = MaterialTheme.museColors.assistantBubbleBg,
            modifier = Modifier.size(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Mic, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.onSurface)
            }
          }
          Surface(
            onClick = { if (query.isNotBlank()) onDispatchPrompt(query.trim()) },
            shape = CircleShape,
            color = if (query.isNotBlank()) MuseBlue else MaterialTheme.museColors.disabledBlue,
            modifier = Modifier.size(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.ArrowUpward, contentDescription = "Ask Muse", tint = Color.White)
            }
          }
        }
      }
    }
  }
}

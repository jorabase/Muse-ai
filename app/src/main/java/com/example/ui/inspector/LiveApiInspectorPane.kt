package com.example.ui.inspector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.HttpInspectorEntry
import com.example.ui.theme.LocalMuseExtendedColors

@Composable
fun LiveApiInspectorPane(
  entries: List<HttpInspectorEntry>,
  onClearLogs: () -> Unit,
) {
  var onlyErrors by remember { mutableStateOf(false) }
  val clipboard = LocalClipboardManager.current

  val displayed = remember(entries, onlyErrors) {
    if (onlyErrors) entries.filter { it.isError } else entries
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(stringResource(R.string.inspector_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
          onClick = {
            val dump = displayed.joinToString("\n\n---\n\n") { formatFullEntry(it) }
            clipboard.setText(AnnotatedString(dump))
          },
          enabled = displayed.isNotEmpty(),
          modifier = Modifier.testTag("inspector_copy_all"),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Copy")
        }
        IconButton(onClick = onClearLogs, modifier = Modifier.testTag("inspector_clear_button")) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.cd_clear_logs))
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = !onlyErrors,
        onClick = { onlyErrors = false },
        label = { Text("${stringResource(R.string.inspector_all)} (${entries.size})") },
        modifier = Modifier.testTag("inspector_filter_all"),
      )
      FilterChip(
        selected = onlyErrors,
        onClick = { onlyErrors = true },
        label = { Text("${stringResource(R.string.inspector_errors)} (${entries.count { it.isError }})") },
        modifier = Modifier.testTag("inspector_filter_errors"),
      )
    }

    if (displayed.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
          text = stringResource(R.string.inspector_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(displayed, key = { it.id }) { entry ->
          InspectorEntryCard(
            entry = entry,
            onCopy = { clipboard.setText(AnnotatedString(formatFullEntry(entry))) },
          )
        }
      }
    }
  }
}

@Composable
private fun InspectorEntryCard(
  entry: HttpInspectorEntry,
  onCopy: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val extended = LocalMuseExtendedColors.current
  val statusColor = when {
    entry.isError -> extended.httpError
    entry.isRedirect -> extended.httpRedirect
    else -> extended.httpSuccess
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
          Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.18f)) {
            Text(
              text = "${entry.statusCode ?: "ERR"} ${entry.method}",
              style = MaterialTheme.typography.labelSmall,
              color = statusColor,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = entry.path,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("${entry.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Icon(
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Text(entry.host, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          HorizontalDivider()
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCopy) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(4.dp))
              Text("Copy Full Entry")
            }
          }
          SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("URL: ${entry.url}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
              entry.errorMessage?.let {
                Text("Error: $it", style = MaterialTheme.typography.labelSmall, color = extended.httpError, fontFamily = FontFamily.Monospace)
              }
              if (!entry.requestBody.isNullOrBlank()) {
                Text("Request Body:\n${entry.requestBody}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
              }
              if (!entry.responseBody.isNullOrBlank()) {
                Text("Response Body:\n${entry.responseBody}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
              }
            }
          }
        }
      }
    }
  }
}

private fun formatFullEntry(entry: HttpInspectorEntry): String = buildString {
  appendLine("#${entry.sequence} [${entry.method}] ${entry.statusCode ?: "ERR"} ${entry.statusMessage} (${entry.durationMs}ms)")
  appendLine("URL: ${entry.url}")
  if (entry.requestHeaders.isNotEmpty()) {
    appendLine("Request Headers:")
    entry.requestHeaders.forEach { appendLine("  ${it.name}: ${it.value}") }
  }
  if (!entry.requestBody.isNullOrBlank()) {
    appendLine("Request Body:\n${entry.requestBody}")
  }
  if (entry.responseHeaders.isNotEmpty()) {
    appendLine("Response Headers:")
    entry.responseHeaders.forEach { appendLine("  ${it.name}: ${it.value}") }
  }
  if (!entry.responseBody.isNullOrBlank()) {
    appendLine("Response Body:\n${entry.responseBody}")
  }
}

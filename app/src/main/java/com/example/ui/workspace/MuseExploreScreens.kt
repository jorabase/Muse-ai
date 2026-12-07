package com.example.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.network.workspace.FeedUnitItem
import com.example.network.workspace.GoalItem
import com.example.network.workspace.IdeaCardItem
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.SpaceItem

@Composable
fun MuseFeedScreen(
  feedState: SectionLoadState<List<FeedUnitItem>>,
  onRefresh: () -> Unit,
  onRegenerate: () -> Unit,
  onReact: (String, String) -> Unit,
  onOpenInChat: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    SectionHeaderBar(
      title = "Muse Feed",
      onRefresh = onRefresh,
      extraActionLabel = "Regenerate",
      onExtraAction = onRegenerate,
    )
    SectionBodyHost(state = feedState, emptyMessage = "No feed briefings returned by your Confidential VM yet.", onRetry = onRefresh) { items ->
      LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { item ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth().testTag("feed_card_${item.id}"),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (!item.imageUrl.isNullOrBlank()) {
                AsyncImage(
                  model = item.imageUrl,
                  contentDescription = item.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxWidth().height(170.dp).clip(MaterialTheme.shapes.small),
                )
              }
              if (item.category.isNotBlank()) {
                Text(item.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              }
              Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              if (item.body.isNotBlank()) {
                Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row {
                  IconButton(onClick = { onReact(item.id, "like") }) {
                    Icon(
                      Icons.Rounded.ThumbUp,
                      contentDescription = "Like",
                      tint = if (item.reaction == "like") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = { onReact(item.id, "dislike") }) {
                    Icon(
                      Icons.Rounded.ThumbDown,
                      contentDescription = "Dislike",
                      tint = if (item.reaction == "dislike") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                TextButton(onClick = { onOpenInChat(item.promptAction ?: "Tell me more about: ${item.title}") }) {
                  Text("Discuss in Chat")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MuseIdeasScreen(
  ideasState: SectionLoadState<List<IdeaCardItem>>,
  onRefresh: () -> Unit,
  onExecuteIdea: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    SectionHeaderBar(title = "Ideas & Prompts", onRefresh = onRefresh)
    SectionBodyHost(state = ideasState, emptyMessage = "No proactive ideas returned from VM yet.", onRetry = onRefresh) { items ->
      LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { idea ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth().testTag("idea_card_${idea.id}"),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (idea.category.isNotBlank() || idea.badge.isNotBlank()) {
                Text(
                  listOf(idea.category, idea.badge).filter { it.isNotBlank() }.joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
              Text(idea.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              if (idea.description.isNotBlank()) {
                Text(idea.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Button(
                onClick = { onExecuteIdea(idea.prompt) },
                modifier = Modifier.align(Alignment.End),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Run in Chat")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MuseGoalsScreen(
  goalsState: SectionLoadState<List<GoalItem>>,
  onRefresh: () -> Unit,
  onCreateGoal: (String, String, String) -> Unit,
  onDeleteGoal: (String) -> Unit,
) {
  var showCreateDialog by remember { mutableStateOf(false) }

  Scaffold(
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        modifier = Modifier.testTag("add_goal_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Create goal")
      }
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      SectionHeaderBar(title = "Goals & Check-ins", onRefresh = onRefresh)
      SectionBodyHost(state = goalsState, emptyMessage = "No goals saved on your Confidential VM yet. Tap + to create one.", onRetry = onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          items(items, key = { it.id }) { goal ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${goal.status} ${if (goal.cadence.isNotBlank()) "• ${goal.cadence}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  }
                  IconButton(onClick = { onDeleteGoal(goal.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.error)
                  }
                }
                if (goal.description.isNotBlank()) {
                  Text(goal.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                goal.progressPercent?.let { pct ->
                  LinearProgressIndicator(
                    progress = { (pct.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf("weekly") }

    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text("Create Muse Goal") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, singleLine = true)
          OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Details") }, maxLines = 3)
          OutlinedTextField(value = cadence, onValueChange = { cadence = it }, label = { Text("Cadence (daily/weekly)") }, singleLine = true)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onCreateGoal(title.trim(), desc.trim(), cadence.trim())
            showCreateDialog = false
          },
          enabled = title.isNotBlank(),
        ) { Text("Create") }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
fun MuseSpacesScreen(
  spacesState: SectionLoadState<List<SpaceItem>>,
  onRefresh: () -> Unit,
  onCreateSpace: (String, String) -> Unit,
  onOpenSharedFrame: (String) -> Unit,
) {
  var showCreate by remember { mutableStateOf(false) }

  Scaffold(
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreate = true },
        modifier = Modifier.testTag("add_space_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Create space")
      }
    },
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      SectionHeaderBar(title = "Spaces & Peer Spaces", onRefresh = onRefresh)
      SectionBodyHost(state = spacesState, emptyMessage = "No collaborative Spaces returned yet.", onRetry = onRefresh) { items ->
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          items(items, key = { it.id }) { space ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              modifier = Modifier.fillMaxWidth().testTag("space_card_${space.id}"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(space.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                      "${space.memberCount} member(s) • ${space.role}",
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
                if (space.description.isNotBlank()) {
                  Text(space.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!space.sharedFrameUrl.isNullOrBlank()) {
                  OutlinedButton(onClick = { onOpenSharedFrame(space.sharedFrameUrl) }) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Shared Space Frame")
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreate) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreate = false },
      title = { Text("Create Space") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Space name") }, singleLine = true)
          OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onCreateSpace(title.trim(), desc.trim())
            showCreate = false
          },
          enabled = title.isNotBlank(),
        ) { Text("Create") }
      },
      dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
  }
}

@Composable
fun SectionHeaderBar(
  title: String,
  onRefresh: () -> Unit,
  extraActionLabel: String? = null,
  onExtraAction: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (extraActionLabel != null && onExtraAction != null) {
        TextButton(onClick = onExtraAction) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(extraActionLabel)
        }
      }
      IconButton(onClick = onRefresh) {
        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh $title")
      }
    }
  }
}

@Composable
fun <T> SectionBodyHost(
  state: SectionLoadState<List<T>>,
  emptyMessage: String,
  onRetry: () -> Unit,
  content: @Composable (List<T>) -> Unit,
) {
  when (state) {
    SectionLoadState.Idle, SectionLoadState.Loading -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is SectionLoadState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
          OutlinedButton(onClick = onRetry) { Text("Retry") }
        }
      }
    }
    is SectionLoadState.Ready -> {
      if (state.data.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(emptyMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onRetry) { Text("Refresh") }
          }
        }
      } else {
        content(state.data)
      }
    }
  }
}

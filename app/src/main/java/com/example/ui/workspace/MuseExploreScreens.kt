package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.network.workspace.FeedUnitItem
import com.example.network.workspace.GoalItem
import com.example.network.workspace.IdeaCardItem
import com.example.network.workspace.SectionLoadState
import com.example.network.workspace.SpaceItem
import com.example.network.workspace.VmFileEntry
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.museColors

// ==================== 1. FEED SCREEN (Page 13) ====================

@Composable
fun MuseFeedScreen(
  feedState: SectionLoadState<List<FeedUnitItem>>,
  promptInstruction: String,
  promptDismissed: Boolean,
  onEditPromptClick: () -> Unit,
  onDismissPromptClick: () -> Unit,
  onRefresh: () -> Unit,
  onRegenerate: () -> Unit,
  onReact: (String, String) -> Unit,
  onOpenInChat: (String) -> Unit,
) {
  var infoItem by remember { mutableStateOf<FeedUnitItem?>(null) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Feed", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        IconButton(onClick = onRefresh) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Refresh feed")
        }
      }
    }

    if (!promptDismissed) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.museColors.cardWhite,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Prompt instructions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              text = "Your feed is powered by the instructions below. Any edits you make to this prompt will apply to future posts on the feed.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.museColors.softDivider)
            Text(
              text = promptInstruction,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                onClick = onEditPromptClick,
                shape = CircleShape,
                color = MaterialTheme.museColors.assistantBubbleBg,
                modifier = Modifier
                  .weight(1f)
                  .height(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text("Edit", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
              }
              Button(
                onClick = onDismissPromptClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
                modifier = Modifier
                  .weight(1f)
                  .height(44.dp),
              ) {
                Text("Got it", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }

    when (feedState) {
      SectionLoadState.Idle, SectionLoadState.Loading -> {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MuseBlue)
          }
        }
      }
      is SectionLoadState.Error -> {
        item {
          Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(feedState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
              OutlinedButton(onClick = onRefresh, shape = CircleShape) { Text("Retry") }
            }
          }
        }
      }
      is SectionLoadState.Ready -> {
        if (feedState.data.isEmpty()) {
          item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text("No feed posts yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  "Muse hasn't generated personalized briefings yet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
                Button(
                  onClick = onRegenerate,
                  shape = CircleShape,
                  colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
                ) { Text("Generate feed") }
              }
            }
          }
        } else {
          items(feedState.data, key = { it.id }) { item ->
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.museColors.cardWhite,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("feed_card_${item.id}"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!item.imageUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(170.dp)
                      .clip(RoundedCornerShape(14.dp)),
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(18.dp))
                  Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (item.body.isNotBlank()) {
                  Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onReact(item.id, "like") }, modifier = Modifier.size(36.dp)) {
                      Icon(
                        Icons.Outlined.ThumbUp,
                        contentDescription = "Like",
                        tint = if (item.reaction == "like") MuseBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(onClick = { onReact(item.id, "dislike") }, modifier = Modifier.size(36.dp)) {
                      Icon(
                        Icons.Outlined.ThumbDown,
                        contentDescription = "Dislike",
                        tint = if (item.reaction == "dislike") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = { onOpenInChat(item.promptAction ?: "Tell me more about: ${item.title}") },
                      modifier = Modifier.size(36.dp),
                    ) {
                      Icon(
                        Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }

                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                      onClick = { onOpenInChat(item.promptAction ?: "Let's do this: ${item.title}") },
                      shape = CircleShape,
                      color = MaterialTheme.museColors.assistantBubbleBg,
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MuseBlue, modifier = Modifier.size(14.dp))
                        Text("Let's do it", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                      }
                    }
                    IconButton(onClick = { infoItem = item }, modifier = Modifier.size(32.dp)) {
                      Icon(Icons.Outlined.Info, contentDescription = "Post details", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  infoItem?.let { item ->
    AlertDialog(
      onDismissRequest = { infoItem = null },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text(item.title, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (item.category.isNotBlank()) Text("Category: ${item.category}", style = MaterialTheme.typography.bodySmall)
          if (item.timestampText.isNotBlank()) Text("Updated: ${item.timestampText}", style = MaterialTheme.typography.bodySmall)
          Text(item.body, style = MaterialTheme.typography.bodyMedium)
        }
      },
      confirmButton = { TextButton(onClick = { infoItem = null }) { Text("Close") } },
    )
  }
}

@Composable
fun FeedPromptEditorDialog(
  currentPrompt: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(currentPrompt) { mutableStateOf(currentPrompt) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.museColors.cardWhite,
    title = { Text("Prompt instructions", fontWeight = FontWeight.Bold) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Instructions for future feed posts") },
        minLines = 4,
        maxLines = 8,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = { onSave(text.trim()) },
        enabled = text.isNotBlank(),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

// ==================== 2. IDEAS SCREEN (Page 14) ====================

@Composable
fun MuseIdeasScreen(
  ideasState: SectionLoadState<List<IdeaCardItem>>,
  onRefresh: () -> Unit,
  onExecuteIdea: (String) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(horizontal = 20.dp),
  ) {
    Text(
      text = "Ideas",
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
    )

    SectionBodyHost(state = ideasState, emptyMessage = "No proactive ideas returned from VM yet.", onRetry = onRefresh) { items ->
      LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.museColors.cardWhite,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              items.forEachIndexed { idx, idea ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExecuteIdea(idea.prompt) }
                    .padding(16.dp)
                    .testTag("idea_card_${idea.id}"),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(idea.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (idea.description.isNotBlank()) {
                      Text(
                        text = idea.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
                if (idx < items.lastIndex) {
                  HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.museColors.softDivider)
                }
              }
            }
          }
        }
      }
    }
  }
}

// ==================== 3. GOALS SCREEN (Page 15) ====================

private data class GoalCategoryOption(val label: String, val icon: ImageVector)

@Composable
fun MuseGoalsScreen(
  goalsState: SectionLoadState<List<GoalItem>>,
  onRefresh: () -> Unit,
  onCreateGoal: (String, String, String) -> Unit,
  onDeleteGoal: (String) -> Unit,
) {
  var createCategory by remember { mutableStateOf<String?>(null) }

  val categories = remember {
    listOf(
      GoalCategoryOption("Health", Icons.Outlined.FavoriteBorder),
      GoalCategoryOption("Relationships", Icons.Outlined.Group),
      GoalCategoryOption("Finance", Icons.Outlined.AttachMoney),
      GoalCategoryOption("Career", Icons.Outlined.Apartment),
      GoalCategoryOption("Interests", Icons.Outlined.Palette),
      GoalCategoryOption("Productivity", Icons.Outlined.LaptopMac),
      GoalCategoryOption("Something else", Icons.Outlined.TrackChanges),
    )
  }

  val trackedGoals = (goalsState as? SectionLoadState.Ready)?.data.orEmpty()

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text("Goals", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Tracking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          IconButton(
            onClick = { createCategory = "" },
            modifier = Modifier.size(36.dp).testTag("add_goal_fab"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create goal")
          }
        }

        when {
          goalsState is SectionLoadState.Loading -> {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MuseBlue)
          }
          trackedGoals.isEmpty() -> {
            Text(
              text = "Nothing is being tracked yet",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          else -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              trackedGoals.forEach { goal ->
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = MaterialTheme.museColors.cardWhite,
                  modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}"),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(goal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                          "${goal.status}${if (goal.cadence.isNotBlank()) " · ${goal.cadence}" else ""}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MuseBlue,
                        )
                      }
                      IconButton(onClick = { onDeleteGoal(goal.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                      }
                    }
                    if (goal.description.isNotBlank()) {
                      Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    goal.progressPercent?.let { pct ->
                      LinearProgressIndicator(progress = { pct.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth(), color = MuseBlue)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    item { HorizontalDivider(color = MaterialTheme.museColors.softDivider) }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Create a goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
          text = "Pick a category, tell me a little about what you're after, and I'll build a personalized plan that evolves with you.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          categories.forEachIndexed { idx, cat ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { createCategory = cat.label }
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(cat.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
              Text(cat.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
              Icon(Icons.Rounded.Add, contentDescription = "Add ${cat.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            if (idx < categories.lastIndex) {
              HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.museColors.softDivider)
            }
          }
        }
      }
    }
  }

  createCategory?.let { initialCategory ->
    var title by remember(initialCategory) {
      mutableStateOf(if (initialCategory.isBlank() || initialCategory == "Something else") "" else "$initialCategory: ")
    }
    var desc by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf("weekly") }

    AlertDialog(
      onDismissRequest = { createCategory = null },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Create a goal", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, singleLine = true)
          OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("What are you after?") }, maxLines = 3)
          OutlinedTextField(value = cadence, onValueChange = { cadence = it }, label = { Text("Cadence (daily/weekly)") }, singleLine = true)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onCreateGoal(title.trim(), desc.trim(), cadence.trim())
            createCategory = null
          },
          enabled = title.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        ) { Text("Create") }
      },
      dismissButton = { TextButton(onClick = { createCategory = null }) { Text("Cancel") } },
    )
  }
}

// ==================== 4. LIBRARY SCREEN (Pages 16-17) ====================

@Composable
fun MuseLibraryScreen(
  uiState: MuseWorkspaceUiState,
  onRefreshSpaces: () -> Unit,
  onRefreshFiles: () -> Unit,
  onCreateSpace: (String, String) -> Unit,
  onOpenSpace: (SpaceItem) -> Unit,
  onOpenFileOrDir: (VmFileEntry) -> Unit,
  onClosePreview: () -> Unit,
  onDeleteFile: (VmFileEntry) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) } // 0 = Files, 1 = Media
  var showCreateSpace by remember { mutableStateOf(false) }

  val spaces = (uiState.spacesState as? SectionLoadState.Ready)?.data.orEmpty()
  val files = (uiState.filesState as? SectionLoadState.Ready)?.data.orEmpty()
  val mediaAttachments = remember(uiState.activeMessages) {
    uiState.activeMessages.flatMap { it.attachments }.filter { it.isImage }.distinctBy { it.url }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(horizontal = 20.dp),
  ) {
    // Segmented "Files" | "Media" pill (Pages 16-17)
    Surface(
      shape = CircleShape,
      color = MaterialTheme.museColors.cardWhite,
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp),
    ) {
      Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Files", "Media").forEachIndexed { idx, label ->
          val selected = subTab == idx
          Surface(
            onClick = { subTab = idx },
            shape = CircleShape,
            color = if (selected) MaterialTheme.museColors.assistantBubbleBg else Color.Transparent,
            modifier = Modifier.weight(1f),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
              Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }

    if (subTab == 0) {
      val isLoading = uiState.spacesState is SectionLoadState.Loading && uiState.filesState is SectionLoadState.Loading
      if (isLoading && spaces.isEmpty() && files.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MuseBlue)
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (spaces.isNotEmpty()) {
            item {
              Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
                Column {
                  spaces.forEachIndexed { idx, sp ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSpace(sp) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(Icons.Outlined.Terrain, contentDescription = null, modifier = Modifier.size(22.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(sp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Space", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      Icon(Icons.Rounded.MoreHoriz, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (idx < spaces.lastIndex) {
                      HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.museColors.softDivider)
                    }
                  }
                }
              }
            }
          }

          if (files.isNotEmpty()) {
            item {
              Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
                Column {
                  files.forEachIndexed { idx, f ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFileOrDir(f) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Icon(
                        if (f.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MuseBlue,
                        modifier = Modifier.size(22.dp),
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(f.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                      }
                      if (!f.isDirectory) {
                        IconButton(onClick = { onDeleteFile(f) }, modifier = Modifier.size(32.dp)) {
                          Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                      }
                    }
                    if (idx < files.lastIndex) {
                      HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.museColors.softDivider)
                    }
                  }
                }
              }
            }
          }

          if (spaces.isEmpty() && files.isEmpty()) {
            item {
              Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("No files or Spaces yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onRefreshSpaces(); onRefreshFiles() }, shape = CircleShape) { Text("Refresh") }
                    Button(
                      onClick = { showCreateSpace = true },
                      shape = CircleShape,
                      colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
                    ) { Text("Create a space") }
                  }
                }
              }
            }
          }
        }
      }
    } else {
      // Media Tab (Page 17)
      val vmImageFiles = files.filter { it.isImageFile }
      if (mediaAttachments.isEmpty() && vmImageFiles.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Outlined.Image,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(44.dp),
            )
            Text("No Media yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              text = "When you capture photos or videos, they will appear here.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          items(mediaAttachments, key = { it.id }) { media ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
              AsyncImage(
                model = media.url,
                contentDescription = media.title ?: "Media",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(200.dp)
                  .clip(RoundedCornerShape(18.dp)),
              )
            }
          }
        }
      }
    }
  }

  if (showCreateSpace) {
    CreateSpaceDialog(
      onCreate = { title, desc ->
        onCreateSpace(title, desc)
        showCreateSpace = false
      },
      onDismiss = { showCreateSpace = false },
    )
  }

  if (uiState.previewFileTitle != null && uiState.previewFileText != null) {
    AlertDialog(
      onDismissRequest = onClosePreview,
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text(uiState.previewFileTitle, fontWeight = FontWeight.Bold) },
      text = { Text(uiState.previewFileText) },
      confirmButton = { TextButton(onClick = onClosePreview) { Text("Close") } },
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

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp)) {
    SectionHeaderBar(title = "Spaces", onRefresh = onRefresh)
    SectionBodyHost(state = spacesState, emptyMessage = "No collaborative Spaces returned yet.", onRetry = onRefresh) { items ->
      LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { space ->
          Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.museColors.cardWhite, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(space.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${space.memberCount} member(s)", style = MaterialTheme.typography.labelSmall, color = MuseBlue)
              }
              if (space.description.isNotBlank()) {
                Text(space.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (!space.sharedFrameUrl.isNullOrBlank()) {
                OutlinedButton(onClick = { onOpenSharedFrame(space.sharedFrameUrl) }, shape = CircleShape) {
                  Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Open Shared Space")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreate) {
    CreateSpaceDialog(
      onCreate = { title, desc ->
        onCreateSpace(title, desc)
        showCreate = false
      },
      onDismiss = { showCreate = false },
    )
  }
}

@Composable
fun CreateSpaceDialog(
  onCreate: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var desc by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.museColors.cardWhite,
    title = { Text("Create a space", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Space name") }, singleLine = true)
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3)
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(title.trim(), desc.trim()) },
        enabled = title.isNotBlank(),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
      ) { Text("Create") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun SectionHeaderBar(
  title: String,
  onRefresh: () -> Unit,
  extraActionLabel: String? = null,
  onExtraAction: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (extraActionLabel != null && onExtraAction != null) {
        TextButton(onClick = onExtraAction) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MuseBlue)
          Spacer(Modifier.width(4.dp))
          Text(extraActionLabel, color = MuseBlue)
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
        CircularProgressIndicator(color = MuseBlue)
      }
    }
    is SectionLoadState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
          OutlinedButton(onClick = onRetry, shape = CircleShape) { Text("Retry") }
        }
      }
    }
    is SectionLoadState.Ready -> {
      if (state.data.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(emptyMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            OutlinedButton(onClick = onRetry, shape = CircleShape) { Text("Refresh") }
          }
        }
      } else {
        content(state.data)
      }
    }
  }
}

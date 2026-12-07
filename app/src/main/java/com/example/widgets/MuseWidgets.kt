package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.MuseAssistActivity
import com.example.R
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseTheme
import com.example.ui.theme.museColors

private fun createLaunchPendingIntent(
  context: Context,
  requestCode: Int,
  targetTab: String,
  prefillPrompt: String? = null,
): PendingIntent {
  val intent = Intent(context, MainActivity::class.java).apply {
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    putExtra(MuseAssistActivity.EXTRA_TARGET_TAB, targetTab)
    if (!prefillPrompt.isNullOrBlank()) {
      putExtra(MuseAssistActivity.EXTRA_PREFILL_PROMPT, prefillPrompt)
    }
  }
  return PendingIntent.getActivity(
    context,
    requestCode,
    intent,
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )
}

private fun createAssistPendingIntent(
  context: Context,
  requestCode: Int,
): PendingIntent {
  val intent = Intent(context, MuseAssistActivity::class.java).apply {
    flags = Intent.FLAG_ACTIVITY_NEW_TASK
  }
  return PendingIntent.getActivity(
    context,
    requestCode,
    intent,
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )
}

class AskBarWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_ask_bar).apply {
        val openAssist = createAssistPendingIntent(context, 100 + id)
        val openVoice = createLaunchPendingIntent(context, 200 + id, "VOICE_CALL")
        val openChat = createLaunchPendingIntent(context, 300 + id, "MAIN_CHAT")
        setOnClickPendingIntent(R.id.widget_ask_root, openAssist)
        setOnClickPendingIntent(R.id.widget_ask_prompt, openAssist)
        setOnClickPendingIntent(R.id.widget_ask_mic, openVoice)
        setOnClickPendingIntent(R.id.widget_ask_send, openChat)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class AvatarWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_avatar).apply {
        val openVoice = createLaunchPendingIntent(context, 400 + id, "VOICE_CALL")
        setOnClickPendingIntent(R.id.widget_avatar_root, openVoice)
        setOnClickPendingIntent(R.id.widget_avatar_image, openVoice)
        setOnClickPendingIntent(R.id.widget_avatar_cta, openVoice)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class FeedWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_feed).apply {
        val openFeed = createLaunchPendingIntent(context, 500 + id, "FEED")
        setOnClickPendingIntent(R.id.widget_feed_root, openFeed)
        setOnClickPendingIntent(R.id.widget_feed_btn, openFeed)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class GoalsWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_goals).apply {
        val openGoals = createLaunchPendingIntent(context, 600 + id, "GOALS")
        val addGoal = createLaunchPendingIntent(
          context,
          700 + id,
          "MAIN_CHAT",
          "Create a new daily goal for me",
        )
        setOnClickPendingIntent(R.id.widget_goals_root, openGoals)
        setOnClickPendingIntent(R.id.widget_goals_btn, addGoal)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class IdeasWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_ideas).apply {
        val openIdeas = createLaunchPendingIntent(context, 800 + id, "IDEAS")
        setOnClickPendingIntent(R.id.widget_ideas_root, openIdeas)
        setOnClickPendingIntent(R.id.widget_ideas_btn, openIdeas)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class SpaceWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      updateSpaceWidget(context, appWidgetManager, id)
    }
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
    appWidgetIds.forEach { prefs.remove(KEY_PREFIX + it) }
    prefs.apply()
  }

  companion object {
    private const val PREFS_NAME = "muse_space_widget_prefs"
    private const val KEY_PREFIX = "space_title_"

    fun saveSpaceName(context: Context, appWidgetId: Int, title: String) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PREFIX + appWidgetId, title.ifBlank { "Muse Space" })
        .apply()
    }

    fun getSpaceName(context: Context, appWidgetId: Int): String {
      return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_PREFIX + appWidgetId, "Muse Space")
        ?: "Muse Space"
    }

    fun updateSpaceWidget(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetId: Int,
    ) {
      val spaceName = getSpaceName(context, appWidgetId)
      val views = RemoteViews(context.packageName, R.layout.widget_space).apply {
        setTextViewText(R.id.widget_space_name, spaceName)
        setTextViewText(R.id.widget_space_sub, "Jump directly into $spaceName on your VM.")
        val openSpace = createLaunchPendingIntent(context, 900 + appWidgetId, "SPACES")
        setOnClickPendingIntent(R.id.widget_space_root, openSpace)
        setOnClickPendingIntent(R.id.widget_space_btn, openSpace)
      }
      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }
}

class ClockWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { id ->
      val views = RemoteViews(context.packageName, R.layout.widget_clock).apply {
        val openChat = createLaunchPendingIntent(context, 1000 + id, "MAIN_CHAT")
        val openAssist = createAssistPendingIntent(context, 1100 + id)
        setOnClickPendingIntent(R.id.widget_clock_root, openChat)
        setOnClickPendingIntent(R.id.widget_clock_ask, openAssist)
      }
      appWidgetManager.updateAppWidget(id, views)
    }
  }
}

class SpaceWidgetConfigureActivity : ComponentActivity() {
  @OptIn(ExperimentalLayoutApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setResult(RESULT_CANCELED)

    val appWidgetId = intent?.extras?.getInt(
      AppWidgetManager.EXTRA_APPWIDGET_ID,
      AppWidgetManager.INVALID_APPWIDGET_ID,
    ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }

    setContent {
      MuseTheme {
        var spaceName by remember { mutableStateOf(SpaceWidgetReceiver.getSpaceName(this, appWidgetId)) }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.museColors.cardWhite,
            shadowElevation = 4.dp,
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(22.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Text(
                text = "Configure Muse Space Widget",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Pick a Space shortcut name to display on your Android home screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedTextField(
                value = spaceName,
                onValueChange = { spaceName = it },
                label = { Text("Space name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf("Daily Work", "Travel Planner", "Research Hub", "Personal Notes").forEach { preset ->
                  Surface(
                    onClick = { spaceName = preset },
                    shape = CircleShape,
                    color = MaterialTheme.museColors.assistantBubbleBg,
                  ) {
                    Text(
                      text = preset,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                  }
                }
              }
              Spacer(Modifier.height(4.dp))
              Button(
                onClick = {
                  val manager = AppWidgetManager.getInstance(this@SpaceWidgetConfigureActivity)
                  SpaceWidgetReceiver.saveSpaceName(this@SpaceWidgetConfigureActivity, appWidgetId, spaceName.trim())
                  SpaceWidgetReceiver.updateSpaceWidget(this@SpaceWidgetConfigureActivity, manager, appWidgetId)
                  setResult(
                    RESULT_OK,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                  )
                  finish()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp),
              ) {
                Text("Add Widget", fontWeight = FontWeight.SemiBold)
              }
              OutlinedButton(
                onClick = { finish() },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Cancel")
              }
            }
          }
        }
      }
    }
  }
}

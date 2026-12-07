package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * Direct launcher shortcut activity opening Muse Live Voice Call (Report: VoiceCallShortcutActivity).
 */
class VoiceCallShortcutActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    startActivity(
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        putExtra(MuseAssistActivity.EXTRA_TARGET_TAB, "VOICE_CALL")
      }
    )
    finish()
  }
}

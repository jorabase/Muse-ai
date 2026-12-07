package com.example.network.workspace

import android.net.Uri
import java.util.UUID
import kotlinx.serialization.Serializable

enum class WorkspaceTab(val label: String) {
  MAIN_CHAT("Main chat"),
  FEED("Feed"),
  IDEAS("Ideas"),
  GOALS("Goals"),
  LIBRARY("Library"),
  SPACES("Spaces"),
  BROWSER_FILES("Cloud browser"),
  TASKS_APPROVALS("Tasks & Approvals"),
  CONNECTORS("Connectors"),
  TRAVEL_SHOP_MAIL("Travel, Shop & Mail"),
  VOICE_CALL("Voice Call"),
  MUSE_PROFILE("Muse Profile"),
  SETTINGS("Settings"),
  SESSION_INSPECTOR("Session & Cookies"),
}

enum class SettingsSubScreen {
  ROOT,
  CONNECTORS,
  CONNECTOR_DETAIL,
  WALLET,
  CREDENTIALS_STORE,
  TRAVELER_DETAILS,
  PERMISSIONS,
  MESSAGING_CHANNELS,
  DEVICES,
  DEVICE_DETAIL,
  NOTIFICATIONS,
  APPEARANCE,
  VOICE_AVATAR,
  VOICE_PICKER,
  APP_LOCK,
  DATA_CONTROLS,
}

enum class ChatRole {
  USER,
  ASSISTANT,
  SYSTEM,
}

@Serializable
data class ChatMediaAttachment(
  val id: String = UUID.randomUUID().toString(),
  val url: String,
  val mimeType: String = "image/png",
  val title: String? = null,
  val vmPath: String? = null,
  val width: Int? = null,
  val height: Int? = null,
) {
  val isImage: Boolean
    get() = mimeType.startsWith("image/", ignoreCase = true) ||
      url.startsWith("data:image/", ignoreCase = true) ||
      url.endsWith(".png", ignoreCase = true) ||
      url.endsWith(".jpg", ignoreCase = true) ||
      url.endsWith(".jpeg", ignoreCase = true) ||
      url.endsWith(".webp", ignoreCase = true) ||
      url.endsWith(".gif", ignoreCase = true) ||
      vmPath?.let { p ->
        p.endsWith(".png", true) || p.endsWith(".jpg", true) || p.endsWith(".jpeg", true) || p.endsWith(".webp", true)
      } == true
}

data class PendingPhotoAttachment(
  val uri: Uri,
  val displayName: String,
  val mimeType: String,
  val byteCount: Int,
)

@Serializable
data class ChatMessageItem(
  val id: String = UUID.randomUUID().toString(),
  val role: ChatRole,
  val text: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val attachments: List<ChatMediaAttachment> = emptyList(),
  val quickReplies: List<String> = emptyList(),
  val reactions: List<String> = emptyList(),
  val shareUrl: String? = null,
  val isStreaming: Boolean = false,
  val isError: Boolean = false,
)

@Serializable
data class ChatSessionSummary(
  val id: String,
  val title: String,
  val snippet: String = "",
  val unreadCount: Int = 0,
  val isPinned: Boolean = false,
  val isArchived: Boolean = false,
  val isPrimary: Boolean = false,
  val isThread: Boolean = false,
  val channel: String? = null,
  val accountUsername: String? = null,
  val canSendMessages: Boolean = true,
  val createdAtMs: Long? = null,
  val updatedAtMs: Long? = null,
)

@Serializable
data class VmFileEntry(
  val name: String,
  val path: String,
  val isDirectory: Boolean = false,
  val sizeBytes: Long? = null,
  val modifiedAtMs: Long? = null,
  val mimeType: String? = null,
) {
  val isImageFile: Boolean
    get() = !isDirectory && (
      name.endsWith(".png", true) ||
        name.endsWith(".jpg", true) ||
        name.endsWith(".jpeg", true) ||
        name.endsWith(".webp", true) ||
        name.endsWith(".gif", true) ||
        mimeType?.startsWith("image/", true) == true
      )
}

@Serializable
data class FeedUnitItem(
  val id: String,
  val title: String,
  val body: String,
  val category: String = "",
  val timestampText: String = "",
  val imageUrl: String? = null,
  val promptAction: String? = null,
  val reaction: String? = null,
)

@Serializable
data class IdeaCardItem(
  val id: String,
  val title: String,
  val description: String,
  val prompt: String,
  val category: String = "",
  val badge: String = "",
)

@Serializable
data class GoalItem(
  val id: String,
  val title: String,
  val description: String = "",
  val status: String = "active",
  val progressPercent: Int? = null,
  val cadence: String = "",
)

@Serializable
data class SpaceItem(
  val id: String,
  val title: String,
  val description: String = "",
  val role: String = "owner",
  val memberCount: Int = 1,
  val sharedFrameUrl: String? = null,
  val coverImageUrl: String? = null,
)

@Serializable
data class ScheduledTaskItem(
  val id: String,
  val title: String,
  val description: String = "",
  val schedule: String = "",
  val status: String = "active",
  val sessionId: String? = null,
)

@Serializable
data class ActivityEntryItem(
  val id: String,
  val title: String,
  val detail: String = "",
  val status: String = "",
  val timestampText: String = "",
)

@Serializable
data class ApprovalItem(
  val id: String,
  val title: String,
  val description: String = "",
  val riskLevel: String = "",
  val target: String = "",
  val status: String = "pending",
)

@Serializable
data class ConnectorItem(
  val id: String,
  val name: String,
  val description: String = "",
  val category: String = "",
  val connected: Boolean = false,
  val authUrl: String? = null,
)

@Serializable
data class ChannelStatusItem(
  val id: String,
  val name: String,
  val connected: Boolean = false,
  val handle: String? = null,
  val statusText: String = "",
)

@Serializable
data class MuseAccountOverview(
  val fullName: String = "",
  val username: String = "",
  val email: String = "",
  val phone: String = "",
  val userId: String = "",
  val avatarUrl: String? = null,
  val planName: String = "",
  val creditsDisplay: String = "",
)

@Serializable
data class InviteInfo(
  val invitesRemaining: Int? = null,
  val inviteCode: String? = null,
  val redeemStatusMessage: String? = null,
  val referralUrl: String? = null,
)

@Serializable
data class TokenUsageInfo(
  val activeModel: String = "",
  val tokensUsed: Long? = null,
  val tokensLimit: Long? = null,
  val contextUsed: Long? = null,
  val contextLimit: Long? = null,
  val periodLabel: String = "",
  val availableModels: List<String> = emptyList(),
)

@Serializable
data class StoredCredentialEntry(
  val id: String = UUID.randomUUID().toString(),
  val website: String,
  val username: String,
  val passwordMasked: String,
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class TravelerProfileData(
  val relationship: String = "You",
  val firstName: String = "",
  val middleName: String = "",
  val lastName: String = "",
  val dateOfBirth: String = "",
  val gender: String = "Unspecified (X)",
  val knownTravelerNumber: String = "",
  val redressNumber: String = "",
  val passportNumber: String = "",
  val issuingCountry: String = "",
  val expirationDate: String = "",
  val loyaltyProgram: String = "",
  val homeAddress: String = "",
  val streetAddress: String = "",
)

data class MuseVoiceOption(
  val name: String,
  val gender: String,
  val accent: String,
  val tone: String,
  val subtitle: String,
)

sealed interface SectionLoadState<out T> {
  data object Idle : SectionLoadState<Nothing>
  data object Loading : SectionLoadState<Nothing>
  data class Ready<T>(val data: T, val notice: String? = null) : SectionLoadState<T>
  data class Error(val message: String) : SectionLoadState<Nothing>
}

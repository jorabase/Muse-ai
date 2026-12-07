package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_session_store")

@Serializable
data class AuraPersistedSession(
  val authChannel: String = "native",
  val frlAccountId: String = "",
  val frlAccessToken: String = "",
  val abraUserId: String = "",
  val abraAccessToken: String = "",
  val refreshToken: String = "",
  val userId: String = "",
  val contactPoint: String = "",
  val region: String = "US",
  val waterfallId: String = "",
  val deviceId: String = "",
  val nodeId: String = "",
  val nativeCsrf: String = "",
  val activeVmId: String = "",
  val activeGatewayUrl: String = "",
  val maxRetryCount: Int = 0,
  val retryAfterMs: Long = 0L,
  val statefulSharingEnabled: Boolean = false,
  val themeMode: String = "system",
  val voiceAutoSpeak: Boolean = true,
) {
  val isAuthenticated: Boolean
    get() = frlAccessToken.isNotBlank() || abraAccessToken.isNotBlank() || frlAccountId.isNotBlank()
}

/**
 * Jetpack DataStore persistence matching `AuraPersistedSessionBinding` and `HatchGatewayPrefsStore`
 * from the Muse APK blueprint.
 */
class AuraSessionStore(context: Context) {
  private val appContext = context.applicationContext
  private val dataStore = appContext.auraDataStore

  val sessionFlow: Flow<AuraPersistedSession> =
    dataStore.data.map { prefs ->
      AuraPersistedSession(
        authChannel = prefs[KEY_AUTH_CHANNEL] ?: "native",
        frlAccountId = prefs[KEY_FRL_ACCOUNT_ID] ?: "",
        frlAccessToken = prefs[KEY_FRL_ACCESS_TOKEN] ?: "",
        abraUserId = prefs[KEY_ABRA_USER_ID] ?: "",
        abraAccessToken = prefs[KEY_ABRA_ACCESS_TOKEN] ?: "",
        refreshToken = prefs[KEY_REFRESH_TOKEN] ?: "",
        userId = prefs[KEY_USER_ID] ?: "",
        contactPoint = prefs[KEY_CONTACT_POINT] ?: "",
        region = prefs[KEY_REGION] ?: "US",
        waterfallId = prefs[KEY_WATERFALL_ID] ?: "",
        deviceId = prefs[KEY_DEVICE_ID] ?: "",
        nodeId = prefs[KEY_NODE_ID] ?: "",
        nativeCsrf = prefs[KEY_NATIVE_CSRF] ?: "",
        activeVmId = prefs[KEY_ACTIVE_VM_ID] ?: "",
        activeGatewayUrl = prefs[KEY_ACTIVE_GATEWAY_URL] ?: "",
        maxRetryCount = prefs[KEY_MAX_RETRY_COUNT] ?: 0,
        retryAfterMs = prefs[KEY_RETRY_AFTER_MS] ?: 0L,
        statefulSharingEnabled = prefs[KEY_STATEFUL_SHARING] ?: false,
        themeMode = prefs[KEY_THEME_MODE] ?: "system",
        voiceAutoSpeak = prefs[KEY_VOICE_AUTO_SPEAK] ?: true,
      )
    }

  suspend fun snapshot(): AuraPersistedSession = sessionFlow.first()

  suspend fun ensureIds(): Triple<String, String, String> {
    var wf = ""
    var dev = ""
    var node = ""
    dataStore.edit { prefs ->
      wf = prefs[KEY_WATERFALL_ID]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().also { prefs[KEY_WATERFALL_ID] = it }
      dev = prefs[KEY_DEVICE_ID]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().also { prefs[KEY_DEVICE_ID] = it }
      node = prefs[KEY_NODE_ID]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().also { prefs[KEY_NODE_ID] = it }
    }
    return Triple(wf, dev, node)
  }

  suspend fun saveAuthCredentials(
    authChannel: String? = null,
    frlAccountId: String? = null,
    frlAccessToken: String? = null,
    abraUserId: String? = null,
    abraAccessToken: String? = null,
    refreshToken: String? = null,
    userId: String? = null,
    contactPoint: String? = null,
    region: String? = null,
    nativeCsrf: String? = null,
  ) {
    dataStore.edit { prefs ->
      if (authChannel != null) prefs[KEY_AUTH_CHANNEL] = authChannel
      if (!frlAccountId.isNullOrBlank()) prefs[KEY_FRL_ACCOUNT_ID] = frlAccountId
      if (!frlAccessToken.isNullOrBlank()) prefs[KEY_FRL_ACCESS_TOKEN] = frlAccessToken
      if (!abraUserId.isNullOrBlank()) prefs[KEY_ABRA_USER_ID] = abraUserId
      if (!abraAccessToken.isNullOrBlank()) prefs[KEY_ABRA_ACCESS_TOKEN] = abraAccessToken
      if (!refreshToken.isNullOrBlank()) prefs[KEY_REFRESH_TOKEN] = refreshToken
      if (!userId.isNullOrBlank()) prefs[KEY_USER_ID] = userId
      if (!contactPoint.isNullOrBlank()) prefs[KEY_CONTACT_POINT] = contactPoint
      if (!region.isNullOrBlank()) prefs[KEY_REGION] = region
      if (nativeCsrf != null) prefs[KEY_NATIVE_CSRF] = nativeCsrf
    }
  }

  suspend fun saveGatewayPrefs(
    vmId: String,
    gatewayUrl: String,
    maxRetryCount: Int,
    retryAfterMs: Long,
  ) {
    dataStore.edit { prefs ->
      prefs[KEY_ACTIVE_VM_ID] = vmId
      prefs[KEY_ACTIVE_GATEWAY_URL] = gatewayUrl
      prefs[KEY_MAX_RETRY_COUNT] = maxRetryCount
      prefs[KEY_RETRY_AFTER_MS] = retryAfterMs
    }
  }

  suspend fun saveStatefulSharing(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[KEY_STATEFUL_SHARING] = enabled }
  }

  suspend fun saveThemeMode(mode: String) {
    dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode }
  }

  suspend fun saveVoiceAutoSpeak(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[KEY_VOICE_AUTO_SPEAK] = enabled }
  }

  suspend fun setAuthChannel(channel: String) {
    dataStore.edit { prefs -> prefs[KEY_AUTH_CHANNEL] = channel }
  }

  suspend fun clearAuthSession() {
    dataStore.edit { prefs ->
      prefs.remove(KEY_FRL_ACCOUNT_ID)
      prefs.remove(KEY_FRL_ACCESS_TOKEN)
      prefs.remove(KEY_ABRA_USER_ID)
      prefs.remove(KEY_ABRA_ACCESS_TOKEN)
      prefs.remove(KEY_REFRESH_TOKEN)
      prefs.remove(KEY_USER_ID)
      prefs.remove(KEY_NATIVE_CSRF)
      prefs.remove(KEY_ACTIVE_VM_ID)
      prefs.remove(KEY_ACTIVE_GATEWAY_URL)
      prefs.remove(KEY_MAX_RETRY_COUNT)
      prefs.remove(KEY_RETRY_AFTER_MS)
      prefs[KEY_WATERFALL_ID] = UUID.randomUUID().toString()
    }
  }

  companion object {
    private val KEY_AUTH_CHANNEL = stringPreferencesKey("auth_channel")
    private val KEY_FRL_ACCOUNT_ID = stringPreferencesKey("frl_account_id")
    private val KEY_FRL_ACCESS_TOKEN = stringPreferencesKey("frl_access_token")
    private val KEY_ABRA_USER_ID = stringPreferencesKey("abra_user_id")
    private val KEY_ABRA_ACCESS_TOKEN = stringPreferencesKey("abra_access_token")
    private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    private val KEY_USER_ID = stringPreferencesKey("user_id")
    private val KEY_CONTACT_POINT = stringPreferencesKey("contact_point")
    private val KEY_REGION = stringPreferencesKey("region")
    private val KEY_WATERFALL_ID = stringPreferencesKey("waterfall_id")
    private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
    private val KEY_NODE_ID = stringPreferencesKey("node_id")
    private val KEY_NATIVE_CSRF = stringPreferencesKey("native_csrf")
    private val KEY_ACTIVE_VM_ID = stringPreferencesKey("active_vm_id")
    private val KEY_ACTIVE_GATEWAY_URL = stringPreferencesKey("active_gateway_url")
    private val KEY_MAX_RETRY_COUNT = intPreferencesKey("max_retry_count")
    private val KEY_RETRY_AFTER_MS = longPreferencesKey("retry_after_ms")
    private val KEY_STATEFUL_SHARING = booleanPreferencesKey("stateful_sharing_enabled")
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
  }
}

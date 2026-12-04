package com.example

import com.example.network.ConfirmOtpResponse
import com.example.network.SendOtpResponse
import com.example.network.VmWakeRequest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseAuthUnitTest {

  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

  @Test
  fun `okhttp cookie matches muse and meta domains accurately`() {
    val museUrl = "https://muse.ai/".toHttpUrl()
    val metaUrl = "https://auth.meta.com/hatch/session/bootstrap/".toHttpUrl()

    val csrfCookie =
      Cookie.parse(
        museUrl,
        "hatch_native_auth_csrf=csrf_abc_123; Path=/; Domain=muse.ai; Secure; HttpOnly",
      )
    val metaCookie =
      Cookie.parse(
        metaUrl,
        "meta_csrf=meta_xyz_999; Path=/; Secure; HttpOnly",
      )

    assertNotNull(csrfCookie)
    assertNotNull(metaCookie)
    assertTrue(csrfCookie!!.matches("https://muse.ai/api/auth/native/send-otp".toHttpUrl()))
    assertFalse(csrfCookie.matches(metaUrl))
    assertTrue(metaCookie!!.matches("https://auth.meta.com/oidc/callback/?code=1&state=2".toHttpUrl()))
    assertFalse(metaCookie.matches(museUrl))
  }

  @Test
  fun `kotlinx serialization parses muse send-otp confirm-otp and vm-wake payloads`() {
    val sendOtpJson =
      """{"registration_state":"otp_sent","password_login_available":false,"flow":"login","has_muse_account":true}"""
    val parsedSend = json.decodeFromString<SendOtpResponse>(sendOtpJson)
    assertEquals("otp_sent", parsedSend.registrationState)
    assertEquals(false, parsedSend.passwordLoginAvailable)
    assertEquals("login", parsedSend.flow)
    assertEquals(true, parsedSend.hasMuseAccount)

    val confirmJson =
      """{"redirect_to":"https://muse.ai/","auth_meta_session":{"frl_access_token":"tok_live","frl_account_id":"123456789"}}"""
    val parsedConfirm = json.decodeFromString<ConfirmOtpResponse>(confirmJson)
    assertNotNull(parsedConfirm.authMetaSession)
    assertEquals("tok_live", parsedConfirm.authMetaSession?.frlAccessToken)
    assertEquals("123456789", parsedConfirm.authMetaSession?.frlAccountId)

    val wakeJson =
      json.encodeToString(
        VmWakeRequest(
          vmId = "vm-1",
          retryCount = 0,
          connectAttemptId = "conn-1",
          wakeTrigger = "mount",
          openId = "open-1",
          awayMs = 0L,
        )
      )
    assertTrue(wakeJson.contains(""""wake_trigger":"mount""""))
  }
}

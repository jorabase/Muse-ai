package com.example

import com.example.network.auth.HatchAuthProblem
import com.example.network.auth.HatchProblemJson
import com.example.network.auth.NativeLoginStep
import com.example.network.auth.StefiHatchPath
import com.example.network.hatch.VmMediaFetcher
import com.example.network.workspace.MuseGraphQLClient
import com.example.network.workspace.MuseJsonParsers
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseProtocolUnitTest {

  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun chatHistoryParserExtractsGeneratedImagesFromPresentationsAndMarkdownAndVmPaths() {
    val payload = """
      {
        "messages": [
          {
            "id": "m1",
            "role": "assistant",
            "content": [
              {"type": "text", "text": "Here is your generated observatory image:\n![Obs](https://scontent.xx.fbcdn.net/obs_1.png)"},
              {"type": "image_url", "image_url": {"url": "https://scontent.xx.fbcdn.net/obs_2.webp"}},
              {"type": "tool_result", "content": "{\"output_path\":\"artifacts/render_7.png\"}"}
            ],
            "presentations": [
              {"type": "image", "file_path": "/tmp/generated_observatory.png", "mime_type": "image/png"}
            ],
            "artifacts": [
              {"b64_json": "iVBORw0KGgo=", "mime_type": "image/png"}
            ],
            "quick_replies": ["Make it starry night", "Try watercolor"]
          },
          {
            "id": "m2",
            "role": "user",
            "text": "Looks great!",
            "reactions": ["❤️"]
          }
        ]
      }
    """.trimIndent()

    val messages = MuseJsonParsers.parseChatHistory(json.parseToJsonElement(payload))
    assertEquals(2, messages.size)
    val msg = messages.first()
    assertEquals(5, msg.attachments.size)
    assertTrue(msg.attachments.any { it.url == "https://scontent.xx.fbcdn.net/obs_1.png" })
    assertTrue(msg.attachments.any { it.url == "https://scontent.xx.fbcdn.net/obs_2.webp" })
    assertTrue(msg.attachments.any { it.url.startsWith("muse-vm://fs?path=") && it.vmPath == "/tmp/generated_observatory.png" })
    assertTrue(msg.attachments.any { it.url.startsWith("muse-vm://fs?path=") && it.vmPath == "artifacts/render_7.png" })
    assertTrue(msg.attachments.any { it.url.startsWith("data:image/png;base64,") })
    assertEquals(listOf("Make it starry night", "Try watercolor"), msg.quickReplies)
    assertTrue(msg.reactions.isEmpty())
    assertEquals(listOf("❤️"), messages[1].reactions)
  }

  @Test
  fun vmMediaFetcherExtractsRelativeAndQueryPaths() {
    assertEquals(
      "/tmp/generated_observatory.png",
      VmMediaFetcher.extractVmFsPath("muse-vm://fs?path=%2Ftmp%2Fgenerated_observatory.png"),
    )
    assertEquals(
      "artifacts/pic.webp",
      VmMediaFetcher.extractVmFsPath("/fs/read?path=artifacts%2Fpic.webp"),
    )
    assertEquals(
      "artifacts/out.png",
      VmMediaFetcher.extractVmFsPath("artifacts/out.png"),
    )
    assertNull(VmMediaFetcher.extractVmFsPath("https://scontent.xx.fbcdn.net/pic.png"))
  }

  @Test
  fun sessionSorterPlacesPinnedFirstThenRecent() {
    val payload = """
      {
        "sessions": [
          {"session_id": "s_old", "title": "Old", "updated_at_ms": 1000, "pinned": false},
          {"session_id": "s_pin", "title": "Pinned", "updated_at_ms": 500, "is_pinned": true},
          {"session_id": "s_new", "title": "Recent", "updated_at_ms": 3000, "pinned": false}
        ],
        "next_cursor": "cursor_abc"
      }
    """.trimIndent()

    val (list, cursor) = MuseJsonParsers.parseSessionsPage(json.parseToJsonElement(payload))
    assertEquals("cursor_abc", cursor)
    assertEquals(listOf("s_pin", "s_new", "s_old"), list.map { it.id })
  }

  @Test
  fun authEnumsAndProblemMapperMatchBlueprint() {
    assertEquals(15, NativeLoginStep.entries.size)
    assertEquals("/hatch/auth/send_otp", StefiHatchPath.AuthSendOtp.path)
    assertEquals("4031729182130553690036888407", MuseGraphQLClient.DOC_REGISTER_PUSH_TOKEN)

    val checkpoint = HatchAuthProblem.fromProblemJson(
      403,
      HatchProblemJson(type = "CheckpointRequired", checkpointUrl = "https://auth.meta.com/checkpoint"),
      "{}",
    )
    assertTrue(checkpoint is HatchAuthProblem.CheckpointRequired)

    val invalidCode = HatchAuthProblem.fromProblemJson(
      400,
      HatchProblemJson(type = "invalidCode", detail = "Wrong OTP"),
      "{}",
    )
    assertTrue(invalidCode is HatchAuthProblem.InvalidCode)
  }
}

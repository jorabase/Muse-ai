package com.example.network.hatch

import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import com.example.network.auth.HatchAuthRepository
import java.io.IOException
import java.net.URLEncoder
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Buffer

/**
 * Custom Coil Fetcher resolving Confidential VM generated images & local artifacts:
 * - `data:image/<mime>;base64,<payload>` inline image payloads
 * - `muse-vm://fs?path=/...` or `/fs/read?path=...` via encrypted Noise RPC `HatchGatewayClient.callBytes`
 * - VM relative paths (`/files/...`, `/artifacts/...`, `/tmp/...`, `/home/...`) via Noise RPC
 */
class VmMediaFetcher private constructor(
  private val rawUri: String,
  private val options: Options,
  private val gatewayClient: HatchGatewayClient,
  private val authRepository: HatchAuthRepository,
) : Fetcher {

  override suspend fun fetch(): FetchResult {
    // 1. Handle inline base64 data URI directly
    if (rawUri.startsWith("data:", ignoreCase = true)) {
      val commaIdx = rawUri.indexOf(',')
      if (commaIdx < 0) throw IOException("Malformed data URI")
      val meta = rawUri.substring(5, commaIdx)
      val mime = meta.substringBefore(';').ifBlank { "image/png" }
      val base64Body = rawUri.substring(commaIdx + 1)
      val decoded = Base64.decode(base64Body, Base64.DEFAULT)
      val buffer = Buffer().write(decoded)
      return SourceResult(
        source = ImageSource(buffer, options.context),
        mimeType = mime,
        dataSource = DataSource.MEMORY,
      )
    }

    // 2. Resolve VM filesystem path or gateway-relative path
    val rpcPath = resolveVmRpcPath(rawUri)
    val (bytes, headers) = gatewayClient.callBytes(
      verb = "GET",
      path = rpcPath,
      timeoutMs = 30_000L,
    )

    // Check if /fs/read returned JSON envelope wrapping base64 bytes
    val headerMime = headers.firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value
    val finalBytes: ByteArray
    val finalMime: String?

    if (headerMime?.contains("application/json", ignoreCase = true) == true || looksLikeJsonEnvelope(bytes)) {
      val text = bytes.toString(Charsets.UTF_8)
      val obj = runCatching { authRepository.jsonCodec.parseToJsonElement(text).jsonObject }.getOrNull()
      val b64 = obj?.let {
        it["content_base64"]?.jsonPrimitive?.contentOrNull
          ?: it["b64_json"]?.jsonPrimitive?.contentOrNull
          ?: it["data"]?.jsonPrimitive?.contentOrNull
          ?: it["content"]?.jsonPrimitive?.contentOrNull
      }
      if (!b64.isNullOrBlank()) {
        val cleanB64 = if (b64.startsWith("data:", true)) b64.substringAfter(',') else b64
        finalBytes = Base64.decode(cleanB64, Base64.DEFAULT)
        finalMime = obj["mime_type"]?.jsonPrimitive?.contentOrNull ?: guessMime(rawUri)
      } else {
        throw IOException("VM file $rpcPath returned JSON instead of binary image")
      }
    } else {
      finalBytes = bytes
      finalMime = headerMime?.substringBefore(';')?.takeIf { it.startsWith("image/", true) } ?: guessMime(rawUri)
    }

    if (finalBytes.isEmpty()) {
      throw IOException("Empty image payload from $rpcPath")
    }

    val buffer = Buffer().write(finalBytes)
    return SourceResult(
      source = ImageSource(buffer, options.context),
      mimeType = finalMime,
      dataSource = DataSource.NETWORK,
    )
  }

  private fun looksLikeJsonEnvelope(bytes: ByteArray): Boolean {
    if (bytes.size < 2) return false
    var idx = 0
    while (idx < bytes.size && idx < 16 && bytes[idx].toInt().toChar().isWhitespace()) idx++
    return idx < bytes.size && bytes[idx] == '{'.code.toByte()
  }

  private fun resolveVmRpcPath(input: String): String {
    if (input.startsWith("muse-vm://", ignoreCase = true)) {
      val parsed = Uri.parse(input)
      val host = parsed.host.orEmpty()
      val fsPath = parsed.getQueryParameter("path")
      return when {
        host == "fs" && !fsPath.isNullOrBlank() ->
          "/fs/read?path=${URLEncoder.encode(fsPath, "UTF-8")}"
        host == "rpc" && !parsed.path.isNullOrBlank() -> {
          val q = parsed.encodedQuery?.let { "?$it" } ?: ""
          "${parsed.path}$q"
        }
        else -> {
          val p = parsed.path ?: "/"
          val q = parsed.encodedQuery?.let { "?$it" } ?: ""
          if (p.startsWith("/fs/read") || p.startsWith("/files/") || p.startsWith("/api/")) "$p$q"
          else "/fs/read?path=${URLEncoder.encode(p, "UTF-8")}"
        }
      }
    }
    if (input.startsWith("/fs/read") || input.startsWith("/files/") || input.startsWith("/api/files/")) {
      return input
    }
    return "/fs/read?path=${URLEncoder.encode(input, "UTF-8")}"
  }

  private fun guessMime(path: String): String {
    val lower = path.lowercase()
    return when {
      lower.contains(".jpg") || lower.contains(".jpeg") -> "image/jpeg"
      lower.contains(".webp") -> "image/webp"
      lower.contains(".gif") -> "image/gif"
      else -> "image/png"
    }
  }

  class UriFactory(
    private val gatewayClient: HatchGatewayClient,
    private val authRepository: HatchAuthRepository,
  ) : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
      val s = data.toString()
      return if (shouldIntercept(s)) VmMediaFetcher(s, options, gatewayClient, authRepository) else null
    }
  }

  class StringFactory(
    private val gatewayClient: HatchGatewayClient,
    private val authRepository: HatchAuthRepository,
  ) : Fetcher.Factory<String> {
    override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? {
      return if (shouldIntercept(data)) VmMediaFetcher(data, options, gatewayClient, authRepository) else null
    }
  }

  companion object {
    fun shouldIntercept(value: String): Boolean {
      return value.startsWith("muse-vm://", ignoreCase = true) ||
        value.startsWith("data:image/", ignoreCase = true) ||
        value.startsWith("/fs/read", ignoreCase = true) ||
        value.startsWith("/files/", ignoreCase = true) ||
        value.startsWith("/api/files/", ignoreCase = true) ||
        value.startsWith("/tmp/", ignoreCase = true) ||
        value.startsWith("/home/", ignoreCase = true) ||
        value.startsWith("/workspace/", ignoreCase = true) ||
        value.startsWith("/artifacts/", ignoreCase = true)
    }

    fun toVmUri(vmFilePath: String): String {
      val clean = vmFilePath.trim()
      return when {
        clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
        clean.startsWith("data:", true) -> clean
        clean.startsWith("muse-vm://", true) -> clean
        clean.startsWith("/api/files/", true) -> "https://muse.ai$clean"
        clean.startsWith("/fs/read", true) -> "muse-vm://rpc$clean"
        else -> "muse-vm://fs?path=${URLEncoder.encode(clean, "UTF-8")}"
      }
    }
  }
}

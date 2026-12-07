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
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Buffer

/**
 * Custom Coil Fetcher resolving Confidential VM generated images & local artifacts:
 * - `data:image/<mime>;base64,<payload>` inline image payloads
 * - `muse-vm://fs?path=/...` or `/fs/read` via encrypted Noise RPC `POST /fs/read`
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

    // 2. Resolve VM filesystem path via POST /fs/read or direct gateway RPC path
    val fsPath = extractVmFsPath(rawUri)
    val (bytes, headers) = if (fsPath != null) {
      val payload = """{"path":${jsonQuote(fsPath)}}""".toByteArray(Charsets.UTF_8)
      try {
        gatewayClient.callBytes(
          verb = "POST",
          path = "/fs/read",
          bodyBytes = payload,
          timeoutMs = 30_000L,
        )
      } catch (e: HatchGatewayException) {
        if (e.status == 404 || e.status == 405) {
          gatewayClient.callBytes(
            verb = "GET",
            path = "/fs/read?path=${URLEncoder.encode(fsPath, "UTF-8")}",
            timeoutMs = 30_000L,
          )
        } else {
          throw e
        }
      }
    } else {
      val rpcPath = resolveDirectRpcPath(rawUri)
      try {
        gatewayClient.callBytes(
          verb = "GET",
          path = rpcPath,
          timeoutMs = 30_000L,
        )
      } catch (e: HatchGatewayException) {
        if (e.status == 403 || e.status == 405) {
          gatewayClient.callBytes(
            verb = "POST",
            path = rpcPath,
            bodyBytes = "{}".toByteArray(Charsets.UTF_8),
            timeoutMs = 30_000L,
          )
        } else {
          throw e
        }
      }
    }

    // Check if /fs/read returned JSON envelope wrapping base64 bytes
    val headerMime = headers.firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value
    val finalBytes: ByteArray
    val finalMime: String?

    if (headerMime?.contains("application/json", ignoreCase = true) == true || looksLikeJsonEnvelope(bytes)) {
      val text = bytes.toString(Charsets.UTF_8)
      val rootEl = runCatching { authRepository.jsonCodec.parseToJsonElement(text) }.getOrNull()
      val (b64, parsedMime) = extractBase64Payload(rootEl)
      if (!b64.isNullOrBlank()) {
        val cleanB64 = if (b64.startsWith("data:", true)) b64.substringAfter(',') else b64
        finalBytes = Base64.decode(cleanB64, Base64.DEFAULT)
        finalMime = parsedMime ?: guessMime(rawUri)
      } else {
        throw IOException("VM file ${fsPath ?: rawUri} returned JSON without image base64 payload")
      }
    } else {
      finalBytes = bytes
      finalMime = headerMime?.substringBefore(';')?.takeIf { it.startsWith("image/", true) } ?: guessMime(rawUri)
    }

    if (finalBytes.isEmpty()) {
      throw IOException("Empty image payload from ${fsPath ?: rawUri}")
    }

    val buffer = Buffer().write(finalBytes)
    return SourceResult(
      source = ImageSource(buffer, options.context),
      mimeType = finalMime,
      dataSource = DataSource.NETWORK,
    )
  }

  private fun extractBase64Payload(element: JsonElement?, depth: Int = 0): Pair<String?, String?> {
    if (element == null || depth > 4 || element !is JsonObject) return null to null
    val mime = element["mime_type"]?.jsonPrimitive?.contentOrNull
      ?: element["mimeType"]?.jsonPrimitive?.contentOrNull
    val directB64 = element["content_base64"]?.jsonPrimitive?.contentOrNull
      ?: element["b64_json"]?.jsonPrimitive?.contentOrNull
      ?: element["bytes_base64"]?.jsonPrimitive?.contentOrNull
      ?: element["image_base64"]?.jsonPrimitive?.contentOrNull
      ?: element["data"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
      ?: element["content"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }

    if (!directB64.isNullOrBlank()) {
      return directB64 to mime
    }

    for (nestedKey in listOf("result", "file", "data", "payload")) {
      val child = element[nestedKey]
      if (child != null) {
        val (found, foundMime) = extractBase64Payload(child, depth + 1)
        if (!found.isNullOrBlank()) return found to (foundMime ?: mime)
      }
    }
    return null to mime
  }

  private fun looksLikeJsonEnvelope(bytes: ByteArray): Boolean {
    if (bytes.size < 2) return false
    var idx = 0
    while (idx < bytes.size && idx < 16 && bytes[idx].toInt().toChar().isWhitespace()) idx++
    return idx < bytes.size && bytes[idx] == '{'.code.toByte()
  }

  private fun resolveDirectRpcPath(input: String): String {
    if (input.startsWith("muse-vm://", ignoreCase = true)) {
      val parsed = URI(input)
      val p = parsed.path ?: "/"
      val q = parsed.rawQuery?.let { "?$it" } ?: ""
      return "$p$q"
    }
    return input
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

  private fun jsonQuote(value: String): String =
    buildString {
      append('"')
      for (c in value) {
        when (c) {
          '"' -> append("\\\"")
          '\\' -> append("\\\\")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(c)
        }
      }
      append('"')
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
      val trimmed = value.trim()
      if (trimmed.isEmpty()) return false
      if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return false
      }
      val lower = trimmed.lowercase().substringBefore('?')
      return trimmed.startsWith("muse-vm://", ignoreCase = true) ||
        trimmed.startsWith("data:image/", ignoreCase = true) ||
        trimmed.startsWith("/fs/read", ignoreCase = true) ||
        trimmed.startsWith("/files/", ignoreCase = true) ||
        trimmed.startsWith("/api/files/", ignoreCase = true) ||
        trimmed.startsWith("/tmp/", ignoreCase = true) ||
        trimmed.startsWith("/home/", ignoreCase = true) ||
        trimmed.startsWith("/workspace/", ignoreCase = true) ||
        trimmed.startsWith("/artifacts/", ignoreCase = true) ||
        trimmed.startsWith("artifacts/", ignoreCase = true) ||
        lower.endsWith(".png") ||
        lower.endsWith(".jpg") ||
        lower.endsWith(".jpeg") ||
        lower.endsWith(".webp") ||
        lower.endsWith(".gif")
    }

    /**
     * Extracts the VM filesystem path to pass in `POST /fs/read` JSON body `{"path": ...}`.
     * Returns null when the URI targets a direct HTTP-like RPC endpoint (`/files/...` or `/api/files/...`).
     */
    fun extractVmFsPath(input: String): String? {
      val clean = input.trim()
      if (clean.isEmpty() ||
        clean.startsWith("http://", ignoreCase = true) ||
        clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("data:", ignoreCase = true)
      ) {
        return null
      }
      if (clean.startsWith("muse-vm://", ignoreCase = true)) {
        val parsed = runCatching { URI(clean) }.getOrNull() ?: return clean
        val host = parsed.host.orEmpty()
        val query = parsed.rawQuery.orEmpty()
        val queryPath = query.split('&')
          .firstOrNull { it.startsWith("path=") }
          ?.substringAfter("path=")
          ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        return when {
          host == "fs" && !queryPath.isNullOrBlank() -> queryPath
          host == "rpc" && parsed.path?.startsWith("/fs/read") == true && !queryPath.isNullOrBlank() -> queryPath
          host == "rpc" && !parsed.path.isNullOrBlank() -> null
          !queryPath.isNullOrBlank() -> queryPath
          else -> parsed.path?.takeUnless { it.startsWith("/files/") || it.startsWith("/api/") }
        }
      }
      if (clean.startsWith("/fs/read", ignoreCase = true)) {
        val q = clean.substringAfter('?', "")
        val pathParam = q.split('&')
          .firstOrNull { it.startsWith("path=") }
          ?.substringAfter("path=")
          ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        return pathParam?.ifBlank { null }
      }
      if (clean.startsWith("/files/", ignoreCase = true) || clean.startsWith("/api/files/", ignoreCase = true)) {
        return null
      }
      return clean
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

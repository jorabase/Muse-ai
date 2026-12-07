package com.example.network.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import com.example.network.HttpInspectorEntry
import com.example.network.InspectorHeader
import com.example.network.auth.HatchAuthRepository
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString

sealed interface VoiceCallConnectionState {
  data object Idle : VoiceCallConnectionState
  data object Connecting : VoiceCallConnectionState
  data object Live : VoiceCallConnectionState
  data class Error(val message: String) : VoiceCallConnectionState
}

/**
 * Full-duplex Voice ASR WebSocket client (`wss://shortwave.facebook.com/voyager/v1/asr/duplex`)
 * paired with real Android `AudioRecord` PCM capture (16kHz mono 16-bit) and `TextToSpeech` playback.
 */
class MuseVoiceAsrClient(
  private val context: Context,
  private val authRepository: HatchAuthRepository,
) {
  private val _connectionState = MutableStateFlow<VoiceCallConnectionState>(VoiceCallConnectionState.Idle)
  val connectionState: StateFlow<VoiceCallConnectionState> = _connectionState.asStateFlow()

  private val _liveTranscript = MutableStateFlow("")
  val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

  private val _micLevel = MutableStateFlow(0f)
  val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private var webSocket: WebSocket? = null
  private val isSocketOpen = AtomicBoolean(false)
  private var recordJob: Job? = null
  private var audioRecord: AudioRecord? = null
  private var tts: TextToSpeech? = null
  private var ttsReady = false

  init {
    tts = TextToSpeech(context.applicationContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        tts?.language = Locale.getDefault()
        ttsReady = true
      }
    }
  }

  @SuppressLint("MissingPermission")
  fun startDuplexSession(
    scope: CoroutineScope,
    onFinalTranscript: (String) -> Unit,
  ) {
    stopSession()
    _connectionState.value = VoiceCallConnectionState.Connecting
    _liveTranscript.value = ""

    val token = authRepository.currentAbraToken()
    val reqBuilder = Request.Builder()
      .url(SHORTWAVE_ASR_WSS_URL)
      .header("Origin", "https://muse.ai")
    if (!token.isNullOrBlank()) {
      reqBuilder.header("Authorization", "Bearer $token")
    }

    val startNs = System.nanoTime()
    isSocketOpen.set(false)
    webSocket = authRepository.httpClient.newWebSocket(
      reqBuilder.build(),
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          isSocketOpen.set(true)
          _connectionState.value = VoiceCallConnectionState.Live
          val initFrame = """{"type":"start","encoding":"LINEAR16","sample_rate_hz":16000,"language":"${Locale.getDefault().toLanguageTag()}"}"""
          val sentInit = webSocket.send(initFrame)
          recordInspector("OPEN", 101, "Connected to Voyager ASR", (System.nanoTime() - startNs) / 1_000_000L, initFrame, null)
          if (sentInit) {
            startAudioCaptureLoop(scope, webSocket)
          } else {
            isSocketOpen.set(false)
          }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          recordInspector("RECV", 200, "ASR Transcript", 0L, null, text)
          val parsed = runCatching { authRepository.jsonCodec.parseToJsonElement(text) as? JsonObject }.getOrNull()
          val transcript = parsed?.let {
            it["transcript"]?.jsonPrimitive?.contentOrNull
              ?: it["text"]?.jsonPrimitive?.contentOrNull
              ?: it["hypothesis"]?.jsonPrimitive?.contentOrNull
          }
          val isFinal = parsed?.get("is_final")?.jsonPrimitive?.contentOrNull == "true" ||
            parsed?.get("final")?.jsonPrimitive?.contentOrNull == "true"

          if (!transcript.isNullOrBlank()) {
            _liveTranscript.value = transcript
            if (isFinal) {
              onFinalTranscript(transcript)
            }
          }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
          val asText = bytes.utf8()
          if (asText.contains("{")) {
            onMessage(webSocket, asText)
          }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
          isSocketOpen.set(false)
          stopAudioOnly()
          runCatching { webSocket.close(code, reason) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          isSocketOpen.set(false)
          val msg = "Voice ASR connection error${response?.code?.let { " (HTTP $it)" } ?: ""}: ${t.message ?: t.javaClass.simpleName}"
          _connectionState.value = VoiceCallConnectionState.Error(msg)
          recordInspector("ERR", response?.code, msg, (System.nanoTime() - startNs) / 1_000_000L, null, t.stackTraceToString().take(800))
          stopAudioOnly()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          isSocketOpen.set(false)
          if (_connectionState.value !is VoiceCallConnectionState.Error) {
            _connectionState.value = VoiceCallConnectionState.Idle
          }
          stopAudioOnly()
        }
      },
    )
  }

  @SuppressLint("MissingPermission")
  private fun startAudioCaptureLoop(scope: CoroutineScope, ws: WebSocket) {
    val sampleRate = 16_000
    val minBuf = AudioRecord.getMinBufferSize(
      sampleRate,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(3200)

    recordJob = scope.launch(Dispatchers.IO) {
      val recorder = runCatching {
        AudioRecord(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          sampleRate,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          minBuf,
        )
      }.getOrNull()

      if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
        _connectionState.value = VoiceCallConnectionState.Error("Microphone hardware unavailable.")
        recorder?.release()
        return@launch
      }

      audioRecord = recorder
      val pcmBuffer = ByteArray(1600) // ~50ms @ 16kHz 16-bit mono
      delay(150L)
      if (!isActive || !isSocketOpen.get()) {
        recorder.release()
        audioRecord = null
        return@launch
      }
      runCatching { recorder.startRecording() }

      try {
        while (isActive && isSocketOpen.get() && _connectionState.value is VoiceCallConnectionState.Live) {
          val read = recorder.read(pcmBuffer, 0, pcmBuffer.size)
          if (read > 0) {
            if (_isMuted.value) {
              _micLevel.value = 0f
            } else {
              var peak = 0
              var i = 0
              while (i + 1 < read) {
                val sample = ((pcmBuffer[i + 1].toInt() shl 8) or (pcmBuffer[i].toInt() and 0xFF)).toShort().toInt()
                val abs = kotlin.math.abs(sample)
                if (abs > peak) peak = abs
                i += 2
              }
              _micLevel.value = (peak / 32768f).coerceIn(0f, 1f)
              if (!isSocketOpen.get() || !ws.send(pcmBuffer.copyOf(read).toByteString())) {
                isSocketOpen.set(false)
                break
              }
            }
          }
        }
      } finally {
        stopAudioOnly()
      }
    }
  }

  fun setMuted(muted: Boolean) {
    _isMuted.value = muted
    if (muted) _micLevel.value = 0f
  }

  fun speakAssistantReply(text: String) {
    if (!ttsReady || text.isBlank()) return
    tts?.speak(text.take(2000), TextToSpeech.QUEUE_FLUSH, null, "muse_voice_${System.currentTimeMillis()}")
  }

  fun stopSpeaking() {
    runCatching { tts?.stop() }
  }

  fun stopSession() {
    val wasOpen = isSocketOpen.getAndSet(false)
    stopAudioOnly()
    runCatching {
      if (wasOpen) {
        webSocket?.send("""{"type":"stop"}""")
      }
      webSocket?.close(1000, "call_ended")
    }
    webSocket = null
    _connectionState.value = VoiceCallConnectionState.Idle
    _micLevel.value = 0f
  }

  fun release() {
    stopSession()
    runCatching {
      tts?.stop()
      tts?.shutdown()
    }
    tts = null
  }

  private fun stopAudioOnly() {
    recordJob?.cancel()
    recordJob = null
    runCatching {
      audioRecord?.stop()
      audioRecord?.release()
    }
    audioRecord = null
    _micLevel.value = 0f
  }

  private fun recordInspector(
    op: String,
    code: Int?,
    status: String,
    durationMs: Long,
    reqBody: String?,
    respBody: String?,
  ) {
    authRepository.inspectorStore.record { seq ->
      HttpInspectorEntry(
        sequence = seq,
        method = "ASR $op",
        url = SHORTWAVE_ASR_WSS_URL,
        host = "shortwave.facebook.com",
        path = "/voyager/v1/asr/duplex",
        statusCode = code,
        statusMessage = status,
        durationMs = durationMs,
        requestHeaders = listOf(InspectorHeader("Origin", "https://muse.ai")),
        requestBody = reqBody,
        responseHeaders = emptyList(),
        responseBody = respBody,
        errorMessage = if (op == "ERR") status else null,
      )
    }
  }

  companion object {
    const val SHORTWAVE_ASR_WSS_URL = "wss://shortwave.facebook.com/voyager/v1/asr/duplex"
  }
}

package com.ayach.rafiq.live

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Token counts reported by one usageMetadata message, split by modality. */
data class Usage(val inAudio: Int, val inText: Int, val outAudio: Int, val outText: Int)

interface LiveListener {
    fun onReady()
    fun onAudio(pcm24k: ByteArray)
    fun onInterrupted()
    fun onTurnComplete()
    fun onUserText(text: String)
    fun onModelText(text: String)
    fun onUsage(usage: Usage)
    fun onError(message: String)
    fun onClosed(reason: String)
}

/**
 * Minimal Gemini Live API client over the raw WebSocket protocol
 * (same message shapes the official @google/genai SDK sends for the Gemini Developer API).
 */
class GeminiLiveClient(
    private val apiKey: String,
    private val model: String,
    private val voice: String,
    private val persona: String,
    private val listener: LiveListener,
) {
    private val http = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private var ws: WebSocket? = null
    @Volatile private var ready = false
    @Volatile private var closedByUs = false

    fun connect() {
        val url = "wss://generativelanguage.googleapis.com/ws/" +
            "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        ws = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setupMessage().toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) = handle(text)
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = handle(bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                ready = false
                if (!closedByUs) listener.onClosed(if (reason.isNotBlank()) "$reason ($code)" else "رمز $code")
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ready = false
                if (closedByUs) return
                val code = response?.code?.let { " (HTTP $it)" } ?: ""
                listener.onError((t.message ?: t.javaClass.simpleName) + code)
            }
        })
    }

    private fun setupMessage(): JSONObject {
        val modelName = if (model.startsWith("models/")) model else "models/$model"
        val speech = JSONObject().put(
            "voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice))
        )
        val setup = JSONObject()
            .put("model", modelName)
            .put(
                "generationConfig", JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", speech)
            )
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", persona))))
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
        return JSONObject().put("setup", setup)
    }

    /** Sends 16 kHz mono PCM16 little-endian audio. Ignored until the session is ready. */
    fun sendAudio(pcm16k: ByteArray) {
        if (!ready) return
        val data = Base64.encodeToString(pcm16k, Base64.NO_WRAP)
        val msg = JSONObject().put(
            "realtimeInput", JSONObject().put(
                "audio", JSONObject().put("data", data).put("mimeType", "audio/pcm;rate=16000")
            )
        )
        ws?.send(msg.toString())
    }

    /** Sends a text turn (used to let the companion greet first). */
    fun sendText(text: String) {
        val turn = JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", text)))
        val msg = JSONObject().put(
            "clientContent", JSONObject().put("turns", JSONArray().put(turn)).put("turnComplete", true)
        )
        ws?.send(msg.toString())
    }

    fun close() {
        closedByUs = true
        ready = false
        ws?.close(1000, "bye")
        ws = null
        http.dispatcher.executorService.shutdown()
    }

    private fun handle(raw: String) {
        val msg = try { JSONObject(raw) } catch (e: Exception) { return }

        if (msg.has("setupComplete")) {
            ready = true
            listener.onReady()
        }
        msg.optJSONObject("serverContent")?.let { sc ->
            if (sc.optBoolean("interrupted")) listener.onInterrupted()
            sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                    if (!inline.optString("mimeType").startsWith("audio/")) continue
                    val b64 = inline.optString("data")
                    if (b64.isNotEmpty()) listener.onAudio(Base64.decode(b64, Base64.DEFAULT))
                }
            }
            sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }
                ?.let(listener::onUserText)
            sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }
                ?.let(listener::onModelText)
            if (sc.optBoolean("turnComplete")) listener.onTurnComplete()
        }
        msg.optJSONObject("usageMetadata")?.let { u ->
            var inA = 0; var inT = 0; var outA = 0; var outT = 0
            u.optJSONArray("promptTokensDetails")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = arr.optJSONObject(i) ?: continue
                    if (d.optString("modality") == "AUDIO") inA += d.optInt("tokenCount") else inT += d.optInt("tokenCount")
                }
            }
            u.optJSONArray("responseTokensDetails")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = arr.optJSONObject(i) ?: continue
                    if (d.optString("modality") == "AUDIO") outA += d.optInt("tokenCount") else outT += d.optInt("tokenCount")
                }
            }
            listener.onUsage(Usage(inA, inT, outA, outT))
        }
        if (msg.has("goAway")) listener.onError("الخادم سينهي الجلسة قريباً (حد مدة الجلسة)")
    }

    companion object {
        /** Lists models that support the Live API (bidiGenerateContent) for this key. Blocking: call off the main thread. */
        fun listLiveModels(apiKey: String): List<String> {
            val client = OkHttpClient()
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000")
                .header("x-goog-api-key", apiKey)
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("HTTP ${res.code}")
                val models = JSONObject(body).optJSONArray("models") ?: return emptyList()
                val out = mutableListOf<String>()
                for (i in 0 until models.length()) {
                    val m = models.optJSONObject(i) ?: continue
                    val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                    val live = (0 until methods.length()).any { methods.optString(it) == "bidiGenerateContent" }
                    if (live) out += m.optString("name").removePrefix("models/")
                }
                return out
            }
        }
    }
}

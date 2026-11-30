package com.ayach.rafiq

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ayach.rafiq.audio.CallAudioMode
import com.ayach.rafiq.audio.MicRecorder
import com.ayach.rafiq.audio.PcmPlayer
import com.ayach.rafiq.data.Prefs
import com.ayach.rafiq.live.GeminiLiveClient
import com.ayach.rafiq.live.LiveListener
import com.ayach.rafiq.live.Usage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Who { User, Rafiq }
data class Line(val who: Who, val text: String)
enum class Mood { Idle, Connecting, Listening, Speaking }

class RafiqViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)

    // ---- UI state ----
    var status by mutableStateOf("جاهز. اضغط «ابدأ المحادثة».")
        private set
    var statusIsError by mutableStateOf(false)
        private set
    var live by mutableStateOf(false)
        private set
    var connecting by mutableStateOf(false)
        private set
    val lines = mutableStateListOf<Line>()
    var elapsedMs by mutableLongStateOf(0L)
        private set
    var costUsd by mutableStateOf(0.0)
        private set
    var avgLatencyMs by mutableStateOf<Long?>(null)
        private set
    var liveModels by mutableStateOf<List<String>>(emptyList())
        private set
    /** Frames per second of the 3D world, for the evaluation report. */
    var worldFps by mutableStateOf(0f)

    // ---- levels read every frame by the companion drawing (written from audio threads) ----
    @Volatile var levelIn = 0f
    @Volatile var levelOut = 0f
    fun mood(): Mood = when {
        connecting -> Mood.Connecting
        !live -> Mood.Idle
        levelOut > 0.02f -> Mood.Speaking
        else -> Mood.Listening
    }

    // ---- session internals ----
    private var client: GeminiLiveClient? = null
    private var mic: MicRecorder? = null
    private var player: PcmPlayer? = null
    private var callMode: CallAudioMode? = null
    private var ticker: Job? = null
    private var startedAt = 0L
    @Volatile private var lastVoiceAt = 0L
    @Volatile private var awaitingFirstAudio = true
    private val latencies = mutableListOf<Long>()
    private var usageInAudio = 0L; private var usageInText = 0L
    private var usageOutAudio = 0L; private var usageOutText = 0L
    val usageAudio get() = usageInAudio to usageOutAudio

    private fun setStatus(text: String, error: Boolean = false) {
        status = text; statusIsError = error
    }

    private fun onMain(block: () -> Unit) { viewModelScope.launch(Dispatchers.Main) { block() } }

    fun start() {
        if (live || connecting) return
        val key = prefs.apiKey.trim()
        if (key.isEmpty()) { setStatus("أضف مفتاح Gemini API من الإعدادات أولاً", true); return }
        connecting = true
        setStatus("جارٍ الاتصال…")
        lines.clear(); latencies.clear(); avgLatencyMs = null
        usageInAudio = 0; usageInText = 0; usageOutAudio = 0; usageOutText = 0; costUsd = 0.0

        val ctx = getApplication<Application>()
        callMode = CallAudioMode(ctx).also { it.enter() }
        player = PcmPlayer { levelOut = it }.also { it.start() }

        client = GeminiLiveClient(key, prefs.model.trim(), prefs.voice, prefs.persona, object : LiveListener {
            override fun onReady() = onMain {
                connecting = false; live = true
                setStatus("متصل — تكلّم الآن")
                startedAt = SystemClock.elapsedRealtime()
                startTicker()
                mic = MicRecorder { pcm, peak ->
                    levelIn = maxOf(levelIn * 0.8f, peak)
                    if (peak > 0.06f) lastVoiceAt = SystemClock.elapsedRealtime()
                    client?.sendAudio(pcm)
                }.also { it.start() }
                client?.sendText("(المستخدم دخل للتو، ابدأ أنت بالتحية)")
            }

            override fun onAudio(pcm24k: ByteArray) {
                if (awaitingFirstAudio) {
                    awaitingFirstAudio = false
                    val last = lastVoiceAt
                    if (last > 0) {
                        val l = SystemClock.elapsedRealtime() - last
                        if (l in 1..15_000) onMain {
                            latencies += l
                            avgLatencyMs = latencies.sum() / latencies.size
                        }
                    }
                }
                player?.enqueue(pcm24k)
            }

            override fun onInterrupted() {
                player?.flush()
                awaitingFirstAudio = true
                onMain { closeOpenLine(Who.Rafiq) }
            }

            override fun onTurnComplete() {
                awaitingFirstAudio = true
                onMain { openWho = null }
            }

            override fun onUserText(text: String) = onMain { append(Who.User, text) }
            override fun onModelText(text: String) = onMain { append(Who.Rafiq, text) }

            override fun onUsage(usage: Usage) = onMain {
                usageInAudio += usage.inAudio; usageInText += usage.inText
                usageOutAudio += usage.outAudio; usageOutText += usage.outText
                costUsd = computeCost()
            }

            override fun onError(message: String) = onMain {
                setStatus("خطأ: $message", true)
                if (connecting || live) teardown()
            }

            override fun onClosed(reason: String) = onMain {
                setStatus("انقطع الاتصال: $reason", true)
                teardown()
            }
        }).also { it.connect() }
    }

    fun stop() {
        teardown()
        setStatus("انتهت الجلسة. قيّم التجربة من «التقييم».")
    }

    private fun teardown() {
        mic?.stop(); mic = null
        player?.stop(); player = null
        client?.close(); client = null
        callMode?.exit(); callMode = null
        ticker?.cancel(); ticker = null
        if (startedAt > 0) elapsedMs = SystemClock.elapsedRealtime() - startedAt
        live = false; connecting = false
        levelIn = 0f; levelOut = 0f
        openWho = null
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                elapsedMs = SystemClock.elapsedRealtime() - startedAt
                levelIn *= 0.85f
                delay(250)
            }
        }
    }

    // ---- transcript: consecutive pieces from the same speaker join one bubble ----
    private var openWho: Who? = null
    private fun append(who: Who, text: String) {
        if (openWho == who && lines.isNotEmpty() && lines.last().who == who) {
            lines[lines.lastIndex] = Line(who, lines.last().text + text)
        } else {
            lines += Line(who, text.trimStart())
        }
        openWho = who
    }
    private fun closeOpenLine(who: Who) { if (openWho == who) openWho = null }

    // ---- cost ----
    fun computeCost(): Double {
        val r = { id: String, d: Double -> prefs.rate(id, d) }
        return (usageInAudio * r("inAudio", 3.0) + usageOutAudio * r("outAudio", 12.0) +
            usageInText * r("inText", 0.0) + usageOutText * r("outText", 0.0)) / 1_000_000.0
    }

    // ---- settings ----
    fun fetchModels(onDone: (String) -> Unit) {
        val key = prefs.apiKey.trim()
        if (key.isEmpty()) { onDone("أدخل المفتاح أولاً"); return }
        viewModelScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { GeminiLiveClient.listLiveModels(key) } }
            result.onSuccess {
                liveModels = it
                if (it.isNotEmpty() && prefs.model !in it) prefs.model = it.first()
                onDone(if (it.isEmpty()) "لا توجد نماذج صوت فوري لهذا المفتاح" else "وُجد ${it.size} نموذج")
            }.onFailure { onDone("تعذّر الجلب: ${it.message}") }
        }
    }

    // ---- evaluation report ----
    fun report(criteria: List<Pair<String, String>>): String {
        val secs = elapsedMs / 1000
        val lat = avgLatencyMs?.let { "%.2f ث".format(it / 1000.0) } ?: "غير مقاس"
        return buildString {
            appendLine("نتائج اختبار رفيق (تطبيق أندرويد ${com.ayach.rafiq.BuildConfig.VERSION_NAME})")
            appendLine("النموذج: ${prefs.model} — الصوت: ${prefs.voice}")
            appendLine("مدة آخر جلسة: ${secs / 60}:${"%02d".format(secs % 60)} — التكلفة التقديرية: \$${"%.4f".format(costUsd)} — متوسط التأخير التقريبي: $lat")
            appendLine("رموز الصوت (داخل/خارج): $usageInAudio / $usageOutAudio")
            appendLine("العالم: ${if (prefs.use3d) "ثلاثي الأبعاد — ${worldFps.toInt()} إطار/ثانية" else "ثنائي الأبعاد"} — الجهاز: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            criteria.forEach { (id, title) ->
                val s = prefs.score(id)
                appendLine("- $title: ${if (s == 0) "—" else s}/5")
            }
            append("ملاحظات: ${prefs.notes.ifBlank { "—" }}")
        }
    }

    override fun onCleared() { teardown() }
}

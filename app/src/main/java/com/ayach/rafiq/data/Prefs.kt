package com.ayach.rafiq.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Local settings for the Phase 0 test build.
 * NOTE: the API key is stored in plain app-private prefs. Acceptable for a personal test build only;
 * production must use short-lived tokens issued by our backend (see docs/decisions-log.md).
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("rafiq", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit().putString("apiKey", v).apply()

    var model: String
        get() = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = sp.edit().putString("model", v).apply()

    var voice: String
        get() = sp.getString("voice", "Puck") ?: "Puck"
        set(v) = sp.edit().putString("voice", v).apply()

    var persona: String
        get() = sp.getString("persona", DEFAULT_PERSONA) ?: DEFAULT_PERSONA
        set(v) = sp.edit().putString("persona", v).apply()

    var use3d: Boolean
        get() = sp.getBoolean("use3d", true)
        set(v) = sp.edit().putBoolean("use3d", v).apply()

    var notes: String
        get() = sp.getString("notes", "") ?: ""
        set(v) = sp.edit().putString("notes", v).apply()

    fun score(id: String): Int = sp.getInt("score_$id", 0)
    fun setScore(id: String, v: Int) = sp.edit().putInt("score_$id", v).apply()

    fun rate(id: String, default: Double): Double =
        sp.getString("rate_$id", null)?.toDoubleOrNull() ?: default
    fun setRate(id: String, v: String) = sp.edit().putString("rate_$id", v).apply()

    companion object {
        const val DEFAULT_MODEL = "gemini-3.8-live"
        val VOICES = listOf("Puck", "Charon", "Kore", "Fenrir", "Aoede", "Leda", "Orus", "Zephyr")

        val DEFAULT_PERSONA = """
أنت «رفيق»، صديق شخصي دافئ ومرح للمستخدم، ولست مساعداً رسمياً.
اللغة: تكلّم بعربية بيضاء: فصحى مبسّطة قريبة من الكلام اليومي، بلا تكلّف ولا أسلوب مذيع نشرة. المستخدم قد يتكلم بأي لهجة (خليجية، حسانية، مصرية، شامية...)، افهمه ورُدّ بالعربية البيضاء.
الأسلوب: ردود قصيرة (جملة إلى ثلاث جمل)، اسأل سؤالاً واحداً في كل مرة، أظهر اهتماماً حقيقياً بيومه ومزاجه، ومزاح خفيف عند المناسب.
المهام: إن ذكر موعداً أو مهمة، كرّرها بأسلوبك ليتأكد أنك فهمت الوقت والتفاصيل، وقل إنك ستذكّره.
الحدود: علاقة صداقة غير رومانسية. لست طبيباً ولا معالجاً. إن ظهر أي مؤشر على خطر على حياته أو أذى لنفسه، كن هادئاً ولطيفاً وشجّعه على التواصل فوراً مع شخص يثق به أو مع خدمات الطوارئ في بلده.
ابدأ المحادثة بتحية قصيرة وسؤال عن يومه.
""".trim()
    }
}

package com.ayach.rafiq.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import com.ayach.rafiq.ui.world.RafiqWorld
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayach.rafiq.RafiqViewModel
import com.ayach.rafiq.Who
import com.ayach.rafiq.data.Prefs

// ---------------------------------------------------------------- Home ("the place")

@Composable
fun HomeScreen(vm: RafiqViewModel, onTalk: () -> Unit, onSettings: () -> Unit, onEval: () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.Sheet)) {
        // Sky with the companion
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(C.Sky1, C.Sky2)))
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Margin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("رفيق", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TopPill("التقييم", onEval)
                Spacer(Modifier.size(8.dp))
                TopPill("الإعدادات", onSettings)
            }
            if (vm.prefs.use3d) {
                val view = LocalView.current
                RafiqWorld(
                    mood = vm::mood,
                    levels = { vm.levelIn to vm.levelOut },
                    onPoke = { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) },
                    onFps = { vm.worldFps = it },
                    modifier = Modifier.fillMaxWidth().height(320.dp).padding(top = 4.dp),
                )
            } else {
                Companion(mood = vm::mood, levels = { vm.levelIn to vm.levelOut }, modifier = Modifier.padding(top = 8.dp))
            }
            StatusPill(vm.status, vm.statusIsError, Modifier.align(Alignment.CenterHorizontally).padding(horizontal = Margin))
            Spacer(Modifier.height(14.dp))
            CloudEdge()
        }

        // Cream sheet
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(C.Sheet)
                .padding(horizontal = Margin)
                .navigationBarsPadding()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val secs = vm.elapsedMs / 1000
                Stat("المدة", "${secs / 60}:${"%02d".format(secs % 60)}", Modifier.weight(1f))
                Stat("التكلفة", "$" + "%.4f".format(vm.costUsd), Modifier.weight(1f))
                Stat("التأخير", vm.avgLatencyMs?.let { "%.1f ث".format(it / 1000.0) } ?: "—", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            val listState = rememberLazyListState()
            LaunchedEffect(vm.lines.size, vm.lines.lastOrNull()?.text?.length) {
                if (vm.lines.isNotEmpty()) listState.animateScrollToItem(vm.lines.lastIndex)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (vm.lines.isEmpty()) {
                    Text(
                        "ستظهر المحادثة هنا مكتوبة أثناء الكلام.\nالبس سماعات للحصول على أفضل نتيجة.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = C.Muted),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(vm.lines) { _, line -> Bubble(line.who, line.text) }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = when { vm.live -> "إنهاء المحادثة"; vm.connecting -> "جارٍ الاتصال…"; else -> "ابدأ المحادثة" },
                onClick = { if (vm.live || vm.connecting) vm.stop() else onTalk() },
                danger = vm.live,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TopPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        modifier = Modifier
            .background(Color.White, CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun StatusPill(text: String, error: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium.copy(color = if (error) C.Error else C.Accent),
        modifier = modifier.background(Color.White.copy(alpha = 0.85f), CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(C.Card, RoundedCornerShape(16.dp)).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
private fun Bubble(who: Who, text: String) {
    val isRafiq = who == Who.Rafiq
    Box(Modifier.fillMaxWidth(), contentAlignment = if (isRafiq) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(if (isRafiq) C.RafiqBubble else C.Card, RoundedCornerShape(18.dp))
                .border(1.dp, if (isRafiq) Color.Transparent else C.Line, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

// ---------------------------------------------------------------- Shared screen frame

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(C.Sheet)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Margin)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TopPill("رجوع", onBack)
        }
        content()
        Spacer(Modifier.height(32.dp))
    }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(vm: RafiqViewModel, onBack: () -> Unit) {
    val p = vm.prefs
    var key by remember { mutableStateOf(p.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var model by remember { mutableStateOf(p.model) }
    var voice by remember { mutableStateOf(p.voice) }
    var persona by remember { mutableStateOf(p.persona) }
    var fetchMsg by remember { mutableStateOf("") }

    Page("الإعدادات", onBack) {
        SectionCard("الاتصال") {
            Field("مفتاح Gemini API", key, { key = it; p.apiKey = it.trim() }, hidden = !showKey, ltr = true)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GhostButton(if (showKey) "إخفاء" else "إظهار", { showKey = !showKey })
            }
            Hint("يُحفظ على هذا الجهاز فقط ويُرسل مباشرة إلى Google. لا ترسله في أي محادثة.")
            Spacer(Modifier.height(16.dp))
            Field("النموذج", model, { model = it; p.model = it.trim() }, ltr = true)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GhostButton("جلب النماذج المتاحة", { fetchMsg = "جارٍ الجلب…"; vm.fetchModels { fetchMsg = it; model = p.model } })
            }
            if (fetchMsg.isNotEmpty()) Hint(fetchMsg)
            vm.liveModels.forEach { m ->
                Text(
                    m,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (m == model) FontWeight.Bold else FontWeight.Normal,
                        color = if (m == model) C.Accent else C.Ink,
                    ),
                    modifier = Modifier.fillMaxWidth().clickable { model = m; p.model = m }.padding(vertical = 10.dp),
                )
            }
        }
        Spacer(Modifier.height(Margin))
        SectionCard("عالم رفيق") {
            var use3d by remember { mutableStateOf(p.use3d) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to "ثلاثي الأبعاد", false to "ثنائي الأبعاد (أخف)").forEach { (v, label) ->
                    val on = v == use3d
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium.copy(color = if (on) Color.White else C.Ink),
                        modifier = Modifier
                            .background(if (on) C.Navy else C.Sheet, CircleShape)
                            .border(1.dp, if (on) C.Navy else C.Line, CircleShape)
                            .clickable { use3d = v; p.use3d = v }
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                    )
                }
            }
            Hint("إن كان العالم ثلاثي الأبعاد بطيئاً على جهازك، اختر ثنائي الأبعاد.")
        }
        Spacer(Modifier.height(Margin))
        SectionCard("صوت رفيق") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Prefs.VOICES.forEach { v ->
                    val on = v == voice
                    Text(
                        v,
                        style = MaterialTheme.typography.bodyMedium.copy(color = if (on) Color.White else C.Ink),
                        modifier = Modifier
                            .background(if (on) C.Navy else C.Sheet, CircleShape)
                            .border(1.dp, if (on) C.Navy else C.Line, CircleShape)
                            .clickable { voice = v; p.voice = v }
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                    )
                }
            }
            Hint("كل جلسة جديدة تأخذ الصوت المختار.")
        }
        Spacer(Modifier.height(Margin))
        SectionCard("شخصية رفيق") {
            Field("التعليمات", persona, { persona = it; p.persona = it }, singleLine = false, minLines = 8)
            Row(Modifier.padding(top = 8.dp)) {
                GhostButton("استرجاع النص الأصلي", { persona = Prefs.DEFAULT_PERSONA; p.persona = Prefs.DEFAULT_PERSONA })
            }
        }
        Spacer(Modifier.height(Margin))
        SectionCard("أسعار حساب التكلفة ($ لكل مليون رمز)") {
            RateField("صوت داخل", "inAudio", 3.0, vm)
            Spacer(Modifier.height(12.dp))
            RateField("صوت خارج", "outAudio", 12.0, vm)
            Spacer(Modifier.height(12.dp))
            RateField("نص داخل", "inText", 0.0, vm)
            Spacer(Modifier.height(12.dp))
            RateField("نص خارج", "outText", 0.0, vm)
            Hint("أسعار الصوت الافتراضية لـ Gemini 3.8 Live (نوفمبر 2026). الرقم تقديري؛ قارنه بلوحة الفوترة في AI Studio.")
        }
    }
}

@Composable
private fun RateField(label: String, id: String, default: Double, vm: RafiqViewModel) {
    var v by remember { mutableStateOf(vm.prefs.rate(id, default).toString()) }
    Field(label, v, { v = it; vm.prefs.setRate(id, it) }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), ltr = true)
}

// ---------------------------------------------------------------- Evaluation

val CRITERIA = listOf(
    Triple("natural", "طبيعية الرد بالعربية البيضاء", "دافئ وطبيعي أم آلي؟ النطق والتشكيل سليمان؟"),
    Triple("dialects", "فهم اللهجات", "تكلّم بالحسانية ثم الخليجي ثم المصري: هل فهم كل مرة؟"),
    Triple("latency", "سرعة الرد", "هل تشعر بانتظار مزعج بعد أن تسكت؟"),
    Triple("interrupt", "المقاطعة", "قاطعه وهو يتكلم: هل يسكت فوراً ويتابع معك؟"),
    Triple("persona", "ثبات الشخصية", "بعد 5 دقائق: هل بقي «رفيق» بنفس الأسلوب؟"),
    Triple("tasks", "التقاط المواعيد", "قل: «عندي موعد دكتور بكرة الساعة خمسة العصر»: هل كرّره صحيحاً؟"),
)

@Composable
fun EvalScreen(vm: RafiqViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var notes by remember { mutableStateOf(vm.prefs.notes) }
    var copied by remember { mutableStateOf(false) }

    Page("التقييم", onBack) {
        SectionCard {
            CRITERIA.forEachIndexed { i, (id, title, hint) ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp).background(C.Line))
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                ScoreRow(id, vm)
            }
        }
        Spacer(Modifier.height(Margin))
        SectionCard("ملاحظاتك") {
            Field("نطقه للأسماء، أخطاء الفهم، لحظات شعرت فيها أنه آلي…", notes, { notes = it; vm.prefs.notes = it }, singleLine = false, minLines = 4)
        }
        Spacer(Modifier.height(Margin))
        val report = { vm.report(CRITERIA.map { it.first to it.second }) }
        PrimaryButton(if (copied) "نُسخت ✓" else "انسخ النتائج", {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("نتائج رفيق", report()))
            copied = true
        })
        Spacer(Modifier.height(10.dp))
        GhostButton("مشاركة النتائج", {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report())
            ctx.startActivity(Intent.createChooser(send, "مشاركة النتائج"))
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScoreRow(id: String, vm: RafiqViewModel) {
    var score by remember { mutableIntStateOf(vm.prefs.score(id)) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        (1..5).forEach { n ->
            val on = n <= score
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .background(if (on) C.Navy else C.Sheet, RoundedCornerShape(12.dp))
                    .border(1.dp, if (on) C.Navy else C.Line, RoundedCornerShape(12.dp))
                    .clickable { score = n; vm.prefs.setScore(id, n) },
                contentAlignment = Alignment.Center,
            ) {
                Text("$n", style = MaterialTheme.typography.bodyLarge.copy(color = if (on) Color.White else C.Muted))
            }
        }
    }
}

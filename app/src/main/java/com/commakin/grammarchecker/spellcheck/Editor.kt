package com.commakin.grammarchecker.spellcheck

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Editor(id: Long, back: () -> Unit) {
    val context = LocalContext.current
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val text = Store.drafts.find { it.id == id }?.text.orEmpty(); mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    var result by remember { mutableStateOf<Result?>(null) }
    var failed by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var picked by remember { mutableStateOf<Issue?>(null) }
    var sheet by rememberSaveable { mutableStateOf("Fix") }
    var synonyms by remember { mutableStateOf<Pair<IntRange, List<String>>?>(null) }
    var rules by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val undo = remember { mutableStateListOf<String>() }
    val text = value.text
    val focus = remember { FocusRequester() }

    // A blank page is for writing, so the keyboard is ready at once.
    LaunchedEffect(id) { if (value.text.isEmpty()) focus.requestFocus() }
    LaunchedEffect(text, rules) {
        if (result != null) delay(250)
        val r = Checker.check(text)
        failed = r == null; result = r
        picked = r?.issues?.find { value.selection.start in it.start..it.end } ?: r?.issues?.firstOrNull()
        delay(400); Store.save(id, text)
    }
    // Leaving the screen or the app saves at once, without waiting for the pause above.
    LifecycleResumeEffect(id) { onPauseOrDispose { Store.save(id, value.text) } }

    fun set(next: String, fixed: List<Issue> = emptyList(), cursor: Int = next.length) {
        undo += text; if (undo.size > 50) undo.removeAt(0)
        value = TextFieldValue(next, TextRange(cursor.coerceIn(0, next.length))); synonyms = null; Store.count(fixed)
    }
    // The card goes at once, so a quick second tap lands on the next issue and not on this one again.
    fun drop(issue: Issue) { result = result?.let { it.copy(issues = it.issues - issue) }; picked = result?.issues?.firstOrNull(); rules++ }

    val now = result?.takeIf { it.text == text }
    val palette = C
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(R.drawable.ic_back, "Back", onClick = back)
            Note(
                when { failed -> "Could not check this text"; now == null -> "Reading…"; !now.english -> "Not English, so not checked"; text.isBlank() -> "Saves as you type"
                    now.issues.isEmpty() -> "Looks good"; else -> "${now.issues.size} to look at" }, Modifier.weight(1f).padding(start = 4.dp),
            )
            IconButton(R.drawable.ic_undo, "Undo last change", enabled = undo.isNotEmpty()) { value = undo.removeAt(undo.lastIndex).let { TextFieldValue(it, TextRange(it.length)) }; synonyms = null }
            IconButton(R.drawable.ic_copy, "Copy text", enabled = text.isNotBlank()) { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Commakin", text)) }
            IconButton(R.drawable.ic_share, "Share text", enabled = text.isNotBlank()) {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }
        }
        // The scrolling sits on its own box: on the field itself, screen readers would announce a list instead of a text box.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
          val room = maxHeight
          Box(Modifier.verticalScroll(rememberScrollState())) {
            BasicTextField(
            value, { next ->
                val typed = next.text != value.text
                value = next
                if (typed) synonyms = null
                else now?.issues?.find { next.selection.start in it.start..it.end }?.let { picked = it; sheet = "Fix" }
            },
            Modifier.fillMaxWidth().heightIn(min = room).padding(22.dp, 8.dp, 22.dp, 24.dp)
                .focusRequester(focus)
                .drawBehind {
                    val l = layout ?: return@drawBehind
                    if (l.layoutInput.text.text != text) return@drawBehind
                    now?.issues?.forEach { i ->
                        val a = i.start.coerceAtMost(text.length); val b = i.end.coerceAtMost(text.length)
                        if (a >= b) return@forEach
                        for (line in l.getLineForOffset(a)..l.getLineForOffset(b - 1)) {
                            val first = maxOf(a, l.getLineStart(line)); val last = minOf(b, l.getLineEnd(line, true)) - 1
                            if (last < first) continue
                            val y = l.getLineBaseline(line) + 6.dp.toPx()
                            drawLine(palette.of(i.group), Offset(l.getBoundingBox(first).left, y), Offset(l.getBoundingBox(last).right, y), (if (i == picked) 4.dp else 2.5.dp).toPx(), StrokeCap.Round)
                        }
                    }
                },
            textStyle = T.write.copy(color = palette.ink), cursorBrush = SolidColor(palette.red),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
            onTextLayout = { layout = it },
            decorationBox = { inner -> Box { if (text.isEmpty()) Text("Write or paste something. Mistakes get underlined as you go.", color = palette.muted, style = T.write); inner() } },
            )
          }
        }
        if (text.isNotBlank()) Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(palette.card).padding(18.dp, 14.dp),
        ) {
            Tabs(listOf("Fix", "Reword", "Words", "Facts"), sheet) { sheet = it }
            Column(Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(max = if (WindowInsets.isImeVisible) 200.dp else 250.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                when (sheet) {
                    "Fix" -> {
                        val issue = picked?.takeIf { now != null && it in now.issues }
                        if (now != null && issue != null) {
                            IssueCard(text, issue, { set(applyFix(text, issue, it), listOf(issue), issue.start + it.length) },
                                { Store.dismissed += issue.key(text); drop(issue) }, { Store.words += text.substring(issue.start, issue.end); drop(issue) })
                        } else if (now != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Mascot(R.drawable.comma_happy, 48.dp)
                            Note(if (now.english) "No mistakes found. Try Reword for a different tone." else "Commakin checks English. Other languages are left exactly as you wrote them.")
                        }
                    }
                    "Reword" -> RewriteList(text, now?.issues.orEmpty()) { set(it); sheet = "Fix" }
                    "Words" -> {
                        val at = wordAt(text, value.selection.start)
                        LaunchedEffect(at, text) { synonyms = at?.let { it to Checker.synonyms(text.substring(it)) } }
                        val s = synonyms?.takeIf { it.first == at }
                        when {
                            at == null -> Note("Tap a word in your text to see others you could use.")
                            s == null -> Note("Looking it up…")
                            s.second.isEmpty() -> Note("No other words found for “${text.substring(at)}”.")
                            else -> { Note("Instead of “${text.substring(at)}”. Meanings differ a little, so read the sentence again."); Scroller { s.second.forEach { w -> BigButton(w, look = Look.QUIET) { set(text.replaceRange(at, w), cursor = at.first + w.length) } } } }
                        }
                    }
                    else -> Facts(remember(text) { Reading(text) }, remember(text) { tones(text) })
                }
            }
            val sure = now?.issues?.sure().orEmpty()
            if (sheet == "Fix" && sure.size > 1) BigButton("Fix all ${sure.size}", Modifier.fillMaxWidth().padding(top = 8.dp)) { val before = text; scope.launch { val (next, fixed) = Checker.fixAll(before); if (value.text == before) set(next, fixed) } }
        }
    }
}

@Composable
private fun Facts(r: Reading, tones: List<String>) {
    Fact("Length", "${r.words} words, ${r.characters} characters")
    Fact("Reading time", if (r.seconds < 60) "${r.seconds} seconds" else "${r.seconds / 60} min ${r.seconds % 60} s")
    Fact("Ease of reading", if (r.words < 5) r.easeLabel else "${r.easeLabel} (${r.ease} of 100)")
    Fact("Sounds", if (tones.isEmpty()) "Neutral" else tones.joinToString(" and "))
    r.longest?.takeIf { it.second > 25 }?.let { Fact("Longest sentence", "${it.second} words. Consider splitting it.") }
}

@Composable
private fun Fact(name: String, value: String) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp)) {
    Text(name, Modifier.weight(.8f), C.muted, style = T.small); Text(value, Modifier.weight(1.4f), fontWeight = Semi)
}

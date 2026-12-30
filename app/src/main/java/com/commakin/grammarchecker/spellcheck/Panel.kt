package com.commakin.grammarchecker.spellcheck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** One mistake: what is wrong, why, and what to use instead. Shared by the editor, the bubble and the share sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IssueCard(text: String, issue: Issue, onFix: (String) -> Unit, onDismiss: () -> Unit, onLearn: () -> Unit) = Column {
    val tint = C.of(issue.group)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(tint))
        Text(kindName(issue.kind), color = tint, style = T.small, fontWeight = Heavy)
    }
    Spacer(Modifier.height(8.dp))
    // Stay on the mistake's own line; a blank line in the middle of the excerpt would push the fixes down.
    val from = maxOf(issue.start - 28, text.lastIndexOf('\n', issue.start - 1) + 1, 0)
    val to = minOf(issue.end + 28, text.indexOf('\n', issue.end).let { if (it < 0) text.length else it })
    Text(buildAnnotatedString {
        if (from > 0 && text[from - 1] != '\n') append("…")
        append(text.substring(from, issue.start))
        withStyle(SpanStyle(tint, fontWeight = Heavy, textDecoration = if (issue.fixes.isEmpty()) null else TextDecoration.LineThrough)) { append(text.substring(issue.start, issue.end)) }
        append(text.substring(issue.end, to))
        if (to < text.length && text[to] != '\n') append("…")
    }, maxLines = 3, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(6.dp))
    Note(issue.message.replace("`", "“", ignoreCase = false).let(::balanceQuotes))
    Spacer(Modifier.height(12.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        issue.fixes.take(4).forEachIndexed { i, fix ->
            BigButton(if (fix.isBlank()) "Remove it" else fix.trim(), look = if (i == 0) Look.SUN else Look.QUIET) { onFix(fix) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextLink("Ignore", onDismiss)
        if (issue.isWord(text)) TextLink("Add to my words", onLearn)
    }
}

/** Harper writes code spans with backticks. After every tick became “, each second one has to close. */
internal fun balanceQuotes(s: String): String { var open = false; return s.map { if (it == '“') { open = !open; if (open) '“' else '”' } else { if (it == '”') open = false; it } }.joinToString("") }

@Composable
fun TextLink(text: String, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), Alignment.Center,
) { Text(text, color = C.muted, style = T.small, fontWeight = Semi) }

@Composable
fun RewriteList(text: String, issues: List<Issue>, onUse: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val base = remember(text, issues) { fixAll(text, issues) }
    val options = remember(base) { Style.entries.map { it to rewrite(base, it) }.filter { it.second != base.trim() && it.second.isNotBlank() }.distinctBy { it.second } }
    if (options.isEmpty()) Note("This is already short and clear, so there is nothing to reword. Longer messages give more to work with.")
    options.forEach { (style, result) ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.raised).clickable(role = Role.Button, onClickLabel = "Use this version") { onUse(result) }.padding(14.dp)) {
            Text(style.label, style = T.small, fontWeight = Heavy)
            Text(result, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The sheet that opens from the bubble, from selected text and from Share.
 * [onChange] returns false when the text could not be put back, for example because the field changed meanwhile.
 */
@Composable
fun CheckPanel(start: String, note: String?, doneLabel: String, onChange: (String) -> Boolean, onDone: (String) -> Unit, onClose: () -> Unit, extra: @Composable () -> Unit = {}) {
    var text by remember { mutableStateOf(start) }
    var result by remember { mutableStateOf<Result?>(null) }
    var failed by remember { mutableStateOf(false) }
    var rewriting by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var rules by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(text, rules) { val r = Checker.check(text); failed = r == null; result = r }

    fun use(next: String, fixed: List<Issue>) {
        if (onChange(next)) { text = next; problem = null; Store.count(fixed) }
        else problem = "The text changed or this app does not allow edits. Close this and tap the bubble again."
    }

    fun drop(issue: Issue) { result = result?.let { it.copy(issues = it.issues - issue) }; rules++ }

    val now = result?.takeIf { it.text == text }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(20.dp, 16.dp, 20.dp, 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mascot(if (now?.issues?.isEmpty() == true) R.drawable.comma_happy else R.drawable.comma_look, 44.dp)
            Heading(headline(now, failed), Modifier.weight(1f).padding(start = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            IconButton(R.drawable.ic_close, "Close", onClick = onClose)
        }
        if (note != null) Note(note, Modifier.padding(top = 4.dp))
        Tabs(listOf("Fix", "Reword"), if (rewriting) "Reword" else "Fix", Modifier.padding(vertical = 14.dp)) { rewriting = it == "Reword" }
        problem?.let { Text(it, Modifier.padding(bottom = 10.dp), C.red, style = T.small) }
        Column(Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState())) {
            if (rewriting) RewriteList(text, now?.issues.orEmpty()) { use(it, emptyList()); rewriting = false }
            else AnimatedContent(now, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) }, label = "issue") { r ->
                val issue = r?.issues?.firstOrNull()
                if (issue != null) IssueCard(
                    r.text, issue, { fix -> use(applyFix(r.text, issue, fix), listOf(issue)) },
                    { Store.dismissed += issue.key(r.text); drop(issue) },
                    { Store.words += r.text.substring(issue.start, issue.end); drop(issue) },
                ) else Text(text, Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.raised).padding(14.dp), maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
            val sure = now?.issues?.sure().orEmpty()
            if (!rewriting && sure.size > 1) BigButton("Fix all ${sure.size}", Modifier.weight(1f), Look.QUIET) { val before = text; scope.launch { val (next, fixed) = Checker.fixAll(before); if (text == before) use(next, fixed) } }
            BigButton(doneLabel, Modifier.weight(1f)) { onDone(text) }
        }
        extra()
    }
}

private fun headline(r: Result?, failed: Boolean) = when {
    failed -> "This text could not be checked"
    r == null -> "Reading…"
    !r.english -> "This does not look like English"
    r.issues.isEmpty() -> "Looks good"
    r.issues.size == 1 -> "1 thing to look at"
    else -> "${r.issues.size} things to look at"
}

/** Even tabs normally; with very large text they scroll instead of breaking words in half. */
@Composable
fun Tabs(names: List<String>, on: String, modifier: Modifier = Modifier, pick: (String) -> Unit) = Box(modifier) {
    if (LocalDensity.current.fontScale > 1.2f && names.size > 2) Scroller { names.forEach { Choice(it, it == on) { pick(it) } } }
    else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { names.forEach { Choice(it, it == on, Modifier.weight(1f)) { pick(it) } } }
}

@Composable
fun Scroller(content: @Composable () -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { content() }

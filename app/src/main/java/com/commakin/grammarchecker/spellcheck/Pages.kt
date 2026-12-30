package com.commakin.grammarchecker.spellcheck

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun Page(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    Row(Modifier.padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(R.drawable.ic_back, "Back", onClick = back); Heading(title, Modifier.padding(start = 4.dp)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp, 8.dp, 18.dp, 32.dp), Arrangement.spacedBy(14.dp), content = content)
}

@Composable
fun Welcome() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(22.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
            if (step == 0) {
                Mascot(R.drawable.comma_look, 132.dp, Modifier.padding(top = 36.dp, bottom = 10.dp))
                Heading("Write English without second-guessing it", style = T.title)
                Text("Commakin spots spelling and grammar mistakes, tells you why, and fixes them in one tap.", color = C.muted)
                Panel(Modifier.padding(top = 10.dp)) {
                    Text("Your words stay on your phone", fontWeight = Heavy)
                    Note("There is no account and no internet permission. Everything is checked right here, even in flight mode.", Modifier.padding(top = 4.dp))
                }
            } else BubbleSetup()
        }
        if (step == 0) BigButton("Get started", Modifier.fillMaxWidth().padding(top = 12.dp), Look.SUN) { step = 1 }
        else BigButton(if (Store.agreed) "Start writing" else "Not now, just use the editor", Modifier.fillMaxWidth().padding(top = 12.dp), if (Store.agreed) Look.SUN else Look.QUIET) { Store.welcomed = true }
    }
}

/** The disclosure Google Play requires before the accessibility switch, with a clear yes from the person. */
@Composable
fun ColumnScope.BubbleSetup() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { on = bubbleOn(context) }
    fun open(action: String) { runCatching { context.startActivity(Intent(action)) }.onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }

    Heading("Help in every app", style = T.title)
    Text("A small comma appears beside the box you are typing in. Tap it to see mistakes and fix them, with any keyboard you like.", color = C.muted)
    Panel {
        Text("Before you turn it on", fontWeight = Heavy)
        Note("Commakin uses Android’s Accessibility Service for this. While it is on, Commakin can:", Modifier.padding(top = 6.dp))
        Bullet("Read the text in the box you are typing in, to find mistakes")
        Bullet("See which app and box are in use, to show the comma in the right place")
        Bullet("Change the text in that box, only when you tap a fix")
        Note("It skips boxes that apps mark as passwords, numbers, phone numbers, email or web addresses, and it does not read anything outside the box you are typing in.", Modifier.padding(top = 8.dp))
        Note("The text is checked on this phone, then forgotten. It is never stored, collected or shared. Commakin has no internet permission, so it cannot send anything.", Modifier.padding(top = 8.dp))
    }
    if (on && Store.agreed) Panel(color = Sun) { Text("The comma is on. Open any app and start typing.", color = SunInk, fontWeight = Heavy) }
    else {
        BigButton("I agree, open settings", Modifier.fillMaxWidth()) { Store.agreed = true; Store.bubble = true; open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        Note("In settings, find Commakin under installed or downloaded apps and switch it on. If the switch is greyed out, open Commakin’s App info, tap the three dots, and allow restricted settings.")
    }
    Panel {
        Text("Prefer not to?", fontWeight = Heavy)
        Note("Two ways work without it. Select text in any app and choose Commakin from the menu. Or make Commakin your phone’s spell checker to get underlines in most apps.", Modifier.padding(vertical = 6.dp))
        BigButton("Choose spell checker", Modifier.fillMaxWidth(), Look.QUIET) {
            runCatching { context.startActivity(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$SpellCheckersSettingsActivity"))) }.onFailure { open(Settings.ACTION_INPUT_METHOD_SETTINGS) }
        }
    }
}

@Composable
private fun Bullet(text: String) = Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp)) { Glyph(R.drawable.ic_check, tint = C.good, size = 20.dp); Text(text, style = T.small) }

fun bubbleOn(context: android.content.Context): Boolean {
    val me = ComponentName(context, BubbleService::class.java)
    return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
}

@Composable
fun Home(go: (String) -> Unit) {
    val context = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { on = bubbleOn(context) && Store.agreed }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(20.dp, 8.dp, 8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Mascot(R.drawable.comma_happy, 36.dp)
                Heading("Commakin", Modifier.weight(1f).padding(start = 8.dp), T.title)
                IconButton(R.drawable.ic_chart, "Your progress") { go("insights") }
                IconButton(R.drawable.ic_gear, "Settings") { go("settings") }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 16.dp)) {
                if (!on) item {
                    Panel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button) { go("bubble") }, Sun) {
                        Text("Get help while you type in other apps", color = SunInk, fontWeight = Heavy)
                        Text("Set up the comma", color = SunInk, style = T.small)
                    }
                }
                if (Store.drafts.isEmpty()) item {
                    Panel {
                        Text("Nothing here yet", fontWeight = Heavy)
                        Note("Start something new, or see what Commakin catches in a short example.", Modifier.padding(top = 4.dp, bottom = 12.dp))
                        BigButton("Try the example", look = Look.QUIET) { val id = System.currentTimeMillis(); Store.save(id, EXAMPLE); go("edit:$id") }
                    }
                }
                items(Store.drafts, { it.id }) { d ->
                    Row(Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.card).clickable(role = Role.Button) { go("edit:${d.id}") }.padding(start = 18.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = Semi)
                            Note("${if (System.currentTimeMillis() - d.edited < 60_000) "Just now" else DateUtils.getRelativeTimeSpanString(d.edited)}, ${splitWords(d.text).size} words")
                        }
                        IconButton(R.drawable.ic_trash, "Delete ${d.title}") {
                            Store.remove(d)
                            scope.launch { snack.currentSnackbarData?.dismiss(); if (snack.showSnackbar("Draft deleted", "Undo") == SnackbarResult.ActionPerformed) Store.restore(d) }
                        }
                    }
                }
            }
            BigButton("Write something new", Modifier.fillMaxWidth().padding(18.dp, 8.dp, 18.dp, 18.dp), Look.SUN) { go("edit:${System.currentTimeMillis()}") }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
    }
}

private const val EXAMPLE = "Hi Sara,\n\nThanks for you're help yesterday. I have went through the report and their is a few things we should of fixed earlier. Lets meet tomorow in order to finish it.\n\nI look forward to hear from you."

@Composable
fun Insights(back: () -> Unit) = Page("Your progress", back) {
    val counts = Store.counts
    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }.map { it to (counts[it.toString()] ?: 0) }
    val top = counts.filterKeys { it.startsWith("k:") }.entries.groupBy({ kindName(it.key.drop(2)) }, { it.value }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }.take(3)
    val week = days.sumOf { it.second }
    val most = days.maxOf { it.second }.coerceAtLeast(1)
    Panel {
        Text("$week", style = T.number); Note(if (week == 1) "mistake fixed in the last 7 days" else "mistakes fixed in the last 7 days")
        Row(Modifier.fillMaxWidth().height(150.dp).padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
            days.forEach { (day, n) ->
                val name = day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                Column(Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { contentDescription = "$name: $n" }, Arrangement.Bottom, Alignment.CenterHorizontally) {
                    if (n > 0) Text("$n", style = T.small, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height((92 * n / most).coerceAtLeast(4).dp).clip(RoundedCornerShape(8.dp)).background(if (n > 0) Sun else C.raised))
                    Text(name.take(2), Modifier.padding(top = 6.dp), C.muted, style = T.small, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (top.isEmpty()) Note("Fix a few mistakes and Commakin will show which ones you make most, with a short lesson for each.")
    else {
        Heading("What catches you most", Modifier.padding(top = 8.dp))
        top.forEach { (name, n) ->
            Panel {
                Row { Text(name, Modifier.weight(1f), fontWeight = Heavy); Note(if (n == 1) "1 time" else "$n times") }
                lesson(name)?.let {
                    Note(it.rule, Modifier.padding(top = 6.dp, bottom = 10.dp))
                    Text("Not: ${it.wrong}", color = C.red, style = T.small); Text("But: ${it.right}", color = C.good, style = T.small, fontWeight = Semi)
                }
            }
        }
        Note("Only these totals are kept. What you wrote is not.")
    }
}

@Composable
fun Settings(back: () -> Unit, go: (String) -> Unit) = Page("Settings", back) {
    var erase by remember { mutableStateOf(false) }
    Panel {
        LinkRow(R.drawable.ic_bubble, "Help in every app", "Set up the comma or the spell checker") { go("bubble") }
        SwitchRow("Show the comma", "Beside the box you are typing in", Store.bubble) { Store.bubble = it }
        LinkRow(R.drawable.ic_pause, "Paused apps", if (Store.paused.isEmpty()) "None" else "${Store.paused.size} paused") { go("apps") }
    }
    Panel {
        Text("Your English", fontWeight = Heavy, modifier = Modifier.padding(bottom = 10.dp))
        Scroller { DIALECTS.forEachIndexed { i, d -> Choice(d, Store.dialect == i) { Store.dialect = i } } }
        SwitchRow("Style suggestions", "Shorter and clearer wording, not only mistakes", Store.style) { Store.style = it }
        LinkRow(R.drawable.ic_book, "My words", if (Store.words.isEmpty()) "Names and words to accept" else "${Store.words.size} saved") { go("dictionary") }
        if (Store.dismissed.isNotEmpty()) LinkRow(R.drawable.ic_undo, "Bring back ignored suggestions", "${Store.dismissed.size} ignored") { Store.dismissed = emptySet() }
    }
    Panel {
        LinkRow(R.drawable.ic_shield, "Privacy Policy") { go("privacy") }
        LinkRow(R.drawable.ic_book, "Terms of Service") { go("terms") }
        LinkRow(R.drawable.ic_book, "Open source licences") { go("licences") }
        LinkRow(R.drawable.ic_trash, "Erase everything", "Drafts, words and progress on this phone") { erase = true }
    }
    if (erase) AlertDialog(
        { erase = false }, { BigButton("Erase") { Store.eraseAll(); erase = false } }, dismissButton = { TextLink("Keep my data") { erase = false } },
        title = { Text("Erase everything?", style = T.head) }, text = { Text("All drafts, saved words, ignored suggestions and progress will be deleted from this phone. This cannot be undone.") },
    )
}

@Composable
fun MyWords(back: () -> Unit) = Page("My words", back) {
    if (Store.words.isEmpty()) Note("Tap “Add to my words” on a spelling suggestion and the word will be accepted from then on. Good for names, brands and slang.")
    else Panel {
        Store.words.sortedBy { it.lowercase() }.forEach { w ->
            Row(verticalAlignment = Alignment.CenterVertically) { Text(w, Modifier.weight(1f)); IconButton(R.drawable.ic_close, "Remove $w") { Store.words -= w } }
        }
    }
}

@Composable
fun PausedApps(back: () -> Unit) = Page("Paused apps", back) {
    val context = LocalContext.current
    if (Store.paused.isEmpty()) Note("The comma shows in every app. To stop it in one, tap the comma there and choose “Pause”.")
    else Panel {
        Store.paused.map { it to context.appName(it).let { n -> if (n == "this app") it else n } }.sortedBy { it.second.lowercase() }.forEach { (app, name) ->
            Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) { Text(name, Modifier.weight(1f)); TextLink("Turn back on") { Store.paused -= app } }
        }
    }
}

@Composable
fun LegalPage(title: String, text: String, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    Row(Modifier.padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(R.drawable.ic_back, "Back", onClick = back); Heading(title, Modifier.padding(start = 4.dp)) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 32.dp)) {
        items(text.trim().split("\n\n")) { if (it.startsWith("# ")) Heading(it.drop(2), Modifier.padding(top = 8.dp)) else Text(it) }
    }
}

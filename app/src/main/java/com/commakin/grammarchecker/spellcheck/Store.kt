package com.commakin.grammarchecker.spellcheck

import android.content.Context
import android.content.SharedPreferences
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate
import kotlin.reflect.KProperty

data class Draft(val id: Long, val text: String, val edited: Long) {
    val title get() = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: "Empty draft"
}

val DIALECTS = listOf("American", "British", "Canadian", "Australian", "Indian")

/** Everything the app remembers. It all stays in this app's private storage. Main thread only, except [dialect] and [words]. */
object Store {
    private lateinit var prefs: SharedPreferences
    private lateinit var file: AtomicFile

    /** A setting that saves itself and refreshes any screen showing it. */
    private class Saved<T>(val key: String, val first: T, val read: SharedPreferences.() -> T, val write: SharedPreferences.Editor.(T) -> Unit) {
        val state: MutableState<T> = mutableStateOf(first)
        operator fun getValue(o: Any?, p: KProperty<*>) = state.value
        operator fun setValue(o: Any?, p: KProperty<*>, v: T) { state.value = v; prefs.edit { write(v) } }
        fun load() { state.value = prefs.read() }
    }
    private fun flag(key: String, first: Boolean) = Saved(key, first, { getBoolean(key, first) }, { putBoolean(key, it) })
    private fun number(key: String) = Saved(key, 0, { getInt(key, 0) }, { putInt(key, it) })
    private fun set(key: String) = Saved(key, emptySet<String>(), { getStringSet(key, null)?.toSet() ?: emptySet() }, { putStringSet(key, it) })

    private val _welcomed = flag("welcomed", false); var welcomed by _welcomed
    private val _agreed = flag("agreed", false); var agreed by _agreed
    private val _bubble = flag("bubble", true); var bubble by _bubble
    private val _style = flag("style", true); var style by _style
    private val _dialect = number("dialect"); var dialect by _dialect
    private val _words = set("words"); var words by _words
    private val _paused = set("paused"); var paused by _paused
    private val _dismissed = set("dismissed"); var dismissed by _dismissed
    private val _counts = Saved("counts", emptyMap<String, Int>(), { decode(getString("counts", null)) }, { putString("counts", JSONObject(it).toString()) })
    /** "2026-12-30" to fixes that day, and "k:Spelling" to fixes of that kind. Never any text. */
    var counts by _counts
        private set

    var drafts by mutableStateOf(emptyList<Draft>())
        private set

    private fun decode(json: String?): Map<String, Int> = json?.let { JSONObject(it) }?.let { o -> o.keys().asSequence().associateWith { o.getInt(it) } } ?: emptyMap()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences("commakin", Context.MODE_PRIVATE)
        listOf(_welcomed, _agreed, _bubble, _style, _dialect, _words, _paused, _dismissed, _counts).forEach { it.load() }
        file = AtomicFile(File(context.filesDir, "drafts.json"))
        drafts = try {
            val list = JSONArray(file.readFully().decodeToString())
            List(list.length()) { val o = list.getJSONObject(it); Draft(o.getLong("id"), o.getString("text"), o.getLong("edited")) }
        } catch (_: FileNotFoundException) {
            emptyList()
        } catch (e: Exception) {
            // Keep the unreadable file so nothing the person wrote is overwritten by the next save.
            Log.e("Commakin", "Drafts could not be read", e)
            File(context.filesDir, "drafts.json").renameTo(File(context.filesDir, "drafts-unreadable-${System.currentTimeMillis()}.json"))
            emptyList()
        }
    }

    private fun write(list: List<Draft>) {
        drafts = list.sortedByDescending { it.edited }
        val json = JSONArray(drafts.map { JSONObject().put("id", it.id).put("text", it.text).put("edited", it.edited) }).toString()
        val out = file.startWrite()
        try { out.write(json.encodeToByteArray()); file.finishWrite(out) } catch (e: java.io.IOException) { file.failWrite(out); Log.e("Commakin", "Drafts could not be saved", e) }
    }

    /** An emptied draft is dropped rather than kept as a blank row. */
    fun save(id: Long, text: String) {
        val old = drafts.find { it.id == id }
        if (old?.text == text) return
        val rest = drafts.filter { it.id != id }
        if (text.isBlank()) { if (old != null) write(rest) } else write(rest + Draft(id, text, System.currentTimeMillis()))
    }
    fun remove(draft: Draft) = write(drafts.filter { it.id != draft.id })
    fun restore(draft: Draft) = write(drafts.filter { it.id != draft.id } + draft)

    fun count(fixed: List<Issue>) {
        if (fixed.isEmpty()) return
        val oldest = LocalDate.now().minusDays(60).toString()
        val next = counts.filterKeys { it.startsWith("k:") || it >= oldest }.toMutableMap()
        next.merge(LocalDate.now().toString(), fixed.size, Int::plus)
        fixed.forEach { next.merge("k:${it.kind}", 1, Int::plus) }
        counts = next
    }

    fun eraseAll() {
        write(emptyList()); file.delete()
        words = emptySet(); dismissed = emptySet(); paused = emptySet(); counts = emptyMap()
    }
}

package com.commakin.grammarchecker.spellcheck

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.text.Spanned
import android.text.style.CharacterStyle
import android.text.style.SuggestionSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Only ordinary writing is read. Passwords, numbers, phone numbers, email addresses and web addresses are skipped. */
fun mayRead(inputType: Int, password: Boolean): Boolean {
    if (password) return false
    if (inputType == 0) return true
    if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
    return inputType and InputType.TYPE_MASK_VARIATION !in setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
    )
}

/**
 * Shows the comma next to the field being typed in. The text is held in memory only while the field is open;
 * the app has no internet permission, so it cannot leave the phone.
 */
class BubbleService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var field: AccessibilityNodeInfo? = null
    private var source: AccessibilityNodeInfo? = null
    private var checked: Result? = null
    private var bubble: Bubble? = null
    private var panel: ComposeView? = null
    private var owner: Owner? = null
    private var panelApp: CharSequence? = null
    private var moved = false

    override fun onServiceConnected() {
        Store.init(this)
        wm = getSystemService(WindowManager::class.java)
        soon() // The person may already be in a text box when the service starts.
    }

    private fun soon(ms: Long = 450) { job?.cancel(); job = scope.launch {
        delay(ms)
        // A keyboard or box that is still opening may not be reported yet, and Android sends no event once it is.
        for (wait in listOf(600L, 1200L, 2400L, 4800L, 0L)) if (refresh() || wait == 0L) break else delay(wait)
    } }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // The system switch alone is not consent: the person must also have agreed inside the app.
        if (!Store.agreed || !Store.bubble) return hideAll()
        if (panel != null) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.packageName != panelApp && event.packageName != packageName) closePanel()
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED || event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) event.source?.let { source = it }
        soon()
    }

    private fun readable(): AccessibilityNodeInfo? {
        if (windows.none { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) return null
        // Android may answer from a stale cache, with old text or the box that had focus before, so both are asked again.
        val node = listOfNotNull(findFocus(AccessibilityNodeInfo.FOCUS_INPUT), source).firstOrNull { it.refresh() && it.isFocused && it.isEditable } ?: return null
        val app = node.packageName?.toString() ?: return null
        return node.takeIf { app != packageName && app !in Store.paused && mayRead(it.inputType, it.isPassword) }
    }

    private fun AccessibilityNodeInfo.words() = if (isShowingHintText) "" else text?.toString().orEmpty()

    /** False when there was nothing to read, which may only mean it is too early. */
    private suspend fun refresh(): Boolean {
        if (!Store.agreed || !Store.bubble) { hideBubble(); return true }
        val node = readable()
        val text = node?.words().orEmpty()
        if (node == null || text.length !in 3..MAX_LENGTH || text.none { it.isLetter() }) {
            hideBubble(); return false
        }
        field = node
        val result = checked?.takeIf { it.text == text } ?: Checker.check(text)
        if (result == null) { hideBubble(); return true }
        checked = result
        if (result.english) showBubble(node, result) else hideBubble()
        return true
    }

    private fun size(dp: Int) = (dp * resources.displayMetrics.density).toInt()

    private fun params(w: Int, h: Int, flags: Int) = LayoutParams(
        w, h, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or flags, PixelFormat.TRANSLUCENT,
    )

    private fun showBubble(node: AccessibilityNodeInfo, result: Result) {
        val view = bubble ?: Bubble()
        view.show(result.issues.size)
        val box = Rect().also(node::getBoundsInScreen)
        val screen = resources.displayMetrics
        val side = size(52)
        val p = view.layoutParams as? LayoutParams ?: params(side, side, 0).apply { gravity = Gravity.TOP or Gravity.START }
        if (!moved) {
            // Sits just above the field so it never covers the text or the send button.
            p.x = (box.right - side).coerceIn(0, (screen.widthPixels - side).coerceAtLeast(0))
            p.y = (if (box.top - side > size(40)) box.top - side else box.bottom - side).coerceIn(0, (screen.heightPixels - side).coerceAtLeast(0))
        }
        if (bubble == null) { wm.addView(view, p); bubble = view; view.enter() } else wm.updateViewLayout(view, p)
    }

    private fun hideBubble() { bubble?.let(wm::removeView); bubble = null; checked = null; moved = false }

    private fun openPanel() {
        val node = field ?: return
        val start = checked?.text ?: return
        val app = node.packageName?.toString() ?: return
        job?.cancel()
        hideBubble()
        var current = start
        val warning = if (node.formatted() && !canType()) "A fix here removes bold, links and other formatting." else null
        val o = Owner()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(o); setViewTreeSavedStateRegistryOwner(o)
            setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) closePanel(); false }
            setContent {
                CommakinTheme {
                    CheckPanel(start, warning, "Done", { next -> put(node, current, next).also { if (it) current = next } }, { closePanel() }, ::closePanel) {
                        TextLink("Pause in ${appName(app)}") {
                            Store.paused += app; closePanel()
                            Toast.makeText(this@BubbleService, "Paused. Turn it back on in Commakin, under Settings.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
        panel = view; owner = o; panelApp = app
        wm.addView(view, params(minOf(resources.displayMetrics.widthPixels, size(640)), LayoutParams.WRAP_CONTENT, LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            title = "Commakin"
        })
    }

    private fun closePanel() {
        panel?.let(wm::removeView); owner?.destroy()
        panel = null; owner = null; panelApp = null
        soon(300)
    }

    private fun hideAll() {
        job?.cancel()
        panel?.let(wm::removeView); owner?.destroy(); panel = null; owner = null
        hideBubble(); field = null; source = null
    }

    /** Writes only if the field still holds what was checked, so nothing typed meanwhile can be lost. */
    private fun put(node: AccessibilityNodeInfo, expected: String, next: String): Boolean {
        if (!node.refresh() || node.words() != expected) return false
        if (node.formatted() && canType()) return typeEdits(node, expected, next)
        val done = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, next) })
        fun toEnd() = node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, next.length); putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, next.length)
        })
        // Gmail and other web based editors take the text a moment later and put the cursor back at the start.
        if (done) { toEnd(); scope.launch { delay(250); if (node.refresh() && node.words() == next && node.textSelectionEnd == 0) toEnd() } }
        return done
    }

    /** Replacing the whole text drops bold, links and mentions. In web pages they show up as several child nodes. */
    private fun AccessibilityNodeInfo.formatted(): Boolean {
        val t = text as? Spanned ?: return childCount > 1
        return childCount > 1 || t.getSpans(0, t.length, CharacterStyle::class.java).any { it !is SuggestionSpan && t.getSpanFlags(it) and Spanned.SPAN_COMPOSING == 0 }
    }

    /** From Android 13 a service may type like a keyboard, which leaves the rest of the text as it was. */
    private fun canType() = Build.VERSION.SDK_INT >= 33 && inputMethod?.currentInputConnection != null

    @RequiresApi(33)
    private fun typeEdits(node: AccessibilityNodeInfo, old: String, next: String): Boolean {
        val typing = inputMethod?.currentInputConnection ?: return false
        for ((from, to, text) in edits(old, next)) { typing.setSelection(from, to); typing.commitText(text, 1, null) }
        typing.setSelection(next.length, next.length)
        // The other app answers later; without this wait a refused edit would look like a success.
        repeat(20) { if (node.refresh() && node.words() == next) return true; Thread.sleep(20) }
        return false
    }

    override fun onInterrupt() = hideAll()
    override fun onDestroy() { if (::wm.isInitialized) hideAll(); scope.cancel(); super.onDestroy() }

    /** Compose needs these owners, which an activity would normally provide. */
    private class Owner : SavedStateRegistryOwner {
        override val lifecycle = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val savedStateRegistry get() = saved.savedStateRegistry
        init { saved.performRestore(null); lifecycle.currentState = Lifecycle.State.RESUMED }
        fun destroy() { lifecycle.currentState = Lifecycle.State.DESTROYED }
    }

    private inner class Bubble : View(this@BubbleService) {
        private var count = 0
        private val dp = resources.displayMetrics.density
        private val happy = getDrawable(R.drawable.comma_happy)!!
        private val look = getDrawable(R.drawable.comma_look)!!
        private val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC93C.toInt(); setShadowLayer(3 * dp, 0f, dp, 0x40000000) }
        private val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF17203A.toInt() }
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 11 * dp; textAlign = Paint.Align.CENTER; typeface = resources.getFont(R.font.atkinson); isFakeBoldText = true }
        private var fromX = 0f
        private var fromY = 0f
        private var drag = false

        init { isClickable = true; setOnClickListener { openPanel() } }

        fun show(n: Int) {
            count = n
            contentDescription = when (n) { 0 -> "Commakin: looks good"; 1 -> "Commakin: 1 thing to look at"; else -> "Commakin: $n things to look at" }
            invalidate()
        }

        fun enter() { alpha = 0f; scaleX = .9f; scaleY = .9f; animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start() }

        override fun onDraw(c: Canvas) {
            c.drawCircle(width / 2f, height / 2f, 21 * dp, sun)
            val m = (11 * dp).toInt()
            (if (count == 0) happy else look).apply { setBounds(m, m, width - m, height - m); draw(c) }
            if (count > 0) {
                val x = width - 11 * dp; val y = 11 * dp
                c.drawCircle(x, y, 9.5f * dp, badge)
                c.drawText(if (count > 9) "9+" else "$count", x, y - (ink.ascent() + ink.descent()) / 2, ink)
            }
        }

        @SuppressLint("ClickableViewAccessibility") // super handles the click; only drags are taken here.
        override fun onTouchEvent(e: MotionEvent): Boolean {
            val p = layoutParams as LayoutParams
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { fromX = e.rawX; fromY = e.rawY; drag = false }
                MotionEvent.ACTION_MOVE -> {
                    val slop = ViewConfiguration.get(context).scaledTouchSlop
                    if (drag || abs(e.rawX - fromX) > slop || abs(e.rawY - fromY) > slop) {
                        if (!drag) { drag = true; moved = true; cancelPendingInputEvents(); isPressed = false }
                        val s = resources.displayMetrics
                        p.x = (p.x + (e.rawX - fromX).toInt()).coerceIn(0, (s.widthPixels - width).coerceAtLeast(0))
                        p.y = (p.y + (e.rawY - fromY).toInt()).coerceIn(0, (s.heightPixels - height).coerceAtLeast(0))
                        fromX = e.rawX; fromY = e.rawY
                        wm.updateViewLayout(this, p)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (drag) { isPressed = false; return true }
            }
            return drag || super.onTouchEvent(e)
        }
    }
}

fun android.content.Context.appName(app: String): String =
    runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(app, 0)).toString() }.getOrDefault("this app")

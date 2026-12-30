package com.commakin.grammarchecker.spellcheck

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.text.InputType
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AppTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext
    private val id = app.packageName
    private lateinit var ui: UiDevice

    @Before fun ready() {
        // Without this flag the test tool switches every accessibility service off, including ours.
        Configurator.getInstance().uiAutomationFlags = android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        ui = UiDevice.getInstance(inst)
        ui.wakeUp(); ui.executeShellCommand("wm dismiss-keyguard")
        inst.runOnMainSync {
            Store.init(app); Store.eraseAll()
            Store.welcomed = true; Store.agreed = true; Store.bubble = true; Store.style = true; Store.dialect = 0
        }
    }
    @After fun clean() {
        ui.executeShellCommand("settings delete secure enabled_accessibility_services"); waitForService(false)
        ui.executeShellCommand("cmd uimode night no"); ui.executeShellCommand("settings put system font_scale 1.0")
        ui.pressHome()
    }

    private fun shot(name: String) { Thread.sleep(500); ui.executeShellCommand("screencap -p /data/local/tmp/shots/$name.png") }
    private fun see(s: BySelector, ms: Long = 25_000): UiObject2 { val o = ui.wait(Until.findObject(s), ms); if (o == null) { val n = System.currentTimeMillis(); shot("missing-$n"); android.util.Log.v("Commakin", ui.executeShellCommand("dumpsys accessibility").take(3500)) }; assertNotNull("Not on screen: $s", o); return o }
    private fun tap(text: String) = see(By.text(text)).click()
    private fun open() = app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    private fun field(extra: String = "") { ui.executeShellCommand("am start -W -S -n $id.test/$id.FieldActivity $extra") }
    private fun serviceOn() { ui.executeShellCommand("settings put secure enabled_accessibility_services $id/$id.BubbleService"); ui.executeShellCommand("settings put secure accessibility_enabled 1"); waitForService(true) }
    private fun waitForService(on: Boolean) {
        val am = app.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        repeat(60) { if (am.getEnabledAccessibilityServiceList(-1).any { s -> id in s.id } == on) return Thread.sleep(700); Thread.sleep(250) }
        error("Service on=$on never happened")
    }
    private val editor = By.clazz("android.widget.EditText")
    private val bubble = By.desc(Pattern.compile("Commakin: .*"))
    private fun type(text: String) { see(By.desc("message")).click(); see(By.desc("message")).text = text }

    @Test fun a_noInternetAccess() {
        assertEquals(PackageManager.PERMISSION_DENIED, app.checkSelfPermission(android.Manifest.permission.INTERNET))
    }

    @Test fun b_bubbleFixesAnotherApp() {
        serviceOn(); field(); type("Yes I am comming. Lets meet at teh station, I look forward to see you!")
        val b = see(bubble); shot("bubble")
        assertEquals("Commakin: 4 things to look at", b.contentDescription)
        b.click(); see(By.text("4 things to look at")); shot("panel")
        tap("coming"); see(By.text("3 things to look at"))
        tap("Fix all 3"); see(By.text("Looks good")); shot("panel_clean")
        assertEquals("Yes I am coming. Let's meet at the station, I look forward to seeing you!", see(By.desc("message")).text)
        tap("Reword"); shot("panel_reword"); tap("Done")
        assertTrue(ui.wait(Until.gone(By.text("Done")), 5000))
        assertEquals("Commakin: looks good", see(bubble).contentDescription)
        assertEquals(4, Store.counts.filterKeys { it.startsWith("k:") }.values.sum())
    }

    @Test fun b2_formattingIsKeptOrWarnedAbout() {
        serviceOn(); field("--ez rich true"); see(By.desc("message")).click(); see(bubble).click(); see(By.text("Fix all 2"))
        val warned = ui.hasObject(By.textStartsWith("A fix here removes bold"))
        assertEquals(android.os.Build.VERSION.SDK_INT < 33, warned)
        tap("Fix all 2"); see(By.text("Looks good"))
        assertEquals("Hello bold friend, she doesn't know about the report.", see(By.desc("message")).text)
        see(By.text(if (warned) "Bold: none" else "Bold: bold friend"))
    }

    @Test fun c_panelNeverOverwritesNewerText() {
        serviceOn(); field(); type("This is an test.")
        see(bubble).click(); see(By.text("1 thing to look at"))
        see(By.desc("message")).text = "Something newer"
        tap("a"); see(By.textStartsWith("The text changed"))
        assertEquals("Something newer", see(By.desc("message")).text)
    }

    @Test fun d_passwordsAndPausedAppsAreSkipped() {
        serviceOn(); field("--ez password true")
        see(By.desc("secret")).click(); see(By.desc("secret")).text = "teh secret is an test"
        assertNull(ui.wait(Until.findObject(bubble), 4000))
        type("This is an test."); see(bubble).click()
        see(By.textStartsWith("Pause in")).click()
        assertNull(ui.wait(Until.findObject(bubble), 3000))
        assertEquals(setOf("$id.test"), Store.paused)
    }

    @Test fun e_noBubbleWithoutConsent() {
        inst.runOnMainSync { Store.agreed = false }
        serviceOn(); field(); type("This is an test.")
        assertNull(ui.wait(Until.findObject(bubble), 4000))
        inst.runOnMainSync { Store.agreed = true }; type("This is an tests."); see(bubble)
    }

    @Test fun f_romanUrduIsLeftAlone() {
        serviceOn(); field(); type("kal main ghar ja raha hoon tum kab aoge")
        assertNull(ui.wait(Until.findObject(bubble), 4000))
        type("This is an test."); see(bubble) // Proves the silence above was a decision, not a dead service.
    }

    @Test fun g_selectionMenuReturnsText() {
        field("--ez menu true"); type("This is an test."); see(By.text(Pattern.compile("send to checker", Pattern.CASE_INSENSITIVE))).click()
        tap("a"); see(By.text("Looks good")); tap("Use this text")
        assertTrue(ui.wait(Until.hasObject(By.desc("message").text("This is a test.")), 5000))
    }

    @Test fun h_welcomeToEditor() {
        inst.runOnMainSync { Store.welcomed = false; Store.agreed = false }
        open(); see(By.text("Get started")); shot("welcome"); tap("Get started")
        see(By.text("Before you turn it on")); shot("disclosure")
        assertFalse(Store.agreed)
        tap("Not now, just use the editor"); shot("home_empty"); tap("Try the example")
        see(By.textStartsWith("Fix all")); shot("editor")
        see(By.textStartsWith("Fix all")).click(); see(By.desc("Undo last change"))
        ui.wait(Until.gone(By.textStartsWith("Fix all")), 8000); shot("editor_fixed")
        val text = see(editor).text
        for (good in listOf("Thanks for your help", "tomorrow", "Let's meet", "I have gone", "should have fixed", "forward to hearing")) assertTrue("$good in $text", good in text)
        tap("Reword"); see(By.text("Formal")); shot("reword"); tap("Facts"); see(By.text("Reading time")); shot("facts")
        tap("Words"); see(By.textStartsWith("Tap a word")); shot("words")
        see(By.desc("Back")).click(); see(By.textStartsWith("Hi Sara")); shot("home")
        see(By.desc("Your progress")).click(); see(By.text("What catches you most")); shot("insights")
    }

    @Test fun i_draftsSurviveAndDeleteCanBeUndone() {
        open(); tap("Write something new"); see(editor).text = "A note to keep"
        ui.pressHome(); for (i in 1..20) if (Store.drafts.isEmpty()) Thread.sleep(250)
        assertEquals(listOf("A note to keep"), Store.drafts.map { it.text })
        open(); see(By.desc("Delete A note to keep")).click(); see(By.text("Draft deleted"))
        assertTrue(Store.drafts.isEmpty()); tap("Undo"); see(By.text("A note to keep"))
    }

    @Test fun j_ignoreAndMyWords() {
        open(); tap("Write something new"); see(editor).text = "We met Zubairwala. This is an test."
        tap("Add to my words"); see(By.text("Ignore")); assertEquals(setOf("Zubairwala"), Store.words)
        tap("Ignore"); see(By.text("Looks good")); assertEquals(1, Store.dismissed.size)
    }

    @Test fun k_settingsAndLegalText() {
        open(); see(By.desc("Settings")).click(); see(By.text("Your English")); shot("settings")
        tap("British"); Thread.sleep(300); assertEquals(1, Store.dialect)
        ui.swipe(ui.displayWidth / 2, ui.displayHeight * 3 / 4, ui.displayWidth / 2, ui.displayHeight / 4, 20)
        tap("Privacy Policy"); see(By.text("What we collect")); see(By.desc("Back")).click()
        see(By.text("Your English"))
        ui.swipe(ui.displayWidth / 2, ui.displayHeight * 3 / 4, ui.displayWidth / 2, ui.displayHeight / 4, 20)
        tap("Terms of Service"); see(By.text("What Commakin does"))
    }

    @Test fun l_systemSpellChecker() {
        ui.executeShellCommand("settings put secure selected_spell_checker $id/.SpellService"); ui.executeShellCommand("settings put secure spell_checker_enabled 1")
        Thread.sleep(1500)
        val done = CountDownLatch(1); var got: Array<out SentenceSuggestionsInfo>? = null
        val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
            override fun onGetSuggestions(r: Array<out SuggestionsInfo>?) = Unit
            override fun onGetSentenceSuggestions(r: Array<out SentenceSuggestionsInfo>?) { got = r; done.countDown() }
        }
        inst.runOnMainSync {
            val s = app.getSystemService(TextServicesManager::class.java).newSpellCheckerSession(null, Locale.US, listener, false)
            assertNotNull("No session", s); s!!.getSentenceSuggestions(arrayOf(TextInfo("I recieved it")), 5)
        }
        assertTrue(done.await(15, TimeUnit.SECONDS))
        val info = got!![0]
        assertEquals(1, info.suggestionsCount); assertEquals(2, info.getOffsetAt(0)); assertEquals("received", info.getSuggestionsInfoAt(0).getSuggestionAt(0))
    }

    @Test fun m_darkAndLargeText() {
        inst.runOnMainSync { Store.save(1, "He go to school every day. This is an test.") }
        ui.executeShellCommand("cmd uimode night yes"); ui.executeShellCommand("settings put system font_scale 1.6"); Thread.sleep(1500)
        open(); see(By.textStartsWith("He go to")); shot("dark_home"); see(By.textStartsWith("He go to")).click(); see(By.textStartsWith("Fix all")); shot("dark_editor_large")
        ui.executeShellCommand("settings put system font_scale 1.0"); Thread.sleep(1500); see(By.textStartsWith("Fix all")); shot("dark_editor")
    }

    @Test fun n_whatMayBeRead() {
        assertTrue(mayRead(0, false)); assertTrue(mayRead(InputType.TYPE_CLASS_TEXT, false)); assertFalse(mayRead(InputType.TYPE_CLASS_TEXT, true))
        for (t in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)) assertFalse(mayRead(t, false))
    }
}

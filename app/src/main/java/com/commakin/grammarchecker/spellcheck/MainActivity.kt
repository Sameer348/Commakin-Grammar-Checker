package com.commakin.grammarchecker.spellcheck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        setContent {
            CommakinTheme {
                // "home", "edit:<id>" or the name of a page. Deeper pages go back to the one they opened from.
                var page by rememberSaveable { mutableStateOf("home") }
                fun back() { page = if (page in setOf("dictionary", "apps", "privacy", "terms", "licences", "bubble")) "settings" else "home" }
                BackHandler(Store.welcomed && page != "home", ::back)
                Box(Modifier.fillMaxSize().background(C.back), Alignment.TopCenter) {
                    AnimatedContent(
                        if (Store.welcomed) page else "welcome", Modifier.safeDrawingPadding().widthIn(max = 680.dp),
                        transitionSpec = { (fadeIn(tween(200, easing = EaseOut)) + slideInVertically(tween(220, easing = EaseOut)) { it / 40 }) togetherWith fadeOut(tween(90)) }, label = "page",
                    ) { at ->
                        when {
                            at == "welcome" -> Welcome()
                            at.startsWith("edit:") -> Editor(at.removePrefix("edit:").toLong(), ::back)
                            at == "insights" -> Insights(::back)
                            at == "settings" -> Settings(::back) { page = it }
                            at == "bubble" -> Page("Help in every app", ::back) { BubbleSetup() }
                            at == "dictionary" -> MyWords(::back)
                            at == "apps" -> PausedApps(::back)
                            at == "privacy" -> LegalPage("Privacy Policy", PRIVACY, ::back)
                            at == "terms" -> LegalPage("Terms of Service", TERMS, ::back)
                            at == "licences" -> LegalPage("Open source licences", licences(this@MainActivity), ::back)
                            else -> Home { page = it }
                        }
                    }
                }
            }
        }
    }
}

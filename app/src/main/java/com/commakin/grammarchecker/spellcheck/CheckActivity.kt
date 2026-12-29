package com.commakin.grammarchecker.spellcheck

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Opens from the text selection menu and from Share, so it works even without the bubble. */
class CheckActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        val picked = intent.action == Intent.ACTION_PROCESS_TEXT
        val full = intent.getCharSequenceExtra(if (picked) Intent.EXTRA_PROCESS_TEXT else Intent.EXTRA_TEXT)?.toString().orEmpty()
        if (full.isBlank()) return finish()
        val replace = picked && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        // Text past the limit is carried along unchanged; it must never be cut off when it is put back.
        val rest = full.drop(MAX_LENGTH)
        setContent {
            CommakinTheme {
                Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close") { finish() }, Alignment.BottomCenter) {
                    Box(Modifier.statusBarsPadding().navigationBarsPadding().imePadding().widthIn(max = 640.dp).fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {}) {
                        CheckPanel(
                            full.take(MAX_LENGTH), if (rest.isEmpty()) null else "Only the first $MAX_LENGTH characters are checked.",
                            if (replace) "Use this text" else "Copy text", { true },
                            { text ->
                                if (replace) setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, text + rest))
                                else getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Commakin", text + rest))
                                finish()
                            }, ::finish,
                        )
                    }
                }
            }
        }
    }
}

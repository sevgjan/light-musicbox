package io.github.sevgjan.musicbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** The strips: pick one, start a blank one, or delete the current one (two taps). */
class TunesScreen(sealed: SealedLightActivity, private val store: StripStore) : SimpleLightScreen<Unit>(sealed) {
    // Outlives this screen leaving composition (the keyboard opens on its own screen).
    private val screenScope = kotlinx.coroutines.MainScope()
    override fun onScreenDestroy() { screenScope.cancel() }

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val strips by store.strips.collectAsState(initial = emptyList())
        val current by store.currentId.collectAsState(initial = -1L)
        var sure by remember { mutableStateOf(false) }
        val scope = screenScope

        fun newStrip() {
            editText(title = "Strip name", text = "", singleLine = true, submitLabel = "DONE") { result ->
                if (result is LightTextEditResult.Submitted) scope.launch { store.add(result.text); goBack(Unit) }
            }
        }

        fun delete() {
            if (!sure) { sure = true; scope.launch { delay(3000); sure = false }; return }
            scope.launch {
                store.delete(current)
                strips.firstOrNull { it.id != current }?.let { store.select(it.id) }
                sure = false
            }
        }

        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(Unit) }),
                    center = LightTopBarCenter.Text("Tunes"),
                )
                LightScrollView(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp())) {
                    strips.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth()
                                .lightClickable { scope.launch { store.select(s.id); goBack(Unit) } }
                                .padding(vertical = 0.6f.gridUnitsAsDp()),
                        ) {
                            LightText(
                                text = (if (s.id == current) "› " else "") + s.name,
                                variant = LightTextVariant.Copy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            LightText(text = "${s.holes.size} notes", variant = LightTextVariant.Copy, lighten = true)
                        }
                    }
                }
                LightBottomBar(
                    listOf(
                        LightBarButton.Text(text = "NEW", onClick = ::newStrip),
                        LightBarButton.Text(text = if (sure) "SURE?" else "DELETE", onClick = ::delete),
                    ),
                )
            }
        }
    }
}

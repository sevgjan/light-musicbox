package io.github.sevgjan.musicbox

import android.view.KeyEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.audio.DefaultLightAudio
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

class MusicBoxViewModel(
    private val store: StripStore,
    private val mixer: Mixer,
    private val share: LightFileShare,
    val volume: VolumeKeys,
) : LightViewModel<Unit>() {
    val strip: StateFlow<Strip?> = combine(store.strips, store.currentId) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The row at the comb. Starts one row before the first, so the first turn plays row 0. */
    val pos = MutableStateFlow(-1)
    val bpm = MutableStateFlow<Int?>(null)
    val notice = MutableStateFlow<String?>(null)
    val hits = LongArray(Strip.NOTES)
    val hitTick = MutableStateFlow(0L)

    private val tines = arrayOfNulls<FloatArray>(Strip.NOTES)
    private val steps = ArrayDeque<Long>()
    private var tempoJob: Job? = null
    private var lastId = -1L

    init {
        viewModelScope.launch(Dispatchers.Default) {
            for (i in 0 until Strip.NOTES) tines[i] = Synth.tine(mixer.rate, Synth.hz(Strip.midi(i)))
        }
        viewModelScope.launch { strip.collect { s -> if (s != null && s.id != lastId) { lastId = s.id; pos.value = -1 } } }
    }

    fun step(d: Int) {
        val s = strip.value ?: return
        pos.value += d
        if (d <= 0) return
        val now = System.currentTimeMillis()
        for (n in s.notesAt(pos.value)) pluck(n, now)
        steps.addLast(now)
        while (steps.size > 12) steps.removeFirst()
        bpm.value = Tempo.bpm(steps.toList(), now)
        tempoJob?.cancel()
        tempoJob = viewModelScope.launch { delay(1600); bpm.value = null; steps.clear() }
    }

    fun punch(row: Int, note: Int) {
        val s = strip.value ?: return
        val updated = s.toggle(row, note)
        if (updated.has(row, note)) pluck(note, System.currentTimeMillis())
        viewModelScope.launch { store.replace(updated) }
    }

    fun rewind() { pos.value = -1 }

    fun export() {
        val s = strip.value ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    val pcm = Render.strip(s, mixer.rate, bpm = 112) { n -> tines[n] ?: Synth.tine(mixer.rate, Synth.hz(Strip.midi(n))) }
                    share.writeBytes("musicbox/${Render.fileName(s.name)}.wav", Synth.wav(pcm, mixer.rate))
                }.isSuccess
            }
            notice.value = if (ok) "SAVED" else "NOT SAVED"
            delay(2500)
            notice.value = null
        }
    }

    private fun pluck(note: Int, now: Long) {
        tines[note]?.let { mixer.play(it, 0.8f) }
        hits[note] = now
        hitTick.value = now
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val t = WheelKeys.turn(keyCode)
        if (t != 0) { step(t); return true }
        if (WheelKeys.isPress(keyCode)) { if (event.repeatCount == 0) rewind(); return true }
        return volume.onKeyDown(keyCode)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = WheelKeys.isWheel(keyCode) || volume.isVolume(keyCode)

    override fun onCleared() {
        volume.release()
        mixer.release()
        super.onCleared()
    }
}

/** Where the comb, the columns and the rows sit for a canvas of [w] x [h] pixels. */
internal class Geometry(w: Float, h: Float) {
    val x0 = w * 0.07f
    val colW = (w - 2 * x0) / Strip.NOTES
    val rowH = colW * 1.18f
    val comb = h * 0.15f

    fun noteAt(x: Float): Int? = floor((x - x0) / colW).toInt().takeIf { it in 0 until Strip.NOTES }
    fun rowAt(y: Float, drawPos: Float): Int = (drawPos + (y - comb) / rowH).roundToInt()
}

@InitialScreen
class MusicBoxScreen(private val sealed: SealedLightActivity) : LightScreen<Unit, MusicBoxViewModel>(sealed) {
    private val store = StripStore(lightContext.dataStore)

    override val viewModelClass: Class<MusicBoxViewModel>
        get() = MusicBoxViewModel::class.java

    override fun createViewModel(): MusicBoxViewModel {
        val audio = DefaultLightAudio(sealed)
        val rate = audio.capabilities.sampleRate.takeIf { it > 0 } ?: 44_100
        return MusicBoxViewModel(store, Mixer(rate, threadName = "musicbox-audio"), lightContext.fileShare, VolumeKeys(audio))
    }

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val strip by viewModel.strip.collectAsState()
        val pos by viewModel.pos.collectAsState()
        val bpm by viewModel.bpm.collectAsState()
        val notice by viewModel.notice.collectAsState()
        val hitTick by viewModel.hitTick.collectAsState()
        val drawPos by animateFloatAsState(pos.toFloat(), tween(70, easing = LinearEasing), label = "strip")
        var frame by remember { mutableLongStateOf(0L) }
        LaunchedEffect(hitTick) {
            val end = System.currentTimeMillis() + 200
            while (System.currentTimeMillis() < end) withFrameNanos { frame = it }
        }

        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    center = LightTopBarCenter.Text(strip?.name ?: "Music Box", onClick = ::openTunes),
                    rightButton = (notice ?: bpm?.let { "$it bpm" })?.let { LightBarButton.Text(text = it, onClick = null) },
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    strip?.let { s -> StripCanvas(s, drawPos, frame, viewModel.hits, viewModel::step, viewModel::punch) }
                    VolumeBar(viewModel.volume, Modifier.align(Alignment.TopCenter))
                    if (pos < 0) {
                        LightText(
                            text = "turn the wheel or drag the paper up",
                            variant = LightTextVariant.Fine,
                            lighten = true,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1f.gridUnitsAsDp()),
                        )
                    }
                }
                LightBottomBar(
                    listOf(
                        LightBarButton.Text(text = "TUNES", onClick = ::openTunes),
                        LightBarButton.Text(text = "REWIND", onClick = viewModel::rewind),
                        LightBarButton.Text(text = "EXPORT", onClick = viewModel::export),
                    ),
                )
            }
        }
    }

    private fun openTunes() {
        navigateTo(screenFactory = { TunesScreen(it, store) })
    }
}

@Composable
private fun StripCanvas(
    strip: Strip,
    drawPos: Float,
    frame: Long,
    hits: LongArray,
    onStep: (Int) -> Unit,
    onPunch: (row: Int, note: Int) -> Unit,
) {
    val posNow by androidx.compose.runtime.rememberUpdatedState(drawPos)
    Canvas(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(strip.id) {
                awaitEachGesture {
                    val g = Geometry(size.width.toFloat(), size.height.toFloat())
                    val down = awaitFirstDown()
                    var travelled = 0f
                    var acc = 0f
                    var dragging = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        val dy = ch.positionChange().y
                        travelled += abs(dy)
                        if (travelled > viewConfiguration.touchSlop) dragging = true
                        if (dragging) {
                            acc -= dy
                            while (acc >= g.rowH) { onStep(1); acc -= g.rowH }
                            while (acc <= -g.rowH) { onStep(-1); acc += g.rowH }
                            ch.consume()
                        }
                        if (!ch.pressed) break
                    }
                    if (!dragging && down.position.y > g.comb + g.rowH * 0.3f) {
                        g.noteAt(down.position.x)?.let { note -> onPunch(g.rowAt(down.position.y, posNow), note) }
                    }
                }
            },
    ) {
        @Suppress("UNUSED_EXPRESSION") frame
        val g = Geometry(size.width, size.height)
        val dim = Color(0xFF161616)
        val rowLine = Color(0xFF1C1C1C)
        val barLine = Color(0xFF3A3A3A)
        drawRect(Color.Black)
        // Paper edges and column guides.
        drawRect(Color(0xFF666666), Offset(g.x0 - 2f, 0f), Size(2f, size.height))
        drawRect(Color(0xFF666666), Offset(size.width - g.x0, 0f), Size(2f, size.height))
        for (i in 1 until Strip.NOTES) drawRect(dim, Offset(g.x0 + i * g.colW - 0.5f, g.comb), Size(1f, size.height - g.comb))
        // Rows and holes.
        val first = floor(drawPos).toInt() - 1
        val count = ((size.height - g.comb) / g.rowH).toInt() + 3
        for (k in first until first + count) {
            val y = g.comb + (k - drawPos) * g.rowH
            val r = strip.wrap(k)
            val isBar = r % strip.bar == 0
            drawRect(if (isBar) barLine else rowLine, Offset(g.x0, y - 0.5f), Size(size.width - 2 * g.x0, if (isBar) 2f else 1f))
            for (n in strip.notesAt(k)) drawCircle(Color.White, g.colW * 0.3f, Offset(g.x0 + (n + 0.5f) * g.colW, y))
        }
        // The comb covers what has already played.
        drawRect(Color.Black, Offset.Zero, Size(size.width, g.comb - 3f))
        drawRect(Color.White, Offset(g.x0 - 4f, 0f), Size(size.width - 2 * g.x0 + 8f, g.comb * 0.09f))
        val now = System.currentTimeMillis()
        for (i in 0 until Strip.NOTES) {
            val len = (g.comb * 0.74f) * (1f - i * 0.025f)
            val hit = now - hits[i] < 160
            val tw = g.colW * 0.3f
            val x = g.x0 + (i + 0.5f) * g.colW - tw / 2 + if (hit) g.colW * 0.12f else 0f
            drawRect(if (hit) Color(0xFF8A8A8A) else Color.White, Offset(x, g.comb * 0.09f), Size(tw, len))
        }
        // Playhead marks at both edges.
        val m = g.x0 * 0.55f
        drawPath(Path().apply { moveTo(0f, g.comb - m * 0.6f); lineTo(m, g.comb); lineTo(0f, g.comb + m * 0.6f); close() }, Color.White)
        drawPath(Path().apply { moveTo(size.width, g.comb - m * 0.6f); lineTo(size.width - m, g.comb); lineTo(size.width, g.comb + m * 0.6f); close() }, Color.White)
    }
}

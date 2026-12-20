package com.droiddeck.launcher.ui

import com.droiddeck.launcher.R
import com.droiddeck.launcher.input.PC_KEY_HIDDEN_GROUPS
import com.droiddeck.launcher.input.PC_KEY_ROWS
import com.droiddeck.launcher.input.PC_MODIFIERS
import com.droiddeck.launcher.input.PcKey
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val MOD_OFF = 0
private const val MOD_ONCE = 1
private const val MOD_LOCKED = 2

// True while the Arabic layout is active; the keys then show Arabic letters only.
private var pcKbArabic by mutableStateOf(false)

// Arabic (101) legends, keyed by Linux key code. Labels only: the Linux layout does the typing.
private val ARABIC_LEGENDS = mapOf(
    41 to "ذ", 16 to "ض", 17 to "ص", 18 to "ث", 19 to "ق", 20 to "ف",
    21 to "غ", 22 to "ع", 23 to "ه", 24 to "خ", 25 to "ح", 26 to "ج",
    27 to "د", 30 to "ش", 31 to "س", 32 to "ي", 33 to "ب", 34 to "ل",
    35 to "ا", 36 to "ت", 37 to "ن", 38 to "م", 39 to "ك", 40 to "ط",
    44 to "ئ", 45 to "ء", 46 to "ؤ", 47 to "ر", 48 to "لا", 49 to "ى",
    50 to "ة", 51 to "و", 52 to "ز", 53 to "ظ",
)

@Composable
fun PcKeyboard(
    sendKey: (Int, Boolean) -> Unit,
    onAndroidKeyboard: () -> Unit,
    onClose: () -> Unit,
    heightFraction: Float? = null,
    showButtons: Boolean = true,
    hoverFeedback: Boolean = false,
    onTop: (Float) -> Unit = {},
) {
    val pal = LocalPalette.current
    val colors = MaterialTheme.colorScheme
    val mods = remember { mutableStateMapOf<Int, Int>() }
    var capsOn by remember { mutableStateOf(false) }
    val firstKey = remember { FocusRequester() }
    val shifted = (mods[42] ?: MOD_OFF) != MOD_OFF || (mods[54] ?: MOD_OFF) != MOD_OFF
    // Keys go to wherever sendKey points now, but a held key is let go where it went down.
    val currentSend by androidx.compose.runtime.rememberUpdatedState(sendKey)
    val heldAt = remember { mutableMapOf<Int, (Int, Boolean) -> Unit>() }
    fun down(code: Int) {
        val send = currentSend
        heldAt[code] = send
        send(code, true)
    }
    fun up(code: Int) = (heldAt.remove(code) ?: currentSend)(code, false)

    // Globe button: switches KDE to an explicit layout (Ctrl+Alt+1 = English, Ctrl+Alt+2 = Arabic)
    // and changes the key labels to match.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val switchLayout: () -> Unit = {
        pcKbArabic = !pcKbArabic
        val target = if (pcKbArabic) 3 else 2 // KEY_2 or KEY_1
        scope.launch {
            val send = currentSend
            for (k in intArrayOf(29, 56, target)) { send(k, true); delay(25) }
            delay(40)
            for (k in intArrayOf(target, 56, 29)) { send(k, false); delay(25) }
        }
    }

    fun releaseOnceModifiers() {
        for ((code, state) in mods.toMap()) if (state == MOD_ONCE) { up(code); mods[code] = MOD_OFF }
    }
    fun press(key: PcKey) {
        if (key.code in PC_MODIFIERS) {
            when (mods[key.code] ?: MOD_OFF) {
                MOD_OFF -> { down(key.code); mods[key.code] = MOD_ONCE }
                MOD_ONCE -> mods[key.code] = MOD_LOCKED
                else -> { up(key.code); mods[key.code] = MOD_OFF }
            }
            return
        }
        down(key.code)
    }
    fun release(key: PcKey) {
        if (key.code in PC_MODIFIERS) return
        up(key.code)
        if (key.code == 58) capsOn = !capsOn
        releaseOnceModifiers()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { for (code in heldAt.keys.toList()) up(code) }
    }
    LaunchedEffect(Unit) { if (!hoverFeedback) runCatching { firstKey.requestFocus() } }

    val prefsContext = LocalContext.current
    remember { PcKeyboardPrefs.load(prefsContext) }
    val hiddenCodes = PcKeyboardPrefs.hiddenKeys.flatMap { PC_KEY_HIDDEN_GROUPS[it].orEmpty() }.toSet()
    val rows = PC_KEY_ROWS.map { row -> row.filter { it.code !in hiddenCodes } }.filter { it.isNotEmpty() }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val rowHeight = ((maxHeight * (heightFraction ?: (PcKeyboardPrefs.size / 100f)) - 24.dp - 3.dp * rows.size - 10.dp) / rows.size)
            .coerceIn(20.dp, 56.dp)
        Box(
            Modifier.fillMaxWidth()
                .onGloballyPositioned { onTop(it.boundsInWindow().top) }
                .graphicsLayer { alpha = PcKeyboardPrefs.opacity / 100f }
                .background(Color(0xE6101418), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .border(1.dp, pal.line2, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); waitForUpOrCancellation()?.consume() } }
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(24.dp)) {
                    Text(stringResource(R.string.drawer_pc_keyboard), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    if (showButtons) {
                        HeaderButton("\uD83C\uDF10", switchLayout)
                        Spacer(Modifier.width(8.dp))
                        HeaderButton(stringResource(R.string.pckb_android), onAndroidKeyboard)
                        Spacer(Modifier.width(8.dp))
                        HeaderButton(stringResource(R.string.pckb_hide), onClose)
                    }
                }
                rows.forEachIndexed { r, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                        row.forEachIndexed { i, key ->
                            val state = mods[key.code] ?: MOD_OFF
                            val lit = state != MOD_OFF || (key.code == 58 && capsOn)
                            val label = when {
                                key.labelRes != 0 -> stringResource(key.labelRes)
                                shifted && key.shifted != null -> key.shifted
                                key.label.length == 1 && key.label[0].isLetter() && (shifted xor capsOn) -> key.label.uppercase()
                                else -> key.label
                            }
                            key(key.code) {
                                KeyCap(
                                    if (pcKbArabic) (ARABIC_LEGENDS[key.code] ?: label) else label, null, key.weight, lit, locked = state == MOD_LOCKED, hoverFeedback = hoverFeedback,
                                    modifier = if (r == 0 && i == 0) Modifier.focusRequester(firstKey) else Modifier,
                                    onDown = { press(key) }, onUp = { release(key) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.KeyCap(
    label: String, arabic: String?, weight: Float, lit: Boolean, locked: Boolean, hoverFeedback: Boolean,
    modifier: Modifier, onDown: () -> Unit, onUp: () -> Unit,
) {
    val pal = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val hovered by src.collectIsHoveredAsState()
    val (pointedAt, laser) = com.droiddeck.launcher.session.xr.rememberXrPointed()
    val pointed = hoverFeedback && (hovered || laser.value)
    var down by remember { mutableStateOf(false) }
    val fill by animateColorAsState(
        when {
            down -> pal.signal.copy(alpha = 0.55f)
            lit -> pal.signal.copy(alpha = if (locked) 0.45f else 0.28f)
            pointed -> Color.White.copy(alpha = 0.2f)
            else -> Color.White.copy(alpha = 0.07f)
        }, Motion.tw(if (down) 40 else 160), label = "keyFill",
    )
    val scale by animateFloatAsState(
        if (!hoverFeedback) 1f else if (down) 0.9f else if (pointed) 1.06f else 1f, Motion.tw(if (down) 40 else 140), label = "keyScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.weight(weight).fillMaxHeight()
            .then(pointedAt)
            .graphicsLayer { scaleX = 1f + (scale - 1f) * size.height / size.width; scaleY = scale }
            .background(fill, RoundedCornerShape(7.dp))
            .glideBorder(if (hoverFeedback) pointed || down else focused, RoundedCornerShape(7.dp), pal.signal, if (lit) pal.signal.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f))
            .then(if (hoverFeedback) Modifier.hoverable(src) else Modifier)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    down = true; onDown()
                    try {
                        waitForUpOrCancellation()?.consume()
                    } finally {
                        down = false; onUp()
                    }
                }
            }
            .onPreviewKeyEvent { e ->
                val kc = e.key.nativeKeyCode
                if (kc != KeyEvent.KEYCODE_BUTTON_A && kc != KeyEvent.KEYCODE_DPAD_CENTER && kc != KeyEvent.KEYCODE_ENTER) return@onPreviewKeyEvent false
                when (e.type) {
                    KeyEventType.KeyDown -> if (!down) { down = true; onDown() }
                    KeyEventType.KeyUp -> if (down) { down = false; onUp() }
                }
                true
            }
            .focusable(interactionSource = src),
    ) {
        if (arabic == null) {
            FitText(label, if (label.length > 2) 11f else 15f)
        } else {
            // English at the top left, Arabic at the bottom right, like a physical keyboard.
            Text(
                label, fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                color = Color.White, maxLines = 1,
                modifier = Modifier.align(AbsoluteAlignment.TopLeft).padding(horizontal = 4.dp),
            )
            Text(
                arabic, fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold,
                color = pal.signal, maxLines = 1,
                modifier = Modifier.align(AbsoluteAlignment.BottomRight).padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun HeaderButton(text: String, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxHeight()
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
            .glideBorder(focused, RoundedCornerShape(7.dp), pal.signal, Color.White.copy(alpha = 0.14f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, interactionSource = src, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 12.dp),
    ) { Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
}

// One-line label that shrinks until it fits its key, so narrow keys never cut it off.
@Composable
private fun FitText(text: String, baseSp: Float) {
    var size by remember(text) { mutableStateOf(baseSp) }
    Text(
        text, fontSize = size.sp, fontWeight = FontWeight.SemiBold,
        color = Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        onTextLayout = { if (it.hasVisualOverflow && size > 6f) size *= 0.9f },
    )
}

package com.droiddeck.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import android.hardware.input.InputManager
import android.hardware.display.DisplayManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.Display
import android.view.SurfaceHolder
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.droiddeck.launcher.core.FileUtils
import com.droiddeck.launcher.core.TextureFiltering
import com.droiddeck.launcher.files.InAppFilePicker
import com.droiddeck.launcher.frontend.Library
import com.droiddeck.launcher.agent.AgentGuest
import com.droiddeck.launcher.frontend.LibraryCache
import com.droiddeck.launcher.stores.Store
import com.droiddeck.launcher.stores.StoreAchievements
import com.droiddeck.launcher.stores.StoreGameSidecar
import com.droiddeck.launcher.stores.StoreLaunchRequests
import com.droiddeck.launcher.stores.epic.EpicClient
import com.droiddeck.launcher.ui.SessionAchievements
import com.droiddeck.launcher.ui.screenIsOff
import com.droiddeck.launcher.gpu.Cardboard
import com.droiddeck.launcher.gpu.FrameGen
import com.droiddeck.launcher.gpu.HeadTracker
import com.droiddeck.launcher.glasses.Glasses
import com.droiddeck.launcher.glasses.GlassesScreen
import com.droiddeck.launcher.glasses.GlassesRendering
import com.droiddeck.launcher.glasses.SpatialTracking
import com.droiddeck.launcher.glasses.TrackingRecovery
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import com.droiddeck.launcher.gpu.SteamVr
import com.droiddeck.launcher.gpu.ScreenEffectLooks
import com.droiddeck.launcher.gpu.ScreenEffects
import com.droiddeck.launcher.gpu.Lossless
import com.droiddeck.launcher.gpu.TurnipDriver
import com.droiddeck.launcher.input.HomeGuideInput
import com.droiddeck.launcher.input.InputSpace
import com.droiddeck.launcher.input.KeyboardHost
import com.droiddeck.launcher.input.ControllerPrefs
import com.droiddeck.launcher.input.SessionClipboard
import com.droiddeck.launcher.input.SessionTextInput
import com.droiddeck.launcher.input.OnScreenControls
import com.droiddeck.launcher.input.OnScreenLayout
import com.droiddeck.launcher.input.InputRouter
import com.droiddeck.launcher.input.InputOutput
import com.droiddeck.launcher.input.InputCommand
import com.droiddeck.launcher.input.quickButton
import com.droiddeck.launcher.input.InputProfiles
import com.droiddeck.launcher.input.InputProfile
import com.droiddeck.launcher.input.InputAction
import com.droiddeck.launcher.input.InputRole
import com.droiddeck.launcher.input.boundedInputGameKey
import com.droiddeck.launcher.input.InputControl
import com.droiddeck.launcher.input.InputMotion
import com.droiddeck.launcher.input.HeldInput
import com.droiddeck.launcher.input.DeckControls
import com.droiddeck.launcher.input.PadBridge
import com.droiddeck.launcher.input.PhysicalShortcuts
import com.droiddeck.launcher.input.PhysicalShortcutRouter
import com.droiddeck.launcher.input.PadMouse
import com.droiddeck.launcher.input.PadState
import com.droiddeck.launcher.input.SteamControllerBle
import com.droiddeck.launcher.input.DirectTouchHold
import com.droiddeck.launcher.input.GestureTouchStreamGate
import com.droiddeck.launcher.input.PenRouter
import com.droiddeck.launcher.input.AirTrigger
import com.droiddeck.launcher.input.AirTriggerButtons
import com.droiddeck.launcher.input.AirTriggerInput
import com.droiddeck.launcher.input.AirTriggerPrefs
import com.droiddeck.launcher.input.AirTriggerSetup
import com.droiddeck.launcher.input.RedMagicAirTriggers
import com.droiddeck.launcher.input.PenStream
import com.droiddeck.launcher.input.PointerGestures
import com.droiddeck.launcher.input.PointerSpace
import com.droiddeck.launcher.input.pointerSubset
import com.droiddeck.launcher.input.SecondScreenDisplay
import com.droiddeck.launcher.input.SecondScreenDisplays
import com.droiddeck.launcher.input.SecondScreenMode
import com.droiddeck.launcher.input.TouchpadGestures
import com.droiddeck.launcher.input.TouchscreenGestures
import com.droiddeck.launcher.input.ScrollTouchGestures
import com.droiddeck.launcher.runtime.LinuxRuntime
import com.droiddeck.launcher.session.ContentCadence
import com.droiddeck.launcher.session.LoadingState
import com.droiddeck.launcher.hud.DroidDeckHudConfig
import com.droiddeck.launcher.hud.DroidDeckHudHost
import com.droiddeck.launcher.session.PerfMode
import com.droiddeck.launcher.session.SteamRepair
import com.droiddeck.launcher.session.GameEnvironmentStore
import com.droiddeck.launcher.session.GpuClockPin
import com.droiddeck.launcher.session.GameProfileFollowState
import com.droiddeck.launcher.session.GameProfileInventoryCache
import com.droiddeck.launcher.session.GameProfileRefreshState
import com.droiddeck.launcher.session.FullscreenMode
import com.droiddeck.launcher.session.SessionPrefs
import com.droiddeck.launcher.session.SessionEvents
import com.droiddeck.launcher.session.SessionArtifacts
import com.droiddeck.launcher.session.SessionLogShare
import com.droiddeck.launcher.session.SessionPhase
import com.droiddeck.launcher.session.SessionPaths
import com.droiddeck.launcher.session.SessionLoadingDecision
import com.droiddeck.launcher.wayland.HdrSupport
import com.droiddeck.launcher.session.SessionService
import com.droiddeck.launcher.session.SessionState
import com.droiddeck.launcher.session.ProtonDefault
import com.droiddeck.launcher.session.SelectedGameProfile
import com.droiddeck.launcher.session.WinComponents
import com.droiddeck.launcher.ui.CursorOverlay
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.droiddeck.launcher.ui.DrawerActions
import com.droiddeck.launcher.ui.HudText
import com.droiddeck.launcher.ui.LoadingOverlay
import com.droiddeck.launcher.ui.SessionDrawer
import com.droiddeck.launcher.ui.SessionPausedOverlay
import com.droiddeck.launcher.ui.SecondScreenPresentation
import com.droiddeck.launcher.ui.BottomPageActions
import com.droiddeck.launcher.ui.DroidDeckTheme
import com.droiddeck.launcher.wayland.CompositorHost
import com.droiddeck.launcher.wayland.WaylandCompositor
import java.io.File
import com.droiddeck.launcher.session.ComponentsManager
import com.droiddeck.launcher.session.LatestRequestCoordinator
import com.droiddeck.launcher.ui.SessionDrawerPage
import com.droiddeck.launcher.ui.sessionDrawerPages
import com.droiddeck.launcher.ui.strip
import com.droiddeck.launcher.ui.tabFor
import com.droiddeck.launcher.ui.step
import kotlin.math.abs

private const val SCREEN_EFFECTS_TARGET_AUTO = "auto"
private const val SCREEN_EFFECTS_TARGET_GLOBAL = "global"

class SessionActivity : ComponentActivity(), SurfaceHolder.Callback, com.droiddeck.launcher.ui.AgentPetHost,
    com.droiddeck.launcher.session.xr.XrMenuHost {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        com.droiddeck.launcher.core.AppLanguage.applyTo(this, newBase)
    }

    private lateinit var pip: com.droiddeck.launcher.session.SessionPipController
    private var pipUi by mutableStateOf(false)

    override val petBlocked: Boolean get() = drawerOpenState || pipUi || pcKeyboardOpen
    private var pipAutoEnter by mutableStateOf(false)
    private var unfoldedControls by mutableStateOf(false)
    private var unfoldedControlsWithController by mutableStateOf(false)
    private var adaptiveSticks by mutableStateOf<Boolean?>(null)
    private var directController by mutableStateOf<Boolean?>(null)
    private var quickButtons by mutableStateOf<Map<InputCommand, Boolean>>(emptyMap())
    private var picturePosition by mutableStateOf("center")

    private fun picturePortrait(config: android.content.res.Configuration = resources.configuration): Boolean =
        config.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    private var integerScaling by mutableStateOf(false)
    private var gameZoom by mutableStateOf(SessionState.gameZoom)
    private var avoidNotch = false

    private fun applyNotchInset(insets: android.view.WindowInsets? = window.decorView.rootWindowInsets) {
        if (!::sessionRoot.isInitialized) return
        val cutout = if (avoidNotch && Build.VERSION.SDK_INT >= 28 && SessionState.mode == SessionService.MODE_STEAM &&
            !pipUi && !isInPictureInPictureMode && glassesScreen == null && bottomGame == null && !activeCardboard.enabled)
            insets?.displayCutout else null
        val left = cutout?.safeInsetLeft ?: 0
        val top = cutout?.safeInsetTop ?: 0
        val right = cutout?.safeInsetRight ?: 0
        val bottom = cutout?.safeInsetBottom ?: 0
        if (sessionRoot.paddingLeft == left && sessionRoot.paddingTop == top &&
            sessionRoot.paddingRight == right && sessionRoot.paddingBottom == bottom) return
        sessionRoot.setPadding(left, top, right, bottom)
        uiHandler.post { applyUnfoldedControls() }
    }

    private fun rootContentWidth() = sessionRoot.width - sessionRoot.paddingLeft - sessionRoot.paddingRight

    private fun rootContentHeight() = sessionRoot.height - sessionRoot.paddingTop - sessionRoot.paddingBottom

    private inline fun <T> inSurfaceSpace(event: MotionEvent, block: () -> T): T {
        val dx = if (outputView() === surfaceView) -surfaceView.left.toFloat() else 0f
        val dy = if (outputView() === surfaceView) -surfaceView.top.toFloat() else 0f
        if (dx == 0f && dy == 0f) return block()
        event.offsetLocation(dx, dy)
        try {
            return block()
        } finally {
            event.offsetLocation(-dx, -dy)
        }
    }

    private fun applyGameAlignment() {
        if (!CompositorHost.isStarted) return
        val active = (SessionState.mode == SessionService.MODE_STEAM ||
            SessionState.mode == SessionService.MODE_DESKTOP) &&
            !pipUi && !isInPictureInPictureMode && !activeCardboard.enabled
        val alignment = if (!active) ALIGN_CENTER else when (picturePosition) {
            "top" -> ALIGN_PICTURE_TOP
            "bottom" -> ALIGN_PICTURE_BOTTOM
            "left" -> ALIGN_PICTURE_LEFT
            "right" -> ALIGN_PICTURE_RIGHT
            else -> ALIGN_CENTER
        }
        WaylandCompositor.nativeSetScaleMode(if (active && integerScaling && SessionState.mode == SessionService.MODE_STEAM) SCALE_INTEGER else SCALE_FIT, alignment)
    }
    private var unfoldedPanel by mutableStateOf<OnScreenControls?>(null)
    private var unfoldedColumn: android.widget.LinearLayout? = null
    private var unfoldedKeys: View? = null
    private var unfoldedDeckSurface: com.droiddeck.launcher.ui.InputSurfaceView? = null
    private var swappedInputSurface: com.droiddeck.launcher.ui.InputSurfaceView? = null
    private var unfoldedDeckPanel by mutableStateOf<com.droiddeck.launcher.input.DeckPanel?>(null)
    private var deckPanelLayouts: Map<com.droiddeck.launcher.input.DeckPanel, com.droiddeck.launcher.input.SavedInputLayout?> = emptyMap()
    private lateinit var sessionRoot: FrameLayout
    private var inputRouter: InputRouter? = null
    private var physicalInputBindings: com.droiddeck.launcher.input.PhysicalInputBindings? = null
    private var airTriggerInput: AirTriggerInput? = null
    private var airTriggersOpen = false
    private var airTriggerMenu by mutableStateOf<com.droiddeck.launcher.ui.AirTriggerMenu?>(null)
    private var airTriggerGlow: com.droiddeck.launcher.ui.AirTriggerGlow? = null
    private var inputSettingsOpen by mutableStateOf(false)
    /** Which editor the input window shows; none means the full controller settings. */
    private var inputEditor by mutableStateOf<com.droiddeck.launcher.ui.InputEditorTarget?>(null)
    @Volatile private var inputUsesLocalActions = false
    private var inputUsesPointer = false
    private var inputProfile = InputProfile.defaults(InputProfile.GAME)
    private var stockInputProfile = InputProfile.defaults(InputProfile.GAME)
    private val inputMotion = InputMotion { inputRouter }
    private val heldKeys = HeldInput { code, down -> WaylandCompositor.nativeSendKey(code, if (down) 1 else 0) }
    private val heldButtons = HeldInput(::sendSceneButton)
    private val inputOutput = object : InputOutput {
        override fun key(code: Int, down: Boolean) { heldKeys.set(4, code, down) }
        override fun button(code: Int, down: Boolean) { heldButtons.set(4, code, down) }
        override fun pointer(dx: Float, dy: Float) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                if (!menuOwnsController) moveInputPointer(dx, dy)
            } else uiHandler.post {
                if (resumed && !SessionState.suspended && !pipUi && !menuOwnsController && !inputSettingsOpen)
                    moveInputPointer(dx, dy)
            }
        }
        override fun scroll(steps: Int) { sendSceneWheel(steps) }
        override fun scrollHorizontal(steps: Int) { sendSceneWheel(steps, horizontal = true) }
        override fun requestMotion() { inputMotion.request() }
        override fun command(command: InputCommand) = command(command, InputRole.PHYSICAL)
        override fun command(command: InputCommand, role: InputRole) {
            uiHandler.post {
                if (!resumed || isDestroyed || pipUi || SessionState.suspended) return@post
                when (command) {
                    InputCommand.MENU -> { releasePads(); drawerOpen = true }
                    InputCommand.KEYBOARD -> if (role == InputRole.PRIMARY || secondScreenPresentation?.showKeyboard() != true) togglePcKeyboard()
                    InputCommand.STEAM -> tapSteamButton()
                    InputCommand.QUICK_ACCESS -> tapQam()
                    InputCommand.GAME_ZOOM_IN -> {
                        gameZoom = (gameZoom + 0.25f).coerceAtMost(3.0f)
                        SessionState.gameZoom = gameZoom
                        runCatching { WaylandCompositor.nativeSetZoom(gameZoom) }
                    }
                    InputCommand.GAME_ZOOM_OUT -> {
                        gameZoom = (gameZoom - 0.25f).coerceAtLeast(1.0f)
                        SessionState.gameZoom = gameZoom
                        runCatching { WaylandCompositor.nativeSetZoom(gameZoom) }
                    }
                }
            }
        }
    }
    private val guestKeysDown = mutableSetOf<Int>()
    private val guestButtonsDown = mutableMapOf<Int, Boolean>()
    private lateinit var surfaceView: SurfaceView
    private lateinit var sessionOverlay: ComposeView
    private lateinit var loading: LoadingState
    private lateinit var hud: DroidDeckHudHost
    private lateinit var memoryHud: com.droiddeck.launcher.session.MemoryHud
    private var padBridge: PadBridge? = null
    private val physicalShortcuts = PhysicalShortcutRouter()
    private var joyConVr: com.droiddeck.launcher.input.JoyConVr? = null
    private var handCamera: com.droiddeck.launcher.handtracking.HandCamera? = null
    private var padMotion: com.droiddeck.launcher.input.PadMotion? = null
    private var resumed by mutableStateOf(false)
    private val deckPadListener: () -> Unit = {
        uiHandler.post {
            updatePadMotion()
            openDeckRing("deck pad changed")
            onScreenControls?.reload()
            bottomInputControls?.reload()
            applyUnfoldedControls()
            leaveDeckPanel()
        }
    }

    private fun openDeckRing(why: String) {
        val deck = SessionState.deckPad
        val opened = if (deck) padBridge?.start() else null
        Log.i(TAG, "deck ring ($why): deck pad $deck" + when (opened) {
            null -> ", left for first input"
            true -> ", ring open"
            false -> ", ring NOT open"
        })
    }

    private fun updatePadMotion() {
        if (resumed && !pipUi && SessionState.deckPad && !SteamControllerBle.connected) padMotion?.start()
        else padMotion?.stop()
    }
    private var steamController: SteamControllerBle? = null
    private var onScreenControls: OnScreenControls? = null
    private var bottomInputControls: OnScreenControls? = null
    private var primaryInputLayout: com.droiddeck.launcher.input.SavedInputLayout? = null
    private var secondaryInputLayout by mutableStateOf<com.droiddeck.launcher.input.SavedInputLayout?>(null)
    private var steamTouchControls: com.droiddeck.launcher.input.SteamTouchControls? = null
    private var steamTouchAvailable by mutableStateOf(false)
    private var steamTouchInUse by mutableStateOf(false)
    private val steamTouchRetry = Runnable { updateOnScreenControls() }
    private var steamTouchOptions: com.droiddeck.launcher.input.SteamTouchConfig.Options? = null
    private var routedTouchMode = SessionPrefs.TOUCH_AUTO
    private var touchRoute: com.droiddeck.launcher.input.TouchRouter.Route? = null
    private var penSettings by mutableStateOf(SessionPrefs.Pen())
    private var penSeen by mutableStateOf(false)
    private var penRoute: PenRouter.Route? = null
    private var penDown = false
    private val penStream = PenStream(WaylandCompositor::nativeSendPen)
    private var keyboard: KeyboardHost? = null
    private var desktopKeyboardButton: com.droiddeck.launcher.input.DesktopKeyboardButton? = null
    private var lastUserPressMs = 0L
    private var pressDownX = 0f
    private var pressDownY = 0f
    private var pressTravel = 0f
    private var pressMoved = false
    private var controllerSettings by mutableStateOf<ControllerPrefs.Settings?>(null)
    private val sessionClipboard by lazy {
        SessionClipboard(this) {
            window.decorView.hasWindowFocus() || secondScreenPresentation?.window?.decorView?.hasWindowFocus() == true
        }
    }
    private val sessionTextInput by lazy {
        SessionTextInput(this) {
            window.decorView.hasWindowFocus() || secondScreenPresentation?.window?.decorView?.hasWindowFocus() == true
        }
    }
    private var watching = true
    private lateinit var touchpad: TouchpadGestures
    private lateinit var directTouchHold: DirectTouchHold
    private lateinit var twoFingerGestures: com.droiddeck.launcher.input.TwoFingerGestures
    private lateinit var threeFingerTap: com.droiddeck.launcher.input.ThreeFingerTap
    private lateinit var touchscreenGestures: TouchscreenGestures
    private var gestureConfig = com.droiddeck.launcher.input.TouchGestureConfig()
    private var gestureGame by mutableStateOf<String?>(null)
    private var gestureSettingsOpen by mutableStateOf(false)
    private var steamImportAsk by mutableStateOf<com.droiddeck.launcher.session.SteamImportPrompt.Ask?>(null)
    private var steamImportAnswered: String? = null
    private var directHoldBehavior by mutableStateOf(com.droiddeck.launcher.input.TouchGestureConfig.MOUSE_BEHAVIOR_CLICK)
    private var relativeMouseMode by mutableIntStateOf(0)
    @Volatile private var appliedRelativeMouseMode: Int? = null
    private val agentReadyListener: () -> Unit = {
        relativeMouseRetries = 0
        requestRelativeMouse()
        appliedOverlayPlanes = null
        overlayPlanesRetries = 0
        requestOverlayPlanes()
    }
    private val appTextFocus get() = wowChat.request != null
    private val wowChat by lazy { com.droiddeck.launcher.ui.WowChat(this, ::sendWowChat, ::cancelWowChat, ::readGameField) }
    private var wowChatBottom: SecondScreenPresentation? = null
    private var wowChatOnTop by mutableStateOf(false)
    private var recognizedGesture by mutableStateOf<TouchscreenGestures.Gesture?>(null)
    private var gesturePointerX = 0f
    private var gesturePointerY = 0f
    private var gesturePointerReady = false
    private val gestureTouchStreamGate = GestureTouchStreamGate()
    private val clearRecognizedGesture = Runnable { recognizedGesture = null }
    private val gestureKeysDown = mutableSetOf<Int>()
    private lateinit var scrollTouch: ScrollTouchGestures
    private lateinit var padMouse: PadMouse
    @Volatile private var padMouseOn = false
    private var padMouseCheckedAt = 0L
    private var scrollTouchGesture = false
    private var scrollRestX = 0f
    private var scrollRestY = 0f
    private var touchMode by mutableStateOf(SessionPrefs.TOUCH_AUTO)
    private var cursorPos by mutableStateOf(androidx.compose.ui.geometry.Offset(-100f, -100f))
    private var cursorVisible by mutableStateOf(false)
    private var floodColor by mutableStateOf<Int?>(null)
    private val cursorHide = Runnable { cursorVisible = false }
    private var lastPadInputMs = 0L
    private val cursorBuf = IntArray(WaylandCompositor.CURSOR_BUF_INTS)
    private val cursorPosBuf = IntArray(2)
    private var cursorSerial = 0
    private var clientHidesCursor = false
    private var mouseOwnsCursor = false
    private var pointerLocked = false
    private var desktopGrabTapAt = 0L
    private var desktopGrabTaps = 0
    private var desktopMousePlaced = false
    private val pointerLockListener = WaylandCompositor.PointerLockListener { locked, _, _ ->
        uiHandler.post {
            if (pointerLocked == locked) return@post
            gesturePointerReady = false
            pointerLocked = locked
            Log.i(TAG, "pointer lock " + if (locked) "taken by a program" else "released")
            if (locked) desktopGrabTaps = 0
            if (programLocksPointer()) openEvdevMouse() else closeEvdevMouse()
            padMouseCheckedAt = 0L
            if (::padMouse.isInitialized) padMouseMode()
            if (locked && ::touchpad.isInitialized) {
                drawnRect()?.let { touchpad.place(it.centerX(), it.centerY()) }
                cursorVisible = false
            }
            if (!locked && mouseOwnsCursor) {
                uiHandler.removeCallbacks(cursorResync)
                uiHandler.post(cursorResync)
            }
            updatePointerCapture()
        }
    }
    private var cursorImage by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    private var cursorHotX by mutableStateOf(0)
    private var cursorHotY by mutableStateOf(0)
    private var cursorImageScale by mutableStateOf(1f)
    private var cursorResyncIdle = 0
    private val cursorResync = object : Runnable {
        override fun run() {
            if (syncClientCursor() && clientHidesCursor) {
                cursorVisible = false
                if (!mouseOwnsCursor) return
            }
            if (mouseOwnsCursor) {
                if (pointerLocked) return
                alignCursorToGuest()
                if (!clientHidesCursor) cursorVisible = true
                uiHandler.postDelayed(this, 60)
                return
            }
            if (touchDrivesPointer()) return
            cursorResyncIdle = if (alignCursorToGuest()) 0 else cursorResyncIdle + 1
            if (!cursorVisible || pointerLocked) return
            if (cursorResyncIdle > CURSOR_RESYNC_IDLE_TICKS) return
            uiHandler.postDelayed(this, 60)
        }
    }

    private fun alignCursorToGuest(): Boolean {
        if (pointerLocked || !CompositorHost.isStarted) return false
        if (!WaylandCompositor.nativeCursorInputPos(cursorPosBuf)) return false
        if (outputView().width <= 0 || outputView().height <= 0) return false
        val x = cursorPosBuf[0] / InputSpace.WIDTH.toFloat() * outputView().width
        val y = cursorPosBuf[1] / InputSpace.HEIGHT.toFloat() * outputView().height
        if (kotlin.math.abs(x - cursorPos.x) < 0.75f && kotlin.math.abs(y - cursorPos.y) < 0.75f) return false
        cursorPos = androidx.compose.ui.geometry.Offset(x, y)
        return true
    }
    private val uiHandler = Handler(Looper.getMainLooper())
    private var backTapOpenedDrawer = false
    private val backTapsAtOnce: Boolean get() = SessionState.mode != SessionService.MODE_STEAM
    private val backTaps = com.droiddeck.launcher.input.BackTaps(
        windowMs = { backDoubleTapMs.toLong() },
        atOnce = { backTapsAtOnce },
        onTap = { performBackAction(double = it) },
        sameAction = { SessionState.mode != SessionService.MODE_STEAM },
    )
    private val backQamInput = com.droiddeck.launcher.input.BackQamInput(
        setPressed = { padBridge?.setBackQamPressed(it) },
        onTap = { performBackAction(double = it) },
        doubleTapMs = { backDoubleTapMs.toLong() },
        onCancel = { padBridge?.cancelBackQam() },
        holds = { backHold },
        atOnce = { backTapsAtOnce },
        sameAction = { SessionState.mode != SessionService.MODE_STEAM },
    )
    private val mouseBackInput = com.droiddeck.launcher.input.MouseBackInput(
        sendRight = { down -> heldButtons.set(32, PointerGestures.BTN_RIGHT, down) },
        mouseAttached = ::externalMouseAttached,
    )
    private var lastExternalMouse: InputDevice? = null
    private val usbMenuHold = com.droiddeck.launcher.input.MouseMenuHold(
        schedule = { runnable, ms -> uiHandler.postDelayed(runnable, ms) },
        cancel = { uiHandler.removeCallbacks(it) },
        onMenu = { releasePads(); drawerOpen = true },
    )
    private val usbMouse = com.droiddeck.launcher.input.UsbMouse(this, object : com.droiddeck.launcher.input.UsbMouse.Listener {
        override fun onMove(dx: Int, dy: Int) {
            usbMenuHold.onMove(dx, dy)
            onRelativeMouse(dx.toFloat(), dy.toFloat())
        }
        override fun onButton(index: Int, down: Boolean) {
            if (down) lastUserPressMs = android.os.SystemClock.uptimeMillis()
            heldButtons.set(8, USB_MOUSE_BUTTONS[index], down)
            usbMenuHold.onButton(index, down)
        }
        override fun onWheel(steps: Int) = sendSceneWheel(-steps)
        override fun onChanged() = updatePointerCapture()
        override fun onLost() {
            usbMenuHold.reset()
            heldButtons.release(8)
            updatePointerCapture()
            requestRelativeMouse()
        }
    })
    private var pointerCaptureRefused = false
    // Android grants capture on the focused display, which the phone's own screen is; only sessions shown on
    // another display, like REDMAGIC's cast-mode virtual display, are refused, so only they ask for the USB mouse.
    private val usbMouseFallback = Runnable {
        if (window.decorView.hasPointerCapture() || window.decorView.display?.displayId == android.view.Display.DEFAULT_DISPLAY) return@Runnable
        pointerCaptureRefused = true
        if (usbMouse.grab()) Log.i(TAG, "pointer capture refused; reading the USB mouse directly")
    }
    private var drawerDirectionKey = KeyEvent.KEYCODE_UNKNOWN
    private var drawerDirectionDownTime = 0L
    private var drawerDirectionDeviceId = -1
    private var drawerDirectionRepeatCount = 0
    private val drawerFirstRepeatDelayMs = ViewConfiguration.getKeyRepeatTimeout().toLong()
    private val drawerSlowRepeatIntervalMs = maxOf(
        ViewConfiguration.getKeyRepeatDelay().toLong(), DRAWER_SLOW_REPEAT_FLOOR_MS,
    )
    private val drawerDirectionRepeat = object : Runnable {
        override fun run() {
            if (drawerDirectionKey == KeyEvent.KEYCODE_UNKNOWN) return

            val now = SystemClock.uptimeMillis()
            val heldMs = now - drawerDirectionDownTime
            val progress = ((heldMs - drawerFirstRepeatDelayMs).toFloat() / DRAWER_REPEAT_ACCELERATION_MS)
                .coerceIn(0f, 1f)
            val intervalMs = (
                drawerSlowRepeatIntervalMs +
                    (DRAWER_FAST_REPEAT_INTERVAL_MS - drawerSlowRepeatIntervalMs) * progress
                ).toLong()

            dispatchDrawerKey(KeyEvent.ACTION_DOWN, ++drawerDirectionRepeatCount, now)
            uiHandler.postDelayed(this, intervalMs)
        }
    }
    private val resumeKeysDown = mutableSetOf<Pair<Int, Int>>()
    private val drawerShortcutKeysDown = mutableSetOf<Pair<Int, Int>>()

    private var drawerOpenState by mutableStateOf(false)
    private var typingReturnMode: SecondScreenMode? = null
    private var drawerDocked by mutableStateOf(false)
    /** The menu is open as a floating panel in the immersive Quest view instead of over this window. */
    private var drawerXr by mutableStateOf(false)
    private var drawerPinned by mutableStateOf(false)
    private var drawerLayerOpen = false
    private var drawerBackRequests by mutableIntStateOf(0)
    private var drawerOpen: Boolean
        get() = drawerOpenState
        set(value) {
            if (value == drawerOpenState) {
                if (!value && drawerPinned) {
                    drawerPinned = false
                    if (drawerDocked) closeDockedMenu()
                }
                return
            }
            drawerLayerOpen = false
            drawerPinned = false
            if (value) {
                directController = com.droiddeck.launcher.session.DirectControllerSwitch.state(this)
                releaseHeldKeys()
                drawerXr = com.droiddeck.launcher.session.xr.XrPanels.showMenu()
                drawerDocked = !drawerXr && dockDrawer() && openDockedMenu()
            }
            drawerOpenState = value
            if (!value && drawerXr) {
                drawerXr = false
                com.droiddeck.launcher.session.xr.XrPanels.hideMenu()
            }
            if (!value && drawerDocked) closeDockedMenu()
        }
    private val agentDrawerHost = object : com.droiddeck.launcher.agent.AgentDrawer.Host {
        override fun drawer(open: Boolean?, page: String?): org.json.JSONObject {
            val offered = com.droiddeck.launcher.ui.offeredDrawerPages(achievementsInFront != null)
            if (page != null) drawerPage = com.droiddeck.launcher.agent.AgentDrawer.pageNamed(page, offered)
            when (open) {
                true -> if (!drawerOpen) { releasePads(); drawerOpen = true }
                false -> drawerOpen = false
                null -> {}
            }
            return org.json.JSONObject().put("open", drawerOpen).put("docked", drawerDocked)
                .put("page", drawerPage.name.lowercase())
                .put("pages", org.json.JSONArray(offered.map { it.name.lowercase() }))
        }
    }
    private val dockedMenuIdle: Boolean get() = com.droiddeck.launcher.input.DualScreen.menuIdleOnBottom(drawerOpen, drawerDocked, drawerPinned, dockedMenuController)
    private val dockedTouchOnly: Boolean get() = drawerOpen && drawerDocked && !dockedMenuController
    private val menuOwnsController: Boolean get() = com.droiddeck.launcher.input.DualScreen.menuOwnsController(drawerOpen, drawerDocked, dockedMenuController)
    private var quitFrom by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    private var quitFlooded = false
    private var leaving by mutableStateOf(false)
    private var closeAtOnce = false
    private var drawerComponents by mutableStateOf<ComponentsManager.Snapshot?>(null)
    private var drawerDefaultProton by mutableStateOf<String?>(null)
    private val drawerComponentMenu by lazy { ComponentsMenu(this, uiHandler) }
    private var drawerGameProfileId by mutableStateOf<Long?>(null)
    private var drawerGameProfileSelectionMade = false
    private var fpsLimit by mutableStateOf(SessionState.fpsLimit)
    private var cornerTap by mutableStateOf(false)
    private fun fpsLimitKey(): String? = if (SessionState.running) SessionPrefs.fpsLimitKey(SessionState.mode, SessionState.gameId)
        else SessionPrefs.fpsLimitKey(intent.getStringExtra(SessionService.EXTRA_MODE), intent.getStringExtra(SessionService.EXTRA_GAME_ID))
    private var blackFrameInsertion by mutableStateOf(false)
    private var hdrWanted by mutableStateOf(false)
    private var hdrAvailable by mutableStateOf(false)

    private fun noSteamSession(): Boolean = (SessionState.mode == SessionService.MODE_RUN &&
        SessionState.program in setOf(
            com.droiddeck.launcher.session.NoSteamLaunch.PROTON_RUN, com.droiddeck.launcher.session.NoSteamLaunch.EPIC,
            com.droiddeck.launcher.session.NoSteamLaunch.BATTLENET,
        )) || SessionState.mode == SessionService.MODE_DESKTOP
    private val drawerGameInventory = GameProfileInventoryCache<Library.SteamGame>()
    @Volatile private var drawerGameInventoryRevision = 0L
    private var drawerGameFexPresetSaving by mutableStateOf(false)
    private var drawerGameNoSteamSaving by mutableStateOf(false)
    private val drawerGameProfileFollowState = GameProfileFollowState()
    private data class DrawerGameProfileRefresh(
        val followsSteam: Boolean,
        val requestedAppId: Long?,
        val inventoryRevision: Long,
    )
    private data class DrawerGameProfileResult(
        val profiles: List<Pair<Long, String>>,
        val selectedAppId: Long?,
        val profile: SelectedGameProfile?,
        val error: Exception? = null,
    )
    private var drawerGameProfileRefresh by mutableStateOf(GameProfileRefreshState<DrawerGameProfileResult>())
    private val drawerGameProfileRefreshes = LatestRequestCoordinator<DrawerGameProfileRefresh>()
    private var drawerPage by mutableStateOf(SessionDrawerPage.CONTROLLER)
    private var drawerControllerActive by mutableStateOf(false)
    private var backHold by mutableStateOf(true)
    private var dockedMenuController by mutableStateOf(false)
    private var sessionFullscreenMode by mutableStateOf(FullscreenMode.ALWAYS)
    private var sessionOrientation by mutableStateOf(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    private var dualScreenSessionMode by mutableStateOf(com.droiddeck.launcher.input.DualScreen.MODE_AUTO)
    private var backActionsInverted by mutableStateOf(false)
    private var backDoubleTapMs by mutableStateOf(500)
    private var lowLatency by mutableStateOf(true)
    private var evdevMouseOn by mutableStateOf(false)
    private var directCursorOn by mutableStateOf(false)
    private var mouseWriter: com.droiddeck.launcher.input.FakeInputWriter? = null
    private var evdevMouseActive = false
    private var lastMouseX = Float.NaN
    private var lastMouseY = Float.NaN
    private var padType by mutableStateOf(SessionPrefs.CONTROLLER_DECK)
    private var pcKeyboardOpen by mutableStateOf(false)
    private var pcKeyboardTop = Float.MAX_VALUE
    private var touchOnPcKeyboard = false
    private var pcKeyboardAutoOpened = false
    private var fieldKeyboardOnPrimary = false
    private var pendingFieldKeyboard = false
    private var fieldKeyboardImeShown = false
    private var achievementsInFront by mutableStateOf<AchievementsInFront?>(null)
    private var achievementsOpen by mutableStateOf(false)
    private var hudOn by mutableStateOf(true)
    private var gpuClockPin by mutableStateOf(false)
    private var hudConfig by mutableStateOf<Map<String, String>>(emptyMap())
    private var hudColor by mutableStateOf(SessionPrefs.HUD_COLOR_MINT)
    private var hudOpacity by mutableStateOf(SessionPrefs.HUD_OPACITY_DEFAULT)
    private var upscaler by mutableStateOf(0)
    private var upscaleSharpness by mutableStateOf(75)
    private var effects by mutableStateOf(ScreenEffects.OFF)
    private var observedScreenEffectsProfileId by mutableStateOf<String?>(null)
    private var screenEffectsTarget by mutableStateOf(SCREEN_EFFECTS_TARGET_AUTO)
    private var screenEffectsProfileRevision by mutableIntStateOf(0)
    private var cardboard by mutableStateOf(Cardboard.OFF)
    private var headTracker: HeadTracker? = null
    private var steamVrStatus by mutableStateOf<SteamVr.Status?>(null)
    private var steamVrSwitchedPicture by mutableStateOf(false)
    private var steamVrSeenRunning = false
    private val steamVrRecovery by lazy { com.droiddeck.launcher.gpu.SteamVrRecovery(this) {
        resumed && !ended && SessionState.running && !isInPictureInPictureMode
    } }
    private var activeCardboard = Cardboard.OFF
    private var glasses by mutableStateOf(Glasses.state.value)
    private var glassesSettings by mutableStateOf(Glasses.settings.value)
    private var glassesScreen: GlassesScreen? = null
    private var glassesOutputActive by mutableStateOf(false)
    private var bottomGame: com.droiddeck.launcher.ui.BottomGameScreen? = null
    private var bottomOutputActive by mutableStateOf(false)
    private val topDesktopKeys = mutableSetOf<Pair<Int, Int>>()
    private var bottomRecoveries = 0
    private var gameOnBottom by mutableStateOf(SessionState.gameOnBottom)
    private var bottomSwapAvailable by mutableStateOf(false)
    private var pausedFrame by mutableStateOf<com.droiddeck.launcher.ui.PausedFrame?>(null)
    private var pausedFrameWanted = false
    private var pauseAnimated by mutableStateOf(false)
    private var freezing by mutableStateOf(false)
    private var leavingFrozen by mutableStateOf(false)
    private var thawing by mutableStateOf(false)
    private var thawImage by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    private var trackingRecovery by mutableStateOf<TrackingRecovery?>(null)
    private var glasses3dForVr = false
    private var ended = false
    private var glassesPresent = false
    private var steamVrAutoTried = false
    private var steamVrInstallTried = false
    @Volatile private var steamVrRequestGeneration = 0L
    private var headTracking by mutableStateOf(false)
    private var glassesSlot by mutableStateOf(0)
    private var glassesKey: List<Any?> = emptyList()
    private val glassesScope = kotlinx.coroutines.MainScope()
    private val hasRotationSensor by lazy {
        (getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager).let {
            it.getDefaultSensor(android.hardware.Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: it.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR)
        } != null
    }
    private val cardboardPrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == SessionPrefs.CARDBOARD_KEY) uiHandler.post { applyCardboard(SessionPrefs.cardboard(this)) }
    }
    private val screenEffectsProfilePrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == SessionPrefs.SCREEN_EFFECTS_ACTIVE_PROFILE_KEY) uiHandler.post {
            syncActiveScreenEffectsProfile()
        }
    }
    private val hdrPrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == SessionPrefs.hdrKey(hdrPrefMode())) uiHandler.post { hdrWanted = SessionPrefs.hdr(this, hdrPrefMode()) }
    }
    private val shortcutPrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == PhysicalShortcuts.KEY) {
            physicalShortcuts.bindings = PhysicalShortcuts.read(this)
        }
    }
    private var textureAnisotropy by mutableStateOf(0)
    private var textureLodBias by mutableStateOf(TextureFiltering.LOD_BIAS_OFF)
    private var drawerTextureAnisotropy by mutableStateOf<Int?>(null)
    private var drawerTextureLodBias by mutableStateOf<String?>(null)
    private var lossless by mutableStateOf(Lossless.State.NONE)
    private val xrHandPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (com.droiddeck.launcher.xr.AndroidXrEntry.readiness(this).canProbe)
            startActivity(android.content.Intent(this, AndroidXrActivity::class.java))
    }
    private var frameGen by mutableStateOf(FrameGen.Mode.OFF)
    private var frameGenActiveGameId by mutableStateOf<Long?>(null)
    private var frameGenActiveGameName by mutableStateOf<String?>(null)
    private var frameGenHasGameOverride by mutableStateOf(false)
    private var frameGenPip = false
    private val frameGenRequests = java.util.concurrent.atomic.AtomicInteger()
    private val frameGenActivityGeneration = synchronized(frameGenGlobalLock) {
        frameGenGlobalGeneration.incrementAndGet()
    }
    @Volatile private var frameGenActivityActive = true
    private val frameGenForcePending = java.util.concurrent.atomic.AtomicBoolean()
    @Volatile private var frameGenInventoryIds: Set<Long>? = null
    @Volatile private var frameGenInventoryRevision = -1L
    private val frameGenInventoryLock = Any()
    @Volatile private var frameGenInventoryLastAttemptAt = 0L
    private val frameGenInventoryRetryScheduled = java.util.concurrent.atomic.AtomicBoolean()
    private val frameGenInventoryRefreshScheduled = java.util.concurrent.atomic.AtomicBoolean()
    @Volatile private var frameGenInventoryRefreshDue = false
    @Volatile private var frameGenInventoryMissedAppId = 0L

    @Volatile private var appliedFrameGenMode: FrameGen.Mode? = null
    @Volatile private var appliedFrameGenHz: Float? = null
    private var fexPreset by mutableStateOf("")
    private var suspendPolicy by mutableStateOf(SessionPrefs.SUSPEND_MANUAL)
    private var steamDownloadsInBackground by mutableStateOf(false)
    private var oscMode by mutableStateOf(SessionPrefs.OSC_AUTO)
    private var oscRearButtons by mutableStateOf(false)
    private var oscTrackpads by mutableStateOf(false)
    private var onScreenButtonsVisible by mutableStateOf(false)
    private var secondScreenMode by mutableStateOf(SessionState.secondScreenMode)
    private var secondScreenDisplays by mutableStateOf<List<SecondScreenDisplay>>(emptyList())
    private var selectedSecondScreenDisplay by mutableStateOf(SessionState.secondScreenDisplay)
    private var started = false
    private var dualControlsProvisional: Boolean
        get() = SessionState.secondScreenProvisional
        set(value) { SessionState.secondScreenProvisional = value }
    private var sessionActivityDisplayId = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private var secondScreenPresentation: SecondScreenPresentation? = null
    private val inputWindowDisplays = mutableListOf<Int>()
    private val bottomScreenListener: () -> Unit = {
        if (secondScreenPresentation?.display?.displayId?.let(com.droiddeck.launcher.input.DualScreen::taken) == true) closeSecondScreen(reset = false)
        updateBottomGame()
        refreshSecondScreenDisplays()
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            notifyActivityDisplayStateChanged(displayId)
            refreshSecondScreenDisplays()
            updateBottomGame()
        }
        override fun onDisplayRemoved(displayId: Int) {
            if (refreshActivityDisplayId() && started) {
                SessionService.setActivityDisplay(this@SessionActivity, sessionActivityDisplayId)
            }
            updateBottomGame()
            refreshSecondScreenDisplays()
        }
        override fun onDisplayChanged(displayId: Int) {
            notifyActivityDisplayStateChanged(displayId)
            followPanelRefresh(displayId)
            updateBottomGame()
            refreshSecondScreenDisplays()
        }
    }

    @Suppress("DEPRECATION")
    private fun currentActivityDisplayId(): Int = windowManager.defaultDisplay.displayId

    private fun refreshActivityDisplayId(): Boolean {
        val current = if (Build.VERSION.SDK_INT >= 30) display?.displayId ?: currentActivityDisplayId()
            else currentActivityDisplayId()
        val changed = sessionActivityDisplayId != current
        sessionActivityDisplayId = current
        SessionState.activityDisplayId = current
        return changed
    }

    private fun notifyActivityDisplayStateChanged(changedDisplayId: Int) {
        val changed = refreshActivityDisplayId()
        if (started && (changed || changedDisplayId == sessionActivityDisplayId)) {
            SessionService.setActivityDisplay(this, sessionActivityDisplayId)
        }
    }

    private val refreshSettingObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            applyOutputPacing()
        }
    }

    private fun followPanelRefresh(displayId: Int) {
        if (!CompositorHost.isStarted) return
        val output = bottomGame?.takeIf { bottomOutputActive }?.display ?: glassesScreen?.display
            ?: (if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay) ?: return
        if (output.displayId != displayId) return
        applyOutputPacing()
    }
    private var isHomeApp by mutableStateOf(false)
    private var androidApps by mutableStateOf<List<HomeApp.LaunchableApp>>(emptyList())
    private var padConnected by mutableStateOf(false)

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            logInputDevice("connected", deviceId)
            if (!penSeen && InputDevice.getDevice(deviceId)?.let { PenStream.isPenDevice(it.sources) } == true) notePenSeen()
            joyConVr?.refresh()
            padBridge?.syncConnectedControllers()
            refreshControls()
            updatePointerCapture()
            requestRelativeMouse()
            updateHandCamera()
            refreshSecondScreenDisplays()
        }
        override fun onInputDeviceRemoved(deviceId: Int) {
            physicalShortcuts.onDeviceRemoved(deviceId)
            penStream.deviceRemoved(deviceId)
            Log.i(TAG, "input device $deviceId disconnected")
            dropMouseCursor()
            backQamInput.onDeviceRemoved(deviceId)
            mouseBackInput.onDeviceRemoved(deviceId)
            joyConVr?.refresh()
            physicalInputBindings?.disconnected(deviceId)
            padBridge?.onDeviceRemoved(deviceId)
            if (::padMouse.isInitialized) padMouse.reset()
            refreshControls()
            updatePointerCapture()
            requestRelativeMouse()
            updateHandCamera()
            refreshSecondScreenDisplays()
        }
        override fun onInputDeviceChanged(deviceId: Int) {
            joyConVr?.refresh()
            refreshControls()
            requestRelativeMouse()
            refreshSecondScreenDisplays()
        }
    }

    private var runtimeRemovalBlocked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) SessionState.inputForAllGames = false
        com.droiddeck.launcher.session.xr.XrPanels.setMenuHost(this)
        AgentGuest.readyListener = agentReadyListener
        com.droiddeck.launcher.agent.AgentAttachments.gameFrame = gameFrame
        // A thaw shows its ice from the first frame: the surface the rest waits for comes a few frames later, and
        // until then the plain loading screen would flash between the launcher's card and the thaw.
        if (!SessionState.running && intent.getBooleanExtra(SessionService.EXTRA_RESTORE_SNAPSHOT, false)) {
            com.droiddeck.launcher.ui.FrozenHandoff.thawImageFor(intent.getStringExtra(SessionService.EXTRA_SNAPSHOT_SLOT))?.let { thawImage = it }
            thawing = true
        }
        if (com.droiddeck.launcher.runtime.LinuxRuntimeInstaller.isRemoving() ||
            com.droiddeck.launcher.runtime.LinuxRuntimeInstaller.isMaintaining()) {
            runtimeRemovalBlocked = true
            android.widget.Toast.makeText(this, R.string.session_wait_removal, android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (savedInstanceState == null && SessionState.installing != null && !SessionState.running) {
            runtimeRemovalBlocked = true
            android.widget.Toast.makeText(this, R.string.main_wait_desktop_install, android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (!SessionState.running && com.droiddeck.launcher.stores.steam.SteamStore.blocksSession(intent)) {
            runtimeRemovalBlocked = true
            android.widget.Toast.makeText(this, R.string.steam_store_session_wait, android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (savedInstanceState == null && !SessionState.running && !com.droiddeck.launcher.stores.steam.SteamStore.downloading()) {
            // The Steam client signs in itself; the store's own sign-in must not overlap it.
            Thread({ com.droiddeck.launcher.stores.steam.SteamEngine.forget() }, "steam-store-signout").start()
        }
        if (!SessionState.running && SessionState.phase in setOf(SessionPhase.IDLE, SessionPhase.FAILED)) {
            val mode = intent.getStringExtra(SessionService.EXTRA_MODE) ?: SessionService.MODE_STEAM
            SessionState.programArgs = intent.getStringArrayExtra(SessionService.EXTRA_PROGRAM_ARGS)?.toList().orEmpty()
            SessionEvents.begin(this, mode, SessionPaths.label(mode, intent.getStringExtra(SessionService.EXTRA_PROGRAM)))
            SessionState.secondScreenAutoOpened = false
            SessionState.bottomMenu = false
            SessionState.secondScreenProvisional = false
            SessionState.secondScreenAutomatic = false
            SessionState.gameOnBottom = SessionPrefs.dualScreenSessionMode(this) == com.droiddeck.launcher.input.DualScreen.MODE_SWAPPED
            gameOnBottom = SessionState.gameOnBottom
        }
        if (!SessionState.running && SessionState.phase in setOf(SessionPhase.IDLE, SessionPhase.FAILED)) {
            SessionState.program = intent.getStringExtra(SessionService.EXTRA_PROGRAM)
            SessionState.programArgs = intent.getStringArrayExtra(SessionService.EXTRA_PROGRAM_ARGS)?.toList().orEmpty()
            SessionState.steamUi = intent.getStringExtra(SessionService.EXTRA_STEAM_UI)
            SessionState.steamUrl = intent.getStringExtra(SessionService.EXTRA_STEAM_URL)
            SessionState.steamVr = intent.getBooleanExtra(EXTRA_STEAMVR, false)
        } else if (intent.getBooleanExtra(EXTRA_STEAMVR, false) && SessionState.mode == SessionService.MODE_STEAM) {
            SessionState.steamVr = true
        }
        if (SessionState.steamVr) Glasses.prepareSteamVrStart()
        if (intent.action == SessionService.ACTION_AGENT_START) {
            SessionEvents.record("agent.start_requested", mapOf("mode" to SessionState.mode))
        }
        com.droiddeck.launcher.gpu.SteamVrHealth.begin(this, SessionState.sessionId)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!SessionState.running) {
            SessionState.fpsLimit = SessionPrefs.savedFpsLimit(this, fpsLimitKey())
        }
        fpsLimit = SessionState.fpsLimit
        com.droiddeck.launcher.power.PowerManager.setTargetListener { fps ->
            runOnUiThread {
                val value = if (fps > 0) fps else SessionPrefs.savedFpsLimit(this, fpsLimitKey())
                if (SessionState.fpsLimit != value) {
                    SessionState.fpsLimit = value
                    fpsLimit = value
                    applyOutputPacing()
                }
            }
        }
        cornerTap = SessionPrefs.drawerCornerTap(this)
        applyOutputPacing()
        if (!SessionState.running) {
            SessionState.followScales = SessionPrefs.followScales(this, displayMode(),
                com.droiddeck.launcher.session.SessionDisplay.panelSize(this))
        }
        applyFollowChoice()
        applyFollowOrientation(resources.configuration)
        sessionFullscreenMode = SessionPrefs.sessionFullscreenMode(this)
        applySessionFullscreen()
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        displayManager = getSystemService(DISPLAY_SERVICE) as DisplayManager
        refreshSecondScreenDisplays()

        if (!LinuxRuntime.isInstalled(this)) Log.i(TAG, "the Linux runtime is not installed; the loading screen installs it")

        val root = object : FrameLayout(this) {
            override fun dispatchCapturedPointerEvent(event: MotionEvent): Boolean =
                onCapturedPointer(event) || super.dispatchCapturedPointerEvent(event)
            override fun dispatchPointerCaptureChanged(hasCapture: Boolean) {
                super.dispatchPointerCaptureChanged(hasCapture)
                capturedTouchpad.cancel()
                heldButtons.release(64)
                Log.i(TAG, "pointer capture " + if (hasCapture) "on" else "off")
                if (hasCapture) {
                    pointerCaptureRefused = false
                    if (usbMouse.active) updatePointerCapture()
                } else {
                    releaseHeldInputOnCaptureLoss()
                    uiHandler.postDelayed(::updatePointerCapture, 250)
                }
            }
            override fun onResolvePointerIcon(event: MotionEvent, pointerIndex: Int): android.view.PointerIcon? =
                if (platformPointerShown == false && PenStream.isPen(event, pointerIndex)) pointerIcon
                else super.onResolvePointerIcon(event, pointerIndex)
        }
        sessionRoot = root
        window.decorView.setOnApplyWindowInsetsListener { view, insets ->
            applyNotchInset(insets)
            @Suppress("DEPRECATION")
            val fitted = (view.systemUiVisibility and View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN) == 0
            if (Build.VERSION.SDK_INT >= 30) windowKeyboard = if (fitted) insets.getInsets(android.view.WindowInsets.Type.ime()).bottom else 0
            view.onApplyWindowInsets(insets)
        }
        surfaceView = SurfaceView(this)
        surfaceView.holder.addCallback(this)
        root.addView(surfaceView)
        root.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
            if (r - l != or - ol || b - t != ob - ot) uiHandler.post { applyUnfoldedControls() }
        }

        val bridge = PadBridge(File(LinuxRuntime.sessionRoot(this), "dev/input"))
        bridge.setStickDeadZone(ControllerPrefs.deadZone(this))
        bridge.setBuiltinPad(SessionState.mode != SessionService.MODE_STEAM || SessionPrefs.builtinPad(this))
        padBridge = bridge
        inputRouter = InputRouter(inputOutput).also { bridge.setInputRouter(it); DeckControls.setRouter(it); physicalInputBindings = com.droiddeck.launcher.input.PhysicalInputBindings(it) }
        if (RedMagicAirTriggers.supported(this)) {
            airTriggerInput = AirTriggerInput(bridge, ::holdOnScreen, ::airTriggerTouched)
            RedMagicAirTriggers.restore(this)
        }
        refreshInputProfile()
        bridge.setOnChordInput(backQamInput::onChordInput)
        SessionState.padBridge = bridge
        if (Build.VERSION.SDK_INT >= 31) {
            val vr = com.droiddeck.launcher.input.JoyConVr(this, File(filesDir, ".wayland-rt/${com.droiddeck.launcher.input.JoyConVr.FILE}")) { taken, released ->
                if (joyConVr == null) return@JoyConVr
                taken.forEach(bridge::onDeviceRemoved)
                if (released.isNotEmpty()) bridge.syncConnectedControllers()
                updateHandCamera()
            }
            bridge.setExcluded(vr::owns)
            joyConVr = vr
        }
        SteamControllerBle.listener = { uiHandler.post { updatePadMotion(); refreshControls() } }
        steamController = SteamControllerBle(this, inputRouter).also { it.start() }
        padMotion = com.droiddeck.launcher.input.PadMotion(this) {
            @Suppress("DEPRECATION")
            (if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay)?.rotation ?: android.view.Surface.ROTATION_0
        }
        SessionState.deckPadListener = deckPadListener
        openDeckRing("activity created")
        bridge.setOnPlayerInput(::onPadInput)
        onScreenControls = OnScreenControls(this, bridge).also { controls ->
            controls.alpha = onScreenOpacityAlpha()
            controls.updateLayout(primaryInputLayout)
            controls.onTouchMiss = miss@{ event ->
                if (!gestureTouchStreamGate.accepts(GestureTouchStreamGate.Source.ON_SCREEN_CONTROLS, event)) return@miss
                event.offsetLocation(controls.left - surfaceView.left.toFloat(), controls.top - surfaceView.top.toFloat())
                handleTouch(event)
            }
            root.addView(controls)
        }
        keyboard = KeyboardHost(this, sendKeyEvent = ::dispatchImeKeyEvent, sendText = WaylandCompositor::textInputCommit).also { host ->
            host.onImeChanged = ::onPrimaryImeChanged
            root.addView(host)
        }
        desktopKeyboardButton = com.droiddeck.launcher.input.DesktopKeyboardButton(this) { showPrimaryKeyboard() }
            .also { root.addView(it) }
        touchpad = TouchpadGestures(PointerGestures.slop(this), pointerListener)
        directTouchHold = DirectTouchHold(PointerGestures.slop(this), pointerListener, directTouchSink)
        touchSlop = PointerGestures.slop(this)
        threeFingerTap = com.droiddeck.launcher.input.ThreeFingerTap(PointerGestures.slop(this) * 2)
        twoFingerGestures = com.droiddeck.launcher.input.TwoFingerGestures(PointerGestures.slop(this) * 2,
            object : com.droiddeck.launcher.input.TwoFingerGestures.Listener {
                override fun cancelTouch() {
                    WaylandCompositor.nativeSendTouch(3, -1, 0, 0)
                    directTouchHold.cancel()
                    scrollRestX = 0f
                    scrollRestY = 0f
                }
                override fun replay(event: MotionEvent) {
                    drawnRect()?.let { forwardTouch(event, it) }
                }
                override fun rightClick(x: Float, y: Float) {
                    if (!screenTapsClick) return
                    pointerListener.onLongPress()
                    pointerListener.onButton(PointerGestures.BTN_RIGHT, true, x, y)
                    surfaceView.postDelayed({ pointerListener.onButton(PointerGestures.BTN_RIGHT, false, x, y) }, 50L)
                }
                override fun scrollStart(x: Float, y: Float) = scrollListener.onMove(x, y)
                override fun scroll(dx: Float, dy: Float) = fingerScroll(dx, dy)
                override fun scrollEnd() = fingerScrollEnd()
            })
        touchscreenGestures = TouchscreenGestures(
            ViewConfiguration.get(this).scaledTouchSlop.toFloat(), gestureOutput,
        )
        refreshGestureConfig()
        root.isMotionEventSplittingEnabled = true
        surfaceView.setOnTouchListener { _, event ->
            if (!event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) && PenStream.penIndex(event) < 0) {
                false
            } else if (!gestureTouchStreamGate.accepts(GestureTouchStreamGate.Source.SURFACE, event)) {
                false
            } else handleTouch(event)
        }
        padMouse = PadMouse(padMouseListener)
        bridge.setTouchRoute(object : PadBridge.TouchRoute {
            override fun active(): Boolean = if (Looper.myLooper() == Looper.getMainLooper()) padMouseMode() else padMouseOn
            override fun accept(state: PadState) {
                if (Looper.myLooper() == Looper.getMainLooper()) padMouse.onTouchPad(state)
                else PadState().also { it.copyFrom(state) }.let { copy -> uiHandler.post { padMouse.onTouchPad(copy) } }
            }
        })
        scrollTouch = ScrollTouchGestures(PointerGestures.slop(this),
            android.view.ViewConfiguration.get(this).scaledMinimumFlingVelocity.toFloat(), scrollListener)
        applyPlatformPointer(appUiOwnsPointer())

        loading = LoadingState(this, steam = loadingMode() == SessionService.MODE_STEAM)
        if (!SessionState.running) {
            val repair = intent.getBooleanExtra(EXTRA_REPAIR_RUNTIME, false)
            intent.removeExtra(EXTRA_REPAIR_RUNTIME)
            val needRuntime = repair || com.droiddeck.launcher.runtime.LinuxRuntimeInstaller.installedVersion(this) == null
            val needResume = !needRuntime && com.droiddeck.launcher.runtime.DesktopCatalog.interrupted(this).isNotEmpty()
            val needDesktop = intent.getStringExtra(SessionService.EXTRA_MODE) == SessionService.MODE_DESKTOP &&
                (repair || !com.droiddeck.launcher.runtime.DesktopCatalog.desktopInstalled(this))
            val program = intent.getStringExtra(SessionService.EXTRA_PROGRAM)
            val protonUser = (intent.getStringExtra(SessionService.EXTRA_MODE) ?: SessionService.MODE_STEAM) == SessionService.MODE_STEAM ||
                program == com.droiddeck.launcher.runtime.BattleNet.PROGRAM || program == com.droiddeck.launcher.session.NoSteamLaunch.PROTON_RUN
            val needProton = protonUser && com.droiddeck.launcher.runtime.DesktopCatalog.protonSeedNeeded(this)
            if (needRuntime || needResume || needDesktop || needProton) installThenStart(needRuntime, needDesktop, needProton, needResume)
        }
        hud = DroidDeckHudHost(this)
        hud.onConfigChanged = { hudConfig = DroidDeckHudConfig.load(this) }
        hud.passesTouchAt = ::controlTakesTouchAt
        hud.attach(root, root.childCount)
        memoryHud = com.droiddeck.launcher.session.MemoryHud(this)
        hud.onPresentingWindowChanged = {
            CompositorHost.rearmFrameGen { applyFrameGen(force = true) }
        }
        if (SessionState.running && SessionState.firstFrameSeen) {
            loading.visible = false
            hud.start()
            memoryHud.start()
        }
        readPrefs()

        intent.getIntExtra(com.droiddeck.launcher.ui.EXTRA_FLOOD, 0).takeIf { it != 0 && loading.visible }?.let {
            floodColor = it
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(it))
        }
        sessionOverlay = createSessionOverlay()
        root.addView(object : FrameLayout(this) {
            override fun onResolvePointerIcon(event: MotionEvent, pointerIndex: Int): android.view.PointerIcon? =
                if (platformPointerShown == true) super.onResolvePointerIcon(event, pointerIndex) else null
        }.apply { addView(sessionOverlay) })
        if (airTriggerInput != null) airTriggerGlow = com.droiddeck.launcher.ui.AirTriggerGlow(this).also { root.addView(it) }
        setContentView(root)
        glassesScope.launch { Glasses.state.collect {
            glasses = it
            onGlassesChanged()
            updateJoyConTracking()
            updateHandCamera()
        } }
        glassesScope.launch { Glasses.settings.collect {
            glassesSettings = it
            onGlassesChanged()
            updateJoyConTracking()
            updateHandCamera()
        } }
        glassesScope.launch { com.droiddeck.launcher.handtracking.HandTracking.settings.collect { updateHandCamera() } }
        glassesScope.launch {
            var lastRunGameId: String? = null
            while (true) {
                updateTrackingRecovery()
                if (SessionState.mode == SessionService.MODE_RUN) {
                    val gameId = SessionState.gameId
                        ?.takeIf { it.toLongOrNull() != null }
                        ?: intent.getStringExtra(SessionService.EXTRA_GAME_ID)
                            ?.takeIf { it.toLongOrNull() != null }
                    if (gameId != lastRunGameId) {
                        lastRunGameId = gameId
                        if (drawerGameProfileFollowState.followsSteam) {
                            loadFrameGenFor(gameId?.toLongOrNull())
                        }
                        applyFrameGen()
                    }
                } else {
                    lastRunGameId = null
                }
                kotlinx.coroutines.delay(100)
            }
        }
        glassesScope.launch {
            while (true) {
                if (SessionState.running && SessionState.mode == SessionService.MODE_STEAM &&
                    (SessionState.steamVr || steamVrStatus == SteamVr.Status.RUNNING)) {
                    val lost = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.droiddeck.launcher.gpu.SteamVrHealth.deviceLost()
                    }
                    if (lost) steamVrRecovery.detected()
                }
                kotlinx.coroutines.delay(2000)
            }
        }
        pip = com.droiddeck.launcher.session.SessionPipController(this, ::pipBounds, ::showPipUi) {
            intent.getBooleanExtra(EXTRA_RETURN_HOME, false)
        }
        surfaceView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> pip.refresh() }
        pip.refresh()
        handleHomeGuideIntent(intent)

        updateOnScreenControls()
        WaylandCompositor.setFirstFrameListener(firstFrameListener)
        WaylandCompositor.setPointerLockListener(pointerLockListener)
        WaylandCompositor.setOverlayPlanesListener(overlayPlanesListener)
        WaylandCompositor.setRefreshTargetListener(refreshTargetListener)
        WaylandCompositor.setContentRateListener(contentRateListener)
        SessionEvents.markReadyIfPossible()
        SessionState.endListener = endListener
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (pipUi) return
                when {
                    ::loading.isInitialized && loading.ended -> finish()
                    // a thaw without a picture shows the plain loading screen, and is still cancelled from it
                    (thawing || intent.getBooleanExtra(SessionService.EXTRA_RESTORE_SNAPSHOT, false)) &&
                        ::loading.isInitialized && loading.visible -> SessionService.cancelThaw(this@SessionActivity)
                    inputSettingsOpen -> closeInputEditor()
                    dockedTouchOnly || backTaps.pending -> backTaps.tap()
                    drawerOpen -> drawerOpen = false
                    achievementsOpen -> closeAchievements()
                    pcKeyboardOpen -> pcKeyboardOpen = false
                    else -> backTaps.tap()
                }
            }
        })
        watchSession()
    }

    /** The keyboard's height in pixels: while this window fits the system bars, Compose inside it sees no keyboard. */
    private var windowKeyboard by androidx.compose.runtime.mutableIntStateOf(0)

    private fun createSessionOverlay(): ComposeView = ComposeView(this).apply {
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(com.droiddeck.launcher.ui.LocalWindowKeyboard provides windowKeyboard) {
            androidx.compose.runtime.LaunchedEffect(SessionState.running, SessionState.sessionId) {
                if (SessionState.running) {
                    gameZoom = SessionState.gameZoom
                    runCatching { WaylandCompositor.nativeSetZoom(gameZoom) }
                } else {
                    gameZoom = 1.0f
                    SessionState.gameZoom = 1.0f
                    runCatching { WaylandCompositor.nativeSetZoom(1.0f) }
                }
            }

            val activeEffectsProfileId = currentScreenEffectsProfileId()
            val effectsEditorTarget = if (drawerOpen) screenEffectsTarget else null
            val effectsEditorProfileId = activeEffectsProfileId.takeIf {
                effectsEditorTarget == SCREEN_EFFECTS_TARGET_AUTO
            }
            androidx.compose.runtime.LaunchedEffect(effectsEditorTarget, effectsEditorProfileId) {
                when (effectsEditorTarget) {
                    SCREEN_EFFECTS_TARGET_AUTO -> syncActiveScreenEffectsProfile()
                    null -> Unit
                    else -> syncScreenEffectsTarget(effectsEditorTarget)
                }
            }
            val uiPointer = appUiOwnsPointer()
            val cursorHidden = cursorHiddenByUi()
            androidx.compose.runtime.SideEffect {
                com.droiddeck.launcher.glasses.GlassesMenuMirror.setSessionMenuVisible(this@SessionActivity,
                    (drawerOpen || achievementsOpen || pcKeyboardOpen) && !pipUi && !drawerXr && steamVrStatus != SteamVr.Status.RUNNING)
            }
            androidx.compose.runtime.SideEffect { applyPlatformPointer(uiPointer) }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose { com.droiddeck.launcher.glasses.GlassesMenuMirror.setSessionMenuVisible(this@SessionActivity, false) }
            }
            androidx.compose.runtime.LaunchedEffect(drawerOpen, pcKeyboardOpen, achievementsOpen, inputSettingsOpen, pipUi, bottomOutputActive, wowChatOnTop) { updatePointerCapture() }
            androidx.compose.runtime.LaunchedEffect(bottomOutputActive) { hud.setHidden(pipUi || bottomOutputActive) }
            androidx.compose.runtime.LaunchedEffect(pipUi) {
                hud.setHidden(pipUi || bottomOutputActive)
                applyOutputPacing()
                if (pipUi != frameGenPip) {
                    frameGenPip = pipUi
                    if (::surfaceView.isInitialized) applyFrameGen()
                }
            }
            androidx.compose.runtime.LaunchedEffect(AgentGuest.steamKeyboard) { updateOnScreenControls() }
            androidx.compose.runtime.LaunchedEffect(AgentGuest.desktopTextField) { onDesktopTextField(AgentGuest.desktopTextField) }
            androidx.compose.runtime.LaunchedEffect(AgentGuest.gameTextField, AgentGuest.gameProgram) { onGameTextField(AgentGuest.gameTextField) }
            androidx.compose.runtime.LaunchedEffect(wowChat.request) { placeWowChat() }
            androidx.compose.runtime.LaunchedEffect(pipUi, pcKeyboardOpen) { updateDesktopKeyboardButton() }
            val keyboardRequestsSeen = androidx.compose.runtime.remember { intArrayOf(AgentGuest.keyboardRequests) }
            androidx.compose.runtime.LaunchedEffect(AgentGuest.keyboardRequests) {
                if (AgentGuest.keyboardRequests != keyboardRequestsSeen[0]) {
                    keyboardRequestsSeen[0] = AgentGuest.keyboardRequests
                    openBottomKeyboard()
                }
            }
            val keyboardDismissalsSeen = androidx.compose.runtime.remember { intArrayOf(AgentGuest.keyboardDismissals) }
            androidx.compose.runtime.LaunchedEffect(AgentGuest.keyboardDismissals) {
                if (AgentGuest.keyboardDismissals != keyboardDismissalsSeen[0]) {
                    keyboardDismissalsSeen[0] = AgentGuest.keyboardDismissals
                    secondScreenPresentation?.closeFieldKeyboard()
                    dismissFieldKeyboard()
                }
            }
            androidx.compose.runtime.LaunchedEffect(picturePosition, integerScaling, SessionState.running, pipUi, cardboard.enabled) { applyGameAlignment() }
            DroidDeckTheme {
            if (pipUi) {
                if (SessionState.suspended) androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    androidx.compose.material3.Text(getString(R.string.pip_suspended),
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.7f)).padding(6.dp))
                }
            } else {
            com.droiddeck.launcher.ui.FocusGlideHost(androidx.compose.ui.Modifier.fillMaxSize()) {
                CursorOverlay({ cursorPos }, cursorVisible && (!cursorHidden || onlyPcKeyboardOpen()) && !bottomOutputActive,
                    resources.displayMetrics.density,
                    cursorImage, cursorHotX, cursorHotY, cursorImageScale)

                if (memoryHud.text.isNotEmpty()) HudText(memoryHud.text, hudColor, hudOpacity)
                if (bottomOutputActive && !loading.visible) SwappedTopPanel()
                val phonePanel = glassesOutputActive && !loading.visible && !drawerOpen && !pcKeyboardOpen
                if (phonePanel) GlassesPhonePanel(glasses, steamVrStatus == SteamVr.Status.RUNNING, headTracking)
                if (trackingRecovery != null && !drawerOpen && !pcKeyboardOpen && !loading.visible) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { com.droiddeck.launcher.ui.TrackingRecoveryView(it) },
                        modifier = Modifier.fillMaxSize(),
                        update = { it.update(trackingRecovery, !glassesOutputActive && glasses.usable && glasses.sbs) },
                    )
                }
                if (!phonePanel && GlassesRendering.usesGlasses(glasses, glassesOutputActive, steamVrStatus == SteamVr.Status.RUNNING) &&
                    headTracking && !drawerOpen && !pcKeyboardOpen && !loading.visible) com.droiddeck.launcher.ui.GlassesRecenterButton(
                    controllerSettings?.tint ?: android.graphics.Color.rgb(90, 160, 255), controllerSettings?.opacity ?: 100,
                    onRecenterJoyCons = if (steamVrStatus == SteamVr.Status.RUNNING &&
                        glasses.usesSpatialControllers(glassesSettings) && glassesSettings.joyConTracking)
                        joyConVr?.let { { it.recenter() } } else null,
                ) { headTracker?.recenter() }
                val showGlassesShortcut = com.droiddeck.launcher.ui.rememberShowGlassesShortcut()
                if (!phonePanel && glasses.present && showGlassesShortcut && !drawerOpen && !pcKeyboardOpen && !loading.visible) com.droiddeck.launcher.ui.GlassesCornerButton(glassesSlot,
                    controllerSettings?.tint ?: android.graphics.Color.rgb(90, 160, 255), controllerSettings?.opacity ?: 100) {
                    drawerPage = com.droiddeck.launcher.ui.SessionDrawerPage.VR
                    drawerOpen = true
                }
                if (!drawerOpen && !pcKeyboardOpen && !loading.visible) {
                    com.droiddeck.launcher.ui.DrawerEntryHint(SessionState.mode == SessionService.MODE_STEAM, backActionsInverted) { drawerOpen = true }
                    if (cornerTap) com.droiddeck.launcher.ui.DrawerCornerTap { drawerOpen = true }
                    if (com.droiddeck.launcher.session.QuestExperimental.isSupported())
                        com.droiddeck.launcher.ui.DrawerEdgeSwipe { onBackPressedDispatcher.onBackPressed() }
                }
                if (freezing || SessionState.savingSnapshot || SessionState.snapshotSealed || leavingFrozen) com.droiddeck.launcher.ui.SessionFreezeOverlay(
                    // the last save's progress stays behind until the next save begins
                    pausedFrame, if (SessionState.savingSnapshot) SessionState.snapshotProgress else 0f, SessionState.snapshotSealed || leavingFrozen, "",
                    onCovered = { releaseFreezeHold() },
                )
                // also keyed on the count of finished saves: a save refused at once (storage short) is over before
                // the screen composes the flag it raised
                LaunchedEffect(SessionState.savingSnapshot, SessionState.snapshotSaves) { if (!SessionState.savingSnapshot) freezing = false }
                // the session ends a moment before this window does: its frozen card stays up until the launcher takes it over
                LaunchedEffect(SessionState.snapshotSealed) { if (SessionState.snapshotSealed) leavingFrozen = true }
                LaunchedEffect(SessionState.running) { if (SessionState.running && !SessionState.snapshotSealed) leavingFrozen = false }
                if (thawing) com.droiddeck.launcher.ui.SessionThawOverlay(thawImage, ready = !loading.visible, title = "", onCancel = { SessionService.cancelThaw(this@SessionActivity) }) { thawing = false }
                if (loading.visible && !(thawing && !loading.ended)) LoadingOverlay(
                    loading.step, loading.percent, loading.elapsed, loading.hint, loading.ended,
                    topic = loading.topic, readable = loading.readable,
                    title = loadingTitle(), steam = loadingMode() == SessionService.MODE_STEAM,
                    onCancel = { SessionService.cancelThaw(this@SessionActivity); finish() },
                    endedDetail = loading.endedDetail,
                    onRetry = { retrySession() },
                    onRepair = if (repairOffered) ({ repairRuntime() }) else null,
                    onShareLogs = { shareCurrentSessionLogs() },
                    onClose = { finish() },
                    flood = floodColor?.let { androidx.compose.ui.graphics.Color(it) },
                    onFlooded = {
                        floodColor = null
                        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
                    },
                )
                LaunchedEffect(AgentGuest.focusRevision, secondScreenDisplays.isNotEmpty(), drawerGameInventoryRevision) {
                    val startingActiveEffectsProfileId =
                        SessionPrefs.activeScreenEffectsProfileId(this@SessionActivity)
                    val nextGame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        if (SessionState.mode == SessionService.MODE_RUN) SessionState.program?.let { "program:$it" }
                        else {
                            val snapshot = AgentGuest.focus(this@SessionActivity)
                            val focused = snapshot?.optLong("focusedApp")?.takeIf { it > 0 && it != 769L }
                            val windows = snapshot?.optJSONArray("focusableApps")
                            focused?.toString() ?: windows?.let { values ->
                                (0 until values.length()).map { values.optLong(it) }
                                    .filter { it > 0 && it != 769L }.distinct().singleOrNull()?.toString()
                            }
                        }
                    }
                    if (SessionState.mode == SessionService.MODE_STEAM) {
                        val target = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            val games = LibraryCache.load(this@SessionActivity)
                            val cachedIds = games.mapNotNull { it.profileKey.toLongOrNull() }.toSet()
                            val inventoryIds = synchronized(frameGenInventoryLock) {
                                frameGenInventoryIds
                            }.orEmpty()
                            val id = AgentGuest.activeSteamAppId(
                                this@SessionActivity, cachedIds + inventoryIds
                            )
                            val activeGame = id?.let { activeId ->
                                games.firstOrNull { it.profileKey == activeId.toString() }
                            }
                            id to activeGame
                        }
                        if (target.first != frameGenActiveGameId) {
                            val previousActiveGameId = frameGenActiveGameId
                            frameGenActiveGameId = target.first
                            com.droiddeck.launcher.power.PowerManager.setSteamGame(target.first?.toString())
                            if ((target.first != null || previousActiveGameId != null) &&
                                SessionPrefs.activeScreenEffectsProfileId(this@SessionActivity) ==
                                    startingActiveEffectsProfileId
                            ) {
                                val activeEffectsProfileId = target.first?.let {
                                    SessionPrefs.screenEffectsProfileId(
                                        SessionService.MODE_STEAM,
                                        target.second?.gameIdString ?: it.toString(),
                                        null,
                                    )
                                }
                                SessionPrefs.setActiveScreenEffectsProfile(
                                    this@SessionActivity, activeEffectsProfileId,
                                )
                                observedScreenEffectsProfileId = activeEffectsProfileId
                                syncActiveScreenEffectsProfile()
                            }
                            if (drawerGameProfileFollowState.followsSteam) {
                                loadFrameGenFor(target.first)
                            }
                        }
                        frameGenActiveGameName = target.second?.name
                    }
                    if (nextGame != gestureGame) {
                        gestureGame = nextGame
                        refreshGestureConfig()
                        val inputChanges = inputGameKey() != SessionState.inputGame
                        if (inputChanges) releasePads()
                        restoreGamePanel(nextGame)
                        if (inputGameKey() != SessionState.inputGame) refreshInputProfile()
                    }
                    if (
                        SessionState.mode == SessionService.MODE_STEAM &&
                        CompositorHost.isStarted
                    ) {
                        applyFrameGen()
                    }
                    if (secondScreenDisplays.isNotEmpty()) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { com.droiddeck.launcher.session.TelemetryOutput.applyAutomatic(this@SessionActivity, nextGame) }
                    }
                }
                LaunchedEffect(drawerOpen, menuOwnsController, pcKeyboardOpen, achievementsOpen, gestureSettingsOpen, inputSettingsOpen, pipUi, SessionState.suspended, resumed, appTextFocus) {
                    updateOnScreenControls()
                    refreshAirTriggers()
                    padBridge?.setInputEnabled(resumed && !menuOwnsController && !pcKeyboardOpen && !achievementsOpen && !gestureSettingsOpen && !inputSettingsOpen && !pipUi && !appTextFocus && !SessionState.suspended)
                    if (!drawerOpen && backTapOpenedDrawer) {
                        backTaps.cancel()
                        backQamInput.cancelTap()
                        backTapOpenedDrawer = false
                    }
                    val otherPanel = pcKeyboardOpen || achievementsOpen || gestureSettingsOpen || inputSettingsOpen || pipUi || appTextFocus || SessionState.suspended
                    if (drawerOpen || otherPanel) {
                        if (otherPanel || !backTapOpenedDrawer) backTaps.cancel()
                        backQamInput.cancel(keepTap = backTapOpenedDrawer && !otherPanel)
                        com.droiddeck.launcher.input.HomeButtonShortcuts.cancel(this@SessionActivity)
                        cancelTouchGestures()
                    }
                }
                com.droiddeck.launcher.ui.GestureFeedback(recognizedGesture)
                val inputChanged = {
                    controllerSettings = ControllerPrefs.read(this@SessionActivity)
                    applyOnScreenOpacity()
                    oscMode = SessionPrefs.oscMode(this@SessionActivity, SessionState.mode == SessionService.MODE_STEAM)
                    padBridge?.setStickDeadZone(ControllerPrefs.deadZone(this@SessionActivity))
                    joyConVr?.refresh()
                    onScreenControls?.reload()
                    refreshInputProfile()
                    refreshControls()
                }
                if (inputSettingsOpen) when (val target = inputEditor) {
                    null -> com.droiddeck.launcher.ui.InputSettingsDialog(
                        onBack = { inputSettingsOpen = false; secondScreenPresentation?.refreshControls() },
                        onChanged = inputChanged,
                    )
                    else -> com.droiddeck.launcher.ui.InputEditorWindow(target, onDismiss = { closeInputEditor() }, onChanged = inputChanged)
                }
                LaunchedEffect(Unit) {
                    val root = LinuxRuntime.rootDir(this@SessionActivity)
                    while (true) {
                        val ask = if (SessionState.running && SessionState.mode == SessionService.MODE_STEAM) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.droiddeck.launcher.session.SteamImportPrompt.read(root) }
                        } else null
                        steamImportAsk = ask?.takeIf { it.token != steamImportAnswered }
                        kotlinx.coroutines.delay(1500)
                    }
                }
                steamImportAsk?.takeIf { !loading.visible }?.let { ask ->
                    androidx.compose.runtime.key(ask.token) {
                        com.droiddeck.launcher.ui.SteamImportDialog(ask.games) { now ->
                            val root = LinuxRuntime.rootDir(this@SessionActivity)
                            Thread({
                                if (com.droiddeck.launcher.session.SteamImportPrompt.answer(root, ask.token, now)) runOnUiThread {
                                    steamImportAnswered = ask.token
                                    if (steamImportAsk?.token == ask.token) steamImportAsk = null
                                }
                            }, "steam-import-answer").start()
                        }
                    }
                }
                if (wowChat.asking) com.droiddeck.launcher.ui.WowChatChoiceDialog(wowChat)
                if (wowChatOnTop && wowChat.request != null) androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().imePadding(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
                ) { com.droiddeck.launcher.ui.WowChatPanel(wowChat) }
                if (gestureSettingsOpen) com.droiddeck.launcher.ui.TouchGestureDialog(
                    game = gestureGame,
                    onDismiss = { gestureSettingsOpen = false },
                    onSaved = { gestureSettingsOpen = false; refreshGestureConfig() },
                )
                androidx.compose.runtime.LaunchedEffect(drawerOpen, menuOwnsController) {
                    if (drawerOpen) {
                        syncLossless()
                        if (menuOwnsController) {
                            releasePads(keepBackTap = backTapOpenedDrawer)
                            androidx.compose.runtime.withFrameNanos { }
                            val requested = focusDrawer()
                            Log.i(TAG, "drawer root focus requested=$requested docked=$drawerDocked")
                        } else {
                            releaseDrawerDirection()
                        }
                    } else {
                        releaseDrawerDirection()
                    }
                }
                val glassesVr = glasses.usable && glasses.canControl
                val steamVrRequested = SessionState.steamVr
                val pollSteamVr = SteamVr.shouldPoll(steamVrStatus, cardboard.enabled,
                    steamVrSwitchedPicture, glassesVr, steamVrRequested) || (drawerOpen && drawerPage == SessionDrawerPage.VR)
                LaunchedEffect(pollSteamVr) {
                    while (pollSteamVr) {
                        val request = steamVrRequestGeneration
                        val session = SessionState.sessionId
                        val now = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            SteamVr.status(this@SessionActivity)
                        }
                        if (request == steamVrRequestGeneration && session == SessionState.sessionId) onSteamVrStatus(now)
                        kotlinx.coroutines.delay(3000)
                    }
                }
                LaunchedEffect(drawerOpen, achievementsOpen, AgentGuest.focusRevision, StoreAchievements.revision) {
                    if (!drawerOpen && !achievementsOpen) {
                        achievementsInFront = null
                        return@LaunchedEffect
                    }
                    val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { resolveAchievementsInFront() }
                            .onFailure { Log.w(TAG, "achievements in front: ${it.javaClass.simpleName}") }.getOrNull()
                    }
                    achievementsInFront = found
                    if (found == null) achievementsOpen = false
                }
                androidx.compose.runtime.LaunchedEffect(pcKeyboardOpen) { if (pcKeyboardOpen) releasePads(); updateOnScreenControls() }
                LaunchedEffect(pcKeyboardOpen, drawerOpen, achievementsOpen) {
                    if (pcKeyboardOpen || drawerOpen || achievementsOpen) padMouse.reset()
                }
                val panelShown = panelOverGame
                LaunchedEffect(panelShown) { boostGpuClock(panelShown && resumed) }
                if (pcKeyboardOpen) com.droiddeck.launcher.ui.PcKeyboard(
                    sendKey = { code, down -> if (CompositorHost.isStarted) sendGuestKey(code, down, 32) },
                    onAndroidKeyboard = { pcKeyboardOpen = false; togglePrimaryKeyboard() },
                    onClose = { pcKeyboardOpen = false },
                    onTop = { pcKeyboardTop = it },
                )
                if (!drawerDocked && !drawerXr) SessionMenu(
                    docked = false,
                    effectsEditorProfileId = effectsEditorProfileId,
                    effectsEditorTarget = effectsEditorTarget,
                )
                if (drawerOpen && !drawerDocked && !drawerXr && com.droiddeck.launcher.session.QuestExperimental.isSupported())
                    com.droiddeck.launcher.ui.DrawerEdgeSwipe { onBackPressedDispatcher.onBackPressed() }
                LaunchedEffect(achievementsOpen) {
                    if (achievementsOpen) {
                        releasePads()
                        withFrameNanos { }
                        sessionOverlay.requestFocus()
                    }
                }
                achievementsInFront?.takeIf { achievementsOpen }?.let { inFront ->
                    SessionAchievements(inFront.game, inFront.title, onClose = ::closeAchievements)
                }
                com.droiddeck.launcher.ui.AchievementNotificationOverlay()
                val autoResume = suspendPolicy == SessionPrefs.SUSPEND_AUTO || suspendPolicy == SessionPrefs.SUSPEND_NATIVE
                LaunchedEffect(SessionState.manualPause, SessionState.suspended) {
                    if (!SessionState.manualPause && !SessionState.suspended) pauseAnimated = false
                }
                SessionPausedOverlay(
                    suspended = (SessionState.suspended || SessionState.manualPause) && (!autoResume || SessionState.resumeFailed || SessionState.manualPause),
                    engaged = SessionState.resumeRequested || SessionState.resuming,
                    failures = SessionState.resumeFailures,
                    frame = pausedFrame,
                    animateIn = pauseAnimated,
                    title = pausedTitle(),
                    onResume = { SessionService.resume(this@SessionActivity) },
                    onFrameNeeded = ::requestPausedFrame,
                    onHidden = {
                        pausedFrame = null
                        pausedFrameWanted = false
                        pauseAnimated = false
                    },
                )
                if (leaving) com.droiddeck.launcher.ui.FloodSpread(
                    com.droiddeck.launcher.ui.LocalPalette.current.signal,
                    ball = if (loading.visible) com.droiddeck.launcher.ui.ThrobberSpot.ball else null,
                ) { completeLeave() }
                quitFrom?.let { from ->
                    val error = androidx.compose.material3.MaterialTheme.colorScheme.error
                    com.droiddeck.launcher.ui.LaunchFlood(
                        from, onProgress = {},
                        fromColors = error to androidx.compose.ui.graphics.lerp(error, androidx.compose.ui.graphics.Color.Black, 0.12f),
                        cornerAtRest = 20.dp,
                    ) { finishFlooded() }
                }
            }
        }
        }
        }
        }
    }

    @androidx.compose.runtime.Composable
    override fun XrMenuContent() {
        val activeEffectsProfileId = currentScreenEffectsProfileId()
        val effectsEditorTarget = if (drawerOpen) screenEffectsTarget else null
        val effectsEditorProfileId = activeEffectsProfileId.takeIf { effectsEditorTarget == SCREEN_EFFECTS_TARGET_AUTO }
        androidx.compose.runtime.LaunchedEffect(effectsEditorTarget, effectsEditorProfileId) {
            when (effectsEditorTarget) {
                SCREEN_EFFECTS_TARGET_AUTO -> syncActiveScreenEffectsProfile()
                null -> Unit
                else -> syncScreenEffectsTarget(effectsEditorTarget)
            }
        }
        SessionMenu(docked = true, effectsEditorProfileId = effectsEditorProfileId, effectsEditorTarget = effectsEditorTarget)
    }

    override fun xrSetMenuOpen(open: Boolean) {
        if (open != drawerOpen) drawerOpen = open
    }

    /**
     * In the immersive Quest view, Stop takes the user back to this window with the session still
     * running, and Stop SteamVR leaves at once instead of after the stop is noticed.
     */
    private fun leaveXrMenu() {
        if (!drawerXr) return
        drawerOpen = false
        com.droiddeck.launcher.session.xr.XrPanels.leaveImmersive()
    }

    override fun xrMenuBack() {
        if (drawerLayerOpen) drawerBackRequests++ else drawerOpen = false
    }

    override fun xrSendKey(code: Int, down: Boolean) {
        if (CompositorHost.isStarted) sendGuestKey(code, down, 32)
    }

    override fun xrTypeText(text: String) = xrKeys.type(text)

    override fun xrImmersiveChanged(active: Boolean) {
        if (active) {
            if (immersiveFlatSize == null) immersiveFlatSize = SessionState.outputSize
            resizeOutputForWindow(surfaceW, surfaceH)
            return
        }
        val flat = immersiveFlatSize
        immersiveFlatSize = null
        if (windowOutputSize(surfaceW, surfaceH) == null && flat != null) applyOutputSize(flat)
        else resizeOutputForWindow(surfaceW, surfaceH)
    }

    /** The output's size when the immersive view opened; this window may have no surface while it is up. */
    private var immersiveFlatSize: Pair<Int, Int>? = null

    override fun xrTapKey(keyCode: Int) = xrKeys.tap(keyCode)

    /** The VR keyboard's keys go straight to the game, past the menu and pad handling a real key passes through. */
    private val xrKeys by lazy {
        KeyboardHost(
            this,
            sendKeyEvent = { event ->
                CompositorHost.isStarted && (event.action != KeyEvent.ACTION_DOWN || event.repeatCount == 0) &&
                    com.droiddeck.launcher.input.GuestKeys.send(event) { code, pressed -> sendGuestKey(code, pressed, 16) }
            },
            sendText = { text -> if (CompositorHost.isStarted) WaylandCompositor.textInputCommit(text) },
        )
    }

    // The session menu's larger callbacks live outside it: the composable is close to the JVM's size limit for one method.
    private fun launchAndroidApp(app: HomeApp.LaunchableApp, displayId: Int?) {
        drawerOpen = false
        try {
            HomeApp.launch(this, app, displayId)
        } catch (_: Exception) {
            val label = secondScreenDisplays.firstOrNull { it.id == displayId }?.label
            val message = when {
                displayId == null || displayId == Display.DEFAULT_DISPLAY -> getString(R.string.android_app_open_failed_primary, app.label)
                label != null -> getString(R.string.android_app_open_failed_on, app.label, label)
                else -> getString(R.string.android_app_open_failed_display, app.label, displayId)
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private val menuOnHud: (Boolean) -> Unit = { on -> SessionPrefs.setHudEnabled(this@SessionActivity, on); hudOn = on; hud.refresh() }
    private val menuOnHudOnlyDuringGame: (Boolean) -> Unit = { on ->
        SessionPrefs.setHudOnlyDuringGame(this@SessionActivity, on)
        hud.refresh()
    }
    private val menuOnGpuClockPin: (Boolean) -> Unit = { on ->
        SessionPrefs.setGpuClockPin(this@SessionActivity, on)
        gpuClockPin = on
        Thread {
            synchronized(GpuClockPin) { GpuClockPin.sync(applicationContext)?.let { Log.i(TAG, it) } }
            runOnUiThread { gpuClockPin = gpuClockHeld() }
        }.start()
    }
    private val menuOnHudSetting: (String, String) -> Unit = { key, value -> hudConfig = DroidDeckHudConfig.set(this@SessionActivity, key, value); hud.applyConfig() }
    private val menuOnHudOrder: (Map<String, Boolean>, List<String>) -> Unit = { switches, order -> hudConfig = DroidDeckHudConfig.choose(this@SessionActivity, switches, order); hud.applyConfig() }
    private val menuOnHudReset: () -> Unit = { hudConfig = DroidDeckHudConfig.reset(this@SessionActivity); hud.applyConfig() }
    private val menuOnHudOrderReset: () -> Unit = { hudConfig = DroidDeckHudConfig.clearOrder(this@SessionActivity); hud.applyConfig() }
    private val menuOnGameZoom: (Float) -> Unit = { value ->
        gameZoom = value.coerceIn(1.0f, 3.0f)
        SessionState.gameZoom = gameZoom
        runCatching { WaylandCompositor.nativeSetZoom(gameZoom) }
    }
    private val menuOnPicturePosition: (String) -> Unit = { position ->
        SessionPrefs.setPicturePosition(this@SessionActivity, picturePortrait(), position)
        picturePosition = position
    }
    private val menuOnIntegerScaling: (Boolean) -> Unit = { enabled ->
        SessionPrefs.setIntegerScaling(this@SessionActivity, enabled)
        integerScaling = enabled
        applyGameAlignment()
    }
    private val menuOnUpscaleSharpness: (Int) -> Unit = { pct ->
        SessionPrefs.setUpscaleSharpness(this@SessionActivity, pct); upscaleSharpness = pct
        WaylandCompositor.nativeSetUpscaleSharpness(pct)
    }
    private val menuOnTextureAnisotropy: (Int?) -> Unit = { value ->
        drawerGameProfileId?.let { appId ->
            SessionPrefs.setGameTextureAnisotropy(this@SessionActivity, appId.toString(), value)
            drawerTextureAnisotropy = value
        } ?: value?.let {
            SessionPrefs.setTextureAnisotropy(this@SessionActivity, it)
            textureAniso

package com.swordfish.lemuroid.app.shared.game.viewmodel

import android.content.Context
import android.graphics.PointF
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.game.DsSingleScreen
import com.swordfish.lemuroid.app.shared.input.ButtonMapping
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.input.InputKey
import com.swordfish.lemuroid.app.shared.input.inputclass.getInputClass
import com.swordfish.lemuroid.app.shared.settings.ControllerConfigsManager
import com.swordfish.lemuroid.app.shared.settings.GameShortcutType
import com.swordfish.lemuroid.common.coroutines.launchOnState
import com.swordfish.lemuroid.common.coroutines.safeCollect
import com.swordfish.lemuroid.common.kotlin.NTuple2
import com.swordfish.lemuroid.common.kotlin.NTuple4
import com.swordfish.lemuroid.common.kotlin.filterNotNullValues
import com.swordfish.lemuroid.common.kotlin.toIndexedMap
import com.swordfish.lemuroid.common.kotlin.zipOnKeys
import com.swordfish.lemuroid.lib.controller.ControllerConfig
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.libretrodroid.Controller
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroView.Companion.MOTION_SOURCE_ANALOG_LEFT
import com.swordfish.libretrodroid.GLRetroView.Companion.MOTION_SOURCE_ANALOG_RIGHT
import com.swordfish.libretrodroid.GLRetroView.Companion.MOTION_SOURCE_DPAD
import com.swordfish.libretrodroid.Variable
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.launch
import timber.log.Timber

class GameViewModelInput(
    private val appContext: Context,
    private val system: GameSystem,
    private val systemCoreConfig: SystemCoreConfig,
    private val inputDeviceManager: InputDeviceManager,
    private val controllerConfigsManager: ControllerConfigsManager,
    private val retroGameView: GameViewModelRetroGameView,
    private val tilt: GameViewModelTilt,
    private val sideEffects: GameViewModelSideEffects,
    private val scope: CoroutineScope,
    // Lemuroid Plus: button mapping of this game, or of its system.
    private val game: com.swordfish.lemuroid.lib.library.db.entity.Game,
) : DefaultLifecycleObserver {
    private val buttonMapping = ButtonMapping.Runtime(appContext, game.systemId, game.fileName)

    // Lemuroid Plus shortcuts work on bound keys (what the RetroPad sees), like button mapping.
    private val heldBound = mutableSetOf<Int>()

    // Per player, the D-pad directions held on a controller and what each one sends to the game.
    private val heldDpad = mutableMapOf<Int, MutableMap<Int, Int>>()

    private data class SingleAxisEvent(val axis: Int, val action: Int, val keyCode: Int, val port: Int)

    private val controllerConfigsState = MutableStateFlow<Map<Int, ControllerConfig>>(mapOf())
    private val keyEventsFlow: MutableSharedFlow<KeyEvent?> = MutableSharedFlow()
    private val motionEventsFlow: MutableSharedFlow<MotionEvent> = MutableSharedFlow()

    fun getAllTiltConfigurations(): List<TiltConfiguration> {
        return controllerConfigsState.value[0]
            ?.tiltConfigurations
            ?: emptyList()
    }

    fun getControllerConfigState(): Flow<Map<Int, ControllerConfig>> {
        return controllerConfigsState
    }

    private fun sendStickMotions(
        event: MotionEvent,
        port: Int,
    ) {
        if (port < 0) return
        when (event.source) {
            InputDevice.SOURCE_JOYSTICK -> {
                if (controllerConfigsState.value[port]?.mergeDPADAndLeftStickEvents == true) {
                    sendMergedMotionEvents(event, port)
                } else {
                    sendSeparateMotionEvents(event, port)
                }
            }
        }
    }

    private fun sendMergedMotionEvents(
        event: MotionEvent,
        port: Int,
    ) {
        val events =
            listOf(
                readDpad(event, port),
                retrieveCoordinates(event, MotionEvent.AXIS_X, MotionEvent.AXIS_Y),
            )

        val xVal = events.maxByOrNull { abs(it.x) }?.x ?: 0f
        val yVal = events.maxByOrNull { abs(it.y) }?.y ?: 0f

        retroGameView.retroGameView?.sendMotionEvent(MOTION_SOURCE_DPAD, xVal, yVal, port)
        retroGameView.retroGameView?.sendMotionEvent(MOTION_SOURCE_ANALOG_LEFT, xVal, yVal, port)

        sendStickMotion(
            event,
            MOTION_SOURCE_ANALOG_RIGHT,
            MotionEvent.AXIS_Z,
            MotionEvent.AXIS_RZ,
            port,
        )
    }

    private fun sendStickMotion(
        event: MotionEvent,
        source: Int,
        xAxis: Int,
        yAxis: Int,
        port: Int,
    ) {
        val coords = retrieveCoordinates(event, xAxis, yAxis)
        retroGameView.retroGameView?.sendMotionEvent(source, coords.x, coords.y, port)
    }

    private fun sendSeparateMotionEvents(
        event: MotionEvent,
        port: Int,
    ) {
        val dpad = readDpad(event, port)
        retroGameView.retroGameView?.sendMotionEvent(MOTION_SOURCE_DPAD, dpad.x, dpad.y, port)
        sendStickMotion(
            event,
            MOTION_SOURCE_ANALOG_LEFT,
            MotionEvent.AXIS_X,
            MotionEvent.AXIS_Y,
            port,
        )
        sendStickMotion(
            event,
            MOTION_SOURCE_ANALOG_RIGHT,
            MotionEvent.AXIS_Z,
            MotionEvent.AXIS_RZ,
            port,
        )
    }

    private fun retrieveCoordinates(
        event: MotionEvent,
        xAxis: Int,
        yAxis: Int,
    ): PointF {
        return PointF(event.getAxisValue(xAxis), event.getAxisValue(yAxis))
    }

    fun sendKeyEvent(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (InputKey(keyCode) in event.device.getInputClass().getInputKeys()) {
            scope.launch {
                keyEventsFlow.emit(event)
            }
            return true
        }
        return false
    }

    /**
     * DS single-screen mode: R2 flips between the top and the bottom screen instead of reaching
     * the game (the DS has no R2). Returns true when the key was used here.
     */
    private var lastDsFlipAt = 0L

    private fun handleDsScreenKey(
        action: Int,
        keyCode: Int,
    ): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BUTTON_R2 || system.id != SystemID.NDS) return false
        if (action == KeyEvent.ACTION_DOWN) {
            // Some devices report one R2 press twice (as a button and as a trigger): flip once.
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastDsFlipAt < 300 && DsSingleScreen.active) return true
            lastDsFlipAt = now
            return swapScreens(showOffCard = true)
        }
        return DsSingleScreen.active
    }

    /**
     * DS / 3DS single screen: show the other screen (R2 on DS, Select + D-pad down, the touch pad's
     * swap button). False when the game isn't in single screen. A card says which screen shows.
     */
    fun swapScreens(showOffCard: Boolean = false): Boolean {
        val title = appContext.getString(R.string.game_overlay_ds_screen_title)
        val flipped = DsSingleScreen.flip(appContext, system.id, systemCoreConfig)
        if (flipped == null) {
            if (showOffCard) sideEffects.showCard(title, appContext.getString(R.string.game_overlay_ds_screen_off))
            return false
        }
        retroGameView.retroGameView?.updateVariables(Variable(flipped.key, flipped.value))
        val shown = if (DsSingleScreen.showingBottom) R.string.game_overlay_ds_screen_bottom else R.string.game_overlay_ds_screen_top
        sideEffects.showCard(title, appContext.getString(shown))
        return true
    }

    fun sendMotionEvent(event: MotionEvent): Boolean {
        scope.launch {
            motionEventsFlow.emit(event)
        }
        return true
    }

    fun getEnabledInputDevices(): Flow<List<InputDevice>> {
        return inputDeviceManager.getEnabledInputsObservable()
    }

    private fun updateControllers(controllers: Map<Int, ControllerConfig>) {
        retroGameView.retroGameView
            ?.getControllers()?.toIndexedMap()
            ?.zipOnKeys(controllers, this::findControllerId)
            ?.filterNotNullValues()
            ?.forEach { (port, controllerId) ->
                Timber.i("Controls setting $port to $controllerId")
                retroGameView.retroGameView?.setControllerType(port, controllerId)
            }
    }

    private fun findControllerId(
        supported: Array<Controller>,
        controllerConfig: ControllerConfig,
    ): Int? {
        return supported
            .firstOrNull { controller ->
                sequenceOf(
                    controller.id == controllerConfig.libretroId,
                    controller.description == controllerConfig.libretroDescriptor,
                ).any { it }
            }?.id
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)

        owner.launchOnState(Lifecycle.State.CREATED) {
            initializeControllerConfigsFlow()
        }

        owner.launchOnState(Lifecycle.State.CREATED) {
        }

        owner.launchOnState(Lifecycle.State.CREATED) {
            initializeGamePadKeysFlow()
        }

        owner.launchOnState(Lifecycle.State.CREATED) {
            initializeVirtualGamePadMotionsFlow()
        }

        owner.launchOnState(Lifecycle.State.CREATED) {
            initializeGamePadMotionsFlow()
        }

        owner.launchOnState(Lifecycle.State.RESUMED) {
            initializeControllersConfigFlow()
        }
    }

    private suspend fun initializeControllerConfigsFlow() {
        retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
        controllerConfigsState.safeCollect {
            updateControllers(it)
        }
    }

    private suspend fun initializeGamePadKeysFlow() {
        val pressedKeys = mutableSetOf<Int>()

        val filteredKeyEvents =
            keyEventsFlow
                .filterNotNull()
                .filter { it.repeatCount == 0 }
                .map { Triple(it.device, it.action, it.keyCode) }
                .distinctUntilChanged()

        val combinedObservable =
            combine(
                inputDeviceManager.getGameShortcutsObservable(),
                inputDeviceManager.getGamePadsPortMapperObservable(),
                inputDeviceManager.getInputBindingsObservable(),
                filteredKeyEvents,
                ::NTuple4,
            )

        combinedObservable
            .onStart {
                pressedKeys.clear()
                heldBound.clear()
            }
            .onCompletion {
                pressedKeys.clear()
                heldBound.clear()
            }
            .safeCollect { (shortcuts, ports, bindings, event) ->
                val (device, action, keyCode) = event
                val port = ports(device)
                val bindKeyCode = bindings(device)[InputKey(keyCode)]?.keyCode ?: keyCode

                if (port == 0 && handleDsScreenKey(action, bindKeyCode)) return@safeCollect

                if (port == 0) {
                    if (bindKeyCode == KeyEvent.KEYCODE_BUTTON_MODE && action == KeyEvent.ACTION_DOWN) {
                        sideEffects.showMenu(tilt, this)
                        return@safeCollect
                    }

                    if (action == KeyEvent.ACTION_DOWN) {
                        pressedKeys.add(keyCode)
                        heldBound.add(bindKeyCode)
                    } else if (action == KeyEvent.ACTION_UP) {
                        pressedKeys.remove(keyCode)
                        heldBound.remove(bindKeyCode)
                    }

                    // Our shortcuts (Settings > Button mapping): the key completing a combo isn't sent to the game.
                    if (action == KeyEvent.ACTION_DOWN) {
                        if (runShortcut(bindKeyCode)) return@safeCollect
                    }

                    shortcuts[device]?.forEach { shortcut ->
                        if (shortcut.keys.isNotEmpty() && pressedKeys.containsAll(shortcut.keys)) {
                            when (shortcut.type) {
                                GameShortcutType.MENU -> sideEffects.showMenu(tilt, this)
                                GameShortcutType.QUICK_LOAD -> sideEffects.loadQuickSave()
                                GameShortcutType.QUICK_SAVE -> sideEffects.saveQuickSave()
                                GameShortcutType.TOGGLE_FAST_FORWARD -> sideEffects.toggleFastForward()
                            }
                            return@safeCollect
                        }
                    }
                }

                port?.let {
                    val sent = buttonMapping.apply(bindKeyCode)
                    if (sent != ButtonMapping.UNBOUND) {
                        retroGameView.retroGameView?.sendKeyEvent(action, sent, it)
                    }
                }
            }
    }

    /** Runs the shortcut whose combo [keyCode] just completed. True when the key was used here. */
    private fun runShortcut(keyCode: Int): Boolean {
        when (buttonMapping.shortcutFor(keyCode, heldBound)) {
            ButtonMapping.Shortcut.MENU -> sideEffects.showMenu(tilt, this)
            ButtonMapping.Shortcut.FAST_FORWARD -> sideEffects.toggleFastForward()
            ButtonMapping.Shortcut.SAVE_STATE -> sideEffects.saveToNextSlot()
            ButtonMapping.Shortcut.LOAD_MENU -> sideEffects.showMenu(tilt, this, openLoad = true)
            ButtonMapping.Shortcut.SCREENSHOT -> sideEffects.takeScreenshot()
            // Only in DS / 3DS single screen; otherwise the keys reach the game as usual.
            ButtonMapping.Shortcut.SWAP_SCREENS -> return swapScreens()
            null -> return false
        }
        return true
    }

    /**
     * Controllers report their D-pad as an axis, not as buttons. A direction that isn't remapped
     * stays an axis, exactly as before; a remapped one is taken out and sent as the button it's
     * mapped to. Shortcuts with a direction (Select + down) also complete here (owner, 2026-12-28).
     */
    private fun readDpad(
        event: MotionEvent,
        port: Int,
    ): PointF {
        val x = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val horizontal = if (x <= -0.5f) KeyEvent.KEYCODE_DPAD_LEFT else if (x >= 0.5f) KeyEvent.KEYCODE_DPAD_RIGHT else null
        val vertical = if (y <= -0.5f) KeyEvent.KEYCODE_DPAD_UP else if (y >= 0.5f) KeyEvent.KEYCODE_DPAD_DOWN else null
        val pressed = setOfNotNull(horizontal, vertical)
        val held = heldDpad.getOrPut(port) { mutableMapOf() }

        (held.keys - pressed).forEach { direction ->
            // What was sent when it went down, even if the mapping changed meanwhile.
            val sent = held.remove(direction) ?: return@forEach
            if (port == 0) heldBound.remove(direction)
            if (sent != ButtonMapping.UNBOUND && sent != direction) {
                retroGameView.retroGameView?.sendKeyEvent(KeyEvent.ACTION_UP, sent, port)
            }
        }
        (pressed - held.keys).forEach { direction ->
            if (port == 0) heldBound.add(direction)
            val sent = if (port == 0 && runShortcut(direction)) ButtonMapping.UNBOUND else buttonMapping.apply(direction)
            held[direction] = sent
            if (sent != ButtonMapping.UNBOUND && sent != direction) {
                retroGameView.retroGameView?.sendKeyEvent(KeyEvent.ACTION_DOWN, sent, port)
            }
        }

        return PointF(
            if (horizontal == null || held[horizontal] == horizontal) x else 0f,
            if (vertical == null || held[vertical] == vertical) y else 0f,
        )
    }

    private suspend fun initializeVirtualGamePadMotionsFlow() {
        val events =
            combine(
                inputDeviceManager.getGamePadsPortMapperObservable(),
                motionEventsFlow,
                ::NTuple2,
            )

        events
            .mapNotNull { (ports, event) ->
                ports(event.device)?.let { it to event }
            }
            .map { (port, event) ->
                val axes = event.device.getInputClass().getAxesMap().entries

                axes.map { (axis, button) ->
                    val action =
                        if (event.getAxisValue(axis) > 0.5) {
                            KeyEvent.ACTION_DOWN
                        } else {
                            KeyEvent.ACTION_UP
                        }
                    SingleAxisEvent(axis, action, button, port)
                }.toSet()
            }
            .scan(emptySet<SingleAxisEvent>()) { prev, next ->
                next.minus(prev).forEach {
                    if (it.port == 0 && handleDsScreenKey(it.action, it.keyCode)) return@forEach
                    val sent = buttonMapping.apply(it.keyCode)
                    if (sent != ButtonMapping.UNBOUND) {
                        retroGameView.retroGameView?.sendKeyEvent(it.action, sent, it.port)
                    }
                }
                next
            }
            .safeCollect { }
    }

    private suspend fun initializeGamePadMotionsFlow() {
        val events =
            combine(
                inputDeviceManager.getGamePadsPortMapperObservable(),
                motionEventsFlow,
                ::NTuple2,
            )

        events
            .safeCollect { (ports, event) ->
                ports(event.device)?.let {
                    sendStickMotions(event, it)
                }
            }
    }

    private suspend fun initializeControllersConfigFlow() {
        // Back from the menu or Home: a direction let go meanwhile was never reported.
        heldDpad.values.forEach { heldBound.removeAll(it.keys) }
        heldDpad.clear()
        try {
            retroGameView.waitRetroGameViewInitialized()
            val controllers = controllerConfigsManager.getControllerConfigs(system.id, systemCoreConfig)
            controllerConfigsState.value = controllers
        } catch (e: Exception) {
            Timber.e(e)
        }
    }
}

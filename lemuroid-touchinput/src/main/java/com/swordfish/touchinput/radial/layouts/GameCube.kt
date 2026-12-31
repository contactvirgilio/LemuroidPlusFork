package com.swordfish.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.swordfish.touchinput.radial.LocalLemuroidPadTheme
import com.swordfish.touchinput.radial.controls.LemuroidControlCross
import com.swordfish.touchinput.radial.controls.LemuroidControlFaceButtons
import com.swordfish.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.swordfish.touchinput.radial.layouts.shared.SecondaryButtonMenu
import com.swordfish.touchinput.radial.layouts.shared.SecondaryButtonMenuPlaceholder
import com.swordfish.touchinput.radial.layouts.shared.SecondaryButtonStart
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.touchinput.radial.ui.LemuroidButtonForeground
import com.swordfish.touchinput.radial.ui.LemuroidControlBackground
import com.swordfish.touchinput.radial.ui.LemuroidPillForeground
import com.swordfish.touchinput.radial.ui.OutlineSurface
import gg.padkit.PadKitScope
import gg.padkit.anchors.Anchor
import gg.padkit.controls.ControlAnalog
import gg.padkit.controls.ControlButton
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlin.math.roundToInt

/*
 * GameCube's own arrangement (owner's pick B of mocks/gc_pad.py, 2026-12-31): the stick on top with the
 * D-pad below, a large A with B, X, Y and Z around it, the C stick below. No L1, L3, R3 or Select:
 * GameCube has none. Dolphin reads Z from R1, L from L2 and R from R2.
 */

/**
 * A button around A. [center] and [size] (its place's side, empty edge included) are measured in
 * halves of the whole dial, from its middle. Round, or [long] when its two shares of that place differ.
 */
private class FaceButton(
    keyCode: Int,
    val label: String,
    val center: Offset,
    val size: Float,
    val color: Color? = null,
    val widthShare: Float = 1f,
    val heightShare: Float = 1f,
    val turn: Float = 0f,
    val labelScale: Float = 1f,
) {
    val id = Id.Key(keyCode)
    val long get() = widthShare != heightShare
}

private val FACE_BUTTONS =
    listOf(
        FaceButton(KeyEvent.KEYCODE_BUTTON_A, "A", Offset(-0.04f, 0.04f), 0.58f, Color(0xFF2FB57A)),
        FaceButton(KeyEvent.KEYCODE_BUTTON_B, "B", Offset(-0.83f, 0.53f), 0.395f, Color(0xFFD6403F)),
        FaceButton(KeyEvent.KEYCODE_BUTTON_X, "X", Offset(0.85f, -0.10f), 0.56f, null, 0.48f, 1f, 8f, 0.64f),
        FaceButton(KeyEvent.KEYCODE_BUTTON_Y, "Y", Offset(-0.30f, -0.77f), 0.56f, null, 1f, 0.48f, -12f, 0.64f),
        FaceButton(KeyEvent.KEYCODE_BUTTON_R1, "Z", Offset(0.73f, -0.85f), 0.44f, Color(0xFF7C62D6), 1f, 0.49f, 0f, 0.8f),
    )

private val FACE_ANCHORS = FACE_BUTTONS.map { Anchor(it.center, persistentSetOf(it.id), it.size) }.toPersistentList()

private val FACE_FOREGROUNDS =
    FACE_BUTTONS.associate { button ->
        val foreground: @Composable (State<Boolean>) -> Unit = { FaceButtonForeground(button, it) }
        button.id to foreground
    }.toPersistentMap()

@Composable
private fun FaceButtonForeground(
    button: FaceButton,
    pressed: State<Boolean>,
) {
    BoxWithConstraints {
        // The pad draws a button a bit nearer to the middle than where it feels it: moved back there.
        val modifier = Modifier.offset(maxWidth * button.center.x / 2f, maxHeight * button.center.y / 2f)
        if (button.long) {
            LemuroidPillForeground(
                modifier = modifier,
                pressed = pressed,
                label = button.label,
                labelScale = button.labelScale,
                widthShare = button.widthShare,
                heightShare = button.heightShare,
                turn = button.turn,
                pressedColor = button.color,
            )
        } else {
            LemuroidButtonForeground(modifier = modifier, pressed = pressed, label = button.label, pressedColor = button.color)
        }
    }
}

/** A stick with its ring, also in the outline skin (the other pads show only the part that moves). */
@Composable
private fun PadKitScope.RingedStick(
    modifier: Modifier = Modifier,
    source: Int,
    label: String? = null,
    pressedColor: Color? = null,
) {
    val theme = LocalLemuroidPadTheme.current
    ControlAnalog(
        modifier = modifier.padding(theme.padding),
        id = Id.ContinuousDirection(source),
        foregroundSize = 0.5f,
        background = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val ring = Modifier.fillMaxSize(0.85f)
                if (theme.outline) {
                    OutlineSurface(modifier = ring, strokeColor = theme.outlineColor, strokeWidth = theme.outlineStroke)
                } else {
                    LemuroidControlBackground(ring)
                }
            }
        },
        foreground = { LemuroidButtonForeground(pressed = it, label = label, pressedColor = pressedColor) },
    )
}

/** Wider and a bit lower than the round place it gets, and centred on it. */
private fun Modifier.shoulder(): Modifier =
    layout { measurable, constraints ->
        val width = (constraints.maxWidth * 1.78f).roundToInt()
        val height = (constraints.maxHeight * 0.86f).roundToInt()
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place((constraints.maxWidth - width) / 2, (constraints.maxHeight - height) / 2)
        }
    }

@Composable
private fun PadKitScope.ShoulderButton(
    modifier: Modifier,
    keyCode: Int,
    label: String,
) {
    ControlButton(
        modifier = modifier.shoulder(),
        id = Id.Key(keyCode),
        background = { },
        foreground = { LemuroidPillForeground(pressed = it, label = label, labelScale = 1.2f) },
    )
}

@Composable
fun PadKitScope.GameCubeLeft(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutLeft(
        settings = settings,
        modifier = modifier,
        primaryDial = { RingedStick(source = ComposeTouchLayouts.MOTION_SOURCE_LEFT_STICK) },
        secondaryDials = {
            ShoulderButton(Modifier.radialPosition(110f), KeyEvent.KEYCODE_BUTTON_L2, "L")
            LemuroidControlCross(
                modifier = Modifier.radialPosition(-80f).radialScale(2.0f),
                id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD),
            )
            SecondaryButtonMenuPlaceholder(settings)
        },
    )
}

@Composable
fun PadKitScope.GameCubeRight(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutRight(
        settings = settings,
        modifier = modifier,
        primaryDial = {
            LemuroidControlFaceButtons(
                primaryAnchors = FACE_ANCHORS,
                background = { },
                idsForegrounds = FACE_FOREGROUNDS,
            )
        },
        secondaryDials = {
            ShoulderButton(Modifier.radialPosition(70f), KeyEvent.KEYCODE_BUTTON_R2, "R")
            SecondaryButtonStart(position = 2)
            RingedStick(
                modifier = Modifier.radialPosition(+80f - 180f).radialScale(2.0f),
                source = ComposeTouchLayouts.MOTION_SOURCE_RIGHT_STICK,
                label = "C",
                pressedColor = Color(0xFFF2C230),
            )
            SecondaryButtonMenu(settings)
        },
    )
}

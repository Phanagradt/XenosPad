package com.example.model

import android.view.KeyEvent
import com.squareup.moshi.JsonClass

const val LAYER_ID_BG_TOUCHPAD = "layer_bg_touchpad"
const val LAYER_ID_MAIN = "layer_main"

enum class BindingDomain(val displayName: String) {
    CONTROLLER("Controller"),
    MOUSE("Mouse"),
    KEYBOARD("Keyboard"),
    COMBO("Combo Macro"),
    ANALOG_AXIS("Analog Axis"),
    EXTRA("Extra")
}

enum class ControlType(val displayName: String) {
    BUTTON("Action Button"),
    ANALOG_STICK("Analog Stick"),
    TOUCHPAD("Camera Touchpad"),
    INVISIBLE_TOUCHPAD("Invisible Touchpad"),
    DPAD_CLUSTER("D-Pad"),
    WASD_CLUSTER("WASD Pad"),
    SHOULDER_PADDLE("Shoulder Paddle"),
    CANCEL_AIM("Cancel"),
    LAYER_TOGGLE("Layer Switch"),
    RADIAL_WHEEL("Radial Wheel"),
    SCREEN_MIRROR("Screen Mirror")
}

enum class ControlShape(val displayName: String) {
    CIRCLE("Circle"),
    PILL("Pill"),
    KEYCAP("Keycap"),
    HEX("Tactical Hex"),
    PADDLE("Paddle"),
    RING("Stick Ring"),
    CROSS("D-Pad Cross"),
    TOUCHPAD_RECT("Touchpad Zone")
}

enum class TriggerBehavior(val displayName: String, val subtitle: String) {
    HOLD("Hold", "Pressed while finger touches"),
    TOGGLE("Toggle", "Tap to latch on/off"),
    TURBO("Turbo", "Auto-repeat rapid fire"),
    HOLD_AIM_RELEASE_FIRE("Aim → Fire", "Hold to aim, release to fire")
}

enum class ControlAccent(val displayName: String, val hex: Long) {
    LIME("GeForce Lime", 0xFF8CE000),
    CYAN("Tactical Cyan", 0xFF00E5FF),
    AMBER("Turbo Amber", 0xFFFFB300),
    CORAL("Combat Coral", 0xFFFF5277),
    VIOLET("Macro Violet", 0xFFB388FF),
    SLATE("Stealth Slate", 0xFF9FB0C7)
}

enum class AxisPair(val displayName: String) {
    NONE("None"),
    LEFT_STICK("Left Stick (AXIS_X / AXIS_Y)"),
    RIGHT_STICK("Right Stick (AXIS_Z / AXIS_RZ)"),
    WASD_ANALOG("Keyboard 360° Analog (Smooth W/A/S/D)"),
    WASD_KEYS("Keyboard W / A / S / D"),
    ARROW_KEYS("Keyboard Arrow Keys"),
    DPAD_4WAY("Gamepad D-Pad 4-Way"),
    TOUCHPAD_ARROWS("Camera Pad • Arrow Keys"),
    TOUCHPAD_QE("Camera Pad • Q / E + Up/Down"),
    TOUCHPAD_IJKL("Camera Pad • I / J / K / L"),
    TOUCHPAD_DPAD("Camera Pad • Gamepad D-Pad"),
    TOUCHPAD_DIRECT_PASS("Look Zone • Direct Screen Pass-Through"),
    TOUCHPAD_INVISIBLE("Invisible Background Camera Area")
}

enum class TouchpadMode(val displayName: String, val subtitle: String) {
    MOUSE("Mouse (Full Cursor)", "Full GeForce NOW mouse cursor, drag, click & camera look"),
    CONTROLLER("Right Analog Stick", "Smooth floating right thumbstick (axes Z/RZ)")
}

enum class TargetPlatformMode(val displayName: String, val shortLabel: String, val subtitle: String) {
    GEFORCE_NOW(
        displayName = "GeForce NOW (Cloud PC)",
        shortLabel = "GFN",
        subtitle = "Linux evdev scan codes & center touch-to-mouse panning"
    ),
    ANDROID_NATIVE(
        displayName = "Android Games (Roblox, Minecraft, etc.)",
        shortLabel = "Android",
        subtitle = "Standard Android keys, right-side camera pan & native clicks"
    )
}

enum class GameGenre(val displayName: String) {
    FPS("FPS / Shooter"),
    ACTION_RPG("Action RPG"),
    MMO_MOBA("MMO / Strategy"),
    RACING("Racing / Sim"),
    CUSTOM("Custom Layout")
}

enum class ControllerNotation(val displayName: String) {
    XBOX("Xbox (A / B / X / Y)"),
    PLAYSTATION("PlayStation (✕ / ○ / □ / △)"),
    PC_HYBRID("PC Hybrid (Keycodes)")
}

@JsonClass(generateAdapter = true)
data class LayoutLayer(
    val id: String,
    val name: String,
    val zOrder: Int = 0,
    val defaultVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isBackgroundTouchpadLayer: Boolean = false,
    val editorHidden: Boolean = false
)

fun defaultLayoutLayers(): List<LayoutLayer> = listOf(
    LayoutLayer(
        id = LAYER_ID_MAIN,
        name = "Layer 1",
        zOrder = 0,
        defaultVisible = true
    )
)

@JsonClass(generateAdapter = true)
data class InputBinding(
    val id: String,
    val domain: BindingDomain,
    val primaryKeyCode: Int,
    val secondaryKeyCode: Int = KeyEvent.KEYCODE_UNKNOWN,
    val modifierMetaState: Int = 0,
    val codeLabel: String,
    val commandTitle: String,
    val axisPair: AxisPair = AxisPair.NONE
)

@JsonClass(generateAdapter = true)
data class RadialWheelSlot(
    val label: String,
    val binding: InputBinding,
    val customImageBase64: String? = null
)

enum class MirrorSelectionShape(val displayName: String) {
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle / Oval"),
    DIAMOND("Diamond"),
    HEXAGON("Hexagon"),
    FREEHAND_POLYGON("Pencil Freehand")
}

@JsonClass(generateAdapter = true)
data class NormalizedPoint(
    val x: Float,
    val y: Float
)

@JsonClass(generateAdapter = true)
data class ButtonMirrorConfig(
    val enabled: Boolean = false,
    val sourceLeft: Float = 0.35f,
    val sourceTop: Float = 0.35f,
    val sourceWidth: Float = 0.20f,
    val sourceHeight: Float = 0.20f,
    val selectionShape: MirrorSelectionShape = MirrorSelectionShape.RECTANGLE,
    val freehandPoints: List<NormalizedPoint> = emptyList(),
    val displayLeft: Float = 0.0f,
    val displayTop: Float = 0.0f,
    val displayWidth: Float = 1.0f,
    val displayHeight: Float = 1.0f,
    val mirrorOpacity: Float = 1.0f,
    val contentZoom: Float = 1.0f,
    val hideUnderlyingVisuals: Boolean = false
)

enum class HitboxShape(val displayName: String) {
    MATCH_VISUAL("Match Visual"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle / Oval")
}

@JsonClass(generateAdapter = true)
data class CustomHitboxConfig(
    val enabled: Boolean = false,
    val widthScale: Float = 1.0f,
    val heightScale: Float = 1.0f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val shape: HitboxShape = HitboxShape.MATCH_VISUAL
)

@JsonClass(generateAdapter = true)
data class VirtualControl(
    val id: String,
    val label: String,
    val controlType: ControlType,
    val shape: ControlShape,
    val xPercent: Float,
    val yPercent: Float,
    val sizeDp: Float = 64f,
    val opacity: Float = 0.82f,
    val accent: ControlAccent = ControlAccent.LIME,
    val behavior: TriggerBehavior = TriggerBehavior.HOLD,
    val disableOnOtherToggle: Boolean = false,
    val turboRateHz: Int = 10,
    val deadzone: Float = 0.12f,
    val sensitivity: Float = 1.0f,
    val hapticOnPress: Boolean = true,
    val invertY: Boolean = false,
    val touchpadMode: TouchpadMode = TouchpadMode.MOUSE,
    val touchpadTapToClickEnabled: Boolean = true,
    val touchpadTwoFingerRightClickEnabled: Boolean = true,
    val touchpadYSensitivityScale: Float = 1.0f,
    val touchpadAcceleration: Float = 0.25f,
    val touchpadSmoothing: Float = 0.12f,
    val touchpadFlickInertiaEnabled: Boolean = true,
    val touchpadEdgeTurnEnabled: Boolean = false,
    val dragToAimEnabled: Boolean = false,
    val dragAimMode: TouchpadMode = TouchpadMode.MOUSE,
    val dragAimSensitivity: Float = 1.4f,
    val dragAimInvertY: Boolean = false,
    val customImageBase64: String? = null,
    val customPressedImageBase64: String? = null,
    val widthScale: Float = 1.0f,
    val heightScale: Float = 1.0f,
    val customImageScale: Float = 1.0f,
    val customImageOpacity: Float = 1.0f,
    val showBackground: Boolean = true,
    val showStroke: Boolean = true,
    val showPressHighlight: Boolean = true,
    val strokeWidthDp: Float = 1.8f,
    val customBackgroundColorHex: Long? = null,
    val customStrokeColorHex: Long? = null,
    val customBackgroundBase64: String? = null,
    val customBackgroundOpacity: Float = 0.90f,
    val customStrokeBase64: String? = null,
    val customStrokeOpacity: Float = 1.0f,
    val releaseBinding: InputBinding? = null,
    val releasePulseMs: Int = 90,
    val layerId: String = LAYER_ID_MAIN,
    val layerToggleTargetId: String? = null,
    val layerToggleFallbackId: String? = null,
    val keepSwitchVisible: Boolean = true,
    val floatingAnalogEnabled: Boolean = false,
    val autoSprintEnabled: Boolean = false,
    val autoSprintBonusBinding: InputBinding? = null,
    val holdBinding: InputBinding? = null,
    val doubleTapBinding: InputBinding? = null,
    val dualActionHoldMs: Int = 260,
    val comboExtraBindings: List<InputBinding> = emptyList(),
    val radialSlots: List<RadialWheelSlot> = emptyList(),
    val mirrorConfig: ButtonMirrorConfig? = null,
    val hitboxConfig: CustomHitboxConfig? = null,
    val binding: InputBinding
)

@JsonClass(generateAdapter = true)
data class ControllerProfile(
    val id: String,
    val name: String,
    val gameTitle: String,
    val genre: GameGenre,
    val controls: List<VirtualControl>,
    val layers: List<LayoutLayer> = defaultLayoutLayers(),
    val globalOpacity: Float = 0.85f,
    val gridSnap: Boolean = true,
    val isActive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun effectiveLayerIdFor(control: VirtualControl): String =
        if (control.controlType == ControlType.INVISIBLE_TOUCHPAD) {
            LAYER_ID_BG_TOUCHPAD
        } else {
            control.layerId.ifBlank { LAYER_ID_MAIN }
        }

    fun resolvedLayers(): List<LayoutLayer> {
        val byId = LinkedHashMap<String, LayoutLayer>()
        layers.forEach { layer ->
            val normalized = if (layer.id == LAYER_ID_BG_TOUCHPAD || layer.isBackgroundTouchpadLayer) {
                layer.copy(
                    id = LAYER_ID_BG_TOUCHPAD,
                    zOrder = -1000,
                    isBackgroundTouchpadLayer = true
                )
            } else {
                layer
            }
            byId[normalized.id] = normalized
        }
        if (LAYER_ID_MAIN !in byId) {
            byId[LAYER_ID_MAIN] = LayoutLayer(
                id = LAYER_ID_MAIN,
                name = "Layer 1",
                zOrder = 0,
                defaultVisible = true
            )
        }
        val hasInvisiblePad = controls.any { it.controlType == ControlType.INVISIBLE_TOUCHPAD }
        if (hasInvisiblePad && LAYER_ID_BG_TOUCHPAD !in byId) {
            byId[LAYER_ID_BG_TOUCHPAD] = LayoutLayer(
                id = LAYER_ID_BG_TOUCHPAD,
                name = "Invisible Touchpad",
                zOrder = -1000,
                defaultVisible = true,
                isBackgroundTouchpadLayer = true
            )
        }
        controls.forEach { ctrl ->
            val lid = effectiveLayerIdFor(ctrl)
            if (lid !in byId) {
                val maxZ = byId.values.filterNot { it.isBackgroundTouchpadLayer }.maxOfOrNull { it.zOrder } ?: 0
                byId[lid] = LayoutLayer(
                    id = lid,
                    name = "Layer ${byId.values.count { !it.isBackgroundTouchpadLayer } + 1}",
                    zOrder = maxZ + 1,
                    defaultVisible = true
                )
            }
        }
        return byId.values.sortedWith(
            compareBy<LayoutLayer> { if (it.isBackgroundTouchpadLayer) Int.MIN_VALUE else it.zOrder }
                .thenBy { it.name }
        )
    }

    fun defaultVisibleLayerIds(): Set<String> {
        val resolved = resolvedLayers()
        val bgVisible = resolved
            .filter { it.isBackgroundTouchpadLayer && it.defaultVisible }
            .map { it.id }
        val normalLayers = resolved.filterNot { it.isBackgroundTouchpadLayer }
        val normalVisible = normalLayers
            .filter { it.defaultVisible && !it.editorHidden }
            .map { it.id }
            .ifEmpty {
                // If every Start:ON layer was temporarily hidden in Studio (e.g. while editing
                // a Start:OFF layer), fall back to the Start:ON layers so gameplay never starts blank.
                normalLayers.filter { it.defaultVisible }.map { it.id }
            }
        return (bgVisible + normalVisible).toSet()
    }

    fun sortedControlsForRendering(
        visibleLayerIds: Set<String>? = null,
        editorHiddenLayerIds: Set<String> = emptySet(),
        isEditMode: Boolean = false
    ): List<VirtualControl> {
        val layerOrderMap = resolvedLayers().associate { layer ->
            layer.id to if (layer.isBackgroundTouchpadLayer) Int.MIN_VALUE else layer.zOrder
        }
        return controls
            .filter { ctrl ->
                val lid = effectiveLayerIdFor(ctrl)
                if (isEditMode) {
                    lid !in editorHiddenLayerIds
                } else if (visibleLayerIds == null) {
                    true
                } else if (ctrl.controlType == ControlType.LAYER_TOGGLE && ctrl.keepSwitchVisible) {
                    true
                } else {
                    lid in visibleLayerIds
                }
            }
            .sortedBy { ctrl ->
                if (ctrl.controlType == ControlType.INVISIBLE_TOUCHPAD) {
                    Int.MIN_VALUE
                } else {
                    layerOrderMap[effectiveLayerIdFor(ctrl)] ?: 0
                }
            }
    }
}

data class TelemetryEvent(
    val id: Long,
    val timestampMs: Long,
    val sourceLabel: String,
    val codeLabel: String,
    val actionName: String,
    val detail: String,
    val domain: BindingDomain
)

data class StickState(
    val x: Float = 0f,
    val y: Float = 0f,
    val active: Boolean = false
)

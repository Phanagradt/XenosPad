package com.example

import android.view.KeyEvent
import com.example.input.InputBridge
import com.example.capture.CaptureBridge
import com.example.cloud.CloudLayoutSyncRepository
import com.example.data.ProfileRepository
import com.example.filter.FreestyleGlTextureView
import com.example.filter.GameFilterBridge
import com.example.filter.ReshadeGlslCompiler
import com.example.model.FilterEngineMode
import com.example.model.ReshadeHudCorner
import com.example.model.ReshadeIniCodec
import com.example.model.ReshadePreset
import com.example.model.ReshadeState
import com.example.model.ReshadeTechniqueSpec
import com.example.model.ReshadeUiStyle
import com.example.model.AppColorSchemeConfig
import com.example.model.AppFontConfig
import com.example.model.AppFontPreset
import com.example.model.AppLanguage
import com.example.model.AppLocalization
import com.example.model.AppThemePreset
import com.example.model.AxisPair
import com.example.model.BlackWhiteTone
import com.example.model.CaptureMediaType
import com.example.model.CapturedMediaItem
import com.example.model.ColorMatrixBuilder
import com.example.model.ColorblindMode
import com.example.model.CommandCatalog
import com.example.model.ControllerNotation
import com.example.model.ControllerProfile
import com.example.model.CrosshairPresets
import com.example.model.CrosshairSettings
import com.example.model.CrosshairStyle
import com.example.model.FilterTintPreset
import com.example.model.GameFilterState
import com.example.model.GameFilterStyle
import com.example.model.GameGenre
import com.example.model.MoodFilterPreset
import com.example.model.PresetProfiles
import com.example.model.RecordingConfigHelper
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import com.example.model.ReplayBufferPreset
import com.example.model.SpecialFxMode
import com.example.model.StickerPreset
import com.example.model.TargetPlatformMode
import android.view.Surface
import com.example.data.CloudAppearanceSnapshot
import com.example.input.GyroAimEngine
import com.example.model.FloatingBubbleConfig
import com.example.model.FloatingBubbleStyle
import com.example.model.GyroActivationMode
import com.example.model.GyroAimConfig
import com.example.model.GfnRegionPreset
import com.example.model.PerfHudConfig
import com.example.model.TouchpadMode
import com.example.model.WebPlayerUserAgentMode
import com.example.model.WebStreamQualityConfig
import com.example.model.ControlType
import com.example.service.KeyboardWordPredictor
import com.example.service.PerformanceMonitor
import com.example.ui.components.LayoutStudioHelper
import com.example.ui.components.computeOverlayBlurRadius
import com.example.ui.components.computeOverlayDimAmount
import com.example.update.GitHubUpdateManager
import com.example.webplayer.BetterGfnScriptEngine
import com.example.webplayer.PingQuality
import com.example.webplayer.RegionPingMonitor
import com.example.webplayer.RegionPingResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExampleUnitTest {

    @Before
    fun setup() {
        InputBridge.attachImeSink(null)
        InputBridge.attachPointerSink(null)
        InputBridge.setAppForeground(false)
        InputBridge.setTargetMode(TargetPlatformMode.GEFORCE_NOW)
        InputBridge.releaseAll()
        InputBridge.clearTelemetry()
        CaptureBridge.setInstantReplayOn(false)
        CaptureBridge.setRecordingState(false, 0L)
        CaptureBridge.setReplayDurationSec(30)
        CaptureBridge.postBanner(null)
    }

    @Test
    fun `starter presets contain all five GeForce NOW layouts including PC Mouse`() {
        val presets = PresetProfiles.createStarterProfiles()
        assertEquals(5, presets.size)
        assertTrue(presets.first().isActive)
        assertTrue(presets.any { it.id == "preset_pc_mouse_wasd" })
        assertTrue(presets.all { it.controls.isNotEmpty() })
    }

    @Test
    fun `command catalog formats Xbox and PlayStation notations accurately`() {
        val btnA = CommandCatalog.findById("btn_a")
        val btnY = CommandCatalog.findById("btn_y")
        assertEquals("A", CommandCatalog.formatFaceLabel(btnA, ControllerNotation.XBOX))
        assertEquals("✕", CommandCatalog.formatFaceLabel(btnA, ControllerNotation.PLAYSTATION))
        assertEquals("△", CommandCatalog.formatFaceLabel(btnY, ControllerNotation.PLAYSTATION))
    }

    @Test
    fun `moshi serializes and deserializes controller profile round-trip`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(ControllerProfile::class.java)
        val original = PresetProfiles.createBlankProfile("Test FPS", "Apex Legends", GameGenre.FPS)

        val json = adapter.toJson(original)
        val decoded = adapter.fromJson(json)
        assertNotNull(decoded)
        assertEquals(original.name, decoded?.name)
        assertEquals(original.controls.size, decoded?.controls?.size)
        assertEquals(original.genre, decoded?.genre)
    }

    @Test
    fun `analog stick deadzone filters drift and toggle latches cleanly`() {
        InputBridge.updateAnalogStick(
            axisPair = AxisPair.LEFT_STICK,
            sourceLabel = "Move",
            rawX = 0.04f,
            rawY = -0.04f,
            deadzone = 0.12f,
            sensitivity = 1.0f,
            active = true
        )
        assertEquals(0f, InputBridge.leftStick.value.x, 0.001f)
        assertEquals(0f, InputBridge.leftStick.value.y, 0.001f)

        InputBridge.updateAnalogStick(
            axisPair = AxisPair.RIGHT_STICK,
            sourceLabel = "Aim",
            rawX = 0.80f,
            rawY = 0.0f,
            deadzone = 0.10f,
            sensitivity = 1.2f,
            active = true
        )
        assertTrue(InputBridge.rightStick.value.x > 0.85f)

        val lt = CommandCatalog.findById("btn_lt")
        assertTrue(InputBridge.toggleControl("toggle_lt", "AIM", lt))
        assertTrue("toggle_lt" in InputBridge.toggledControlIds.value)
        assertFalse(InputBridge.toggleControl("toggle_lt", "AIM", lt))
        assertFalse("toggle_lt" in InputBridge.toggledControlIds.value)
    }

    @Test
    fun `wasd cluster records directional press and release telemetry`() {
        InputBridge.updateDirectionalCluster(
            controlId = "wasd_1",
            sourceLabel = "WASD",
            axisPair = AxisPair.WASD_KEYS,
            x = 0.7f,
            y = -0.8f,
            active = true
        )
        val downEvents = InputBridge.telemetry.value.map { it.codeLabel }
        assertTrue(downEvents.contains("W"))
        assertTrue(downEvents.contains("D"))

        InputBridge.updateDirectionalCluster(
            controlId = "wasd_1",
            sourceLabel = "WASD",
            axisPair = AxisPair.WASD_KEYS,
            x = 0f,
            y = 0f,
            active = false
        )
        val upEvents = InputBridge.telemetry.value.filter { it.actionName == "KEY_UP" }.map { it.codeLabel }
        assertTrue(upEvents.contains("W"))
        assertTrue(upEvents.contains("D"))
    }

    @Test
    fun `toggled shift persists metaState across WASD direction turns and clears cleanly`() {
        val shift = CommandCatalog.findById("key_shift")
        val keyW = CommandCatalog.findById("key_w")
        val keyD = CommandCatalog.findById("key_d")
        val expectedShiftMeta = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON

        // 1. Walk forward (W) then toggle Shift ON
        InputBridge.updateDirectionalCluster("wasd_1", "WASD", AxisPair.WASD_KEYS, x = 0f, y = -0.9f, active = true)
        assertTrue(InputBridge.toggleControl("toggle_shift", "SPRINT", shift))
        assertEquals(expectedShiftMeta, InputBridge.currentEffectiveMetaState())

        // 2. Turn right (W -> D): new key D must press before W releases, and Shift metaState stays active
        InputBridge.clearTelemetry()
        InputBridge.updateDirectionalCluster("wasd_1", "WASD", AxisPair.WASD_KEYS, x = 0.9f, y = 0f, active = true)
        assertEquals(expectedShiftMeta, InputBridge.currentEffectiveMetaState())
        val transitionEvents = InputBridge.telemetry.value.reversed() // chronological
        assertEquals("D", transitionEvents[0].codeLabel)
        assertEquals("KEY_DOWN", transitionEvents[0].actionName)
        assertEquals("W", transitionEvents[1].codeLabel)
        assertEquals("KEY_UP", transitionEvents[1].actionName)

        // 3. Individual button press/release (W/D) while Shift is toggled keeps Shift metaState active
        InputBridge.pressControl("btn_d", "D", keyD)
        InputBridge.releaseControl("btn_d", "D", keyD)
        InputBridge.pressControl("btn_w", "W", keyW)
        InputBridge.releaseControl("btn_w", "W", keyW)
        assertEquals(expectedShiftMeta, InputBridge.currentEffectiveMetaState())

        // 4. Toggle Shift OFF clears metaState
        assertFalse(InputBridge.toggleControl("toggle_shift", "SPRINT", shift))
        assertEquals(0, InputBridge.currentEffectiveMetaState())

        // 5. Re-toggle ON then releaseAll() clears both toggle state and modifier bits
        assertTrue(InputBridge.toggleControl("toggle_shift", "SPRINT", shift))
        assertEquals(expectedShiftMeta, InputBridge.currentEffectiveMetaState())
        InputBridge.releaseAll()
        assertEquals(0, InputBridge.currentEffectiveMetaState())
        assertTrue(InputBridge.toggledControlIds.value.isEmpty())
    }

    @Test
    fun `touchpad camera look dispatches Q and E turn keys and respects invertY`() {
        InputBridge.clearTelemetry()
        InputBridge.updateTouchpadLook(
            controlId = "campad_1",
            sourceLabel = "LOOK PAD",
            axisPair = AxisPair.TOUCHPAD_QE,
            normX = 0.85f,
            normY = -0.80f,
            deadzone = 0.10f,
            invertY = false,
            active = true
        )
        val codes = InputBridge.telemetry.value.filter { it.actionName == "KEY_DOWN" }.map { it.codeLabel }
        assertTrue("E" in codes)

        InputBridge.clearTelemetry()
        InputBridge.updateTouchpadLook(
            controlId = "campad_1",
            sourceLabel = "LOOK PAD",
            axisPair = AxisPair.TOUCHPAD_QE,
            normX = 0f,
            normY = -0.80f,
            deadzone = 0.10f,
            invertY = true,
            active = true
        )
        assertTrue(InputBridge.rightStick.value.y > 0.7f)
        InputBridge.updateTouchpadLook(
            controlId = "campad_1",
            sourceLabel = "LOOK PAD",
            axisPair = AxisPair.TOUCHPAD_QE,
            normX = 0f,
            normY = 0f,
            deadzone = 0.10f,
            invertY = true,
            active = false
        )
    }

    @Test
    fun `regular mouse buttons and scroll dispatch to PointerGestureSink cleanly`() {
        val events = mutableListOf<String>()
        InputBridge.attachPointerSink(object : InputBridge.PointerGestureSink {
            override fun onLeftButton(isDown: Boolean) {
                events += if (isDown) "LMB_DOWN" else "LMB_UP"
            }

            override fun onRightButton(isDown: Boolean) {
                events += if (isDown) "RMB_DOWN" else "RMB_UP"
            }

            override fun onMiddleClick() {
                events += "MMB_CLICK"
            }

            override fun onScroll(scrollUp: Boolean) {
                events += if (scrollUp) "SCROLL_UP" else "SCROLL_DOWN"
            }
        })

        val lmb = CommandCatalog.findById("mouse_left")
        val rmb = CommandCatalog.findById("mouse_right")
        val mmb = CommandCatalog.findById("mouse_middle")
        val scrUp = CommandCatalog.findById("mouse_scroll_up")
        val scrDown = CommandCatalog.findById("mouse_scroll_down")

        InputBridge.pressControl("btn_lmb", "LMB", lmb)
        InputBridge.releaseControl("btn_lmb", "LMB", lmb)
        InputBridge.pressControl("btn_rmb", "RMB", rmb)
        InputBridge.releaseControl("btn_rmb", "RMB", rmb)
        InputBridge.pressControl("btn_mmb", "MMB", mmb)
        InputBridge.pressControl("btn_scrup", "SCR ↑", scrUp)
        InputBridge.pressControl("btn_scrdn", "SCR ↓", scrDown)

        assertEquals(
            listOf("LMB_DOWN", "LMB_UP", "RMB_DOWN", "RMB_UP", "MMB_CLICK", "SCROLL_UP", "SCROLL_DOWN"),
            events
        )
    }

    @Test
    fun `custom combo builder creates Shift plus E chord and PC Mouse preset includes regular mouse binds`() {
        val shift = CommandCatalog.findById("key_shift")
        val keyE = CommandCatalog.findById("key_e")
        val combo = CommandCatalog.createCustomComboBinding(shift, keyE)
        assertEquals("SHF+E", combo.codeLabel)
        assertEquals(KeyEvent.KEYCODE_E, combo.primaryKeyCode)
        assertEquals(KeyEvent.KEYCODE_SHIFT_LEFT, combo.secondaryKeyCode)
        assertEquals(KeyEvent.META_SHIFT_ON, combo.modifierMetaState)

        val mouseProfile = PresetProfiles.createProfileFromTemplate(
            name = "DBD Mouse",
            gameTitle = "Dead by Daylight",
            genre = GameGenre.FPS,
            template = com.example.model.ProfileTemplate.PC_MOUSE_WASD
        )
        val ids = mouseProfile.controls.map { it.binding.id }.toSet()
        assertTrue("mouse_left" in ids)
        assertTrue("mouse_right" in ids)
        assertTrue("mouse_middle" in ids)
        assertTrue("mouse_scroll_up" in ids)
        assertTrue("mouse_scroll_down" in ids)
        assertEquals("mouse_left", CommandCatalog.findById("mouse_m1").id)
    }

    @Test
    fun `linux evdev scan codes prevent keycode collisions like A vs LeftCtrl`() {
        assertEquals(30, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_A, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(29, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_CTRL_LEFT, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(17, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_W, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(31, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_S, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(32, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_D, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(311, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_BUTTON_R1, com.example.model.BindingDomain.CONTROLLER))
        assertEquals(313, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_BUTTON_R2, com.example.model.BindingDomain.CONTROLLER))
        assertEquals(103, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_DPAD_UP, com.example.model.BindingDomain.KEYBOARD))
        assertEquals(544, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_DPAD_UP, com.example.model.BindingDomain.CONTROLLER))
    }

    @Test
    fun `moshi preserves custom button image base64 across profile serialization`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(ControllerProfile::class.java)
        val baseProfile = PresetProfiles.createBlankProfile("Art Pad", "Fortnite", GameGenre.FPS)
        val updatedControls = baseProfile.controls.mapIndexed { index, ctrl ->
            if (index == 0) ctrl.copy(customImageBase64 = "UklGRg==") else ctrl
        }
        val profile = baseProfile.copy(controls = updatedControls)

        val json = adapter.toJson(profile)
        val restored = adapter.fromJson(json)
        assertNotNull(restored)
        assertEquals("UklGRg==", restored?.controls?.firstOrNull()?.customImageBase64)
    }

    @Test
    fun `dispatching key A omits FLAG_SOFT_KEYBOARD so scanCode 30 reaches cloud client`() {
        assertEquals(0, InputBridge.effectiveDispatchFlags() and KeyEvent.FLAG_SOFT_KEYBOARD)
        assertEquals(KeyEvent.FLAG_KEEP_TOUCH_MODE, InputBridge.effectiveDispatchFlags())

        val dispatched = mutableListOf<KeyEvent>()
        InputBridge.attachImeSink { ev -> dispatched += ev }

        val keyA = CommandCatalog.findById("key_a")
        InputBridge.pressControl("test_a", "A", keyA)
        InputBridge.releaseControl("test_a", "A", keyA)

        assertEquals(2, dispatched.size)
        val telemetry = InputBridge.telemetry.value.firstOrNull()
        assertNotNull(telemetry)
        assertTrue(telemetry!!.detail.contains("scan=30"))
    }

    @Test
    fun `every single button command maps to a non-zero linux evdev scan code`() {
        CommandCatalog.singleButtonCommands.forEach { cmd ->
            val scan = InputBridge.resolveLinuxScanCode(cmd.primaryKeyCode, cmd.domain)
            assertTrue("Missing Linux scanCode for ${cmd.id} (${cmd.codeLabel})", scan > 0)
        }
    }

    @Test
    fun `game filter state serializes round-trip and resets active style cleanly`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(GameFilterState::class.java)

        val initial = GameFilterState.default()
        assertEquals(0, initial.activeSlot)
        assertEquals(3, initial.styles.size)
        assertFalse(initial.isEnabled)

        val edited = initial.copy(activeSlot = 2).withUpdatedStyle(
            GameFilterStyle(
                slot = 2,
                name = "Vivid HDR",
                brightness = 0.25f,
                contrast = 0.30f,
                shadows = 0.55f,
                colorVibrance = 0.45f,
                temperature = -0.15f,
                tintPreset = FilterTintPreset.COOL_CYAN,
                tintIntensity = 0.22f
            )
        )
        assertTrue(edited.isEnabled)

        val decoded = adapter.fromJson(adapter.toJson(edited))
        assertNotNull(decoded)
        assertEquals(2, decoded?.activeSlot)
        assertEquals(0.55f, decoded?.activeStyle?.shadows ?: 0f, 0.001f)
        assertEquals(FilterTintPreset.COOL_CYAN, decoded?.activeStyle?.tintPreset)

        val reset = decoded!!.withResetSlot(2)
        assertEquals(0f, reset.styleForSlot(2).brightness, 0.001f)
        assertEquals(0f, reset.styleForSlot(2).shadows, 0.001f)
        assertEquals(FilterTintPreset.NEUTRAL, reset.styleForSlot(2).tintPreset)
    }

    @Test
    fun `color matrix builder produces identity for flat style and lifts shadows or dims cleanly`() {
        val neutral = GameFilterStyle(slot = 1, name = "Flat")
        val idMatrix = ColorMatrixBuilder.buildColorMatrixValues(neutral)
        assertEquals(20, idMatrix.size)
        assertEquals(1f, idMatrix[0], 0.001f)
        assertEquals(0f, idMatrix[4], 0.001f)
        assertEquals(1f, idMatrix[6], 0.001f)
        assertEquals(1f, idMatrix[12], 0.001f)

        val liftedShadows = neutral.copy(shadows = 0.60f, brightness = 0.20f)
        val liftedMatrix = ColorMatrixBuilder.buildColorMatrixValues(liftedShadows)
        assertTrue(liftedMatrix[4] > 40f)
        assertTrue(liftedMatrix[9] > 40f)
        assertTrue(liftedMatrix[14] > 40f)

        val warmTint = neutral.copy(
            temperature = 0.40f,
            tintPreset = FilterTintPreset.WARM_AMBER,
            tintIntensity = 0.30f
        )
        val warmMatrix = ColorMatrixBuilder.buildColorMatrixValues(warmTint)
        assertTrue(warmMatrix[4] > warmMatrix[14])

        assertEquals(0f, computeOverlayDimAmount(liftedShadows), 0.001f)
        assertTrue(computeOverlayDimAmount(neutral.copy(brightness = -0.35f)) > 0.2f)
    }

    @Test
    fun `crosshair settings presets apply cleanly and serialize round-trip`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(CrosshairSettings::class.java)

        val base = CrosshairSettings(enabled = true)
        val haloPreset = CrosshairPresets.presets.first { it.id == "holo_ring" }
        val styled = haloPreset.applyTo(base).copy(
            gapDp = 8.5f,
            thicknessDp = 3.5f,
            outlineEnabled = true,
            outlineThicknessDp = 2.0f
        )

        val decoded = adapter.fromJson(adapter.toJson(styled))
        assertNotNull(decoded)
        assertEquals(CrosshairStyle.CIRCLE_DOT, decoded?.style)
        assertEquals(8.5f, decoded?.gapDp ?: 0f, 0.001f)
        assertEquals(3.5f, decoded?.thicknessDp ?: 0f, 0.001f)
        assertTrue(decoded?.outlineEnabled == true)
    }

    @Test
    fun `app localization auto-detects Thai system locale and supports explicit override`() {
        val thaiLocale = Locale.forLanguageTag("th-TH")
        val spanishLocale = Locale.forLanguageTag("es-ES")
        val autoThai = AppLocalization.resolveEffectiveLanguage(AppLanguage.SYSTEM, thaiLocale)
        assertEquals(AppLanguage.THAI, autoThai)
        val thaiStrings = AppLocalization.stringsFor(AppLanguage.SYSTEM, thaiLocale)
        assertEquals("เป้าเล็ง", thaiStrings.menuCrosshair)
        assertEquals("คีย์บอร์ดลอย", thaiStrings.menuFloatKb)

        val autoSpanish = AppLocalization.resolveEffectiveLanguage(AppLanguage.SYSTEM, spanishLocale)
        assertEquals(AppLanguage.SPANISH, autoSpanish)

        val overrideEnglish = AppLocalization.stringsFor(AppLanguage.ENGLISH, thaiLocale)
        assertEquals("Crosshair", overrideEnglish.menuCrosshair)
    }

    @Test
    fun `mouse touchpad flick dispatches mouse swipe deltas and dual mouse KeyEvents`() {
        val swipes = mutableListOf<Pair<Float, Float>>()
        val pointerButtons = mutableListOf<String>()
        val dispatchedEvents = mutableListOf<KeyEvent>()
        InputBridge.attachImeSink { ev -> dispatchedEvents += ev }
        InputBridge.attachPointerSink(object : InputBridge.PointerGestureSink {
            override fun onLeftButton(isDown: Boolean) {
                pointerButtons += if (isDown) "LMB_DOWN" else "LMB_UP"
            }
            override fun onRightButton(isDown: Boolean) {
                pointerButtons += if (isDown) "RMB_DOWN" else "RMB_UP"
            }
            override fun onMiddleClick() {
                pointerButtons += "MMB_CLICK"
            }
            override fun onScroll(scrollUp: Boolean) = Unit
            override fun onMouseSwipe(dxPx: Float, dyPx: Float) {
                swipes += dxPx to dyPx
            }
        })

        // Verify mouse touchpad defaults to TouchpadMode.MOUSE
        val mouseProfile = PresetProfiles.createProfileFromTemplate(
            name = "Flick Test",
            gameTitle = "CS2",
            genre = GameGenre.FPS,
            template = com.example.model.ProfileTemplate.PC_MOUSE_WASD
        )
        val pad = mouseProfile.controls.first { it.controlType == com.example.model.ControlType.TOUCHPAD }
        assertEquals(TouchpadMode.MOUSE, pad.touchpadMode)

        InputBridge.updateTouchpadMouseMove(
            controlId = pad.id,
            sourceLabel = pad.label,
            axisPair = pad.binding.axisPair,
            deltaXPx = 24f,
            deltaYPx = -10f,
            sensitivity = 1.5f,
            invertY = false,
            isFlickInertia = true,
            active = true
        )
        assertEquals(1, swipes.size)
        assertEquals(36f, swipes[0].first, 0.01f)
        assertEquals(-15f, swipes[0].second, 0.01f)

        val lmb = CommandCatalog.findById("mouse_left")
        val rmb = CommandCatalog.findById("mouse_right")
        val mmb = CommandCatalog.findById("mouse_middle")
        InputBridge.clearTelemetry()
        dispatchedEvents.clear()
        InputBridge.pressControl("m1", "LMB", lmb)
        InputBridge.pressControl("m2", "RMB", rmb)
        InputBridge.pressControl("m3", "MMB", mmb)

        assertEquals(3, dispatchedEvents.size)
        assertEquals(listOf("LMB_DOWN", "RMB_DOWN", "MMB_CLICK"), pointerButtons)
        val telemetryDetails = InputBridge.telemetry.value.map { it.detail }
        assertTrue(telemetryDetails.any { it.contains("scan=272") })
        assertTrue(telemetryDetails.any { it.contains("scan=273") })
        assertTrue(telemetryDetails.any { it.contains("scan=274") })
        assertEquals(272, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_BUTTON_1, com.example.model.BindingDomain.MOUSE))
        assertEquals(273, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_BUTTON_2, com.example.model.BindingDomain.MOUSE))
        assertEquals(274, InputBridge.resolveLinuxScanCode(KeyEvent.KEYCODE_BUTTON_3, com.example.model.BindingDomain.MOUSE))
    }

    @Test
    fun `foreground play-test preserves LMB RMB MMB MOUSE_DOWN state and skips self-tapping PointerGestureSink`() {
        val pointerCalls = mutableListOf<String>()
        InputBridge.attachPointerSink(object : InputBridge.PointerGestureSink {
            override fun onLeftButton(isDown: Boolean) {
                pointerCalls += if (isDown) "LMB_DOWN" else "LMB_UP"
            }

            override fun onRightButton(isDown: Boolean) {
                pointerCalls += if (isDown) "RMB_DOWN" else "RMB_UP"
            }

            override fun onMiddleClick() {
                pointerCalls += "MMB_CLICK"
            }

            override fun onScroll(scrollUp: Boolean) = Unit
        })

        InputBridge.setAppForeground(true)

        val lmb = CommandCatalog.findById("mouse_left")
        val rmb = CommandCatalog.findById("mouse_right")
        val mmb = CommandCatalog.findById("mouse_middle")

        InputBridge.pressControl("btn_lmb", "LMB", lmb)
        assertTrue("btn_lmb" in InputBridge.pressedControlIds.value)
        assertEquals("MOUSE_DOWN", InputBridge.telemetry.value.first().actionName)
        assertEquals("LMB", InputBridge.telemetry.value.first().codeLabel)
        InputBridge.releaseControl("btn_lmb", "LMB", lmb)
        assertFalse("btn_lmb" in InputBridge.pressedControlIds.value)
        assertEquals("MOUSE_UP", InputBridge.telemetry.value.first().actionName)

        InputBridge.pressControl("btn_rmb", "RMB", rmb)
        assertEquals("MOUSE_DOWN", InputBridge.telemetry.value.first().actionName)
        assertEquals("RMB", InputBridge.telemetry.value.first().codeLabel)
        InputBridge.releaseControl("btn_rmb", "RMB", rmb)
        assertEquals("MOUSE_UP", InputBridge.telemetry.value.first().actionName)

        InputBridge.pressControl("btn_mmb", "MMB", mmb)
        assertEquals("MOUSE_DOWN", InputBridge.telemetry.value.first().actionName)
        assertEquals("MMB", InputBridge.telemetry.value.first().codeLabel)
        InputBridge.releaseControl("btn_mmb", "MMB", mmb)
        assertEquals("MOUSE_UP", InputBridge.telemetry.value.first().actionName)

        assertTrue("PointerGestureSink must not self-tap while app is in foreground", pointerCalls.isEmpty())
    }

    @Test
    fun `continuous mouse touchpad streams unbroken swipe lifecycle without interrupting held keyboard keys`() {
        val imeEvents = mutableListOf<KeyEvent>()
        val swipeEvents = mutableListOf<String>()
        InputBridge.attachImeSink { ev -> imeEvents += ev }
        InputBridge.attachPointerSink(object : InputBridge.PointerGestureSink {
            override fun onLeftButton(isDown: Boolean) = Unit
            override fun onRightButton(isDown: Boolean) = Unit
            override fun onMiddleClick() = Unit
            override fun onScroll(scrollUp: Boolean) = Unit
            override fun onMouseSwipeStart() {
                swipeEvents += "START"
            }
            override fun onMouseSwipe(dxPx: Float, dyPx: Float) {
                swipeEvents += "MOVE(${dxPx.toInt()},${dyPx.toInt()})"
            }
            override fun onMouseSwipeEnd() {
                swipeEvents += "END"
            }
        })

        // Hold W key while panning camera continuously with touchpad
        val keyW = CommandCatalog.findById("key_w")
        InputBridge.pressControl("btn_w", "W", keyW)
        imeEvents.clear()

        InputBridge.startTouchpadMouseMove()
        InputBridge.updateTouchpadMouseMove(
            controlId = "pad_1",
            sourceLabel = "CAMERA",
            axisPair = AxisPair.TOUCHPAD_ARROWS,
            deltaXPx = 12f,
            deltaYPx = -4f,
            sensitivity = 1.0f,
            invertY = false,
            isFlickInertia = false,
            active = true
        )
        InputBridge.updateTouchpadMouseMove(
            controlId = "pad_1",
            sourceLabel = "CAMERA",
            axisPair = AxisPair.TOUCHPAD_ARROWS,
            deltaXPx = 8f,
            deltaYPx = 2f,
            sensitivity = 1.0f,
            invertY = false,
            isFlickInertia = true,
            active = true
        )
        InputBridge.endTouchpadMouseMove()

        assertEquals(listOf("START", "MOVE(12,-4)", "MOVE(8,2)", "END"), swipeEvents)
        assertTrue("Mouse trackpad must not emit KeyEvents that interrupt held W/Shift keys", imeEvents.isEmpty())
        assertTrue("W must remain pressed throughout camera panning", "btn_w" in InputBridge.pressedControlIds.value)
    }

    @Test
    fun `target platform mode switches cleanly and has localized strings`() {
        InputBridge.setTargetMode(TargetPlatformMode.ANDROID_NATIVE)
        assertEquals(TargetPlatformMode.ANDROID_NATIVE, InputBridge.targetMode.value)
        assertEquals("Android", InputBridge.targetMode.value.shortLabel)

        val en = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        val th = AppLocalization.stringsFor(AppLanguage.THAI)
        assertTrue(en.targetModeAndroidTitle.contains("Roblox"))
        assertTrue(th.targetModeAndroidTitle.contains("Roblox"))
    }

    @Test
    fun `overlay touch guard defers LMB RMB MMB and flick accessibility gestures until finger lifts`() {
        val pointerEvents = mutableListOf<String>()
        InputBridge.attachPointerSink(object : InputBridge.PointerGestureSink {
            override fun onLeftButton(isDown: Boolean) {
                pointerEvents += if (isDown) "LMB_DOWN" else "LMB_UP"
            }

            override fun onRightButton(isDown: Boolean) {
                pointerEvents += if (isDown) "RMB_DOWN" else "RMB_UP"
            }

            override fun onMiddleClick() {
                pointerEvents += "MMB_CLICK"
            }

            override fun onScroll(scrollUp: Boolean) {
                pointerEvents += if (scrollUp) "SCROLL_UP" else "SCROLL_DOWN"
            }

            override fun onMouseFlick(dxPx: Float, dyPx: Float) {
                pointerEvents += "FLICK(${dxPx.toInt()},${dyPx.toInt()})"
            }
        })

        val lmb = CommandCatalog.findById("mouse_left")
        val rmb = CommandCatalog.findById("mouse_right")
        val mmb = CommandCatalog.findById("mouse_middle")

        // Finger presses LMB on overlay -> IME/pressed state updates immediately, PointerGestureSink is deferred
        InputBridge.beginOverlayTouch()
        InputBridge.pressControl("btn_lmb", "LMB", lmb)
        assertTrue("btn_lmb" in InputBridge.pressedControlIds.value)
        assertTrue("Pointer gesture must not fire mid-touch on overlay", pointerEvents.isEmpty())

        // Finger releases LMB -> deferred LeftTap flushes cleanly after endOverlayTouch
        InputBridge.releaseControl("btn_lmb", "LMB", lmb)
        InputBridge.endOverlayTouch()
        assertFalse("btn_lmb" in InputBridge.pressedControlIds.value)
        assertEquals(listOf("LMB_DOWN", "LMB_UP"), pointerEvents)

        // Trackpad drag followed by release commits FlickSwipe only once overlay fingers lift
        pointerEvents.clear()
        InputBridge.beginOverlayTouch() // Trackpad finger down
        InputBridge.beginOverlayTouch() // RMB finger down
        InputBridge.pressControl("btn_rmb", "RMB", rmb)
        assertTrue("btn_rmb" in InputBridge.pressedControlIds.value)
        assertTrue(pointerEvents.isEmpty())

        InputBridge.releaseControl("btn_rmb", "RMB", rmb)
        InputBridge.endOverlayTouch() // RMB finger lifts, Trackpad finger still down
        assertTrue("Deferred RMB click waits for Trackpad finger too", pointerEvents.isEmpty())

        // Single-finger Trackpad lift flushes deferred FlickSwipe without canceling mid-drag
        InputBridge.commitTouchpadFlickSwipe("CAMERA", 42f, -18f, 1.0f, false)
        assertTrue(pointerEvents.isEmpty())

        InputBridge.endOverlayTouch() // Last finger lifts -> FlickSwipe flushes cleanly
        assertEquals(listOf("FLICK(42,-18)"), pointerEvents)

        // Quick MMB verification
        pointerEvents.clear()
        InputBridge.beginOverlayTouch()
        InputBridge.pressControl("btn_mmb", "MMB", mmb)
        assertTrue("btn_mmb" in InputBridge.pressedControlIds.value)
        assertTrue(pointerEvents.isEmpty())
        InputBridge.releaseControl("btn_mmb", "MMB", mmb)
        InputBridge.endOverlayTouch()
        assertEquals(listOf("MMB_CLICK"), pointerEvents)
    }

    @Test
    fun `replay buffer presets format 10s to 1h and captured media item round-trips`() {
        assertEquals("10s", ReplayBufferPreset.formatDuration(10))
        assertEquals("20s", ReplayBufferPreset.formatDuration(20))
        assertEquals("30s", ReplayBufferPreset.formatDuration(30))
        assertEquals("1m", ReplayBufferPreset.formatDuration(60))
        assertEquals("30m", ReplayBufferPreset.formatDuration(1800))
        assertEquals("1h", ReplayBufferPreset.formatDuration(3600))
        assertEquals("1h", ReplayBufferPreset.formatDuration(9999))
        assertEquals("10s", ReplayBufferPreset.formatDuration(2))

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(CapturedMediaItem::class.java)
        val item = CapturedMediaItem(
            id = "clip-1",
            filePath = "/data/user/0/com.example/files/nexus_gallery/replay_1.mp4",
            fileName = "replay_1.mp4",
            type = CaptureMediaType.REPLAY,
            createdAtMs = 1_760_000_000_000L,
            durationMs = 20_000L,
            sizeBytes = 4_250_000L,
            replayWindowSec = 20
        )
        val restored = adapter.fromJson(adapter.toJson(item))
        assertNotNull(restored)
        assertEquals(CaptureMediaType.REPLAY, restored?.type)
        assertEquals(20, restored?.replayWindowSec)
        assertEquals(20_000L, restored?.durationMs)

        assertEquals("00:20", CaptureBridge.formatDurationMs(20_000L))
        assertEquals("1:00:00", CaptureBridge.formatDurationMs(3_600_000L))
    }

    @Test
    fun `gallery capture and floating layout chooser strings exist across locales`() {
        val en = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        val th = AppLocalization.stringsFor(AppLanguage.THAI)
        assertEquals("Gallery", en.navGallery)
        assertEquals("แกลเลอรี", th.navGallery)
        assertEquals("Layouts", en.menuLayouts)
        assertEquals("เลือกรูปแบบ", th.menuLayouts)
        assertEquals("Screenshot", en.menuScreenshot)
        assertEquals("Instant Replay", en.menuReplay)
        assertEquals("Save Replay", en.menuSaveReplay)
        assertEquals("Record", en.menuRecord)
        assertEquals("Stop Rec", en.menuStopRecord)
    }

    @Test
    fun `all 18 Freestyle filter modules serialize round-trip and count active modules accurately`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(GameFilterStyle::class.java)

        val fullStyle = GameFilterStyle(
            slot = 1,
            name = "Full 18 Suite",
            sharpenEnabled = true,
            sharpenAmount = 0.65f,
            sharpenIgnoreFilmGrain = 0.25f,
            sharpenPlusEnabled = true,
            sharpenPlusIntensity = 0.50f,
            sharpenPlusTextureDetails = 0.70f,
            brightnessContrastEnabled = true,
            exposure = 0.15f,
            contrast = 0.25f,
            highlights = -0.20f,
            shadows = 0.45f,
            gamma = 0.10f,
            detailsEnabled = true,
            detailsSharpen = 0.30f,
            detailsClarity = 0.40f,
            detailsHdrToning = 0.55f,
            detailsBloom = -0.25f,
            colorEnabled = true,
            tintHue = 195f,
            tintIntensity = 0.30f,
            temperature = -0.10f,
            colorVibrance = 0.60f,
            colorblindEnabled = true,
            colorblindMode = ColorblindMode.DEUTERANOPIA,
            colorblindIntensity = 0.80f,
            nightModeEnabled = true,
            nightModeIntensity = 0.35f,
            splitscreenEnabled = true,
            splitscreenPosition = 0.42f,
            blackWhiteEnabled = true,
            blackWhiteTone = BlackWhiteTone.WARM,
            blackWhiteIntensity = 0.50f,
            sepiaEnabled = true,
            sepiaIntensity = 0.40f,
            vignetteEnabled = true,
            vignetteIntensity = 0.55f,
            dofEnabled = true,
            dofBlurCurve = 0.60f,
            dofFocusDepth = 0.48f,
            dofNearBlur = 0.40f,
            dofFarBlur = 0.70f,
            oldFilmEnabled = true,
            oldFilmGamma = 0.20f,
            oldFilmExposure = -0.10f,
            oldFilmContrast = 0.30f,
            oldFilmVignette = 0.50f,
            oldFilmStrength = 0.75f,
            oldFilmDirtStrength = 0.65f,
            moodEnabled = true,
            moodPreset = MoodFilterPreset.CYBER_NEON,
            moodIntensity = 0.60f,
            specialFxEnabled = true,
            specialFxMode = SpecialFxMode.RETRO,
            specialFxIntensity = 0.50f,
            painterlyEnabled = true,
            painterlyEdgeSharpening = 0.45f,
            painterlyFilterRadius = 0.55f,
            painterlyEdgeThreshold = 0.35f,
            letterboxEnabled = true,
            letterboxHeight = 0.12f,
            letterboxWidth = 0.05f,
            stickersEnabled = true,
            stickerPreset = StickerPreset.TACTICAL_HUD,
            stickerScale = 1.1f,
            stickerOpacity = 0.85f
        )

        assertEquals(18, fullStyle.activeModuleCount())
        val restored = adapter.fromJson(adapter.toJson(fullStyle))
        assertNotNull(restored)
        assertEquals(18, restored!!.activeModuleCount())
        assertEquals(ColorblindMode.DEUTERANOPIA, restored.colorblindMode)
        assertEquals(BlackWhiteTone.WARM, restored.blackWhiteTone)
        assertEquals(MoodFilterPreset.CYBER_NEON, restored.moodPreset)
        assertEquals(SpecialFxMode.RETRO, restored.specialFxMode)
        assertEquals(StickerPreset.TACTICAL_HUD, restored.stickerPreset)
        assertEquals(0.42f, restored.splitscreenPosition, 0.001f)
        assertEquals(0.65f, restored.oldFilmDirtStrength, 0.001f)
    }

    @Test
    fun `daltonization colorblind shifts RGB channels and blur radius respects GPU mode`() {
        val (pr, pg, pb) = ColorMatrixBuilder.applyDaltonization(0.9f, 0.2f, 0.1f, ColorblindMode.PROTANOPIA, 1.0f)
        assertTrue(
            "Protanopia Daltonization must redistribute red channel contrast",
            kotlin.math.abs(pg - 0.2f) > 0.02f || kotlin.math.abs(pb - 0.1f) > 0.02f
        )

        val (dr, dg, db) = ColorMatrixBuilder.applyDaltonization(0.2f, 0.9f, 0.1f, ColorblindMode.DEUTERANOPIA, 1.0f)
        assertTrue(
            "Deuteranopia Daltonization must shift green contrast into red/blue",
            kotlin.math.abs(dr - 0.2f) > 0.02f || kotlin.math.abs(db - 0.1f) > 0.02f
        )

        val (tr, tg, tb) = ColorMatrixBuilder.applyDaltonization(0.1f, 0.2f, 0.9f, ColorblindMode.TRITANOPIA, 1.0f)
        assertTrue(
            "Tritanopia Daltonization must shift blue contrast into red/green",
            kotlin.math.abs(tr - 0.1f) > 0.02f || kotlin.math.abs(tg - 0.2f) > 0.02f
        )

        val dofStyle = GameFilterStyle(slot = 1, name = "Tilt-Shift", dofEnabled = true, dofNearBlur = 0.8f, dofFarBlur = 0.8f)
        assertTrue("Optical mode exposes API 31+ blur radius", computeOverlayBlurRadius(dofStyle, gpuShaderActive = false) > 10)
        assertEquals("GPU shader mode disables window blur behind to avoid double blur", 0, computeOverlayBlurRadius(dofStyle, gpuShaderActive = true))
    }

    @Test
    fun `GameFilterBridge updates live styles synchronously and GLSL shader covers all stages`() {
        GameFilterBridge.syncFromPersisted(GameFilterState.default())
        assertEquals(0, GameFilterBridge.liveFilterState.value.activeSlot)

        val vivid = GameFilterStyle(slot = 2, name = "Sharp", sharpenEnabled = true, sharpenAmount = 0.8f)
        GameFilterBridge.updateLiveStyle(vivid)
        assertEquals(2, GameFilterBridge.liveFilterState.value.activeSlot)
        assertEquals(0.8f, GameFilterBridge.liveFilterState.value.activeStyle?.sharpenAmount ?: 0f, 0.001f)

        val shader = FreestyleGlTextureView.FREESTYLE_FRAGMENT_BODY
        assertTrue(shader.contains("uSharpenParams"))
        assertTrue(shader.contains("uSharpenPlusParams"))
        assertTrue(shader.contains("uBcParams1"))
        assertTrue(shader.contains("uDetailsParams"))
        assertTrue(shader.contains("uColorParams"))
        assertTrue(shader.contains("uColorblindParams"))
        assertTrue(shader.contains("uNightModeInt"))
        assertTrue(shader.contains("uSplitParams"))
        assertTrue(shader.contains("uBwParams"))
        assertTrue(shader.contains("uSepiaInt"))
        assertTrue(shader.contains("uVignetteParams"))
        assertTrue(shader.contains("uDofParams"))
        assertTrue(shader.contains("uOldFilm1"))
        assertTrue(shader.contains("uMoodParams"))
        assertTrue(shader.contains("uSpecialFxParams"))
        assertTrue(shader.contains("uPainterlyParams"))
        assertTrue(shader.contains("uLetterboxParams"))
    }

    @Test
    fun `recording quality helper scales bitrate storage and hardware fallback lists accurately`() {
        val sd24Bitrate = RecordingConfigHelper.computeTargetBitrateBps(RecordingResolution.P480, RecordingFps.FPS_24)
        val hd30Bitrate = RecordingConfigHelper.computeTargetBitrateBps(RecordingResolution.P720, RecordingFps.FPS_30)
        val fhd60Bitrate = RecordingConfigHelper.computeTargetBitrateBps(RecordingResolution.P1080, RecordingFps.FPS_60)
        val native120Bitrate = RecordingConfigHelper.computeTargetBitrateBps(RecordingResolution.NATIVE, RecordingFps.FPS_120)

        assertTrue(sd24Bitrate < hd30Bitrate)
        assertTrue(hd30Bitrate < fhd60Bitrate)
        assertTrue(fhd60Bitrate < native120Bitrate)
        assertTrue(native120Bitrate <= 28_000_000)

        val hd30MbMin = RecordingConfigHelper.estimateStorageMbPerMinute(RecordingResolution.P720, RecordingFps.FPS_30)
        val fhd60MbMin = RecordingConfigHelper.estimateStorageMbPerMinute(RecordingResolution.P1080, RecordingFps.FPS_60)
        assertTrue(hd30MbMin in 25..40)
        assertTrue(fhd60MbMin > hd30MbMin)

        val resFallbacks = RecordingConfigHelper.fallbackLongEdgeCandidates(RecordingResolution.P1080)
        assertEquals(1920, resFallbacks.first())
        assertTrue(resFallbacks.zipWithNext().all { (a, b) -> a > b })
        assertTrue(resFallbacks.contains(1280))
        assertTrue(resFallbacks.contains(640))

        val fpsFallbacks = RecordingConfigHelper.fallbackFpsCandidates(RecordingFps.FPS_90)
        assertEquals(listOf(90, 60, 48, 30, 24), fpsFallbacks)
    }

    @Test
    fun `github update manager validates repo slugs download hosts semver and parses release json`() {
        assertEquals("octocat/NexusPad", GitHubUpdateManager.normalizeRepoSlug("octocat/NexusPad"))
        assertEquals("octocat/NexusPad", GitHubUpdateManager.normalizeRepoSlug("https://github.com/octocat/NexusPad/"))
        assertEquals("octocat/NexusPad", GitHubUpdateManager.normalizeRepoSlug("https://github.com/octocat/NexusPad.git"))
        assertEquals(null, GitHubUpdateManager.normalizeRepoSlug("not-a-repo"))
        assertEquals(null, GitHubUpdateManager.normalizeRepoSlug(""))

        assertTrue(GitHubUpdateManager.isAllowedGitHubDownloadUrl("https://github.com/octocat/NexusPad/releases/download/v1.0.5/NexusPad-v1.0.5.apk"))
        assertTrue(GitHubUpdateManager.isAllowedGitHubDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertFalse(GitHubUpdateManager.isAllowedGitHubDownloadUrl("http://github.com/octocat/NexusPad/releases/download/v1.0.5/NexusPad.apk"))
        assertFalse(GitHubUpdateManager.isAllowedGitHubDownloadUrl("https://evil.example.com/NexusPad.apk"))

        assertTrue(GitHubUpdateManager.isNewerVersion("1.0", "v1.0.5"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.0.9", "v1.0.10"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.0.2", "1.1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("1.0.10", "v1.0.10"))
        assertFalse(GitHubUpdateManager.isNewerVersion("1.0.11", "v1.0.10"))

        val sampleJson = """
            {
              "tag_name": "v1.0.12",
              "name": "NexusPad v1.0.12",
              "body": "### What's New\n- Recording 1080p 60 FPS\n- Direct in-app updates",
              "html_url": "https://github.com/octocat/NexusPad/releases/tag/v1.0.12",
              "published_at": "2026-11-23T12:00:00Z",
              "assets": [
                {
                  "name": "other.apk",
                  "browser_download_url": "https://github.com/octocat/NexusPad/releases/download/v1.0.12/other.apk",
                  "size": 1200000
                },
                {
                  "name": "NexusPad-v1.0.12.apk",
                  "browser_download_url": "https://github.com/octocat/NexusPad/releases/download/v1.0.12/NexusPad-v1.0.12.apk",
                  "size": 18450000
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubUpdateManager.parseReleaseJson(sampleJson)
        assertEquals("v1.0.12", parsed.tagName)
        assertEquals("1.0.12", parsed.versionName)
        assertEquals("NexusPad-v1.0.12.apk", parsed.apkFileName)
        assertEquals(18_450_000L, parsed.apkSizeBytes)
        assertTrue(parsed.apkDownloadUrl!!.endsWith("NexusPad-v1.0.12.apk"))
        assertTrue(parsed.releaseNotes.contains("Recording 1080p 60 FPS"))
    }

    @Test
    fun `app color scheme mixer resolves presets 2-color blend and 3-color custom accent`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(AppColorSchemeConfig::class.java)

        val defaultScheme = AppColorSchemeConfig()
        assertEquals(AppThemePreset.XENOS_DEFAULT, defaultScheme.preset)
        assertEquals(0xFF8E9CFFL, defaultScheme.effectivePrimaryHex())
        assertTrue(AppThemePreset.entries.contains(AppThemePreset.GEFORCE_LIME))
        assertEquals(0xFF8CE000L, AppThemePreset.GEFORCE_LIME.primaryHex)

        val preset = AppColorSchemeConfig(preset = AppThemePreset.CYBER_PINK)
        assertEquals(AppThemePreset.CYBER_PINK.primaryHex, preset.effectivePrimaryHex())
        assertEquals(AppThemePreset.CYBER_PINK.secondaryHex, preset.effectiveSecondaryHex())
        assertEquals(AppThemePreset.CYBER_PINK.tertiaryHex, preset.effectiveTertiaryHex())

        val mix2 = AppColorSchemeConfig(
            preset = AppThemePreset.CUSTOM_MIX,
            useThreeColors = false,
            customPrimaryHex = 0xFFFF0000,
            customSecondaryHex = 0xFF0000FF,
            customTertiaryHex = 0xFF00FF00
        )
        val blended = mix2.effectiveTertiaryHex()
        assertEquals(0xFF7F007FL, blended)

        val mix3 = mix2.copy(useThreeColors = true)
        assertEquals(0xFF00FF00L, mix3.effectiveTertiaryHex())

        val restored = adapter.fromJson(adapter.toJson(mix3))
        assertEquals(mix3, restored)
    }

    @Test
    fun `floating bubble config clamps size opacity and round-trips with font config`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val bubbleAdapter = moshi.adapter(FloatingBubbleConfig::class.java)
        val fontAdapter = moshi.adapter(AppFontConfig::class.java)

        val extremeSmall = FloatingBubbleConfig(sizeDp = 12f, opacity = 0.05f, style = FloatingBubbleStyle.HEX_BADGE)
        assertEquals(36f, extremeSmall.clampedSizeDp(), 0.001f)
        assertEquals(0.25f, extremeSmall.clampedOpacity(), 0.001f)

        val extremeLarge = FloatingBubbleConfig(sizeDp = 140f, opacity = 1.8f, style = FloatingBubbleStyle.CYBER_PILL)
        assertEquals(88f, extremeLarge.clampedSizeDp(), 0.001f)
        assertEquals(1.0f, extremeLarge.clampedOpacity(), 0.001f)

        assertEquals(extremeSmall, bubbleAdapter.fromJson(bubbleAdapter.toJson(extremeSmall)))

        val customFont = AppFontConfig(
            preset = AppFontPreset.CUSTOM_UPLOAD,
            customFontPath = "/data/user/0/com.aistudio.nexuspad.vktrmz/files/custom_fonts/arcade.ttf",
            customFontName = "arcade"
        )
        assertEquals(customFont, fontAdapter.fromJson(fontAdapter.toJson(customFont)))
    }

    @Test
    fun `keyboard word predictor auto-corrects typos predicts next words and supports Thai`() {
        val typo = KeyboardWordPredictor.predict("teh")
        assertEquals("the", typo.autoCorrect)
        assertEquals("the", typo.suggestions.first())

        val typoCap = KeyboardWordPredictor.predict("Recieve")
        assertEquals("Receive", typoCap.autoCorrect)

        val fuzzy = KeyboardWordPredictor.predict("playre")
        assertEquals("player", fuzzy.autoCorrect)

        val nextAfterGood = KeyboardWordPredictor.predict(currentWord = "", previousWord = "good", isThai = false)
        assertTrue(nextAfterGood.suggestions.isNotEmpty())
        assertTrue(nextAfterGood.suggestions.any { it.equals("game", ignoreCase = true) || it.equals("luck", ignoreCase = true) })

        val thaiPrefix = KeyboardWordPredictor.predict(currentWord = "สวัส", isThai = true)
        assertTrue("Expected Thai greeting suggestion", thaiPrefix.suggestions.contains("สวัสดี"))

        val thaiNext = KeyboardWordPredictor.predict(currentWord = "", previousWord = "ขอบคุณ", isThai = true)
        assertTrue(thaiNext.suggestions.isNotEmpty())
    }

    @Test
    fun `full app localization translates Freestyle Gallery Updates Personalization and WhatsNew across all 5 languages`() {
        val english = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        val nonEnglish = listOf(AppLanguage.THAI, AppLanguage.SPANISH, AppLanguage.JAPANESE, AppLanguage.CHINESE)

        nonEnglish.forEach { lang ->
            val s = AppLocalization.stringsFor(lang)
            assertTrue("$lang filterPanelTitle blank", s.filterPanelTitle.isNotBlank())
            assertTrue("$lang galleryTitle blank", s.galleryTitle.isNotBlank())
            assertTrue("$lang recQualityTitle blank", s.recQualityTitle.isNotBlank())
            assertTrue("$lang updatesCardTitle blank", s.updatesCardTitle.isNotBlank())
            assertTrue("$lang themeCardTitle blank", s.themeCardTitle.isNotBlank())
            assertTrue("$lang fontCardTitle blank", s.fontCardTitle.isNotBlank())
            assertTrue("$lang bubbleCardTitle blank", s.bubbleCardTitle.isNotBlank())
            assertTrue("$lang whatsNewItems should match English entry count", s.whatsNewItems.isNotEmpty() && s.whatsNewItems.size == english.whatsNewItems.size)
            assertFalse("$lang galleryTitle should be translated from English", s.galleryTitle == english.galleryTitle)
            assertFalse("$lang updatesCardTitle should be translated from English", s.updatesCardTitle == english.updatesCardTitle)
            assertFalse("$lang themeCardTitle should be translated from English", s.themeCardTitle == english.themeCardTitle)
        }
    }

    @Test
    fun `github update manager formats short signing fingerprint cleanly`() {
        val full = "C7:3F:97:29:AB:CD:EF:12:34:56:78:90:AA:BB:CC:DD"
        val short = GitHubUpdateManager.shortFingerprint(full)
        assertEquals("C73F97…BBCCDD", short)
        assertEquals("SHORT", GitHubUpdateManager.shortFingerprint("SHORT"))
        assertEquals("Unknown", GitHubUpdateManager.shortFingerprint(null))
    }

    @Test
    fun `cloud layout payload matches firestore security rules schema and round trips cleanly`() {
        val sample = PresetProfiles.pcMouseWasdPreset(id = "my custom/layout! 123").copy(
            globalOpacity = 0.05f, // out of bounds, should clamp to 0.2
            updatedAt = 1_700_000_000_000L
        )
        val safeId = CloudLayoutSyncRepository.sanitizeLayoutId(sample.id)
        assertTrue(Regex("^[a-zA-Z0-9_\\-]+$").matches(safeId))
        assertTrue(safeId.length in 1..128)

        val createPayload = CloudLayoutSyncRepository.toCreatePayload("user_abc_123", sample)
        val expectedCreateKeys = setOf(
            "userId", "name", "gameTitle", "genre", "globalOpacity",
            "gridSnap", "active", "controls", "clientUpdatedAt", "createdAt", "updatedAt"
        )
        assertEquals(expectedCreateKeys, createPayload.keys)
        assertFalse("Must never write an id field into document body", "id" in createPayload)
        assertEquals(0.2, createPayload["globalOpacity"] as Double, 0.0001)

        val updatePayload = CloudLayoutSyncRepository.toUpdatePayload(sample)
        val expectedUpdateKeys = setOf(
            "name", "gameTitle", "genre", "globalOpacity",
            "gridSnap", "active", "controls", "clientUpdatedAt", "updatedAt"
        )
        assertEquals(expectedUpdateKeys, updatePayload.keys)
        assertFalse("Update payload must never mutate userId", "userId" in updatePayload)
        assertFalse("Update payload must never mutate createdAt", "createdAt" in updatePayload)

        val restored = CloudLayoutSyncRepository.fromFirestoreDocumentMap(safeId, createPayload)
        assertNotNull(restored)
        assertEquals(safeId, restored?.id)
        assertEquals(sample.name, restored?.name)
        assertEquals(sample.genre, restored?.genre)
        assertEquals(sample.controls.size, restored?.controls?.size)
        assertEquals(0.2f, restored!!.globalOpacity, 0.001f)
        assertEquals(1_700_000_000_000L, restored.updatedAt)
    }

    @Test
    fun `cloud merge protects backed up layouts from freshly seeded presets after reinstall`() {
        val freshlySeeded = PresetProfiles.fpsPrecisionPreset(isActive = true)
            .copy(updatedAt = ProfileRepository.STARTER_SEED_TIMESTAMP)
        val cloudEditedPreset = freshlySeeded.copy(
            name = "My Custom Apex FPS",
            updatedAt = 1_700_000_500_000L,
            isActive = true
        )
        val cloudCustomLayout = PresetProfiles.createBlankProfile("DBD Survivor", "Dead by Daylight", GameGenre.ACTION_RPG)
            .copy(id = "custom_dbd_01", updatedAt = 1_700_000_600_000L)

        val plan = CloudLayoutSyncRepository.planMerge(
            localProfiles = listOf(freshlySeeded),
            cloudProfiles = listOf(cloudEditedPreset, cloudCustomLayout),
            forceCloudWins = false
        )

        assertEquals(2, plan.toSaveLocally.size)
        assertTrue(plan.toSaveLocally.any { it.name == "My Custom Apex FPS" })
        assertTrue(plan.toSaveLocally.any { it.id == "custom_dbd_01" })
        assertTrue("Freshly seeded starter preset should not overwrite cloud", plan.toPushToCloud.isEmpty())
        assertEquals(cloudEditedPreset.id, plan.preferredActiveProfileId)
    }

    @Test
    fun `cloud save UI strings are translated across all 5 languages`() {
        val english = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        listOf(AppLanguage.THAI, AppLanguage.SPANISH, AppLanguage.JAPANESE, AppLanguage.CHINESE).forEach { lang ->
            val s = AppLocalization.stringsFor(lang)
            assertTrue("$lang cloudSaveTitle blank", s.cloudSaveTitle.isNotBlank())
            assertTrue("$lang cloudSaveSignInButton blank", s.cloudSaveSignInButton.isNotBlank())
            assertFalse("$lang cloudSaveTitle should be translated", s.cloudSaveTitle == english.cloudSaveTitle)
            assertFalse("$lang cloudSaveSignInButton should be translated", s.cloudSaveSignInButton == english.cloudSaveSignInButton)
        }
    }

    @Test
    fun `cloud appearance settings payload matches firestore rules schema and round trips cleanly`() {
        val snapshot = CloudAppearanceSnapshot(
            gameFilterJson = """{"activeSlot":1}""",
            crosshairJson = """{"enabled":true,"style":"DOT"}""",
            colorSchemeJson = """{"preset":"CYBER_PINK"}""",
            fontConfigJson = """{"preset":"ORBITRON"}""",
            floatingBubbleJson = """{"sizeDp":56.0,"opacity":0.85}""",
            darkTheme = true,
            clientUpdatedAt = 1_760_123_456_000L
        )

        val createPayload = CloudLayoutSyncRepository.toSettingsCreatePayload("uid_player_99", snapshot)
        val expectedCreateKeys = setOf(
            "userId", "gameFilterJson", "crosshairJson", "colorSchemeJson",
            "fontConfigJson", "floatingBubbleJson", "darkTheme",
            "clientUpdatedAt", "createdAt", "updatedAt"
        )
        assertEquals(expectedCreateKeys, createPayload.keys)
        assertFalse("Must never include id field", "id" in createPayload)
        assertEquals("uid_player_99", createPayload["userId"])

        val updatePayload = CloudLayoutSyncRepository.toSettingsUpdatePayload(snapshot)
        val expectedUpdateKeys = setOf(
            "gameFilterJson", "crosshairJson", "colorSchemeJson",
            "fontConfigJson", "floatingBubbleJson", "darkTheme",
            "clientUpdatedAt", "updatedAt"
        )
        assertEquals(expectedUpdateKeys, updatePayload.keys)
        assertFalse("Update payload must not mutate userId", "userId" in updatePayload)
        assertFalse("Update payload must not mutate createdAt", "createdAt" in updatePayload)

        val restored = CloudLayoutSyncRepository.fromSettingsDocumentMap(createPayload)
        assertNotNull(restored)
        assertEquals(snapshot.gameFilterJson, restored?.gameFilterJson)
        assertEquals(snapshot.crosshairJson, restored?.crosshairJson)
        assertEquals(snapshot.colorSchemeJson, restored?.colorSchemeJson)
        assertEquals(snapshot.fontConfigJson, restored?.fontConfigJson)
        assertEquals(snapshot.floatingBubbleJson, restored?.floatingBubbleJson)
        assertEquals(snapshot.darkTheme, restored?.darkTheme)
        assertEquals(snapshot.clientUpdatedAt, restored?.clientUpdatedAt)
    }

    @Test
    fun `six digit layout share codes validate normalize and match firestore rules schema`() {
        repeat(20) {
            val code = CloudLayoutSyncRepository.generateShareCode()
            assertEquals(6, code.length)
            assertTrue("Generated share code must match ^[A-Z0-9]{6}$", CloudLayoutSyncRepository.isValidShareCode(code))
        }

        assertEquals("AB39KX", CloudLayoutSyncRepository.normalizeShareCode(" ab3-9kx "))
        assertTrue(CloudLayoutSyncRepository.isValidShareCode("AB39KX"))
        assertFalse(CloudLayoutSyncRepository.isValidShareCode("AB39"))
        assertFalse(CloudLayoutSyncRepository.isValidShareCode("AB39KX99999999999"))
        assertFalse(CloudLayoutSyncRepository.isValidShareCode("AB39K!"))

        val profile = PresetProfiles.fpsPrecisionPreset(isActive = true)
        val nowMs = 1_760_200_000_000L
        val expiresMs = nowMs + 5 * 60 * 1000L
        val payload = CloudLayoutSyncRepository.toSharedLayoutCreatePayload(
            ownerUid = "uid_owner_7",
            authorName = "ProPlayer",
            profile = profile,
            expiresAtMs = expiresMs
        )
        val expectedKeys = setOf(
            "ownerId", "authorName", "name", "gameTitle", "genre",
            "globalOpacity", "gridSnap", "controls", "createdAt", "expiresAt"
        )
        assertEquals(expectedKeys, payload.keys)
        assertFalse("Shared layout must never include id in body", "id" in payload)

        val fetched = CloudLayoutSyncRepository.fromSharedLayoutDocumentMap("AB39KX", payload)
        assertNotNull(fetched)
        assertEquals("AB39KX", fetched?.shareCode)
        assertEquals("ProPlayer", fetched?.authorName)
        assertEquals(profile.name, fetched?.profile?.name)
        assertEquals(profile.controls.size, fetched?.profile?.controls?.size)
        assertFalse(fetched!!.profile.isActive)
    }

    @Test
    fun `gyroscope aim engine remaps display rotations applies deadzone invert and tracks ADS gating`() {
        val baseConfig = GyroAimConfig(
            enabled = true,
            sensitivity = 1.0f,
            deadzoneRadPerSec = 0.10f,
            smoothing = 0.25f,
            invertX = false,
            invertY = false,
            activationMode = GyroActivationMode.HOLD_ADS
        )

        // Small jitter below deadzone yields exact zero
        val (zeroDx, zeroDy) = GyroAimEngine.computeAimDeltaPx(
            gyroX = 0.04f,
            gyroY = -0.05f,
            gyroZ = 0.02f,
            dtSec = 0.016f,
            displayRotation = Surface.ROTATION_90,
            config = baseConfig
        )
        assertEquals(0f, zeroDx, 0.0001f)
        assertEquals(0f, zeroDy, 0.0001f)

        // Landscape left (ROTATION_90) vs Landscape right (ROTATION_270) invert axes accurately
        val (dx90, dy90) = GyroAimEngine.computeAimDeltaPx(
            gyroX = -1.0f,
            gyroY = 0.8f,
            gyroZ = 0f,
            dtSec = 0.016f,
            displayRotation = Surface.ROTATION_90,
            config = baseConfig
        )
        val (dx270, dy270) = GyroAimEngine.computeAimDeltaPx(
            gyroX = -1.0f,
            gyroY = 0.8f,
            gyroZ = 0f,
            dtSec = 0.016f,
            displayRotation = Surface.ROTATION_270,
            config = baseConfig
        )
        assertTrue(dx90 > 0f)
        assertTrue(dy90 > 0f)
        assertEquals(-dx90, dx270, 0.01f)
        assertEquals(-dy90, dy270, 0.01f)

        // Portrait (ROTATION_0) and Invert X / Y flags
        val (dxPort, dyPort) = GyroAimEngine.computeAimDeltaPx(
            gyroX = -1.0f,
            gyroY = -1.0f,
            gyroZ = 0f,
            dtSec = 0.016f,
            displayRotation = Surface.ROTATION_0,
            config = baseConfig
        )
        val (dxInv, dyInv) = GyroAimEngine.computeAimDeltaPx(
            gyroX = -1.0f,
            gyroY = -1.0f,
            gyroZ = 0f,
            dtSec = 0.016f,
            displayRotation = Surface.ROTATION_0,
            config = baseConfig.copy(invertX = true, invertY = true)
        )
        assertTrue(dxPort > 0f && dyPort > 0f)
        assertEquals(-dxPort, dxInv, 0.01f)
        assertEquals(-dyPort, dyInv, 0.01f)

        // Verify InputBridge ADS state tracks LT / RMB press & release
        assertFalse(InputBridge.isAdsActive.value)
        val rmb = CommandCatalog.findById("mouse_right")
        InputBridge.pressControl("ads_rmb", "RMB", rmb)
        assertTrue(InputBridge.isAdsActive.value)
        InputBridge.releaseControl("ads_rmb", "RMB", rmb)
        assertFalse(InputBridge.isAdsActive.value)

        // Moshi round-trip for GyroAimConfig and PerfHudConfig
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val gyroAdapter = moshi.adapter(GyroAimConfig::class.java)
        val perfAdapter = moshi.adapter(PerfHudConfig::class.java)
        assertEquals(baseConfig, gyroAdapter.fromJson(gyroAdapter.toJson(baseConfig)))
        val perf = PerfHudConfig(enabled = true, showFps = true, showBattery = true, showTemp = true, showRam = true, opacity = 0.9f)
        assertEquals(perf, perfAdapter.fromJson(perfAdapter.toJson(perf)))
    }

    @Test
    fun `performance monitor computes accurate 60fps and 120fps from frame timestamps`() {
        assertEquals(0, PerformanceMonitor.computeFpsFromFrameTimesNanos(emptyList()))
        assertEquals(0, PerformanceMonitor.computeFpsFromFrameTimesNanos(listOf(1_000_000_000L)))

        // 60 intervals spanning 1 second -> 60 FPS
        val frames60 = (0..60).map { i -> i * 16_666_667L }
        assertEquals(60, PerformanceMonitor.computeFpsFromFrameTimesNanos(frames60))

        // 120 intervals spanning 1 second -> 120 FPS
        val frames120 = (0..120).map { i -> i * 8_333_333L }
        assertEquals(120, PerformanceMonitor.computeFpsFromFrameTimesNanos(frames120))
    }

    @Test
    fun `new gyro perf hud share code and live edit strings are localized across all 5 languages`() {
        val english = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        listOf(AppLanguage.THAI, AppLanguage.SPANISH, AppLanguage.JAPANESE, AppLanguage.CHINESE).forEach { lang ->
            val s = AppLocalization.stringsFor(lang)
            assertTrue("$lang gyroAimTitle blank", s.gyroAimTitle.isNotBlank())
            assertTrue("$lang perfHudTitle blank", s.perfHudTitle.isNotBlank())
            assertTrue("$lang shareCodeCreateTitle blank", s.shareCodeCreateTitle.isNotBlank())
            assertTrue("$lang liveEditToolbarTitle blank", s.liveEditToolbarTitle.isNotBlank())
            assertTrue("$lang liveEditTile blank", s.liveEditTile.isNotBlank())
            assertFalse("$lang gyroAimTitle should be translated", s.gyroAimTitle == english.gyroAimTitle)
            assertFalse("$lang perfHudTitle should be translated", s.perfHudTitle == english.perfHudTitle)
            assertFalse("$lang shareCodeCreateTitle should be translated", s.shareCodeCreateTitle == english.shareCodeCreateTitle)
            assertFalse("$lang liveEditTile should be translated", s.liveEditTile == english.liveEditTile)
        }
    }

    @Test
    fun `better gfn region bypass headers bootstrap js and config moshi round trip work`() {
        val offConfig = WebStreamQualityConfig()
        assertFalse(offConfig.regionPreset.isEnabled)
        assertTrue(BetterGfnScriptEngine.buildNavigationHeaders(offConfig).isEmpty())

        val jpConfig = WebStreamQualityConfig(
            regionPreset = GfnRegionPreset.JAPAN,
            userAgentMode = WebPlayerUserAgentMode.CHROME_OS,
            spoofTimezoneAndLocale = true,
            enableVirtualGamepad = true,
            stretchVideoToFill = true,
            enableCssFilters = true,
            showWebRtcStatsHud = true
        )
        val headers = BetterGfnScriptEngine.buildNavigationHeaders(jpConfig)
        assertEquals(GfnRegionPreset.JAPAN.fakeIp, headers["X-Forwarded-For"])
        assertEquals(GfnRegionPreset.JAPAN.acceptLanguage, headers["Accept-Language"])

        val bootstrap = BetterGfnScriptEngine.buildBootstrapScript(jpConfig)
        assertTrue(bootstrap.contains(GfnRegionPreset.JAPAN.fakeIp))
        assertTrue(bootstrap.contains("Asia/Tokyo"))
        assertTrue(bootstrap.contains("navigator.getGamepads"))
        assertTrue(bootstrap.contains("window.__xenosInput"))
        assertTrue(bootstrap.contains("RTCPeerConnection"))

        assertTrue(BetterGfnScriptEngine.isTrustedGfnOrigin("https://play.geforcenow.com/mall/"))
        assertTrue(BetterGfnScriptEngine.isTrustedGfnOrigin("https://login.nvidia.com/authorize"))
        assertFalse(BetterGfnScriptEngine.isTrustedGfnOrigin("http://play.geforcenow.com"))
        assertFalse(BetterGfnScriptEngine.isTrustedGfnOrigin("https://evil.example.com"))

        val nlConfig = WebStreamQualityConfig(regionPreset = GfnRegionPreset.NETHERLANDS)
        val nlHeaders = BetterGfnScriptEngine.buildNavigationHeaders(nlConfig)
        assertEquals(GfnRegionPreset.NETHERLANDS.fakeIp, nlHeaders["X-Forwarded-For"])
        assertEquals("Europe/Amsterdam", GfnRegionPreset.NETHERLANDS.timeZone)
        assertTrue(GfnRegionPreset.NETHERLANDS.hasFreeOneHourTier)

        val activeRegions = GfnRegionPreset.entries.filter { it.isEnabled }
        assertTrue("Must have active GFN regions", activeRegions.isNotEmpty())
        assertTrue("Every enabled VPN server must support Free 1h tier", activeRegions.all { it.hasFreeOneHourTier })
        assertTrue("Every enabled VPN server must have valid IP, language, and timezone", activeRegions.all {
            it.fakeIp.isNotBlank() && it.acceptLanguage.isNotBlank() && it.timeZone.isNotBlank()
        })

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(WebStreamQualityConfig::class.java)
        assertEquals(jpConfig, adapter.fromJson(adapter.toJson(jpConfig)))
    }

    @Test
    fun `better gfn script engine maps gamepad buttons dom keys css filters and webrtc stats`() {
        assertEquals(0, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(1, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(2, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals(3, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_Y))
        assertEquals(6, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_L2))
        assertEquals(7, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_R2))
        assertEquals(9, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_START))
        assertEquals(16, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_BUTTON_MODE))
        assertEquals(null, BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(KeyEvent.KEYCODE_W))

        val keyW = BetterGfnScriptEngine.mapKeyCodeToDomKey(KeyEvent.KEYCODE_W)
        assertEquals("KeyW", keyW.code)
        assertEquals("w", keyW.key)
        assertEquals(87, keyW.keyCode)

        val keySpace = BetterGfnScriptEngine.mapKeyCodeToDomKey(KeyEvent.KEYCODE_SPACE)
        assertEquals("Space", keySpace.code)
        assertEquals(32, keySpace.keyCode)

        val keyShift = BetterGfnScriptEngine.mapKeyCodeToDomKey(KeyEvent.KEYCODE_SHIFT_LEFT)
        assertEquals("ShiftLeft", keyShift.code)
        assertEquals("Shift", keyShift.key)

        assertEquals("none", BetterGfnScriptEngine.buildCssFilterString(null))
        val styled = GameFilterStyle(
            slot = 1,
            name = "Vivid",
            brightnessContrastEnabled = true,
            exposure = 0.25f,
            contrast = 0.30f,
            colorEnabled = true,
            colorVibrance = 0.40f,
            temperature = 0.20f,
            sepiaEnabled = true,
            sepiaIntensity = 0.25f
        )
        val css = BetterGfnScriptEngine.buildCssFilterString(styled)
        assertTrue(css.contains("brightness("))
        assertTrue(css.contains("contrast("))
        assertTrue(css.contains("saturate("))
        assertTrue(css.contains("hue-rotate("))
        assertTrue(css.contains("sepia("))

        val videoJs = BetterGfnScriptEngine.buildVideoStyleScript(styled, stretchToFill = true, enableCssFilters = true)
        assertTrue(videoJs.contains("objectFit: 'fill'"))
        assertTrue(videoJs.contains("MutationObserver"))

        val statsJson = """{"fps":60,"rttMs":24,"bitrateMbps":32.5,"packetLossPercent":0.12,"jitterMs":1.4,"decodeMs":4.2,"resolution":"1920x1080","codec":"H264","connected":true}"""
        val stats = BetterGfnScriptEngine.parseWebRtcStatsJson(statsJson, nowMs = 1234L)
        assertEquals(60, stats.fps)
        assertEquals(24, stats.rttMs)
        assertEquals(32.5f, stats.bitrateMbps, 0.01f)
        assertEquals(0.12f, stats.packetLossPercent, 0.01f)
        assertEquals("1920x1080", stats.resolution)
        assertEquals("H264", stats.codec)
        assertTrue(stats.connected)
        assertEquals(1234L, stats.updatedAtMs)
    }

    @Test
    fun `InputBridge WebInputSink intercepts gamepad keyboard mouse stick and gyro inputs directly`() {
        val log = mutableListOf<String>()
        val sink = object : InputBridge.WebInputSink {
            override fun onGamepadButton(androidKeyCode: Int, isDown: Boolean) {
                log += "PAD:$androidKeyCode:$isDown"
            }

            override fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean) {
                log += "KEY:$androidKeyCode:$isDown"
            }

            override fun onMouseButton(button: Int, isDown: Boolean) {
                log += "MB:$button:$isDown"
            }

            override fun onMouseScroll(scrollUp: Boolean) {
                log += "WHEEL:$scrollUp"
            }

            override fun onMouseMove(dxPx: Float, dyPx: Float) {
                log += "MOVE:${dxPx.toInt()},${dyPx.toInt()}"
            }

            override fun onAnalogStick(isLeft: Boolean, x: Float, y: Float) {
                log += "STICK:$isLeft:${(x * 100).toInt()},${(y * 100).toInt()}"
            }

            override fun onResetAll() {
                log += "RESET"
            }
        }

        try {
            InputBridge.attachWebInputSink(sink)
            InputBridge.pressControl("a_btn", "A", CommandCatalog.findById("btn_a"))
            InputBridge.pressControl("w_key", "W", CommandCatalog.findById("key_w"))
            InputBridge.pressControl("lmb_btn", "LMB", CommandCatalog.findById("mouse_left"))
            InputBridge.updateAnalogStick(AxisPair.LEFT_STICK, "L-Stick", 0.8f, -0.5f, 0.1f, 1.0f, true)
            InputBridge.dispatchGyroAimDelta(12f, -6f)
            InputBridge.releaseAll()

            assertTrue(log.contains("PAD:${KeyEvent.KEYCODE_BUTTON_A}:true"))
            assertTrue(log.contains("KEY:${KeyEvent.KEYCODE_W}:true"))
            assertTrue(log.contains("MB:0:true"))
            assertTrue(log.any { it.startsWith("STICK:true:") })
            assertTrue(log.contains("MOVE:12,-6"))
            assertTrue(log.contains("RESET"))
        } finally {
            InputBridge.attachWebInputSink(null)
        }
    }

    @Test
    fun `web player and region bypass strings are localized across all 5 languages`() {
        val english = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        listOf(AppLanguage.THAI, AppLanguage.SPANISH, AppLanguage.JAPANESE, AppLanguage.CHINESE).forEach { lang ->
            val s = AppLocalization.stringsFor(lang)
            assertTrue("$lang webPlayerTitle blank", s.webPlayerTitle.isNotBlank())
            assertTrue("$lang webPlayerLaunchButton blank", s.webPlayerLaunchButton.isNotBlank())
            assertTrue("$lang webPlayerRegionHeader blank", s.webPlayerRegionHeader.isNotBlank())
            assertTrue("$lang webPlayerRegionNote blank", s.webPlayerRegionNote.isNotBlank())
            assertFalse("$lang webPlayerLaunchButton should be translated", s.webPlayerLaunchButton == english.webPlayerLaunchButton)
            assertFalse("$lang webPlayerRegionHeader should be translated", s.webPlayerRegionHeader == english.webPlayerRegionHeader)
        }
    }

    @Test
    fun `better gfn web video filter generates valid svg color matrix and sharpen kernel`() {
        val neutral = GameFilterStyle(slot = 1, name = "Neutral")
        assertEquals(null, BetterGfnScriptEngine.buildSharpenKernelMatrix(neutral))

        val clarityStyle = GameFilterStyle(
            slot = 1,
            name = "Clarity+",
            sharpenEnabled = true,
            sharpenAmount = 0.6f,
            brightnessContrastEnabled = true,
            exposure = 0.2f,
            contrast = 0.25f,
            colorEnabled = true,
            colorVibrance = 0.4f,
            colorblindEnabled = true,
            colorblindMode = ColorblindMode.DEUTERANOPIA,
            colorblindIntensity = 0.5f,
            vignetteEnabled = true,
            vignetteIntensity = 0.4f,
            letterboxEnabled = true,
            letterboxHeight = 0.12f
        )

        val kernel = BetterGfnScriptEngine.buildSharpenKernelMatrix(clarityStyle)
        assertNotNull(kernel)
        val kernelNums = kernel!!.split(" ").map { it.toFloat() }
        assertEquals(9, kernelNums.size)
        assertEquals("Unsharp mask weights must sum to 1.0", 1.0f, kernelNums.sum(), 0.01f)

        val matrixStr = BetterGfnScriptEngine.buildSvgColorMatrixValues(clarityStyle)
        val matrixNums = matrixStr.split(" ").map { it.toFloat() }
        assertEquals(20, matrixNums.size)
        assertEquals("Alpha row must stay identity", 1.0f, matrixNums[18], 0.001f)

        val js = BetterGfnScriptEngine.buildVideoStyleScript(
            style = clarityStyle,
            stretchToFill = true,
            enableCssFilters = true
        )
        assertTrue(js.contains("xenos-gfn-video-filter"))
        assertTrue(js.contains("feConvolveMatrix"))
        assertTrue(js.contains("feColorMatrix"))
        assertTrue(js.contains("shadowRoot"))
        assertTrue(js.contains("xenos-gfn-fx-layer"))
    }

    @Test
    fun `web player trackpad analog routes to right stick and mouse mode avoids finger-lift double jump`() {
        val log = mutableListOf<String>()
        val sink = object : InputBridge.WebInputSink {
            override fun onGamepadButton(androidKeyCode: Int, isDown: Boolean) {
                log += "PAD:$androidKeyCode:$isDown"
            }

            override fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean) {
                log += "KEY:$androidKeyCode:$isDown"
            }

            override fun onMouseButton(button: Int, isDown: Boolean) {
                log += "MB:$button:$isDown"
            }

            override fun onMouseScroll(scrollUp: Boolean) {
                log += "WHEEL:$scrollUp"
            }

            override fun onMouseMove(dxPx: Float, dyPx: Float) {
                log += "MOVE:${dxPx.toInt()},${dyPx.toInt()}"
            }

            override fun onAnalogStick(isLeft: Boolean, x: Float, y: Float) {
                log += "STICK:$isLeft:${(x * 100).toInt()},${(y * 100).toInt()}"
            }

            override fun onResetAll() {
                log += "RESET"
            }
        }

        try {
            assertFalse(InputBridge.hasWebInputSink())
            InputBridge.attachWebInputSink(sink)
            assertTrue(InputBridge.hasWebInputSink())

            // 1. Trackpad Analog mode routes smoothly to Right Analog Stick (isLeft = false) with zero digital key mashing
            InputBridge.updateTouchpadLook(
                controlId = "pad_analog",
                sourceLabel = "TRACKPAD",
                axisPair = AxisPair.RIGHT_STICK,
                normX = 0.75f,
                normY = -0.50f,
                deadzone = 0.10f,
                invertY = false,
                active = true
            )
            assertTrue(log.any { it.startsWith("STICK:false:") })
            assertTrue("Analog trackpad in Web Player must not mash digital keys", log.none { it.startsWith("KEY:") })

            // 2. Trackpad Mouse mode streams live moves and skips redundant finger-lift flick swipe
            log.clear()
            InputBridge.updateTouchpadMouseMove(
                controlId = "pad_mouse",
                sourceLabel = "TRACKPAD",
                axisPair = AxisPair.TOUCHPAD_ARROWS,
                deltaXPx = 18f,
                deltaYPx = -9f,
                sensitivity = 1.0f,
                invertY = false,
                isFlickInertia = false,
                active = true
            )
            assertEquals(listOf("MOVE:18,-9"), log)

            log.clear()
            InputBridge.commitTouchpadFlickSwipe(
                sourceLabel = "TRACKPAD",
                totalDeltaXPx = 18f,
                totalDeltaYPx = -9f,
                sensitivity = 1.0f,
                invertY = false
            )
            assertTrue("commitTouchpadFlickSwipe must not double-jump Web Player mouse cursor", log.isEmpty())

            // 3. Two-finger right-click tap dispatches RMB down/up (button 2)
            InputBridge.dispatchMouseRightTapClick("TRACKPAD")
            assertEquals(listOf("MB:2:true", "MB:2:false"), log)

            // 4. BetterGfnScriptEngine emits full cursor sync + pointermove + elementFromPoint
            val bootstrap = BetterGfnScriptEngine.buildBootstrapScript(WebStreamQualityConfig())
            assertTrue(bootstrap.contains("elementFromPoint"))
            assertTrue(bootstrap.contains("pointermove"))
            assertTrue(bootstrap.contains("syncPointer"))
            val syncJs = BetterGfnScriptEngine.buildSyncMouseMoveJs(320f, 180f, 12f, -4f, forceRelative = false)
            assertTrue(syncJs.contains("syncPointer(320.00, 180.00, 12.00, -4.00, false)"))
        } finally {
            InputBridge.attachWebInputSink(null)
        }
    }

    @Test
    fun `web player mouse click engine deduplicates native isTrusted clicks and pierces Shadow DOM`() {
        val bootstrap = BetterGfnScriptEngine.buildBootstrapScript(WebStreamQualityConfig())
        assertTrue(bootstrap.contains("deepElementFromPoint"))
        assertTrue(bootstrap.contains("findStreamMediaElement"))
        assertTrue(bootstrap.contains("findActiveStreamVideo"))
        assertTrue(bootstrap.contains("onStreamStateChanged"))
        assertTrue(bootstrap.contains("requestPointerLock"))
        assertTrue(bootstrap.contains("exitPointerLock"))
        assertTrue(bootstrap.contains("pointerLockElement"))
        assertTrue(bootstrap.contains("pointerlockchange"))
        assertTrue(bootstrap.contains("pointerrawupdate"))
        assertTrue(bootstrap.contains("forceMovementProps"))
        assertTrue(bootstrap.contains("gameMouseMove"))
        assertTrue(bootstrap.contains("gameMouseButton"))
        assertTrue(bootstrap.contains("gameMouseWheel"))
        assertTrue(bootstrap.contains("lastNativeMouseDownAt"))
        assertTrue(bootstrap.contains("lastNativeMouseUpAt"))
        assertTrue(bootstrap.contains("e.isTrusted"))
        assertTrue(bootstrap.contains("ensureMouseButton"))
        assertTrue(bootstrap.contains("dispatchSyntheticMouseButton"))
        assertTrue(bootstrap.contains("contextmenu"))

        val lmbDownJs = BetterGfnScriptEngine.buildEnsureMouseButtonJs(0, true, 412.5f, 228.25f)
        assertTrue(lmbDownJs.contains("ensureMouseButton(0, true, 412.50, 228.25)"))
        val rmbUpJs = BetterGfnScriptEngine.buildEnsureMouseButtonJs(2, false, 412.5f, 228.25f)
        assertTrue(rmbUpJs.contains("ensureMouseButton(2, false, 412.50, 228.25)"))

        val gameMoveJs = BetterGfnScriptEngine.buildGameMouseMoveJs(14.5f, -7.25f)
        assertTrue(gameMoveJs.contains("gameMouseMove(14.50, -7.25)"))
        val gameBtnJs = BetterGfnScriptEngine.buildGameMouseButtonJs(2, true)
        assertTrue(gameBtnJs.contains("gameMouseButton(2, true)"))
        val gameWheelJs = BetterGfnScriptEngine.buildGameMouseWheelJs(scrollUp = true)
        assertTrue(gameWheelJs.contains("gameMouseWheel(-120)"))

        // Verify "(Better xCloud Style)" suffix is removed across all 5 locales
        listOf(
            AppLanguage.ENGLISH,
            AppLanguage.THAI,
            AppLanguage.SPANISH,
            AppLanguage.JAPANESE,
            AppLanguage.CHINESE
        ).forEach { lang ->
            val header = AppLocalization.stringsFor(lang).webPlayerRegionHeader
            assertTrue("$lang region header should not be blank", header.isNotBlank())
            assertFalse(
                "$lang region header must not contain Better xCloud: $header",
                header.contains("xcloud", ignoreCase = true)
            )
        }
    }

    @Test
    fun `layout studio helper creates rebinds duplicates mirrors and nudges controls accurately`() {
        val rmb = CommandCatalog.findById("mouse_right")
        val pad = CommandCatalog.findById("touchpad_arrows")
        val lStick = CommandCatalog.findById("axis_left")

        val createdBtn = LayoutStudioHelper.createControlFromBinding(rmb)
        assertEquals(ControlType.SHOULDER_PADDLE, createdBtn.controlType)
        assertEquals(rmb.id, createdBtn.binding.id)

        val createdPad = LayoutStudioHelper.createControlFromBinding(pad)
        assertEquals(ControlType.TOUCHPAD, createdPad.controlType)
        assertTrue(createdPad.sizeDp >= 140f)

        val rebound = LayoutStudioHelper.rebindControl(createdBtn, lStick)
        assertEquals(createdBtn.id, rebound.id)
        assertEquals(ControlType.ANALOG_STICK, rebound.controlType)
        assertEquals(lStick.id, rebound.binding.id)

        val clone = LayoutStudioHelper.duplicateControl(createdBtn)
        assertFalse(clone.id == createdBtn.id)
        assertTrue(clone.xPercent > createdBtn.xPercent)
        assertTrue(clone.yPercent > createdBtn.yPercent)

        val mirrored = LayoutStudioHelper.mirrorControl(createdBtn.copy(xPercent = 0.25f))
        assertEquals(0.75f, mirrored.xPercent, 0.001f)

        val nudged = LayoutStudioHelper.nudgeControl(createdBtn.copy(xPercent = 0.50f, yPercent = 0.50f), 0.01f, -0.02f)
        assertEquals(0.51f, nudged.xPercent, 0.001f)
        assertEquals(0.48f, nudged.yPercent, 0.001f)
    }

    @Test
    fun `region ping monitor defines geo-pinned probe hosts and classifies latency tiers accurately`() {
        GfnRegionPreset.entries.forEach { region ->
            assertTrue("${region.name} must define at least 2 probe hosts", region.probeHosts.size >= 2)
            assertTrue("${region.name} probe hosts must be non-blank", region.probeHosts.all { it.isNotBlank() })
        }
        assertEquals(PingQuality.EXCELLENT, RegionPingMonitor.classifyQuality(32))
        assertEquals(PingQuality.GOOD, RegionPingMonitor.classifyQuality(88))
        assertEquals(PingQuality.FAIR, RegionPingMonitor.classifyQuality(155))
        assertEquals(PingQuality.POOR, RegionPingMonitor.classifyQuality(240))
        assertEquals(PingQuality.UNKNOWN, RegionPingMonitor.classifyQuality(null))

        assertEquals("...", RegionPingMonitor.formatBadgeText(null))
        assertEquals("...", RegionPingMonitor.formatBadgeText(RegionPingResult(pingMs = null, isMeasuring = true)))
        assertEquals("44ms", RegionPingMonitor.formatBadgeText(RegionPingResult(pingMs = 44, isMeasuring = false)))
        assertEquals("--", RegionPingMonitor.formatBadgeText(RegionPingResult(pingMs = null, isMeasuring = false)))
    }

    @Test
    fun `physical controller auto-hide helper and bootstrap gamepad config behave accurately`() {
        assertFalse(
            com.example.input.PhysicalControllerMonitor.shouldAutoHideTouchControls(
                connectedCount = 0,
                autoHideEnabled = true,
                manualOverrideShow = false
            )
        )
        assertTrue(
            com.example.input.PhysicalControllerMonitor.shouldAutoHideTouchControls(
                connectedCount = 1,
                autoHideEnabled = true,
                manualOverrideShow = false
            )
        )
        assertFalse(
            com.example.input.PhysicalControllerMonitor.shouldAutoHideTouchControls(
                connectedCount = 1,
                autoHideEnabled = true,
                manualOverrideShow = true
            )
        )
        assertFalse(
            com.example.input.PhysicalControllerMonitor.shouldAutoHideTouchControls(
                connectedCount = 1,
                autoHideEnabled = false,
                manualOverrideShow = false
            )
        )

        val bootstrap = BetterGfnScriptEngine.buildBootstrapScript(
            config = WebStreamQualityConfig(antiAfkEnabled = true, antiAfkIntervalSec = 30),
            physicalConfig = com.example.model.PhysicalControllerConfig(
                autoHideTouchControls = true,
                preferPhysicalSlotZero = true,
                swapFaceButtonsAB = true,
                stickDeadzone = 0.15f
            )
        )
        assertTrue(bootstrap.contains("antiAfkEnabled: true"))
        assertTrue(bootstrap.contains("antiAfkIntervalMs: 30000"))
        assertTrue(bootstrap.contains("preferPhysicalSlotZero: true"))
        assertTrue(bootstrap.contains("swapFaceButtonsAB: true"))
        assertTrue(bootstrap.contains("window.__xenosAntiAfk"))
        assertTrue(bootstrap.contains("wrapPhysicalGamepad"))
    }

    @Test
    fun `pinned game model validates launch URLs and draggable aim buttons preserve settings`() {
        val validPinned = com.example.model.PinnedGame(
            title = "Apex Legends",
            profileId = "fps_profile",
            filterSlot = 2,
            regionPreset = GfnRegionPreset.US_WEST,
            customLaunchUrl = "  https://play.geforcenow.com/games?game-id=123  "
        )
        assertEquals("https://play.geforcenow.com/games?game-id=123", validPinned.normalizedLaunchUrl())

        val invalidPinned = validPinned.copy(customLaunchUrl = "javascript:alert(1)")
        assertEquals(null, invalidPinned.normalizedLaunchUrl())

        val blankPinned = validPinned.copy(customLaunchUrl = "   ")
        assertEquals(null, blankPinned.normalizedLaunchUrl())

        val fireBtn = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("mouse_left"))
        assertFalse(fireBtn.dragToAimEnabled)
        val dragAimBtn = fireBtn.copy(
            dragToAimEnabled = true,
            dragAimMode = com.example.model.TouchpadMode.CONTROLLER,
            dragAimSensitivity = 2.2f,
            dragAimInvertY = true
        )
        assertTrue(dragAimBtn.dragToAimEnabled)
        assertEquals(com.example.model.TouchpadMode.CONTROLLER, dragAimBtn.dragAimMode)
        assertEquals(2.2f, dragAimBtn.dragAimSensitivity, 0.001f)
        assertTrue(dragAimBtn.dragAimInvertY)
    }

    @Test
    fun `web player video style script renders all 18 freestyle filter modules including bloom painterly dof old film and special fx`() {
        val style = GameFilterStyle(
            slot = 1,
            name = "Full FX Test",
            sharpenEnabled = true,
            sharpenAmount = 0.65f,
            detailsEnabled = true,
            detailsBloom = 0.6f,
            painterlyEnabled = true,
            painterlyFilterRadius = 0.5f,
            specialFxEnabled = true,
            specialFxMode = com.example.model.SpecialFxMode.RETRO,
            specialFxIntensity = 0.75f,
            oldFilmEnabled = true,
            oldFilmStrength = 0.7f,
            oldFilmDirtStrength = 0.45f,
            dofEnabled = true,
            dofFocusDepth = 0.5f,
            dofBlurCurve = 0.45f,
            dofFarBlur = 0.6f,
            dofNearBlur = 0.5f,
            splitscreenEnabled = true,
            splitscreenPosition = 0.5f,
            letterboxEnabled = true,
            letterboxHeight = 0.12f,
            vignetteEnabled = true,
            vignetteIntensity = 0.5f
        )

        val script = BetterGfnScriptEngine.buildVideoStyleScript(
            style = style,
            stretchToFill = false,
            enableCssFilters = true
        )
        assertTrue("Expected SVG Bloom filter", script.contains("feGaussianBlur"))
        assertTrue("Expected SVG Painterly posterize table", script.contains("feComponentTransfer"))
        assertTrue("Expected Retro scanline overlay", script.contains("repeating-linear-gradient"))
        assertTrue("Expected FX overlay layer", script.contains("xenos-gfn-fx-layer"))
        assertTrue("Expected Depth of Field backdrop blur", script.contains("backdrop-filter:blur("))
        assertTrue("Expected Splitscreen filtered badge", script.contains("FILTERED"))
        assertTrue("Expected non-zero bloomStrength in config", script.contains("bloomStrength: 0.600"))
        assertTrue("Expected non-zero letterboxH in config", script.contains("letterboxH: 12.00"))
    }

    @Test
    fun `trackpad tap-to-click toggles default to enabled and round-trip through Moshi`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(com.example.model.VirtualControl::class.java)

        val touchpad = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("touchpad_mouse"))
        assertTrue(touchpad.touchpadTapToClickEnabled)
        assertTrue(touchpad.touchpadTwoFingerRightClickEnabled)

        val disabledBoth = touchpad.copy(
            touchpadTapToClickEnabled = false,
            touchpadTwoFingerRightClickEnabled = false,
            sensitivity = 5.5f
        )
        val restored = adapter.fromJson(adapter.toJson(disabledBoth))
        assertNotNull(restored)
        assertFalse(restored!!.touchpadTapToClickEnabled)
        assertFalse(restored.touchpadTwoFingerRightClickEnabled)
        assertEquals(5.5f, restored.sensitivity, 0.001f)
    }

    @Test
    fun `touchpad swipe planner scales high sensitivity and chains multi-segment turns without edge truncation`() {
        val low = com.example.input.TouchpadSwipePlanner.scaleTouchpadDelta(100f, 1.5f)
        val high = com.example.input.TouchpadSwipePlanner.scaleTouchpadDelta(100f, 5.5f)
        assertEquals(150f, low, 0.01f)
        assertEquals(550f, high, 0.01f)

        val zone = com.example.input.TouchpadSwipePlanner.PanZone(
            anchorX = 500f,
            anchorY = 400f,
            minX = 100f,
            maxX = 900f,
            minY = 100f,
            maxY = 700f
        )

        // Large 1800px high-sensitivity turn exceeds one 800px zone span: must split into chained in-bounds segments
        val segments = com.example.input.TouchpadSwipePlanner.planFlickSegments(zone, dxPx = 1800f, dyPx = -180f)
        assertTrue("Expected multiple chained segments for high-sensitivity 360° turn", segments.size >= 3)
        segments.forEach { seg ->
            assertTrue("Segment startX in bounds", seg.startX in zone.minX..zone.maxX)
            assertTrue("Segment endX in bounds", seg.endX in zone.minX..zone.maxX)
            assertTrue("Segment startY in bounds", seg.startY in zone.minY..zone.maxY)
            assertTrue("Segment endY in bounds", seg.endY in zone.minY..zone.maxY)
        }
        val totalDx = segments.sumOf { it.dx.toDouble() }.toFloat()
        val totalDy = segments.sumOf { it.dy.toDouble() }.toFloat()
        assertEquals("Full requested horizontal turn must be delivered", 1800f, totalDx, 2f)
        assertEquals("Full requested vertical turn must be delivered", -180f, totalDy, 2f)

        // Continuous panning hitting zone edge preserves overflow instead of dropping it
        val panStep = com.example.input.TouchpadSwipePlanner.planContinuousPanStep(
            zone = zone,
            cursorX = 820f,
            cursorY = 400f,
            dxPx = 260f,
            dyPx = 0f
        )
        assertTrue(panStep.hitEdge)
        assertEquals(900f, panStep.endX, 0.01f)
        assertEquals(180f, panStep.overflowDx, 0.01f)
        assertTrue("Re-anchor must jump toward opposite edge for maximum runway", panStep.nextAnchorX < zone.anchorX)

        // Web Play script chunks large mouse deltas so WebRTC never clamps high-sensitivity turns
        val bootstrap = BetterGfnScriptEngine.buildBootstrapScript(WebStreamQualityConfig())
        assertTrue(bootstrap.contains("emitLockedMoveStep"))
        assertTrue(bootstrap.contains("var maxStep = 42;"))
    }

    @Test
    fun `web play color filters use hardware CSS fast path without SVG readback while convolution filters enable SVG`() {
        val colorOnlyStyle = GameFilterStyle(
            slot = 1,
            name = "Competitive Vibrance",
            brightnessContrastEnabled = true,
            exposure = 0.25f,
            contrast = 0.30f,
            shadows = 0.20f,
            colorEnabled = true,
            colorVibrance = 0.55f,
            temperature = 0.15f,
            tintIntensity = 0.12f,
            nightModeEnabled = true,
            nightModeIntensity = 0.25f,
            moodEnabled = true,
            moodPreset = com.example.model.MoodFilterPreset.CYBER_NEON,
            moodIntensity = 0.35f,
            vignetteEnabled = true,
            vignetteIntensity = 0.30f
        )

        assertFalse(
            "Pure color/tone/mood/night/vignette filters must bypass heavy SVG filter FBOs",
            BetterGfnScriptEngine.requiresSvgFilterPipeline(colorOnlyStyle)
        )

        val fastScript = BetterGfnScriptEngine.buildVideoStyleScript(
            style = colorOnlyStyle,
            stretchToFill = false,
            enableCssFilters = true
        )
        assertTrue("Expected useSvg: false on hardware CSS fast path", fastScript.contains("useSvg: false"))
        assertFalse("Hardware CSS fast path must not apply SVG url(#xenos-gfn-video-filter)", fastScript.contains("url(#xenos-gfn-video-filter)"))
        assertTrue("Expected O(1) getElementsByTagName('video') lookup", fastScript.contains("getElementsByTagName('video')"))
        assertTrue("Expected per-video style signature cache to prevent DOM thrashing", fastScript.contains("__xenosStyleSig"))
        assertTrue("Expected debounced MutationObserver scheduling", fastScript.contains("scheduleApply()"))

        val sharpenStyle = colorOnlyStyle.copy(sharpenEnabled = true, sharpenAmount = 0.5f)
        assertTrue(
            "Sharpen convolution must enable SVG pipeline",
            BetterGfnScriptEngine.requiresSvgFilterPipeline(sharpenStyle)
        )
        val svgScript = BetterGfnScriptEngine.buildVideoStyleScript(
            style = sharpenStyle,
            stretchToFill = false,
            enableCssFilters = true
        )
        assertTrue("Expected useSvg: true when sharpen convolution is active", svgScript.contains("useSvg: true"))
        assertTrue("Expected tight objectBoundingBox filter bounds", svgScript.contains("x=\"0%\" y=\"0%\" width=\"100%\" height=\"100%\""))
    }

    @Test
    fun `overlay GPU shader gates neighbor OES taps and scales capture resolution to crisp 720p class`() {
        val colorOnlyStyle = GameFilterStyle(
            slot = 1,
            name = "Color Boost",
            colorEnabled = true,
            colorVibrance = 0.6f,
            brightnessContrastEnabled = true,
            contrast = 0.25f,
            nightModeEnabled = true,
            nightModeIntensity = 0.3f,
            moodEnabled = true,
            moodPreset = com.example.model.MoodFilterPreset.WARM_SUNSET,
            moodIntensity = 0.4f
        )
        assertFalse(
            "Pure color/tone filters must not sample 4 neighbor OES texels",
            com.example.filter.FreestyleGlTextureView.styleRequiresNeighborTaps(colorOnlyStyle)
        )
        assertTrue(
            "Sharpen requires 4-way neighbor texels",
            com.example.filter.FreestyleGlTextureView.styleRequiresNeighborTaps(
                colorOnlyStyle.copy(sharpenEnabled = true, sharpenAmount = 0.4f)
            )
        )
        assertTrue(
            "Painterly requires neighbor texels",
            com.example.filter.FreestyleGlTextureView.styleRequiresNeighborTaps(
                colorOnlyStyle.copy(painterlyEnabled = true)
            )
        )
        assertTrue(
            "GLSL fragment shader must declare uNeedsNeighbors fast-path gate",
            com.example.filter.FreestyleGlTextureView.FREESTYLE_FRAGMENT_BODY.contains("uniform float uNeedsNeighbors;")
        )

        val (capW, capH) = com.example.filter.FreestyleGlTextureView.computeGpuFilterCaptureSize(2400, 1080)
        assertEquals(1280, capW)
        assertEquals(576, capH)
        assertEquals(0, capW % 2)
        assertEquals(0, capH % 2)

        val (smallW, smallH) = com.example.filter.FreestyleGlTextureView.computeGpuFilterCaptureSize(1280, 720)
        assertEquals(1280, smallW)
        assertEquals(720, smallH)
    }

    @Test
    fun `web play virtual Xbox 360 gamepad uses standard XInput ID prototype hook and listener replay`() {
        val script = BetterGfnScriptEngine.buildBootstrapScript(
            config = WebStreamQualityConfig()
        )
        assertTrue(
            "Expected standard Chromium XInput gamepad ID",
            script.contains("Xbox 360 Controller (XInput STANDARD GAMEPAD) (Vendor: 045e Product: 028e)")
        )
        assertTrue(
            "Expected Navigator.prototype.getGamepads hook",
            script.contains("Navigator.prototype")
        )
        assertTrue(
            "Expected immutable fresh snapshotVirtualPad generator",
            script.contains("function snapshotVirtualPad")
        )
        assertTrue(
            "Expected gamepadconnected late-listener replay wrapper",
            script.contains("type === 'gamepadconnected' && listener")
        )
        assertTrue(
            "Expected dual-rumble vibrationActuator stub",
            script.contains("vibrationActuator")
        )
    }

    @Test
    fun `overlay mode routes left analog stick to WASD keys and releases cleanly`() {
        InputBridge.clearTelemetry()
        InputBridge.updateAnalogStick(
            axisPair = AxisPair.LEFT_STICK,
            sourceLabel = "L-STICK",
            rawX = 0.85f,
            rawY = -0.85f,
            deadzone = 0.10f,
            sensitivity = 1.0f,
            active = true
        )
        val pressedCodes = InputBridge.telemetry.value.filter { it.actionName == "KEY_DOWN" }.map { it.codeLabel }
        assertTrue("Expected W down from Left Stick up in Overlay mode", "W" in pressedCodes)
        assertTrue("Expected D down from Left Stick right in Overlay mode", "D" in pressedCodes)

        InputBridge.clearTelemetry()
        InputBridge.updateAnalogStick(
            axisPair = AxisPair.LEFT_STICK,
            sourceLabel = "L-STICK",
            rawX = 0f,
            rawY = 0f,
            deadzone = 0.10f,
            sensitivity = 1.0f,
            active = false
        )
        val releasedCodes = InputBridge.telemetry.value.filter { it.actionName == "KEY_UP" }.map { it.codeLabel }
        assertTrue("Expected W up on Left Stick release", "W" in releasedCodes)
        assertTrue("Expected D up on Left Stick release", "D" in releasedCodes)
    }

    @Test
    fun `blank button label emits empty badge and free-style widthScale heightScale compute dimensions`() {
        val space = CommandCatalog.findById("key_space")
        val blankCtrl = com.example.model.VirtualControl(
            id = "btn_blank_1",
            label = "",
            controlType = ControlType.BUTTON,
            shape = com.example.model.ControlShape.CIRCLE,
            xPercent = 0.5f,
            yPercent = 0.5f,
            sizeDp = 64f,
            widthScale = 1.5f,
            heightScale = 0.75f,
            binding = space
        )
        assertEquals(
            "Blank label on HOLD button must produce empty badge text (no dark pill)",
            "",
            com.example.ui.components.buildControlBadgeText(blankCtrl, "SPACE", isToggled = false)
        )
        val toggleDragBlank = blankCtrl.copy(
            behavior = com.example.model.TriggerBehavior.TOGGLE,
            dragToAimEnabled = true
        )
        assertEquals(
            "Toggle + Draggable button with blank label must not render TGL or AIM over custom images",
            "",
            com.example.ui.components.buildControlBadgeText(toggleDragBlank, "SPACE", isToggled = false)
        )
        assertEquals(
            "Active Toggle + Draggable button with blank label must not render ON or AIM over custom images",
            "",
            com.example.ui.components.buildControlBadgeText(toggleDragBlank, "SPACE", isToggled = true)
        )
        val labeledToggleDrag = toggleDragBlank.copy(label = "Crouch")
        assertEquals(
            "Labeled Toggle + Draggable button should only show key code without TGL or AIM",
            "SPACE",
            com.example.ui.components.buildControlBadgeText(labeledToggleDrag, "SPACE", isToggled = false)
        )
        val (wDp, hDp) = com.example.ui.components.computeControlDimensionsDp(blankCtrl)
        assertEquals(96f, wDp, 0.01f)
        assertEquals(48f, hDp, 0.01f)
    }

    @Test
    fun `active Button Theme auto-styles newly created buttons and CloudLayoutSyncRepository preserves new fields`() {
        val dbdTheme = com.example.model.ButtonThemePreset(
            id = "dbd_test_theme",
            name = "DBD Custom",
            gameTag = "Dead by Daylight",
            defaultStyle = com.example.model.ButtonStyleOverride(
                shape = com.example.model.ControlShape.HEX,
                showBackground = true,
                showStroke = true,
                strokeWidthDp = 3.2f,
                customBackgroundColorHex = 0xFF2B0B12L,
                customStrokeColorHex = 0xFFE53935L,
                blankLabel = false
            ),
            buttonStyles = mapOf(
                "key_space" to com.example.model.ButtonStyleOverride(
                    shape = com.example.model.ControlShape.CIRCLE,
                    showBackground = false,
                    showStroke = true,
                    strokeWidthDp = 2.8f,
                    customImageBase64 = "UklGRg==",
                    customImageScale = 1.35f,
                    customImageOpacity = 0.75f,
                    customStrokeBase64 = "UklGRh==",
                    blankLabel = true,
                    widthScale = 1.25f,
                    heightScale = 1.10f
                )
            )
        )

        val spaceBinding = CommandCatalog.findById("key_space")
        val styledSpace = LayoutStudioHelper.createControlFromBinding(spaceBinding, dbdTheme)
        assertEquals("", styledSpace.label)
        assertFalse(styledSpace.showBackground)
        assertTrue(styledSpace.showStroke)
        assertEquals("UklGRg==", styledSpace.customImageBase64)
        assertEquals("UklGRh==", styledSpace.customStrokeBase64)
        assertEquals(1.35f, styledSpace.customImageScale, 0.01f)
        assertEquals(0.75f, styledSpace.customImageOpacity, 0.01f)
        assertEquals(1.25f, styledSpace.widthScale, 0.01f)
        assertEquals(1.10f, styledSpace.heightScale, 0.01f)

        val keyE = CommandCatalog.findById("key_e")
        val styledE = LayoutStudioHelper.createControlFromBinding(keyE, dbdTheme)
        assertEquals(com.example.model.ControlShape.HEX, styledE.shape)
        assertEquals(0xFF2B0B12L, styledE.customBackgroundColorHex)
        assertEquals(0xFFE53935L, styledE.customStrokeColorHex)
        assertEquals(3.2f, styledE.strokeWidthDp, 0.01f)

        // Verify CloudLayoutSyncRepository round-trip of all new customization fields
        val mapped = CloudLayoutSyncRepository.controlToMap(styledSpace)
        val restored = CloudLayoutSyncRepository.mapToControl(mapped)
        assertNotNull(restored)
        assertEquals("", restored!!.label)
        assertFalse(restored.showBackground)
        assertTrue(restored.showStroke)
        assertEquals(1.35f, restored.customImageScale, 0.01f)
        assertEquals(0.75f, restored.customImageOpacity, 0.01f)
        assertEquals(1.25f, restored.widthScale, 0.01f)
        assertEquals(1.10f, restored.heightScale, 0.01f)
        assertEquals("UklGRh==", restored.customStrokeBase64)
    }

    @Test
    fun `admin management system restricts primary admin strictly to november112561 gmail and models cosmetics and roles`() {
        assertTrue(com.example.model.AdminConfig.isPrimaryAdminEmail("november112561@gmail.com"))
        assertTrue(com.example.model.AdminConfig.isPrimaryAdminEmail("  NOVEMBER112561@GMAIL.COM "))
        assertFalse(com.example.model.AdminConfig.isPrimaryAdminEmail("other@gmail.com"))
        assertFalse(com.example.model.AdminConfig.isPrimaryAdminEmail("november112561@gmail.com.evil.com"))
        assertFalse(com.example.model.AdminConfig.isPrimaryAdminEmail(null))
        assertFalse(com.example.model.AdminConfig.isPrimaryAdminEmail(""))

        val adminUser = com.example.cloud.CloudUserInfo(
            uid = "u_admin",
            displayName = "Admin",
            email = "november112561@gmail.com",
            photoUrl = null
        )
        val regularUser = com.example.cloud.CloudUserInfo(
            uid = "u_player",
            displayName = "Player",
            email = "player@gmail.com",
            photoUrl = null
        )
        assertTrue(adminUser.isPrimaryAdmin())
        assertFalse(regularUser.isPrimaryAdmin())

        assertEquals(com.example.model.CosmeticItemType.FRAME, com.example.model.CosmeticItemType.fromWire("FRAME"))
        assertEquals(com.example.model.CosmeticItemType.NAME_TAG, com.example.model.CosmeticItemType.fromWire("NAME_TAG"))
        assertEquals(com.example.model.CosmeticItemType.VERIFICATION_ICON, com.example.model.CosmeticItemType.fromWire("VERIFICATION_ICON"))
        assertEquals(com.example.model.ItemAvailability.FREE_SHOP, com.example.model.ItemAvailability.fromWire("FREE_SHOP"))
        assertEquals(com.example.model.ItemAvailability.EXCLUSIVE, com.example.model.ItemAvailability.fromWire("EXCLUSIVE"))
        assertEquals(com.example.model.ItemAvailability.EXCLUSIVE, com.example.model.ItemAvailability.fromWire("UNKNOWN"))

        val profileWithBadges = com.example.model.CommunityUserProfile(
            uid = "u_1",
            username = "LoopMaster",
            adminRole = true,
            verifiedRole = true,
            equippedFrameId = "item_frame_1",
            equippedNameTagId = "item_tag_1",
            equippedVerificationIconId = "item_icon_1"
        )
        assertTrue(profileWithBadges.adminRole)
        assertTrue(profileWithBadges.verifiedRole)
        assertEquals("item_frame_1", profileWithBadges.equippedFrameId)
        assertEquals("item_tag_1", profileWithBadges.equippedNameTagId)
        assertEquals("item_icon_1", profileWithBadges.equippedVerificationIconId)
    }

    @Test
    fun `only Steam Deck Epic Games and Xbox platform themes expose live GeForce NOW storefronts`() {
        assertTrue(com.example.model.AppPlatformTheme.STEAM_DECK.hasLiveGfnStore)
        assertTrue(com.example.model.AppPlatformTheme.EPIC_GAMES.hasLiveGfnStore)
        assertTrue(com.example.model.AppPlatformTheme.XBOX.hasLiveGfnStore)

        assertFalse(com.example.model.AppPlatformTheme.NINTENDO_SWITCH.hasLiveGfnStore)
        assertFalse(com.example.model.AppPlatformTheme.PLAYSTATION.hasLiveGfnStore)
        assertFalse(com.example.model.AppPlatformTheme.XENOS_DEFAULT.hasLiveGfnStore)

        assertEquals("https://store.steampowered.com/", com.example.model.AppPlatformTheme.STEAM_DECK.storeHomeUrl)
        assertEquals("https://store.epicgames.com/", com.example.model.AppPlatformTheme.EPIC_GAMES.storeHomeUrl)
        assertEquals("https://www.xbox.com/en-US/games/all-games", com.example.model.AppPlatformTheme.XBOX.storeHomeUrl)
        assertEquals(null, com.example.model.AppPlatformTheme.NINTENDO_SWITCH.storeHomeUrl)
        assertEquals(null, com.example.model.AppPlatformTheme.PLAYSTATION.storeHomeUrl)
        assertEquals(null, com.example.model.AppPlatformTheme.XENOS_DEFAULT.storeHomeUrl)
    }

    @Test
    fun `buttons stay clean without feature or mode labels stamped onto them`() {
        val rmb = CommandCatalog.findById("mouse_right")
        val lmb = CommandCatalog.findById("mouse_left")

        val holdAimFireCtrl = LayoutStudioHelper.createControlFromBinding(rmb).copy(
            label = "RMB",
            behavior = com.example.model.TriggerBehavior.HOLD_AIM_RELEASE_FIRE,
            releaseBinding = lmb,
            dragToAimEnabled = true
        )
        assertEquals(
            "Hold-to-Aim/Release-to-Fire must not stamp mode or release badge onto button",
            "",
            com.example.ui.components.buildControlBadgeText(holdAimFireCtrl, "RMB", false)
        )

        val turboCtrl = LayoutStudioHelper.createControlFromBinding(lmb).copy(
            label = "LMB",
            behavior = com.example.model.TriggerBehavior.TURBO,
            turboRateHz = 12
        )
        assertEquals(
            "Turbo must not stamp Hz badge onto button",
            "",
            com.example.ui.components.buildControlBadgeText(turboCtrl, "LMB", false)
        )

        val customLabeledCtrl = LayoutStudioHelper.createControlFromBinding(rmb).copy(
            label = "Scope",
            behavior = com.example.model.TriggerBehavior.HOLD_AIM_RELEASE_FIRE,
            releaseBinding = lmb
        )
        assertEquals(
            "Custom label should only show clean keycode without feature tags",
            "RMB",
            com.example.ui.components.buildControlBadgeText(customLabeledCtrl, "RMB", false)
        )

        val cancelCtrl = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("extra_cancel_aim"))
        val layerSwitchCtrl = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("extra_layer_toggle"))
        val invisiblePadCtrl = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("extra_invisible_touchpad"))
        assertEquals("", cancelCtrl.label)
        assertEquals("", com.example.ui.components.buildControlBadgeText(cancelCtrl, "CANCEL", false))
        assertEquals("", com.example.ui.components.buildControlBadgeText(layerSwitchCtrl, "LAYER", false))
        assertEquals("", com.example.ui.components.buildControlBadgeText(invisiblePadCtrl, "INV PAD", false))
    }

    @Test
    fun `extra category invisible touchpad layers ordering toggle swap and cancel aim work cleanly`() {
        val extraIds = CommandCatalog.extraCommands.map { it.id }.toSet()
        assertEquals(
            setOf(
                "extra_invisible_touchpad",
                "extra_cancel_aim",
                "extra_layer_toggle",
                "extra_radial_wheel",
                "extra_screen_mirror"
            ),
            extraIds
        )
        assertTrue(CommandCatalog.extraCommands.all { it.domain == com.example.model.BindingDomain.EXTRA })

        val combatLayer = com.example.model.LayoutLayer(
            id = "layer_combat",
            name = "Combat",
            zOrder = 1,
            defaultVisible = true
        )
        val buildLayer = com.example.model.LayoutLayer(
            id = "layer_build",
            name = "Build",
            zOrder = 2,
            defaultVisible = false
        )
        val bgLayer = com.example.model.LayoutLayer(
            id = com.example.model.LAYER_ID_BG_TOUCHPAD,
            name = "Touchpad Background",
            zOrder = -1000,
            defaultVisible = true
        )

        val invPad = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("extra_invisible_touchpad")
        )
        assertEquals(ControlType.INVISIBLE_TOUCHPAD, invPad.controlType)
        assertEquals(com.example.model.LAYER_ID_BG_TOUCHPAD, invPad.layerId)

        val combatBtn = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("mouse_right"),
            targetLayerId = combatLayer.id
        )
        val buildBtn = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("key_q"),
            targetLayerId = buildLayer.id
        )
        val layerSwitch = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("extra_layer_toggle"),
            targetLayerId = combatLayer.id,
            defaultToggleTargetLayerId = buildLayer.id
        ).copy(
            layerToggleTargetId = buildLayer.id,
            layerToggleFallbackId = combatLayer.id,
            keepSwitchVisible = true
        )
        val cancelBtn = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("extra_cancel_aim"),
            targetLayerId = combatLayer.id
        )

        val profile = ControllerProfile(
            id = "prof_layers_test",
            name = "Layered Shooter",
            gameTitle = "Arena",
            genre = GameGenre.FPS,
            controls = listOf(buildBtn, combatBtn, layerSwitch, cancelBtn, invPad),
            layers = listOf(buildLayer, combatLayer, bgLayer)
        )

        // Invisible touchpad must always render FIRST (bottom-most Z-order)
        val allSorted = profile.sortedControlsForRendering()
        assertEquals(invPad.id, allSorted.first().id)
        assertEquals(buildBtn.id, allSorted.last().id)

        // Live layer initialization & swap toggle
        InputBridge.initProfileLayers(profile)
        val initialVisible = InputBridge.visibleLayerIds.value
        assertTrue(combatLayer.id in initialVisible)
        assertFalse(buildLayer.id in initialVisible)
        assertTrue(com.example.model.LAYER_ID_BG_TOUCHPAD in initialVisible)

        val liveInitialControls = profile.sortedControlsForRendering(visibleLayerIds = initialVisible)
        assertTrue(liveInitialControls.any { it.id == combatBtn.id })
        assertFalse(liveInitialControls.any { it.id == buildBtn.id })

        // Pressing Layer Switch enables Build layer and disables fallback Combat layer (while keeping switch reachable)
        InputBridge.toggleLayer(
            targetLayerId = buildLayer.id,
            fallbackLayerId = combatLayer.id,
            profile = profile
        )
        val afterToggle1 = InputBridge.visibleLayerIds.value
        assertTrue(buildLayer.id in afterToggle1)
        assertFalse(combatLayer.id in afterToggle1)

        val liveSwappedControls = profile.sortedControlsForRendering(visibleLayerIds = afterToggle1)
        assertTrue(liveSwappedControls.any { it.id == buildBtn.id })
        assertFalse(liveSwappedControls.any { it.id == combatBtn.id })
        assertTrue("Layer switch stays reachable when keepSwitchVisible=true", liveSwappedControls.any { it.id == layerSwitch.id })

        // Pressing Layer Switch again disables Build and re-enables fallback Combat layer
        InputBridge.toggleLayer(
            targetLayerId = buildLayer.id,
            fallbackLayerId = combatLayer.id,
            profile = profile
        )
        val afterToggle2 = InputBridge.visibleLayerIds.value
        assertFalse(buildLayer.id in afterToggle2)
        assertTrue(combatLayer.id in afterToggle2)

        // Cancel Aim releases held RMB cleanly and suppresses release-to-fire
        val rmbBinding = CommandCatalog.findById("mouse_right")
        InputBridge.pressControl("aim_fire_1", "RMB", rmbBinding)
        InputBridge.beginAimHold("aim_fire_1", "RMB", rmbBinding)
        assertTrue(InputBridge.isAimHoldActive.value)
        assertTrue("aim_fire_1" in InputBridge.pressedControlIds.value)

        InputBridge.cancelActiveAimHolds()
        assertFalse(InputBridge.isAimHoldActive.value)
        assertFalse("aim_fire_1" in InputBridge.pressedControlIds.value)
        assertTrue(InputBridge.consumeCancelledAimHold("aim_fire_1"))
        assertFalse(InputBridge.consumeCancelledAimHold("aim_fire_1"))

        // Firestore payload keeps exact 11 top-level keys and round-trips layers & Extra controls
        val payload = CloudLayoutSyncRepository.toCreatePayload("uid_layer_test", profile)
        val expectedKeys = setOf(
            "userId", "name", "gameTitle", "genre", "globalOpacity", "gridSnap",
            "active", "controls", "clientUpdatedAt", "createdAt", "updatedAt"
        )
        assertEquals(expectedKeys, payload.keys)

        val restored = CloudLayoutSyncRepository.fromFirestoreDocumentMap("prof_layers_test", payload)
        assertNotNull(restored)
        assertTrue(restored!!.layers.any { it.id == com.example.model.LAYER_ID_BG_TOUCHPAD && it.zOrder == -1000 })
        assertTrue(restored.layers.any { it.id == buildLayer.id && it.name == "Build" && !it.defaultVisible })
        val restoredSwitch = restored.controls.firstOrNull { it.controlType == ControlType.LAYER_TOGGLE }
        assertNotNull(restoredSwitch)
        assertEquals(buildLayer.id, restoredSwitch!!.layerToggleTargetId)
        assertEquals(combatLayer.id, restoredSwitch.layerToggleFallbackId)
        assertTrue(restoredSwitch.keepSwitchVisible)
        val restoredInvPad = restored.controls.firstOrNull { it.controlType == ControlType.INVISIBLE_TOUCHPAD }
        assertNotNull(restoredInvPad)
        assertEquals(com.example.model.LAYER_ID_BG_TOUCHPAD, restoredInvPad!!.layerId)

        InputBridge.releaseAll()
    }

    @Test
    fun `profile repository persists custom layer names defaultVisible editorHidden and locks`() {
        val store = linkedMapOf<String, com.example.data.ProfileEntity>()
        val fakeDao = object : com.example.data.ProfileDao {
            override fun observeAllProfiles(): kotlinx.coroutines.flow.Flow<List<com.example.data.ProfileEntity>> =
                kotlinx.coroutines.flow.flowOf(store.values.toList())
            override fun observeActiveProfile(): kotlinx.coroutines.flow.Flow<com.example.data.ProfileEntity?> =
                kotlinx.coroutines.flow.flowOf(store.values.firstOrNull { it.isActive })
            override suspend fun getProfileById(id: String): com.example.data.ProfileEntity? = store[id]
            override suspend fun countProfiles(): Int = store.size
            override suspend fun insertProfile(profile: com.example.data.ProfileEntity) {
                store[profile.id] = profile
            }
            override suspend fun insertAll(profiles: List<com.example.data.ProfileEntity>) {
                profiles.forEach { store[it.id] = it }
            }
            override suspend fun clearActiveFlags() {
                store.keys.forEach { k -> store[k] = store[k]!!.copy(isActive = false) }
            }
            override suspend fun markActive(id: String, timestamp: Long) {
                store[id]?.let { store[id] = it.copy(isActive = true, updatedAt = timestamp) }
            }
            override suspend fun deleteProfile(id: String) {
                store.remove(id)
            }
        }

        val repo = ProfileRepository(fakeDao)
        val mainLayer = com.example.model.LayoutLayer(
            id = com.example.model.LAYER_ID_MAIN,
            name = "Survivor HUD",
            zOrder = 0,
            defaultVisible = true,
            isLocked = false,
            editorHidden = false
        )
        val hiddenLayer = com.example.model.LayoutLayer(
            id = "layer_killer_power",
            name = "Killer Power",
            zOrder = 1,
            defaultVisible = false,
            isLocked = true,
            editorHidden = true
        )
        val original = ControllerProfile(
            id = "prof_dbd_layers",
            name = "DBD Custom",
            gameTitle = "Dead by Daylight",
            genre = GameGenre.ACTION_RPG,
            controls = listOf(
                LayoutStudioHelper.createControlFromBinding(
                    binding = CommandCatalog.findById("key_space"),
                    targetLayerId = mainLayer.id
                ),
                LayoutStudioHelper.createControlFromBinding(
                    binding = CommandCatalog.findById("key_e"),
                    targetLayerId = hiddenLayer.id
                )
            ),
            layers = listOf(mainLayer, hiddenLayer),
            isActive = true
        )

        kotlinx.coroutines.runBlocking {
            repo.saveProfile(original)
            val reloaded = repo.getProfile("prof_dbd_layers")
            assertNotNull(reloaded)
            val layers = reloaded!!.resolvedLayers()
            val reloadedMain = layers.firstOrNull { it.id == com.example.model.LAYER_ID_MAIN }
            val reloadedHidden = layers.firstOrNull { it.id == "layer_killer_power" }
            assertNotNull(reloadedMain)
            assertNotNull(reloadedHidden)
            assertEquals("Survivor HUD", reloadedMain!!.name)
            assertEquals("Killer Power", reloadedHidden!!.name)
            assertFalse("Start visibility OFF must persist", reloadedHidden.defaultVisible)
            assertTrue("Studio hidden state must persist", reloadedHidden.editorHidden)
            assertTrue("Locked state must persist", reloadedHidden.isLocked)
        }
    }

    @Test
    fun `keyboard 360 analog stick achieves accurate multi-direction steering with pure keyboard events only`() {
        val binding = CommandCatalog.findById("analog_wasd_360")
        assertEquals(AxisPair.WASD_ANALOG, binding.axisPair)
        assertEquals(com.example.model.BindingDomain.KEYBOARD, binding.domain)
        assertEquals(ControlType.ANALOG_STICK, LayoutStudioHelper.controlTypeForBinding(binding))

        // Verify continuous angular accuracy across >8 directions (including 15, 22.5, 30, 67.5, 112.5, 202.5 deg)
        val testAnglesDeg = listOf(0.0, 15.0, 22.5, 30.0, 45.0, 67.5, 90.0, 112.5, 202.5, 337.5)
        val invSqrt2 = 1.0 / kotlin.math.sqrt(2.0)

        testAnglesDeg.forEach { targetDeg ->
            val rad = Math.toRadians(targetDeg)
            val rawX = kotlin.math.sin(rad).toFloat()
            val rawY = (-kotlin.math.cos(rad)).toFloat()
            val duty = com.example.input.KeyboardAnalogModulator.computeDuty(
                rawX = rawX,
                rawY = rawY,
                deadzone = 0.12f,
                sensitivity = 1.0f,
                active = true
            )
            val stepper = com.example.input.KeyboardAnalogModulator.Stepper()
            var avgVx = 0.0
            var avgVy = 0.0
            val ticks = 200
            repeat(ticks) {
                val keys = stepper.step(duty)
                val ix = (if (KeyEvent.KEYCODE_D in keys) 1.0 else 0.0) - (if (KeyEvent.KEYCODE_A in keys) 1.0 else 0.0)
                val iy = (if (KeyEvent.KEYCODE_W in keys) 1.0 else 0.0) - (if (KeyEvent.KEYCODE_S in keys) 1.0 else 0.0)
                if (ix != 0.0 && iy != 0.0) {
                    avgVx += ix * invSqrt2
                    avgVy += iy * invSqrt2
                } else {
                    avgVx += ix
                    avgVy += iy
                }
            }
            val actualDeg = ((Math.toDegrees(kotlin.math.atan2(avgVx, avgVy)) + 360.0) % 360.0)
            val rawDiff = kotlin.math.abs(actualDeg - targetDeg)
            val angularError = kotlin.math.min(rawDiff, 360.0 - rawDiff)
            assertTrue(
                "Expected steering angle $targetDeg° within 2.5°, got $actualDeg° (error=$angularError°)",
                angularError <= 2.5
            )
        }

        // Verify InputBridge dispatches ONLY pure keyboard keys (ZERO gamepad/analog stick events)
        var analogCalls = 0
        var gamepadCalls = 0
        val keyboardKeysSeen = mutableListOf<Pair<Int, Boolean>>()
        val fakeSink = object : InputBridge.WebInputSink {
            override fun onGamepadButton(androidKeyCode: Int, isDown: Boolean) { gamepadCalls++ }
            override fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean) {
                keyboardKeysSeen += androidKeyCode to isDown
            }
            override fun onMouseButton(button: Int, isDown: Boolean) {}
            override fun onMouseScroll(scrollUp: Boolean) {}
            override fun onMouseMove(dxPx: Float, dyPx: Float) {}
            override fun onAnalogStick(isLeft: Boolean, x: Float, y: Float) { analogCalls++ }
        }
        InputBridge.attachWebInputSink(fakeSink)
        try {
            InputBridge.updateAnalogStick(
                axisPair = AxisPair.WASD_ANALOG,
                sourceLabel = "WASD 360°",
                rawX = 0.383f, // 22.5 degrees right of forward
                rawY = -0.924f,
                deadzone = 0.12f,
                sensitivity = 1.0f,
                active = true
            )
            Thread.sleep(90L)
            InputBridge.updateAnalogStick(
                axisPair = AxisPair.WASD_ANALOG,
                sourceLabel = "WASD 360°",
                rawX = 0f,
                rawY = 0f,
                deadzone = 0.12f,
                sensitivity = 1.0f,
                active = false
            )
            assertEquals("Must NEVER emit gamepad analog stick events", 0, analogCalls)
            assertEquals("Must NEVER emit gamepad button events", 0, gamepadCalls)
            assertTrue("Must emit Keyboard W key down", keyboardKeysSeen.any { it.first == KeyEvent.KEYCODE_W && it.second })
            assertTrue("Must emit Keyboard D key down for 22.5° angle", keyboardKeysSeen.any { it.first == KeyEvent.KEYCODE_D && it.second })
            assertTrue("Must release W key on center", keyboardKeysSeen.last { it.first == KeyEvent.KEYCODE_W }.second.not())
        } finally {
            InputBridge.attachWebInputSink(null)
            InputBridge.releaseAll()
        }
    }

    @Test
    fun `button mirror freehand normalization custom hitbox math and cloud sync round trip work`() {
        // 1. Standalone Mirror Display creation from catalog
        val mirrorBinding = CommandCatalog.findById("extra_screen_mirror")
        val mirrorCtrl = LayoutStudioHelper.createControlFromBinding(mirrorBinding)
        assertEquals(ControlType.SCREEN_MIRROR, mirrorCtrl.controlType)
        assertNotNull(mirrorCtrl.mirrorConfig)
        assertTrue(mirrorCtrl.mirrorConfig!!.enabled)

        // 2. Freehand pencil stroke normalization computes tight bounds & local [0..1] vertices
        val rawStroke = listOf(
            com.example.model.NormalizedPoint(0.20f, 0.30f),
            com.example.model.NormalizedPoint(0.40f, 0.30f),
            com.example.model.NormalizedPoint(0.40f, 0.50f),
            com.example.model.NormalizedPoint(0.20f, 0.50f)
        )
        val normalized = com.example.capture.ScreenMirrorBridge.normalizeFreehandStroke(rawStroke)
        assertNotNull(normalized)
        val (bbox, localPts) = normalized!!
        assertEquals(0.20f, bbox.left, 0.001f)
        assertEquals(0.30f, bbox.top, 0.001f)
        assertEquals(0.20f, bbox.width, 0.001f)
        assertEquals(0.20f, bbox.height, 0.001f)
        assertTrue(localPts.size >= 3)
        assertTrue(localPts.all { it.x in 0f..1f && it.y in 0f..1f })

        // 3. Custom Hitbox union layout preserves visual screen position when hitbox expands & shifts
        val expandedHitbox = com.example.model.CustomHitboxConfig(
            enabled = true,
            widthScale = 2.0f,
            heightScale = 1.5f,
            offsetXDp = 20f,
            offsetYDp = -10f,
            shape = com.example.model.HitboxShape.CIRCLE
        )
        val layout = com.example.capture.ScreenMirrorBridge.computeHitboxUnionLayout(
            visualWidthPx = 100f,
            visualHeightPx = 100f,
            hitbox = expandedHitbox,
            density = 2f
        )
        assertTrue(layout.isCustomActive)
        // Visual offset in union + unionShiftFromVisualLeftPx MUST sum to 0 (visual stays pixel-locked!)
        assertEquals(0f, layout.visualLeftInUnionPx + layout.unionShiftFromVisualLeftPx, 0.01f)
        assertEquals(0f, layout.visualTopInUnionPx + layout.unionShiftFromVisualTopPx, 0.01f)
        assertEquals(200f, layout.hitboxWidthPx, 0.01f)
        assertEquals(150f, layout.hitboxHeightPx, 0.01f)

        // 4. Hitbox hit-test: center accepted, corner outside ellipse rejected for CIRCLE, accepted for RECTANGLE
        assertTrue(
            com.example.capture.ScreenMirrorBridge.isPointInsideHitbox(
                localX = 50f,
                localY = 50f,
                hitboxWidthPx = 100f,
                hitboxHeightPx = 100f,
                hitboxShape = com.example.model.HitboxShape.CIRCLE,
                visualShape = com.example.model.ControlShape.KEYCAP
            )
        )
        assertFalse(
            com.example.capture.ScreenMirrorBridge.isPointInsideHitbox(
                localX = 2f,
                localY = 2f,
                hitboxWidthPx = 100f,
                hitboxHeightPx = 100f,
                hitboxShape = com.example.model.HitboxShape.CIRCLE,
                visualShape = com.example.model.ControlShape.KEYCAP
            )
        )
        assertTrue(
            com.example.capture.ScreenMirrorBridge.isPointInsideHitbox(
                localX = 2f,
                localY = 2f,
                hitboxWidthPx = 100f,
                hitboxHeightPx = 100f,
                hitboxShape = com.example.model.HitboxShape.RECTANGLE,
                visualShape = com.example.model.ControlShape.CIRCLE
            )
        )

        // 5. Cloud Firestore serialization round-trip preserves mirrorConfig (including freehandPoints & display area) + hitboxConfig
        val mirroredBtn = LayoutStudioHelper.createControlFromBinding(CommandCatalog.findById("key_f")).copy(
            mirrorConfig = com.example.model.ButtonMirrorConfig(
                enabled = true,
                sourceLeft = bbox.left,
                sourceTop = bbox.top,
                sourceWidth = bbox.width,
                sourceHeight = bbox.height,
                selectionShape = com.example.model.MirrorSelectionShape.FREEHAND_POLYGON,
                freehandPoints = localPts,
                displayLeft = 0.1f,
                displayTop = 0.15f,
                displayWidth = 0.8f,
                displayHeight = 0.7f,
                contentZoom = 1.4f,
                mirrorOpacity = 0.9f,
                hideUnderlyingVisuals = true
            ),
            hitboxConfig = expandedHitbox
        )
        val profile = ControllerProfile(
            id = "prof_mirror_hitbox",
            name = "Mirror & Hitbox Test",
            gameTitle = "Arena",
            genre = GameGenre.FPS,
            controls = listOf(mirrorCtrl, mirroredBtn)
        )
        val payload = CloudLayoutSyncRepository.toCreatePayload("uid_mirror", profile)
        val restored = CloudLayoutSyncRepository.fromFirestoreDocumentMap("prof_mirror_hitbox", payload)
        assertNotNull(restored)
        val restoredBtn = restored!!.controls.first { it.id == mirroredBtn.id }
        val restoredMirror = restoredBtn.mirrorConfig
        assertNotNull(restoredMirror)
        assertEquals(com.example.model.MirrorSelectionShape.FREEHAND_POLYGON, restoredMirror!!.selectionShape)
        assertEquals(localPts.size, restoredMirror.freehandPoints.size)
        assertEquals(0.8f, restoredMirror.displayWidth, 0.001f)
        assertEquals(1.4f, restoredMirror.contentZoom, 0.001f)
        assertTrue(restoredMirror.hideUnderlyingVisuals)
        val restoredHitbox = restoredBtn.hitboxConfig
        assertNotNull(restoredHitbox)
        assertTrue(restoredHitbox!!.enabled)
        assertEquals(2.0f, restoredHitbox.widthScale, 0.001f)
        assertEquals(20f, restoredHitbox.offsetXDp, 0.001f)
        assertEquals(com.example.model.HitboxShape.CIRCLE, restoredHitbox.shape)

        // 6. Configurable Mirror FPS updates frame interval cleanly and clamps bounds
        com.example.capture.ScreenMirrorBridge.setTargetFps(10)
        assertEquals(10, com.example.capture.ScreenMirrorBridge.targetFps.value)
        assertEquals(100L, com.example.capture.ScreenMirrorBridge.frameIntervalMs())
        com.example.capture.ScreenMirrorBridge.setTargetFps(60)
        assertEquals(60, com.example.capture.ScreenMirrorBridge.targetFps.value)
        assertEquals(16L, com.example.capture.ScreenMirrorBridge.frameIntervalMs())
        com.example.capture.ScreenMirrorBridge.setTargetFps(999)
        assertEquals(60, com.example.capture.ScreenMirrorBridge.targetFps.value)
        com.example.capture.ScreenMirrorBridge.setTargetFps(30)
    }

    @Test
    fun `toggle button with disableOnOtherToggle turns off when another toggle activates and syncs`() {
        InputBridge.releaseAll()
        val events = mutableListOf<Pair<Int, Boolean>>()
        val fakeSink = object : InputBridge.WebInputSink {
            override fun onGamepadButton(androidKeyCode: Int, isDown: Boolean) {}
            override fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean) {
                events += androidKeyCode to isDown
            }
            override fun onMouseButton(button: Int, isDown: Boolean) {}
            override fun onMouseScroll(scrollUp: Boolean) {}
            override fun onMouseMove(dxPx: Float, dyPx: Float) {}
            override fun onAnalogStick(isLeft: Boolean, x: Float, y: Float) {}
        }
        InputBridge.attachWebInputSink(fakeSink)
        try {
            val bindA = CommandCatalog.findById("key_c")
            val bindB = CommandCatalog.findById("key_shift")
            val bindC = CommandCatalog.findById("key_e")

            // Toggle C ON (disableOnOtherToggle = false) & Toggle A ON (disableOnOtherToggle = true)
            assertTrue(InputBridge.toggleControl("btn_c", "C", bindC, disableOnOtherToggle = false))
            assertTrue(InputBridge.toggleControl("btn_a", "A", bindA, disableOnOtherToggle = true))
            assertTrue("btn_c" in InputBridge.toggledControlIds.value)
            assertTrue("btn_a" in InputBridge.toggledControlIds.value)

            events.clear()

            // Toggle B ON -> A must automatically turn OFF (key UP before B's key DOWN), C must stay ON
            assertTrue(InputBridge.toggleControl("btn_b", "B", bindB, disableOnOtherToggle = true))
            assertFalse("Button A should auto-disable when B activates", "btn_a" in InputBridge.toggledControlIds.value)
            assertFalse("Button A should no longer be pressed", "btn_a" in InputBridge.pressedControlIds.value)
            assertTrue("Button B should now be active", "btn_b" in InputBridge.toggledControlIds.value)
            assertTrue("Button C (option disabled) should remain active", "btn_c" in InputBridge.toggledControlIds.value)

            val idxAUp = events.indexOfFirst { it.first == bindA.primaryKeyCode && !it.second }
            val idxBDown = events.indexOfFirst { it.first == bindB.primaryKeyCode && it.second }
            assertTrue("Button A release event must fire", idxAUp >= 0)
            assertTrue("Button B press event must fire after A release", idxBDown > idxAUp)

            // Toggling B OFF must NOT affect C
            assertFalse(InputBridge.toggleControl("btn_b", "B", bindB, disableOnOtherToggle = true))
            assertFalse("btn_b" in InputBridge.toggledControlIds.value)
            assertTrue("btn_c" in InputBridge.toggledControlIds.value)

            // Cloud Firestore round-trip preserves disableOnOtherToggle
            val ctrlA = LayoutStudioHelper.createControlFromBinding(bindA).copy(
                behavior = com.example.model.TriggerBehavior.TOGGLE,
                disableOnOtherToggle = true
            )
            val profile = ControllerProfile(
                id = "prof_exclusive_toggle",
                name = "Toggle Test",
                gameTitle = "Shooter",
                genre = GameGenre.FPS,
                controls = listOf(ctrlA)
            )
            val payload = CloudLayoutSyncRepository.toCreatePayload("uid_toggle", profile)
            val restored = CloudLayoutSyncRepository.fromFirestoreDocumentMap("prof_exclusive_toggle", payload)
            assertNotNull(restored)
            assertTrue(restored!!.controls.first().disableOnOtherToggle)
        } finally {
            InputBridge.attachWebInputSink(null)
            InputBridge.releaseAll()
        }
    }

    @Test
    fun `workshop layout update payload only touches Firestore rule allowed fields and enforces limits`() {
        val allowedOwnerUpdateKeys = setOf(
            "name", "gameTitle", "genre", "description", "globalOpacity",
            "gridSnap", "controls", "published", "authorName",
            "authorAvatarBase64", "updatedAt"
        )
        val bindA = CommandCatalog.findById("pad_a")
        val oversizedControls = (1..45).map { idx ->
            LayoutStudioHelper.createControlFromBinding(bindA).copy(id = "c_$idx", label = "B$idx")
        }
        val profile = ControllerProfile(
            id = "prof_ws_update",
            name = "Ignored Profile Name",
            gameTitle = "Ignored Game",
            genre = GameGenre.FPS,
            controls = oversizedControls,
            globalOpacity = 0.05f, // below rule minimum 0.2f -> should clamp
            gridSnap = false
        )

        val payload = com.example.cloud.LayoutWorkshopRepository.buildUpdatePayload(
            name = "A".repeat(120),
            gameTitle = "G".repeat(150),
            genre = GameGenre.ACTION_RPG,
            description = "D".repeat(500),
            sourceProfile = profile,
            authorName = "Creator".repeat(20),
            authorAvatarBase64 = null
        )

        // All keys must be strictly within Firestore owner update allowed list
        assertTrue(
            "Unexpected keys in update payload: ${payload.keys - allowedOwnerUpdateKeys}",
            allowedOwnerUpdateKeys.containsAll(payload.keys)
        )
        // Immutable / counter keys must NEVER be included
        assertFalse("ownerId" in payload)
        assertFalse("createdAt" in payload)
        assertFalse("likesCount" in payload)
        assertFalse("downloadsCount" in payload)
        assertFalse("authorAvatarBase64" in payload) // omitted when null

        // Field constraints from isValidWorkshopLayout
        assertEquals(80, (payload["name"] as String).length)
        assertEquals(100, (payload["gameTitle"] as String).length)
        assertEquals(400, (payload["description"] as String).length)
        assertEquals(80, (payload["authorName"] as String).length)
        assertEquals(GameGenre.ACTION_RPG.name, payload["genre"])
        assertEquals(0.2, payload["globalOpacity"] as Double, 0.001)
        assertEquals(false, payload["gridSnap"])
        assertEquals(40, (payload["controls"] as List<*>).size)
        assertTrue("updatedAt" in payload)

        // Valid avatar is included; oversized avatar (> 70_000 chars) is safely omitted
        val withAvatar = com.example.cloud.LayoutWorkshopRepository.buildUpdatePayload(
            name = "Updated Claw",
            gameTitle = "Apex Legends",
            genre = GameGenre.FPS,
            description = "v2",
            sourceProfile = profile.copy(controls = oversizedControls.take(2), globalOpacity = 0.9f),
            authorName = "ProCreator",
            authorAvatarBase64 = "abc123base64"
        )
        assertEquals("abc123base64", withAvatar["authorAvatarBase64"])

        val withHugeAvatar = com.example.cloud.LayoutWorkshopRepository.buildUpdatePayload(
            name = "Updated Claw",
            gameTitle = "Apex Legends",
            genre = GameGenre.FPS,
            description = "v2",
            sourceProfile = profile.copy(controls = oversizedControls.take(2)),
            authorName = "ProCreator",
            authorAvatarBase64 = "x".repeat(75_000)
        )
        assertFalse("authorAvatarBase64" in withHugeAvatar)
    }

    @Test
    fun `touch screen cam area delta processor suppresses micro-jitter scales Y accelerates fast flicks and computes edge auto-turn`() {
        // 1. Micro-jitter below deadzone threshold is cleanly suppressed
        val jitter = com.example.input.TouchpadSwipePlanner.processCameraDelta(
            rawDx = 0.25f,
            rawDy = 0.20f,
            elapsedMs = 16L,
            deadzone = 0.15f, // threshold = 0.525px
            ySensitivityScale = 1.0f,
            acceleration = 0.25f,
            smoothing = 0.0f,
            prevSmoothedX = 0f,
            prevSmoothedY = 0f
        )
        assertEquals(0f, jitter.dx, 0.0001f)
        assertEquals(0f, jitter.dy, 0.0001f)

        // 2. Independent vertical Y ratio reduces vertical pitch relative to horizontal yaw
        val scaledY = com.example.input.TouchpadSwipePlanner.processCameraDelta(
            rawDx = 10f,
            rawDy = 10f,
            elapsedMs = 16L,
            deadzone = 0f,
            ySensitivityScale = 0.5f,
            acceleration = 0f,
            smoothing = 0f,
            prevSmoothedX = 0f,
            prevSmoothedY = 0f
        )
        assertEquals(10f, scaledY.dx, 0.05f)
        assertEquals(5f, scaledY.dy, 0.05f)

        // 3. Fast flick gets stronger multiplier per input pixel than slow aim drag
        val slowAim = com.example.input.TouchpadSwipePlanner.processCameraDelta(
            rawDx = 2f,
            rawDy = 0f,
            elapsedMs = 16L,
            deadzone = 0f,
            ySensitivityScale = 1.0f,
            acceleration = 0.8f,
            smoothing = 0f,
            prevSmoothedX = 0f,
            prevSmoothedY = 0f
        )
        val fastFlick = com.example.input.TouchpadSwipePlanner.processCameraDelta(
            rawDx = 45f,
            rawDy = 0f,
            elapsedMs = 16L,
            deadzone = 0f,
            ySensitivityScale = 1.0f,
            acceleration = 0.8f,
            smoothing = 0f,
            prevSmoothedX = 0f,
            prevSmoothedY = 0f
        )
        assertTrue(
            "Fast flick per-pixel gain should exceed slow aim gain",
            (fastFlick.dx / 45f) > (slowAim.dx / 2f) * 1.4f
        )

        // 4. EMA smoothing blends toward previous delta
        val smoothed = com.example.input.TouchpadSwipePlanner.processCameraDelta(
            rawDx = 20f,
            rawDy = 0f,
            elapsedMs = 16L,
            deadzone = 0f,
            ySensitivityScale = 1.0f,
            acceleration = 0f,
            smoothing = 0.5f,
            prevSmoothedX = 0f,
            prevSmoothedY = 0f
        )
        assertEquals(10f, smoothed.dx, 0.05f)
        assertEquals(10f, smoothed.smoothedX, 0.05f)

        // 5. Edge auto-turn returns negative on left edge, zero in center, positive on right edge
        val leftTurn = com.example.input.TouchpadSwipePlanner.computeEdgeAutoTurnDx(fingerX = 5f, zoneWidthPx = 400f)
        val centerTurn = com.example.input.TouchpadSwipePlanner.computeEdgeAutoTurnDx(fingerX = 200f, zoneWidthPx = 400f)
        val rightTurn = com.example.input.TouchpadSwipePlanner.computeEdgeAutoTurnDx(fingerX = 395f, zoneWidthPx = 400f)
        assertTrue("Left edge should turn left (negative)", leftTurn < -1f)
        assertEquals("Center safe zone should not auto-turn", 0f, centerTurn, 0.0001f)
        assertTrue("Right edge should turn right (positive)", rightTurn > 1f)
    }

    @Test
    fun `cloud layout sync preserves touch screen cam area tuning fields`() {
        val camControl = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("pad_rstick")
        ).copy(
            id = "cam_zone_sync",
            controlType = ControlType.INVISIBLE_TOUCHPAD,
            label = "CAM",
            sensitivity = 6.8f,
            touchpadYSensitivityScale = 0.65f,
            touchpadAcceleration = 0.45f,
            touchpadSmoothing = 0.22f,
            touchpadFlickInertiaEnabled = false,
            touchpadEdgeTurnEnabled = true
        )
        val profile = ControllerProfile(
            id = "prof_cam_sync",
            name = "Pro Cam Sync",
            gameTitle = "FPS Arena",
            genre = GameGenre.FPS,
            controls = listOf(camControl)
        )

        val payload = CloudLayoutSyncRepository.toCreatePayload("uid_cam", profile)
        val restored = CloudLayoutSyncRepository.fromFirestoreDocumentMap("prof_cam_sync", payload)
        assertNotNull(restored)
        val restoredCam = restored!!.controls.first()
        assertEquals(6.8f, restoredCam.sensitivity, 0.01f)
        assertEquals(0.65f, restoredCam.touchpadYSensitivityScale, 0.01f)
        assertEquals(0.45f, restoredCam.touchpadAcceleration, 0.01f)
        assertEquals(0.22f, restoredCam.touchpadSmoothing, 0.01f)
        assertFalse(restoredCam.touchpadFlickInertiaEnabled)
        assertTrue(restoredCam.touchpadEdgeTurnEnabled)
    }

    @Test
    fun `launch in web play and test mode never displays invisible or hidden layers alongside active layer`() {
        val activeLayer = com.example.model.LayoutLayer(
            id = com.example.model.LAYER_ID_MAIN,
            name = "Layer 1",
            zOrder = 0,
            defaultVisible = true,
            editorHidden = false
        )
        // Layer 2 was made invisible via eye icon (editorHidden = true) even if defaultVisible was left true
        val invisibleLayerByEye = com.example.model.LayoutLayer(
            id = "layer_invisible_eye",
            name = "Layer 2",
            zOrder = 1,
            defaultVisible = true,
            editorHidden = true
        )
        // Layer 3 was set Start: OFF (defaultVisible = false)
        val hiddenLayerByStartOff = com.example.model.LayoutLayer(
            id = "layer_start_off",
            name = "Layer 3",
            zOrder = 2,
            defaultVisible = false,
            editorHidden = false
        )
        val btn1 = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("pad_a"),
            targetLayerId = activeLayer.id
        )
        val btn2 = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("pad_b"),
            targetLayerId = invisibleLayerByEye.id
        )
        val btn3 = LayoutStudioHelper.createControlFromBinding(
            CommandCatalog.findById("pad_x"),
            targetLayerId = hiddenLayerByStartOff.id
        )

        // Step 1: Simulate an earlier session where Layer 1 and Layer 2 were BOTH visible on the same profile ID
        val oldProfile = ControllerProfile(
            id = "prof_same_id",
            name = "Multi-Layer HUD",
            gameTitle = "Arena",
            genre = GameGenre.FPS,
            controls = listOf(btn1, btn2, btn3),
            layers = listOf(
                activeLayer,
                invisibleLayerByEye.copy(editorHidden = false),
                hiddenLayerByStartOff.copy(defaultVisible = true)
            )
        )
        InputBridge.initProfileLayers(oldProfile, forceReset = true)
        assertTrue(invisibleLayerByEye.id in InputBridge.visibleLayerIds.value)
        assertTrue(hiddenLayerByStartOff.id in InputBridge.visibleLayerIds.value)

        // Step 2: User hides Layer 2 (eye icon) and sets Layer 3 Start: OFF on the SAME profile ID
        val updatedProfile = oldProfile.copy(
            layers = listOf(activeLayer, invisibleLayerByEye, hiddenLayerByStartOff)
        )

        // Frame 0 before LaunchedEffect runs must ALREADY exclude both invisible layers
        val frame0Layers = InputBridge.resolveLiveVisibleLayerIds(
            profile = updatedProfile,
            liveVisibleLayerIds = InputBridge.visibleLayerIds.value
        )
        assertEquals(setOf(activeLayer.id), frame0Layers)

        // Calling initProfileLayers (even with default forceReset=false) must detect changed defaults and reset
        InputBridge.initProfileLayers(updatedProfile)
        assertEquals(setOf(activeLayer.id), InputBridge.visibleLayerIds.value)

        val renderedOnLaunch = updatedProfile.sortedControlsForRendering(
            visibleLayerIds = InputBridge.visibleLayerIds.value,
            isEditMode = false
        )
        assertTrue(renderedOnLaunch.any { it.id == btn1.id })
        assertFalse("Eye-hidden invisible layer must not show on launch", renderedOnLaunch.any { it.id == btn2.id })
        assertFalse("Start:OFF layer must not show on launch", renderedOnLaunch.any { it.id == btn3.id })

        // Step 3: Layer Switch still works cleanly during live play to toggle an initially invisible layer ON
        InputBridge.toggleLayer(
            targetLayerId = invisibleLayerByEye.id,
            fallbackLayerId = activeLayer.id,
            profile = updatedProfile
        )
        val afterSwitch = InputBridge.resolveLiveVisibleLayerIds(
            profile = updatedProfile,
            liveVisibleLayerIds = InputBridge.visibleLayerIds.value
        )
        assertTrue(invisibleLayerByEye.id in afterSwitch)
        assertFalse(activeLayer.id in afterSwitch)

        // Step 4: Relaunching with forceReset=true restores ONLY the active layer
        InputBridge.initProfileLayers(updatedProfile, forceReset = true)
        assertEquals(setOf(activeLayer.id), InputBridge.visibleLayerIds.value)

        // Step 5: Fallback safety — if Layer 1 (Start:ON) was temporarily eye-hidden while editing a Start:OFF layer,
        // gameplay falls back to Start:ON Layer 1 rather than starting with zero layers
        val editingSecondaryProfile = updatedProfile.copy(
            controls = listOf(btn1, btn3),
            layers = listOf(
                activeLayer.copy(editorHidden = true),
                hiddenLayerByStartOff.copy(editorHidden = false)
            )
        )
        assertEquals(setOf(activeLayer.id), editingSecondaryProfile.defaultVisibleLayerIds())

        InputBridge.releaseAll()
    }

    @Test
    fun `optimized freestyle glsl compiler strips disabled modules and emits pure passthrough when off`() {
        val pass = ReshadeGlslCompiler.compileFreestyleFragmentShader(style = null, externalOes = false)
        assertEquals(0, pass.activePassCount)
        assertEquals(1, pass.estimatedTaps)
        assertFalse(pass.fragmentSource.contains("uSharpenParams"))
        assertFalse(pass.fragmentSource.contains("uColorParams"))
        assertTrue(pass.fragmentSource.contains("varying highp vec2 vTexCoord;"))

        val emptyStyle = GameFilterStyle(slot = 1, name = "Empty")
        val emptyCompiled = ReshadeGlslCompiler.compileFreestyleFragmentShader(emptyStyle, externalOes = true)
        assertEquals(0, emptyCompiled.activePassCount)
        assertTrue(emptyCompiled.fragmentSource.contains("GL_OES_EGL_image_external"))

        val colorOnly = GameFilterStyle(
            slot = 1,
            name = "Color Only",
            colorEnabled = true,
            colorVibrance = 0.45f
        )
        val colorSpec = ReshadeGlslCompiler.compileFreestyleFragmentShader(colorOnly, externalOes = false)
        assertEquals(1, colorSpec.activePassCount)
        assertTrue("Color module must be emitted", colorSpec.fragmentSource.contains("uColorParams"))
        assertFalse("Disabled Painterly must be stripped", colorSpec.fragmentSource.contains("uPainterlyParams"))
        assertFalse("Disabled DoF must be stripped", colorSpec.fragmentSource.contains("uDofParams"))
        assertFalse("Disabled OldFilm must be stripped", colorSpec.fragmentSource.contains("uOldFilm1"))
        assertFalse("Disabled Sharpen must be stripped", colorSpec.fragmentSource.contains("uSharpenParams"))

        val sharpenAndColor = colorOnly.copy(sharpenEnabled = true, sharpenAmount = 0.7f)
        val multiSpec = ReshadeGlslCompiler.compileFreestyleFragmentShader(sharpenAndColor, externalOes = false)
        assertEquals(2, multiSpec.activePassCount)
        assertTrue(multiSpec.fragmentSource.contains("uSharpenParams"))
        assertTrue(multiSpec.fragmentSource.contains("uColorParams"))
        assertFalse(multiSpec.cacheKey == colorSpec.cacheKey)
    }

    @Test
    fun `reshade glsl compiler honors exact sequential technique order and performance mode constant folding`() {
        val basePreset = ReshadePreset(
            id = "order_test",
            name = "Order.ini",
            orderedEffects = listOf("cas", "vibrance", "ascii"),
            enabledEffects = listOf("cas", "vibrance"),
            params = mapOf(
                "cas" to mapOf("contrast" to 0.42f, "sharpening" to 0.88f),
                "vibrance" to mapOf("vibrance" to 0.37f)
            )
        )

        val configState = ReshadeState(
            activePresetId = basePreset.id,
            presets = listOf(basePreset),
            performanceMode = false
        )
        val configCompiled = ReshadeGlslCompiler.compileReshadeFragmentShader(configState, externalOes = false)
        assertEquals(listOf("CAS [CAS.fx]", "Vibrance [Vibrance.fx]"), configCompiled.activeTechniques)
        assertEquals(2, configCompiled.activePassCount)
        assertFalse(configCompiled.isPerformanceMode)
        assertTrue("Config mode uses live uniforms", configCompiled.fragmentSource.contains("uniform float u_rs_cas_sharpening;"))
        assertTrue("Config mode uses live uniforms", configCompiled.fragmentSource.contains("uniform float u_rs_vibrance_vibrance;"))
        assertFalse("Unchecked ASCII.fx must not be compiled", configCompiled.fragmentSource.contains("ASCII.fx"))
        val casIdx = configCompiled.fragmentSource.indexOf("// === Pass: CAS [CAS.fx] ===")
        val vibIdx = configCompiled.fragmentSource.indexOf("// === Pass: Vibrance [Vibrance.fx] ===")
        assertTrue("CAS must execute before Vibrance", casIdx in 0 until vibIdx)

        // Move Vibrance above CAS and verify execution order reverses
        val reorderedPreset = basePreset.withMoveEffect("vibrance", -1)
        val reorderedState = configState.copy(presets = listOf(reorderedPreset))
        val reorderedCompiled = ReshadeGlslCompiler.compileReshadeFragmentShader(reorderedState, externalOes = false)
        val casIdx2 = reorderedCompiled.fragmentSource.indexOf("// === Pass: CAS [CAS.fx] ===")
        val vibIdx2 = reorderedCompiled.fragmentSource.indexOf("// === Pass: Vibrance [Vibrance.fx] ===")
        assertTrue("Vibrance must now execute before CAS", vibIdx2 in 0 until casIdx2)
        assertFalse("Reordered pipeline must generate a distinct shader cache key", reorderedCompiled.cacheKey == configCompiled.cacheKey)

        // Performance Mode constant-folds parameters into GLSL literals and omits u_rs_* uniforms
        val perfState = configState.copy(performanceMode = true)
        val perfCompiled = ReshadeGlslCompiler.compileReshadeFragmentShader(perfState, externalOes = false)
        assertTrue(perfCompiled.isPerformanceMode)
        assertFalse("Performance mode must strip u_rs_* uniforms", perfCompiled.fragmentSource.contains("uniform float u_rs_"))
        assertTrue("Performance mode must fold sharpening literal", perfCompiled.fragmentSource.contains("0.88000"))
        assertTrue("Performance mode must fold vibrance literal", perfCompiled.fragmentSource.contains("0.37000"))
        assertFalse("Performance mode cache key must differ from config mode", perfCompiled.cacheKey == configCompiled.cacheKey)
    }

    @Test
    fun `reshade ini codec round trips presets and webgl injector builds valid shader bootstrap`() {
        val original = ReshadePreset(
            id = "preset_custom_ini",
            name = "MyCustom.ini",
            orderedEffects = listOf("ascii", "cas", "vignette"),
            enabledEffects = listOf("ascii", "vignette"),
            params = mapOf(
                "ascii" to mapOf(
                    "spacing" to 2f,
                    "font_size" to 1f,
                    "color_mode" to 2f,
                    "color_r" to 0.25f,
                    "color_g" to 1.0f,
                    "color_b" to 0.5f
                ),
                "vignette" to mapOf("amount" to 0.45f, "radius" to 1.10f)
            ),
            globalPreprocessorDefs = mapOf(
                "RESHADE_DEPTH_INPUT_IS_REVERSED" to "0",
                "CUSTOM_DEFINE" to "1"
            )
        )

        val iniText = ReshadeIniCodec.exportIni(original)
        assertTrue(iniText.contains("Techniques=ASCII@ASCII.fx,Vignette@Vignette.fx"))
        assertTrue(iniText.contains("[ASCII.fx]"))
        assertTrue(iniText.contains("[Vignette.fx]"))
        assertTrue(iniText.contains("CUSTOM_DEFINE=1"))

        val imported = ReshadeIniCodec.importIni(iniText, "MyCustom.ini").getOrThrow()
        assertEquals(listOf("ascii", "vignette"), imported.enabledEffects)
        assertEquals(2f, imported.paramValue(ReshadeTechniqueSpec.ASCII, "spacing"), 0.001f)
        assertEquals(1f, imported.paramValue(ReshadeTechniqueSpec.ASCII, "font_size"), 0.001f)
        assertEquals(0.45f, imported.paramValue(ReshadeTechniqueSpec.VIGNETTE, "amount"), 0.001f)
        assertEquals("1", imported.globalPreprocessorDefs["CUSTOM_DEFINE"])

        // WebGL ReShade script injection
        val activeState = ReshadeState(activePresetId = imported.id, presets = listOf(imported), performanceMode = false)
        val activeJs = BetterGfnScriptEngine.buildReshadeWebGlScript(
            reshade = activeState,
            stretchToFill = true,
            enableFilters = true
        )
        assertTrue(activeJs.contains("xenos-reshade-gl-canvas"))
        assertTrue(activeJs.contains("requestVideoFrameCallback"))
        assertTrue(activeJs.contains("reportReshadePerf"))
        assertTrue(activeJs.contains("u_rs_ascii_spacing"))

        val offJs = BetterGfnScriptEngine.buildReshadeWebGlScript(
            reshade = activeState,
            stretchToFill = false,
            enableFilters = false
        )
        assertTrue(offJs.contains("__xenosReshade.stop"))

        // Moshi serialization round-trip for GameFilterState in ReShade mode
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(GameFilterState::class.java)
        val fullState = GameFilterState.default().copy(
            engineMode = FilterEngineMode.RESHADE,
            reshade = activeState.copy(performanceMode = true, resolutionScale = 0.85f)
        )
        assertTrue(fullState.isReshadeMode)
        assertTrue(fullState.isEnabled)
        val restored = adapter.fromJson(adapter.toJson(fullState))
        assertEquals(fullState, restored)

        // GameFilterBridge engine switch & reload nonce
        val prevNonce = GameFilterBridge.reshadeReloadNonce.value
        GameFilterBridge.setEngineMode(FilterEngineMode.RESHADE)
        assertEquals(FilterEngineMode.RESHADE, GameFilterBridge.liveFilterState.value.engineMode)
        GameFilterBridge.triggerReshadeReload()
        assertEquals(prevNonce + 1, GameFilterBridge.reshadeReloadNonce.value)
        GameFilterBridge.syncFromPersisted(GameFilterState.default())
    }

    @Test
    fun `real desktop nexus mods reshade ini imports aliases comma vectors and reports skipped pc shaders`() {
        val realDesktopIni = """
            [GENERAL]
            PerformanceMode=1
            PreprocessorDefinitions=RESHADE_DEPTH_INPUT_IS_REVERSED=0,CUSTOM_FLAG=42
            Techniques=SMAA@SMAA.fx,ContrastAdaptiveSharpen@CAS.fx,MagicBloom@MagicBloom.fx,FakeHDR@FakeHDR.fx,LiftGammaGain@LiftGammaGain.fx,Vibrance@Vibrance.fx,Colourfulness@Colourfulness.fx,Vignette@Vignette.fx,ChromaticAberration@ChromaticAberration.fx,qUINT_RTGI@qUINT_rtgi.fx
            TechniqueSorting=SMAA@SMAA.fx,ContrastAdaptiveSharpen@CAS.fx,MagicBloom@MagicBloom.fx,FakeHDR@FakeHDR.fx,LiftGammaGain@LiftGammaGain.fx,Vibrance@Vibrance.fx,Colourfulness@Colourfulness.fx,Vignette@Vignette.fx,ChromaticAberration@ChromaticAberration.fx

            [CAS.fx]
            Contrast=0.250000
            Sharpening=0.720000

            [MagicBloom.fx]
            fBloom_Intensity=0.650000
            fBloom_Threshold=0.550000

            [FakeHDR.fx]
            HDRPower=1.420000
            radius1=0.820000
            radius2=1.950000

            [LiftGammaGain.fx]
            RGB_Lift=0.980000,1.000000,1.030000
            RGB_Gamma=0.940000,0.960000,1.010000
            RGB_Gain=1.060000,1.040000,1.000000

            [Vibrance.fx]
            Vibrance=0.330000
            VibranceRGBBalance=1.050000,0.950000,1.100000

            [Colourfulness.fx]
            colourfulness=0.550000
            lim_luma=0.750000

            [Vignette.fx]
            Amount=-0.450000
            Radius=1.250000
            Slope=2.500000

            [ChromaticAberration.fx]
            Shift=0.005000,-0.002500
            Strength=0.400000
        """.trimIndent()

        val report = ReshadeIniCodec.importIniWithReport(realDesktopIni, "Cyberpunk_Realistic.ini").getOrThrow()
        assertEquals("Cyberpunk_Realistic.ini", report.preset.name)
        assertEquals(true, report.parsedPerformanceMode)
        assertEquals("42", report.preset.globalPreprocessorDefs["CUSTOM_FLAG"])

        // Direct + alias matches preserve order and skip PC-only RTGI cleanly
        assertTrue(report.preset.isEnabled("fxaa")) // SMAA -> FXAA alias
        assertTrue(report.preset.isEnabled("cas")) // ContrastAdaptiveSharpen -> CAS
        assertTrue(report.preset.isEnabled("bloom")) // MagicBloom -> qUINT_bloom alias
        assertTrue(report.preset.isEnabled("colourfulness"))
        assertTrue(report.aliasMapped.any { it.first.contains("SMAA") && it.second == "FXAA.fx" })
        assertTrue(report.aliasMapped.any { it.first.contains("MagicBloom") && it.second == "qUINT_bloom.fx" })
        assertEquals(listOf("qUINT_RTGI@qUINT_rtgi.fx"), report.unsupportedSkipped)

        // Verify multi-component vector & desktop parameter conversions
        val p = report.preset
        assertEquals(0.72f, p.paramValue(ReshadeTechniqueSpec.CAS, "sharpening"), 0.001f)
        assertEquals(0.65f, p.paramValue(ReshadeTechniqueSpec.BLOOM, "intensity"), 0.001f)
        assertEquals(1.42f, p.paramValue(ReshadeTechniqueSpec.FAKE_HDR, "power"), 0.001f)
        assertEquals(0.98f, p.paramValue(ReshadeTechniqueSpec.LIFT_GAMMA_GAIN, "lift_r"), 0.001f)
        assertEquals(1.03f, p.paramValue(ReshadeTechniqueSpec.LIFT_GAMMA_GAIN, "lift_b"), 0.001f)
        assertEquals(1.06f, p.paramValue(ReshadeTechniqueSpec.LIFT_GAMMA_GAIN, "gain_r"), 0.001f)
        assertEquals(0.33f, p.paramValue(ReshadeTechniqueSpec.VIBRANCE, "vibrance"), 0.001f)
        assertEquals(1.10f, p.paramValue(ReshadeTechniqueSpec.VIBRANCE, "b_bal"), 0.001f)
        assertEquals(0.55f, p.paramValue(ReshadeTechniqueSpec.COLOURFULNESS, "colourfulness"), 0.001f)
        // SweetFX negative Amount (-0.45) flips to positive darkening (0.45)
        assertEquals(0.45f, p.paramValue(ReshadeTechniqueSpec.VIGNETTE, "amount"), 0.001f)
        // Normalized CA Shift (0.005, -0.0025) scales to pixels (2.0, -1.0)
        assertEquals(2.0f, p.paramValue(ReshadeTechniqueSpec.CHROMATIC_ABERRATION, "shift_x"), 0.01f)
        assertEquals(-1.0f, p.paramValue(ReshadeTechniqueSpec.CHROMATIC_ABERRATION, "shift_y"), 0.01f)

        // Exporting produces genuine PC ReShade [GENERAL] format and round-trips cleanly
        val exported = ReshadeIniCodec.exportIni(p)
        assertTrue(exported.contains("[GENERAL]"))
        assertTrue(exported.contains("RGB_Lift=0.980000,1.000000,1.030000"))
        assertTrue(exported.contains("HDRPower=1.420000"))
        assertTrue(exported.contains("Amount=-0.450000"))

        val reimported = ReshadeIniCodec.importIni(exported, "RoundTrip.ini").getOrThrow()
        assertEquals(0.98f, reimported.paramValue(ReshadeTechniqueSpec.LIFT_GAMMA_GAIN, "lift_r"), 0.001f)
        assertEquals(0.45f, reimported.paramValue(ReshadeTechniqueSpec.VIGNETTE, "amount"), 0.001f)
        assertEquals(1.42f, reimported.paramValue(ReshadeTechniqueSpec.FAKE_HDR, "power"), 0.001f)
    }

    @Test
    fun `reshade global bypass split screen compare new shaders and preset cycling work cleanly`() {
        val customPreset = ReshadePreset(
            id = "preset_fx5",
            name = "Cinema.ini",
            enabledEffects = listOf("colourfulness", "monochrome", "sepia", "border", "splitscreen")
        )
        val baseState = ReshadeState(
            activePresetId = customPreset.id,
            presets = listOf(customPreset, ReshadePreset(id = "preset_second", name = "Second.ini")),
            effectsEnabled = true,
            splitCompareEnabled = true,
            splitComparePosition = 0.42f,
            splitCompareMode = 2,
            showClockHud = true,
            hudCorner = ReshadeHudCorner.TOP_LEFT,
            uiStyle = ReshadeUiStyle.SOLARIZED_DARK,
            presetTransitionMs = 500
        )

        // All 5 new shaders + global Before/After split-screen emit cleanly
        val compiled = ReshadeGlslCompiler.compileReshadeFragmentShader(baseState, externalOes = false)
        assertEquals(5, compiled.activePassCount)
        assertTrue(compiled.fragmentSource.contains("Colourfulness.fx"))
        assertTrue(compiled.fragmentSource.contains("Monochrome.fx"))
        assertTrue(compiled.fragmentSource.contains("Sepia.fx"))
        assertTrue(compiled.fragmentSource.contains("Border.fx"))
        assertTrue(compiled.fragmentSource.contains("Splitscreen.fx"))
        assertTrue(compiled.fragmentSource.contains("vec3 rsOrig = col;"))
        assertTrue(compiled.fragmentSource.contains("uniform float u_rs_split_pos;"))

        val stateUniforms = ReshadeGlslCompiler.collectReshadeStateUniformValues(baseState.copy(performanceMode = true))
        assertEquals(0.42f, stateUniforms["u_rs_split_pos"]!!, 0.001f)
        assertEquals(2f, stateUniforms["u_rs_split_mode"]!!, 0.001f)

        // Global Effects Bypass compiles zero-cost passthrough while keeping enabledEffects intact
        val bypassed = baseState.copy(effectsEnabled = false)
        assertFalse(bypassed.hasActiveTechniques)
        val passSpec = ReshadeGlslCompiler.compileReshadeFragmentShader(bypassed, externalOes = false)
        assertEquals(0, passSpec.activePassCount)
        assertFalse(passSpec.fragmentSource.contains("Colourfulness.fx"))

        // Preset cycling, rename, and Moshi round-trip
        val cycled = baseState.withCyclePreset(+1)
        assertEquals("preset_second", cycled.activePresetId)
        val cycledBack = cycled.withCyclePreset(-1)
        assertEquals("preset_fx5", cycledBack.activePresetId)

        val renamed = baseState.withRenamedActivePreset("Noir_Custom")
        assertEquals("Noir_Custom.ini", renamed.activePreset.name)

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(ReshadeState::class.java)
        val restored = adapter.fromJson(adapter.toJson(renamed))
        assertEquals(renamed, restored)
    }

    @Test
    fun `filter and reshade workshop enforces mandatory preview screenshots and round trips payloads`() {
        // Empty, tiny, or >3 preview image lists are rejected client-side
        assertTrue(com.example.cloud.FilterWorkshopRepository.validatePreviewImages(emptyList()).isFailure)
        assertTrue(com.example.cloud.FilterWorkshopRepository.validatePreviewImages(listOf("too_short")).isFailure)
        val validImgA = "A".repeat(256)
        val validImgB = "B".repeat(256)
        assertTrue(
            com.example.cloud.FilterWorkshopRepository.validatePreviewImages(
                listOf(validImgA, validImgB, validImgA, validImgB)
            ).isFailure
        )
        val okImages = com.example.cloud.FilterWorkshopRepository.validatePreviewImages(
            listOf(validImgA, validImgB)
        ).getOrThrow()
        assertEquals(2, okImages.size)

        // ReShade .ini payload encode/decode & effect tags extraction
        val reshadePreset = ReshadeState.defaultPresets().first()
        val reshadePayload = com.example.cloud.FilterWorkshopRepository.encodeReshadePayload(reshadePreset)
        val reshadeTags = com.example.cloud.FilterWorkshopRepository.extractReshadeEffectTags(reshadePreset)
        assertTrue(reshadeTags.contains("CAS.fx"))
        assertTrue(reshadeTags.contains("Curves.fx"))

        val createMap = com.example.cloud.FilterWorkshopRepository.buildCreatePayload(
            ownerId = "uid_shader_1",
            authorName = "ShaderPro",
            authorAvatarBase64 = null,
            name = "Crisp Competitive",
            gameTitle = "Fortnite",
            description = "Sharp edges with boosted vibrance",
            engineMode = FilterEngineMode.RESHADE,
            presetPayload = reshadePayload,
            effectTags = reshadeTags,
            previewImagesBase64 = okImages
        )
        val expectedCreateKeys = setOf(
            "ownerId", "authorName", "name", "gameTitle", "description",
            "engineMode", "presetPayload", "effectTags", "previewImagesBase64",
            "published", "likesCount", "downloadsCount", "createdAt", "updatedAt"
        )
        assertEquals(expectedCreateKeys, createMap.keys)

        val restoredItem = com.example.cloud.FilterWorkshopRepository.fromDocumentMap("fp_test_1", createMap)
        assertNotNull(restoredItem)
        assertEquals(2, restoredItem!!.previewImagesBase64.size)
        assertEquals(FilterEngineMode.RESHADE, restoredItem.engineMode)
        val decodedReshade = com.example.cloud.FilterWorkshopRepository.decodeReshadePreset(restoredItem).getOrThrow()
        assertTrue(decodedReshade.enabledEffects.contains("cas"))

        // Document missing previewImagesBase64 is rejected during deserialization
        val brokenMap = createMap.toMutableMap().apply { put("previewImagesBase64", emptyList<String>()) }
        assertEquals(null, com.example.cloud.FilterWorkshopRepository.fromDocumentMap("fp_broken", brokenMap))

        // GeForce Freestyle payload encode/decode & update payload key whitelist check
        val freestyle = GameFilterStyle(
            slot = 1,
            name = "Vivid HDR",
            sharpenPlusEnabled = true,
            sharpenPlusIntensity = 0.65f,
            detailsEnabled = true,
            colorEnabled = true,
            colorVibrance = 0.40f
        )
        val fsTags = com.example.cloud.FilterWorkshopRepository.extractFreestyleEffectTags(freestyle)
        assertTrue(fsTags.contains("Sharpen+"))
        assertTrue(fsTags.contains("Details HDR"))
        val fsPayload = com.example.cloud.FilterWorkshopRepository.encodeFreestylePayload(freestyle)
        val updateMap = com.example.cloud.FilterWorkshopRepository.buildUpdatePayload(
            authorName = "ShaderPro",
            authorAvatarBase64 = null,
            name = "Vivid HDR v2",
            gameTitle = "Cyberpunk 2077",
            description = "Updated clarity",
            engineMode = FilterEngineMode.GEFORCE_FREESTYLE,
            presetPayload = fsPayload,
            effectTags = fsTags,
            previewImagesBase64 = listOf(validImgA)
        )
        assertFalse("Update payload must not touch ownerId", "ownerId" in updateMap)
        assertFalse("Update payload must not touch createdAt", "createdAt" in updateMap)
        assertFalse("Update payload must not touch likesCount", "likesCount" in updateMap)
        assertFalse("Update payload must not touch downloadsCount", "downloadsCount" in updateMap)
    }

    @Test
    fun `tutorial auto-popup triggers on first open after update and suppresses until next version`() {
        val v4Effective = com.example.ui.components.TutorialGuideConfig.effectiveTutorialVersion(4)
        val v5Effective = com.example.ui.components.TutorialGuideConfig.effectiveTutorialVersion(5)
        assertTrue("Effective version must grow on app updates", v5Effective > v4Effective)

        // Do not show before preferences finish loading or before onboarding completes
        assertFalse(
            com.example.ui.components.TutorialGuideConfig.shouldAutoShowTutorial(
                hasLoadedSettings = false,
                hasCompletedOnboarding = true,
                lastSeenTutorialVersionCode = 0,
                appVersionCode = 4
            )
        )
        assertFalse(
            com.example.ui.components.TutorialGuideConfig.shouldAutoShowTutorial(
                hasLoadedSettings = true,
                hasCompletedOnboarding = false,
                lastSeenTutorialVersionCode = 0,
                appVersionCode = 4
            )
        )

        // First open after update (existing user has 0) -> auto-shows
        assertTrue(
            com.example.ui.components.TutorialGuideConfig.shouldAutoShowTutorial(
                hasLoadedSettings = true,
                hasCompletedOnboarding = true,
                lastSeenTutorialVersionCode = 0,
                appVersionCode = 4
            )
        )

        // After user finishes/skips v4 tutorial -> does not auto-show again on restart
        assertFalse(
            com.example.ui.components.TutorialGuideConfig.shouldAutoShowTutorial(
                hasLoadedSettings = true,
                hasCompletedOnboarding = true,
                lastSeenTutorialVersionCode = v4Effective,
                appVersionCode = 4
            )
        )

        // After future update to v5 -> auto-shows once again
        assertTrue(
            com.example.ui.components.TutorialGuideConfig.shouldAutoShowTutorial(
                hasLoadedSettings = true,
                hasCompletedOnboarding = true,
                lastSeenTutorialVersionCode = v4Effective,
                appVersionCode = 5
            )
        )
    }

    @Test
    fun `tutorial steps cover main menu button features HUD editor game filters ReShade and workshop`() {
        val steps = com.example.ui.components.TutorialGuideSteps.all
        assertTrue("Tutorial should have at least 5 guided chapters", steps.size >= 5)
        assertEquals(steps.size, steps.map { it.id }.toSet().size)

        steps.forEach { step ->
            assertTrue("Step ${step.id} must have title", step.title.isNotBlank())
            assertTrue("Step ${step.id} must have summary", step.summary.isNotBlank())
            assertTrue("Step ${step.id} must have feature cards", step.features.isNotEmpty())
            assertTrue("Step ${step.id} must have proTip", step.proTip.isNotBlank())
        }

        val allText = steps.joinToString("\n") { s ->
            s.title + " " + s.summary + " " + s.features.joinToString(" ") { it.title + " " + it.description }
        }
        assertTrue("Must explain button modes like Toggle/Turbo/Combo/Layer", allText.contains("Toggle") && allText.contains("Turbo") && allText.contains("Layer"))
        assertTrue("Must explain Touch Cam Area", allText.contains("Touch Cam Area"))
        assertTrue("Must explain Game Filter & ReShade FX", allText.contains("Freestyle") && allText.contains("ReShade"))

        // Verify live interactive spotlight steps specify real UI target IDs
        val spotlightSteps = steps.filter { it.id != com.example.ui.components.TutorialGuideSteps.ID_WORKSHOP_FINISH }
        assertTrue(
            "Every guided action step must declare at least one live UI target ID",
            spotlightSteps.all { it.targetIds.isNotEmpty() && it.tapInstruction.isNotBlank() }
        )

        // Verify TutorialSpotlightRegistry resolves first visible target and falls back cleanly
        val registry = com.example.ui.components.TutorialSpotlightRegistry()
        registry.register("offscreen_btn", androidx.compose.ui.geometry.Rect(-200f, -100f, -20f, -10f))
        registry.register("visible_fallback", androidx.compose.ui.geometry.Rect(300f, 20f, 440f, 120f))
        val resolved = registry.resolveFirstVisible(
            candidateIds = listOf("missing_btn", "offscreen_btn", "visible_fallback"),
            rootWidth = 1080f,
            rootHeight = 1920f
        )
        assertNotNull(resolved)
        assertEquals("visible_fallback", resolved!!.first)

        // Verify coach card docks opposite the highlighted target so it never covers the button
        assertEquals(
            androidx.compose.ui.Alignment.BottomCenter,
            com.example.ui.components.TutorialSpotlightLayout.chooseCardAlignment(
                targetRect = androidx.compose.ui.geometry.Rect(400f, 20f, 540f, 120f),
                rootHeight = 1000f
            )
        )
        assertEquals(
            androidx.compose.ui.Alignment.TopCenter,
            com.example.ui.components.TutorialSpotlightLayout.chooseCardAlignment(
                targetRect = androidx.compose.ui.geometry.Rect(400f, 840f, 540f, 960f),
                rootHeight = 1000f
            )
        )

        // Verify monotonic event consumption & clearEvent() prevent stale event re-triggering
        registry.notifyEvent(com.example.ui.components.TutorialEvent.EDITOR_TOP_DRAWER_OPENED)
        val firstSeq = registry.lastEvent!!.seq
        registry.notifyEvent(com.example.ui.components.TutorialEvent.EDITOR_INSPECTOR_OPENED)
        assertTrue(registry.lastEvent!!.seq > firstSeq)
        registry.clearEvent()
        assertEquals(null, registry.lastEvent)

        // Verify Back navigation from Filters -> Editor does NOT bounce right back to Filters
        assertEquals(
            null,
            com.example.ui.components.TutorialSpotlightLayout.nextStepIdOnRouteTransition(
                currentStepId = com.example.ui.components.TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST,
                previousRoute = "filters",
                currentRoute = "filters"
            )
        )
        // Exiting the editor to another screen DOES advance cleanly to Game Filters
        assertEquals(
            com.example.ui.components.TutorialGuideSteps.ID_FILTERS_ENGINE_GUIDE,
            com.example.ui.components.TutorialSpotlightLayout.nextStepIdOnRouteTransition(
                currentStepId = com.example.ui.components.TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST,
                previousRoute = "editor/prof_1",
                currentRoute = "profiles"
            )
        )
    }

    @Test
    fun `full layout editor tutorial explains every editor tool control type trigger mode and advanced feature`() {
        val steps = com.example.ui.components.TutorialGuideSteps.all
        assertEquals("Expected 12 comprehensive tutorial chapters", 12, steps.size)
        assertEquals(7, com.example.ui.components.TutorialGuideSteps.editorStepIds.size)

        val editorText = steps
            .filter { it.id in com.example.ui.components.TutorialGuideSteps.editorStepIds }
            .joinToString("\n") { s ->
                s.title + " " + s.summary + " " + s.features.joinToString(" ") { it.title + " " + it.description }
            }

        val requiredLayoutEditorTopics = listOf(
            "Undo",
            "Hide UI",
            "Shoulder Paddle",
            "WASD",
            "Touch Cam Area",
            "Cancel Aim",
            "Radial Wheel",
            "Screen Mirror",
            "Multi-Layer",
            "Snap Grid",
            "Hitbox",
            "Button Theme",
            "Screenshot",
            "Fine-Nudge",
            "Horizontal Mirror",
            "Turbo",
            "Aim → Fire",
            "PNG",
            "Drag-to-Aim",
            "Edge-Turn",
            "Freehand"
        )
        requiredLayoutEditorTopics.forEach { topic ->
            assertTrue("Layout Editor tutorial must explain '$topic'", editorText.contains(topic, ignoreCase = true))
        }
    }

    @Test
    fun `reward campaign calendar eligibility season reset tutorial version and payload builders work cleanly`() {
        val config = com.example.model.RewardCampaignConfig(
            calendarEnabled = true,
            calendarTitle = "Winter Check-In",
            campaignVersion = 2,
            calendarDays = listOf(
                com.example.model.LoginCalendarDayReward(1, "Day 1", "Welcome", "item_gold_frame", 100),
                com.example.model.LoginCalendarDayReward(2, "Day 2", "Boost", "", 250),
                com.example.model.LoginCalendarDayReward(3, "Day 3", "Grand", "item_banner_pro", 500)
            ),
            tutorialRewardEnabled = true,
            tutorialRewardVersion = 2,
            tutorialRewardTitle = "Tutorial Graduate",
            tutorialCosmeticItemId = "item_tut_badge",
            tutorialBonusPoints = 400
        )

        assertEquals(
            listOf("item_gold_frame", "item_banner_pro", "item_tut_badge"),
            config.computeAllowedCosmeticIds()
        )

        val oldSeasonState = com.example.model.UserRewardClaimState(
            userId = "u1",
            campaignVersion = 1,
            claimedDays = listOf(1, 2, 3),
            lastClaimDateKey = "2026-12-18",
            tutorialRewardClaimed = true,
            tutorialRewardClaimedVersion = 1,
            totalRewardPoints = 850
        )
        assertTrue(config.effectiveClaimedDays(oldSeasonState).isEmpty())
        assertTrue(config.canClaimToday(oldSeasonState, "2026-12-18"))
        assertEquals(1, config.nextClaimableDay(oldSeasonState)?.dayNumber)
        assertTrue("Bumped tutorial reward version should allow re-claim", config.canClaimTutorialReward(oldSeasonState))

        val claimedDay1State = oldSeasonState.copy(
            campaignVersion = 2,
            claimedDays = listOf(1),
            lastClaimDateKey = "2026-12-18",
            tutorialRewardClaimed = true,
            tutorialRewardClaimedVersion = 2
        )
        assertFalse(config.canClaimToday(claimedDay1State, "2026-12-18"))
        assertTrue(config.canClaimToday(claimedDay1State, "2026-12-19"))
        assertEquals(2, config.nextClaimableDay(claimedDay1State)?.dayNumber)
        assertFalse(config.canClaimTutorialReward(claimedDay1State))

        val createMap = com.example.cloud.RewardCampaignRepository.buildCampaignCreateMap(
            config = config,
            adminUid = "admin_1",
            nowToken = "TS"
        )
        assertTrue(createMap.containsKey("allowedRewardCosmeticIds"))
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))
        val parsed = com.example.cloud.RewardCampaignRepository.fromCampaignMap("default", createMap)
        assertEquals("Winter Check-In", parsed.calendarTitle)
        assertEquals(3, parsed.calendarDays.size)
        assertEquals("item_tut_badge", parsed.tutorialCosmeticItemId)
    }
}






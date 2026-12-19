package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

/**
 * Versioning and auto-trigger rules for the interactive app tutorial.
 *
 * Combining `appVersionCode` with [TUTORIAL_REVISION] guarantees the walkthrough
 * automatically pops up once on the first launch after this update AND on every
 * future app version update without re-appearing on normal restarts.
 */
object TutorialGuideConfig {
    const val TUTORIAL_REVISION = 3

    fun effectiveTutorialVersion(appVersionCode: Int): Int {
        return appVersionCode.coerceAtLeast(1) * 100 + TUTORIAL_REVISION
    }

    fun shouldAutoShowTutorial(
        hasLoadedSettings: Boolean,
        hasCompletedOnboarding: Boolean,
        lastSeenTutorialVersionCode: Int,
        appVersionCode: Int
    ): Boolean {
        if (!hasLoadedSettings || !hasCompletedOnboarding) return false
        return lastSeenTutorialVersionCode < effectiveTutorialVersion(appVersionCode)
    }
}

data class TutorialFeatureItem(
    val title: String,
    val description: String,
    val tag: String,
    val icon: ImageVector,
    val accent: Color
)

data class TutorialStep(
    val id: String,
    val chipLabel: String,
    val badge: String,
    val title: String,
    val summary: String,
    val tapInstruction: String,
    val heroIcon: ImageVector,
    val accentColor: Color,
    val targetIds: List<String>,
    val primaryActionLabel: String,
    val features: List<TutorialFeatureItem>,
    val proTip: String,
    val autoAdvanceEvent: TutorialEvent? = null
)

object TutorialTargetIds {
    const val NAV_COCKPIT = "nav_cockpit"
    const val NAV_PROFILES = "nav_profiles"
    const val NAV_FILTERS = "nav_filters"
    const val HERO_EDIT_LAYOUT = "hero_edit_layout_button"
    const val PROFILE_EDIT_FIRST = "tutorial_edit_layout"
    const val EDITOR_TOP_NOTCH = "editor_top_drawer_toggle"
    const val EDITOR_ADD_CONTROL = "editor_add_control_button"
    const val EDITOR_LAYERS = "editor_layers_button"
    const val EDITOR_GRID = "editor_grid_settings_button"
    const val EDITOR_HITBOXES = "editor_toggle_hitboxes_button"
    const val EDITOR_THEME = "editor_theme_preset_button"
    const val EDITOR_BG = "editor_custom_bg_button"
    const val EDITOR_META = "editor_meta_button"
    const val EDITOR_BOTTOM_INSPECTOR = "editor_bottom_drawer_toggle"
    const val EDITOR_REBIND = "editor_rebind_button"
    const val EDITOR_STYLE = "editor_customize_button"
    const val EDITOR_PLAYTEST = "editor_playtest_toggle"
    const val EDITOR_EXIT = "editor_back_button"
    const val FILTER_ENGINE_RESHADE = "filter_engine_mode_reshade"
    const val FILTER_ENGINE_FREESTYLE = "filter_engine_mode_geforce_freestyle"
    const val FILTER_OPEN_WORKSHOP = "filters_open_workshop_button"
    const val FILTER_COMPARE = "filter_compare_button"
    const val TOPBAR_WORKSHOP = "topbar_workshop_button"
}

/**
 * Complete 12-step interactive walkthrough covering the Main Menu, Profiles, EVERY SINGLE
 * Layout Editor feature in full detail (7 dedicated editor chapters), Game Filters/ReShade FX,
 * and the Community Workshop + Tutorial Completion Reward.
 */
object TutorialGuideSteps {
    const val ID_WELCOME_MAIN_MENU = "main_menu_welcome"
    const val ID_PROFILES_OPEN_EDITOR = "profiles_open_editor"
    const val ID_EDITOR_OPEN_NOTCH = "editor_open_notch"
    const val ID_EDITOR_ADD_CONTROLS = "editor_add_controls"
    const val ID_EDITOR_LAYERS_GRID_HITBOX = "editor_layers_grid_hitbox"
    const val ID_EDITOR_THEMES_BG_META = "editor_themes_bg_meta"
    const val ID_EDITOR_BUTTON_INSPECTOR = "editor_button_inspector"
    const val ID_EDITOR_STYLE_ADVANCED = "editor_style_advanced"
    const val ID_EDITOR_LAYERS_AND_TEST = "editor_layers_and_test"
    const val ID_FILTERS_ENGINE_GUIDE = "filters_engine_guide"
    const val ID_FILTERS_WORKSHOP_PREVIEW = "filters_workshop_preview"
    const val ID_WORKSHOP_FINISH = "workshop_finish"

    val editorStepIds: Set<String> = setOf(
        ID_EDITOR_OPEN_NOTCH,
        ID_EDITOR_ADD_CONTROLS,
        ID_EDITOR_LAYERS_GRID_HITBOX,
        ID_EDITOR_THEMES_BG_META,
        ID_EDITOR_BUTTON_INSPECTOR,
        ID_EDITOR_STYLE_ADVANCED,
        ID_EDITOR_LAYERS_AND_TEST
    )

    val all: List<TutorialStep> = listOf(
        // 1. Main Menu
        TutorialStep(
            id = ID_WELCOME_MAIN_MENU,
            chipLabel = "Main Menu",
            badge = "STEP 1 • MAIN MENU",
            title = "Welcome to XenosPad!",
            summary = "Take a complete hands-on tour of every Layout Editor feature, Game Filters, ReShade FX, and the Community Workshop.",
            tapInstruction = "Tap the highlighted Profiles tab (or Edit Layout) to jump into your Controller Layouts.",
            heroIcon = Icons.Default.Dashboard,
            accentColor = GeForceLime,
            targetIds = listOf(TutorialTargetIds.NAV_PROFILES, TutorialTargetIds.HERO_EDIT_LAYOUT),
            primaryActionLabel = "Open Profiles",
            features = listOf(
                TutorialFeatureItem(
                    title = "Cloud Play & Built-in Web Player",
                    description = "Launch GeForce NOW, Xbox Cloud, Moonlight, or the built-in Web Player with live virtual touch controls and GPU shaders.",
                    tag = "PLAY",
                    icon = Icons.Default.RocketLaunch,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Floating Touch Overlay",
                    description = "Run your custom multi-layer HUD over any game with custom icons, hitboxes, haptics, and drag-to-aim camera zones.",
                    tag = "OVERLAY",
                    icon = Icons.Default.Gamepad,
                    accent = TacticalCyan
                )
            ),
            proTip = "You can replay this full interactive guide anytime from Settings → Tutorial."
        ),

        // 2. Profiles & Layout Workshop
        TutorialStep(
            id = ID_PROFILES_OPEN_EDITOR,
            chipLabel = "Profiles",
            badge = "STEP 2 • LAYOUT PROFILES",
            title = "Profiles & Layout Workshop",
            summary = "Each profile stores its own multi-layer controls, bindings, custom graphics, and opacity. Preview or live-test layouts before using them.",
            tapInstruction = "Tap the highlighted Edit button to open your layout in the Fortnite-style HUD Editor.",
            heroIcon = Icons.Default.Edit,
            accentColor = TacticalCyan,
            targetIds = listOf(TutorialTargetIds.PROFILE_EDIT_FIRST),
            primaryActionLabel = "Open Layout Editor",
            features = listOf(
                TutorialFeatureItem(
                    title = "Interactive Profile Preview",
                    description = "Tap any saved profile card to inspect every layer and button placement before arming it for gameplay.",
                    tag = "PREVIEW",
                    icon = Icons.Default.Layers,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Test Community Layouts First",
                    description = "Inside the Layout Workshop, try community HUDs in live Play-Test Mode before downloading them to your library.",
                    tag = "TRY FIRST",
                    icon = Icons.Default.PlayArrow,
                    accent = GeForceLime
                )
            ),
            proTip = "Tap Edit now to start the 7-part deep dive into every Layout Editor feature!"
        ),

        // 3. Layout Editor 1/7 — Top Notch, Save, Undo, Exit & Hide UI
        TutorialStep(
            id = ID_EDITOR_OPEN_NOTCH,
            chipLabel = "HUD Notch",
            badge = "EDITOR 1/7 • CANVAS & TOP NOTCH",
            title = "Top-Center Notch, Save, Undo & Hide UI",
            summary = "Inspired by Fortnite Mobile's HUD editor, every toolbar stays tucked inside a tiny top-center notch so top-edge buttons are never blocked.",
            tapInstruction = "Tap the highlighted blue ⌄ tab at the top center to pull down the Editor Tool Tray.",
            heroIcon = Icons.Default.GridOn,
            accentColor = TurboAmber,
            targetIds = listOf(TutorialTargetIds.EDITOR_TOP_NOTCH),
            primaryActionLabel = "Next: All Control Types",
            features = listOf(
                TutorialFeatureItem(
                    title = "Blue ⌄ Notch & Unsaved Dot",
                    description = "Pull down to access all editor tools. A glowing amber dot on the notch warns you whenever you have unsaved edits.",
                    tag = "NOTCH",
                    icon = Icons.Default.GridOn,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Red Exit Door & Save Button",
                    description = "Tap Save inside the tray anytime to commit changes. The red Exit door beside the notch prompts you if changes are unsaved.",
                    tag = "SAVE / EXIT",
                    icon = Icons.Default.Close,
                    accent = MacroCoral
                ),
                TutorialFeatureItem(
                    title = "Undo History",
                    description = "Made a mistake while dragging, resizing, deleting, or styling? Tap Undo inside the tray to step back cleanly.",
                    tag = "UNDO",
                    icon = Icons.AutoMirrored.Filled.Undo,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Hide UI (Clean Canvas Preview)",
                    description = "Tap Hide in the tray to collapse all editor chrome into a tiny translucent eye tab at the top center so you can inspect unobstructed gameplay space.",
                    tag = "HIDE UI",
                    icon = Icons.Default.VisibilityOff,
                    accent = TurboAmber
                )
            ),
            proTip = "Tap the glowing blue ⌄ tab right now—the tutorial automatically moves to + Add Controls!",
            autoAdvanceEvent = TutorialEvent.EDITOR_TOP_DRAWER_OPENED
        ),

        // 4. Layout Editor 2/7 — Every Control Type in + Add (All 11 Types)
        TutorialStep(
            id = ID_EDITOR_ADD_CONTROLS,
            chipLabel = "Add Controls",
            badge = "EDITOR 2/7 • ALL 11 CONTROL TYPES",
            title = "What Every Control Type in + Add Does",
            summary = "Tap + Add to place any of XenosPad's 11 specialized control types onto the active HUD layer.",
            tapInstruction = "Tap + Add in the top tray to explore all 11 control types (or tap Next when ready).",
            heroIcon = Icons.Default.Add,
            accentColor = GeForceLime,
            targetIds = listOf(TutorialTargetIds.EDITOR_ADD_CONTROL, TutorialTargetIds.EDITOR_TOP_NOTCH),
            primaryActionLabel = "Next: Layers & Grid",
            features = listOf(
                TutorialFeatureItem(
                    title = "Action Button & Shoulder Paddle",
                    description = "Standard action keys (A/B/X/Y, Space, Mouse Click) plus wide ergonomic Shoulder Paddles ideal for L1/R1/L2/R2 triggers.",
                    tag = "BUTTONS",
                    icon = Icons.Default.RadioButtonChecked,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Analog Stick, D-Pad & WASD Cluster",
                    description = "Smooth floating/fixed thumbsticks with outer sprint ring, classic 4-way D-Pads, and 4-key WASD clusters for PC titles.",
                    tag = "MOVEMENT",
                    icon = Icons.Default.Gamepad,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Touchpad & Touch Cam Area (Invisible)",
                    description = "Visible Touchpad or crystal-clear Touch Cam Area (Invisible Touchpad) for full-screen swipe camera aiming via Mouse Look or Right Stick.",
                    tag = "CAMERA",
                    icon = Icons.Default.CenterFocusStrong,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Cancel Aim Zone",
                    description = "Dedicated drop-zone paired with Drag-to-Aim buttons: slide your finger over Cancel Aim before releasing to abort firing or throwing.",
                    tag = "CANCEL AIM",
                    icon = Icons.Default.Close,
                    accent = MacroCoral
                ),
                TutorialFeatureItem(
                    title = "Layer Toggle, Radial Wheel & Screen Mirror",
                    description = "Layer Toggle switches Combat/Build/Vehicle HUDs; Radial Wheel opens a quick pie menu; Screen Mirror crops & displays live game UI (minimap, cooldowns, ammo) anywhere on screen.",
                    tag = "PRO TOOLS",
                    icon = Icons.Default.CropFree,
                    accent = MacroViolet
                )
            ),
            proTip = "You can drag any control freely with one finger—closing the + Add sheet advances automatically!"
        ),

        // 5. Layout Editor 3/7 — Multi-Layer HUD Manager, Snap Grid & Hitbox Overlay
        TutorialStep(
            id = ID_EDITOR_LAYERS_GRID_HITBOX,
            chipLabel = "Layers & Grid",
            badge = "EDITOR 3/7 • LAYERS, GRID & HITBOXES",
            title = "Multi-Layer HUD, Snap Grid & Hitbox View",
            summary = "Organize complex games into clean switchable HUD layers, snap buttons onto a precision grid, and inspect true touch hitboxes.",
            tapInstruction = "Tap Layers, Grid, or Hitbox in the top tray to try them live—then tap Next.",
            heroIcon = Icons.Default.Layers,
            accentColor = TacticalCyan,
            targetIds = listOf(
                TutorialTargetIds.EDITOR_LAYERS,
                TutorialTargetIds.EDITOR_GRID,
                TutorialTargetIds.EDITOR_HITBOXES,
                TutorialTargetIds.EDITOR_TOP_NOTCH
            ),
            primaryActionLabel = "Next: Themes & Bg",
            features = listOf(
                TutorialFeatureItem(
                    title = "Multi-Layer HUD Manager (Z-Order)",
                    description = "Create separate layers (Combat, Build, Driving, Inventory), rename them, and reorder stack priority (front/back).",
                    tag = "LAYERS",
                    icon = Icons.Default.Layers,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Layer Visibility, Lock & Default Active",
                    description = "Toggle 'Visible by Default' so secondary layers stay hidden until toggled in-game, 'Lock Layer' to stop accidental drags, and 'Hide in Editor' for clutter-free editing.",
                    tag = "LOCK / HIDE",
                    icon = Icons.Default.VisibilityOff,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Background Touchpad & Keep Switch Visible",
                    description = "Put camera Touchpads on a dedicated background layer behind buttons, and enable 'Keep Switch Visible' so your Layer Toggle button always remains reachable.",
                    tag = "PRO LAYER",
                    icon = Icons.Default.SwapHoriz,
                    accent = MacroViolet
                ),
                TutorialFeatureItem(
                    title = "Magnetic Snap Grid (4× to 32×)",
                    description = "Toggle Grid Snap and pick 4×–32× grid divisions to align clusters, skill bars, and symmetrical claw layouts with pixel accuracy.",
                    tag = "SNAP GRID",
                    icon = Icons.Default.GridOn,
                    accent = TurboAmber
                ),
                TutorialFeatureItem(
                    title = "Hitbox Overlay Visualizer",
                    description = "Tap Hitbox to outline every button's real touch detection zone in amber—making it easy to spot overlaps or cramped thumb targets.",
                    tag = "HITBOXES",
                    icon = Icons.Default.CropFree,
                    accent = MacroCoral
                )
            ),
            proTip = "Only layers marked 'Visible by Default' appear at game start—use a Layer Toggle button to flip layers mid-match!"
        ),

        // 6. Layout Editor 4/7 — Button Theme Studio, Custom Test Background & Profile Meta Info
        TutorialStep(
            id = ID_EDITOR_THEMES_BG_META,
            chipLabel = "Themes & Bg",
            badge = "EDITOR 4/7 • THEMES, SCREENSHOT & INFO",
            title = "Button Themes, Game Screenshot & Profile Info",
            summary = "Style your entire layout in one tap, drop a real game screenshot underneath for perfect alignment, and configure profile metadata.",
            tapInstruction = "Tap Theme, Bg, or Info in the top tray to explore visual customization—then tap Next.",
            heroIcon = Icons.Default.Palette,
            accentColor = MacroViolet,
            targetIds = listOf(
                TutorialTargetIds.EDITOR_THEME,
                TutorialTargetIds.EDITOR_BG,
                TutorialTargetIds.EDITOR_META,
                TutorialTargetIds.EDITOR_TOP_NOTCH
            ),
            primaryActionLabel = "Next: Quick Dock & Modes",
            features = listOf(
                TutorialFeatureItem(
                    title = "Button Theme Studio (Live Restyle)",
                    description = "Apply any built-in or Workshop Button Theme to instantly restyle all buttons (glass, neon, tactical, flat), or launch the Theme Creator to build your own.",
                    tag = "THEMES",
                    icon = Icons.Default.Palette,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Custom Test Screenshot Background (Bg)",
                    description = "Pick any screenshot from your game so you can line up buttons, sticks, and Screen Mirror crops directly over real in-game HUD elements.",
                    tag = "TEST BG",
                    icon = Icons.Default.Image,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Profile Info & Global Opacity (Info)",
                    description = "Rename your profile, set the Target Game title & Genre tag (FPS, MOBA, Action, Racing), and adjust master Global HUD Opacity.",
                    tag = "PROFILE INFO",
                    icon = Icons.Default.Edit,
                    accent = TurboAmber
                )
            ),
            proTip = "Loading a screenshot via Bg makes placing Screen Mirror windows over minimaps & cooldown bars effortless!"
        ),

        // 7. Layout Editor 5/7 — Bottom-Right ^ Quick Dock, Nudge, Mirror, Bind & All 4 Trigger Modes
        TutorialStep(
            id = ID_EDITOR_BUTTON_INSPECTOR,
            chipLabel = "Dock & Modes",
            badge = "EDITOR 5/7 • QUICK DOCK, BIND & TRIGGERS",
            title = "Bottom-Right ^ Dock, Bindings & 4 Trigger Modes",
            summary = "Tap any control on the canvas, then open the bottom-right blue ^ dock for precision nudging, mirroring, rebinding, and trigger behavior.",
            tapInstruction = "Tap the highlighted blue ^ tab in the bottom-right corner to open the Quick Dock.",
            heroIcon = Icons.Default.TouchApp,
            accentColor = TacticalCyan,
            targetIds = listOf(
                TutorialTargetIds.EDITOR_BOTTOM_INSPECTOR,
                TutorialTargetIds.EDITOR_REBIND
            ),
            primaryActionLabel = "Next: Full Style & Pro",
            features = listOf(
                TutorialFeatureItem(
                    title = "Fine-Nudge Arrows (← ↑ ↓ →)",
                    description = "Move the selected control by tiny 0.5% micro-steps for exact alignment where finger dragging is too coarse.",
                    tag = "NUDGE",
                    icon = Icons.Default.OpenWith,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Duplicate, Horizontal Mirror & Delete",
                    description = "Duplicate clones a button with all its styles; Horizontal Mirror flips a copy symmetrically to the opposite side of the screen; Delete removes it cleanly.",
                    tag = "CLONE / MIRROR",
                    icon = Icons.Default.Flip,
                    accent = MacroViolet
                ),
                TutorialFeatureItem(
                    title = "Bind: Gamepad, Mouse, Keyboard & Combos",
                    description = "Tap Bind to map any control to Xbox/PS buttons, Analog Triggers/Sticks, Mouse Clicks/Scroll, PC Keys, or Multi-Key Combo Macros.",
                    tag = "BINDING",
                    icon = Icons.Default.Repeat,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "All 4 Trigger Modes (Hold, Toggle, Turbo, Aim→Fire)",
                    description = "• Hold: active while pressed.\n• Toggle: tap once to lock ON/OFF (+ 'Disable on Other Toggle' to auto-cancel Sprint/ADS).\n• Turbo: rapid-fire repeat at custom Hz speed.\n• Aim → Fire: holds Aim while dragging finger, fires automatically on release!",
                    tag = "4 TRIGGERS",
                    icon = Icons.Default.Bolt,
                    accent = TurboAmber
                )
            ),
            proTip = "For Screen Mirror controls, a 'Region' button also appears in the dock so you can re-crop the live capture area!"
        ),

        // 8. Layout Editor 6/7 — Full Style Inspector, Custom PNG/GIF, Custom Hitboxes, Drag-to-Aim, Touchpad & Screen Mirror
        TutorialStep(
            id = ID_EDITOR_STYLE_ADVANCED,
            chipLabel = "Style & Pro",
            badge = "EDITOR 6/7 • FULL STYLE & ADVANCED TOOLS",
            title = "Shapes, PNG/GIF Icons, Hitboxes, Aim & Mirror",
            summary = "Tap Style / Setup inside the bottom dock to unlock per-control graphics, independent hitboxes, Drag-to-Aim, Touchpad tuning, and Screen Mirror shapes.",
            tapInstruction = "Tap the highlighted Style / Setup button (or blue ^ tab first) to inspect every control setting.",
            heroIcon = Icons.Default.Tune,
            accentColor = MacroCoral,
            targetIds = listOf(
                TutorialTargetIds.EDITOR_STYLE,
                TutorialTargetIds.EDITOR_BOTTOM_INSPECTOR
            ),
            primaryActionLabel = "Next: Play-Test Mode",
            features = listOf(
                TutorialFeatureItem(
                    title = "8 Shapes, Independent Width/Height & 6 Accents",
                    description = "Choose Circle, Square, Rounded, Diamond, Hexagon, Octagon, Pill, or Triangle; scale Width & Height separately; set per-button Opacity & Accent color.",
                    tag = "VISUALS",
                    icon = Icons.Default.Palette,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Custom PNG/GIF Icons (4 Texture Slots)",
                    description = "Assign custom PNG or animated GIF artwork to Normal Icon, Pressed Icon, Background Fill, and Border Stroke—with independent Image Scale & Opacity sliders.",
                    tag = "PNG / GIF",
                    icon = Icons.Default.Image,
                    accent = MacroViolet
                ),
                TutorialFeatureItem(
                    title = "Custom Hitbox & Per-Button Haptics",
                    description = "Decouple touch detection from visuals: set a larger Circle or Rectangle hitbox, shift X/Y dp offsets so fast thumbs never miss, and toggle tactile vibration.",
                    tag = "HITBOX / HAPTIC",
                    icon = Icons.Default.Vibration,
                    accent = TurboAmber
                ),
                TutorialFeatureItem(
                    title = "Drag-to-Aim on Any Button",
                    description = "Enable Drag-to-Aim on fire or skill buttons to aim the camera (Mouse Look or Right Stick, custom sensitivity & Invert Y) while holding the button—paired with Cancel Aim!",
                    tag = "DRAG-TO-AIM",
                    icon = Icons.Default.CenterFocusStrong,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Touchpad Advanced Tuning",
                    description = "Switch Mouse vs Right-Stick output, Tap-to-Click, Two-Finger Right-Click, Vertical Y-Scale, Acceleration, Smoothing, Flick Inertia, and Edge-Turn continuous spin.",
                    tag = "TOUCHPAD PRO",
                    icon = Icons.Default.Mouse,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Screen Mirror Shapes & Live Zoom",
                    description = "Crop live game HUD zones with Rectangle, Rounded, Circle/Oval, Diamond, Hexagon, or Pencil Freehand lasso—plus Zoom magnification, Opacity & Hide Underlying Visuals.",
                    tag = "SCREEN MIRROR",
                    icon = Icons.Default.CropFree,
                    accent = MacroCoral
                )
            ),
            proTip = "Tip: Use a subtle small icon with a 1.35× Custom Hitbox so your screen stays clean while your thumb hits 100% of presses!"
        ),

        // 9. Layout Editor 7/7 — Live Play-Test Mode & Telemetry
        TutorialStep(
            id = ID_EDITOR_LAYERS_AND_TEST,
            chipLabel = "Play-Test",
            badge = "EDITOR 7/7 • LIVE MULTI-TOUCH PLAY-TEST",
            title = "Test Your Entire HUD Live Before Playing",
            summary = "Switch to Play-Test Mode inside the top tray to test multi-finger combos, Layer Toggles, Drag-to-Aim, Touchpads, and real-time telemetry.",
            tapInstruction = "Tap Test inside the top tray to try your controls live—or tap Go to Game Filters to continue!",
            heroIcon = Icons.Default.PlayArrow,
            accentColor = GeForceLime,
            targetIds = listOf(
                TutorialTargetIds.EDITOR_PLAYTEST,
                TutorialTargetIds.EDITOR_TOP_NOTCH
            ),
            primaryActionLabel = "Go to Game Filters",
            features = listOf(
                TutorialFeatureItem(
                    title = "Real Multi-Touch & Live Telemetry Pill",
                    description = "Hold sticks, swipe Touch Cam Areas, and tap Turbo/Toggle buttons while watching exact input codes & touch visualizers fire live at the top.",
                    tag = "TELEMETRY",
                    icon = Icons.Default.PlayArrow,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "True Multi-Layer Behavior",
                    description = "Only default-active layers appear at start; test your Layer Toggle buttons to verify Combat/Build/Vehicle HUD switching works cleanly.",
                    tag = "LAYER TEST",
                    icon = Icons.Default.Layers,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Save & Exit Cleanly",
                    description = "Tap Edit to return to editing, Save to persist your layout, or the red Exit door to head back to your library.",
                    tag = "DONE",
                    icon = Icons.Default.Check,
                    accent = TurboAmber
                )
            ),
            proTip = "Layout Editor mastered! Tap Go to Game Filters to tour GeForce Freestyle & Authentic ReShade FX!"
        ),

        // 10. Game Filters & ReShade FX
        TutorialStep(
            id = ID_FILTERS_ENGINE_GUIDE,
            chipLabel = "Game Filters",
            badge = "STEP 10 • GAME FILTER & RESHADE FX",
            title = "Switch Between Freestyle & ReShade FX",
            summary = "Boost visibility and clarity with 3-slot GeForce Freestyle filters or stack an authentic desktop-style ReShade .ini shader pipeline.",
            tapInstruction = "Tap the highlighted ReShade FX button to see the sequential .fx shader pipeline live!",
            heroIcon = Icons.Default.AutoFixHigh,
            accentColor = GeForceLime,
            targetIds = listOf(
                TutorialTargetIds.FILTER_ENGINE_RESHADE,
                TutorialTargetIds.FILTER_ENGINE_FREESTYLE,
                TutorialTargetIds.NAV_FILTERS
            ),
            primaryActionLabel = "Next: Filter Workshop",
            features = listOf(
                TutorialFeatureItem(
                    title = "GeForce Freestyle (Slots 1–3)",
                    description = "Fast 3-slot presets featuring Sharpen+, Details HDR, Brightness/Contrast, Vibrance, Mood LUTs, and Night Mode.",
                    tag = "FREESTYLE",
                    icon = Icons.Default.Tune,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Authentic ReShade FX (.fx / .ini)",
                    description = "Stack 26 real .fx shaders (CAS, LumaSharpen, FakeHDR, Clarity, Bloom, Curves, DPX, ASCII) and reorder technique passes.",
                    tag = "RESHADE FX",
                    icon = Icons.Default.AutoFixHigh,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Real .ini Import/Export & Perf Mode",
                    description = "Import desktop ReShade .ini presets, export your own, and toggle Performance Mode or Resolution Scale to keep frame rates silky smooth.",
                    tag = "FPS & .INI",
                    icon = Icons.Default.FileUpload,
                    accent = TurboAmber
                )
            ),
            proTip = "Tap ReShade FX above right now—the tutorial automatically detects your switch!",
            autoAdvanceEvent = TutorialEvent.FILTER_ENGINE_SWITCHED
        ),

        // 11. Filter Workshop & Compare
        TutorialStep(
            id = ID_FILTERS_WORKSHOP_PREVIEW,
            chipLabel = "Filter Workshop",
            badge = "STEP 11 • LIVE COMPARE & FILTER WORKSHOP",
            title = "Split-Screen Compare & Preset Workshop",
            summary = "Drag the live Before/After divider, enable a custom hip-fire Crosshair, or install creator Filter & ReShade presets with real screenshots.",
            tapInstruction = "Tap the highlighted Open Workshop button to browse community Game Filters & ReShade presets!",
            heroIcon = Icons.Default.Storefront,
            accentColor = TacticalCyan,
            targetIds = listOf(
                TutorialTargetIds.FILTER_OPEN_WORKSHOP,
                TutorialTargetIds.FILTER_COMPARE
            ),
            primaryActionLabel = "Open Filter Workshop",
            features = listOf(
                TutorialFeatureItem(
                    title = "Filter & ReShade Preset Workshop",
                    description = "Inspect creator-uploaded preview screenshots and install Freestyle or ReShade .ini looks in a single tap.",
                    tag = "WORKSHOP",
                    icon = Icons.Default.Storefront,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Before/After Compare & Crosshair",
                    description = "Toggle Compare on the live GPU canvas and open the Crosshair tab to design a custom hip-fire reticle.",
                    tag = "PREVIEW",
                    icon = Icons.Default.Compare,
                    accent = TurboAmber
                )
            ),
            proTip = "Tap Open Workshop to jump straight into the Community Hub!"
        ),

        // 12. Community Workshop, Cloud Sync & Claim Tutorial Reward
        TutorialStep(
            id = ID_WORKSHOP_FINISH,
            chipLabel = "Finish",
            badge = "STEP 12 • ALL SET!",
            title = "Community Hub, Cloud Sync & Rewards",
            summary = "You've mastered every XenosPad tool—from all 11 Layout Editor controls & ReShade FX to the Community Workshop!",
            tapInstruction = "Tap Finish below to return to the Main Menu (and claim your Tutorial Completion Reward if active)!",
            heroIcon = Icons.Default.CloudDone,
            accentColor = MacroCoral,
            targetIds = emptyList(),
            primaryActionLabel = "Finish & Main Menu",
            features = listOf(
                TutorialFeatureItem(
                    title = "One-Tap Community Installs",
                    description = "Download Button Themes, App Themes, Layouts with live Test Mode, and ReShade/Freestyle Presets straight to your library.",
                    tag = "COMMUNITY",
                    icon = Icons.Default.AutoAwesome,
                    accent = GeForceLime
                ),
                TutorialFeatureItem(
                    title = "Daily Login Calendar & Cloud Sync",
                    description = "Sign in with Google to sync profiles across devices, claim Daily Login Calendar rewards on the Main Menu, and unlock exclusive cosmetics.",
                    tag = "REWARDS",
                    icon = Icons.Default.CloudDone,
                    accent = TacticalCyan
                ),
                TutorialFeatureItem(
                    title = "Replay Anytime",
                    description = "Open Settings → Tutorial whenever you want to return to the Main Menu and review any Layout Editor or Filter feature.",
                    tag = "REPLAY",
                    icon = Icons.Default.Speed,
                    accent = TurboAmber
                )
            ),
            proTip = "Have fun playing! Tap Finish to head back to the Main Menu."
        )
    )
}

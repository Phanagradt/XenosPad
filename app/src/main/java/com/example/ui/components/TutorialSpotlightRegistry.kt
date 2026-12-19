package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Live interactive events emitted by real app screens so the guided spotlight tutorial
 * can automatically detect when the user performs an action themselves and advance.
 */
enum class TutorialEvent {
    EDITOR_TOP_DRAWER_OPENED,
    EDITOR_ADD_OPENED,
    EDITOR_ADD_CLOSED,
    EDITOR_LAYERS_OPENED,
    EDITOR_THEME_OPENED,
    EDITOR_INSPECTOR_OPENED,
    EDITOR_STYLE_OPENED,
    EDITOR_PLAYTEST_TOGGLED,
    FILTER_ENGINE_SWITCHED
}

data class TutorialEventRecord(
    val event: TutorialEvent,
    val seq: Long
)

/**
 * Tracks on-screen bounding rectangles of real UI controls tagged with [Modifier.tutorialTarget]
 * and receives real-time user interaction events during the guided walkthrough.
 */
@Stable
class TutorialSpotlightRegistry {
    val targets = mutableStateMapOf<String, Rect>()

    private var nextSeq: Long = 1L

    var lastEvent by mutableStateOf<TutorialEventRecord?>(null)
        private set

    fun register(id: String, bounds: Rect) {
        if (bounds.width > 1f && bounds.height > 1f) {
            targets[id] = bounds
        }
    }

    fun unregister(id: String) {
        targets.remove(id)
    }

    fun notifyEvent(event: TutorialEvent) {
        lastEvent = TutorialEventRecord(event = event, seq = nextSeq++)
    }

    fun clearEvent() {
        lastEvent = null
    }

    /**
     * Picks the first candidate target ID whose bounding box is currently laid out and visible
     * within the root viewport. Supports fallback lists (e.g., highlight a tool inside a drawer
     * if open, otherwise highlight the drawer's toggle handle).
     */
    fun resolveFirstVisible(
        candidateIds: List<String>,
        rootWidth: Float,
        rootHeight: Float
    ): Pair<String, Rect>? {
        if (rootWidth <= 1f || rootHeight <= 1f) return null
        for (id in candidateIds) {
            val rect = targets[id] ?: continue
            if (rect.width <= 1f || rect.height <= 1f) continue
            val visibleHorizontally = rect.right > 0f && rect.left < rootWidth
            val visibleVertically = rect.bottom > 0f && rect.top < rootHeight
            if (visibleHorizontally && visibleVertically) {
                return id to rect
            }
        }
        return null
    }
}

val LocalTutorialRegistry = staticCompositionLocalOf<TutorialSpotlightRegistry?> { null }

/**
 * Registers this composable's live screen coordinates for the interactive spotlight tutorial.
 * Zero overhead when no [LocalTutorialRegistry] is provided.
 */
@Composable
fun Modifier.tutorialTarget(id: String): Modifier {
    val registry = LocalTutorialRegistry.current ?: return this
    DisposableEffect(registry, id) {
        onDispose {
            registry.unregister(id)
        }
    }
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            registry.register(id, coords.boundsInRoot())
        }
    }
}

/**
 * Pure positioning and transition helpers so the coach card never covers the highlighted button
 * and route transitions never cause forward/backward bouncing loops.
 */
object TutorialSpotlightLayout {
    fun chooseCardAlignment(targetRect: Rect?, rootHeight: Float): Alignment {
        if (targetRect == null || rootHeight <= 1f) return Alignment.BottomCenter
        val targetCenterY = (targetRect.top + targetRect.bottom) * 0.5f
        return if (targetCenterY < rootHeight * 0.48f) {
            Alignment.BottomCenter
        } else {
            Alignment.TopCenter
        }
    }

    /**
     * Computes whether an ACTUAL route transition (never a stale route before navigation settles)
     * should auto-advance the tutorial to a new step ID.
     */
    fun nextStepIdOnRouteTransition(
        currentStepId: String,
        previousRoute: String?,
        currentRoute: String?
    ): String? {
        if (currentRoute == null || currentRoute == previousRoute) return null
        return when (currentStepId) {
            TutorialGuideSteps.ID_WELCOME_MAIN_MENU -> when {
                currentRoute == "profiles" -> TutorialGuideSteps.ID_PROFILES_OPEN_EDITOR
                currentRoute.startsWith("editor/") -> TutorialGuideSteps.ID_EDITOR_OPEN_NOTCH
                else -> null
            }
            TutorialGuideSteps.ID_PROFILES_OPEN_EDITOR -> {
                if (currentRoute.startsWith("editor/")) {
                    TutorialGuideSteps.ID_EDITOR_OPEN_NOTCH
                } else {
                    null
                }
            }
            TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST -> {
                if (previousRoute?.startsWith("editor/") == true && !currentRoute.startsWith("editor/")) {
                    TutorialGuideSteps.ID_FILTERS_ENGINE_GUIDE
                } else {
                    null
                }
            }
            TutorialGuideSteps.ID_FILTERS_WORKSHOP_PREVIEW -> {
                if (currentRoute.startsWith("workshop/")) {
                    TutorialGuideSteps.ID_WORKSHOP_FINISH
                } else {
                    null
                }
            }
            else -> null
        }
    }
}

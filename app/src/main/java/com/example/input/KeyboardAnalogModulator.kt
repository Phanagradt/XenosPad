package com.example.input

import android.view.KeyEvent
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Pure-keyboard 360-degree analog movement modulator for W/A/S/D.
 *
 * Uses a radial deadzone (preserving continuous 360-degree steering angles without cardinal snapping)
 * and a first-order Sigma-Delta (error-diffusion) PWM accumulator so games like Dead by Daylight
 * receive smooth, continuous multi-direction movement (>8 directions) using ONLY pure keyboard
 * W/A/S/D key events — completely eliminating controller-to-keyboard HUD prompt flickering.
 *
 * Angle compensation accounts for standard game-engine diagonal normalization (1/sqrt(2)):
 * holding the major axis continuously while modulating the minor axis at duty
 * `p = r / (SQRT1_2 + r * (1 - SQRT1_2))` where `r = |minor| / |major| = tan(theta)`
 * produces an exact time-averaged heading angle `theta` across the full 360-degree circle.
 */
object KeyboardAnalogModulator {

    private const val SQRT1_2 = 0.70710677f
    private const val CARDINAL_SNAP = 0.035f
    private const val DIAGONAL_SNAP = 0.965f
    private const val FULL_SPEED_RING = 0.40f
    private const val MIN_INNER_DUTY_SCALE = 0.30f

    data class DutyVector(
        val adjX: Float = 0f,
        val adjY: Float = 0f,
        val dutyW: Float = 0f,
        val dutyS: Float = 0f,
        val dutyA: Float = 0f,
        val dutyD: Float = 0f
    ) {
        val isIdle: Boolean
            get() = dutyW <= 0f && dutyS <= 0f && dutyA <= 0f && dutyD <= 0f
    }

    /**
     * Converts raw circular stick deflection `(rawX, rawY)` into radial-deadzone-adjusted
     * stick coordinates and continuous per-key duty cycles in `[0f, 1f]`.
     */
    fun computeDuty(
        rawX: Float,
        rawY: Float,
        deadzone: Float,
        sensitivity: Float,
        active: Boolean
    ): DutyVector {
        if (!active) return DutyVector()
        val dz = deadzone.coerceIn(0.02f, 0.45f)
        val mag = hypot(rawX.toDouble(), rawY.toDouble()).toFloat()
        if (mag <= dz || mag < 1e-5f) return DutyVector()

        val normMag = ((mag - dz) / (1f - dz).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val curvedMag = (normMag * sensitivity.coerceIn(0.4f, 2.5f)).coerceIn(0f, 1f)
        val ux = rawX / mag
        val uy = rawY / mag
        val adjX = (ux * curvedMag).coerceIn(-1f, 1f)
        val adjY = (uy * curvedMag).coerceIn(-1f, 1f)

        val ax = abs(ux)
        val ay = abs(uy)
        val major = max(ax, ay).coerceAtLeast(1e-5f)
        val minor = if (ax >= ay) ay else ax
        val ratio = (minor / major).coerceIn(0f, 1f)

        // Exact diagonal-normalization compensated minor duty for normalized WASD engines
        val rawMinorDuty = ratio / (SQRT1_2 + ratio * (1f - SQRT1_2))
        val snappedMinorDuty = when {
            rawMinorDuty < CARDINAL_SNAP -> 0f
            rawMinorDuty > DIAGONAL_SNAP -> 1f
            else -> rawMinorDuty.coerceIn(0f, 1f)
        }

        // Full-speed steering in outer ring; smooth micro-walk feathering inside inner ring
        val speedScale = if (curvedMag >= FULL_SPEED_RING) {
            1f
        } else {
            (curvedMag / FULL_SPEED_RING).coerceIn(MIN_INNER_DUTY_SCALE, 1f)
        }

        val majorDuty = speedScale
        val minorDuty = (snappedMinorDuty * speedScale).coerceIn(0f, 1f)

        val dutyX = if (ax >= ay) majorDuty else minorDuty
        val dutyY = if (ay >= ax) majorDuty else minorDuty

        return DutyVector(
            adjX = adjX,
            adjY = adjY,
            dutyW = if (uy < 0f) dutyY else 0f,
            dutyS = if (uy > 0f) dutyY else 0f,
            dutyA = if (ux < 0f) dutyX else 0f,
            dutyD = if (ux > 0f) dutyX else 0f
        )
    }

    /**
     * Stateful first-order Sigma-Delta tick stepper for a single keyboard analog stick.
     * Emits only key transitions (no redundant DOWN events) and guarantees SOCD cleanup
     * (releases opposite direction before pressing new direction).
     */
    class Stepper {
        private var accX: Float = 0f
        private var accY: Float = 0f
        private var lastDirX: Int = 0 // -1 = A, 0 = neutral, +1 = D
        private var lastDirY: Int = 0 // -1 = W, 0 = neutral, +1 = S

        /**
         * Advances one modulation tick (~16ms) and returns the exact set of W/A/S/D keycodes
         * that should currently be held down on this tick.
         */
        fun step(duty: DutyVector): Set<Int> {
            if (duty.isIdle) {
                reset()
                return emptySet()
            }

            val targetDirX = when {
                duty.dutyD > 0f -> 1
                duty.dutyA > 0f -> -1
                else -> 0
            }
            val targetDirY = when {
                duty.dutyS > 0f -> 1
                duty.dutyW > 0f -> -1
                else -> 0
            }

            if (targetDirX != lastDirX) {
                accX = 0f
                lastDirX = targetDirX
            }
            if (targetDirY != lastDirY) {
                accY = 0f
                lastDirY = targetDirY
            }

            val keys = mutableSetOf<Int>()

            val magDutyX = max(duty.dutyA, duty.dutyD)
            val fireX = when {
                magDutyX <= 0f -> {
                    accX = 0f
                    false
                }
                magDutyX >= 0.999f -> {
                    accX = 0f
                    true
                }
                else -> {
                    accX += magDutyX
                    if (accX >= 1f) {
                        accX -= 1f
                        true
                    } else {
                        false
                    }
                }
            }
            if (fireX) {
                if (targetDirX > 0) keys += KeyEvent.KEYCODE_D else if (targetDirX < 0) keys += KeyEvent.KEYCODE_A
            }

            val magDutyY = max(duty.dutyW, duty.dutyS)
            val fireY = when {
                magDutyY <= 0f -> {
                    accY = 0f
                    false
                }
                magDutyY >= 0.999f -> {
                    accY = 0f
                    true
                }
                else -> {
                    accY += magDutyY
                    if (accY >= 1f) {
                        accY -= 1f
                        true
                    } else {
                        false
                    }
                }
            }
            if (fireY) {
                if (targetDirY > 0) keys += KeyEvent.KEYCODE_S else if (targetDirY < 0) keys += KeyEvent.KEYCODE_W
            }

            return keys
        }

        fun reset() {
            accX = 0f
            accY = 0f
            lastDirX = 0
            lastDirY = 0
        }
    }
}

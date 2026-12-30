package com.nghiabuoi

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GestureResultCallback
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import kotlin.math.hypot

class AimAccessibilityService : AccessibilityService() {

    companion object {
        var instance: AimAccessibilityService? = null

        // Calibrate — offset tâm ngắm
        var aimOffsetX = 0f
        var aimOffsetY = 0f

        // Cờ bật/tắt 3 fix
        var fixRungEnabled      = false
        var fixRecoilEnabled    = false
        var fixOvershootEnabled = false

        // Headshot engine state
        private var lastShot = 0L
        private var isAiming = false
        private var correctionTries = 0

        private const val DELAY_MS     = 6L
        private const val DURATION_MS  = 10L
        private const val CORRECT_MS   = 6L
        private const val DEADZONE     = 0.3f
        private const val MAX_CORRECT  = 3

        // Fix Rung state
        private var basePitch = 0f
        private var baseYaw   = 0f
        private var hasBase   = false
        private val rungHistory = ArrayDeque<Float>(8)
        private const val RUNG_DEADZONE = 0.15f
        private const val RUNG_GAIN     = 100f
        private const val RUNG_SMOOTH   = 6

        // Fix Recoil state
        private var lastQw = 1f; private var lastQx = 0f
        private var lastQy = 0f; private var lastQz = 0f
        private var hasQuat = false
        private var recoilAccumY = 0f
        private const val RECOIL_DECAY = 0.85f
        private const val RECOIL_SNAP  = 40f
        private const val RECOIL_GAIN  = 200f
        private const val RECOIL_MIN   = 0.02f
        private const val RECOIL_MAX   = 0.5f

        private const val OVERSHOOT_TOL = 1f
        private const val OVERSHOOT_FACTOR = 0.05f
    }

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun calibrate(sw: Int, sh: Int, gameCx: Float, gameCy: Float) {
        aimOffsetX = gameCx - sw / 2f
        aimOffsetY = gameCy - sh / 2f
    }

    fun resetAll() {
        lastShot = 0L
        isAiming = false
        correctionTries = 0
        hasBase = false
        hasQuat = false
        recoilAccumY = 0f
        rungHistory.clear()
    }

    // ══════════════ FIX RUNG ══════════════
    private fun fixRung(pitch: Float, yaw: Float): Pair<Float, Float> {
        if (!hasBase) { basePitch = pitch; baseYaw = yaw; hasBase = true; return 0f to 0f }
        val dp = pitch - basePitch
        val dy = yaw   - baseYaw
        val outX = if (kotlin.math.abs(dy) < RUNG_DEADZONE) -dy * RUNG_GAIN else 0f
        val outY = if (kotlin.math.abs(dp) < RUNG_DEADZONE) -dp * RUNG_GAIN else 0f
        rungHistory.addLast(outY)
        if (rungHistory.size > RUNG_SMOOTH) rungHistory.removeFirst()
        return outX to rungHistory.average().toFloat()
    }

    // ══════════════ FIX RECOIL ══════════════
    private fun fixRecoil(qw: Float, qx: Float, qy: Float, qz: Float): Float {
        if (!hasQuat) {
            lastQw = qw; lastQx = qx; lastQy = qy; lastQz = qz
            hasQuat = true; return 0f
        }
        val dW = qw - lastQw; val dX = qx - lastQx
        val dY = qy - lastQy; val dZ = qz - lastQz
        lastQw = qw; lastQx = qx; lastQy = qy; lastQz = qz
        val mag = kotlin.math.sqrt(dW*dW + dX*dX + dY*dY + dZ*dZ)
        if (mag > RECOIL_MIN && mag < RECOIL_MAX) {
            val px = (mag * RECOIL_GAIN).coerceAtMost(RECOIL_SNAP)
            recoilAccumY = (recoilAccumY + px).coerceAtMost(200f)
        }
        recoilAccumY *= RECOIL_DECAY
        if (recoilAccumY < 0.5f) recoilAccumY = 0f
        return recoilAccumY
    }

    // ══════════════ FIX LỐ TÂM ══════════════
    private fun fixOvershoot(curX: Float, curY: Float, tgtX: Float, tgtY: Float): Pair<Float, Float> {
        val dx = tgtX - curX
        val dy = tgtY - curY
        val dist = hypot(dx, dy)
        if (dist < OVERSHOOT_TOL) return 0f to 0f
        val maxAllowed = OVERSHOOT_TOL + dist * OVERSHOOT_FACTOR
        return if (dist > maxAllowed) dx to dy else 0f to 0f
    }

    /**
     * HEADSHOT 99999% — kéo thẳng tức thì vào đầu địch.
     * Có 3 fix: Rung / Recoil / Lố tâm + correction loop.
     */
    fun shootHead(
        tx: Float, ty: Float,
        sw: Int, sh: Int,
        camPitch: Float = 0f, camYaw: Float = 0f,
        qw: Float = 1f, qx: Float = 0f, qy: Float = 0f, qz: Float = 0f,
        onDone: (() -> Unit)? = null
    ) {
        if (isAiming) return
        val now = System.currentTimeMillis()
        if (now - lastShot < DELAY_MS) return
        lastShot = now
        isAiming = true
        correctionTries = 0

        var adjX = tx
        var adjY = ty

        if (fixRungEnabled) {
            val (rx, ry) = fixRung(camPitch, camYaw)
            adjX += rx; adjY += ry
        }
        if (fixRecoilEnabled) {
            adjY += fixRecoil(qw, qx, qy, qz)
        }

        val cx = sw / 2f + aimOffsetX
        val cy = sh / 2f + aimOffsetY

        dragAndVerify(cx, cy, adjX, adjY, DURATION_MS) {
            if (fixOvershootEnabled) {
                val (ox, oy) = fixOvershoot(adjX, adjY, tx, ty)
                if (ox != 0f || oy != 0f) {
                    dragAndVerify(adjX, adjY, tx, ty, CORRECT_MS) {
                        isAiming = false
                        onDone?.invoke()
                    }
                    return@dragAndVerify
                }
            }
            isAiming = false
            onDone?.invoke()
        }
    }

    private fun dragAndVerify(
        curX: Float, curY: Float,
        tx: Float, ty: Float,
        durMs: Long,
        finish: () -> Unit
    ) {
        val dx = tx - curX
        val dy = ty - curY
        val dist = hypot(dx, dy)

        if (dist < DEADZONE) { finish(); return }
        if (correctionTries >= MAX_CORRECT) { finish(); return }
        correctionTries++

        val path = Path().apply {
            moveTo(curX, curY)
            lineTo(curX + dx, curY + dy)   // thẳng tuyệt đối
        }
        val gd = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durMs))
            .build()

        dispatchGesture(gd, object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                dragAndVerify(curX + dx, curY + dy, tx, ty, CORRECT_MS, finish)
            }
            override fun onCancelled(g: GestureDescription?) {
                finish()
            }
        }, null)
    }
}

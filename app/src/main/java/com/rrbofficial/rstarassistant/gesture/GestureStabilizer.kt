package com.rrbofficial.rstarassistant.gesture

/**
 * Fast one-shot recognition: a confident >=90% frame is immediate; >=75% needs
 * two consecutive matching frames. Never waits for 100% or a timed hold.
 * A new command requires a release, not just a fluctuating class prediction.
 */
class GestureStabilizer(
    private val threshold: Float = .75f,
    private val immediateThreshold: Float = .90f
) {
    private var candidate: GestureType? = null
    private var last = Long.MIN_VALUE
    private var count = 0
    private var latched = false
    private var released = -1L

    fun reset() {
        candidate = null; last = Long.MIN_VALUE; count = 0
        latched = false; released = -1
    }

    fun update(prediction: GesturePrediction, now: Long): GestureType? {
        val type = prediction.type?.takeIf { prediction.score.isFinite() && prediction.score >= threshold }
        if (latched) {
            if (type == null) {
                if (released < 0) released = now
                if (now - released >= 300) reset()
            } else released = -1
            return null
        }
        if (type == null) {
            candidate = null; count = 0; last = Long.MIN_VALUE
            return null
        }
        if (candidate != type || now <= last || now - last > 700) {
            candidate = type; count = 1
        } else count++
        last = now
        if (prediction.score >= immediateThreshold || count >= 2) {
            latched = true
            return type
        }
        return null
    }
}

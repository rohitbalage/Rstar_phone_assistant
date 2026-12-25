package com.rrbofficial.rstarassistant.gesture

import org.junit.Assert.*
import org.junit.Test

class GestureStabilizerTest {
    @Test fun highConfidenceFiresImmediatelyBelow100Percent() {
        val s = GestureStabilizer()
        assertEquals(GestureType.FIST, s.update(GesturePrediction(GestureType.FIST, .91f), 0))
        assertNull(s.update(GesturePrediction(GestureType.FIST, .99f), 100))
        assertNull(s.update(GesturePrediction(GestureType.PALM, .99f), 200))
    }
    @Test fun mediumConfidenceUsesTwoMatchingFramesOnly() {
        val s = GestureStabilizer()
        val match = GesturePrediction(GestureType.PALM, .78f)
        assertNull(s.update(match, 100))
        assertEquals(GestureType.PALM, s.update(match, 180))
        assertNull(s.update(match, 260))
    }
    @Test fun releaseAllowsOneNewCommand() {
        val s = GestureStabilizer()
        val fist = GesturePrediction(GestureType.FIST, .95f)
        val noHand = GesturePrediction(null, 0f)
        assertEquals(GestureType.FIST, s.update(fist, 0))
        assertNull(s.update(noHand, 100))
        assertNull(s.update(noHand, 410))
        assertEquals(GestureType.FIST, s.update(fist, 500))
    }
    @Test fun uncertaintyAndFrameGapsResetMediumMatch() {
        val s = GestureStabilizer()
        val match = GesturePrediction(GestureType.POINT, .79f)
        assertNull(s.update(match, 0))
        assertNull(s.update(match, 900))
        assertNull(s.update(GesturePrediction(GestureType.POINT, .4f), 1000))
        assertNull(s.update(match, 1100))
        assertEquals(GestureType.POINT, s.update(match, 1200))
    }
    @Test fun differentClassDoesNotConfirmMediumMatch() {
        val s = GestureStabilizer()
        assertNull(s.update(GesturePrediction(GestureType.PALM, .8f), 10))
        assertNull(s.update(GesturePrediction(GestureType.POINT, .8f), 90))
        assertEquals(GestureType.POINT, s.update(GesturePrediction(GestureType.POINT, .8f), 170))
    }
    @Test fun allModelLabelsAreMapped() {
        assertEquals(7, GestureType.entries.size)
        assertNull(GestureType.fromModel("None"))
        assertEquals(GestureType.VICTORY, GestureType.fromModel("Victory"))
    }
}

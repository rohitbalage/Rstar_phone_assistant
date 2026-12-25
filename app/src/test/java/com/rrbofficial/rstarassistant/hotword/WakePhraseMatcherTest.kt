package com.rrbofficial.rstarassistant.hotword

import org.junit.Assert.*
import org.junit.Test

class WakePhraseMatcherTest {
    @Test fun aliasesAndPunctuation() {
        for (phrase in listOf("Hey R Star", "hey  are star", "hey our star", "Hey Rstar!", "hey r-star"))
            assertTrue(phrase, WakePhraseMatcher.matches(phrase))
    }
    @Test fun unrelatedSpeechAndDistractorsDoNotActivate() {
        for (phrase in listOf("please hey r star now", "star", "[unk] hey r star",
            "hey rock star", "hey google", "hey a star", "hey all star", "[unk]")) {
            assertFalse(phrase, WakePhraseMatcher.matches(phrase))
        }
        assertTrue("hey rock star" in WakePhraseMatcher.recognizerGrammar)
    }
    @Test fun confirmsLivePhraseBeforeFinal() {
        val gate = WakePhraseGate()
        assertFalse(gate.update("hey", false))
        assertFalse(gate.update("hey are star", false))
        assertTrue(gate.update("hey are star", false))
        assertFalse(gate.update("hey are star", true))
    }
    @Test fun finalPhraseDoesNotRequirePartialOrConfidence() {
        assertTrue(WakePhraseGate().update("hey our star", true))
    }
    @Test fun unstablePartialDoesNotAccumulate() {
        val gate = WakePhraseGate()
        assertFalse(gate.update("hey r star", false))
        assertFalse(gate.update("hey rock star", false))
        assertFalse(gate.update("hey r star", false))
        assertTrue(gate.update("hey r star", false))
    }
}

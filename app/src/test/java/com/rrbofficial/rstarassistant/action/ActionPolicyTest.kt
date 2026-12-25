package com.rrbofficial.rstarassistant.action
import org.junit.Assert.*
import org.junit.Test
class ActionPolicyTest {
    @Test fun lockedScreenBlocksPrivateActions() {
        for (a in listOf(ActionType.OPEN_APP, ActionType.OPEN_SMS, ActionType.OPEN_YOUTUBE,
            ActionType.START_RECORDING, ActionType.OPEN_WIFI_SETTINGS, ActionType.OPEN_BLUETOOTH_SETTINGS, ActionType.LOCK_PHONE))
            assertTrue(ActionPolicy.requiresUnlock(a, true))
        assertFalse(ActionPolicy.requiresUnlock(ActionType.UNLOCK_PHONE, true))
        assertFalse(ActionPolicy.requiresUnlock(ActionType.OPEN_CAMERA, true))
    }
    @Test fun unlockedUsesNormalAndroidPermissions() {
        for(a in ActionType.entries) assertFalse(ActionPolicy.requiresUnlock(a, false))
    }
}

package com.rrbofficial.rstarassistant.action

object ActionPolicy {
    private val lockedAllowed = setOf(ActionType.NONE, ActionType.OPEN_CAMERA, ActionType.SILENT,
        ActionType.VIBRATE, ActionType.NORMAL, ActionType.VOLUME_UP, ActionType.VOLUME_DOWN,
        ActionType.FLASHLIGHT_ON, ActionType.FLASHLIGHT_OFF, ActionType.UNLOCK_PHONE)
    fun requiresUnlock(action: ActionType, locked: Boolean) = locked && action !in lockedAllowed
}

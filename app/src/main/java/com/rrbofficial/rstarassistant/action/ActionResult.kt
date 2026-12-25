package com.rrbofficial.rstarassistant.action

import android.content.Intent
sealed interface ActionResult {
    data class Message(val text: String) : ActionResult
    data class Launch(val intent: Intent) : ActionResult
    data object Unlock : ActionResult
    data object ConfirmRecording : ActionResult
}

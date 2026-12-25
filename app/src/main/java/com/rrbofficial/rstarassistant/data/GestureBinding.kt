package com.rrbofficial.rstarassistant.data

import com.rrbofficial.rstarassistant.action.ActionType
data class GestureBinding(val action: ActionType = ActionType.NONE, val packageName: String? = null)

package com.rrbofficial.rstarassistant.gesture

enum class GestureType(val modelLabel: String, val title: String) {
    FIST("Closed_Fist", "Closed fist"), PALM("Open_Palm", "Open palm"),
    POINT("Pointing_Up", "Point up"), THUMB_DOWN("Thumb_Down", "Thumb down"),
    THUMB_UP("Thumb_Up", "Thumb up"), VICTORY("Victory", "Victory"),
    LOVE("ILoveYou", "I love you");
    companion object { fun fromModel(label: String) = entries.firstOrNull { it.modelLabel == label } }
}
data class HandPoint(val x: Float, val y: Float)
data class GesturePrediction(
    val type: GestureType?,
    val score: Float,
    val landmarks: List<HandPoint> = emptyList()
)

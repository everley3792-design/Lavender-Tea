package com.springrain.wintergreen.domain.engine

/** 領域層對「系統通知與音效提示」的抽象，由 Android 層實作。 */
interface InteractionNotifier {
    enum class Cue { MESSAGE, LIKE, NOTIFY, CRYSTAL }
    fun cue(cue: Cue)
    fun notifyFromVeil(title: String, body: String, route: String?)
}

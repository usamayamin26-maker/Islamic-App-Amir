package com.jhw.noorquran.analytics

import com.jhw.noorquran.BuildConfig

/**
 * Screens, buttons and popups, as in the other JH apps (full list: docs/FirebaseEvents.md). Firebase allows 500
 * distinct event names per app, so screens, buttons and popups share one event each and are told apart by params:
 * a new button is a new `button` value, never a new event name.
 *
 * Only fixed names: never what the user typed, a place, a search, a zakat figure, or which ayah, dua or hadith.
 */
object AppEvents {

    private const val SCREEN_VIEW = "screen_view" // Firebase's own event, so its screen reports work.
    private const val BUTTON_CLICK = "button_click"
    private const val POPUP_SHOWN = "popup_shown"

    /** The screen last reported by [screen]. */
    @Volatile
    var currentScreen: String? = null
        private set

    /**
     * The user is on [name]. The same screen twice in a row counts once, so a recreate, or coming
     * back from an ad or the background, sends nothing.
     */
    fun screen(name: String, vararg params: Pair<String, Any?>) {
        if (name == currentScreen) return
        currentScreen = name
        log(SCREEN_VIEW, "screen_name" to name, *params)
    }

    /** A tap on [button] of the current screen. */
    fun tap(button: String, vararg params: Pair<String, Any?>) = click(currentScreen ?: "unknown", button, *params)

    /** A tap on [button] of [screen]: a popup's name, the bottom bar or the mini player. */
    fun click(screen: String, button: String, vararg params: Pair<String, Any?>) =
        log(BUTTON_CLICK, "screen" to screen, "button" to button, *params)

    /** A dialog appeared over the current screen. */
    fun popup(name: String, vararg params: Pair<String, Any?>) =
        log(POPUP_SHOWN, "popup" to name, "screen" to currentScreen, *params)

    private fun log(event: String, vararg params: Pair<String, Any?>) =
        AppAnalytics.log(event, mapOf("app_version" to BuildConfig.VERSION_NAME, *params))
}

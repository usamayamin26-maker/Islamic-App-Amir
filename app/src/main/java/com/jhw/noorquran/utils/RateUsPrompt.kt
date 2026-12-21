package com.jhw.noorquran.utils

/**
 * When the automatic Rate Us sheet may show. Plain Kotlin (unit tested); [RateUs] is the Android side. The same as in the other JH apps.
 *
 *  - Every [onSuccess] adds 1 to a saved counter. Once it reaches the remote value the sheet is due,
 *    and showing it ([onShown]) sets the counter back to 0.
 *  - One auto sheet per session. A session starts in SplashActivity ([startSession]), not with the
 *    process, which can outlive many app opens.
 *  - Auto sheet closed without a rating: one more sheet on that session's exit ([isExitDue]).
 *  - Once the user has rated, from anywhere, neither shows again.
 *
 * Call from the main thread.
 */
class RateUsPrompt(private val store: Store, private val config: () -> Config) {

    /** Kept across launches. */
    interface Store {
        var count: Int
        var rated: Boolean
    }

    /** Remote values. [autoOn] false turns the exit sheet off too. */
    data class Config(val autoOn: Boolean = true, val afterCount: Int = DEFAULT_COUNT, val exitOn: Boolean = true)

    /** Where the sheet was opened from. Its lower case name is the analytics value. */
    enum class Trigger { AUTO, EXIT }

    private var pending = false
    private var autoShown = false
    private var autoDeclined = false
    private var exitShown = false

    /** A new app open: the session flags start over; the counter and rated stay. */
    fun startSession() {
        pending = false
        autoShown = false
        autoDeclined = false
        exitShown = false
    }

    /** One more success. The sheet may now be due ([isAutoDue]). */
    fun onSuccess() {
        if (store.rated) return
        store.count += 1
        if (store.count >= config().afterCount.coerceAtLeast(1)) pending = true
    }

    /** The auto sheet is waiting for a safe moment; stays true until it shows or the session ends. */
    fun isAutoDue(): Boolean = pending && !autoShown && !store.rated && config().autoOn

    /** Back on Home should ask once more before the normal exit. */
    fun isExitDue(): Boolean {
        if (!autoDeclined || exitShown || store.rated) return false
        val config = config()
        return config.autoOn && config.exitOn
    }

    fun onShown(trigger: Trigger) {
        when (trigger) {
            Trigger.AUTO -> {
                autoShown = true
                pending = false
                store.count = 0
            }
            Trigger.EXIT -> exitShown = true
        }
    }

    /** Closed without a rating: Later, the x, a tap outside or system back. */
    fun onDeclined(trigger: Trigger) {
        if (trigger == Trigger.AUTO) autoDeclined = true
    }

    /** The rate button was pressed, whatever the stars, or the row in Settings. */
    fun onRated() {
        store.rated = true
    }

    companion object {
        const val DEFAULT_COUNT = 3

        /** Stars from which the Play Store opens; fewer asks for feedback. */
        const val PLAY_STORE_MIN_STARS = 4
    }
}

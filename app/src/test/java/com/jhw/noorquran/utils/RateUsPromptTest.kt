package com.jhw.noorquran.utils

import com.jhw.noorquran.utils.RateUsPrompt.Config
import com.jhw.noorquran.utils.RateUsPrompt.Trigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RateUsPromptTest {

    private class FakeStore(override var count: Int = 0, override var rated: Boolean = false) : RateUsPrompt.Store

    private val store = FakeStore()
    private var config = Config()
    private val prompt = RateUsPrompt(store) { config }

    private fun succeed(times: Int) = repeat(times) { prompt.onSuccess() }

    private fun showAutoAndDecline() {
        succeed(3)
        prompt.onShown(Trigger.AUTO)
        prompt.onDeclined(Trigger.AUTO)
    }

    @Test
    fun `due only when the counter reaches the remote value`() {
        succeed(2)
        assertFalse(prompt.isAutoDue())
        succeed(1)
        assertTrue(prompt.isAutoDue())
    }

    @Test
    fun `remote value 1 is due on the first success, and 0 reads as 1`() {
        config = Config(afterCount = 0)
        assertFalse(prompt.isAutoDue())
        succeed(1)
        assertTrue(prompt.isAutoDue())
    }

    @Test
    fun `counter survives a restart and goes back to 0 only when shown`() {
        succeed(2)
        val restarted = RateUsPrompt(store) { config }
        restarted.onSuccess()
        assertTrue(restarted.isAutoDue())
        assertEquals(3, store.count)
        restarted.onShown(Trigger.AUTO)
        assertEquals(0, store.count)
    }

    @Test
    fun `stays due until it can be shown`() {
        succeed(3)
        assertTrue(prompt.isAutoDue())
        succeed(1)
        assertTrue(prompt.isAutoDue())
    }

    @Test
    fun `auto sheet once per session`() {
        showAutoAndDecline()
        succeed(5)
        assertFalse(prompt.isAutoDue())
    }

    @Test
    fun `new session resets the flags, not the counter`() {
        showAutoAndDecline()
        succeed(2)
        prompt.onShown(Trigger.EXIT)

        prompt.startSession()
        assertEquals(2, store.count)
        assertFalse(prompt.isAutoDue())
        assertFalse(prompt.isExitDue())

        succeed(1)
        assertTrue(prompt.isAutoDue())
        prompt.onShown(Trigger.AUTO)
        prompt.onDeclined(Trigger.AUTO)
        assertTrue(prompt.isExitDue())
    }

    @Test
    fun `new session keeps rated`() {
        prompt.onRated()
        prompt.startSession()
        succeed(5)
        assertFalse(prompt.isAutoDue())
    }

    @Test
    fun `a missed sheet waits for the next success in a new session`() {
        succeed(3)
        prompt.startSession()
        assertFalse(prompt.isAutoDue())
        succeed(1)
        assertTrue(prompt.isAutoDue())
    }

    @Test
    fun `exit sheet only after the auto one was declined, and once`() {
        assertFalse(prompt.isExitDue())
        succeed(3)
        prompt.onShown(Trigger.AUTO)
        assertFalse(prompt.isExitDue())
        prompt.onDeclined(Trigger.AUTO)
        assertTrue(prompt.isExitDue())
        prompt.onShown(Trigger.EXIT)
        prompt.onDeclined(Trigger.EXIT)
        assertFalse(prompt.isExitDue())
    }

    @Test
    fun `rated stops both, also when rated from settings`() {
        showAutoAndDecline()
        assertTrue(prompt.isExitDue())
        prompt.onRated()
        assertTrue(store.rated)
        assertFalse(prompt.isExitDue())
        prompt.startSession()
        succeed(10)
        assertFalse(prompt.isAutoDue())
    }

    @Test
    fun `remote auto 0 turns both off`() {
        showAutoAndDecline()
        config = Config(autoOn = false)
        assertFalse(prompt.isExitDue())
        prompt.startSession()
        succeed(3)
        assertFalse(prompt.isAutoDue())
    }

    @Test
    fun `remote exit 0 turns only the exit sheet off`() {
        config = Config(exitOn = false)
        succeed(3)
        assertTrue(prompt.isAutoDue())
        prompt.onShown(Trigger.AUTO)
        prompt.onDeclined(Trigger.AUTO)
        assertFalse(prompt.isExitDue())
    }
}

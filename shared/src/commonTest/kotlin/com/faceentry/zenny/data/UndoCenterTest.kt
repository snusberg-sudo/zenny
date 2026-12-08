package com.faceentry.zenny.data

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.tab_home
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class UndoCenterTest {
    private val events = mutableListOf<String>()
    private val broken = ApiResult.Failure(ZennyError.Http(422, null))

    private fun TestScope.center() = UndoCenter(backgroundScope)

    private fun UndoCenter.offer(name: String, result: ApiResult<Unit> = ApiResult.Success(Unit)) = offer(
        Res.string.tab_home, listOf(name),
        undo = { events += "undo $name"; result },
        commit = { events += "commit $name"; result }
    )

    @Test
    fun `the action is final after five seconds`() = runTest {
        val center = center()
        center.offer("a")
        assertEquals(UndoMessage(Res.string.tab_home, listOf("a"), canUndo = true), center.message.value)

        advanceTimeBy(4_900.milliseconds)
        assertTrue(events.isEmpty())
        advanceTimeBy(200.milliseconds)

        assertEquals(listOf("commit a"), events)
        assertNull(center.message.value)
        center.undo()
        advanceTimeBy(6_000.milliseconds)
        assertEquals(listOf("commit a"), events)
    }

    @Test
    fun `undo within five seconds skips the commit`() = runTest {
        val center = center()
        center.offer("a")
        advanceTimeBy(1_000.milliseconds)

        center.undo()
        center.undo()
        advanceTimeBy(10_000.milliseconds)

        assertEquals(listOf("undo a"), events)
        assertNull(center.message.value)
    }

    @Test
    fun `a second message finishes the first`() = runTest {
        val center = center()
        center.offer("a")
        center.offer("b")
        runCurrent()

        assertEquals(listOf("commit a"), events)
        assertEquals(listOf("b"), center.message.value?.args)
        center.undo()
        runCurrent()
        assertEquals(listOf("commit a", "undo b"), events)
    }

    @Test
    fun `flush finishes what is waiting and returns only then`() = runTest {
        val center = center()
        center.offer(
            Res.string.tab_home, emptyList(),
            undo = { ApiResult.Success(Unit) },
            commit = { delay(700.milliseconds); events += "committed"; ApiResult.Success(Unit) }
        )

        center.flush()

        assertEquals(listOf("committed"), events)
        assertNull(center.message.value)
        assertEquals(700, testScheduler.currentTime)
    }

    @Test
    fun `flush also waits for a commit already under way`() = runTest {
        val center = center()
        center.offer(
            Res.string.tab_home, emptyList(),
            undo = { ApiResult.Success(Unit) },
            commit = { delay(700.milliseconds); events += "committed"; ApiResult.Success(Unit) }
        )
        center.say(Res.string.action_retry)
        runCurrent()

        center.flush()

        assertEquals(listOf("committed"), events)
    }

    @Test
    fun `a failed commit or undo says so`() = runTest {
        val center = center()
        val failed = UndoMessage(Res.string.err_generic, emptyList(), canUndo = false)

        center.offer("a", broken)
        advanceTimeBy(5_100.milliseconds)
        assertEquals(failed, center.message.value)
        advanceTimeBy(5_100.milliseconds)
        assertNull(center.message.value)

        center.offer("b", broken)
        center.undo()
        runCurrent()
        assertEquals(failed, center.message.value)
    }

    @Test
    fun `clear forgets what is waiting`() = runTest {
        val center = center()
        center.offer("a")

        center.clear()
        advanceTimeBy(6_000.milliseconds)

        assertTrue(events.isEmpty())
        assertNull(center.message.value)
    }

    @Test
    fun `leaving the caller does not stop the commit`() = runTest {
        val center = center()
        val screen = launch { center.offer("a") }
        screen.join()
        screen.cancel()

        advanceTimeBy(5_100.milliseconds)

        assertEquals(listOf("commit a"), events)
    }
}

package com.faceentry.zenny.data

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class UndoMessage(val text: StringResource, val args: List<String>, val canUndo: Boolean)

/**
 * The short message at the bottom of the screen, and the way back it offers. There is one at a time.
 * [scope] outlives screens, so leaving one never loses a commit. Use it from the main thread only.
 */
class UndoCenter(private val scope: CoroutineScope, private val window: Duration = 5.seconds) {
    private class Waiting(val undo: suspend () -> ApiResult<Unit>, val commit: suspend () -> ApiResult<Unit>)

    private val _message = MutableStateFlow<UndoMessage?>(null)
    val message: StateFlow<UndoMessage?> = _message.asStateFlow()

    private var waiting: Waiting? = null
    private var timer: Job? = null
    private val running = mutableSetOf<Job>()

    /** [commit] runs once undoing is no longer possible: the time is up, another message came, or [flush]. */
    fun offer(
        text: StringResource,
        args: List<String>,
        undo: suspend () -> ApiResult<Unit>,
        commit: suspend () -> ApiResult<Unit> = { ApiResult.Success(Unit) }
    ) = show(UndoMessage(text, args, canUndo = true), Waiting(undo, commit))

    fun say(text: StringResource, args: List<String> = emptyList()) = show(UndoMessage(text, args, canUndo = false), null)

    fun undo() {
        val taken = take() ?: return
        work(taken.undo)
    }

    /** Puts the message away early. Whatever it offered to undo is now final. */
    fun dismiss() {
        take()?.let { work(it.commit) }
    }

    /** Finishes everything, and returns once the server has answered. */
    suspend fun flush() {
        dismiss()
        running.toList().joinAll()
    }

    /** Drops what is waiting without doing it: the session it belonged to is over. */
    fun clear() {
        take()
    }

    private fun show(message: UndoMessage, next: Waiting?) {
        dismiss()
        _message.value = message
        waiting = next
        timer = scope.launch {
            delay(window)
            // Not itself to cancel any more.
            timer = null
            dismiss()
        }
    }

    private fun take(): Waiting? {
        timer?.cancel()
        timer = null
        _message.value = null
        return waiting.also { waiting = null }
    }

    /** Does [action] to the end, even if the screen that asked closes meanwhile, and says what went wrong. */
    fun work(action: suspend () -> ApiResult<Unit>) {
        val job = scope.launch { action().errorOrNull()?.let { say(it.toMessage()) } }
        running += job
        job.invokeOnCompletion { running -= job }
    }
}

package com.faceentry.zenny.data

import com.faceentry.zenny.data.remote.ApiResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Changes that are shown before the server has answered. They are sent one at a time, in order, and finish even
 * if their screen closes. One that fails is simply no longer shown. Use it from the main thread only.
 */
class WaitingEdits<T>(private val undo: UndoCenter, private val onChange: () -> Unit) {
    private class Edit<T>(val apply: (T) -> T)

    private val waiting = mutableListOf<Edit<T>>()
    private val turn = Mutex()

    /** [saved] as it will be once everything waiting is through. */
    fun on(saved: T): T = waiting.fold(saved) { value, edit -> edit.apply(value) }

    fun send(apply: (T) -> T, call: suspend () -> ApiResult<Unit>) {
        val edit = Edit(apply)
        waiting += edit
        onChange()
        undo.work {
            turn.withLock { call() }.also {
                waiting -= edit
                onChange()
            }
        }
    }
}

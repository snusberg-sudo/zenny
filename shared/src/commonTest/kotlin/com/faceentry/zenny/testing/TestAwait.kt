package com.faceentry.zenny.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

/**
 * Waits for a state that arrives from the mock engine's own threads. Runs on `Dispatchers.Default`
 * so the timeout is real time; inside `runTest` a plain `withTimeout` would use virtual time.
 */
suspend fun <T> StateFlow<T>.awaitState(predicate: (T) -> Boolean): T =
    withContext(Dispatchers.Default) { withTimeout(10.seconds) { first(predicate) } }

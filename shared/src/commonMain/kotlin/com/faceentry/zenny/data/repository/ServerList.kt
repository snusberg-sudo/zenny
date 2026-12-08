package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The app's copy of one of the server's lists. A list that was already on its way when something was saved may not
 * know about it, so it is fetched again; one that arrives after [clear] is dropped. [clear] never waits: a rejected
 * token clears from inside the very request that is fetching.
 */
internal class ServerList<T>(
    private val id: (T) -> String,
    /** Null keeps the server's order, with new ones last. */
    private val order: Comparator<T>? = null,
    private val fetch: suspend () -> ApiResult<List<T>>
) {
    /** One sign-in. Its own lock, so the next one never waits for what the last one was still fetching. */
    private class Session {
        val fetching = Mutex()
    }

    private data class Book<T>(
        val all: List<T> = emptyList(),
        /** Deleted as far as the user is concerned, whether or not the server has been told. */
        val hidden: Set<String> = emptySet(),
        val loaded: Boolean = false,
        val writes: Int = 0,
        val session: Session = Session()
    )

    private val book = MutableStateFlow(Book<T>())
    private val visible = MutableStateFlow<List<T>>(emptyList())

    /** Hidden ones are left out. */
    val items: StateFlow<List<T>> = visible.asStateFlow()

    /** With the hidden ones. */
    val all: List<T> get() = book.value.all

    private fun change(edit: (Book<T>) -> Book<T>) {
        book.update(edit)
        // Reads the book again, so whichever change comes last shows the latest.
        visible.update { book.value.let { now -> now.all.filter { id(it) !in now.hidden } } }
    }

    private fun List<T>.ordered() = if (order == null) this else sortedWith(order)

    suspend fun refresh(force: Boolean): ApiResult<Unit> {
        val session = book.value.session
        return session.fetching.withLock {
            while (true) {
                val before = book.value
                if (before.session !== session) break
                if (before.loaded && !force) return@withLock ApiResult.Success(Unit)

                val list = when (val result = fetch()) {
                    is ApiResult.Failure -> return@withLock result
                    is ApiResult.Success -> result.value.ordered()
                }
                fun Book<T>.isCurrent() = this.session === session && writes == before.writes
                var kept = false
                change { now -> now.isCurrent().let { kept = it; if (it) now.copy(all = list, loaded = true) else now } }
                if (kept) return@withLock ApiResult.Success(Unit)
            }
            ApiResult.Failure(ZennyError.Unauthorized)
        }
    }

    fun clear() = change { Book() }

    /** Something the server has saved. */
    fun write(edit: (List<T>) -> List<T>) = change { it.copy(all = edit(it.all).ordered(), writes = it.writes + 1) }

    /** The list may have brought it already. */
    fun add(item: T) = write { list -> if (list.any { id(it) == id(item) }) list.with(item) else list + item }

    fun replace(item: T) = write { it.with(item) }

    fun remove(itemId: String) = write { list -> list.filterNot { id(it) == itemId } }

    private fun List<T>.with(item: T) = map { if (id(it) == id(item)) item else it }

    fun hide(itemId: String) = change { it.copy(hidden = it.hidden + itemId) }

    fun unhide(itemId: String) = change { it.copy(hidden = it.hidden - itemId) }
}

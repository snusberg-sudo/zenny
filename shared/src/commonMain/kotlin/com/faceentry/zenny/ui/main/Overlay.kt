package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.faceentry.zenny.ui.stage.BlockKey
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A screen over the tabs. Most grow out of the row or line that opened them; [Add] is a sheet from below. */
@Serializable
sealed interface Overlay {
    @Serializable
    data class Purchase(val id: String) : Overlay

    @Serializable
    data class Due(val ruleId: String, val on: LocalDate) : Overlay

    @Serializable
    data object Left : Overlay

    @Serializable
    data class Add(val editId: String? = null, val income: Boolean = false) : Overlay

    @Serializable
    data object Scan : Overlay

    @Serializable
    data object Categories : Overlay

    @Serializable
    data object Payments : Overlay

    @Serializable
    data object Bills : Overlay

    @Serializable
    data class BillForm(val id: String? = null, val income: Boolean = false) : Overlay

    @Serializable
    data object EditHome : Overlay
}

/** [key] tells apart two openings of the same screen. */
@Serializable
data class OpenOverlay(val key: Long, val overlay: Overlay)

/** What is open, bottom first. It survives rotation and the app being restored. */
@Stable
class OverlayStack(saved: List<OpenOverlay> = emptyList()) {
    private val list = mutableStateListOf<OpenOverlay>().apply { addAll(saved) }
    private var nextKey = (saved.maxOfOrNull { it.key } ?: 0L) + 1

    val open: List<OpenOverlay> get() = list

    /** Where a screen closes to, when that isn't where it came from: a paid bill becomes its entry. */
    internal val landings = mutableStateMapOf<Long, BlockKey>()

    fun push(overlay: Overlay) {
        // A second tap on the same row while it opens.
        if (list.lastOrNull()?.overlay != overlay) list += OpenOverlay(nextKey++, overlay)
    }

    fun close(key: Long, landOn: BlockKey? = null) {
        if (landOn != null) landings[key] = landOn
        list.removeAll { it.key == key }
    }

    fun closeTop() {
        list.lastOrNull()?.let { close(it.key) }
    }

    /** Closes everything, the last into [landOn]. */
    fun closeAll(landOn: BlockKey? = null) {
        list.lastOrNull()?.let { if (landOn != null) landings[it.key] = landOn }
        list.clear()
    }

    companion object {
        val Saver = Saver<OverlayStack, String>(
            save = { Json.encodeToString(it.list.toList()) },
            restore = { OverlayStack(Json.decodeFromString(it)) }
        )
    }
}

@Composable
fun rememberOverlayStack(): OverlayStack = rememberSaveable(saver = OverlayStack.Saver) { OverlayStack() }

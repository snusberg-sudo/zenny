package com.faceentry.zenny.data.domain

enum class HomeSection { Everyday, Bills, Latest, Days }

/** What Home shows, top to bottom. Saved on the phone. */
data class HomeConfig(
    val order: List<HomeSection> = HomeSection.entries,
    val hidden: Set<HomeSection> = setOf(HomeSection.Days),
    /** The "left until payday" line. */
    val showLeft: Boolean = true
) {
    /** [to] is a place in [order]; past either end means that end. */
    fun moved(section: HomeSection, to: Int): HomeConfig {
        val rest = order - section
        val at = to.coerceIn(0, rest.size)
        return copy(order = rest.take(at) + section + rest.drop(at))
    }
}

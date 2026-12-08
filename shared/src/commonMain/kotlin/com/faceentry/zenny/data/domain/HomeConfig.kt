package com.faceentry.zenny.data.domain

enum class HomeSection { Everyday, Bills, Latest, Days }

/** What Home shows, top to bottom. Saved on the phone. */
data class HomeConfig(
    val order: List<HomeSection> = HomeSection.entries,
    val hidden: Set<HomeSection> = setOf(HomeSection.Days),
    /** The "left until payday" line. */
    val showLeft: Boolean = true
)

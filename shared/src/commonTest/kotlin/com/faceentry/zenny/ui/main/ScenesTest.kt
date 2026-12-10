package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockLook
import com.faceentry.zenny.ui.stage.LabelStyle
import com.faceentry.zenny.ui.stage.StageLayout
import com.faceentry.zenny.ui.stats.MonthTotal
import com.faceentry.zenny.ui.stats.monthTotals
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScenesTest {
    private val width = 350f
    private val words = SceneWords(
        everyday = "Everyday spending", bills = "Rent and bills", latest = "Latest", byDay = "Spending by day",
        editHome = "Edit Home", editHomeSub = "Choose what you see", allPaid = "All paid", stillToCome = "Still to come",
        lastMonths = "Last 6 months", other = "Other", noMatch = "No match", olderLeftOut = "Older ones left out",
        yen = { "¥$it" }, left = { "$it still to come" }, nothingIn = { "Nothing in ${if (it.month.ordinal == 11) "December" else "it"}" },
        due = { "Due $it" }, join = { a, b -> "$a, $b" }, day = { "$it" }, month = { "$it" }, monthShort = { "$it" },
        title = { it.counterparty ?: "?" }, sub = { it.categoryId }, icon = { "restaurant" }, paidWith = { it ?: "-" }
    )

    private val month = listOf(
        spend("1", 4000, dec(1), category = "1"), spend("2", 2000, dec(2), category = "2", payment = "2"),
        spend("3", 1000, dec(2), category = "3"), spend("4", 78_000, dec(1), rule = "5")
    )

    private fun StageLayout.label(text: String) = labels.firstOrNull { it.text == text }
    private fun StageLayout.group(id: String) = blocks.single { it.key == BlockKey.Group(id) }
    private fun days(list: List<Transaction>, filter: ActivityFilter = ActivityFilter.All, query: String = "") =
        activityDays(list, Categories, Payments, Today, filter, query)

    @Test
    fun `home follows the chosen order and hides sections`() {
        val config = HomeConfig(
            order = listOf(HomeSection.Latest, HomeSection.Everyday, HomeSection.Bills, HomeSection.Days),
            hidden = setOf(HomeSection.Bills, HomeSection.Days)
        )

        val home = homeScene(ledger(month), config, words, width)

        assertTrue(assertNotNull(home.label("Latest")).y < assertNotNull(home.label("Everyday spending")).y)
        assertEquals(null, home.label("Rent and bills"))
        assertEquals(null, home.label("Spending by day"))
    }

    @Test
    fun `home blocks fill 200 dp exactly by amount`() {
        val home = homeScene(ledger(month), HomeConfig(), words, width)
        val blocks = listOf("cat:1", "cat:2", "cat:3").map { home.group(it) }

        assertEquals(200f, blocks.maxOf { it.rect.y + it.rect.h } - blocks.minOf { it.rect.y }, 0.01f)
        assertEquals(width, blocks.maxOf { it.rect.x + it.rect.w } - blocks.minOf { it.rect.x }, 0.01f)
        // Each block gives up half of every 4 dp gap around it.
        val areas = blocks.map { (it.rect.w + 4) * (it.rect.h + 4) }
        listOf(4000, 2000, 1000).forEachIndexed { i, yen ->
            assertTrue(abs(areas[i] - 354f * 204f * yen / 7000) < 1f, "${areas[i]}")
        }
    }

    @Test
    fun `every purchase in activity is one row of 60 dp`() {
        val list = activityScene(days(month + earn("9", 2400, dec(2))), emptyList(), Today, words, width)

        val sameDay = listOf("2", "3", "9").map { id -> list.blocks.single { it.key == BlockKey.Entry(id) }.rect.y }
        assertEquals(listOf(60f, 60f), sameDay.sorted().zipWithNext { a, b -> b - a })
        assertEquals(5, list.blocks.size)
        assertTrue(list.blocks.all { it.rowWidth == width })
        assertEquals("¥3000", list.label("2026-12-02")?.amount)
        assertEquals("+¥2400", list.label("Work")?.amount)
    }

    @Test
    fun `unpaid bills come first and are outlined`() {
        val upcoming = ledger(month, listOf(rule("7", "Netflix", dec(15)))).upcoming

        val list = activityScene(days(month), upcoming, Today, words, width)

        val first = list.blocks.minBy { it.rect.y }
        assertEquals(BlockKey.Group("due:7:2026-12-15"), first.key)
        assertEquals(BlockLook.Outline, first.look)
        assertNotNull(list.label("Still to come"))
    }

    @Test
    fun `search covers every month and no search covers one`() {
        val list = month + spend("8", 1200, nov(5), name = "Museum")

        assertEquals(listOf("8"), days(list, query = "museum").flatMap { it.entries }.map { it.id })
        assertTrue(days(list).flatMap { it.entries }.none { it.id == "8" })
    }

    @Test
    fun `a search with thousands of matches stays short enough to draw`() {
        val years = days(List(3000) { spend("$it", 100, Today.minus(it, DateTimeUnit.DAY), name = "Cafe") }, query = "c")

        val scene = activityScene(years, emptyList(), Today, words, width, narrowed = true, limit = SEARCH_ROWS)

        // Compose can't lay out more than 262,142 pixels, and phones go up to about 4.5 pixels to the dp.
        assertTrue(scene.height * 4.5f < 262_142f, "${scene.height} dp")
        assertEquals("0", (scene.blocks.first().key as BlockKey.Entry).id, "newest first")
        assertNotNull(scene.label("Older ones left out"))
        assertEquals(null, activityScene(years.take(5), emptyList(), Today, words, width, narrowed = true, limit = SEARCH_ROWS).label("Older ones left out"))
    }

    @Test
    fun `search matches shop note category and payment method`() {
        val list = listOf(spend("1", 100, dec(1), category = "3", payment = "2", name = "Doutor", memo = "With Aki"))

        listOf("doutor", "AKI", "coff", " cash ").forEach {
            assertEquals(1, days(list, query = it).size, it)
        }
        assertTrue(days(list, query = "sushi").isEmpty())
    }

    @Test
    fun `filters keep bills and income apart from categories`() {
        val list = month + earn("9", 2400, dec(2)) + spend("6", 50, dec(3), category = "77")
        fun ids(filter: ActivityFilter) = days(list, filter).flatMap { it.entries }.map { it.id }

        assertEquals(listOf("1"), ids(ActivityFilter.OfCategory("1")))
        assertEquals(listOf("6"), ids(ActivityFilter.OfCategory(OTHER_ID)))
        assertEquals(listOf("2"), ids(ActivityFilter.OfPayment("2")))
        assertEquals(listOf("4"), ids(ActivityFilter.Bills))
        assertEquals(listOf("9"), ids(ActivityFilter.Income))
    }

    @Test
    fun `stats longest bar is full width`() {
        val tiny = month + spend("7", 10, dec(3), category = "77")

        val stats = statsScene(ledger(tiny), emptyList(), StatsMode.Category, null, words, width)

        assertEquals(width, stats.group("cat:1").rect.w)
        assertEquals(width / 2, stats.group("cat:2").rect.w, 0.01f)
        assertEquals(8f, stats.group("cat:$OTHER_ID").rect.w)
    }

    @Test
    fun `stats ends with six months and marks the one shown`() {
        val trend = monthTotals(month, Today, 6)

        val stats = statsScene(ledger(month), trend, StatsMode.Category, null, words, width)

        val bars = stats.blocks.filter { (it.key as? BlockKey.Group)?.id.orEmpty().startsWith("month:") }
        assertEquals(6, bars.size)
        assertEquals(BlockKey.Group("month:2026-12"), bars.single { it.look == BlockLook.Solid }.key)
        assertTrue(bars.all { it.rect.y > stats.group("bills").rect.y })
    }

    @Test
    fun `a chosen day lists its purchases`() {
        val stats = statsScene(ledger(month), emptyList(), StatsMode.Day, dec(2), words, width)

        assertEquals(setOf("2", "3"), stats.blocks.mapNotNull { (it.key as? BlockKey.Entry)?.id }.toSet())
        assertEquals(BlockLook.Solid, stats.group("day:2026-12-02").look)
        assertEquals(BlockLook.Rest, stats.group("day:2026-12-01").look)
    }

    @Test
    fun `an empty month lays out without blocks`() {
        val empty = ledger(emptyList())
        val list = activityScene(emptyList(), emptyList(), Today, words, width)
        val stats = StatsMode.entries.map { statsScene(empty, List(6) { MonthTotal(dec(1), 0) }, it, null, words, width) }
        val home = homeScene(empty, HomeConfig(hidden = emptySet()), words, width)

        (stats + list).forEach {
            assertTrue(it.blocks.isEmpty())
            assertNotNull(it.label("Nothing in December"))
        }
        (stats + list + home).forEach { it.assertFigureAbove(FigureKind.Feed, "Nothing in December") }
        assertEquals(listOf<BlockKey>(BlockKey.Group("set:home")), home.blocks.map { it.key })
        (stats + list + home).forEach { scene ->
            val numbers = scene.labels.flatMap { listOf(it.x, it.y, it.w) } +
                scene.blocks.flatMap { listOf(it.rect.x, it.rect.y, it.rect.w, it.rect.h, it.rect.r) } + scene.height
            assertTrue(numbers.all { it.isFinite() })
        }
    }

    @Test
    fun `a month with only salary has the line and no figure`() {
        val salary = ledger(listOf(earn("1", 250_000, dec(5))))
        val home = homeScene(salary, HomeConfig(), words, width)
        val stats = statsScene(salary, emptyList(), StatsMode.Category, null, words, width)

        listOf(home, stats).forEach { scene ->
            assertNotNull(scene.label("Nothing in December"))
            assertTrue(scene.labels.none { it.figure != null })
        }
    }

    @Test
    fun `a narrowed empty activity shows the loupe`() {
        val list = activityScene(emptyList(), emptyList(), Today, words, width, narrowed = true)

        list.assertFigureAbove(FigureKind.Loupe, "No match")
        assertTrue(list.labels.none { it.figure == FigureKind.Feed })
    }

    @Test
    fun `home with every section hidden still shows the figure on an empty month`() {
        val home = homeScene(ledger(emptyList()), HomeConfig(hidden = HomeSection.entries.toSet()), words, width)

        home.assertFigureAbove(FigureKind.Feed, "Nothing in December")
        assertEquals(listOf<BlockKey>(BlockKey.Group("set:home")), home.blocks.map { it.key })
    }

    private fun StageLayout.assertFigureAbove(kind: FigureKind, text: String) {
        val figure = assertNotNull(labels.singleOrNull { it.figure != null }, "one figure")
        val line = assertNotNull(label(text))
        assertEquals(kind, figure.figure)
        assertEquals(LabelStyle.Figure, figure.style)
        assertEquals(FIGURE_W, figure.w)
        assertEquals((width - FIGURE_W) / 2, figure.x)
        assertTrue(figure.y + FIGURE_H <= line.y, "the figure sits above the line")
        assertTrue(line.y < height, "the line is inside the scene")
    }

    @Test
    fun `settings rows are 60 dp tiles`() {
        val row = { id: String -> SettingsRow(id, "sell", id.uppercase(), "sub") }
        val ids = listOf("cats", "pays", "bills", "home", "motion", "csv", "out")

        val layout = settingsScene(ids.map(row), ledger(month), words, width)

        assertEquals(ids.map { BlockKey.Group("set:$it") }, layout.blocks.map { it.key })
        assertTrue(layout.blocks.all { it.look == BlockLook.Tile && it.rect.w == 40f && it.rowWidth == width })
        val tops = layout.blocks.map { it.rect.y }
        assertEquals(listOf(60f, 60f, 60f, 60f, 84f, 60f), tops.zipWithNext { a, b -> b - a }, "a line before the last two")
        assertEquals(month.filter { !it.isIncome && it.recurringId == null }.map { it.id }.toSet(), layout.group("set:cats").members.toSet(), "purchases gather here")
    }

    @Test
    fun `a settings row can show its value on the right`() {
        val layout = settingsScene(listOf(SettingsRow("motion", "motion", "Animations", "sub", value = "On")), ledger(month), words, width)

        assertEquals("On", layout.labels.single { it.rides == BlockKey.Group("set:motion") }.amount)
    }
}

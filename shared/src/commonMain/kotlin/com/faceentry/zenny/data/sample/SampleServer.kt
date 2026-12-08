package com.faceentry.zenny.data.sample

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Made-up data behind the real HTTP client, for debug and Preview builds. It lives in memory: every start
 * is fresh. Seven months ending [today]; the month before has 150 purchases, to test the moving blocks.
 * Any sign-in works except the password "wrongpass".
 */
class SampleServer(private val today: LocalDate, private val latency: Duration = 400.milliseconds) {
    private val lock = Mutex()
    private val tables = mapOf(
        "categories" to table(sampleCategories()),
        "payment-methods" to table(samplePaymentMethods()),
        "recurring-transactions" to table(RULES.map { it.toJson() }),
        "expenses" to table(sampleEntries())
    )

    val engine: HttpClientEngine = MockEngine { request ->
        delay(latency)
        lock.withLock { answer(request) }
    }

    private fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath.trim('/').split('/').drop(1)
        if (path == listOf("auth", "login")) return signIn(request.json())

        val name = path.firstOrNull()
        val table = tables[name] ?: return notFound()
        val id = path.getOrNull(1)?.toIntOrNull()

        return when (request.method) {
            HttpMethod.Get -> data(JsonArray(table.values.toList()))
            HttpMethod.Post -> {
                val newId = (table.keys.maxOrNull() ?: 0) + 1
                save(name, table, newId, request.json())
            }
            HttpMethod.Patch -> {
                val before = table[id] ?: return notFound()
                save(name, table, id!!, JsonObject(before + request.json()))
            }
            HttpMethod.Delete -> {
                table.remove(id) ?: return notFound()
                respond("", HttpStatusCode.NoContent)
            }
            else -> notFound()
        }
    }

    private fun MockRequestHandleScope.save(
        name: String?,
        table: MutableMap<Int, JsonObject>,
        id: Int,
        row: JsonObject
    ): HttpResponseData {
        // Only one payment method is the default.
        if (name == "payment-methods" && row["is_default"] == JsonPrimitive(true)) {
            table.keys.toList().forEach { table[it] = JsonObject(table.getValue(it) + ("is_default" to JsonPrimitive(false))) }
        }
        val saved = JsonObject(row + ("id" to JsonPrimitive(id)))
        table[id] = saved
        return data(saved)
    }

    private fun MockRequestHandleScope.signIn(body: JsonObject): HttpResponseData {
        if (body["password"]?.jsonPrimitive?.contentOrNull == "wrongpass") {
            return json("""{"message":"Invalid credentials"}""", HttpStatusCode.Unauthorized)
        }
        val reply = buildJsonObject {
            put("token", "sample")
            put("user", buildJsonObject {
                put("id", 1)
                put("name", "Sample")
                put("email", body["email"] ?: JsonPrimitive("you@example.com"))
                put("base_currency", "JPY")
            })
        }
        return json(reply.toString())
    }

    private fun MockRequestHandleScope.data(value: JsonElement) = json(JsonObject(mapOf("data" to value)).toString())

    private fun MockRequestHandleScope.notFound() = json("""{"message":"Not found"}""", HttpStatusCode.NotFound)

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun HttpRequestData.json(): JsonObject = Json.parseToJsonElement((body as TextContent).text).jsonObject

    private fun table(rows: List<JsonObject>): MutableMap<Int, JsonObject> =
        rows.withIndex().associateTo(linkedMapOf()) { (index, row) ->
            index + 1 to JsonObject(row + ("id" to JsonPrimitive(index + 1)))
        }

    // -- The data --------------------------------------------------------------------------------

    private fun sampleCategories() = CATEGORIES.mapIndexed { index, (name, icon) ->
        buildJsonObject {
            put("type", if (index < EXPENSE_CATEGORIES) "expense" else "income")
            put("name", name)
            put("color", "#E4572E")
            put("icon", icon)
            put("sort_order", index)
        }
    }

    private fun samplePaymentMethods() = PAYMENTS.mapIndexed { index, (name, type) ->
        buildJsonObject {
            put("name", name)
            put("type", type)
            put("is_default", index == 0)
            put("is_active", true)
        }
    }

    private fun Rule.toJson() = buildJsonObject {
        put("type", if (category > EXPENSE_CATEGORIES) "income" else "expense")
        put("name", name)
        put("amount", yen)
        put("category_id", category)
        put("payment_method_id", payment)
        put("frequency", "monthly")
        put("interval_count", 1)
        put("start_date", firstMonth().plus(day - 1, DateTimeUnit.DAY).toString())
        // Everything before today has been logged; something due today is still waiting.
        val thisMonth = monthStart().plus(day - 1, DateTimeUnit.DAY)
        put("next_due_on", (if (thisMonth < today) thisMonth.plus(1, DateTimeUnit.MONTH) else thisMonth).toString())
        put("is_active", true)
    }

    private fun monthStart() = LocalDate(today.year, today.month, 1)
    private fun firstMonth() = monthStart().minus(MONTHS - 1, DateTimeUnit.MONTH)

    private fun sampleEntries(): List<JsonObject> {
        val random = Random(7)
        val entries = mutableListOf<Pair<LocalDate, JsonObject>>()

        for (back in MONTHS - 1 downTo 0) {
            val start = monthStart().minus(back, DateTimeUnit.MONTH)
            val lastDay = start.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day
            val rows = if (back == 0) THIS_MONTH + USUAL.filter { it.day > THIS_MONTH.last().day } else USUAL

            rows.forEach { row ->
                // The two latest months are as written; older ones vary a little, so the chart isn't flat.
                val yen = if (back < 2) row.yen else (row.yen * random.nextDouble(0.7, 1.3) / 10).toInt() * 10
                val date = start.plus(minOf(row.day, lastDay) - 1, DateTimeUnit.DAY)
                entries += date to entry(date, row.copy(yen = yen))
            }
            if (back == 1) {
                val small = USUAL.filter { it.yen < 1200 }
                repeat(BUSY_MONTH - rows.size) {
                    val row = small[random.nextInt(small.size)]
                    val date = start.plus(random.nextInt(lastDay), DateTimeUnit.DAY)
                    entries += date to entry(date, row.copy(yen = row.yen + random.nextInt(-9, 30) * 10))
                }
            }
            RULES.forEachIndexed { index, rule ->
                val date = start.plus(rule.day - 1, DateTimeUnit.DAY)
                if (date < today) {
                    entries += date to entry(date, Row(rule.day, rule.name, rule.yen, rule.category, rule.payment), ruleId = index + 1)
                }
            }
        }
        val refund = monthStart().plus(2, DateTimeUnit.DAY)
        entries += refund to entry(refund, Row(3, "Refund", 2400, category = 10, payment = 1))

        return entries.filter { it.first <= today }.sortedBy { it.first }.map { it.second }
    }

    private fun entry(date: LocalDate, row: Row, ruleId: Int? = null) = buildJsonObject {
        put("type", if (row.category > EXPENSE_CATEGORIES) "income" else "expense")
        put("amount", row.yen)
        put("category_id", row.category)
        put("payment_method_id", row.payment)
        put("spent_on", date.toString())
        put("merchant_name", row.name)
        if (ruleId != null) put("recurring_transaction_id", ruleId)
        if (row.items.isNotEmpty()) {
            put("items", buildJsonArray {
                row.items.forEachIndexed { index, (name, yen) ->
                    add(buildJsonObject {
                        put("name", name)
                        put("unit_price", yen)
                        put("quantity", 1)
                        put("sort_order", index)
                    })
                }
            })
        }
    }

    /** [category] and [payment] are ids: positions in the lists below, counted from 1. */
    private data class Row(
        val day: Int,
        val name: String,
        val yen: Int,
        val category: Int,
        val payment: Int,
        val items: List<Pair<String, Int>> = emptyList()
    )

    private data class Rule(val day: Int, val name: String, val yen: Int, val category: Int, val payment: Int)

    private companion object {
        const val MONTHS = 7
        const val BUSY_MONTH = 150
        const val EXPENSE_CATEGORIES = 7

        val CATEGORIES = listOf(
            "Groceries" to "shopping_basket", "Eating out" to "restaurant", "Coffee" to "local_cafe",
            "Train" to "train", "Shopping" to "shopping_bag", "Fun" to "ticket", "Home" to "home",
            "Salary" to "work", "Bonus" to "savings", "Refund" to "redeem", "Other income" to "payments"
        )
        val PAYMENTS = listOf(
            "PayPay" to "qr", "Suica" to "ic_card", "Rakuten Card" to "credit_card", "Cash" to "cash", "Bank" to "bank"
        )
        val RULES = listOf(
            Rule(1, "Rent", 78000, 7, 5),
            Rule(15, "Netflix", 1590, 6, 3),
            Rule(20, "Electricity", 6800, 7, 5),
            Rule(25, "Phone", 2980, 7, 3),
            Rule(25, "Salary", 268000, 8, 5)
        )
        val USUAL = listOf(
            Row(1, "Life supermarket", 3420, 1, 1), Row(2, "Suica top-up fare", 420, 4, 2),
            Row(3, "Ramen Nagi", 1180, 2, 4), Row(3, "Cinema", 2000, 6, 3), Row(4, "Doutor", 380, 3, 2),
            Row(5, "7-Eleven", 640, 1, 1), Row(6, "Izakaya", 4800, 2, 3), Row(7, "Uniqlo", 5990, 5, 3),
            Row(8, "Life supermarket", 4160, 1, 1), Row(9, "Train to Yokohama", 960, 4, 2),
            Row(10, "Blue Bottle", 720, 3, 1), Row(11, "Gyudon", 580, 2, 4), Row(12, "Pharmacy", 1840, 5, 1),
            Row(13, "Yakiniku", 6200, 2, 3), Row(14, "Life supermarket", 3890, 1, 1), Row(15, "Bookshop", 2640, 6, 3),
            Row(16, "Lawson", 510, 1, 1), Row(17, "Doutor", 380, 3, 2), Row(18, "Soba", 940, 2, 4),
            Row(19, "Train", 640, 4, 2), Row(20, "Curry lunch", 1050, 2, 1), Row(21, "Muji", 4380, 5, 3),
            Row(22, "Life supermarket", 4720, 1, 1), Row(23, "Museum", 1800, 6, 4), Row(24, "Blue Bottle", 720, 3, 1),
            Row(26, "Family Mart", 690, 1, 1), Row(27, "Sushi", 5400, 2, 3), Row(28, "Haircut", 4500, 5, 4),
            Row(29, "Life supermarket", 3650, 1, 1), Row(30, "Train", 840, 4, 2)
        )
        val THIS_MONTH = listOf(
            Row(1, "Doutor", 380, 3, 2), Row(1, "Train", 420, 4, 2),
            Row(
                2, "Life supermarket", 4280, 1, 1,
                listOf("Rice 2 kg" to 1680, "Salmon" to 980, "Eggs" to 298, "Milk" to 238, "Vegetables" to 1084)
            ),
            Row(2, "Gyudon", 580, 2, 4), Row(3, "Blue Bottle", 720, 3, 1), Row(3, "Train", 640, 4, 2),
            Row(4, "Yakitori", 3900, 2, 3), Row(4, "7-Eleven", 560, 1, 1), Row(5, "Winter coat", 12800, 5, 3),
            Row(5, "Ramen Nagi", 1180, 2, 4), Row(5, "Cinema", 2000, 6, 3), Row(6, "Life supermarket", 3640, 1, 1),
            Row(6, "Bakery", 860, 1, 4), Row(7, "Doutor", 380, 3, 2), Row(7, "Curry lunch", 1050, 2, 1),
            Row(7, "Pharmacy", 1490, 5, 1), Row(8, "Train", 420, 4, 2), Row(8, "Lawson", 480, 1, 1), Row(8, "Soba", 940, 2, 4)
        )
    }
}

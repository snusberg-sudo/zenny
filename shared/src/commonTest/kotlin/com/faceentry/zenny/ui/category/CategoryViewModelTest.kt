package com.faceentry.zenny.ui.category

import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class CategoryViewModelTest : MainDispatcherTest() {
    private val recorded = RecordedRequests()
    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.
    private var getStatus = HttpStatusCode.OK
    private var writeStatus = HttpStatusCode.OK
    private var patched = categoryJson(1, "Dining", icon = "restaurant")
    private var created = categoryJson(9, "Coffee", sortOrder = 2)

    private fun viewModel() = CategoryViewModel(
        CategoryRepository(testApi(recorded = recorded) { request ->
            when (request.method) {
                HttpMethod.Post -> json("""{"data":$created}""", writeStatus)
                HttpMethod.Patch -> json("""{"data":$patched}""", writeStatus)
                else -> json(
                    listJson(
                        categoryJson(1, "Food", icon = "restaurant", sortOrder = 0),
                        categoryJson(2, "Rent", icon = "home", sortOrder = 1),
                        categoryJson(3, "Salary", icon = "work", type = "income")
                    ),
                    getStatus
                )
            }
        }),
        undo
    )

    private suspend fun loaded() = viewModel().also { vm -> vm.state.awaitState { it.categories.isNotEmpty() && !it.loading } }

    private fun CategoryViewModel.names() = state.value.categories.map { it.name }

    private val writes get() = recorded.all.filter { it.method != HttpMethod.Get }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        getStatus = HttpStatusCode.Forbidden
        val vm = viewModel()
        assertEquals(Res.string.err_generic, vm.state.awaitState { it.error != null }.error)

        getStatus = HttpStatusCode.OK
        vm.retry()

        assertNull(vm.state.awaitState { it.categories.isNotEmpty() }.error)
    }

    @Test
    fun `a rename sends only the name`() = runTest {
        val vm = loaded()

        vm.rename("1", "  Dining ")
        assertEquals(listOf("Dining", "Rent"), vm.names(), "shown before the server answers")
        undo.flush()

        assertEquals("""{"name":"Dining"}""", writes.single().bodyText())
        assertEquals(listOf("Dining", "Rent"), vm.names())
    }

    @Test
    fun `a failed rename puts the old name back`() = runTest {
        writeStatus = HttpStatusCode.UnprocessableEntity
        val vm = loaded()

        vm.rename("1", "Dining")
        vm.state.awaitState { state -> state.categories.any { it.name == "Food" } }

        assertEquals(listOf("Food", "Rent"), vm.names())
        assertEquals(Res.string.err_generic, undo.message.awaitState { it != null }?.text)
    }

    @Test
    fun `a blank name changes nothing`() = runTest {
        val vm = loaded()

        vm.rename("1", "   ")
        vm.startNew()
        vm.add("  ")
        undo.flush()

        assertTrue(writes.isEmpty())
        assertEquals(listOf("Food", "Rent"), vm.names())
        assertFalse(vm.state.value.adding, "the empty line goes away")
    }

    @Test
    fun `a new icon sends only the icon`() = runTest {
        patched = categoryJson(1, "Food", icon = "pets")
        val vm = loaded()

        vm.setIcon("1", "pets")
        undo.flush()

        assertEquals("""{"icon":"pets"}""", writes.single().bodyText())
        assertEquals("pets", vm.state.value.categories.first().iconName)
    }

    @Test
    fun `a new category sends the default color`() = runTest {
        val vm = loaded()
        vm.startNew()

        vm.add(" Coffee ")
        vm.add("Coffee")
        val state = vm.state.awaitState { !it.adding && it.categories.size == 3 }

        val body = writes.single().bodyText()
        assertTrue(""""color":"#E4572E"""" in body && """"name":"Coffee"""" in body && """"icon":"shopping_basket"""" in body, body)
        assertEquals(listOf("Food", "Rent", "Coffee"), state.categories.map { it.name })
    }

    @Test
    fun `a category that could not be added stays to try again`() = runTest {
        writeStatus = HttpStatusCode.UnprocessableEntity
        val vm = loaded()
        vm.startNew()

        vm.add("Coffee")
        undo.message.awaitState { it != null }

        assertTrue(vm.state.value.adding)
        assertEquals(2, vm.state.value.categories.size)
    }

    @Test
    fun `the income list shows income categories and new ones are income`() = runTest {
        created = categoryJson(9, "Bonus", type = "income")
        val vm = loaded()

        vm.selectType(TransactionType.Income)
        assertEquals(listOf("Salary"), vm.names())
        vm.startNew()
        vm.add("Bonus")
        vm.state.awaitState { !it.adding }

        val body = writes.single().bodyText()
        assertTrue(""""type":"income"""" in body && """"icon":"work"""" in body, body)
        assertEquals(listOf("Salary", "Bonus"), vm.state.awaitState { it.categories.size == 2 }.categories.map { it.name })
    }
}

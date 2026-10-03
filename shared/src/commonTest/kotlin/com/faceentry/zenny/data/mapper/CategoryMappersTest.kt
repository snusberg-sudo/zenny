package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.remote.dto.CategoryDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CategoryMappersTest {
    private val fallback = 0xFFE4572EL

    @Test
    fun `six digit hex becomes opaque ARGB`() {
        assertEquals(0xFF2F9E5BL, "#2F9E5B".hexToArgb())
    }

    @Test
    fun `hash is optional`() {
        assertEquals(0xFF3C7DD9L, "3C7DD9".hexToArgb())
    }

    @Test
    fun `eight digit hex keeps its alpha`() {
        assertEquals(0x80E4572EL, "#80E4572E".hexToArgb())
    }

    @Test
    fun `malformed hex falls back instead of throwing`() {
        assertEquals(fallback, "".hexToArgb())
        assertEquals(fallback, "#abc".hexToArgb())
        assertEquals(fallback, "#GGGGGG".hexToArgb())
        assertEquals(fallback, "#1234567".hexToArgb())
    }

    @Test
    fun `argb to hex drops alpha and zero pads`() {
        assertEquals("#2F9E5B", 0xFF2F9E5BL.argbToHex())
        assertEquals("#00000A", 0xFF00000AL.argbToHex())
    }

    @Test
    fun `hex round trips for every swatch colour`() {
        listOf("#E4572E", "#2F9E5B", "#3C7DD9", "#D68F12", "#A94FC9", "#0C8F8F", "#DB4A83", "#57798F").forEach {
            assertEquals(it, it.hexToArgb().argbToHex())
        }
    }

    @Test
    fun `dto maps to domain with icon fallback`() {
        val category = CategoryDto("7", null, "Coffee", "#2F9E5B", icon = null, isDefault = false, sortOrder = 3).toDomain()

        assertEquals("7", category.id)
        assertEquals(0xFF2F9E5BL, category.colorArgb)
        assertEquals("shopping_basket", category.iconName)
        assertEquals(3, category.sortOrder)
    }

    @Test
    fun `list is ordered by sort order`() {
        val list = listOf(
            CategoryDto("a", null, "Third", "#000000", sortOrder = 2),
            CategoryDto("b", null, "First", "#000000", sortOrder = 0),
            CategoryDto("c", null, "Second", "#000000", sortOrder = 1)
        ).toDomain()

        assertEquals(listOf("First", "Second", "Third"), list.map { it.name })
    }

    @Test
    fun `update dto carries only the changed fields`() {
        val before = Category("1", TransactionType.Expense, "Food", 0xFFE4572EL, "restaurant", isDefault = false, sortOrder = 0)

        val renamed = before.copy(name = "Dining").toUpdateDto(before)
        assertEquals("Dining", renamed.name)
        assertNull(renamed.color)
        assertNull(renamed.icon)

        val recoloured = before.copy(colorArgb = 0xFF2F9E5BL, iconName = "train").toUpdateDto(before)
        assertNull(recoloured.name)
        assertEquals("#2F9E5B", recoloured.color)
        assertEquals("train", recoloured.icon)
    }

    @Test
    fun `create dto sends colour as hex`() {
        val dto = Category("", TransactionType.Expense, "Pets", 0xFFA94FC9L, "pets", isDefault = false, sortOrder = 0).toCreateDto()

        assertEquals("Pets", dto.name)
        assertEquals("#A94FC9", dto.color)
        assertEquals("pets", dto.icon)
    }

    @Test
    fun `categories read their type and send it when created`() {
        assertEquals(TransactionType.Expense, CategoryDto("1", null, "Food", "#000000").toDomain().type)
        assertEquals(TransactionType.Income, CategoryDto("2", "income", "Salary", "#000000").toDomain().type)
        assertEquals("income", Category("", TransactionType.Income, "Salary", 0xFF1F8A5BL, "work", isDefault = false, sortOrder = 0).toCreateDto().type)
    }
}

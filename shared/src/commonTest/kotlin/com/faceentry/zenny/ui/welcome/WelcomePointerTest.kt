package com.faceentry.zenny.ui.welcome

import com.faceentry.zenny.ui.figure.EASE_LIFT
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.figure.Pt
import com.faceentry.zenny.ui.figure.lerp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WelcomePointerTest {

    @Test
    fun `entry leaves the box on the line from the centre`() {
        val edge = entry(Pt(231.0, 150.0))
        assertEquals(400.0, edge.x, 1e-9)
        assertEquals(160.0 - 10.0 * 200.0 / 31.0, edge.y, 1e-9)

        assertEquals(Pt(200.0, 320.0), entry(Pt(200.0, 160.0)))
    }

    @Test
    fun `a settled page lets go`() {
        assertNull(welcomePointer(FigureKind.Blocks.tour, 1f, reduced = false))
    }

    @Test
    fun `an unseen page lets go`() {
        assertNull(welcomePointer(FigureKind.Blocks.tour, 0f, reduced = false))
    }

    @Test
    fun `halfway in the pointer is between the edge and the first stop`() {
        val tour = FigureKind.Pegs.tour
        val from = entry(tour[0])
        val to = tour[0]
        val t = EASE_LIFT(0.5)

        val pt = assertNotNull(welcomePointer(tour, 0.5f, reduced = false))
        assertTrue(abs(pt.x - lerp(from.x, to.x, t)) < 1e-9)
        assertTrue(abs(pt.y - lerp(from.y, to.y, t)) < 1e-9)
    }

    @Test
    fun `reduced motion drives nothing`() {
        assertNull(welcomePointer(FigureKind.Blocks.tour, 0.5f, reduced = true))
    }
}

package dev.tsdroid.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlisseMotionTest {

    @Test
    fun `response converts to the stiffness of a unit mass`() {
        // (2π / 0.35)² ≈ 322.3
        assertEquals(322.3f, GlisseMotion.stiffness(0.35f), 0.1f)
        // A shorter response is a stiffer spring.
        assertTrue(GlisseMotion.stiffness(0.15f) > GlisseMotion.stiffness(0.4f))
    }

    @Test
    fun `projection follows Apple's deceleration curve`() {
        // 1000 px/s at 0.998: 1 * 0.998 / 0.002 = 499 px
        assertEquals(499f, GlisseMotion.project(1000f), 0.01f)
        assertEquals(-499f, GlisseMotion.project(-1000f), 0.01f)
        assertEquals(0f, GlisseMotion.project(0f), 0f)
    }

    @Test
    fun `rubber band resists more the further past the edge`() {
        // 100 px past a 1000 px surface: 100 * 1000 * 0.55 / (1000 + 55) ≈ 52.1 px
        assertEquals(52.13f, GlisseMotion.rubberBand(100f, 1000f), 0.01f)
        val near = GlisseMotion.rubberBand(50f, 1000f) / 50f
        val far = GlisseMotion.rubberBand(500f, 1000f) / 500f
        assertTrue("followed ratio must drop with distance", far < near)
        assertEquals(0f, GlisseMotion.rubberBand(100f, 0f), 0f)
    }
}

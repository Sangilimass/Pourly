package com.example

import com.example.ui.game.CelebrationEmitter
import com.example.ui.game.CelebrationPhysics
import com.example.ui.game.ParticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CelebrationParticlesTest {

    @Test
    fun stageBurst_createsRichMultiShapePalette_andMoreForMilestones() {
        val regular = CelebrationEmitter.createStageBurst(seed = 123L, isMilestone = false)
        val milestone = CelebrationEmitter.createStageBurst(seed = 123L, isMilestone = true)

        assertTrue("Expected at least 80 particles in stage burst", regular.particles.size >= 80)
        assertTrue(
            "Milestone burst should be richer than regular burst",
            milestone.particles.size > regular.particles.size
        )
        assertTrue("Stage burst must include shockwave rings", regular.rings.size >= 2)
        val shapes = regular.particles.map { it.shape }.toSet()
        assertEquals(ParticleShape.entries.toSet(), shapes)
    }

    @Test
    fun winOverlayScene_includesAmbientFloatersAndStaggeredWaves() {
        val scene = CelebrationEmitter.createWinOverlayScene(seed = 42L, isMilestone = false)
        val milestone = CelebrationEmitter.createWinOverlayScene(seed = 42L, isMilestone = true)

        assertTrue("Win scene should include multi-wave burst particles", scene.particles.size >= 100)
        assertTrue("Win scene should include ambient floaters", scene.ambient.isNotEmpty())
        assertTrue(
            "Milestone win scene should include extra particles and rings",
            milestone.particles.size > scene.particles.size && milestone.rings.size > scene.rings.size
        )
        assertTrue(
            "Particles should spawn across staggered waves",
            scene.particles.any { it.spawnDelaySec == 0f || it.spawnDelaySec < 0.05f } &&
                scene.particles.any { it.spawnDelaySec > 0.35f }
        )
    }

    @Test
    fun physics_respectsSpawnDelayAndLifeBounds_withFiniteCoordinates() {
        val scene = CelebrationEmitter.createStageBurst(seed = 999L, isMilestone = false)
        val p = scene.particles.first()

        // Before spawn
        if (p.spawnDelaySec > 0f) {
            assertNull(CelebrationPhysics.evaluate(p, p.spawnDelaySec - 0.01f, 1080f, 2400f))
        }
        // During life
        val mid = CelebrationPhysics.evaluate(p, p.spawnDelaySec + p.lifeSec * 0.4f, 1080f, 2400f)
        assertNotNull(mid)
        assertTrue(mid!!.xPx.isFinite() && mid.yPx.isFinite())
        assertTrue(mid.alpha in 0f..1f)
        assertTrue(mid.scale > 0f)

        // After expiration
        assertNull(CelebrationPhysics.evaluate(p, p.spawnDelaySec + p.lifeSec + 0.01f, 1080f, 2400f))
    }

    @Test
    fun physics_bubblesRiseWhileConfettiFalls() {
        val scene = CelebrationEmitter.createStageBurst(seed = 77L, isMilestone = false)
        val bubble = scene.particles.first { it.shape == ParticleShape.GLASS_BUBBLE }
        val drop = scene.particles.first { it.shape == ParticleShape.LIQUID_DROP }

        val bubbleStart = CelebrationPhysics.evaluate(bubble, bubble.spawnDelaySec + 0.05f, 1080f, 2400f)!!
        val bubbleLate = CelebrationPhysics.evaluate(bubble, bubble.spawnDelaySec + bubble.lifeSec * 0.85f, 1080f, 2400f)!!
        assertTrue("Glass bubbles should float upward over time", bubbleLate.yPx < bubbleStart.yPx)

        val dropEarly = CelebrationPhysics.evaluate(drop, drop.spawnDelaySec + 0.05f, 1080f, 2400f)!!
        val dropLate = CelebrationPhysics.evaluate(drop, drop.spawnDelaySec + drop.lifeSec * 0.85f, 1080f, 2400f)!!
        assertTrue("Gravity should pull liquid drops downward eventually", dropLate.vyPx > dropEarly.vyPx)
    }

    @Test
    fun ringProgress_easesFromZeroToOneAndExpiresCleanly() {
        val scene = CelebrationEmitter.createWinOverlayScene(seed = 1L, isMilestone = true)
        val ring = scene.rings.first()

        val early = CelebrationPhysics.evaluateRingProgress(ring, ring.spawnDelaySec + 0.01f)!!
        val mid = CelebrationPhysics.evaluateRingProgress(ring, ring.spawnDelaySec + ring.lifeSec * 0.5f)!!
        val done = CelebrationPhysics.evaluateRingProgress(ring, ring.spawnDelaySec + ring.lifeSec + 0.05f)

        assertTrue(early in 0f..mid)
        assertTrue("Cubic ease-out should be past halfway at t=0.5", mid > 0.7f)
        assertNull(done)
    }

    @Test
    fun ambientWrapping_staysFiniteAndWithinVisibleMargin() {
        val scene = CelebrationEmitter.createWinOverlayScene(seed = 55L, isMilestone = false)
        scene.ambient.forEach { ap ->
            val (pos, alpha, scale) = CelebrationPhysics.evaluateAmbient(ap, 14.5f, 1080f, 2400f)
            assertTrue(pos.x.isFinite() && pos.y.isFinite())
            assertTrue(alpha in 0f..1f)
            assertTrue(scale > 0f)
        }
    }
}

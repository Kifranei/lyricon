package io.github.proify.lyricon.lyric.view.line.effect

import io.github.proify.lyricon.lyric.view.WordMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveLiftEffectTest {
    private val effect = WaveLiftEffect(WordMotion(cjkLiftFactor = 0.06f, cjkWaveFactor = 3f))
    private val unit = DrawUnit().apply { isCjk = true; x0 = 10f; x1 = 110f }
    private val frame = EffectParam().apply { textSize = 100f }

    private fun offset(edge: Float): Float {
        frame.highlightWidth = edge
        val out = UnitTransform()
        effect.apply(unit, frame, out)
        return out.dy
    }

    @Test
    fun `sweep joins both endpoints smoothly and retraces on seek`() {
        assertEquals(0f, offset(10f), 0f)
        assertEquals(0f, offset(10.1f), 0.001f)
        val middle = offset(60f)
        assertTrue(middle < -6f)
        assertEquals(-6f, offset(109.9f), 0.001f)
        assertEquals(-6f, offset(120f), 0.001f)
        assertEquals(middle, offset(60f), 0f)
        assertEquals(0f, offset(0f), 0f)
    }

    @Test
    fun `without a wave the rise is monotone and settles at the configured fraction`() {
        effect.motion = effect.motion.copy(riseFraction = 0.5f, waveStrength = 0f)
        assertEquals(-3f, offset(35f), 0.001f)
        assertEquals(-6f, offset(60f), 0.001f)
        assertTrue((10..110).map { offset(it.toFloat()) }.zipWithNext().all { (a, b) -> a >= b })
    }

    @Test
    fun `wave strength and space constraint scale independently`() {
        effect.motion = effect.motion.copy(riseFraction = 1f, waveStrength = 2f)
        frame.strength = 0.5f
        assertEquals(-4.5f, offset(60f), 0.001f)
        unit.isCjk = false
        assertEquals(-2.5f, offset(110f), 0.001f)
        unit.x1 = unit.x0
        assertEquals(0f, offset(110f), 0f)
    }
}

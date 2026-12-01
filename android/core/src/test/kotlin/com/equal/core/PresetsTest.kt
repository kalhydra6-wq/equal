package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PresetsTest {
    @Test
    fun `every preset fits the smallest supported DAC`() {
        assertEquals(18, Presets.all.size)
        assertEquals(Presets.frequencies.size, 5)
        for (p in Presets.all) {
            val bands = Presets.bands(p)
            assertEquals(5, bands.size, p.label)
            assertTrue(p.shape.size == bands.size, "${p.label}: shape and band count differ")
            assertTrue(p.preampDb <= 0.0, "${p.label}: preamp must cut, not boost")
            assertTrue(p.label.isNotBlank(), "a preset needs a name")
            for (b in bands) {
                assertEquals(FilterType.PEAK, b.type, p.label)
                assertTrue(b.freqHz in 20.0..20_000.0, "${p.label}: frequency ${b.freqHz}")
                assertTrue(kotlin.math.abs(b.gainDb) <= Presets.MAX_GAIN_DB + 1e-9, "${p.label}: gain ${b.gainDb}")
                assertTrue(b.q > 0.0 && b.q.isFinite(), "${p.label}: Q ${b.q}")
                assertEquals("", b.id, "${p.label}: ids are assigned by the app")
            }
        }
    }

    @Test
    fun `keys and labels are unique`() {
        assertEquals(Presets.all.size, Presets.all.map { it.key }.toSet().size)
        assertEquals(Presets.all.size, Presets.all.map { it.label }.toSet().size)
    }
}

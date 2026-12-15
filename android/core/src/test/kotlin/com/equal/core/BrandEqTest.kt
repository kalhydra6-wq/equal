package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrandEqTest {
    @Test fun `there are 60 brands five versions and 1500 distinct curves`() {
        assertEquals(60, BrandEqCatalog.brands.size)
        assertEquals(60, BrandEqCatalog.brands.toSet().size)
        assertEquals(listOf("Standard", "Pro", "Lite", "2024", "ANC"), BrandEqCatalog.versions)
        assertEquals(1500, BrandEqCatalog.all.size)
        assertEquals(1500, BrandEqCatalog.all.map { it.name }.toSet().size)
    }

    @Test fun `every curve is safe for a five band device`() {
        for (curve in BrandEqCatalog.all) {
            assertEquals(5, curve.shape.size, curve.name)
            assertEquals(5, curve.bands().size, curve.name)
            assertEquals(25, BrandEqCatalog.forBrand(curve.brand).size, curve.brand)
            assertEquals(5, BrandEqCatalog.forBrand(curve.brand, curve.version).size, curve.name)
            for (band in curve.bands()) {
                assertEquals(FilterType.PEAK, band.type, curve.name)
                assertTrue(band.gainDb in -12.0..12.0, "${curve.name}: ${band.gainDb}")
                assertTrue(band.freqHz in 20.0..20_000.0, "${curve.name}: ${band.freqHz}")
            }
        }
    }

    @Test fun `the requested example brands are present`() {
        for (brand in listOf("Sony", "JBL", "AKG", "Apple", "Bose", "Sennheiser", "Nothing", "boAt")) {
            assertTrue(brand in BrandEqCatalog.brands, brand)
            assertTrue(BrandEqCatalog.forBrand(brand).isNotEmpty(), brand)
        }
    }
}

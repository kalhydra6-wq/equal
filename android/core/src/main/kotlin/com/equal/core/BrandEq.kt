package com.equal.core

/**
 * A brand-based starting library for the phone EQ: 60 brands x 5 versions x 5 tonal variants = 1500 curves.
 *
 * IMPORTANT: these are generic tonal starting points, NOT measurements of any product. Brand names are trademarks
 * of their owners and are used only to describe the direction the curve leans; Equal is not affiliated with any of
 * them. Every curve is five PEAK bands, so it also fits a five-band DAC, and gains stay within +/-12 dB.
 */
data class BrandCurve(val brand: String, val version: String, val name: String, val shape: List<Double>) {
    /** Parametric bands for Equal's own model (empty ids; the app assigns them when creating a profile). */
    fun bands(): List<Band> = shape.mapIndexed { i, gain ->
        Band("", FilterType.PEAK, Presets.frequencies[i], gain, 0.9)
    }
}

object BrandEqCatalog {
    /** brand + five base dB points at 60/250/1000/4000/12000 Hz. */
    private val SIGNATURES = listOf(
        "Sony 6 3 0 -1 2", "JBL 7 4 0 -1 -1", "AKG 1 0 1 2 3", "Apple 2 1 1 1 1",
        "Bose 5 3 0 1 -1", "Sennheiser 2 1 0 1 3", "Samsung 5 3 0 0 2", "Huawei 4 3 1 0 1",
        "Xiaomi 5 3 0 -1 1", "OnePlus 4 2 0 1 2", "Realme 6 3 0 -1 0", "Oppo 5 3 1 0 -1",
        "Vivo 6 4 1 -1 -1", "Nothing 2 1 0 1 2", "Google 2 1 1 0 2", "Beats 7 4 -1 0 0",
        "Audio-Technica 2 0 1 2 4", "Shure 1 0 2 3 2", "Westone 1 1 2 2 1", "Ultimate Ears 6 3 0 0 2",
        "Skullcandy 7 4 -1 0 -1", "Marshall 5 3 0 2 2", "Bang & Olufsen 2 1 1 2 3", "Bowers & Wilkins 1 1 1 2 3",
        "Devialet 6 3 0 1 2", "Yamaha 2 1 0 2 3", "Panasonic 3 2 0 1 2", "Philips 4 2 0 1 2",
        "Pioneer 5 3 0 1 3", "Denon 2 1 0 2 4", "Klipsch 3 2 0 2 4", "Jabra 3 2 1 0 1",
        "Plantronics 2 1 1 1 2", "Poly 2 1 1 1 3", "Logitech 4 3 0 0 1", "Razer 7 4 -1 0 2",
        "SteelSeries 6 4 0 0 2", "HyperX 6 3 0 1 2", "Creative 6 4 -1 0 1", "Edifier 3 2 0 1 3",
        "Anker 5 3 0 0 1", "Soundcore 6 3 0 0 2", "EarFun 6 3 0 0 2", "SoundPEATS 6 3 -1 0 1",
        "Tribit 7 4 0 -1 0", "Aukey 5 3 0 0 1", "Mpow 5 4 0 -1 0", "boAt 7 4 0 -1 -1",
        "Noise 6 3 0 -1 1", "Boult 7 4 0 -1 0", "Fire-Boltt 7 4 0 -1 1", "Mivi 5 3 1 0 1",
        "Portronics 5 3 0 0 1", "Zebronics 6 4 0 -1 0", "FiiO 2 1 1 2 3", "Moondrop 1 0 1 3 4",
        "Kiwi Ears 2 1 1 2 4", "Etymotic 1 0 2 3 3", "Campfire Audio 2 1 1 3 4", "64 Audio 2 1 2 3 2",
    )

    /** Five version flavours per brand, each with a small tonal nudge of its own. */
    private val VERSIONS = listOf(
        "Standard" to listOf(0, 0, 0, 0, 0),
        "Pro" to listOf(1, 0, 0, 0, 1),
        "Lite" to listOf(-1, -1, 0, -1, -1),
        "2024" to listOf(0, 0, 1, 1, 2),
        "ANC" to listOf(1, 1, 2, -1, -2),
    )

    val versions: List<String> = VERSIONS.map { it.first }

    private data class Variant(val suffix: String, val offsets: List<Int>)

    private val VARIANTS = listOf(
        Variant("Neutral", listOf(0, 0, 0, 0, 0)),
        Variant("Bass", listOf(4, 2, 0, -1, -1)),
        Variant("Treble", listOf(-1, -1, 0, 3, 4)),
        Variant("Vocal", listOf(-2, 0, 4, 2, -1)),
        Variant("Warm", listOf(2, 1, 0, -1, -2)),
    )

    /** Brand names may contain spaces; the five dB numbers are always the last five tokens. */
    private fun parse(line: String): Pair<String, List<Int>> {
        val parts = line.split(' ')
        return parts.dropLast(5).joinToString(" ") to parts.takeLast(5).map { it.toInt() }
    }

    /** 60 brands, alphabetically, for the brand picker. */
    val brands: List<String> = SIGNATURES.map(::parse).map { it.first }.sorted()

    /** 60 brands x 5 versions x 5 variants = 1500 curves. */
    val all: List<BrandCurve> = SIGNATURES.flatMap { line ->
        val (brand, base) = parse(line)
        VERSIONS.flatMap { (version, versionOffsets) ->
            VARIANTS.map { v ->
                BrandCurve(
                    brand,
                    version,
                    "$brand $version ${v.suffix}",
                    base.zip(versionOffsets).zip(v.offsets).map { (bvo, vo) ->
                        (bvo.first + bvo.second + vo).coerceIn(-12, 12).toDouble()
                    },
                )
            }
        }
    }

    fun forBrand(brand: String, version: String? = null): List<BrandCurve> =
        all.filter { it.brand == brand && (version == null || it.version == version) }
}

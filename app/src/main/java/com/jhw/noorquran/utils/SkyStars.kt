package com.jhw.noorquran.utils

import kotlin.random.Random

/**
 * The stars of the Fajr and Isha skies, and where they may not go: a star near a letter reads as a dot of it.
 * Pure, so the share pictures are tested against their text.
 */
object SkyStars {

    data class Star(val x: Float, val y: Float, val radius: Float, val alpha: Int)

    /** A rectangle that has text in it, in the sky's own pixels. */
    data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /** The same sky every time: [unit] is 1/390 of the width the prototype drew at. */
    fun place(width: Float, height: Float, unit: Float): List<Star> {
        val random = Random(SEED)
        val heightUnits = height / unit
        return List(if (heightUnits > TALL_SKY_UNITS) 70 else 36) { i ->
            val x = random.nextFloat() * width
            val y = (6 + random.nextFloat() * heightUnits * 0.5f) * unit
            Star(x, y, (if (i % 5 == 0) 1.6f else 0.9f) * unit, if (i % 3 == 0) 215 else 115)
        }
    }

    /** True when a circle comes within [margin] of [area]. */
    fun touches(x: Float, y: Float, radius: Float, area: Area, margin: Float): Boolean {
        val reach = radius + margin
        return x + reach > area.left && x - reach < area.right && y + reach > area.top && y - reach < area.bottom
    }

    /** The stars that keep [margin] from every area. */
    fun clearOf(stars: List<Star>, areas: List<Area>, margin: Float): List<Star> =
        if (areas.isEmpty()) stars else stars.filter { star -> areas.none { touches(star.x, star.y, star.radius, it, margin) } }

    private const val SEED = 1448
    private const val TALL_SKY_UNITS = 600
}

package com.jhw.noorquran.presentation.components

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Where the compass's drawings stand, in its own units (320 wide, the centre at 0, up is negative y), and whether
 * two of them touch. Pure geometry, so it is unit tested.
 */
object QiblaLayout {

    /** A box with its sides along the axes. */
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun grown(by: Float) = Box(left - by, top - by, right + by, bottom + by)

        val corners: List<Pair<Float, Float>>
            get() = listOf(left to top, right to top, right to bottom, left to bottom)

        /** The farthest any of it is from the centre. */
        val reach: Float get() = corners.maxOf { (x, y) -> hypot(x, y) }
    }

    /** The Kaaba itself, pointing up. */
    val KAABA = Box(-15f, -142f, 15f, -112f)

    /** The arrow's head and its shaft, round end included. */
    val ARROW = Box(-11f, -98f, 11f, -39.5f)

    /** Nothing in the middle may come this close to the centre's arrow. */
    val ARROW_START: Float get() = -ARROW.bottom

    /** Room kept between a name and the Kaaba or its arrow. */
    const val MARGIN = 3f

    /**
     * True when [label], drawn pointing up, would touch the Kaaba or its arrow once the Kaaba stands [turn] degrees
     * clockwise from the label.
     */
    fun touchesKaaba(label: Box, turn: Double): Boolean {
        val grown = label.grown(MARGIN)
        return listOf(KAABA, ARROW).any { overlaps(grown.corners, rotate(it.corners, turn)) }
    }

    private fun rotate(points: List<Pair<Float, Float>>, degrees: Double): List<Pair<Double, Double>> {
        val radians = Math.toRadians(degrees)
        val c = cos(radians)
        val s = sin(radians)
        return points.map { (x, y) -> x * c - y * s to x * s + y * c }
    }

    /** Two convex shapes overlap unless one of their sides' directions separates them. */
    private fun overlaps(first: List<Pair<Float, Float>>, second: List<Pair<Double, Double>>): Boolean {
        val a = first.map { (x, y) -> x.toDouble() to y.toDouble() }
        return (axes(a) + axes(second)).none { axis ->
            val (minA, maxA) = project(a, axis)
            val (minB, maxB) = project(second, axis)
            maxA < minB || maxB < minA
        }
    }

    private fun axes(shape: List<Pair<Double, Double>>) = shape.indices.map { index ->
        val (x1, y1) = shape[index]
        val (x2, y2) = shape[(index + 1) % shape.size]
        -(y2 - y1) to (x2 - x1)
    }

    private fun project(shape: List<Pair<Double, Double>>, axis: Pair<Double, Double>): Pair<Double, Double> {
        val values = shape.map { (x, y) -> x * axis.first + y * axis.second }
        return values.min() to values.max()
    }
}

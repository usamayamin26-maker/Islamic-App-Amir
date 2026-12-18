package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.DailyGoal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalMathTest {
    private val today = LocalDate.of(2026, 12, 17)
    private fun day(ago: Long, read: Int, target: Int = 20) = DailyGoal(today.minusDays(ago), target, read)

    @Test
    fun `nothing read yet is zero everywhere, with the first target`() {
        val stats = GoalMath.statsOf(emptyList(), today)
        assertEquals(List(7) { 0 }, stats.week.map { it.read })
        assertEquals(20, stats.today.target)
        assertEquals(listOf(0, 0, 0), listOf(stats.streak, stats.bestStreak, stats.monthTotal))
    }

    @Test
    fun `an unfinished today breaks no streak, an unfinished yesterday does`() {
        assertEquals(3, GoalMath.statsOf(listOf(day(3, 20), day(2, 25), day(1, 20), day(0, 5)), today).streak)
        assertEquals(4, GoalMath.statsOf(listOf(day(3, 20), day(2, 25), day(1, 20), day(0, 20)), today).streak)
        val broken = GoalMath.statsOf(listOf(day(9, 20), day(8, 20), day(7, 20), day(1, 19), day(0, 20)), today)
        assertEquals(1, broken.streak)
        assertEquals(3, broken.bestStreak)
        assertEquals(0, GoalMath.statsOf(listOf(day(3, 20), day(2, 20)), today).streak)
    }

    @Test
    fun `a new target leaves the days before as they were`() {
        val stats = GoalMath.statsOf(listOf(day(10, 3, 10), day(2, 10, 10), day(0, 12, 50)), today)
        assertEquals(listOf(10, 10, 10, 10, 10, 10, 50), stats.week.map { it.target })
        assertEquals(listOf(0, 0, 0, 0, 10, 0, 12), stats.week.map { it.read })
        assertEquals(1, stats.bestStreak)
    }

    @Test
    fun `the month's total begins on the first`() {
        assertEquals(37, GoalMath.statsOf(listOf(day(17, 100), day(16, 30), day(0, 7)), today).monthTotal)
    }
}

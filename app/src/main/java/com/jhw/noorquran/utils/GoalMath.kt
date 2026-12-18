package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.GoalStats
import java.time.LocalDate

object GoalMath {
    const val DEFAULT_TARGET = 20
    val TARGETS = 5..100
    const val TARGET_STEP = 5
    const val WEEK = 7

    /** [rows] are the days that something was read or a target was set, in any order. */
    fun statsOf(rows: List<DailyGoal>, today: LocalDate): GoalStats {
        val past = rows.filter { it.date <= today }.sortedBy { it.date }
        val reached = past.filter { it.isReached }.map { it.date }
        var best = 0
        var run = 0
        var last: LocalDate? = null
        reached.forEach { date ->
            run = if (date.minusDays(1) == last) run + 1 else 1
            best = maxOf(best, run)
            last = date
        }
        // A today that is not reached yet breaks nothing.
        val isRunning = last == today || last == today.minusDays(1)
        return GoalStats(
            week = (WEEK - 1L downTo 0L).map { dayOf(past, today.minusDays(it)) },
            streak = if (isRunning) run else 0,
            bestStreak = best,
            monthTotal = past.filter { it.date.year == today.year && it.date.month == today.month }.sumOf { it.read },
        )
    }

    /** A day without a row has the target of the last one before it. */
    private fun dayOf(sorted: List<DailyGoal>, date: LocalDate): DailyGoal {
        val newest = sorted.lastOrNull { it.date <= date }
        return if (newest?.date == date) newest else DailyGoal(date, newest?.target ?: DEFAULT_TARGET, 0)
    }
}

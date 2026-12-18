package com.jhw.noorquran.utils

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import java.math.BigDecimal

/**
 * A collection is read in pages of [PAGE_SIZE], cut by place (position, from 0), never by number: the numbers
 * have gaps (Muslim starts 3, 4, 15, 93) and second texts ("402.2"), so number 100 is not on page 4.
 */
object HadithPaging {
    const val PAGE_SIZE = 25

    /** Pages count from 1. */
    fun pageOf(position: Int): Int = position / PAGE_SIZE + 1

    fun pages(total: Int): Int = (total + PAGE_SIZE - 1) / PAGE_SIZE

    /** The place of a page's first hadith. */
    fun firstPosition(page: Int): Int = (page - 1) * PAGE_SIZE

    /** 402 < 402.2 < 403; a number that is not one sorts last. */
    fun compare(a: String, b: String): Int {
        val x = a.toBigDecimalOrNull()
        val y = b.toBigDecimalOrNull()
        return when {
            x != null && y != null -> x.compareTo(y)
            x != null -> -1
            y != null -> 1
            else -> a.compareTo(b)
        }
    }

    /** What a person typed: "7", "٧", "402.2". Null when it is no number. */
    fun numberOf(typed: String): String? {
        val text = LocalNumbers.toAscii(typed.trim()).replace(',', '.').replace('٫', '.')
        val value = text.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        return value.stripTrailingZeros().toPlainString()
    }

    /**
     * The place of [number] in a collection of [total] hadith, found with as few pages as can be: a guess
     * from the number first, then halving. [page] gives the numbers of one page, Room first. NOT_FOUND
     * when the collection has no such number (a gap); another failure is the page's own.
     */
    suspend fun findPosition(
        number: String,
        total: Int,
        page: suspend (Int) -> ApiResult<List<String>>,
    ): ApiResult<Int> {
        val wanted = number.toBigDecimalOrNull() ?: return ApiResult.Failure(ApiError.NOT_FOUND)
        var low = 1
        var high = pages(total)
        var guess = wanted.toInt().let { (it - 1) / PAGE_SIZE + 1 }.coerceIn(low, high.coerceAtLeast(low))
        var step = 0
        while (low <= high && step < MAX_STEPS) {
            val answer = page(guess)
            val numbers = answer.data ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
            if (numbers.isEmpty()) {
                high = guess - 1
            } else {
                val first = numbers.first().toBigDecimal()
                val last = numbers.last().toBigDecimal()
                when {
                    wanted < first -> high = guess - 1
                    wanted > last -> low = guess + 1
                    else -> {
                        val index = numbers.indexOfFirst { it.toBigDecimalOrNull()?.compareTo(wanted) == 0 }
                        return if (index < 0) ApiResult.Failure(ApiError.NOT_FOUND) else {
                            ApiResult.Success(firstPosition(guess) + index)
                        }
                    }
                }
                if (low <= high && step % 2 == 0) {
                    // Every other step a guess from the distance in numbers; the steps between halve.
                    val pagesAway = ((wanted - if (wanted < first) first else last).abs().toInt() + PAGE_SIZE - 1) / PAGE_SIZE
                    guess = (if (wanted < first) guess - pagesAway else guess + pagesAway).coerceIn(low, high)
                    step++
                    continue
                }
            }
            guess = (low + high) / 2
            step++
        }
        return ApiResult.Failure(ApiError.NOT_FOUND)
    }

    private fun String.toBigDecimal(): BigDecimal = toBigDecimalOrNull() ?: BigDecimal.ZERO

    private const val MAX_STEPS = 40
}

package com.jhw.noorquran.domain.entities

import java.time.LocalDate

/** Something to count. [key] is what its counts are stored under. */
data class Dhikr(val key: String, val text: String, val target: Int, val isOwn: Boolean) {
    val preset: DhikrPreset? get() = DhikrPreset.entries.find { it.key == key }

    companion object {
        val TARGETS = 1..9999
    }
}

/**
 * The dhikrs the app brings. [arabic] is letter for letter the API's dua [duaId] (tested); it is in the app so
 * that the counter also works on a first start without internet.
 */
enum class DhikrPreset(val key: String, val duaId: Int, val arabic: String, val target: Int) {
    SUBHAN_ALLAH("subhanallah", 10, "سُبْحَانَ اللَّهِ", 33),
    ALHAMDULILLAH("alhamdulillah", 11, "الْحَمْدُ لِلَّهِ", 33),
    ALLAHU_AKBAR("allahuakbar", 12, "اللَّهُ أَكْبَرُ", 34),
    ASTAGHFIRULLAH("astaghfirullah", 9, "أَسْتَغْفِرُ اللَّهَ", 100),
    LA_ILAHA_ILLALLAH("lailahaillallah", 95, "لَا إِلَهَ إِلَّا اللَّهُ", 100),
    DUROOD("durood", 96, "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ", 10),
}

/**
 * One day's counting of one dhikr. [count] is the whole day's, [rounds] how often the target was reached, and
 * [inRound] what the ring shows: it stays full at the target until the next tap begins a new round.
 */
data class TasbeehCount(
    val day: LocalDate,
    val dhikr: String,
    val target: Int,
    val count: Int = 0,
    val rounds: Int = 0,
    val inRound: Int = 0,
) {
    val isRoundFull: Boolean get() = inRound >= target

    fun plusOne(): TasbeehCount {
        val next = if (isRoundFull) 1 else inRound + 1
        return copy(count = count + 1, inRound = next, rounds = if (next >= target) rounds + 1 else rounds)
    }

    /** What was counted stays. A round that is already longer than the new target begins again. */
    fun withTarget(target: Int): TasbeehCount = when {
        target == this.target -> this
        isRoundFull || inRound >= target -> copy(target = target, inRound = 0)
        else -> copy(target = target)
    }
}

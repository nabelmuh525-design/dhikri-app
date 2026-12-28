package com.dhikri.islamic.domain.util

import com.dhikri.islamic.data.local.IslamicToolsData
import com.dhikri.islamic.data.local.entity.AyahEntity

internal object RuqyahPlan {
    const val FATIHA = 0
    const val KURSI = 1
    const val THREE = 2
    const val PAIN = 6
    val items = IslamicToolsData.ruqyahItems
    val titles = listOf("الإخلاص", "الفلق", "الناس")
    val chapters = mapOf(1 to "الفاتحة", 2 to "البقرة", 112 to "الإخلاص", 113 to "الفلق", 114 to "الناس")
    val parts = items[THREE].text.split("\n\n").also { require(it.size == titles.size) }

    // One tap per surah. Only after all three does a round count as complete.
    fun target(i: Int, seven: Boolean): Int = when {
        i == FATIHA && seven -> 7
        i == THREE -> items[i].repeatCount * parts.size
        else -> items[i].repeatCount
    }

    fun next(counts: IntArray, seven: Boolean, after: Int = -1): Int =
        (1..items.size).map { (after + it) % items.size }.firstOrNull {
            counts[it] < target(it, seven)
        } ?: -1

    fun playlist(choice: Int, seven: Boolean, fatiha: List<AyahEntity>, kursi: List<AyahEntity>,
                 lastThree: List<AyahEntity>): List<AyahEntity> = buildList {
        if (choice == 0 || choice == 1) repeat(target(FATIHA, seven)) { addAll(fatiha) }
        if (choice == 0 || choice == 2) addAll(kursi)
        if (choice == 0 || choice == 3) repeat(items[THREE].repeatCount) { addAll(lastThree) }
    }
}

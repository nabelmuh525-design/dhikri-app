package com.dhikri.islamic.domain.util

// IDs refer to the bundled Hisn al-Muslim records, including existing databases.
internal object AdhkarReading {
    fun include(category: Int, id: Int, mode: String): Boolean =
        category != 27 || when (mode) {
            "morning" -> id != 23
            "evening" -> id !in 19..21
            else -> true
        }

    fun count(id: Int, stored: Int) = when (id) {
        9, 153 -> 7
        124, 135 -> 3
        else -> stored.coerceAtLeast(1)
    }

    fun wording(category: Int, id: Int, mode: String, source: String): String {
        if (category != 27 || !source.contains("[") || mode == "all") return source
        val main = source.substringBefore("[").trim()
        if (mode == "morning") return main
        if (mode != "evening") return source
        // Use the recorded evening variant, retaining any shared opening/ending.
        val evening = source.substringAfterLast("قال: ", "").substringBefore("]").trim()
        if (evening.isBlank()) return source
        return when (id) {
            3 -> {
                val start = main.indexOf("رَبِّ أَسْأَلُكَ")
                val end = main.indexOf("رَبِّ أَعُوذُ")
                if (start < 0 || end <= start) return source
                main.replaceRange(start, end, evening + " ")
                    .replace("أَصْبَحْنَا وَأَصْبَحَ", "أَمْسَيْنَا وَأَمْسَى")
            }
            4, 15 -> evening
            6 -> main.replace("أَصْبَحْتُ", "أَمْسَيْتُ")
            7 -> main.replace("أَصْبَحَ", "أَمْسَى")
            16 -> main.replace("أَصْبَحْنا", "أَمْسَيْنَا")
            else -> source
        }
    }
}

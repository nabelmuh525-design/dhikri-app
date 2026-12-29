package com.dhikri.islamic.data.podcast

/** A fixed subset of https://www.mp3quran.net/api/v3/radios?language=ar.
 * Only the station identifier is used for favorites. Never accept URLs from preferences. */
internal data class RadioStation(val id: Int, val name: String, private val path: String) {
    val trackId = "radio_$id"
    val stream = "https://backup.qurango.net/radio/$path"
}

internal object QuranRadio {
    const val GROUP = "radio"
    val stations = listOf(
        RadioStation(108, "تلاوات متنوعة", "mix"),
        RadioStation(74, "محمود خليل الحصري", "mahmoud_khalil_alhussary"),
        RadioStation(69, "محمد صديق المنشاوي", "mohammed_siddiq_alminshawi"),
        RadioStation(32, "عبدالباسط عبدالصمد", "abdulbasit_abdulsamad"),
        RadioStation(79, "مشاري العفاسي", "mishary_alafasi"),
        RadioStation(58, "ياسر الدوسري", "yasser_aldosari"),
        RadioStation(63, "ماهر المعيقلي", "maher"),
        RadioStation(17, "سعد الغامدي", "saad_alghamdi"),
        RadioStation(18, "سعود الشريم", "saud_alshuraim"),
        RadioStation(33, "عبدالرحمن السديس", "abdulrahman_alsudaes"),
        RadioStation(3, "أحمد العجمي", "ahmad_alajmy"),
        RadioStation(38, "عبدالله عواد الجهني", "abdullah_aljohany"),
        RadioStation(64, "محمد الطبلاوي", "mohammad_altablaway"),
        RadioStation(2, "شيخ أبو بكر الشاطري", "shaik_abu_bakr_al_shatri")
    )

    fun retryDelay(attempt: Int): Long? = when (attempt) {
        0 -> 1_000L
        1 -> 3_000L
        2 -> 6_000L
        else -> null
    }

    fun find(trackId: String) = stations.firstOrNull { it.trackId == trackId }
}

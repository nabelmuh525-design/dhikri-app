package com.dhikri.islamic.data.podcast

// Only built-in identifiers are restored. No playable URLs from preferences or intents.
internal data class RadioStation(
    val id: Int, val name: String, val stream: String,
    val country: String? = null, val alternative: String? = null,
    val regional: Boolean = false
) {
    val trackId = "radio_$id"
    fun source(attempt: Int) = if (attempt % 2 == 1) alternative ?: stream else stream
}

internal object QuranRadio {
    const val GROUP = "radio"
    private fun reader(id: Int, name: String, path: String, port: Int) =
        RadioStation(id, name, "https://backup.qurango.net/radio/$path",
            alternative = "https://serverkw.quran-uni.com:$port/;")

    private fun classic(id: Int, country: String, city: String, slug: String) =
        RadioStation(id, "أوّاب زمان • $city", "https://awwabradio.com/$slug-z", country)

    val stations = listOf(
        reader(74, "محمود خليل الحصري", "mahmoud_khalil_alhussary", 8018),
        reader(69, "محمد صديق المنشاوي", "mohammed_siddiq_alminshawi", 8074),
        reader(32, "عبدالباسط عبدالصمد", "abdulbasit_abdulsamad", 8004),
        reader(58, "ياسر الدوسري", "yasser_aldosari", 8168),
        reader(63, "ماهر المعيقلي", "maher", 8014),
        reader(17, "سعد الغامدي", "saad_alghamdi", 8026),
        reader(18, "سعود الشريم", "saud_alshuraim", 8194),
        reader(33, "عبدالرحمن السديس", "abdulrahman_alsudaes", 8196),
        reader(3, "أحمد العجمي", "ahmad_alajmy", 8184),
        reader(38, "عبدالله عواد الجهني", "abdullah_aljohany", 8066),
        reader(64, "محمد الطبلاوي", "mohammad_altablaway", 8078),
        reader(2, "شيخ أبو بكر الشاطري", "shaik_abu_bakr_al_shatri", 8162),
        RadioStation(1001, "إذاعة القرآن الكريم الأردنية", "https://jrtv-live.ercdn.net/jrradio/quranradio.m3u8", "الأردن"),
        RadioStation(1002, "إذاعة القرآن الكريم • نابلس", "https://streaming.zaytonatube.com:8081/holyquran/holyquran/index.m3u8", "فلسطين"),
        classic(1003, "السعودية", "الرياض", "riyadh"),
        classic(1004, "مصر", "القاهرة", "cairo"),
        classic(1005, "سوريا", "دمشق", "damascus"),
        RadioStation(1006, "إذاعة القرآن الكريم • 93.3", "https://audio.osina.cloud:7987/stream", "لبنان"),
        classic(1007, "العراق", "بغداد", "baghdad"),
        classic(1008, "الكويت", "الكويت", "kuwait"),
        RadioStation(1009, "إذاعة القرآن الكريم • الشارقة", "https://l3.itworkscdn.net/smcquranlive/quranradiolive/icecast.audio", "الإمارات"),
        classic(1010, "قطر", "الدوحة", "doha"),
        classic(1011, "البحرين", "المنامة", "manama"),
        classic(1012, "سلطنة عُمان", "مسقط", "muscat"),
        RadioStation(1013, "إذاعة القرآن الكريم • صنعاء", "https://halo.streamerr.co/listen/quran_kareem/radio.mp3", "اليمن"),
        RadioStation(1014, "إذاعة القرآن", "https://tijaniyyah.asuscomm.com:8000/stream/2/", "السودان"),
        classic(1015, "ليبيا", "طرابلس", "tripoli"),
        classic(1016, "تونس", "تونس", "tunis"),
        RadioStation(1017, "إذاعة القرآن الكريم الجزائرية", "https://webradio1.tda.dz:8001/Coran_64K.mp3", "الجزائر"),
        classic(1018, "المغرب", "الرباط", "rabat"),
        RadioStation(1019, "إذاعة التوحيد", "https://stream.zeno.fm/r4b1b16mms8uv", "جزر القمر"),
        RadioStation(1020, "عبد الباسط • رواية ورش", "https://serverkw.quran-uni.com:8210/;", "موريتانيا", regional = true),
        RadioStation(1021, "ترجمة معاني القرآن بالصومالية", "https://serverkw.quran-uni.com:8020/;", "الصومال", regional = true),
        RadioStation(1022, "ترجمة معاني القرآن بالفرنسية", "https://serverkw.quran-uni.com:8102/;", "جيبوتي", regional = true)
    )

    fun retryDelay(attempt: Int): Long? = when (attempt) {
        0 -> 1_000L
        1 -> 3_000L
        2 -> 6_000L
        else -> null
    }

    fun find(trackId: String) = stations.firstOrNull { it.trackId == trackId }
}

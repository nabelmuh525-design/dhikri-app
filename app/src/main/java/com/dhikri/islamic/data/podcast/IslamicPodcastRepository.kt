package com.dhikri.islamic.data.podcast

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class PodcastCategory(val labelArabic: String) {
    ALL("الكل"),
    TAFSIR("تفسير القرآن"),
    SEERAH("السيرة النبوية"),
    FAITH("وعي وتزكية"),
    HISTORY("التاريخ والأنبياء"),
    SHARIA("فكر وشرعي")
}

data class PodcastShow(
    val id: String,
    val titleArabic: String,
    val hostArabic: String,
    val descriptionArabic: String,
    val rssUrl: String,
    val category: PodcastCategory
)

data class PodcastEpisode(
    val id: String,
    val title: String,
    val audioUrl: String,
    val durationLabel: String,
    val publishedLabel: String,
    val publishedMillis: Long = 0L,
    val summary: String
)

object IslamicPodcastRepository {

    val shows: List<PodcastShow> = listOf(
        PodcastShow(
            id = "omam",
            titleArabic = "أُمم",
            hostArabic = "ميرنا الزيني",
            descriptionArabic = "قصص من القرآن والسيرة والتاريخ الإسلامي، من هاجر وبلقيس إلى عمّار بن ياسر.",
            rssUrl = "https://feeds.simplecast.com/mSjz_vxW",
            category = PodcastCategory.HISTORY
        ),
        PodcastShow(
            id = "mokhtasar_tafsir",
            titleArabic = "المختصر في تفسير القرآن الكريم",
            hostArabic = "الطبعة السابعة الصوتية",
            descriptionArabic = "تلاوة وتفسير مبسّط لمعاني الآيات، مع حلقة مستقلة لكل سورة.",
            rssUrl = "https://anchor.fm/s/fbad4c00/podcast/rss",
            category = PodcastCategory.TAFSIR
        ),
        PodcastShow(
            id = "waey",
            titleArabic = "وعي",
            hostArabic = "حازم الصديق وأحمد عامر وشريف علي",
            descriptionArabic = "حوارات شبابية عن الإيمان والعادات والعلاقات في حياة المسلم.",
            rssUrl = "https://feeds.soundcloud.com/users/soundcloud%3Ausers%3A1073536591/sounds.rss",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "eh_elmoshkela",
            titleArabic = "إيه المشكلة",
            hostArabic = "أمير منير ومحمد الغليظ وياسر ممدوح",
            descriptionArabic = "نقاشات حول أسئلة الشباب اليومية من منظور إسلامي.",
            rssUrl = "https://anchor.fm/s/db806fac/podcast/rss",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "sakinah",
            titleArabic = "سكينة",
            hostArabic = "د. خالد الجابر وعزام الشثري",
            descriptionArabic = "حوار في علم النفس الإسلامي وفهم المشاعر والصحة النفسية.",
            rssUrl = "https://anchor.fm/s/e190ed90/podcast/rss",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "insan_radio",
            titleArabic = "إذاعة إنسان",
            hostArabic = "جمعية إنسان الخيرية",
            descriptionArabic = "لقاءات عن التربية والأسرة والقيم وأثرها في المجتمع.",
            rssUrl = "https://anchor.fm/s/b67a914c/podcast/rss",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "suwaidan_seerah",
            titleArabic = "السيرة النبوية وقصص الأنبياء",
            hostArabic = "د. طارق السويدان",
            descriptionArabic = "سرد لأحداث السيرة النبوية وقصص الأنبياء عليهم السلام.",
            rssUrl = "https://anchor.fm/s/3568c164/podcast/rss",
            category = PodcastCategory.SEERAH
        ),
        PodcastShow(
            id = "amer_seerah",
            titleArabic = "السيرة النبوية مع أحمد عامر",
            hostArabic = "أحمد عامر",
            descriptionArabic = "مواقف من حياة النبي ﷺ وصحابته ودروسها في حياتنا اليومية.",
            rssUrl = "https://anchor.fm/s/b9963fd4/podcast/rss",
            category = PodcastCategory.SEERAH
        ),
        PodcastShow(
            id = "islamic_history_stories",
            titleArabic = "قصص من التاريخ الإسلامي",
            hostArabic = "Abdelmoula Lekhlif",
            descriptionArabic = "شخصيات وأحداث من عصور مختلفة في التاريخ الإسلامي.",
            rssUrl = "https://anchor.fm/s/7b23618c/podcast/rss",
            category = PodcastCategory.HISTORY
        ),
        PodcastShow(
            id = "shaarawi",
            titleArabic = "خواطر الشعراوي",
            hostArabic = "الشيخ محمد متولي الشعراوي",
            descriptionArabic = "خواطر في معاني الآيات ودلالات الألفاظ القرآنية.",
            rssUrl = "https://anchor.fm/s/d9330c78/podcast/rss",
            category = PodcastCategory.TAFSIR
        ),
        PodcastShow(
            id = "nabulsi_shuara",
            titleArabic = "تفسير سورة الشعراء",
            hostArabic = "د. محمد راتب النابلسي",
            descriptionArabic = "دروس في آيات سورة الشعراء وقصص الأنبياء الواردة فيها.",
            rssUrl = "https://anchor.fm/s/f37cf51c/podcast/rss",
            category = PodcastCategory.TAFSIR
        ),
        PodcastShow(
            id = "shanqiti_waqiah",
            titleArabic = "تفسير سورة الواقعة",
            hostArabic = "الشيخ عبد الله بن محمد الأمين الشنقيطي",
            descriptionArabic = "مجالس في تفسير سورة الواقعة من دروس المسجد النبوي.",
            rssUrl = "https://islamhouse.com/pc/2828752",
            category = PodcastCategory.TAFSIR
        ),
        PodcastShow(
            id = "fahem",
            titleArabic = "بودكاست فاهم",
            hostArabic = "حوارات إسلامية وتوعوية شبابية",
            descriptionArabic = "حوارات عميقة ومبسطة تناقش التحديات الإيمانية والفكرية والاجتماعية للشباب المسلم.",
            rssUrl = "https://feeds.simplecast.com/flyig0Ev",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "tarweeha",
            titleArabic = "بودكاست ترويحة",
            hostArabic = "تأملات إيمانية وقصص من السيرة",
            descriptionArabic = "رحلة تأملية هادئة تتناول حكم الخالق في أحداث الحياة ومواقف السيرة النبوية.",
            rssUrl = "https://feeds.simplecast.com/BPaX8PyE",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "fiqh_alnafs",
            titleArabic = "فقه النفس / مكاني",
            hostArabic = "د. عبد الرحمن ذاكر الهاشمي",
            descriptionArabic = "جلسات في فقه النفس في القرآن والتزكية وبناء الوعي النفسي والتربوي.",
            rssUrl = "https://anchor.fm/s/ef921ef0/podcast/rss",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "samir_mustafa",
            titleArabic = "دروس الشيخ سمير مصطفى",
            hostArabic = "الشيخ سمير مصطفى — القناة الرسمية",
            descriptionArabic = "دروس ومحاضرات صوتية نقية في السيرة النبوية والرقائق والتربية الإيمانية.",
            rssUrl = "https://storage.googleapis.com/cvsender/cv/podcast_feed.xml",
            category = PodcastCategory.FAITH
        ),
        PodcastShow(
            id = "badr_mishari_seerah",
            titleArabic = "دروس السيرة النبوية",
            hostArabic = "الشيخ بدر المشاري",
            descriptionArabic = "السيرة النبوية كاملة بأسلوب مؤثر وشيّق من المولد حتى الوفاة للشيخ بدر المشاري.",
            rssUrl = "https://media.rss.com/prophetic-seerah-badr-mishary/feed.xml",
            category = PodcastCategory.SEERAH
        ),
        PodcastShow(
            id = "majalis_seerah",
            titleArabic = "مجالس السيرة النبوية",
            hostArabic = "د. محمد إلهامي",
            descriptionArabic = "مجالس تحليلية وتاريخية تستقرئ الدروس والسنن من أحداث السيرة النبوية.",
            rssUrl = "https://anchor.fm/s/10c25d534/podcast/rss",
            category = PodcastCategory.SEERAH
        ),
        PodcastShow(
            id = "awfi_seerah",
            titleArabic = "السيرة النبوية",
            hostArabic = "الشيخ إسماعيل العوفي",
            descriptionArabic = "سلسلة صوتية مرتّبة في السيرة النبوية بأسلوب هادئ وواضح.",
            rssUrl = "https://anchor.fm/s/6e9b9510/podcast/rss",
            category = PodcastCategory.SEERAH
        ),
        PodcastShow(
            id = "prophets_stories",
            titleArabic = "قصص الأنبياء",
            hostArabic = "سلسلة قصص الأنبياء الموثقة",
            descriptionArabic = "حكايات الأنبياء عليهم السلام كما وردت في القرآن الكريم والسنة النبوية.",
            rssUrl = "https://feeds.simplecast.com/_1G3PqYA",
            category = PodcastCategory.HISTORY
        ),
        PodcastShow(
            id = "ask_history",
            titleArabic = "اسألوا التاريخ",
            hostArabic = "التاريخ الإسلامي والإنساني",
            descriptionArabic = "حلقات سردية مشوّقة تسلط الضوء على محطات التاريخ الإسلامي والعالمي.",
            rssUrl = "https://feeds.simplecast.com/1h1JA2Dr",
            category = PodcastCategory.HISTORY
        ),
        PodcastShow(
            id = "shari_forum",
            titleArabic = "بودكاست شرعي",
            hostArabic = "منتدى العلماء",
            descriptionArabic = "منصة حوار شرعية تعالج القضايا المعاصرة التي تهم المسلم والأمة بتأصيل وواقعية.",
            rssUrl = "https://anchor.fm/s/fc725a18/podcast/rss",
            category = PodcastCategory.SHARIA
        ),
        PodcastShow(
            id = "ghorba",
            titleArabic = "بودكاست غربة",
            hostArabic = "حوارات الهوية والفكر الإسلامي",
            descriptionArabic = "حوارات شبابية تنطلق من تساؤلات الهوية والانتماء والفكر الإسلامي المعاصر.",
            rssUrl = "https://anchor.fm/s/ecb5c54c/podcast/rss",
            category = PodcastCategory.SHARIA
        )
    )

    private val episodeCache = ConcurrentHashMap<String, List<PodcastEpisode>>()
    private val htmlTagRegex = Regex("<[^>]*>")
    private val whitespaceRegex = Regex("\\s+")

    suspend fun fetchEpisodes(
        show: PodcastShow,
        forceRefresh: Boolean = false
    ): Result<List<PodcastEpisode>> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            episodeCache[show.id]?.let { cached ->
                if (cached.isNotEmpty()) return@withContext Result.success(cached)
            }
        }
        runCatching {
            val stream = openHttpsStream(show.rssUrl)
            stream.use { input ->
                val parsed = parseRss(input)
                if (parsed.isNotEmpty()) {
                    episodeCache[show.id] = parsed
                }
                parsed
            }
        }
    }

    private fun openHttpsStream(initialUrl: String): InputStream {
        var currentUrl = initialUrl
        repeat(5) {
            val url = URL(currentUrl)
            require(url.protocol.equals("https", ignoreCase = true)) {
                "Only HTTPS podcast feeds are permitted"
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "DHIKRI-Android/4.1.0")
                setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location")
                    ?: throw IllegalStateException("Redirect without Location header")
                conn.disconnect()
                currentUrl = URL(url, loc).toString()
            } else if (code in 200..299) {
                return conn.inputStream
            } else {
                conn.disconnect()
                throw IllegalStateException("HTTP $code while loading podcast feed")
            }
        }
        throw IllegalStateException("Too many redirects while loading podcast feed")
    }

    private fun parseRss(input: InputStream): List<PodcastEpisode> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(input, "UTF-8")
        }
        val episodes = mutableListOf<PodcastEpisode>()
        var inItem = false
        var title = ""
        var audioUrl = ""
        var duration = ""
        var pubDate = ""
        var pubMillis = 0L
        var description = ""
        var guid = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && episodes.size < 2000) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item") {
                        inItem = true
                        title = ""
                        audioUrl = ""
                        duration = ""
                        pubDate = ""
                        pubMillis = 0L
                        description = ""
                        guid = ""
                    } else if (inItem) {
                        when (tag) {
                            "title" -> title = safeNextText(parser).trim()
                            "guid" -> guid = safeNextText(parser).trim()
                            "pubdate" -> {
                                val rawDate = safeNextText(parser).trim()
                                pubDate = formatShortDate(rawDate)
                                pubMillis = parsePubDateMillis(rawDate)
                            }
                            "itunes:duration", "duration" -> duration = formatDurationText(safeNextText(parser).trim())
                            "description", "itunes:summary" -> {
                                if (description.isBlank()) {
                                    description = cleanSummary(safeNextText(parser))
                                }
                            }
                            "enclosure" -> {
                                val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                                if (u.startsWith("https://", ignoreCase = true) || u.startsWith("http://", ignoreCase = true)) {
                                    audioUrl = u
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && inItem) {
                        inItem = false
                        if (title.isNotBlank() && audioUrl.isNotBlank()) {
                            episodes.add(
                                PodcastEpisode(
                                    id = guid.ifBlank { audioUrl },
                                    title = title,
                                    audioUrl = audioUrl,
                                    durationLabel = duration,
                                    publishedLabel = pubDate,
                                    publishedMillis = pubMillis,
                                    summary = description
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        // Sort chronologically ascending (Oldest / Episode 1 first) using parsed pubDate when available,
        // falling back to reversing RSS newest-first order
        val distinct = episodes.distinctBy { it.id }
        val hasValidDates = distinct.count { it.publishedMillis > 0L } >= (distinct.size / 2).coerceAtLeast(1)
        return if (hasValidDates) {
            distinct.sortedWith(compareBy<PodcastEpisode> { it.publishedMillis }.thenBy { it.title })
        } else {
            distinct.reversed()
        }
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return runCatching {
            if (parser.next() == XmlPullParser.TEXT) parser.text.orEmpty() else ""
        }.getOrDefault("")
    }

    private fun cleanSummary(raw: String): String {
        val stripped = htmlTagRegex.replace(raw, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
        return whitespaceRegex.replace(stripped, " ").trim().take(160)
    }

    private fun parsePubDateMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z"
        )
        for (pattern in patterns) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.parse(raw)?.time?.let { return it }
            }
        }
        return 0L
    }

    private fun formatShortDate(raw: String): String {
        // Convert RFC-2822 "Mon, 27 Sep 2024 ..." to clean RTL-safe "2024/09/27"
        val parts = raw.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 4) {
            val day = parts[1].padStart(2, '0')
            val month = when (parts[2].lowercase().take(3)) {
                "jan" -> "01"; "feb" -> "02"; "mar" -> "03"; "apr" -> "04"
                "may" -> "05"; "jun" -> "06"; "jul" -> "07"; "aug" -> "08"
                "sep" -> "09"; "oct" -> "10"; "nov" -> "11"; "dec" -> "12"
                else -> parts[2]
            }
            val year = parts[3]
            return "$year/$month/$day"
        }
        return raw.take(16)
    }

    private fun formatDurationText(raw: String): String {
        if (raw.isBlank()) return ""
        if (raw.contains(":")) return raw
        val totalSec = raw.toLongOrNull() ?: return raw
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}

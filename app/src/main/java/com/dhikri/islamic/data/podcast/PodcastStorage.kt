package com.dhikri.islamic.data.podcast

import android.content.Context
import com.dhikri.islamic.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class LastPlayedTrack(
    val showId: String,
    val showTitle: String,
    val trackId: String,
    val title: String,
    val audioPathOrUrl: String,
    val durationLabel: String,
    val saveProgress: Boolean
)

object PodcastStorage {

    private const val PREFS_PROGRESS = "dhikri_podcast_progress"
    private const val PREFS_OFFLINE_META = "dhikri_podcast_offline_meta"
    private const val PODCAST_DIR = "podcasts"
    private const val PREFS_LAST_PLAYED = "dhikri_last_played_track"
    private const val MAX_AUDIO_BYTES = 512L * 1024 * 1024
    private const val MAX_REDIRECTS = 6
    private const val MIN_VALID_AUDIO_BYTES = 16_384L

    private val activeDownloads = ConcurrentHashMap<String, Boolean>()

    private fun keyHash(episodeId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(episodeId.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    /**
     * Parses a Content-Range header such as "bytes 1024-2047/4096" or "bytes 1024-2047/\*"
     * and returns the total size if present, or null when unknown/invalid.
     */
    internal fun parseContentRangeStart(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""^bytes\s+(\d+)-(\d+)/(\d+|\*)$""", RegexOption.IGNORE_CASE)
            .matchEntire(header.trim()) ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    internal fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""^bytes\s+(\d+)-(\d+)/(\d+)$""", RegexOption.IGNORE_CASE)
            .matchEntire(header.trim()) ?: return null
        return match.groupValues[3].toLongOrNull()
    }

    // --- Last Played Track (Podcast or Quran Recitation) ---

    fun saveLastPlayed(context: Context, track: LastPlayedTrack) {
        if (track.trackId.isBlank() || track.audioPathOrUrl.isBlank()) return
        context.applicationContext.getSharedPreferences(PREFS_LAST_PLAYED, Context.MODE_PRIVATE)
            .edit()
            .putString("showId", track.showId)
            .putString("showTitle", track.showTitle)
            .putString("trackId", track.trackId)
            .putString("title", track.title)
            .putString("audioPathOrUrl", track.audioPathOrUrl)
            .putString("durationLabel", track.durationLabel)
            .putBoolean("saveProgress", track.saveProgress)
            .apply()
    }

    fun getLastPlayed(context: Context): LastPlayedTrack? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_LAST_PLAYED, Context.MODE_PRIVATE)
        val trackId = prefs.getString("trackId", null).orEmpty()
        val audio = prefs.getString("audioPathOrUrl", null).orEmpty()
        if (trackId.isBlank() || audio.isBlank()) return null
        return LastPlayedTrack(
            showId = prefs.getString("showId", "").orEmpty(),
            showTitle = prefs.getString("showTitle", "").orEmpty(),
            trackId = trackId,
            title = prefs.getString("title", "").orEmpty(),
            audioPathOrUrl = audio,
            durationLabel = prefs.getString("durationLabel", "").orEmpty(),
            saveProgress = prefs.getBoolean("saveProgress", true)
        )
    }

    // --- Resume Position Persistence ---

    fun savePosition(context: Context, episodeId: String, positionMs: Int, durationMs: Int) {
        if (episodeId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_PROGRESS, Context.MODE_PRIVATE)
        val key = "pos_${keyHash(episodeId)}"
        if (durationMs > 20_000 && positionMs >= durationMs - 10_000) {
            prefs.edit().remove(key).apply()
        } else if (positionMs >= 3_000) {
            prefs.edit().putInt(key, positionMs).apply()
        }
    }

    fun getSavedPosition(context: Context, episodeId: String): Int {
        if (episodeId.isBlank()) return 0
        val prefs = context.applicationContext.getSharedPreferences(PREFS_PROGRESS, Context.MODE_PRIVATE)
        return prefs.getInt("pos_${keyHash(episodeId)}", 0).coerceAtLeast(0)
    }

    // --- Offline Episode Downloads ---

    fun localAudioFile(context: Context, episodeId: String): File {
        val dir = File(context.applicationContext.filesDir, PODCAST_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "ep_${keyHash(episodeId)}.mp3")
    }

    fun isDownloaded(context: Context, episodeId: String): Boolean {
        val f = localAudioFile(context, episodeId)
        return f.exists() && f.length() > MIN_VALID_AUDIO_BYTES
    }

    fun deleteDownload(context: Context, episodeId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_OFFLINE_META, Context.MODE_PRIVATE)
        prefs.edit().remove("meta_${keyHash(episodeId)}").apply()
        val f = localAudioFile(context, episodeId)
        val part = File(f.parentFile, "${f.name}.part")
        if (part.exists()) part.delete()
        return !f.exists() || f.delete()
    }

    fun getDownloadedEpisodesForShow(context: Context, showId: String): List<PodcastEpisode> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_OFFLINE_META, Context.MODE_PRIVATE)
        val result = mutableListOf<PodcastEpisode>()
        prefs.all.forEach { (_, value) ->
            val raw = value as? String ?: return@forEach
            val parts = raw.split("\t")
            if (parts.size >= 6 && parts[0] == showId) {
                val ep = PodcastEpisode(
                    id = parts[1],
                    title = parts[2],
                    audioUrl = parts[3],
                    durationLabel = parts[4],
                    publishedLabel = parts[5],
                    summary = parts.getOrElse(6) { "" }
                )
                if (isDownloaded(context, ep.id)) {
                    result.add(ep)
                }
            }
        }
        return result
    }

    private fun saveOfflineMeta(context: Context, showId: String, ep: PodcastEpisode) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_OFFLINE_META, Context.MODE_PRIVATE)
        val clean = listOf(
            showId,
            ep.id,
            ep.title,
            ep.audioUrl,
            ep.durationLabel,
            ep.publishedLabel,
            ep.summary
        ).joinToString("\t") { it.replace("\t", " ").replace("\n", " ") }
        prefs.edit().putString("meta_${keyHash(ep.id)}", clean).apply()
    }

    private fun openFollowingRedirects(
        startUrl: String,
        resumeOffset: Long
    ): HttpURLConnection {
        var currentUrl = startUrl.trim().replaceFirst("http://", "https://", ignoreCase = true)
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val url = URL(currentUrl)
            require(url.protocol.equals("https", ignoreCase = true)) {
                "Only HTTPS audio downloads are permitted"
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "DHIKRI-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept-Encoding", "identity")
                if (resumeOffset > 0L) {
                    setRequestProperty("Range", "bytes=$resumeOffset-")
                }
            }
            val code = try {
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in 301..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect (HTTP $code) without Location header")
                }
                val resolved = URL(url, location).toString()
                currentUrl = resolved.replaceFirst("http://", "https://", ignoreCase = true)
                redirects++
                continue
            }
            return conn
        }
        throw IllegalStateException("Too many redirects (>$MAX_REDIRECTS)")
    }

    suspend fun downloadEpisode(
        context: Context,
        showId: String,
        episode: PodcastEpisode,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val epKey = keyHash(episode.id)
        if (activeDownloads.putIfAbsent(epKey, true) != null) {
            return@withContext Result.failure(IllegalStateException("هذه الحلقة قيد التنزيل حالياً"))
        }

        val target = localAudioFile(context, episode.id)
        val temp = File(target.parentFile, "${target.name}.part")
        var deleteTempOnFailure = false
        var activeConn: HttpURLConnection? = null

        try {
            var existingOffset = if (temp.exists() && temp.length() > 0L) temp.length() else 0L
            var conn = openFollowingRedirects(episode.audioUrl, existingOffset)
            activeConn = conn
            var code = conn.responseCode

            // Handle 416 Range Not Satisfiable (stale partial file) by restarting cleanly once
            if (code == 416 && existingOffset > 0L) {
                conn.disconnect()
                activeConn = null
                temp.delete()
                existingOffset = 0L
                conn = openFollowingRedirects(episode.audioUrl, 0L)
                activeConn = conn
                code = conn.responseCode
            }

            if (code !in listOf(HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_PARTIAL)) {
                deleteTempOnFailure = code in listOf(
                    HttpURLConnection.HTTP_FORBIDDEN,
                    HttpURLConnection.HTTP_NOT_FOUND,
                    HttpURLConnection.HTTP_GONE
                )
                throw IllegalStateException("HTTP $code")
            }

            val isResuming = code == HttpURLConnection.HTTP_PARTIAL && existingOffset > 0L
            if (isResuming) {
                val rangeStart = parseContentRangeStart(conn.getHeaderField("Content-Range"))
                if (rangeStart == null || rangeStart != existingOffset) {
                    // Server sent unexpected range — restart cleanly instead of corrupting the file
                    conn.disconnect()
                    activeConn = null
                    temp.delete()
                    existingOffset = 0L
                    conn = openFollowingRedirects(episode.audioUrl, 0L)
                    activeConn = conn
                    code = conn.responseCode
                    if (code != HttpURLConnection.HTTP_OK) {
                        throw IllegalStateException("HTTP $code")
                    }
                }
            }

            val actualResuming = code == HttpURLConnection.HTTP_PARTIAL && existingOffset > 0L
            val contentLength = conn.contentLengthLong
            val expectedTotalBytes = when {
                actualResuming -> {
                    parseContentRangeTotal(conn.getHeaderField("Content-Range"))
                        ?: if (contentLength > 0L) existingOffset + contentLength else -1L
                }
                contentLength > 0L -> contentLength
                else -> -1L
            }

            if (expectedTotalBytes > MAX_AUDIO_BYTES) {
                deleteTempOnFailure = true
                error("حجم الملف الصوتي يتجاوز ٥١٢ ميغابايت")
            }
            var copied = if (actualResuming) existingOffset else 0L
            var lastPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(temp, actualResuming).use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        if (copied + read > MAX_AUDIO_BYTES) {
                            deleteTempOnFailure = true
                            error("حجم الملف الصوتي يتجاوز ٥١٢ ميغابايت")
                        }
                        output.write(buf, 0, read)
                        copied += read
                        if (expectedTotalBytes > 0L) {
                            val pct = ((copied * 100L) / expectedTotalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }

            // Reject truncated or suspiciously small files
            if (expectedTotalBytes > 0L && copied < expectedTotalBytes) {
                throw IllegalStateException("اكتمل التنزيل بشكل ناقص ($copied / $expectedTotalBytes بايت)")
            }
            if (copied <= MIN_VALID_AUDIO_BYTES) {
                deleteTempOnFailure = true
                throw IllegalStateException("الملف الصوتي المحمّل غير مكتمل أو فارغ")
            }

            // Atomically promote verified .part file without destroying previous valid copy on failure
            val backup = if (target.exists()) File(target.parentFile, "${target.name}.bak") else null
            if (backup != null) {
                if (backup.exists()) backup.delete()
                check(target.renameTo(backup)) { "تعذر تجهيز النسخة الاحتياطية للملف السابق" }
            }
            if (!temp.renameTo(target)) {
                backup?.renameTo(target)
                throw IllegalStateException("تعذر اعتماد ملف الحلقة بعد التنزيل")
            }
            backup?.delete()

            saveOfflineMeta(context, showId, episode)
            onProgress(100)
            Result.success(target)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (deleteTempOnFailure) {
                temp.delete()
            }
            Result.failure(t)
        } finally {
            activeConn?.disconnect()
            activeDownloads.remove(epKey)
        }
    }
}

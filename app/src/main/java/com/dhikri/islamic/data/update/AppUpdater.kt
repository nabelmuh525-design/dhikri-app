package com.dhikri.islamic.data.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.dhikri.islamic.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class AppUpdateInfo(
    val latestVersion: String,
    val apkUrl: String,
    val sha256Url: String? = null,
    val releaseNotes: String
)

object AppUpdater {
    internal fun officialChannel(packageId: String, buildType: String): Boolean =
        packageId == "com.dhikri.islamic" && buildType == "release"

    internal val updatesEnabled: Boolean
        get() = officialChannel(BuildConfig.APPLICATION_ID, BuildConfig.BUILD_TYPE)

    private const val RELEASES_API =
        "https://api.github.com/repos/nabelmuh525-design/dhikri-app/releases/latest"
    private const val RELEASE_ROOT = "https://github.com/nabelmuh525-design/dhikri-app/releases/download/"
    internal fun releaseApk(version: String): String {
        require(version.matches(Regex("[0-9]+([.][0-9]+)+")))
        return "${RELEASE_ROOT}v$version/DHIKRI-v$version.apk"
    }

    internal fun matchesRelease(apk: String, checksum: String?): Boolean {
        val tag = apk.removePrefix(RELEASE_ROOT + "v").substringBefore('/')
        return tag.matches(Regex("[0-9]+([.][0-9]+)+")) &&
            apk == releaseApk(tag) && checksum == "$apk.sha256"
    }

    private val ALLOWED_APK_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )
    private const val MAX_APK_SIZE_BYTES = 120L * 1024L * 1024L
    private const val MIN_APK_SIZE_BYTES = 100_000L
    private const val MAX_REDIRECTS = 5

    /** Computes lowercase hex SHA-256 of raw bytes. */
    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Constant-time comparison of two hex SHA-256 digests. */
    fun constantTimeDigestEquals(expectedHex: String, actualHex: String): Boolean {
        val e = expectedHex.trim().lowercase()
        val a = actualHex.trim().lowercase()
        if (!e.matches(Regex("^[a-f0-9]{64}$")) || !a.matches(Regex("^[a-f0-9]{64}$"))) {
            return false
        }
        return MessageDigest.isEqual(e.toByteArray(Charsets.US_ASCII), a.toByteArray(Charsets.US_ASCII))
    }

    /** Returns true if candidate versionCode is strictly newer than installedVersionCode. */
    fun isVersionCodeAllowed(candidateCode: Long, installedCode: Long): Boolean =
        candidateCode > installedCode && candidateCode > 0L

    private fun openTrustedHttps(startUrl: String, connectTimeoutMs: Int, readTimeoutMs: Int): HttpsURLConnection {
        var current = startUrl.trim()
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            require(isTrustedHttpsUrl(current)) { "تم حظر رابط غير موثوق" }
            val url = URL(current)
            val conn = (url.openConnection() as? HttpsURLConnection)
                ?: error("الاتصال الآمن HTTPS غير متاح")
            conn.apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "DHIKRI-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = try {
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("تحويل HTTP $code بدون عنوان وجهة")
                current = URL(url, loc).toString()
                redirects++
                continue
            }
            return conn
        }
        error("تجاوز الحد الأقصى للتحويلات")
    }

    suspend fun checkForUpdate(): AppUpdateInfo? = lookupRelease().getOrNull()

    suspend fun lookupRelease(): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        if (!updatesEnabled) return@withContext Result.success(null)
        var conn: HttpsURLConnection? = null
        try {
            conn = (URL(RELEASES_API).openConnection() as? HttpsURLConnection) ?: error("Release metadata unavailable")
            conn.apply {
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DHIKRI-Android/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode != 200) error("Release metadata unavailable")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }

            val json = JSONObject(body)
            require(!json.optBoolean("draft") && !json.optBoolean("prerelease"))
            val tag = json.optString("tag_name").trim().removePrefix("v")
            require(tag.matches(Regex("[0-9]+([.][0-9]+)+")))
            if (!isNewerVersion(tag, BuildConfig.VERSION_NAME)) {
                return@withContext Result.success<AppUpdateInfo?>(null)
            }

            val assets = json.optJSONArray("assets") ?: error("Release metadata unavailable")
            val expected = releaseApk(tag)
            var apkUrl: String? = null
            var sha256Url: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (!isTrustedHttpsUrl(url)) continue
                if (url == expected && name == expected.substringAfterLast('/')) {
                    apkUrl = url
                } else if (url == "$expected.sha256" && name == url.substringAfterLast('/')) {
                    sha256Url = url
                }
            }
            if (apkUrl == null || sha256Url == null) error("Release metadata unavailable")

            Result.success<AppUpdateInfo?>(AppUpdateInfo(
                latestVersion = tag,
                apkUrl = apkUrl,
                sha256Url = sha256Url,
                releaseNotes = json.optString("body").ifBlank { "تحسينات وميزات جديدة لتطبيق ذِكري." }
            ))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure<AppUpdateInfo?>(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        apkUrl: String,
        sha256Url: String? = null,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(updatesDir, "dhikri-update.apk")
        var conn: HttpsURLConnection? = null

        try {
            require(isTrustedHttpsUrl(apkUrl)) { "مصدر التحديث غير موثوق" }
            // Fail-closed: SHA-256 checksum URL is mandatory for installing updates
            require(!sha256Url.isNullOrBlank() && matchesRelease(apkUrl, sha256Url)) {
                "ملف بصمة التحقق SHA-256 غير متوفر أو غير موثوق — تم إلغاء التثبيت حفاظاً على أمانك"
            }

            val expectedSha = fetchExpectedSha256(sha256Url)
                ?: error("تعذر جلب بصمة التحقق SHA-256 المطلوبة — تم إلغاء التثبيت حفاظاً على أمانك")

            if (outFile.exists()) outFile.delete()

            conn = openTrustedHttps(apkUrl, connectTimeoutMs = 15_000, readTimeoutMs = 25_000)
            if (conn.responseCode != 200) {
                error("HTTP ${conn.responseCode}")
            }

            val rawContentLen = conn.contentLengthLong
            val hasExactLength = rawContentLen > 0L
            require(!hasExactLength || rawContentLen <= MAX_APK_SIZE_BYTES) {
                "حجم ملف التحديث يتجاوز الحد الآمن"
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReportedPct = -1
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(65_536)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        downloaded += read
                        require(downloaded <= MAX_APK_SIZE_BYTES) { "تجاوز الحد الآمن للتنزيل" }
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        if (hasExactLength) {
                            val pct = ((downloaded * 100L) / rawContentLen).toInt().coerceIn(0, 99)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            conn.disconnect()
            conn = null

            require(downloaded > MIN_APK_SIZE_BYTES && (!hasExactLength || downloaded == rawContentLen)) {
                "اكتمل التحميل بشكل ناقص — حاول مرة أخرى"
            }
            onProgress(100)

            // 1. Constant-time SHA-256 verification of the downloaded APK
            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (!constantTimeDigestEquals(expectedSha, actualSha256)) {
                outFile.delete()
                error("فشل التحقق من بصمة SHA-256 لملف التحديث — تم حذف الملف")
            }

            // 2. Verify package name, non-downgrade versionCode, and full SHA-256 signing cert match
            verifyApkSignatureAndVersion(context, outFile)

            withContext(Dispatchers.Main) {
                launchApkInstaller(context, outFile)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            outFile.delete()
            throw ce
        } catch (t: Throwable) {
            outFile.delete()
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    fun isTrustedHttpsUrl(url: String): Boolean {
        return runCatching {
            val parsed = URL(url)
            parsed.protocol.equals("https", ignoreCase = true) &&
                parsed.userInfo == null && (parsed.port == -1 || parsed.port == 443) &&
                parsed.host.lowercase() in ALLOWED_APK_HOSTS
        }.getOrDefault(false)
    }

    internal fun parseSha256Token(text: String): String? {
        val token = text.trim().split(Regex("\\s+")).firstOrNull()?.trim()?.lowercase() ?: return null
        return if (token.matches(Regex("^[a-f0-9]{64}$"))) token else null
    }

    private fun fetchExpectedSha256(shaUrl: String): String? {
        var conn: HttpsURLConnection? = null
        return try {
            conn = openTrustedHttps(shaUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            if (conn.responseCode != 200) return null
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseSha256Token(text)
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractSignerDigests(sigs: Array<out android.content.pm.Signature>?): Set<String>? {
        if (sigs.isNullOrEmpty()) return null
        return sigs.map { sha256Hex(it.toByteArray()) }.toSet()
    }

    private fun allDigestsMatchConstantTime(installed: Set<String>, archive: Set<String>): Boolean {
        if (installed.isEmpty() || installed.size != archive.size) return false
        return installed.all { inst ->
            archive.any { arch -> constantTimeDigestEquals(inst, arch) }
        }
    }

    // Pie's PackageManager.getPackageArchiveInfo calls collectCertificates only
    // with GET_SIGNATURES. Still read current signers from SigningInfo on API 28+.
    @Suppress("DEPRECATION")
    internal fun archiveFlags(sdk: Int, currentSigners: Int): Int = when {
        sdk < Build.VERSION_CODES.P -> PackageManager.GET_SIGNATURES
        sdk == Build.VERSION_CODES.P -> PackageManager.GET_SIGNATURES or currentSigners
        else -> currentSigners
    }

    internal fun validateUpdate(
        expectedPackage: String, candidatePackage: String?, installedCode: Long, candidateCode: Long,
        installed: Set<String>?, archive: Set<String>?
    ) {
        require(candidatePackage == expectedPackage) { "ملف التحديث لا يخص تطبيق ذِكري" }
        require(isVersionCodeAllowed(candidateCode, installedCode)) {
            "التحديث ليس أحدث من النسخة المثبّتة (المثبّت $installedCode، الملف $candidateCode)"
        }
        require(!installed.isNullOrEmpty()) { "تعذّرت قراءة شهادة النسخة المثبّتة" }
        require(!archive.isNullOrEmpty()) { "تعذّرت قراءة شهادة ملف التحديث. أُلغي التثبيت" }
        require(allDigestsMatchConstantTime(installed, archive)) {
            "شهادة ملف التحديث مختلفة عن شهادة النسخة المثبّتة. أُلغي التثبيت"
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApkSignatureAndVersion(context: Context, apkFile: File) {
        val pm = context.packageManager
        val currentSigners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else 0
        val flags = archiveFlags(Build.VERSION.SDK_INT, currentSigners)
        val installed = pm.getPackageInfo(context.packageName, flags)
        val archive = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: error("تعذّرت قراءة ملف التحديث أو التحقق من سلامته. أُلغي التثبيت")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            validateUpdate(context.packageName, archive.packageName,
                installed.longVersionCode, archive.longVersionCode,
                extractSignerDigests(installed.signingInfo?.apkContentsSigners),
                extractSignerDigests(archive.signingInfo?.apkContentsSigners))
        } else {
            validateUpdate(context.packageName, archive.packageName,
                installed.versionCode.toLong(), archive.versionCode.toLong(),
                extractSignerDigests(installed.signatures), extractSignerDigests(archive.signatures))
        }
    }

    internal enum class InstallStep { SETTINGS, STOP, DOWNLOAD }

    internal fun nextInstallStep(allowed: Boolean, returning: Boolean) = when {
        allowed -> InstallStep.DOWNLOAD
        returning -> InstallStep.STOP
        else -> InstallStep.SETTINGS
    }

    fun mayInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val target = Uri.fromParts("package", context.packageName, null)
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        check(mayInstall(context)) { "يلزم السماح بتثبيت التطبيقات من ذِكري ثم إعادة المحاولة" }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("DHIKRI APK", uri)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        try {
            context.startActivity(installIntent)
        } catch (_: android.content.ActivityNotFoundException) {
            @Suppress("DEPRECATION")
            val fallback = Intent(Intent.ACTION_INSTALL_PACKAGE, uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                context.startActivity(fallback)
            } catch (_: android.content.ActivityNotFoundException) {
                error("تعذّر فتح مثبّت الحزم. تأكد أنه مفعّل في إعدادات الجهاز")
            }
        }
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}

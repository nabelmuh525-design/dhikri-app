package com.dhikri.islamic.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dhikri.islamic.BuildConfig
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object WhatsNewTracker {
    private const val PREFS_NAME = "dhikri_whats_new_prefs"
    private const val KEY_SEEN_VERSION = "last_seen_version_name"
    private const val KEY_DYNAMIC_VERSION = "dynamic_notes_version"
    private const val KEY_DYNAMIC_NOTES = "dynamic_notes_body"
    private const val RELEASE_TAG_API =
        "https://api.github.com/repos/nabelmuh525-design/dhikri-app/releases/tags/v"

    fun shouldShowForCurrentVersion(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getString(KEY_SEEN_VERSION, null)
        return seen != BuildConfig.VERSION_NAME
    }

    fun markCurrentVersionSeen(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SEEN_VERSION, BuildConfig.VERSION_NAME).apply()
    }

    fun saveReleaseNotes(context: Context, versionName: String, rawBody: String) {
        val cleanVer = versionName.trim().removePrefix("v")
        if (cleanVer.isBlank() || rawBody.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_DYNAMIC_VERSION, cleanVer)
            .putString(KEY_DYNAMIC_NOTES, rawBody)
            .apply()
    }

    fun parseBullets(rawBody: String): List<String> {
        // Strictly accept ONLY explicit markdown bullet lines (- / * / •) so generic 1-line CI release banners
        // never overwrite the real version highlights!
        return rawBody.lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("• ") }
            .map { it.drop(2).trim() }
            .filter {
                it.length >= 8 &&
                    !it.contains("التحديث التلقائي الموثّق") &&
                    !it.startsWith("SHA-256", ignoreCase = true) &&
                    !it.startsWith("http", ignoreCase = true)
            }
            .take(10)
    }

    fun highlightsForCurrentVersion(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVer = prefs.getString(KEY_DYNAMIC_VERSION, null)
        val savedBody = prefs.getString(KEY_DYNAMIC_NOTES, null)
        if (savedVer == BuildConfig.VERSION_NAME && !savedBody.isNullOrBlank()) {
            val parsed = parseBullets(savedBody)
            if (parsed.isNotEmpty()) return parsed
        }
        return currentHighlights()
    }

    /**
     * Automatically fetches the live GitHub Release notes for the exact installed version
     * (works whether updated in-app, via GitHub, APKPure, or Uptodown) and caches them locally.
     */
    suspend fun fetchLiveHighlightsForVersion(
        context: Context,
        versionName: String = BuildConfig.VERSION_NAME
    ): List<String>? = withContext(Dispatchers.IO) {
        val cleanVer = versionName.trim().removePrefix("v")
        runCatching {
            val conn = (URL("$RELEASE_TAG_API$cleanVer").openConnection() as? HttpsURLConnection)
                ?: return@withContext null
            conn.apply {
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DHIKRI-Android/$cleanVer")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val body = JSONObject(text).optString("body").trim()
            val parsed = parseBullets(body)
            if (parsed.isNotEmpty()) {
                saveReleaseNotes(context, cleanVer, body)
                parsed
            } else null
        }.getOrNull()
    }

    fun currentHighlights(): List<String> = listOf(
        "اختيار أكثر من قارئ داخل مشغل الآية (الحصري، المنشاوي، العفاسي، عبد الباسط) مع التبديل الفوري",
        "مشاركة الآية كصورة أنيقة بدقة عالية وتصميم كحلي وذهبي بخط حفص",
        "التحميل الجماعي لجزء عمّ بالكامل (37 سورة) للاستماع أوفلاين مع عدّاد وشريط تقدم وإمكانية الإيقاف",
        "ويدجت للشاشة الرئيسية يعرض الصلاة القادمة والوقت المتبقي والمدينة ويفتح التطبيق بضغطة",
        "تنبيهات اختيارية من الإعدادات: الورد اليومي (8:30 م)، سورة الكهف يوم الجمعة (9:00 ص)، وسورة الملك قبل النوم (10:00 م) مع فتح السورة مباشرة",
        "مؤشر تقدم الختمة الأسبوعي داخل شاشة الختمة مع حساب المعدّل اليومي وموعد الختم المتوقع",
        "تطوير المشغّل المصغّر في الرئيسية: الضغط عليه يفتح المشغّل الكامل للسورة مباشرة، والسحب يميناً أو شمالاً يوقفه ويخفيه",
        "إعادة ترتيب وتصميم صفحة الأذكار بالكامل وفق أبواب حصن المسلم الـ 134 مع اقتراح ذكي حسب الوقت وفلاتر تصنيف سريعة وتنظيف العناوين",
        "تسريع تحميل وتثبيت التحديث داخل التطبيق مع عرض سبب الخطأ الواضح إن وجد",
        "استبدال زر «آخر استماع» بتبويب «الختمة» المباشر في الشريط السفلي مع إضافة خطة الختمة الأسبوعية (7 أيام)",
        "إعادة تصميم فهرس القرآن وصفحة المصحف بإطار ذهبي مريح وشريط سريع لتغيير لون الصفحة وحجم الخط"
    )
}

@Composable
fun WhatsNewDialog(
    version: String = BuildConfig.VERSION_NAME,
    highlights: List<String>? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var displayHighlights by remember(version, highlights) {
        mutableStateOf(highlights ?: WhatsNewTracker.highlightsForCurrentVersion(context))
    }

    // Automatically fetch live release notes for this exact version from GitHub Releases
    LaunchedEffect(version, highlights) {
        if (highlights == null) {
            val live = WhatsNewTracker.fetchLiveHighlightsForVersion(context, version)
            if (!live.isNullOrEmpty()) {
                displayHighlights = live
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDark,
            border = BorderStroke(1.5.dp, SoftGold),
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SoftGold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = SoftGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "ما الجديد في ذِكري",
                            color = SoftGold,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الإصدار v$version",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                }

                HorizontalDivider(color = SoftGold.copy(alpha = 0.28f))

                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    displayHighlights.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SoftGold,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = item,
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftGold,
                        contentColor = Color(0xFF1F1604)
                    )
                ) {
                    Text(
                        text = "رائع، ابدأ الاستخدام",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

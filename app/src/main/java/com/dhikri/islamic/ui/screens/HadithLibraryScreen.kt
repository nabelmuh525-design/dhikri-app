package com.dhikri.islamic.ui.screens

import android.util.JsonReader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.SoftGold
import kotlinx.coroutines.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private val marks = Regex("[\\p{M}ـ]")
private fun plainHadith(text: String) = text.replace(marks, "")
    .replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ٱ','ا')
    .let { value -> buildString(value.length) {
        for (c in value) append(if (c.isDigit()) c.digitToInt().digitToChar() else c)
    } }

private data class Narration(val number: Int, val text: String) {
    val search = plainHadith(text)
}

private fun readCollection(file: File): List<Narration> {
    val result = ArrayList<Narration>()
    JsonReader(file.bufferedReader()).use { reader ->
        reader.beginObject()
        while (reader.hasNext()) {
            if (reader.nextName() != "hadiths") {
                reader.skipValue()
                continue
            }
            reader.beginArray()
            while (reader.hasNext()) {
                var number = 0
                var text = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "idInBook" -> number = reader.nextInt()
                        "arabic" -> text = reader.nextString().trim()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (number > 0 && text.isNotBlank()) result.add(Narration(number, text))
            }
            reader.endArray()
        }
        reader.endObject()
    }
    check(result.isNotEmpty())
    return result
}

// Pin both downloads and cached copies to the reviewed v1.2.0 files.
private fun verifiedCollection(file: File, book: String): List<Narration> {
    val expected = when (book) {
        "bukhari" -> "8b0038db684b9a37efe2f047627c8076496b2a6d05bff576272de17b6da699f7"
        "muslim" -> "530ed720dea65c7eb4d6ebfef86e9be22ed284f3cb2d33e33d1d66c8318fd24f"
        else -> error("Unknown collection")
    }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val buf = ByteArray(32768)
        while (true) {
            val size = input.read(buf)
            if (size < 0) break
            digest.update(buf, 0, size)
        }
    }
    check(digest.digest().joinToString("") { "%02x".format(it) } == expected)
    return readCollection(file)
}

private suspend fun loadCollection(dir: File, book: String): List<Narration> = withContext(Dispatchers.IO) {
    require(book == "bukhari" || book == "muslim")
    val file = File(dir, "hadith-v1.2.0-$book.json")
    if (file.exists()) {
        try { return@withContext verifiedCollection(file, book) } catch (_: Exception) { file.delete() }
    }
    val tmp = File.createTempFile(book, ".part", dir)
    val url = "https://raw.githubusercontent.com/AhmedBaset/hadith-json/v1.2.0/db/by_book/the_9_books/$book.json"
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        check(conn.responseCode == 200)
        conn.inputStream.use { input ->
            tmp.outputStream().buffered().use { out ->
                var total = 0L
                val buf = ByteArray(32768)
                while (true) {
                    ensureActive()
                    val size = input.read(buf)
                    if (size < 0) break
                    total += size
                    check(total <= 16L * 1024 * 1024)
                    if (size > 0) out.write(buf, 0, size)
                }
            }
        }
        val entries = verifiedCollection(tmp, book)
        check(tmp.renameTo(file) || file.exists())
        entries
    } finally {
        conn.disconnect()
        tmp.delete()
    }
}

@Composable
fun HadithLibraryScreen(onBack: () -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val dir = LocalContext.current.noBackupFilesDir
    var book by rememberSaveable { mutableStateOf("bukhari") }
    val title = if (book == "bukhari") "صحيح البخاري" else "صحيح مسلم"
    var query by rememberSaveable { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    val navy = tones.surface(Color(0xFF04162C))
    var library by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val prefs=LocalContext.current.getSharedPreferences("saved_hadith",android.content.Context.MODE_PRIVATE)
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf(prefs.getStringSet("ids",emptySet())?.toSet().orEmpty()) }
    val back:()->Unit={ when {selected!=0->selected=0;!library->library=true;else->onBack()} }
    BackHandler(onBack=back)
    Scaffold(containerColor=navy,contentColor=tones.ink,topBar={
        DhikriCompactTopBar(title=if(library)"الأحاديث النبوية" else title,onBack=back)
    }) { padding ->
        if(library) {
            LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                item { Rosette() }
                items(listOf("bukhari","muslim")) { id ->
                    Surface(onClick={book=id;query="";library=false},shape=androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                        border=androidx.compose.foundation.BorderStroke(1.dp,tones.accent),color=tones.paper) {
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if(id=="bukhari")"صحيح البخاري" else "صحيح مسلم",fontSize=25.sp,color=tones.ink)
                                Text(if(savedOnly)"المحفوظ • ${saved.count { it.startsWith(id) }}" else "فتح الكتاب  ‹",color=tones.accent)
                            }
                            Artwork(if(id=="bukhari")com.dhikri.islamic.R.drawable.bukhari_cover else com.dhikri.islamic.R.drawable.muslim_cover,Modifier.size(110.dp,128.dp))
                        }
                    }
                }
                item {
                    Gilded(if(savedOnly)"عرض كل الأحاديث" else "الأحاديث المحفوظة  •  ${saved.size}",Modifier.fillMaxWidth()) {savedOnly=!savedOnly}
                    Artwork(com.dhikri.islamic.R.drawable.filigree,Modifier.fillMaxWidth().height(68.dp))
                }
            }
            return@Scaffold
        }
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("المصدر: AhmedBaset/hadith-json • الترقيم حسب هذه النسخة", fontSize = 12.sp, color = tones.accent)
            key(book, attempt) {
                var entries by remember { mutableStateOf<List<Narration>?>(null) }
                var failed by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    try { entries = loadCollection(dir, book) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { failed = true }
                }
                val rows = entries
                if (failed) {
                    Text("تعذّر فتح الكتاب. تأكد من الإنترنت والمساحة المتاحة.")
                    Button(onClick = { attempt++ }) { Text("إعادة المحاولة") }
                } else if (rows == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = tones.accent)
                    Text("جارٍ فتح $title… يحتاج الكتاب إلى الإنترنت عند فتحه لأول مرة.")
                } else {
                    val opened=rows.firstOrNull{it.number==selected}
                    if(opened!=null) {
                        val keyId="$book-${opened.number}"
                        val idx=rows.indexOf(opened)
                        LazyColumn(Modifier.weight(1f)) {
                            item(key=keyId) {
                                Rosette()
                                Text("حديث رقم ${opened.number}",color=tones.accent,fontSize=20.sp)
                                Text(opened.text,Modifier.padding(vertical=20.dp),fontSize=24.sp,lineHeight=44.sp,color=tones.ink)
                                Gilded(if(keyId in saved)"إزالة من المحفوظ" else "حفظ الحديث",Modifier.fillMaxWidth()) {
                                    saved=if(keyId in saved)saved-keyId else saved+keyId
                                    prefs.edit().putStringSet("ids",saved).apply()
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            TextButton(onClick={selected=rows[idx-1].number},enabled=idx>0){Text("السابق",color=tones.accent)}
                            TextButton(onClick={selected=0}){Text("الفهرس",color=tones.accent)}
                            TextButton(onClick={selected=rows[idx+1].number},enabled=idx<rows.lastIndex){Text("التالي",color=tones.accent)}
                        }
                    } else {
                    OutlinedTextField(value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("ابحث بالنص أو الرقم", color = tones.accent) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = tones.ink,
                            unfocusedTextColor = tones.ink, focusedBorderColor = tones.accent, cursorColor = tones.accent))
                    val listState = rememberLazyListState()
                    var visible by remember { mutableStateOf(if(savedOnly) rows.filter{"$book-${it.number}" in saved} else rows) }
                    LaunchedEffect(query,saved) {
                        val available=if(savedOnly)rows.filter{"$book-${it.number}" in saved} else rows
                        val term = plainHadith(query.trim())
                        val number = term.toIntOrNull()
                        visible = if (term.isEmpty()) available else withContext(Dispatchers.Default) {
                            available.filter { if (number != null) it.number == number else term in it.search }
                        }
                        listState.scrollToItem(0)
                    }
                    if (visible.isEmpty()) Text("لا توجد نتائج في $title")
                    LazyColumn(Modifier.weight(1f), state = listState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(visible) { entry ->
                            Card(onClick={selected=entry.number},border = androidx.compose.foundation.BorderStroke(1.dp, tones.accent.copy(alpha=.68f)), colors = CardDefaults.cardColors(containerColor = tones.surface(Color(0xFF081B32)))) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("$title • رقم ${entry.number}", color = tones.accent)
                                    Text(entry.text, color = tones.ink, fontSize = 18.sp, lineHeight = 32.sp,maxLines=3,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    TextButton(onClick={selected=entry.number}) {Text("عرض الحديث كاملًا",color=tones.accent)}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

package com.dhikri.islamic.ui.screens

import android.media.MediaPlayer
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dhikri.islamic.R
import com.dhikri.islamic.data.local.IslamicToolsData
import com.dhikri.islamic.data.local.entity.AyahEntity
import com.dhikri.islamic.domain.util.*
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.*
import java.util.*

internal fun scenePhase(city: PrayerCity, now: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone(city.timeZoneId)).apply { timeInMillis = now }
    val t = PrayerTimesCalculator.computeForDate(city,cal,includeSunrise=true).associate { it.nameArabic to it.timeMillis }
    return when {
        now < t.getValue("الفجر") || now >= t.getValue("العشاء") -> "night"
        now < t.getValue("الشروق") -> "dawn"
        now >= t.getValue("المغرب") - 30*60000L -> "sunset"
        else -> "day"
    }
}

internal fun sceneTint(phase:String?): ColorFilter? {
    val v = when(phase) {
        "dawn" -> floatArrayOf(.89f,.68f,.91f,32f,12f,15f)
        "sunset" -> floatArrayOf(1.14f,.58f,.32f,24f,8f,3f)
        else -> return null
    }
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        v[0],0f,0f,0f,v[3], 0f,v[1],0f,0f,v[4], 0f,0f,v[2],0f,v[5], 0f,0f,0f,1f,0f)))
}

@Composable private fun prefs() = LocalContext.current.getSharedPreferences("study",0)
@Composable private fun Panel(block:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceVariant,
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(.45f))) {
        Column(Modifier.padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp), content=block)
    }
}
@Composable internal fun BeautifulNames(back:()->Unit) {
    val all=IslamicToolsData.asmaUlHusna
    val store=prefs()
    var favorites by remember { mutableStateOf(store.getStringSet("names",emptySet()).orEmpty().toSet()) }
    var only by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(2) }
    val shown=all.filter { (!only || it.name in favorites) && (it.name+it.meaning).contains(query.trim()) }
    val current=shown.find { it.number==selected } ?: shown.firstOrNull()
    val list=rememberLazyListState()
    val scope=rememberCoroutineScope()
    Scaffold(topBar={ DhikriCompactTopBar(title="أسماء الله الحسنى",onBack=back) }) { pad ->
        LazyColumn(Modifier.padding(pad),state=list,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    OutlinedTextField(query,{query=it},Modifier.weight(1f),singleLine=true,label={Text("ابحث بالاسم أو المعنى")})
                    FilterChip(only,{only=!only},{Text("المفضلة")},Modifier.padding(start=8.dp))
                }
            }
            if(current==null) item { Text(if(only) "لا توجد أسماء مطابقة في المفضلة" else "لا توجد نتائج") }
            else item {
                Panel {
                    val gold=MaterialTheme.colorScheme.primary
                    Box(Modifier.size(154.dp).border(1.dp,gold,CircleShape).padding(7.dp).border(2.dp,gold.copy(.45f),CircleShape),contentAlignment=Alignment.Center) {
                        Text(current.name,color=gold,fontSize=26.sp,textAlign=TextAlign.Center)
                    }
                    Text(current.meaning,textAlign=TextAlign.Center,fontSize=18.sp)
                    val saved=current.name in favorites
                    IconButton(onClick={
                        favorites=if(saved) favorites-current.name else favorites+current.name
                        store.edit().putStringSet("names",favorites).apply()
                    }) { Icon(if(saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,if(saved)"إزالة من المفضلة" else "حفظ",tint=gold) }
                }
            }
            items(shown.chunked(2)) { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    pair.forEach { n ->
                        OutlinedButton({selected=n.number;scope.launch {list.animateScrollToItem(0)}},Modifier.weight(1f),shape=RoundedCornerShape(14.dp)) {
                            Text(n.name,fontSize=18.sp)
                            if(n.name in favorites) Icon(Icons.Default.Favorite,null,Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Choose(title:String,options:List<String>,index:Int,select:(Int)->Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({open=true},Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)) {
        Text(title); Spacer(Modifier.weight(1f)); Text(options[index]);Icon(Icons.Default.ArrowDropDown,null)
    }
    if(open) AlertDialog(onDismissRequest={open=false},title={Text(title)},confirmButton={},text={
        LazyColumn(state=rememberLazyListState(index)) {
            items(options.size) { i -> Text(options[i],Modifier.fillMaxWidth().clickable {open=false;select(i)}.padding(14.dp)) }
        }
    })
}

@Composable internal fun verses(vm:DhikriViewModel,id:Int):List<AyahEntity> = key(id) {
    remember(id){vm.versesOf(id)}.collectAsState(initial=emptyList()).value
}

internal const val Basmala = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"

@Composable internal fun Session(
    lines:List<AyahEntity>, repeats:Int=1, study:Boolean=false, bookmark:String?=null,
    ruqyah:Boolean=false, readerIndex:Int=0, onReader:((Int)->Unit)?=null
) {
    if(lines.isEmpty()) { CircularProgressIndicator();return }
    val store=prefs()
    var at by rememberSaveable { mutableIntStateOf((bookmark?.let{store.getInt(it,0)} ?: 0).coerceIn(lines.indices)) }
    var round by rememberSaveable { mutableIntStateOf(1) }
    var localReader by rememberSaveable { mutableIntStateOf(0) }
    val reader=(if(onReader==null) localReader else readerIndex).coerceIn(ayahReciters.indices)
    var revealed by remember(at,reader) { mutableStateOf(false) }
    var hide by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var currentPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var status by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    val line=lines[at]
    val context = LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) playing=false }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun move(i:Int) {
        at=i;round=1;finished=false;status="";paused=false;revealed=false
        if(bookmark!=null) store.edit().putInt(bookmark,i).apply()
    }
    LaunchedEffect(playing,reader,at,round) {
        paused=false
        if(!playing) return@LaunchedEffect
        val stop: () -> Unit = {
            playing = false
            runCatching { currentPlayer?.pause() }
            status = ""
        }
        PodcastPlaybackService.takeScreenAudio(stop)
        try {
        status="جارٍ التحميل…"
        val urls=ayahAudioCandidates(ayahReciters[reader].id,line.surahId.toString().padStart(3,'0'),line.ayahNumber.toString().padStart(3,'0'),line.id)
        for(url in urls) {
            val player=MediaPlayer()
            val ready=CompletableDeferred<Boolean>()
            val done=CompletableDeferred<Boolean>()
            try {
                player.setOnErrorListener { _,_,_ -> ready.complete(false);done.complete(false);true }
                player.setOnPreparedListener { ready.complete(true) }
                player.setOnCompletionListener { done.complete(true) }
                player.setDataSource(url)
                player.prepareAsync()
                if(withTimeoutOrNull(12000){ready.await()}!=true) continue
                player.start()
                currentPlayer=player
                status="جاري الاستماع"
                var previous = -1
                var stagnant = 0
                while (!done.isCompleted) {
                    if (withTimeoutOrNull(1000L) { done.await() } != null) break
                    val position = player.currentPosition
                    stagnant = if (!paused && previous == position) stagnant + 1 else 0
                    previous = position
                    if (stagnant >= 15) break
                }
                if (!done.isCompleted || !done.await()) continue
                if(round<repeats) round++
                else if(at<lines.lastIndex) move(at+1)
                else {playing=false;finished=true;status="اكتملت التلاوة";if(bookmark!=null) store.edit().remove(bookmark).apply()}
                return@LaunchedEffect
            } catch(e:CancellationException) {throw e}
            catch(_:Exception) { /* Try another recording source for the same reciter. */ }
            finally { if(currentPlayer===player) currentPlayer=null;player.release() }
        }
        status="تعذّر تحميل التلاوة. تحقق من الإنترنت وأعد المحاولة."
        playing=false
        } finally {
            PodcastPlaybackService.dropScreenAudio(stop)
        }
    }
    val accent=com.dhikri.islamic.ui.theme.LocalTones.current.accent
    val partName=if(ruqyah) RuqyahPlan.chapters[line.surahId].orEmpty()+"  •  " else ""
    val total=lines.size*repeats
    val progress=if(finished) total else (at*repeats+round-1)
    Choose("القارئ",ayahReciters.map{it.shortLabel},reader){
        if(onReader==null) localReader=it else onReader(it)
    }
    Text("${partName}الآية ${line.ayahNumber}  •  ${at+1} من ${lines.size}",color=accent)
    if(study) Text("التكرار $round من $repeats",fontSize=16.sp)
    if(ruqyah && line.surahId in 112..114) {
        val cycle=lines.take(at+1).count { it.surahId==112 && it.ayahNumber==1 }
        Text("جولة السور الثلاث $cycle من 3",fontSize=14.sp)
    }
    if(ruqyah && line.surahId==1 && lines.count{it.surahId==1}>7) {
        Text("الفاتحة • القراءة ${at/7+1} من 7",fontSize=14.sp)
    }
    LinearProgressIndicator(progress={ progress.toFloat()/total },modifier=Modifier.fillMaxWidth())
    if(study) Row(verticalAlignment=Alignment.CenterVertically) {
        Text("اختبر حفظك بإخفاء الآيات",Modifier.weight(1f))
        Switch(hide,{hide=it;revealed=false})
    }
    if(playing || finished || status.startsWith("تعذّر")) {
        Text(if(paused)"متوقف مؤقتاً" else status, fontSize=14.sp, textAlign=TextAlign.Center)
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        TextButton({move(at-1)},enabled=at>0,contentPadding=PaddingValues(4.dp)){Text("السابقة")}
        val action=when {
            finished -> "إعادة"
            paused -> "متابعة"
            playing && currentPlayer==null -> "إلغاء"
            playing -> "إيقاف مؤقت"
            study -> "ابدأ الحفظ"
            else -> "استماع"
        }
        Gilded(action,Modifier.weight(1f)) {
            val active=currentPlayer
            if(playing && active!=null) {
                runCatching {
                    if(paused) active.start() else active.pause()
                    paused=!paused
                }.onFailure { playing=false;status="تعذّر التشغيل. أعد المحاولة." }
            } else {
                if(finished) move(0)
                playing=!playing
            }
        }
        TextButton({move(at+1)},enabled=at<lines.lastIndex,contentPadding=PaddingValues(4.dp)){Text("التالية")}
    }
    Rosette()
    if(!hide || revealed) {
        val font=com.dhikri.islamic.ui.theme.HafsFontFamily
        if(line.ayahNumber==1 && line.surahId!=1 && line.surahId!=9)
            Text(Basmala,fontFamily=font,fontSize=21.sp,textAlign=TextAlign.Center)
        Text(line.textHafsV20,fontFamily=font,fontSize=26.sp,lineHeight=48.sp,textAlign=TextAlign.Center)
    }
    if(hide) OutlinedButton({revealed=!revealed}) {
        Text(if(revealed)"إخفاء هذه الآية" else "إظهار هذه الآية فقط")
    }
}

@Composable internal fun StudyScreen(vm:DhikriViewModel,back:()->Unit) {
    val chapters by vm.surahs.collectAsState()
    var id by rememberSaveable { mutableIntStateOf(1) }
    var start by rememberSaveable { mutableIntStateOf(1) }
    var end by rememberSaveable { mutableIntStateOf(7) }
    var count by rememberSaveable { mutableIntStateOf(3) }
    var reader by rememberSaveable { mutableIntStateOf(0) }
    var training by rememberSaveable { mutableStateOf(false) }
    val all=verses(vm,id)
    fun leave(){ if(training) training=false else back() }
    BackHandler(training){leave()}
    Scaffold(topBar={DhikriCompactTopBar(title="الحفظ والتكرار",onBack={leave()})}) { pad ->
        val chapter=chapters.find{it.id==id}
        if(chapter==null) {
            Box(Modifier.padding(pad).fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
        } else key(training) {
            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(training) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("سورة "+chapter.nameArabic,Modifier.weight(1f),fontSize=21.sp)
                        TextButton({training=false}) {Text("تعديل المقطع")}
                    }
                    Panel { Session(all.filter{it.ayahNumber in start..end},repeats=count,study=true,
                        readerIndex=reader,onReader={reader=it}) }
                } else {
                    ReadingBanner(R.drawable.quran_stand,"مقطع الحفظ","سورة "+chapter.nameArabic,
                        "من الآية $start إلى $end  •  ${ayahReciters[reader.coerceIn(ayahReciters.indices)].shortLabel}")
                    Panel {
                        Choose("السورة",chapters.map{it.nameArabic},chapters.indexOf(chapter)){
                            id=chapters[it].id; start=1; end=chapters[it].ayahCount
                        }
                        val numbers=(1..chapter.ayahCount).map{it.toString()}
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)){Choose("من",numbers,start-1){start=it+1;end=maxOf(start,end)}}
                            Box(Modifier.weight(1f)){Choose("إلى",numbers.drop(start-1),end-start){end=start+it}}
                        }
                        Choose("القارئ",ayahReciters.map{it.shortLabel},reader){reader=it}
                        Text("عدد مرات تكرار كل آية",fontSize=17.sp)
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            FilledTonalIconButton({count--},enabled=count>1){Icon(Icons.Default.Remove,"تقليل التكرار")}
                            Text(count.toString(),fontSize=26.sp)
                            FilledTonalIconButton({count++},enabled=count<20){Icon(Icons.Default.Add,"زيادة التكرار")}
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            listOf(1,3,5,7,10).forEach { n ->
                                FilterChip(count==n,{count=n},{Text(n.toString())})
                            }
                        }
                    }
                    Gilded("فتح جلسة الحفظ",Modifier.fillMaxWidth()){training=true}
                    Text("يمكنك التسميع دون اتصال. تشغيل التلاوة يحتاج الإنترنت.",fontSize=14.sp)
                }
            }
        }
    }
}

@Composable internal fun RuqyahAudio(vm:DhikriViewModel,seven:Boolean) {
    var choice by rememberSaveable { mutableIntStateOf(0) }
    var reader by rememberSaveable { mutableIntStateOf(0) }
    val f=verses(vm,1)
    val k=verses(vm,2).filter{it.ayahNumber==255}
    val m=verses(vm,112)+verses(vm,113)+verses(vm,114)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Choose("المقطع",listOf("جميع الآيات","الفاتحة","آية الكرسي","السور الثلاث"),choice){choice=it}
        if(f.size==7 && k.size==1 && m.size==15) key(choice,seven) {
            Panel { Session(RuqyahPlan.playlist(choice,seven,f,k,m),ruqyah=true,readerIndex=reader,onReader={reader=it}) }
        } else CircularProgressIndicator()
        Text("تلاوة الآيات فقط. الاستماع لا يغيّر عدّاد القراءة.",fontSize=14.sp)
    }
}

@Composable internal fun ProphetsScreen(vm:DhikriViewModel,back:()->Unit) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val story=tales.getOrNull(selected)
    fun leave(){if(story==null) back() else selected=-1}
    BackHandler(story!=null){leave()}
    val list=rememberLazyListState()
    Scaffold(topBar={DhikriCompactTopBar(title=story?.title?:"قصص الأنبياء",onBack={leave()})}) { pad ->
        if(story==null) LazyColumn(Modifier.padding(pad),state=list,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            itemsIndexed(tales,key={_,t->t.key}) { i,t ->
                Surface(onClick={selected=i},shape=RoundedCornerShape(22.dp)) {
                    Box(Modifier.fillMaxWidth().heightIn(min=164.dp),contentAlignment=Alignment.BottomCenter){
                        Artwork(t.art,Modifier.matchParentSize())
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Midnight))))
                        Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(t.title,textAlign=TextAlign.Center,fontSize=23.sp,color=Color.White)
                            Text(t.reference,textAlign=TextAlign.Center,color=Color(0xffffd579))
                        }
                    }
                }
            }
        } else key(story.key) {
            val lines=verses(vm,story.id).filter{it.ayahNumber in story.range}
            var mode by rememberSaveable { mutableIntStateOf(0) }
            val store = prefs()
            val positionKey = "reading_${story.key}"
            val reading = rememberScrollState(store.getInt(positionKey, 0).coerceAtLeast(0))
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(reading, lifecycle) {
                fun savePosition() {
                    store.edit().putInt(positionKey, reading.value).apply()
                }
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) savePosition()
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer); savePosition() }
            }
            val scripture = rememberScrollState()
            val audio = rememberScrollState()
            val uri = androidx.compose.ui.platform.LocalUriHandler.current
            val context = LocalContext.current
            Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("القصة", "الآيات", "الاستماع").forEachIndexed { index, label ->
                        FilterChip(selected = mode == index, onClick = { mode = index }, label = { Text(label) })
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f)
                    .verticalScroll(when (mode) { 0 -> reading; 1 -> scripture; else -> audio })
                    .padding(vertical = 16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    if (mode == 0 && story.title != story.heading) {
                        Text(story.heading, fontSize = 23.sp, lineHeight = 34.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(story.reference, color = MaterialTheme.colorScheme.primary)
                    when (mode) {
                        0 -> {
                            Text("سرد بالمعنى مستند إلى القرآن الكريم والتفسير الميسّر",fontSize=14.sp)
                            story.paragraphs.forEach { Text(it,fontSize=20.sp,lineHeight=37.sp) }
                            OutlinedButton(onClick = { mode = 1 }) { Text("قراءة الآيات كاملة") }
                        }
                        1 -> {
                            if (lines.isEmpty()) CircularProgressIndicator()
                            lines.forEach { verse ->
                                Text(verse.textHafsV20, fontFamily=com.dhikri.islamic.ui.theme.HafsFontFamily,
                                    fontSize=25.sp, lineHeight=48.sp)
                                Text("الآية ${verse.ayahNumber}", color=MaterialTheme.colorScheme.primary)
                            }
                        }
                        else -> Panel { Session(lines,bookmark=story.mark) }
                    }
                    TextButton(onClick = {
                        runCatching { uri.openUri("https://quranenc.com/ar/browse/arabic_moyassar/${story.id}/${story.range.first}") }
                            .onFailure { android.widget.Toast.makeText(context,"تعذر فتح التفسير في المتصفح",android.widget.Toast.LENGTH_SHORT).show() }
                    }) { Text("التفسير الميسّر • مجمع الملك فهد ↗") }
                }
            }
        }
    }
}

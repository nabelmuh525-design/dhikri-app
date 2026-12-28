package com.dhikri.islamic.ui.screens

import android.media.MediaPlayer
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

@Composable private fun verses(vm:DhikriViewModel,id:Int):List<AyahEntity> = key(id) {
    remember(id){vm.versesOf(id)}.collectAsState(initial=emptyList()).value
}

@Composable private fun Session(lines:List<AyahEntity>, repeats:Int=1, study:Boolean=false, bookmark:String?=null) {
    if(lines.isEmpty()) { CircularProgressIndicator();return }
    val store=prefs()
    var at by rememberSaveable { mutableIntStateOf((bookmark?.let{store.getInt(it,0)} ?: 0).coerceIn(lines.indices)) }
    var round by rememberSaveable { mutableIntStateOf(1) }
    var reader by rememberSaveable { mutableIntStateOf(0) }
    var hide by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    val line=lines[at]
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) playing=false }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun move(i:Int) {
        at=i;round=1;finished=false;status=""
        if(bookmark!=null) store.edit().putInt(bookmark,i).apply()
    }
    LaunchedEffect(playing,reader,at,round) {
        if(!playing) return@LaunchedEffect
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
                status="جاري الاستماع"
                if(!done.await()) continue
                if(round<repeats) round++
                else if(at<lines.lastIndex) move(at+1)
                else {playing=false;finished=true;status="اكتملت التلاوة";if(bookmark!=null) store.edit().remove(bookmark).apply()}
                return@LaunchedEffect
            } catch(e:CancellationException) {throw e}
            catch(_:Exception) { /* Try another recording source for the same reciter. */ }
            finally { player.release() }
        }
        status="تعذّر تحميل التلاوة. تحقق من الإنترنت وأعد المحاولة."
        playing=false
    }
    Choose("القارئ",ayahReciters.map{it.shortLabel},reader){reader=it}
    Text("الآية ${line.ayahNumber}   •   ${at+1} من ${lines.size}"+if(study)"   •   التكرار $round من $repeats" else "")
    LinearProgressIndicator(progress={ (at+1f)/lines.size },modifier=Modifier.fillMaxWidth())
    if(study) Row(verticalAlignment=Alignment.CenterVertically) {
        Text("إخفاء الآيات",Modifier.weight(1f));Switch(hide,{hide=it})
    }
    if(!hide) Text(line.textTanzilUthmani,fontFamily=com.dhikri.islamic.ui.theme.HafsFontFamily,fontSize=24.sp,lineHeight=44.sp,textAlign=TextAlign.Center)
    else TextButton({hide=false}) {Text("إظهار الآية للتحقق")}
    if(status.isNotEmpty() && (playing || finished || status.startsWith("تعذّر"))) Text(status)
    Row(verticalAlignment=Alignment.CenterVertically) {
        TextButton({move(at-1)},enabled=at>0){Text("السابقة")}
        Button({if(finished) move(0);playing=!playing}) {Text(if(playing)"إيقاف" else if(finished)"إعادة" else if(study)"ابدأ الحفظ" else "استماع")}
        TextButton({move(at+1)},enabled=at<lines.lastIndex){Text("التالية")}
    }
}

@Composable internal fun StudyScreen(vm:DhikriViewModel,back:()->Unit) {
    val chapters by vm.surahs.collectAsState()
    var id by rememberSaveable { mutableIntStateOf(1) }
    var start by rememberSaveable { mutableIntStateOf(1) }
    var end by rememberSaveable { mutableIntStateOf(7) }
    var count by rememberSaveable { mutableIntStateOf(3) }
    val all=verses(vm,id)
    Scaffold(topBar={DhikriCompactTopBar(title="الحفظ والتكرار",onBack=back)}) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(chapters.isNotEmpty()) {
                Choose("السورة",chapters.map{it.nameArabic},chapters.indexOfFirst{it.id==id}.coerceAtLeast(0)){
                    id=chapters[it].id;start=1;end=chapters[it].ayahCount
                }
                val numbers=(1..chapters.first{it.id==id}.ayahCount).map{it.toString()}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)){Choose("من",numbers,start-1){start=it+1;end=maxOf(start,end)}}
                    Box(Modifier.weight(1f)){Choose("إلى",numbers.drop(start-1),end-start){end=start+it}}
                }
                Choose("تكرار كل آية",(1..20).map{it.toString()},count-1){count=it+1}
                Panel { key(id,start,end,count) {Session(all.filter{it.ayahNumber in start..end},count,true)} }
            }
        }
    }
}

@Composable internal fun RuqyahAudio(vm:DhikriViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    var choice by rememberSaveable { mutableIntStateOf(0) }
    Panel {
        Text("آيات الرقية المسموعة",style=MaterialTheme.typography.titleLarge)
        Text("الفاتحة وآية الكرسي والإخلاص والفلق والناس",textAlign=TextAlign.Center)
        Gilded(if(open)"إغلاق الاستماع" else "اختيار القارئ والاستماع",Modifier.fillMaxWidth()){open=!open}
        if(open) {
            Choose("المقطع",listOf("جميع الآيات","الفاتحة","آية الكرسي","الإخلاص والفلق والناس"),choice){choice=it}
            val f=verses(vm,1)
            val k=verses(vm,2).filter{it.ayahNumber==255}
            val m=verses(vm,112)+verses(vm,113)+verses(vm,114)
            if(f.size==7 && k.size==1 && m.size==15) key(choice) {
                Session(when(choice){1->f;2->k;3->m;else->f+k+m})
            } else CircularProgressIndicator()
        }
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
                    Box(Modifier.fillMaxWidth().heightIn(min=164.dp),contentAlignment=Alignment.BottomStart){
                        Artwork(t.art,Modifier.matchParentSize())
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Midnight))))
                        Column(Modifier.padding(18.dp)){
                            Text(t.title,fontSize=23.sp,color=Color.White)
                            Text(t.reference,color=Color(0xffffd579))
                        }
                    }
                }
            }
        } else key(story.key) {
            val lines=verses(vm,story.id).filter{it.ayahNumber in story.range}
            Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text("ملخّص بالمعنى",color=MaterialTheme.colorScheme.primary)
                Text(story.summary,fontSize=19.sp,lineHeight=34.sp)
                Text("المصدر: القرآن الكريم • "+story.reference,color=MaterialTheme.colorScheme.primary)
                Panel {Session(lines,bookmark=story.mark)}
            }
        }
    }
}

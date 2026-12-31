package com.dhikri.islamic.ui.screens

import androidx.compose.material.icons.automirrored.filled.MenuBook
import android.content.Intent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.RuqyahPlan as Plan
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.*
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

@Composable
internal fun ReadingBanner(art:Int, label:String, title:String, detail:String) {
    Surface(shape=RoundedCornerShape(24.dp),color=Midnight) {
        Box(Modifier.fillMaxWidth().heightIn(min=136.dp),contentAlignment=Alignment.Center) {
            Artwork(art, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                listOf(Midnight.copy(.42f),Midnight.copy(.91f)))))
            Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(label,textAlign=TextAlign.Center,color=SoftGold,fontSize=14.sp,fontWeight=FontWeight.Bold)
                Text(title,textAlign=TextAlign.Center,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold)
                Text(detail,textAlign=TextAlign.Center,color=Color.White,fontSize=15.sp)
            }
        }
    }
}

@Composable
internal fun RuqyahScreen(vm:DhikriViewModel, onBack:()->Unit) {
    val tones=LocalTones.current
    val context=LocalContext.current
    var counts by rememberSaveable { mutableStateOf(IntArray(Plan.items.size)) }
    var seven by rememberSaveable { mutableStateOf(false) }
    var pos by rememberSaveable { mutableIntStateOf(-1) }
    var audio by rememberSaveable { mutableStateOf(false) }
    var reset by remember { mutableStateOf(false) }
    var undoIndex by rememberSaveable { mutableIntStateOf(-1) }
    val indexState=rememberLazyListState()
    val reading=pos>=0
    val next=Plan.next(counts,seven)
    val done=Plan.items.indices.count { counts[it]>=Plan.target(it,seven) }
    val progress=Plan.items.indices.sumOf { minOf(counts[it],Plan.target(it,seven)) }
    val total=Plan.items.indices.sumOf { Plan.target(it,seven) }
    fun leave() { if(reading) pos=-1 else if(audio) audio=false else onBack() }
    fun open(i:Int) { pos=i;undoIndex=-1 }
    fun restart() { counts=IntArray(counts.size);open(0);reset=false }
    fun record(i:Int) {
        if(pos!=i || counts[i]>=Plan.target(i,seven)) return
        counts=counts.copyOf().also { it[i]++ }
        undoIndex=i
        if(counts[i]==Plan.target(i,seven)) pos=Plan.next(counts,seven,i)
    }
    fun undo() {
        val i=undoIndex
        if(i>=0 && counts[i]>0) {
            counts=counts.copyOf().also { it[i]-- }
            open(i)
        }
    }
    BackHandler(reading || audio) { leave() }
    if(reset) AlertDialog(onDismissRequest={reset=false},title={Text("إعادة القراءة؟")},
        text={Text("سيبدأ العدّ من جديد لكل المقاطع.")},
        confirmButton={TextButton({restart()}){Text("ابدأ من جديد")}},
        dismissButton={TextButton({reset=false}){Text("إلغاء")}})
    Scaffold(topBar={
        DhikriCompactTopBar(title=if(reading) Plan.items[pos].title else "الرقية الشرعية",onBack={leave()},actions={
            if(reading) IconButton({
                val entry=Plan.items[pos]
                val text=listOf(entry.title,entry.instruction,entry.text,"المصدر: "+entry.source).filter{it.isNotBlank()}.joinToString("\n")
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{
                    type="text/plain";putExtra(Intent.EXTRA_TEXT,text)
                },"مشاركة الرقية"))
            }) {Icon(Icons.Default.Share,"مشاركة المقطع")}
            else if(!audio && progress>0) IconButton({reset=true}) {Icon(Icons.Default.Refresh,"إعادة العدّ")}
        })
    },bottomBar={
        if(reading) {
            val i=pos
            val count=counts[i]
            val target=Plan.target(i,seven)
            val finished=count>=target
            val label=when {
                finished -> "العودة للفهرس"
                i==Plan.THREE -> "قرأت سورة "+Plan.titles[count%3]
                target==1 -> "تمّت القراءة"
                else -> "قرأت مرة • المتبقي ${target-count}"
            }
            Surface(color=tones.panel,shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp)) {
                Column(Modifier.navigationBarsPadding().padding(horizontal=16.dp,vertical=8.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        TextButton({open(i-1)},enabled=i>0){Text("السابق")}
                        TextButton({undo()},enabled=undoIndex>=0){Text("تراجع")}
                        TextButton({open(-1)}){Text("الفهرس")}
                        TextButton({open(i+1)},enabled=i<Plan.items.lastIndex){Text("التالي")}
                    }
                    Gilded(label,Modifier.fillMaxWidth()){if(finished) open(-1) else record(i)}
                }
            }
        }
    }) { pad ->
        if(reading) {
            val i=pos
            val entry=Plan.items[i]
            val target=Plan.target(i,seven)
            val count=counts[i].coerceAtMost(target)
            val step=minOf(count,target-1)
            val group=i==Plan.THREE
            val part=step%3
            val caption=when {
                count==target -> "اكتمل المقطع"
                group -> "الجولة ${step/3+1} من 3  •  السورة ${part+1} من 3"
                target>1 -> "القراءة ${count+1} من $target"
                else -> "المقطع ${i+1} من ${Plan.items.size}"
            }
            key(i,if(group) step else 0) {
                Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    Text(caption,color=tones.accent,fontWeight=FontWeight.Bold,fontSize=18.sp)
                    LinearProgressIndicator(progress={count.toFloat()/target},modifier=Modifier.fillMaxWidth())
                    if(entry.instruction.isNotBlank()) Text(entry.instruction,textAlign=TextAlign.Center,color=tones.ink,lineHeight=26.sp)
                    if(group) Text("سورة "+Plan.titles[part],color=tones.accent,fontSize=22.sp)
                    Rosette()
                    val passage=if(group) Plan.parts[part] else entry.text
                    if(group) Text(Basmala,fontFamily=HafsFontFamily,fontSize=21.sp)
                    Text(passage,Modifier.fillMaxWidth(),fontFamily=if(i<=2) HafsFontFamily else null,
                        fontSize=25.sp,lineHeight=46.sp,textAlign=TextAlign.Center,color=tones.ink)
                    if(group && part==2) Text("بعد المسح تنتهي هذه الجولة.",color=tones.accent)
                    Text("المصدر: "+entry.source,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=14.sp,textAlign=TextAlign.Center)
                }
            }
        } else Column(Modifier.fillMaxSize().padding(pad)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                listOf("القراءة","الاستماع").forEachIndexed { j,label ->
                    FilterChip(selected=audio==(j==1),onClick={audio=j==1},modifier=Modifier.weight(1f),
                        leadingIcon={Icon(if(j==0) Icons.AutoMirrored.Filled.MenuBook else Icons.Default.Headphones,null)},
                        label={Text(label,fontSize=17.sp)},shape=RoundedCornerShape(16.dp))
                }
            }
            if(audio) RuqyahAudio(vm,seven)
            else LazyColumn(Modifier.fillMaxSize(),state=indexState,contentPadding=PaddingValues(16.dp),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item {
                    ReadingBanner(R.drawable.ruqyah_arch,"آيات وأدعية","تمّ $done من ${Plan.items.size} مقاطع",
                        if(next<0) "اكتملت القراءة" else "التالي: "+Plan.items[next].title)
                    LinearProgressIndicator(progress={progress.toFloat()/total},modifier=Modifier.fillMaxWidth().padding(vertical=12.dp))
                    Gilded(if(next<0)"إعادة القراءة" else if(progress==0)"ابدأ القراءة" else "متابعة القراءة",Modifier.fillMaxWidth()){
                        if(next<0) restart() else open(next)
                    }
                    if(undoIndex>=0) TextButton({undo()}) {Text("تراجع عن آخر قراءة")}
                }
                item {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("تكرار الفاتحة سبع مرات",fontWeight=FontWeight.Bold)
                            Text("خيار للقراءة والاستماع • الترمذي 2063",fontSize=13.sp)
                        }
                        Switch(seven,{seven=it;undoIndex=-1})
                    }
                    Text("العدّاد لتنظيم القراءة، ولا يفرض عدداً على كل دعاء.",fontSize=13.sp)
                }
                itemsIndexed(Plan.items) { i,entry ->
                    if(i==0 || i==3 || i==Plan.PAIN) Text(when(i){0->"آيات الرقية";3->"أدعية الرقية";else->"عند الشعور بالألم"},
                        color=tones.accent,fontSize=18.sp,modifier=Modifier.padding(vertical=8.dp))
                    val target=Plan.target(i,seven)
                    val complete=counts[i]>=target
                    Surface(onClick={open(i)},shape=RoundedCornerShape(18.dp),color=tones.panel) {
                        Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(38.dp).background(tones.accent.copy(.12f),CircleShape),contentAlignment=Alignment.Center) {
                                if(complete) Icon(Icons.Default.Check,"مكتمل",tint=tones.accent)
                                else Text((i+1).toString(),color=tones.accent)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(entry.title,color=tones.ink,fontWeight=FontWeight.Bold)
                                Text(when{
                                    complete -> "تمّت القراءة"
                                    i==Plan.THREE -> "الجولة ${counts[i]/3+1} من 3 • سورة "+Plan.titles[counts[i]%3]
                                    target==1 -> "قراءة"
                                    else -> "تمّ ${counts[i]} من $target"
                                },fontSize=14.sp,color=tones.accent)
                            }
                            Text("‹",color=tones.accent,fontSize=24.sp)
                        }
                    }
                }
            }
        }
    }
}

package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*
import java.time.temporal.TemporalAdjusters

@Composable fun Summary(labels:List<String>,values:List<Long>,decimals:Boolean=true){
    var hidden by remember{mutableStateOf(false)}
    fun amount(i:Int)=if(hidden)"••••••" else money(values[i],decimals)
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        Box(Modifier.fillMaxWidth().clip(round).background(scheme.primaryContainer)){
            OrbitBackground(Modifier.matchParentSize())
            Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=15.dp),
                verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(labels[2],style=MaterialTheme.typography.titleSmall,color=scheme.onPrimaryContainer)
                    Text(amount(2),style=MaterialTheme.typography.headlineLarge,color=scheme.onPrimaryContainer,
                        autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(14.sp,34.sp),
                        maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                IconButton({hidden=!hidden},Modifier.background(scheme.onPrimaryContainer.copy(alpha=.09f),CircleShape)){
                    Icon(if(hidden)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        if(hidden)"Show amounts" else "Hide amounts",tint=scheme.onPrimaryContainer)
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            repeat(2){i->
                TintCard(if(i==0)Tone.Sky else Tone.Rose,Modifier.weight(1f)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(26.dp).background(LocalContentColor.current.copy(alpha=.09f),CircleShape),
                            contentAlignment=Alignment.Center){
                            Icon(if(i==0)Icons.Rounded.SouthWest else Icons.Rounded.NorthEast,null,Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(labels[i],style=MaterialTheme.typography.labelLarge)
                    }
                    Text(amount(i),fontWeight=FontWeight.Bold,letterSpacing=(-.45).sp,
                        autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(11.sp,22.sp),
                        maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}
@Composable fun Entry(t:Tx,s:Settings,selected:Boolean,click:()->Unit,long:()->Unit=click){
    val cat=s.cats.find{it.name==t.category}
    val plus=t.type=="Income"||t.type=="Refund"
    val glyph=when{selected->"✓";t.type=="Transfer"->"⇄";else->cat?.icon?:"•"}
    val tone=when{
        plus -> Tone.Mint
        t.type=="Transfer" -> Tone.Sky
        t.category=="Food" -> Tone.Sun
        t.category=="Transport" -> Tone.Sky
        t.category=="Shopping" || t.category=="Health" -> Tone.Rose
        else -> Tone.Lime
    }
    Surface(shape=RoundedCornerShape(22.dp),
        color=if(selected)scheme.primaryContainer else scheme.surface,

        modifier=Modifier.padding(vertical=3.dp).combinedClickable(onClick=click,onLongClick=long)){
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(42.dp).background(tone.fill,RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                val icon=when{
                    selected->Icons.Rounded.Check
                    t.type=="Transfer"->Icons.Rounded.SwapHoriz
                    t.category=="Food"->Icons.Rounded.Restaurant
                    t.category=="Transport"->Icons.Rounded.DirectionsCar
                    t.category=="Shopping"->Icons.Rounded.ShoppingBag
                    t.category=="Salary"->Icons.Rounded.Work
                    t.category=="Bills"->Icons.Rounded.Receipt
                    t.category=="Home"->Icons.Rounded.Home
                    t.category=="Health"->Icons.Rounded.Favorite
                    else->null
                }
                if(icon==null)Text(glyph,fontSize=19.sp)else Icon(icon,null,tint=tone.text)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)){
                Text(t.note.ifBlank{if(t.type=="Transfer")"To "+t.to else t.category.ifBlank{t.type}},maxLines=1,style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.SemiBold)
                Hint(t.account+" · "+if(t.type=="Transfer")t.to else t.category+" "+t.tags,maxLines=1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment=Alignment.End){
                Text((if(plus)"+" else if(t.type=="Expense")"−" else "")+money(t.amount,s.decimals),fontWeight=FontWeight.SemiBold,
                    color=if(plus)Tone.Mint.text else scheme.onSurface,style=MaterialTheme.typography.bodyLarge)
                if(t.fee>0)Hint("Fee "+money(t.fee))
                else if(t.currency!="INR")Hint(t.currency+" "+t.original)
            }
        }
    }
}
val palette=listOf(Color(0xff4081de),Color(0xfff392b6),Color(0xff54bb9f),Color(0xffedb347),Color(0xff9875dd),rose,Color(0xff4fb286),Color(0xffb06ab3))
@Composable fun Pie(values:List<Slice>,select:(String)->Unit){
    val total=remember(values){values.sumOf{it.amount}}
    if(total<=0){Hint("No positive totals for this period");return}
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        Canvas(Modifier.size(190.dp).padding(16.dp).pointerInput(values){
            detectTapGestures{p->
                val angle=(atan2(p.y-size.height/2,p.x-size.width/2)*180/PI+450)%360
                var end=0.0
                values.firstOrNull{end+=it.amount*360.0/total;angle<end}?.let{select(it.name)}
            }
        }){
            var start=-90f
            values.forEach{v->
                val arc=v.amount*360f/total
                drawArc(palette[v.colorIndex%palette.size],start,max(.1f,arc-1),false,style=Stroke(25.dp.toPx()))
                start+=arc
            }
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            Text("Total",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
            Text(money(total,false),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
        }
    }
    values.forEach{v->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable{select(v.name)}.padding(vertical=7.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(10.dp).background(palette[v.colorIndex%palette.size],CircleShape))
            Text(v.name,Modifier.weight(1f).padding(start=10.dp),maxLines=1,style=MaterialTheme.typography.bodyMedium)
            Hint("${(v.amount*100.0/total).roundToInt()}%    ")
            Text(money(v.amount),fontWeight=FontWeight.Medium)
        }
    }
}
fun compactMoney(paise:Long):String {
    val v=abs(paise)/100.0
    val s=when{v>=10000000->String.format(java.util.Locale.US,"%.2f Cr",v/10000000);v>=100000->String.format(java.util.Locale.US,"%.2f L",v/100000);v>=1000->String.format(java.util.Locale.US,"%.1f K",v/1000);else->String.format(java.util.Locale.US,"%.0f",v)}
    return (if(paise<0)"−" else "")+s
}
@Composable fun Trend(points:List<Pair<String,Long>>,range:Boolean=false,format:(Long)->String={ (it/100).toString() },barColor:Color?=null,select:(Int)->Unit={}){
    val max=points.maxOfOrNull{abs(it.second)}?.coerceAtLeast(1)?:1
    val lo=points.minOfOrNull{it.second}?:0
    val span=(points.maxOfOrNull{it.second}?:0)-lo
    Row(Modifier.fillMaxWidth().padding(top=6.dp),verticalAlignment=Alignment.Bottom){
        points.forEachIndexed{i,(label,n)->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable{select(i)}.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Text(format(n),fontSize=10.sp,maxLines=1,color=scheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                val h=if(range&&span>0)14+58*((n-lo).toFloat()/span) else if(n==0L)0f else 5+67*abs(n.toFloat()/max)
                Box(Modifier.width(22.dp).height(h.dp).background(barColor ?: if(n<0)rose else Tone.Sky.text,CircleShape))
                Spacer(Modifier.height(4.dp))
                Hint(label)
            }
        }
    }
}
@Composable fun Budgets(s:Settings,month:YearMonth,list:List<Tx>){
    val keys=remember(s.budgets){s.budgets.keys.map{it.substringAfter('|')}.distinct()}
    if(keys.isEmpty()){Hint("Set a limit in More → Spending limits.");return}
    keys.forEach{k->
        val limit=s.budgets["$month|$k"]?:s.budgets[k]?:return@forEach
        val spent=list.filter{it.category==k||it.category.startsWith("$k › ")}.sumOf{it.spent()}
        val over=spent>limit
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(k,Modifier.weight(1f),fontWeight=FontWeight.Medium)
                Text(if(over)"${money(spent-limit)} over" else "${money(limit-spent)} left",color=if(over)scheme.error else scheme.primary,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
            }
            LinearProgressIndicator(progress={ (spent.toFloat()/limit).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color=if(over)rose else scheme.primary,trackColor=scheme.surfaceVariant)
            Hint(money(spent)+" of "+money(limit))
        }
    }
}
@Composable fun Journal(b:Book,stats:Boolean,edit:(Tx)->Unit){
    val a=app
    val s=b.s
    var m by remember{mutableStateOf(period(LocalDate.now(),s.month))}
    var mode by remember(stats){mutableStateOf(if(stats)"Month" else s.start)}
    var q by remember{mutableStateOf("")}
    var filter by remember{mutableStateOf(false)}
    var acc by remember{mutableStateOf("All accounts")}
    var cat by remember{mutableStateOf("All categories")}
    var kind by remember{mutableStateOf("All types")}
    var chart by remember{mutableStateOf("Spending")}
    var start by remember{mutableStateOf(today())}
    var end by remember{mutableStateOf(today())}
    var day by remember(m,mode){mutableStateOf("")}
    var selection by remember{mutableStateOf(setOf<String>())}
    var confirm by remember{mutableStateOf(false)}
    val first=m.atDay(s.month)
    val from=when(mode){"Year","Monthly"->m.withMonth(1).atDay(s.month);"Custom"->LocalDate.parse(start);"Week"->LocalDate.parse(start).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(s.week)));else->first}
    val until=when(mode){"Year","Monthly"->from.plusYears(1);"Custom"->LocalDate.parse(end).plusDays(1);"Week"->from.plusWeeks(1);else->first.plusMonths(1)}
    val index=b.timeline
    val lo=from.toString();val hi=until.toString()
    val filters=remember(acc,kind,q){JournalFilter(acc,kind,q)}
    val periodRows=remember(index,lo,hi,filters,day){
        val range=index.window(lo,hi)
        if(day.isEmpty() && filters==JournalFilter())range
        else range.filter{(day.isEmpty()||day==it.date) && filters.matches(it)}
    }
    val selected=cat.takeUnless{it=="All categories"}
    val list=remember(periodRows,selected){
        if(selected==null)periodRows else periodRows.filter{it.chartCategory()==selected}
    }
    val budgetRows=remember(index,mode,stats,m,s.month){
        val min=first.toString()
        val max=first.plusMonths(1).toString()
        if(stats||mode=="Total")index.window(min,max) else emptyList()
    }
    val trendEnd=when(mode){
        "Week","Custom"->period(until.minusDays(1),s.month)
        else->m
    }
    val trend=remember(index,stats,trendEnd,s.month,chart,selected,filters){
        if(stats)index.sixMonthTrend(trendEnd,s.month,chart=="Income",selected,filters) else emptyList()
    }
    val sections=remember(list,mode,s.month,s.week){
        list.groupBy{t->when(mode){
            "Monthly"->periodKey(t.date,s.month).toString()
            "Weekly"->"Week of "+LocalDate.parse(t.date).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(s.week)))
            else->t.date
        }}.map{(label,rows)->Triple(label,rows,rows.sumOf{it.income()-it.spent()})}
    }
    val slices=remember(periodRows,chart,stats){
        if(stats)periodRows.pieSlices(chart=="Income") else emptyList()
    }
    val pieParts=remember(slices,selected){
        if(selected==null)slices else slices.filter{it.name==selected}
    }
    val categoryColor=if(selected!=null)palette[(pieParts.firstOrNull()?.colorIndex?:0)%palette.size] else null
    val calendarTotals=remember(list,mode){
        if(mode=="Calendar")list.groupBy{it.date}.mapValues{it.value.sumOf{t->t.spent()}} else emptyMap()
    }
    fun shift(n:Long){
        when(mode){"Week"->start=LocalDate.parse(start).plusWeeks(n).toString();"Year","Monthly"->m=m.plusYears(n);else->m=m.plusMonths(n)}
    }
    fun toggle(t:Tx){selection=if(t.id in selection)selection-t.id else selection+t.id}
    BackHandler(selection.isNotEmpty()){selection=emptySet()}
    Column{
        Row(Modifier.padding(top=6.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
            Surface(onClick={shift(-1)},shape=CircleShape,color=scheme.surface){
                Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.ChevronLeft,"Previous",tint=scheme.onSurface)}
            }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable{m=period(LocalDate.now(),s.month);start=today()}.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Text(when(mode){"Week"->from.toString();"Custom"->"Custom range";"Year","Monthly"->m.year.toString();else->m.format(DateTimeFormatter.ofPattern("MMM yyyy"))},
                    style=MaterialTheme.typography.headlineSmall,maxLines=1)
            }
            Surface(onClick={shift(1)},shape=CircleShape,color=scheme.surface){
                Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.ChevronRight,"Next",tint=scheme.onSurface)}
            }
            Spacer(Modifier.width(6.dp))
            Surface(onClick={filter=!filter},shape=CircleShape,color=if(filter)scheme.primary else scheme.surface){
                Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(if(filter)Icons.Rounded.Close else Icons.Rounded.Search,"Search and filter",tint=if(filter)scheme.onPrimary else scheme.onSurface)}
            }
        }
        if(selection.isNotEmpty())Surface(shape=RoundedCornerShape(18.dp),color=scheme.primaryContainer,modifier=Modifier.fillMaxWidth().padding(bottom=6.dp)){
            Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Text("${selection.size} selected",Modifier.weight(1f).padding(start=6.dp),fontWeight=FontWeight.SemiBold,color=scheme.onPrimaryContainer)
                TextButton({selection=list.map{it.id}.toSet()}){Text("All")}
                Action(Icons.Rounded.ContentCopy,"Copy"){a.save(b,b.copy(rows=b.rows+b.rows.filter{it.id in selection}.map{it.copy(id=uid(),date=today())}));selection=emptySet()}
                Action(Icons.Rounded.Delete,"Delete"){confirm=true}
                Action(Icons.Rounded.Close,"Clear"){selection=emptySet()}
            }
        }
        if(confirm)Confirm("Delete ${selection.size} entries?",{confirm=false}){a.save(b,b.copy(rows=b.rows.filterNot{it.id in selection}));selection=emptySet()}
        var dx by remember{mutableFloatStateOf(0f)}
        LazyColumn(Modifier.fillMaxSize().pointerInput(m,mode,start){detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={if(abs(dx)>100)shift(if(dx>0)-1 else 1)}){_,delta->dx+=delta}},contentPadding=PaddingValues(top=4.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
            item(key="head"){
                Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                    if(filter)Panel{
                        Field("Search notes, tags, amounts",q){q=it}
                        Pick("Account",listOf("All accounts")+s.accounts.map{it.name},acc){acc=it}
                        Pick("Category",listOf("All categories","Fees")+s.cats.map{it.name},cat){cat=it}
                        Pick("Type",listOf("All types")+types,kind){kind=it}
                        TextButton({q="";cat="All categories";kind="All types";acc="All accounts";day="";filter=false}){Text("Clear filters")}
                    }
                    if(cat!="All categories"||day!=""||q!=""||acc!="All accounts"||kind!="All types") TextButton({cat="All categories";day="";acc="All accounts";kind="All types";q=""}){Text("Clear · "+listOf(cat,day,q,acc,kind).filter{it.isNotEmpty()&&!it.startsWith("All ")}.joinToString())}
                    if(!stats){
                        val income=remember(list){list.sumOf{it.income()}}
                        val spent=remember(list){list.sumOf{it.spent()}}
                        val carry=remember(s.carry,index,lo){if(s.carry)index.carry(lo) else 0L}
                        Summary(listOf("Income","Expenses",if(carry!=0L)"Balance with carry-over" else "Balance"),listOf(income,spent,income-spent+carry),s.decimals)
                    }
                    Choices(if(stats)listOf("Month","Week","Year","Custom") else modes+"Custom",mode){mode=it}
                    if(mode=="Custom"){DateField("From",start){start=it};DateField("Through",end){end=it}}
                    if(stats)Panel{
                        Choices(listOf("Spending","Income"),chart){chart=it;cat="All categories"}
                        Pie(pieParts){cat=it}
                    }
                    if(stats)TintCard(Tone.Sky){
                        Text("Six-month trend · ₹",style=MaterialTheme.typography.titleMedium)
                        if(selected!=null && categoryColor!=null){
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.size(10.dp).background(categoryColor,CircleShape))
                                Text(selected,Modifier.weight(1f).padding(start=8.dp),style=MaterialTheme.typography.titleSmall)
                                TextButton(onClick={cat="All categories"}){Text("Clear category")}
                            }
                        }
                        Trend(trend,barColor=categoryColor){m=trendEnd.minusMonths(5L-it);mode="Month"}
                    }
                    if(mode=="Total"||stats&&mode=="Month")Panel{Heading("Budgets");Budgets(s,m,budgetRows)}
                    if(mode=="Calendar")TintCard(Tone.Sky){
                        val offset=(first.dayOfWeek.value-s.week+7)%7
                        Row{repeat(7){Text(DayOfWeek.of((s.week-1+it)%7+1).name.take(2),Modifier.weight(1f),fontSize=12.sp,color=scheme.onSurfaceVariant,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
                        Spacer(Modifier.height(4.dp))
                        repeat((offset+(until.toEpochDay()-first.toEpochDay()).toInt()+6)/7){w->Row{
                            repeat(7){k->
                                val d=first.plusDays((w*7+k-offset).toLong())
                                val active=d>=first&&d<until
                                val picked=day==d.toString()
                                Column(Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(10.dp)).background(if(picked&&active)scheme.primaryContainer else Color.Transparent)
                                    .clickable(enabled=active){day=if(picked)"" else d.toString()}.padding(horizontal=4.dp,vertical=2.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                    if(active){
                                        Text(d.dayOfMonth.toString(),fontSize=13.sp,color=if(picked)scheme.onPrimaryContainer else scheme.onSurface,fontWeight=if(picked)FontWeight.Bold else FontWeight.Normal)
                                        calendarTotals[d.toString()]?.let{Text((it/100).toString(),fontSize=10.sp,color=rose,maxLines=1)}
                                    }
                                }
                            }
                        }}
                    }
                    if(list.isEmpty())Column(Modifier.fillMaxWidth().clip(round).background(scheme.surface).padding(vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        PaisaMark(68)
                        Spacer(Modifier.height(12.dp))
                        Text(if(stats)"No data for this period" else "No transactions yet",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                        Hint(if(stats)"Try a different period." else "Tap + to add income or spending.")
                    }
                }
            }
            sections.forEach{(label,rows,net)->
                item(key="section:$label"){
                    Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=4.dp,start=4.dp,end=4.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        Text(if(label==today())"Today" else if(label==LocalDate.now().minusDays(1).toString())"Yesterday" else label,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        Hint(money(net))
                    }
                    s.memos[label]?.let{Text(it,color=scheme.primary,fontWeight=FontWeight.Medium)}
                }
                items(rows,key={it.id},contentType={"entry"}){t->Entry(t,s,t.id in selection,{if(selection.isEmpty())edit(t)else toggle(t)},{toggle(t)})}
            }
        }
    }
}
